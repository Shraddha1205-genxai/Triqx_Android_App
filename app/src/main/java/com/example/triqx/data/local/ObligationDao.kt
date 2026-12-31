package com.example.triqx.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ObligationDao {

    @Query("SELECT * FROM obligations WHERE status NOT IN ('Done', 'Dismissed', 'Deleted') ORDER BY " +
            "CASE urgency WHEN 'Critical' THEN 0 WHEN 'High' THEN 1 WHEN 'Medium' THEN 2 ELSE 3 END, " +
            "dueTimestamp ASC")
    fun getActiveObligations(): Flow<List<ObligationEntity>>

    @Query("SELECT * FROM obligations WHERE status != 'Deleted' ORDER BY createdAt DESC")
    fun getAllObligations(): Flow<List<ObligationEntity>>

    @Query("SELECT * FROM obligations WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ObligationEntity?

    /** Every item of the conversation in any status, deleted ones included. */
    @Query("SELECT * FROM obligations WHERE conversationKey = :key")
    suspend fun getByConversationKey(key: String): List<ObligationEntity>

    /**
     * Reads and saves in one transaction, so an item the user closes meanwhile is not reopened.
     * Returns the saved items with their ids.
     */
    @Transaction
    suspend fun applyChanges(key: String, changes: (List<ObligationEntity>) -> List<ObligationEntity>): List<ObligationEntity> =
        changes(getByConversationKey(key)).map { it.copy(id = insert(it)) }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(obligation: ObligationEntity): Long

    @Update
    suspend fun update(obligation: ObligationEntity)

    @Query("UPDATE obligations SET status = :status, completedAt = :completedAt WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, completedAt: Long? = null)

    @Query("DELETE FROM obligations")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM obligations WHERE status NOT IN ('Done', 'Dismissed', 'Deleted')")
    fun getActiveCount(): Flow<Int>
}
