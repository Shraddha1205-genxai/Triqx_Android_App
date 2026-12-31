package com.example.triqx

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.triqx.data.local.AppDatabase
import com.example.triqx.data.local.NotificationEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationDaoTest {

    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        AppDatabase::class.java
    ).build()

    @After
    fun closeDb() = db.close()

    @Test
    fun deleteOlderThanRemovesOnlyEntriesBeforeTheCutoff() = runBlocking {
        val dao = db.notificationDao()
        listOf(999L, 1000L, 1001L).forEach { time ->
            dao.insertNotification(
                NotificationEntity(
                    packageName = "com.whatsapp",
                    title = "Asha",
                    text = "at $time",
                    notificationKey = "key$time",
                    timestamp = time
                )
            )
        }

        dao.deleteOlderThan(1000L)

        assertEquals(listOf(1001L, 1000L), dao.getRecentNotificationsList().map { it.timestamp })
    }
}
