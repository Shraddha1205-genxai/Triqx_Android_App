package com.example.triqx.data.repository

import android.util.Log
import com.example.triqx.data.local.ActivityLogDao
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/** Changes the activity log. A failure is only noted, so it never breaks what the user was doing. */
class ActivityLogger @Inject constructor(private val activityLogDao: ActivityLogDao) {

    suspend fun write(change: suspend ActivityLogDao.() -> Unit) {
        try {
            activityLogDao.change()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("ActivityLogger", "Activity log not updated: ${e.message}")
        }
    }
}
