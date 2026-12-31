package com.example.triqx.data.repository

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

/** Saves a reply the user sent to the notification history and to its conversation. */
class OutgoingReplyRecorder @Inject constructor(
    private val notificationDao: NotificationDao,
    private val conversationDao: ConversationDao,
    private val gson: Gson
) {

    companion object {
        private const val REPEAT_WINDOW_MS = 15_000L
    }

    /** Skips a reply with the same text recorded in the same conversation within the last 15 seconds. */
    suspend fun record(
        conversationKey: String,
        packageName: String,
        replyText: String,
        notificationKey: String,
        contact: ContactEntity?,
        senderIdentifier: String?,
        receiverIdentifier: String?,
        fallbackTitle: String?
    ) {
        val timestamp = System.currentTimeMillis()
        val current = conversationDao.findConversationByKey(conversationKey)
        val messages = current?.messages ?: emptyList()

        val isRepeat = messages.any {
            it.isFromYou && it.bodyText == replyText && timestamp - it.timestamp < REPEAT_WINDOW_MS
        }
        if (isRepeat) return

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
            isFromYou = true
        )

        conversationDao.upsertPreservingAiSettings(
            ConversationEntity(
                conversationKey = conversationKey,
                packageName = packageName,
                contactId = contact?.id ?: current?.contactId,
                title = current?.title ?: fallbackTitle ?: packageName,
                senderIdentifier = EmailUtils.cleanEmail(senderIdentifier) ?: current?.senderIdentifier,
                receiverIdentifier = EmailUtils.cleanEmail(receiverIdentifier) ?: current?.receiverIdentifier,
                messages = (messages + chatMessage).sortedByDescending { it.timestamp },
                latestTimestamp = timestamp,
                latestNotificationKey = notificationKey,
                customPrompt = current?.customPrompt,
                replyCount = current?.replyCount
            )
        )
    }
}
