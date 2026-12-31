package com.example.triqx

import com.example.triqx.ui.components.addTyped
import com.example.triqx.ui.components.looksLikeEmail
import com.example.triqx.ui.components.looksLikePhone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddTypedTest {

    private val saved = listOf("a@example.com")

    @Test
    fun nothingTypedKeepsTheList() {
        assertEquals(saved, addTyped(saved, "  ", ::looksLikeEmail))
    }

    @Test
    fun validTextIsAddedTrimmed() {
        assertEquals(saved + "b@example.com", addTyped(saved, " b@example.com ", ::looksLikeEmail))
        assertEquals(listOf("+1 555 0100"), addTyped(emptyList(), "+1 555 0100", ::looksLikePhone))
    }

    @Test
    fun repeatedTextIsNotAddedTwice() {
        assertEquals(saved, addTyped(saved, "a@example.com", ::looksLikeEmail))
    }

    @Test
    fun invalidTextIsAnError() {
        assertNull(addTyped(saved, "not an email", ::looksLikeEmail))
        assertNull(addTyped(emptyList(), "123", ::looksLikePhone))
    }
}
