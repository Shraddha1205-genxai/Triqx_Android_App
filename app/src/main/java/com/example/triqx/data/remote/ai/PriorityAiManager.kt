package com.example.triqx.data.remote.ai

import android.util.Log
import com.example.triqx.data.local.ChatMessage
import com.example.triqx.data.local.ObligationDao
import com.example.triqx.data.local.ObligationEntity
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Extracts obligations through the backend.
 * Handles deduplication and persistence to ObligationDao.
 */
@Singleton
class PriorityAiManager @Inject constructor(
    private val backendPriorityAiService: BackendPriorityAiService,
    private val obligationDao: ObligationDao
) {

    companion object {
        private const val TAG = "PriorityAiManager"
    }

    /**
     * Extracts obligations from recent conversation messages and saves new items to Room.
     * Prevents duplicate insertions if a matching obligation already exists.
     */
    suspend fun extractAndSaveObligations(
        conversationKey: String,
        conversationTitle: String,
        packageName: String,
        messages: List<ChatMessage>
    ): List<ObligationEntity> {
        Log.i(TAG, "===> [PRIORITY EXTRACTION STARTED] key='$conversationKey', title='$conversationTitle', pkg='$packageName', msgs=${messages.size}")
        val extracted = try {
            backendPriorityAiService.extractObligations(
                conversationKey = conversationKey,
                conversationTitle = conversationTitle,
                packageName = packageName,
                messages = messages
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error extracting obligations: ${e.message}", e)
            emptyList()
        }

        if (extracted.isEmpty()) {
            Log.i(TAG, "===> [PRIORITY EXTRACTION FINISHED] No obligations identified for key '$conversationKey'")
            return emptyList()
        }

        // Fetch currently active obligations for this conversation to prevent duplicate cards
        val existingActive = obligationDao.getActiveByConversationKey(conversationKey)

        val newlySaved = mutableListOf<ObligationEntity>()
        for (item in extracted) {
            val isDuplicate = existingActive.any { existing ->
                existing.title.equals(item.title, ignoreCase = true) ||
                (existing.amount != null && existing.amount == item.amount && existing.category == item.category)
            }

            if (!isDuplicate) {
                val insertedId = obligationDao.insert(item)
                val savedItem = item.copy(id = insertedId)
                newlySaved.add(savedItem)
                Log.i(TAG, "===> [PRIORITY OBLIGATION SAVED]: '${item.title}' (ID: $insertedId, Urgency: ${item.urgency.name})")
            } else {
                Log.d(TAG, "Skipping duplicate obligation '${item.title}' for key '$conversationKey'")
            }
        }

        Log.i(TAG, "===> [PRIORITY EXTRACTION FINISHED] key='$conversationKey', totalExtracted=${extracted.size}, newlySaved=${newlySaved.size}")
        return newlySaved
    }
}
