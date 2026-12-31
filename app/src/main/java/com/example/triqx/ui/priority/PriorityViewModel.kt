package com.example.triqx.ui.priority

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.triqx.data.local.ActivityLogEntity
import com.example.triqx.data.local.ActivityType
import com.example.triqx.data.local.ConversationDao
import com.example.triqx.data.local.ObligationDao
import com.example.triqx.data.local.ObligationEntity
import com.example.triqx.data.repository.ActivityLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PriorityViewModel @Inject constructor(
    private val obligationDao: ObligationDao,
    private val conversationDao: ConversationDao,
    private val activityLogger: ActivityLogger
) : ViewModel() {

    val activeObligations: StateFlow<List<ObligationEntity>> = obligationDao
        .getActiveObligations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allObligations: StateFlow<List<ObligationEntity>> = obligationDao
        .getAllObligations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Done and dismissed items for the "Done" tab, most recently completed first. */
    val completedObligations: StateFlow<List<ObligationEntity>> = obligationDao
        .getAllObligations()
        .map { list ->
            list.filter { it.status == "Done" || it.status == "Dismissed" }
                .sortedByDescending { it.completedAt ?: it.createdAt }
                .take(COMPLETED_LIMIT)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeCount: StateFlow<Int> = obligationDao
        .getActiveCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** Name of the chat an item came from, or null when that chat is gone. */
    suspend fun chatTitle(conversationKey: String): String? =
        conversationDao.findConversationByKey(conversationKey)?.title

    fun markDone(id: Long) = close(id, "Done", ActivityType.TaskDone)

    fun dismiss(id: Long) = close(id, "Dismissed", ActivityType.TaskDismissed)

    private fun close(id: Long, status: String, type: ActivityType) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            obligationDao.updateStatus(id, status, now)
            val item = obligationDao.getById(id) ?: return@launch
            activityLogger.write {
                insert(
                    ActivityLogEntity(
                        type = type,
                        title = item.title,
                        obligationId = id,
                        conversationKey = item.conversationKey,
                        timestamp = now
                    )
                )
            }
        }
    }

    /** Moves a done or dismissed item back to the open list (also used for Undo). */
    fun restore(id: Long) {
        viewModelScope.launch {
            obligationDao.updateStatus(id, "Pending", null)
            activityLogger.write { deleteUserClosing(id) }
        }
    }

    fun snooze(id: Long, newDueTimestamp: Long) {
        setDueTimestamp(id, newDueTimestamp)
    }

    /** Sets the due time; null clears it. Used by Snooze and its Undo. */
    fun setDueTimestamp(id: Long, dueTimestamp: Long?) {
        viewModelScope.launch {
            val obligation = obligationDao.getById(id) ?: return@launch
            obligationDao.update(obligation.copy(dueTimestamp = dueTimestamp))
        }
    }

    /** Hides the item but keeps its row, so the next message in the chat does not add it again. */
    fun delete(id: Long) {
        viewModelScope.launch {
            obligationDao.updateStatus(id, "Deleted", System.currentTimeMillis())
            activityLogger.write { deleteByObligationId(id) }
        }
    }

    /** Puts a deleted item back with its original id (Undo for delete). */
    fun reinsert(obligation: ObligationEntity) {
        viewModelScope.launch {
            obligationDao.insert(obligation)
        }
    }

    private companion object {
        const val COMPLETED_LIMIT = 100
    }
}
