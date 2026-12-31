package com.example.triqx

import com.example.triqx.data.local.ActivityLogDao
import com.example.triqx.data.local.ActivityLogEntity
import com.example.triqx.data.local.ActivityType
import com.example.triqx.data.local.Converters
import com.example.triqx.data.local.ConversationDao
import com.example.triqx.data.local.ConversationEntity
import com.example.triqx.data.local.NotificationDao
import com.example.triqx.data.local.NotificationEntity
import com.example.triqx.data.repository.ActivityLogger
import com.example.triqx.data.repository.OutgoingReplyRecorder
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class OutgoingReplyRecorderTest {

    private val history = mutableListOf<NotificationEntity>()
    private val conversations = mutableMapOf<String, ConversationEntity>()
    private val activity = mutableListOf<ActivityType>()

    // Only the calls the recorder makes are answered.
    private inline fun <reified T> fake(crossinline answer: (String, Array<Any?>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
            answer(method.name, args)
        } as T

    private val recorder = OutgoingReplyRecorder(
        notificationDao = fake<NotificationDao> { name, args ->
            check(name == "insertNotification")
            history.add(args[0] as NotificationEntity)
        },
        conversationDao = fake<ConversationDao> { name, args ->
            when (name) {
                "findConversationByKey" -> conversations[args[0]]
                "upsertPreservingAiSettings" -> (args[0] as ConversationEntity).let { conversations.put(it.conversationKey, it) }
                else -> error(name)
            }
        },
        activityLogger = ActivityLogger(fake<ActivityLogDao> { name, args ->
            check(name == "insert")
            activity.add((args[0] as ActivityLogEntity).type)
        }),
        gson = Gson()
    )

    private fun send(chat: String, text: String, sent: Boolean = true) = runBlocking {
        recorder.record(chat, "com.whatsapp", text, sent, "key", null, null, null, "Asha")
    }

    @Test
    fun sameReplyTwiceInOneChatIsSavedOnce() {
        send("chatA", "Ok")
        send("chatA", "Ok")

        assertEquals(1, history.size)
        assertEquals(1, conversations.getValue("chatA").messages.size)
    }

    @Test
    fun sendingACopiedReplyMarksItAsSent() {
        send("chatA", "Ok", sent = false)
        assertTrue(conversations.getValue("chatA").messages.single().copiedOnly)

        send("chatA", "Ok", sent = true)
        assertFalse(conversations.getValue("chatA").messages.single().copiedOnly)

        send("chatA", "Ok", sent = false)
        assertFalse(conversations.getValue("chatA").messages.single().copiedOnly)
        assertEquals(1, history.size)
        assertEquals(listOf(ActivityType.ReplyCopied, ActivityType.ReplySent), activity)
    }

    @Test
    fun repliesSavedByOlderVersionsCountAsSent() {
        val old = """[{"senderName":"You","bodyText":"Ok","timestamp":1,"isFromYou":true}]"""
        assertFalse(Converters().toChatMessageList(old).single().copiedOnly)
    }

    @Test
    fun sameReplyInTwoChatsIsSavedInBoth() {
        send("chatA", "Ok")
        send("chatB", "Ok")

        assertEquals(2, history.size)
        assertEquals("Ok", conversations.getValue("chatB").messages.single().bodyText)
    }

    @Test
    fun quoteMarksKeepTheStoredJsonValid() {
        val text = "He said \"yes\"\nok \\ fine"
        send("chatA", text)

        assertEquals(text, JsonParser.parseString(history.single().rawJson).asJsonObject["text"].asString)
    }
}
