package com.example.triqx

import android.app.Notification
import com.example.triqx.service.NON_MESSAGE_CATEGORIES
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NonMessageCategoriesTest {

    @Test
    fun callsAndMissedCallsAreSkipped() {
        assertTrue(Notification.CATEGORY_CALL in NON_MESSAGE_CATEGORIES)
        assertTrue(Notification.CATEGORY_MISSED_CALL in NON_MESSAGE_CATEGORIES)
    }

    @Test
    fun messagesAndEmailsAreKept() {
        assertFalse(Notification.CATEGORY_MESSAGE in NON_MESSAGE_CATEGORIES)
        assertFalse(Notification.CATEGORY_EMAIL in NON_MESSAGE_CATEGORIES)
    }
}
