package com.example.triqx.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ActivityType {
    TaskAdded, TaskUpdated, TaskClosedByTriqx, TaskDone, TaskDismissed, ReplySent, ReplyCopied
}

/** One thing that Triqx or the user did, shown on the Activity screen. */
@Entity(tableName = "activity_log")
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val type: ActivityType,
    val title: String,                       // Task title or chat name, never the text of a reply
    val obligationId: Long? = null,
    val conversationKey: String? = null,
    val timestamp: Long
)
