package com.example.triqx.service

import android.app.Notification
import android.app.Person
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.triqx.data.local.ActivityLogDao
import com.example.triqx.data.local.AppDao
import com.example.triqx.data.local.ContactDao
import com.example.triqx.data.local.NotificationDao
import com.example.triqx.data.local.ReplyActionStore
import com.example.triqx.service.email.EmailProvider
import com.example.triqx.utils.ContactMatcher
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
        private val ACTIVITY_RETENTION_MS = TimeUnit.DAYS.toMillis(30)

        var instance: TriqxNotificationListenerService? = null
            private set

        val isConnected = MutableStateFlow(false)
    }

    @Inject lateinit var notificationDao: NotificationDao
    @Inject lateinit var activityLogDao: ActivityLogDao
    @Inject lateinit var appDao: AppDao
    @Inject lateinit var contactDao: ContactDao
    @Inject lateinit var incomingMessageProcessor: IncomingMessageProcessor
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
                activityLogDao.deleteOlderThan(System.currentTimeMillis() - ACTIVITY_RETENTION_MS)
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

        val incoming = IncomingNotification(
            sbn = sbn,
            title = title,
            text = text,
            senderEmail = senderEmail,
            contactLookupUri = contactLookupUri,
            senderEmails = emailSet,
            contactLookupUris = uriSet,
            latestSenderNames = latestSenderNames,
            rawJson = rawJson,
            replyAction = extractReplyAction(notification),
            timestamp = timestamp
        )
        serviceScope.launch { incomingMessageProcessor.process(incoming) }
    }

    // =============================
    // Helpers
    // =============================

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
