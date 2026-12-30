package com.example.triqx

import com.example.triqx.ui.components.ChatTime
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class ChatTimeTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val locale = Locale.ENGLISH

    // Wednesday 21 Oct 2026, 13:00 IST
    private val now = at(2026, 10, 21, 13, 0)

    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int): Long =
        ZonedDateTime.of(y, mo, d, h, mi, 0, 0, zone).toInstant().toEpochMilli()

    private fun list(t: Long) = ChatTime.listLabel(t, now, zone, locale)
    private fun day(t: Long) = ChatTime.dayLabel(t, now, zone, locale)

    @Test
    fun listLabels() {
        assertEquals("9:05 AM", list(at(2026, 10, 21, 9, 5)))
        assertEquals("12:10 AM", list(at(2026, 10, 21, 0, 10)))
        assertEquals("Yesterday", list(at(2026, 10, 20, 23, 59)))
        assertEquals("Monday", list(at(2026, 10, 19, 8, 0)))
        assertEquals("Thursday", list(at(2026, 10, 15, 8, 0)))
        assertEquals("14 Oct", list(at(2026, 10, 14, 8, 0)))
        assertEquals("3 Jan", list(at(2026, 1, 3, 8, 0)))
        assertEquals("28 Dec 2025", list(at(2025, 12, 28, 8, 0)))
        // A slightly-future timestamp (device clock skew) still reads as today.
        assertEquals("1:05 PM", list(at(2026, 10, 21, 13, 5)))
    }

    @Test
    fun dayLabels() {
        assertEquals("Today", day(at(2026, 10, 21, 0, 1)))
        assertEquals("Yesterday", day(at(2026, 10, 20, 12, 0)))
        assertEquals("Monday", day(at(2026, 10, 19, 12, 0)))
        assertEquals("14 October", day(at(2026, 10, 14, 12, 0)))
        assertEquals("28 December 2025", day(at(2025, 12, 28, 12, 0)))
    }

    @Test
    fun bubbleTimeAndDay() {
        assertEquals("5:30 PM", ChatTime.bubbleTime(at(2025, 3, 1, 17, 30), zone, locale))
        assertEquals(ChatTime.dayOf(at(2026, 10, 20, 0, 0), zone), ChatTime.dayOf(at(2026, 10, 20, 23, 59), zone))
    }
}
