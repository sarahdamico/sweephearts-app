package com.thelaststudioonearth.sweephearts.ui.choremaker

import com.thelaststudioonearth.sweephearts.data.chores.HistoryEntry
import com.thelaststudioonearth.sweephearts.data.chores.HistoryType
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** Short descriptions shown in the Chore Maker list. English only for now, so the locale is fixed. */
object ChoreMakerText {
    private val locale = Locale.US

    /** "Every 2 weeks: Mon, Thu", "Monthly on the 10th, 20th, and last day", "Mar 15 every year", and so on. */
    fun scheduleSummary(schedule: Schedule): String = when (schedule) {
        Schedule.Once -> "One-time"
        is Schedule.EveryXDays -> if (schedule.intervalDays == 1) "Every day" else "Every ${schedule.intervalDays} days"
        is Schedule.DaysOfWeek -> {
            val weeks = if (schedule.intervalWeeks == 1) "Every week" else "Every ${schedule.intervalWeeks} weeks"
            "$weeks: ${schedule.daysOfWeek.sorted().joinToString(", ") { weekdayName(it) }}"
        }
        is Schedule.DayOfMonth ->
            if (schedule.days.isEmpty()) "Last day of the month"
            else "Monthly on the ${joinWithAnd(schedule.days.sorted().map(::ordinal) + listOfNotNull("last day".takeIf { schedule.lastDay }))}"
        is Schedule.DayOfYear -> "${monthName(schedule.month)} ${schedule.dayOfMonth} every year"
    }

    /** "a", "a and b", or "a, b, and c". */
    private fun joinWithAnd(parts: List<String>): String = when (parts.size) {
        1 -> parts.single()
        2 -> "${parts[0]} and ${parts[1]}"
        else -> parts.dropLast(1).joinToString(", ") + ", and " + parts.last()
    }

    /** "Due Mon, Mar 15", with the year added when it isn't [today]'s year. */
    fun dueDate(dueDate: LocalDate, today: LocalDate): String {
        val year = if (dueDate.year != today.year) ", ${dueDate.year}" else ""
        return "Due ${weekdayName(dueDate.dayOfWeek)}, ${monthName(dueDate.month)} ${dueDate.dayOfMonth}$year"
    }

    /**
     * One history entry as the details page lists it, such as "Done by Sarah | Dec 20, 2026
     * (backdated, recorded Dec 21, 2026)" or "Pushed by Sarah | Dec 21, 2026 -> Dec 24, 2026". History
     * reaches back more than a year, so every date says its year.
     */
    fun historyEntry(entry: HistoryEntry, zone: ZoneId): String {
        val recordedOn = entry.recordedAt.atZone(zone).toLocalDate()
        val move = "${dateWithYear(entry.dueDateBefore)} -> ${entry.dueDateAfter?.let(::dateWithYear) ?: "retired"}"
        return when (entry.type) {
            HistoryType.Completed -> {
                val doneOn = entry.doneOn ?: recordedOn
                val backdated = if (doneOn != recordedOn) " (backdated, recorded ${dateWithYear(recordedOn)})" else ""
                "Done by ${entry.byName} | ${dateWithYear(doneOn)}$backdated"
            }
            HistoryType.Skipped -> "Skipped by ${entry.byName} | ${dateWithYear(entry.dueDateBefore)}"
            HistoryType.Pushed -> "Pushed by ${entry.byName} | $move"
            HistoryType.DueNow -> "Made due now by ${entry.byName} | $move"
            HistoryType.VacationMove -> "Moved for a vacation | $move"
        }
    }

    /** "Apr 12". */
    fun shortDate(date: LocalDate): String = "${monthName(date.month)} ${date.dayOfMonth}"

    /** "Apr 12, 2027". */
    fun dateWithYear(date: LocalDate): String = "${shortDate(date)}, ${date.year}"

    fun weekdayName(day: DayOfWeek): String = day.getDisplayName(TextStyle.SHORT, locale)

    fun monthName(month: Month): String = month.getDisplayName(TextStyle.SHORT, locale)

    fun ordinal(day: Int): String {
        val suffix = when {
            day % 100 in 11..13 -> "th"
            day % 10 == 1 -> "st"
            day % 10 == 2 -> "nd"
            day % 10 == 3 -> "rd"
            else -> "th"
        }
        return "$day$suffix"
    }
}
