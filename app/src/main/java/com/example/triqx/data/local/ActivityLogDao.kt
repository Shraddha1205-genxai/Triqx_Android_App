package com.example.triqx.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityLogDao {

    @Query("SELECT * FROM activity_log ORDER BY timestamp DESC, id DESC")
    fun getAll(): Flow<List<ActivityLogEntity>>

    @Insert
    suspend fun insert(entry: ActivityLogEntity)

    /** For Undo: what the user did to the task no longer holds. */
    @Query("DELETE FROM activity_log WHERE obligationId = :obligationId AND type IN ('TaskDone', 'TaskDismissed')")
    suspend fun deleteUserClosing(obligationId: Long)

    @Query("DELETE FROM activity_log WHERE obligationId = :obligationId")
    suspend fun deleteByObligationId(obligationId: Long)

    @Query("DELETE FROM activity_log WHERE conversationKey = :conversationKey AND type IN ('ReplySent', 'ReplyCopied')")
    suspend fun deleteReplies(conversationKey: String)

    @Query("DELETE FROM activity_log WHERE type IN ('ReplySent', 'ReplyCopied')")
    suspend fun deleteAllReplies()

    @Query("DELETE FROM activity_log WHERE timestamp < :time")
    suspend fun deleteOlderThan(time: Long)
}
