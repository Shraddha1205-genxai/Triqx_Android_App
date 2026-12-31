package com.example.triqx.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.triqx.data.local.ActivityLogDao
import com.example.triqx.data.local.ActivityLogEntity
import com.example.triqx.data.local.ConversationDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class ActivityViewModel @Inject constructor(
    activityLogDao: ActivityLogDao,
    conversationDao: ConversationDao
) : ViewModel() {

    /** Newest first; null until the first read. */
    val entries: StateFlow<List<ActivityLogEntity>?> = activityLogDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Chats that still exist, so only their entries can be opened. */
    val chatKeys: StateFlow<Set<String>> = conversationDao.getConversationKeys()
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
}
