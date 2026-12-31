package com.example.triqx.data.repository

import com.example.triqx.data.local.ActivityLogEntity
import com.example.triqx.data.local.ActivityType
import com.example.triqx.data.local.ChatMessage
import com.example.triqx.data.local.ContactEntity
import com.example.triqx.data.local.ConversationDao
import com.example.triqx.data.local.ConversationEntity
import com.example.triqx.data.local.NotificationDao
import com.example.triqx.data.local.NotificationEntity
import com.example.triqx.service.email.EmailProvider
import com.example.triqx.utils.EmailUtils
import com.google.gson.Gson
import javax.inject.Inject

/** Saves a reply the user sent or copied to the notification history and to its conversation. */
class OutgoingReplyRecorder @Inject constructor(
    private val notificationDao: NotificationDao,
    private val conversationDao: ConversationDao,
    private val activityLogger: ActivityLogger,
    private val gson: Gson
) {

    companion object {
        private const val REPEAT_WINDOW_MS = 15_000L
    }

    /**
     * [sent] is false when the reply was only copied for the user to paste.
     * Skips a reply with the same text recorded in the same conversation within the last 15 seconds,
     * except that sending a reply that was just copied marks it as sent.
     */
    suspend fun record(
        conversationKey: String,
        packageName: String,
        replyText: String,
        sent: Boolean,
        notificationKey: String,
        contact: ContactEntity?,
        senderIdentifier: String?,
        receiverIdentifier: String?,
        fallbackTitle: String?
    ) {
        val timestamp = System.currentTimeMillis()
        val current = conversationDao.findConversationByKey(conversationKey)
        val messages = current?.messages ?: emptyList()

        val title = current?.title ?: fallbackTitle ?: packageName

        val repeated = messages.find {
            it.isFromYou && it.bodyText == replyText && timestamp - it.timestamp < REPEAT_WINDOW_MS
        }
        if (repeated != null) {
            if (sent && repeated.copiedOnly && current != null) {
                val updated = messages.map { if (it === repeated) it.copy(copiedOnly = false) else it }
                conversationDao.upsertPreservingAiSettings(current.copy(messages = updated))
                logReply(ActivityType.ReplySent, title, conversationKey, timestamp)
            }
            return
        }

        notificationDao.insertNotification(
            NotificationEntity(
                packageName = packageName,
                title = "You",
                text = replyText,
                senderEmail = senderIdentifier ?: contact?.primaryPhone ?: contact?.primaryEmail,
                contactLookupUri = contact?.lookupKey?.let { "content://com.android.contacts/lookup/$it" },
                rawJson = gson.toJson(
                    mapOf(
                        "type" to "outgoing_reply",
                        "text" to replyText,
                        "contactId" to contact?.id,
                        "senderIdentifier" to senderIdentifier.orEmpty(),
                        "receiverIdentifier" to receiverIdentifier.orEmpty()
                    )
                ),
                notificationKey = notificationKey,
                timestamp = timestamp
            )
        )

        val parentSubject = messages.firstOrNull { !it.subText.isNullOrBlank() }?.subText
        val outgoingSubText = if (EmailProvider.isEmailPackage(packageName) && !parentSubject.isNullOrBlank()) {
            if (parentSubject.startsWith("Re:", ignoreCase = true)) parentSubject else "Re: $parentSubject"
        } else null

        val chatMessage = ChatMessage(
            senderName = "You",
            subText = outgoingSubText,
            bodyText = replyText,
            timestamp = timestamp,
            isFromYou = true,
            copiedOnly = !sent
        )

        conversationDao.upsertPreservingAiSettings(
            ConversationEntity(
                conversationKey = conversationKey,
                packageName = packageName,
                contactId = contact?.id ?: current?.contactId,
                title = title,
                senderIdentifier = EmailUtils.cleanEmail(senderIdentifier) ?: current?.senderIdentifier,
                receiverIdentifier = EmailUtils.cleanEmail(receiverIdentifier) ?: current?.receiverIdentifier,
                messages = (messages + chatMessage).sortedByDescending { it.timestamp },
                latestTimestamp = timestamp,
                latestNotificationKey = notificationKey,
                customPrompt = current?.customPrompt,
                replyCount = current?.replyCount
            )
        )
        logReply(if (sent) ActivityType.ReplySent else ActivityType.ReplyCopied, title, conversationKey, timestamp)
    }

    private suspend fun logReply(type: ActivityType, title: String, conversationKey: String, timestamp: Long) =
        activityLogger.write {
            insert(ActivityLogEntity(type = type, title = title, conversationKey = conversationKey, timestamp = timestamp))
        }
}
