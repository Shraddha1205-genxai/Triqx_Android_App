package com.example.triqx.data.local

import android.app.Notification
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reply actions of recent notifications, keyed by the universal conversationKey
 * (e.g. "com.whatsapp_919876543210@s.whatsapp.net").
 *
 * Kept in memory only: an action holds a PendingIntent, a live system handle that Android does not allow
 * to be written to disk. After a restart the notification listener fills this again from the notifications
 * that are still showing; replies to other chats are copied instead of sent.
 */
@Singleton
class ReplyActionStore @Inject constructor() {

    private val actions = ConcurrentHashMap<String, Notification.Action>()

    fun put(conversationKey: String, action: Notification.Action) {
        actions[conversationKey] = action
    }

    fun get(conversationKey: String): Notification.Action? = actions[conversationKey]

    fun canReply(conversationKey: String): Boolean = actions.containsKey(conversationKey)

    fun clear() = actions.clear()
}
