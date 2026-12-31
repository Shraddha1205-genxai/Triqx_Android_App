package com.example.triqx.service

import android.app.Notification
import android.content.Context
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.triqx.data.local.AppDao
import com.example.triqx.data.local.ChatMessage
import com.example.triqx.data.local.ContactDao
import com.example.triqx.data.local.ConversationDao
import com.example.triqx.data.local.ConversationEntity
import com.example.triqx.data.local.NotificationDao
import com.example.triqx.data.local.NotificationEntity
import com.example.triqx.data.local.ReplyActionStore
import com.example.triqx.data.remote.ai.PriorityAiManager
import com.example.triqx.data.repository.OpenAiRepository
import com.example.triqx.service.email.EmailProvider
import com.example.triqx.service.mapper.NotificationMapperRegistry
import com.example.triqx.utils.ContactMatcher
import com.example.triqx.utils.EmailUtils
import com.example.triqx.utils.LocalMediaCache
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

fun computeConversationKey(packageName: String, chatTag: String) = "${packageName}_$chatTag"

/** What the listener read from a notification before handing it over. */
class IncomingNotification(
    val sbn: StatusBarNotification,
    val title: String?,
    val text: String?,
    val senderEmail: String?,
    val contactLookupUri: String?,
    val senderEmails: Set<String>,
    val contactLookupUris: Set<String>,
    val latestSenderNames: List<String>,
    val rawJson: String,
    val replyAction: Notification.Action?,
    val timestamp: Long
)

/**
 * Turns a notification from a selected app or priority contact into history, a conversation message,
 * obligations, and an assistant notification with smart replies.
 */
@Singleton
class IncomingMessageProcessor @Inject constructor(
    private val notificationDao: NotificationDao,
    private val conversationDao: ConversationDao,
    private val appDao: AppDao,
    private val contactDao: ContactDao,
    private val openAiRepository: OpenAiRepository,
    private val priorityAiManager: PriorityAiManager,
    private val replyActionStore: ReplyActionStore,
    private val mapperRegistry: NotificationMapperRegistry,
    @param:ApplicationContext private val context: Context
) {

    companion object {
        private const val TAG = "TriqxReply"
    }

    // Saving is read-then-write, so two messages for one conversation must take turns or one is lost.
    private val saveLocks = ConcurrentHashMap<String, Mutex>()

    suspend fun process(incoming: IncomingNotification) {
        val sbn = incoming.sbn
        val packageName = sbn.packageName
        val timestamp = incoming.timestamp

        val isImportantApp = appDao.isAppImportant(packageName).first()

        // Scored, whole-word / exact-identifier matching (see ContactMatcher)
        val contactMatch = ContactMatcher.findBestMatch(
            contacts = contactDao.getAllContacts().first(),
            title = incoming.title,
            text = incoming.text,
            senderNames = incoming.latestSenderNames,
            senderEmails = incoming.senderEmails,
            contactLookupUris = incoming.contactLookupUris
        )
        val matchedContact = contactMatch?.contact
        if (contactMatch != null) {
            Log.d(TAG, "VIP match: contactId=${contactMatch.contact.id} via ${contactMatch.reason} (score ${contactMatch.score})")
        }

        // Nothing is stored for other apps and people
        if (!isImportantApp && matchedContact == null) return

        val parsed = mapperRegistry.getMapper(packageName).parse(sbn, incoming.rawJson, matchedContact)
        val conversationKey = computeConversationKey(packageName, parsed.chatTag)

        val senderName = if (parsed.isFromYou) {
            "You"
        } else if (parsed.individualSender.isNotBlank()) {
            parsed.individualSender
        } else {
            parsed.conversationTitle
        }
        val cleanSubText = if (EmailProvider.isEmailPackage(packageName)) parsed.subText else null
        val cleanReceiver = EmailUtils.cleanEmail(parsed.receiverIdentifier)
        val resolvedSenderEmail = EmailUtils.cleanEmail(parsed.senderIdentifier)
            ?: (EmailUtils.cleanEmail(incoming.senderEmail)?.takeIf { cleanReceiver == null || !it.equals(cleanReceiver, ignoreCase = true) })
            ?: matchedContact?.primaryEmail

        val persistentMediaUri = LocalMediaCache.cacheMediaToFile(
            context = context,
            sourceUriString = parsed.mediaUri
        )

        val conversation = saveLocks.computeIfAbsent(conversationKey) { Mutex() }.withLock {
            // --- 1. HISTORY ---
            val existing = notificationDao.getLatestMatching(packageName, senderName, parsed.bodyText)
            if (existing != null && (timestamp - existing.timestamp < 60 * 60 * 1000L || existing.notificationKey == sbn.key)) {
                notificationDao.updateTimestampAndJson(existing.id, timestamp, incoming.rawJson)
            } else {
                notificationDao.insertNotification(
                    NotificationEntity(
                        packageName = packageName,
                        title = senderName,
                        text = parsed.bodyText,
                        senderEmail = resolvedSenderEmail,
                        contactLookupUri = incoming.contactLookupUri,
                        rawJson = incoming.rawJson,
                        notificationKey = sbn.key,
                        timestamp = timestamp,
                        mediaUri = persistentMediaUri,
                        mediaType = parsed.mediaType
                    )
                )
            }

            // --- 2. REPLY ACTION ---
            incoming.replyAction?.let { replyActionStore.put(conversationKey, it) }

            if (parsed.isFromYou) return

            // --- 3. CONVERSATION ---
            val current = conversationDao.findConversationByKey(conversationKey)

            val newChatMessage = ChatMessage(
                senderName = senderName,
                subText = cleanSubText,
                bodyText = parsed.bodyText,
                timestamp = timestamp,
                isFromYou = false,
                mediaUri = persistentMediaUri,
                mediaType = parsed.mediaType
            )

            val updatedMessages = ((current?.messages ?: emptyList()) + newChatMessage)
                .sortedByDescending { it.timestamp }
                .distinctBy { "${it.senderName}_${it.bodyText}_${it.timestamp / 1000}" }

            val entityToSave = ConversationEntity(
                conversationKey = conversationKey,
                packageName = packageName,
                contactId = matchedContact?.id ?: current?.contactId,
                title = parsed.conversationTitle,
                senderIdentifier = EmailUtils.cleanEmail(resolvedSenderEmail)
                    ?: matchedContact?.primaryPhone
                    ?: EmailUtils.cleanEmail(current?.senderIdentifier)
                    ?: current?.senderIdentifier,
                receiverIdentifier = cleanReceiver
                    ?: EmailUtils.cleanEmail(current?.receiverIdentifier),
                messages = updatedMessages,
                latestTimestamp = timestamp,
                latestNotificationKey = sbn.key,
                customPrompt = current?.customPrompt,
                replyCount = current?.replyCount
            )
            conversationDao.upsertPreservingAiSettings(entityToSave)
            entityToSave
        }

        Log.i(TAG, "===> [CONVERSATION TABLE UPSERT] key='$conversationKey', totalMsgs=${conversation.messages.size}")

        if (parsed.bodyText.isBlank()) return

        // --- 4. OBLIGATIONS, SMART REPLIES & ASSISTANT NOTIFICATION (network calls, outside the lock) ---
        coroutineScope {
            launch {
                try {
                    priorityAiManager.extractAndSaveObligations(
                        conversationKey = conversationKey,
                        conversationTitle = conversation.title,
                        packageName = packageName,
                        messages = conversation.messages
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Priority extraction error for '$conversationKey': ${e.message}")
                }
            }

            val smartReplies = openAiRepository.getOrGenerateReplies(conversationKey, conversation.title, conversation.messages)
            Log.i(TAG, "===> [ASSISTANT FLOW] Received ${smartReplies.size} replies for '$conversationKey'. Posting assistant notification...")

            TriqxAssistantNotificationManager.postOrUpdateAssistantNotification(
                context = context,
                groupKey = conversationKey,
                contactOrTitle = conversation.title,
                packageName = packageName,
                notificationKey = sbn.key,
                contactId = conversation.contactId,
                senderIdentifier = conversation.senderIdentifier,
                receiverIdentifier = conversation.receiverIdentifier,
                latestMessageText = parsed.bodyText,
                timestamp = timestamp,
                smartReplies = smartReplies
            )
        }
    }
}
