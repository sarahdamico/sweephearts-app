package com.thelaststudioonearth.sweephearts.ui.choremaker

import com.thelaststudioonearth.sweephearts.schedule.Schedule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** Short descriptions shown in the Chore Maker list. English only for now, so the locale is fixed. */
object ChoreMakerText {
    private val locale = Locale.US

    /** "Every 2 weeks: Mon, Thu", "Last day of the month", "Mar 15 every year", and so on. */
    fun scheduleSummary(schedule: Schedule): String = when (schedule) {
        Schedule.Once -> "One-time"
        is Schedule.EveryXDays -> if (schedule.intervalDays == 1) "Every day" else "Every ${schedule.intervalDays} days"
        is Schedule.DaysOfWeek -> {
            val weeks = if (schedule.intervalWeeks == 1) "Every week" else "Every ${schedule.intervalWeeks} weeks"
            "$weeks: ${schedule.daysOfWeek.sorted().joinToString(", ") { weekdayName(it) }}"
        }
        is Schedule.DayOfMonth ->
            if (schedule.dayOfMonth == Schedule.DayOfMonth.LAST_DAY) "Last day of the month"
            else "Monthly on the ${ordinal(schedule.dayOfMonth)}"
        is Schedule.DayOfYear -> "${monthName(schedule.month)} ${schedule.dayOfMonth} every year"
    }

    /** "Due Mon, Mar 15", with the year added when it isn't [today]'s year. */
    fun dueDate(dueDate: LocalDate, today: LocalDate): String {
        val year = if (dueDate.year != today.year) ", ${dueDate.year}" else ""
        return "Due ${weekdayName(dueDate.dayOfWeek)}, ${monthName(dueDate.month)} ${dueDate.dayOfMonth}$year"
    }

    /** "Apr 12". */
    fun shortDate(date: LocalDate): String = "${monthName(date.month)} ${date.dayOfMonth}"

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
