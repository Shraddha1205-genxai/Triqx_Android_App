package com.example.triqx.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        ContactEntity::class,
        AppEntity::class,
        NotificationEntity::class,
        ConversationEntity::class,
        ObligationEntity::class,
        ActivityLogEntity::class
    ],
    version = 15,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun contactDao(): ContactDao
    abstract fun appDao(): AppDao
    abstract fun notificationDao(): NotificationDao
    abstract fun conversationDao(): ConversationDao
    abstract fun obligationDao(): ObligationDao
    abstract fun activityLogDao(): ActivityLogDao
}
