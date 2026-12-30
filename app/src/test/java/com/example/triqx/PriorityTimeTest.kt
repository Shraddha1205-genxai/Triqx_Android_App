package com.example.triqx

import com.example.triqx.ui.priority.DueBucket
import com.example.triqx.ui.priority.PriorityTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class PriorityTimeTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val locale = Locale.ENGLISH

    // Wednesday 21 Oct 2026, 10:00 IST
    private val now = at(2026, 10, 21, 10, 0)

    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int): Long =
        ZonedDateTime.of(y, mo, d, h, mi, 0, 0, zone).toInstant().toEpochMilli()

    private fun bucket(due: Long?) = PriorityTime.bucketFor(due, now, zone)
    private fun label(due: Long?) = PriorityTime.dueLabel(due, now, zone, locale)

    @Test
    fun buckets() {
        assertEquals(DueBucket.NoDate, bucket(null))
        assertEquals(DueBucket.Overdue, bucket(at(2026, 10, 21, 9, 0)))
        assertEquals(DueBucket.Today, bucket(at(2026, 10, 21, 18, 0)))
        assertEquals(DueBucket.Tomorrow, bucket(at(2026, 10, 22, 9, 0)))
        assertEquals(DueBucket.ThisWeek, bucket(at(2026, 10, 27, 9, 0)))
        assertEquals(DueBucket.Later, bucket(at(2026, 10, 28, 9, 0)))
    }

    @Test
    fun dateOnlyDueTodayIsNotOverdueUntilEndOfDay() {
        val midnightToday = at(2026, 10, 21, 0, 0)
        assertTrue(PriorityTime.isDateOnly(midnightToday, zone))
        assertFalse(PriorityTime.isOverdue(midnightToday, now, zone))
        assertEquals(DueBucket.Today, bucket(midnightToday))
        assertEquals("Due today", label(midnightToday))
        // Yesterday's date-only item became overdue at midnight, 10 hours ago.
        assertEquals("Overdue by 10 hours", label(at(2026, 10, 20, 0, 0)))
    }

    @Test
    fun labels() {
        assertEquals(null, label(null))
        assertEquals("Due in 25 min", label(at(2026, 10, 21, 10, 25)))
        assertEquals("Due today, 5:30 PM", label(at(2026, 10, 21, 17, 30)))
        assertEquals("Due tomorrow, 9:00 AM", label(at(2026, 10, 22, 9, 0)))
        assertEquals("Due tomorrow", label(at(2026, 10, 22, 0, 0)))
        assertEquals("Due Friday, 9:00 AM", label(at(2026, 10, 23, 9, 0)))
        assertEquals("Due 12 Nov", label(at(2026, 11, 12, 0, 0)))
        assertEquals("Due 5 Jan 2027, 11:00 AM", label(at(2027, 1, 5, 11, 0)))
        assertEquals("Overdue by 30 min", label(at(2026, 10, 21, 9, 30)))
        assertEquals("Overdue by 1 hour", label(at(2026, 10, 21, 9, 0)))
        assertEquals("Overdue by 2 days", label(at(2026, 10, 19, 9, 0)))
    }

    @Test
    fun relativePast() {
        fun rp(t: Long) = PriorityTime.relativePast(t, now, zone, locale)
        assertEquals("just now", rp(now - 10_000))
        assertEquals("5 min ago", rp(at(2026, 10, 21, 9, 55)))
        assertEquals("3 hours ago", rp(at(2026, 10, 21, 7, 0)))
        assertEquals("yesterday", rp(at(2026, 10, 20, 23, 0)))
        assertEquals("4 days ago", rp(at(2026, 10, 17, 12, 0)))
        assertEquals("1 Oct", rp(at(2026, 10, 1, 12, 0)))
    }

    @Test
    fun snoozeOptions() {
        val morning = PriorityTime.snoozeOptions(now, zone, locale)
        assertEquals(listOf("In 1 hour", "This evening", "Tomorrow morning", "Next week"), morning.map { it.label })
        assertEquals(at(2026, 10, 21, 11, 0), morning[0].at)
        assertEquals(at(2026, 10, 21, 18, 0), morning[1].at)
        assertEquals(at(2026, 10, 22, 9, 0), morning[2].at)
        assertEquals(at(2026, 10, 26, 9, 0), morning[3].at)

        // After 5 pm there is no "This evening".
        val evening = PriorityTime.snoozeOptions(at(2026, 10, 21, 19, 0), zone, locale)
        assertEquals(listOf("In 1 hour", "Tomorrow morning", "Next week"), evening.map { it.label })

        // On a Sunday, tomorrow morning IS next Monday, so "Next week" is not duplicated.
        val sunday = PriorityTime.snoozeOptions(at(2026, 10, 25, 10, 0), zone, locale)
        assertEquals(listOf("In 1 hour", "This evening", "Tomorrow morning"), sunday.map { it.label })
    }
}
