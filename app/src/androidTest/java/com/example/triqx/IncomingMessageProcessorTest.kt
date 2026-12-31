package com.example.triqx

import android.app.Notification
import android.content.Context
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.triqx.data.local.AppDatabase
import com.example.triqx.data.local.AppEntity
import com.example.triqx.data.local.KeystoreTokenCipher
import com.example.triqx.data.local.ReplyActionStore
import com.example.triqx.data.local.SecureTokenStore
import com.example.triqx.data.local.UserSessionManager
import com.example.triqx.data.remote.BackendAiService
import com.example.triqx.data.remote.ai.BackendPriorityAiService
import com.example.triqx.data.remote.ai.PriorityAiManager
import com.example.triqx.data.repository.ActivityLogger
import com.example.triqx.data.repository.OpenAiRepository
import com.example.triqx.service.IncomingMessageProcessor
import com.example.triqx.service.IncomingNotification
import com.example.triqx.service.mapper.NotificationMapperRegistry
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class IncomingMessageProcessorTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val processor = createProcessor()

    private fun createProcessor(): IncomingMessageProcessor {
        val gson = Gson()
        val offline = OkHttpClient.Builder().addInterceptor { throw IOException("offline test") }.build()
        val session = UserSessionManager(
            context,
            gson,
            SecureTokenStore(context.getSharedPreferences("test_tokens", Context.MODE_PRIVATE), KeystoreTokenCipher())
        )
        val repository = OpenAiRepository(BackendAiService(offline, gson, session), db.appDao(), db.conversationDao(), session, context)
        return IncomingMessageProcessor(
            db.notificationDao(),
            db.conversationDao(),
            db.appDao(),
            db.contactDao(),
            repository,
            PriorityAiManager(BackendPriorityAiService(offline, gson, session, repository, context), db.obligationDao(), ActivityLogger(db.activityLogDao())),
            ReplyActionStore(context),
            NotificationMapperRegistry(),
            context
        )
    }

    @After
    fun closeDb() = db.close()

    private fun message(packageName: String, text: String): IncomingNotification {
        val notification = Notification.Builder(context, "test")
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle("Asha")
            .setContentText(text)
            .build()
        @Suppress("DEPRECATION")
        val sbn = StatusBarNotification(
            packageName, packageName, 1, "chat1", Process.myUid(), 0, 0,
            notification, Process.myUserHandle(), System.currentTimeMillis()
        )
        return IncomingNotification(
            sbn = sbn,
            title = "Asha",
            text = text,
            senderEmail = null,
            contactLookupUri = null,
            senderEmails = emptySet(),
            contactLookupUris = emptySet(),
            latestSenderNames = emptyList(),
            rawJson = "{}",
            replyAction = null,
            timestamp = System.currentTimeMillis()
        )
    }

    @Test
    fun messagesArrivingTogetherAreAllSaved() = runBlocking {
        db.appDao().insertApp(AppEntity("com.example.chat", "Chat"))
        val texts = (1..20).map { "message $it" }

        val jobs = texts.map { text ->
            launch(Dispatchers.IO) { processor.process(message("com.example.chat", text)) }
        }
        jobs.forEach { it.join() }

        val conversation = db.conversationDao().getAllConversations().first().single()
        assertEquals(texts.toSet(), conversation.messages.map { it.bodyText }.toSet())
        assertEquals(20, db.notificationDao().getRecentNotificationsList().size)
    }

    @Test
    fun appThatIsNotSelectedLeavesNoTrace() = runBlocking {
        processor.process(message("com.example.other", "hello"))

        assertEquals(0, db.notificationDao().getRecentNotificationsList().size)
        assertEquals(0, db.conversationDao().getAllConversations().first().size)
    }
}
