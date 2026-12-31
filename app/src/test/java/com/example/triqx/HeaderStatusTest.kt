package com.example.triqx

import com.example.triqx.ui.components.HeaderStatus
import com.example.triqx.ui.components.headerStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderStatusTest {

    @Test
    fun saysWatchingWhenNothingIsWrong() {
        assertEquals(HeaderStatus("Watching your chats", isAlert = false), headerStatus(isWatching = true))
    }

    @Test
    fun showsOverdueTasks() {
        assertEquals(HeaderStatus("2 overdue", isAlert = true), headerStatus(isWatching = true, overdueCount = 2))
    }

    @Test
    fun lostAccessWinsOverOverdueTasks() {
        assertEquals(HeaderStatus("Not watching", isAlert = true), headerStatus(isWatching = false, overdueCount = 2))
    }
}
