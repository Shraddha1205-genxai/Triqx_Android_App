package com.example.triqx

import com.example.triqx.data.local.ConversationDao
import com.example.triqx.data.local.ConversationEntity
import com.example.triqx.data.local.NotificationDao
import com.example.triqx.data.local.NotificationEntity
import com.example.triqx.data.repository.OutgoingReplyRecorder
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy

class OutgoingReplyRecorderTest {

    private val history = mutableListOf<NotificationEntity>()
    private val conversations = mutableMapOf<String, ConversationEntity>()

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
        gson = Gson()
    )

    private fun send(chat: String, text: String) = runBlocking {
        recorder.record(chat, "com.whatsapp", text, "key", null, null, null, "Asha")
    }

    @Test
    fun sameReplyTwiceInOneChatIsSavedOnce() {
        send("chatA", "Ok")
        send("chatA", "Ok")

        assertEquals(1, history.size)
        assertEquals(1, conversations.getValue("chatA").messages.size)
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
