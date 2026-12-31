package com.example.triqx.service

import android.app.Notification
import android.app.Person
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.triqx.data.local.AppDao
import com.example.triqx.data.local.ChatMessage
import com.example.triqx.data.local.ContactDao
import com.example.triqx.data.local.ContactEntity
import com.example.triqx.data.local.ConversationDao
import com.example.triqx.data.local.ConversationEntity
import com.example.triqx.data.local.NotificationDao
import com.example.triqx.data.local.NotificationEntity
import com.example.triqx.data.local.ReplyActionStore
import com.example.triqx.data.remote.ai.PriorityAiManager
import com.example.triqx.data.repository.OpenAiRepository
import com.example.triqx.service.email.EmailProvider
import com.example.triqx.utils.ContactMatcher
import com.example.triqx.utils.EmailUtils
import com.google.gson.GsonBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

internal val NON_MESSAGE_CATEGORIES = setOf(
    Notification.CATEGORY_CALL,
    Notification.CATEGORY_MISSED_CALL,
    Notification.CATEGORY_PROGRESS,
    Notification.CATEGORY_SERVICE,
    Notification.CATEGORY_TRANSPORT,
    Notification.CATEGORY_ALARM,
    Notification.CATEGORY_ERROR
)

/**
 * Service responsible for intercepting system notifications.
 * Automatically persists reply actions to ReplyActionStore (L1 RAM + L2 Disk),
 * stores conversation data in Room, and generates AI smart replies.
 */
@AndroidEntryPoint
class TriqxNotificationListenerService : NotificationListenerService() {

    companion object {
        private const val TAG = "TriqxReply"
        private val HISTORY_RETENTION_MS = TimeUnit.DAYS.toMillis(7)

        var instance: TriqxNotificationListenerService? = null
            private set

        val isConnected = MutableStateFlow(false)
    }

    @Inject lateinit var notificationDao: NotificationDao
    @Inject lateinit var conversationDao: ConversationDao
    @Inject lateinit var appDao: AppDao
    @Inject lateinit var contactDao: ContactDao
    @Inject lateinit var openAiRepository: OpenAiRepository
    @Inject lateinit var priorityAiManager: PriorityAiManager
    @Inject lateinit var replyActionStore: ReplyActionStore
    @Inject lateinit var emailAccountStore: com.example.triqx.data.local.EmailAccountStore
    @Inject lateinit var mapperRegistry: com.example.triqx.service.mapper.NotificationMapperRegistry
    @Inject lateinit var userSessionManager: com.example.triqx.data.local.UserSessionManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gson = GsonBuilder()
        .setPrettyPrinting()
        .serializeNulls()
        .create()

    // =============================
    // Lifecycle Methods
    // =============================

    override fun onCreate() {
        super.onCreate()
        instance = this
        Log.i(TAG, "TriqxNotificationListenerService created.")
    }

    override fun onDestroy() {
        instance = null
        isConnected.value = false
        super.onDestroy()
        Log.i(TAG, "TriqxNotificationListenerService destroyed.")
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        isConnected.value = true
        Log.i(TAG, "Notification Listener Connected! Indexing active notifications...")

        serviceScope.launch {
            try {
                notificationDao.deleteOlderThan(System.currentTimeMillis() - HISTORY_RETENTION_MS)
            } catch (e: Exception) {
                Log.e(TAG, "Error deleting old notification history: ${e.message}", e)
            }
        }

        serviceScope.launch {
            if (!userSessionManager.isLoggedIn.value) {
                Log.d(TAG, "User is logged out. Skipping active notification indexing.")
                return@launch
            }
            try {
                val priorityContacts = contactDao.getAllContacts().first()
                activeNotifications?.forEach { sbn ->
                    val isImportant = appDao.isAppImportant(sbn.packageName).first()
                    val ex = sbn.notification.extras
                    // getCharSequence: titles are often Spannable, so getString() silently returned null
                    val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                    val isContact = ContactMatcher.findBestMatch(
                        contacts = priorityContacts,
                        title = title,
                        text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                    ) != null

                    if (isImportant || isContact) {
                        extractReplyAction(sbn.notification)?.let { action ->
                            val parsed = mapperRegistry.getMapper(sbn.packageName).parse(sbn, null, null)
                            val conversationKey = computeConversationKey(sbn.packageName, parsed.chatTag)
                            replyActionStore.put(conversationKey, action)
                            Log.d(TAG, "Indexed reply action for $conversationKey")
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error indexing active notifications: ${e.message}", e)
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        isConnected.value = false
        Log.w(TAG, "Notification Listener Disconnected")
    }

    // =============================
    // Universal Reply Execution (1-Stage)
    // =============================

    /**
     * Determines if a given conversation has an available reply action.
     */
    fun canReply(conversationKey: String, notificationKey: String? = null): Boolean {
        if (!userSessionManager.isLoggedIn.value) return false
        if (EmailProvider.isEmailConversation(conversationKey) && (emailAccountStore.isGmailConnected() || emailAccountStore.isOutlookConnected())) return true
        if (replyActionStore.canReply(conversationKey)) return true
        if (notificationKey != null && activeNotifications?.any { it.key == notificationKey && hasReplyAction(it.notification) } == true) return true
        return findActionInActiveByConversationKey(conversationKey) != null
    }

    /**
     * Sends a reply using the unified ReplyActionStore.
     */
    fun sendReply(
        conversationKey: String,
        message: String,
        notificationKey: String? = null
    ): Boolean {
        if (!userSessionManager.isLoggedIn.value) {
            Log.w(TAG, "User is logged out. Aborting reply dispatch.")
            return false
        }
        Log.i(TAG, "===> Attempting to send reply: \"$message\" for key='$conversationKey'")

        // 1. Retrieve action from unified store (checks RAM first, then Disk)
        val action = replyActionStore.get(conversationKey)
            ?: (notificationKey?.let { findActionInActive(it) })
            ?: findActionInActiveByConversationKey(conversationKey)

        if (action == null) {
            Log.e(TAG, "No reply action found for conversationKey='$conversationKey'")
            return false
        }

        val remoteInputs = action.remoteInputs
        if (remoteInputs.isNullOrEmpty()) {
            Log.e(TAG, "Reply action found ('${action.title}') but remoteInputs is null or empty")
            return false
        }

        // 2. Inject message text into RemoteInput slots
        val intent = Intent()
        val bundle = Bundle()
        for (remoteInput in remoteInputs) {
            bundle.putCharSequence(remoteInput.resultKey, message)
        }
        RemoteInput.addResultsToIntent(remoteInputs, intent, bundle)

        // 3. Dispatch the PendingIntent
        return try {
            action.actionIntent.send(this, 0, intent)
            Log.i(TAG, "<=== SUCCESS: Reply PendingIntent dispatched successfully ($conversationKey)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "<=== ERROR: Exception sending reply PendingIntent: ${e.message}", e)
            false
        }
    }

    private fun hasReplyAction(notification: Notification): Boolean {
        return extractReplyAction(notification) != null
    }

    private fun findActionInActive(notificationKey: String): Notification.Action? {
        val sbn = activeNotifications?.find { it.key == notificationKey } ?: return null
        return extractReplyAction(sbn.notification)
    }

    private fun findActionInActiveByConversationKey(conversationKey: String): Notification.Action? {
        val active = activeNotifications ?: return null
        for (sbn in active) {
            val tag = extractTagFromKey(sbn.key) ?: sbn.notification.extras.getString(Notification.EXTRA_TITLE)?.trim() ?: "default"
            if (computeConversationKey(sbn.packageName, tag) == conversationKey) {
                val action = extractReplyAction(sbn.notification)
                if (action != null) return action
            }
        }
        return null
    }

    fun extractReplyAction(notification: Notification): Notification.Action? {
        // 1. Direct notification actions
        notification.actions?.forEach { action ->
            if (action.remoteInputs != null && action.remoteInputs.isNotEmpty()) {
                return action
            }
        }

        // 2. WearableExtender actions (WhatsApp, Telegram, Signal, etc.)
        try {
            val wearable = Notification.WearableExtender(notification)
            wearable.actions?.forEach { action ->
                if (action.remoteInputs != null && action.remoteInputs.isNotEmpty()) {
                    return action
                }
            }
        } catch (_: Exception) {}

        // 3. Raw Android Wearable Extension Bundle
        try {
            val wearableBundle = notification.extras.getBundle("android.wearable.EXTENSIONS")
            if (wearableBundle != null) {
                @Suppress("DEPRECATION")
                val actionsList = wearableBundle.getParcelableArrayList<Notification.Action>("actions")
                actionsList?.forEach { action ->
                    if (action.remoteInputs != null && action.remoteInputs.isNotEmpty()) {
                        return action
                    }
                }
            }
        } catch (_: Exception) {}

        return null
    }

    fun dismissNotification(notificationKey: String) {
        try {
            cancelNotification(notificationKey)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun dismissNotifications(notificationKeys: List<String>) {
        try {
            notificationKeys.forEach { cancelNotification(it) }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun dismissAllActiveNotifications() {
        try {
            cancelAllNotifications()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // =============================
    // Notification Posted Handler
    // =============================

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!userSessionManager.isLoggedIn.value) {
            Log.d(TAG, "User is logged out. Ignoring incoming notification.")
            return
        }
        if (sbn.packageName == applicationContext.packageName) return
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (sbn.notification.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return
        if (sbn.notification.category in NON_MESSAGE_CATEGORIES) return

        val notification = sbn.notification
        val packageName = sbn.packageName
        val extras = notification.extras

        // Ignore progress bar notifications (file uploads, downloads, backups)
        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val isIndeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        if (progressMax > 0 || isIndeterminate) return
        val title = extras.getString(Notification.EXTRA_CONVERSATION_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            ?: extras.getCharSequence("android.title.big")?.toString()?.trim()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()

        // --- 1. SENDER EXTRACTION (Email & Lookup URI) ---
        val emailSet = mutableSetOf<String>()
        val uriSet = mutableSetOf<String>()

        @Suppress("DEPRECATION")
        extras.getParcelable<Person>(Notification.EXTRA_MESSAGING_PERSON)?.let { p ->
            p.uri?.let {
                if (it.startsWith("mailto:")) emailSet.add(it.substringAfter("mailto:").trim())
                if (it.startsWith("content://com.android.contacts/")) uriSet.add(it)
            }
        }

        @Suppress("DEPRECATION")
        extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.forEach { msg ->
            (msg as? Bundle)?.let { b ->
                b.getParcelable<Person>(Notification.EXTRA_MESSAGING_PERSON)?.let { p ->
                    p.uri?.let {
                        if (it.startsWith("mailto:")) emailSet.add(it.substringAfter("mailto:").trim())
                        if (it.startsWith("content://com.android.contacts/")) uriSet.add(it)
                    }
                }
            }
        }

        @Suppress("DEPRECATION")
        extras.getParcelableArrayList<Person>(Notification.EXTRA_PEOPLE_LIST)?.forEach { p ->
            p.uri?.let {
                if (it.startsWith("mailto:")) emailSet.add(it.substringAfter("mailto:").trim())
                if (it.startsWith("content://com.android.contacts/")) uriSet.add(it)
            }
        }

        @Suppress("DEPRECATION")
        extras.getStringArray(Notification.EXTRA_PEOPLE)?.forEach { p ->
            if (p.startsWith("mailto:")) emailSet.add(p.substringAfter("mailto:").trim())
            if (p.startsWith("content://com.android.contacts/")) uriSet.add(p)
        }

        @Suppress("DEPRECATION")
        extras.getStringArrayList("android.people")?.forEach { p ->
            if (p.startsWith("mailto:")) emailSet.add(p.substringAfter("mailto:").trim())
            if (p.startsWith("content://com.android.contacts/")) uriSet.add(p)
        }

        // Who sent the NEWEST message (MessagingStyle). Used for VIP matching in group chats.
        val latestSenderNames = mutableListOf<String>()
        @Suppress("DEPRECATION")
        (extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.lastOrNull() as? Bundle)?.let { b ->
            b.getCharSequence("sender")?.toString()?.takeIf { it.isNotBlank() }?.let { latestSenderNames.add(it) }
            b.getParcelable<Person>("sender_person")?.name?.toString()?.takeIf { it.isNotBlank() }?.let { latestSenderNames.add(it) }
        }

        val senderEmail = if (emailSet.isNotEmpty()) emailSet.firstOrNull { it.isNotBlank() } else null
        val contactLookupUri = if (uriSet.isNotEmpty()) uriSet.first() else null

        if (title.isNullOrEmpty() && text.isNullOrEmpty() && bigText.isNullOrEmpty()) return

        val timestamp = System.currentTimeMillis()

        // --- 2. COMPREHENSIVE JSON SNAPSHOT ---
        val rawJson = try {
            val root = mutableMapOf<String, Any?>()
            root["packageName"] = packageName
            root["postTime"] = sbn.postTime
            root["id"] = sbn.id
            root["tag"] = sbn.tag
            root["groupKey"] = sbn.groupKey
            root["key"] = sbn.key
            root["isClearable"] = sbn.isClearable
            root["isOngoing"] = sbn.isOngoing
            root["channelId"] = notification.channelId
            root["category"] = notification.category
            @Suppress("DEPRECATION")
            root["priority"] = notification.priority
            root["visibility"] = notification.visibility
            root["when"] = notification.`when`
            root["subText"] = subText

            val flagList = mutableListOf<String>()
            if (notification.flags and Notification.FLAG_ONGOING_EVENT != 0) flagList.add("ONGOING")
            if (notification.flags and Notification.FLAG_NO_CLEAR != 0) flagList.add("NO_CLEAR")
            if (notification.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) flagList.add("FOREGROUND")
            root["flags"] = flagList

            root["actions"] = notification.actions?.map { action ->
                mapOf("title" to action.title?.toString(), "remoteInputs" to (action.remoteInputs?.size ?: 0))
            }

            val ranking = Ranking()
            if (currentRanking.getRanking(sbn.key, ranking)) {
                root["importance"] = ranking.importance
                root["isAmbient"] = ranking.isAmbient
                root["matchesInterruptionFilter"] = ranking.matchesInterruptionFilter()
                root["canBubble"] = ranking.canBubble()
            }

            root["extras"] = deepExtract(extras)
            gson.toJson(root)
        } catch (e: Exception) {
            "Error: ${e.message}"
        }

        serviceScope.launch {
            val isImportantApp = appDao.isAppImportant(packageName).first()

            // Check if notification traces back to a priority contact.
            // Scored, whole-word / exact-identifier matching (see ContactMatcher) instead of the old
            // substring checks that matched "Raj" inside "Rajesh" or any message merely mentioning a VIP.
            val priorityContacts = contactDao.getAllContacts().first()
            val contactMatch = ContactMatcher.findBestMatch(
                contacts = priorityContacts,
                title = title,
                text = text,
                senderNames = latestSenderNames,
                senderEmails = emailSet,
                contactLookupUris = uriSet
            )
            val matchedContact = contactMatch?.contact
            if (contactMatch != null) {
                Log.d(TAG, "VIP match: contactId=${contactMatch.contact.id} via ${contactMatch.reason} (score ${contactMatch.score})")
            }
            val isFromPriorityContact = (matchedContact != null)

            // --- GUARD: HISTORY, CONVERSATIONS, SMART REPLIES & REPLY ACTIONS ONLY FOR ALLOWED APPS OR VIP CONTACTS ---
            if (!isImportantApp && !isFromPriorityContact) {
                return@launch
            }

            // --- 1. PARSE NOTIFICATION VIA MODULAR APP MAPPER ---
            val parsed = mapperRegistry.getMapper(packageName).parse(sbn, rawJson, matchedContact)
            val conversationKey = computeConversationKey(packageName, parsed.chatTag)

            val isFromYou = parsed.isFromYou

            val senderName = if (isFromYou) {
                "You"
            } else if (parsed.individualSender.isNotBlank()) {
                parsed.individualSender
            } else {
                parsed.conversationTitle
            }
            val cleanSubText = if (EmailProvider.isEmailPackage(packageName)) parsed.subText else null
            val cleanReceiver = EmailUtils.cleanEmail(parsed.receiverIdentifier)
            val resolvedSenderEmail = EmailUtils.cleanEmail(parsed.senderIdentifier)
                ?: (EmailUtils.cleanEmail(senderEmail)?.takeIf { cleanReceiver == null || !it.equals(cleanReceiver, ignoreCase = true) })
                ?: matchedContact?.primaryEmail

            val persistentMediaUri = com.example.triqx.utils.LocalMediaCache.cacheMediaToFile(
                context = applicationContext,
                sourceUriString = parsed.mediaUri
            )

            // --- 2. RECORD CLEAN NOTIFICATION IN NotificationDao (FOR DEBUG TAB & HISTORY) ---
            val existing = notificationDao.getLatestMatching(packageName, senderName, parsed.bodyText)
            if (existing != null && (timestamp - existing.timestamp < 60 * 60 * 1000L || existing.notificationKey == sbn.key)) {
                notificationDao.updateTimestampAndJson(existing.id, timestamp, rawJson)
            } else {
                notificationDao.insertNotification(
                    NotificationEntity(
                        packageName = packageName,
                        title = senderName,
                        text = parsed.bodyText,
                        senderEmail = resolvedSenderEmail,
                        contactLookupUri = contactLookupUri,
                        rawJson = rawJson,
                        notificationKey = sbn.key,
                        timestamp = timestamp,
                        mediaUri = persistentMediaUri,
                        mediaType = parsed.mediaType
                    )
                )
            }

            // --- 4. PERSIST ACTION TO UNIFIED STORE ---
            val extractedReplyAction = extractReplyAction(notification)
            if (extractedReplyAction != null) {
                replyActionStore.put(conversationKey, extractedReplyAction)
            }

            // --- 5. UPDATE CONVERSATION ENTITY IN ROOM ---
            if (!isFromYou) {
                val currentConversation = conversationDao.findConversationByKey(conversationKey)

                val newChatMessage = ChatMessage(
                    senderName = senderName,
                    subText = cleanSubText,
                    bodyText = parsed.bodyText,
                    timestamp = timestamp,
                    isFromYou = isFromYou,
                    mediaUri = persistentMediaUri,
                    mediaType = parsed.mediaType
                )

                val updatedMessages = ((currentConversation?.messages ?: emptyList()) + newChatMessage)
                    .sortedByDescending { it.timestamp }
                    .distinctBy { "${it.senderName}_${it.bodyText}_${it.timestamp / 1000}" }

                val cleanSender = EmailUtils.cleanEmail(resolvedSenderEmail)
                    ?: matchedContact?.primaryPhone
                    ?: EmailUtils.cleanEmail(currentConversation?.senderIdentifier)
                    ?: currentConversation?.senderIdentifier
                val finalReceiver = cleanReceiver
                    ?: EmailUtils.cleanEmail(currentConversation?.receiverIdentifier)

                val entityToSave = ConversationEntity(
                    conversationKey = conversationKey,
                    packageName = packageName,
                    contactId = matchedContact?.id ?: currentConversation?.contactId,
                    title = parsed.conversationTitle,
                    senderIdentifier = cleanSender,
                    receiverIdentifier = finalReceiver,
                    messages = updatedMessages,
                    latestTimestamp = timestamp,
                    latestNotificationKey = sbn.key,
                    customPrompt = currentConversation?.customPrompt,
                    replyCount = currentConversation?.replyCount
                )
                conversationDao.upsertPreservingAiSettings(entityToSave)

                Log.i(TAG, "===> [CONVERSATION TABLE UPSERT] key='${entityToSave.conversationKey}', title='${entityToSave.title}', sender='${newChatMessage.senderName}', isFromYou=${newChatMessage.isFromYou}, subText='${newChatMessage.subText}', body='${newChatMessage.bodyText}', totalMsgs=${updatedMessages.size}")

                val chatTitle = parsed.conversationTitle

                // --- 6. TRIGGER ASSISTANT NOTIFICATION & PRIORITY OBLIGATION EXTRACTION ---
                if (parsed.bodyText.isNotBlank()) {
                    // Extract priority obligations (bills, deadlines, promises) using AI Core concurrently
                    serviceScope.launch {
                        try {
                            priorityAiManager.extractAndSaveObligations(
                                conversationKey = conversationKey,
                                conversationTitle = chatTitle,
                                packageName = packageName,
                                messages = updatedMessages
                            )
                        } catch (e: Exception) {
                            Log.w(TAG, "Priority extraction error for '$conversationKey': ${e.message}")
                        }
                    }

                    Log.i(TAG, "===> [ASSISTANT FLOW] 1. Message saved in conversation. Calling AI replies API for '$conversationKey'...")
                    val smartReplies = openAiRepository.getOrGenerateReplies(conversationKey, chatTitle, updatedMessages)
                    Log.i(TAG, "===> [ASSISTANT FLOW] 2. Received & saved ${smartReplies.size} replies. Posting assistant notification...")

                    TriqxAssistantNotificationManager.postOrUpdateAssistantNotification(
                        context = applicationContext,
                        groupKey = conversationKey,
                        contactOrTitle = chatTitle,
                        packageName = packageName,
                        notificationKey = sbn.key,
                        contactId = matchedContact?.id ?: currentConversation?.contactId,
                        senderIdentifier = cleanSender,
                        receiverIdentifier = finalReceiver,
                        latestMessageText = parsed.bodyText,
                        timestamp = timestamp,
                        smartReplies = smartReplies
                    )
                }
            }
        }
    }

    // =============================
    // Helpers
    // =============================

    fun computeConversationKey(packageName: String, chatTag: String): String {
        return "${packageName}_$chatTag"
    }

    private fun deepExtract(bundle: Bundle?): Map<String, Any?> {
        if (bundle == null) return emptyMap()
        val map = mutableMapOf<String, Any?>()
        for (key in bundle.keySet()) {
            @Suppress("DEPRECATION")
            val value = bundle.get(key)
            map[key] = processValue(value)
        }
        return map
    }

    private fun processValue(value: Any?): Any? {
        return when (value) {
            is Bundle -> deepExtract(value)
            is Person -> mapOf("name" to value.name?.toString(), "uri" to value.uri, "key" to value.key)
            is Array<*> -> value.map { processValue(it) }
            is List<*> -> value.map { processValue(it) }
            is CharSequence -> value.toString()
            is Int, is Long, is Boolean, is Double, is Float -> value
            else -> value?.toString()
        }
    }

    private fun extractTagFromJson(rawJson: String?): String? {
        if (rawJson.isNullOrBlank()) return null
        return try {
            val obj = com.google.gson.JsonParser.parseString(rawJson).asJsonObject
            if (obj.has("tag") && !obj.get("tag").isJsonNull) {
                val tag = obj.get("tag").asString
                if (!tag.isNullOrBlank() && tag != "null") tag else null
            } else null
        } catch (_: Exception) {
            null
        }
    }

    private fun extractTagFromKey(notificationKey: String): String? {
        val keyParts = notificationKey.split('|')
        if (keyParts.size >= 4) {
            val tag = keyParts[3]
            if (tag.isNotBlank() && tag != "null") return tag
        }
        return null
    }
}
