package com.example.triqx.ui.priority

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Time-based sections shown on the Priority Manager "Open" tab, in display order. */
enum class DueBucket(val label: String) {
    Overdue("Overdue"),
    Today("Today"),
    Tomorrow("Tomorrow"),
    ThisWeek("This week"),
    Later("Later"),
    NoDate("No due date")
}

/** One entry of the snooze menu: what to show and the new due time it sets. */
data class SnoozeOption(val label: String, val hint: String, val at: Long)

/**
 * Pure date/time helpers for the Priority Manager. No Android or Compose dependencies,
 * so they can be unit tested on the JVM.
 *
 * A due timestamp at exactly local midnight is treated as "date only" (the AI extracted
 * a day but no time), so it counts as due at the END of that day: an item due "today"
 * is not shown as overdue in the morning, and no "12:00 am" is displayed.
 */
object PriorityTime {

    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR

    fun isDateOnly(due: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
        Instant.ofEpochMilli(due).atZone(zone).toLocalTime() == LocalTime.MIDNIGHT

    /** The moment the item actually becomes overdue. */
    fun effectiveDue(due: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        if (isDateOnly(due, zone)) {
            Instant.ofEpochMilli(due).atZone(zone).toLocalDate()
                .plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        } else {
            due
        }

    fun isOverdue(due: Long?, now: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
        due != null && effectiveDue(due, zone) <= now

    fun bucketFor(due: Long?, now: Long, zone: ZoneId = ZoneId.systemDefault()): DueBucket {
        if (due == null) return DueBucket.NoDate
        if (isOverdue(due, now, zone)) return DueBucket.Overdue
        val days = daysBetween(now, due, zone)
        return when {
            days <= 0L -> DueBucket.Today
            days == 1L -> DueBucket.Tomorrow
            days < 7L -> DueBucket.ThisWeek
            else -> DueBucket.Later
        }
    }

    /**
     * Short human label for a due time, e.g. "Due in 25 min", "Due today, 5:30 pm",
     * "Due tomorrow", "Due Friday, 9:00 am", "Due 12 Nov", "Overdue by 2 days".
     */
    fun dueLabel(
        due: Long?,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault()
    ): String? {
        if (due == null) return null
        if (isOverdue(due, now, zone)) {
            return "Overdue by " + duration(now - effectiveDue(due, zone))
        }
        val dateOnly = isDateOnly(due, zone)
        if (!dateOnly && due - now < HOUR) {
            return "Due in ${((due - now) / MINUTE).coerceAtLeast(1)} min"
        }
        val dueAt = Instant.ofEpochMilli(due).atZone(zone)
        val time = if (dateOnly) "" else ", " + DateTimeFormatter.ofPattern("h:mm a", locale).format(dueAt)
        val days = daysBetween(now, due, zone)
        return when {
            days <= 0L -> "Due today$time"
            days == 1L -> "Due tomorrow$time"
            days < 7L -> "Due " + DateTimeFormatter.ofPattern("EEEE", locale).format(dueAt) + time
            else -> "Due " + dateLabel(dueAt, now, zone, locale) + time
        }
    }

    /** "just now", "5 min ago", "3 hours ago", "yesterday", "4 days ago", "12 Nov". */
    fun relativePast(
        then: Long,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        val diff = (now - then).coerceAtLeast(0)
        return when {
            diff < MINUTE -> "just now"
            diff < HOUR -> "${diff / MINUTE} min ago"
            diff < DAY && daysBetween(then, now, zone) == 0L -> plural(diff / HOUR, "hour") + " ago"
            daysBetween(then, now, zone) == 1L -> "yesterday"
            daysBetween(then, now, zone) < 7L -> "${daysBetween(then, now, zone)} days ago"
            else -> dateLabel(Instant.ofEpochMilli(then).atZone(zone), now, zone, locale)
        }
    }

    /**
     * Snooze choices relative to [now]: in 1 hour, this evening (only before 5 pm),
     * tomorrow morning, and next Monday morning.
     */
    fun snoozeOptions(
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault()
    ): List<SnoozeOption> {
        val n = Instant.ofEpochMilli(now).atZone(zone)
        val timeFmt = DateTimeFormatter.ofPattern("h:mm a", locale)
        val options = mutableListOf<SnoozeOption>()

        val inAnHour = n.plusHours(1)
        options += SnoozeOption("In 1 hour", timeFmt.format(inAnHour), inAnHour.toInstant().toEpochMilli())

        if (n.hour < 17) {
            val evening = n.toLocalDate().atTime(18, 0).atZone(zone)
            options += SnoozeOption("This evening", timeFmt.format(evening), evening.toInstant().toEpochMilli())
        }

        val tomorrow = n.toLocalDate().plusDays(1).atTime(9, 0).atZone(zone)
        options += SnoozeOption(
            "Tomorrow morning",
            DateTimeFormatter.ofPattern("EEE", locale).format(tomorrow) + ", " + timeFmt.format(tomorrow),
            tomorrow.toInstant().toEpochMilli()
        )

        val nextWeek = n.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atTime(9, 0).atZone(zone)
        if (nextWeek.toLocalDate() != tomorrow.toLocalDate()) {
            options += SnoozeOption(
                "Next week",
                DateTimeFormatter.ofPattern("EEE d MMM", locale).format(nextWeek),
                nextWeek.toInstant().toEpochMilli()
            )
        }
        return options
    }

    /** Calendar days from [from] to [to] in [zone] (0 = same day). */
    private fun daysBetween(from: Long, to: Long, zone: ZoneId): Long {
        val a: LocalDate = Instant.ofEpochMilli(from).atZone(zone).toLocalDate()
        val b: LocalDate = Instant.ofEpochMilli(to).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(a, b)
    }

    private fun dateLabel(at: ZonedDateTime, now: Long, zone: ZoneId, locale: Locale): String {
        val sameYear = at.year == Instant.ofEpochMilli(now).atZone(zone).year
        val pattern = if (sameYear) "d MMM" else "d MMM yyyy"
        return DateTimeFormatter.ofPattern(pattern, locale).format(at)
    }

    private fun duration(millis: Long): String = when {
        millis < HOUR -> "${(millis / MINUTE).coerceAtLeast(1)} min"
        millis < DAY -> plural(millis / HOUR, "hour")
        else -> plural(millis / DAY, "day")
    }

    private fun plural(n: Long, unit: String) = if (n == 1L) "1 $unit" else "$n ${unit}s"
}
