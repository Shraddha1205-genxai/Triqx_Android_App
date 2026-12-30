package com.example.triqx.ui.components

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Message timestamp labels, following the WhatsApp / Google Messages convention.
 * Pure java.time, so it can be unit tested on the JVM.
 */
object ChatTime {

    /**
     * Label for a conversation row on the Home list:
     * today "5:30 PM", "Yesterday", within the last week the weekday ("Monday"),
     * this year "12 Oct", older "12 Oct 2024".
     */
    fun listLabel(
        timestamp: Long,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        val days = daysAgo(timestamp, now, zone)
        val at = Instant.ofEpochMilli(timestamp).atZone(zone)
        return when {
            days <= 0L -> DateTimeFormatter.ofPattern("h:mm a", locale).format(at)
            days == 1L -> "Yesterday"
            days < 7L -> DateTimeFormatter.ofPattern("EEEE", locale).format(at)
            at.year == yearOf(now, zone) -> DateTimeFormatter.ofPattern("d MMM", locale).format(at)
            else -> DateTimeFormatter.ofPattern("d MMM yyyy", locale).format(at)
        }
    }

    /**
     * Label for the day separator inside a conversation:
     * "Today", "Yesterday", the weekday within the last week, "12 October" this year,
     * "12 October 2024" for older years.
     */
    fun dayLabel(
        timestamp: Long,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        val days = daysAgo(timestamp, now, zone)
        val at = Instant.ofEpochMilli(timestamp).atZone(zone)
        return when {
            days <= 0L -> "Today"
            days == 1L -> "Yesterday"
            days < 7L -> DateTimeFormatter.ofPattern("EEEE", locale).format(at)
            at.year == yearOf(now, zone) -> DateTimeFormatter.ofPattern("d MMMM", locale).format(at)
            else -> DateTimeFormatter.ofPattern("d MMMM yyyy", locale).format(at)
        }
    }

    /** Time shown on a message bubble ("5:30 PM"); the day separator carries the date. */
    fun bubbleTime(
        timestamp: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault()
    ): String = DateTimeFormatter.ofPattern("h:mm a", locale).format(Instant.ofEpochMilli(timestamp).atZone(zone))

    /** The local calendar day of [timestamp], used to group messages under separators. */
    fun dayOf(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()

    /** Whole calendar days from [timestamp] to [now]; 0 = today, negative = future (clock skew). */
    private fun daysAgo(timestamp: Long, now: Long, zone: ZoneId): Long =
        ChronoUnit.DAYS.between(dayOf(timestamp, zone), dayOf(now, zone))

    private fun yearOf(millis: Long, zone: ZoneId): Int = Instant.ofEpochMilli(millis).atZone(zone).year
}
