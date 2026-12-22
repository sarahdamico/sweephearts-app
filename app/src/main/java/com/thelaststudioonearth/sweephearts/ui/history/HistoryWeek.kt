package com.thelaststudioonearth.sweephearts.ui.history

import com.thelaststudioonearth.sweephearts.data.chores.HistoryType
import com.thelaststudioonearth.sweephearts.data.history.ChoreActivity
import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreMakerText
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** How many chores one person did in the week. */
data class PersonCount(val name: String, val done: Int)

/** One day's activity, newest first. */
data class DayActivity(val date: LocalDate, val items: List<ChoreActivity>)

/** What the History tab shows for one Monday-to-Sunday week. */
data class WeekSummary(
    val weekStart: LocalDate,
    val doneCount: Int,
    val skippedCount: Int,
    /** Pushes, due-now changes, and vacation moves. */
    val movedCount: Int,
    /** Completions on each day, Monday first. */
    val donePerDay: List<Int>,
    /** Who did how many, most first. */
    val people: List<PersonCount>,
    /** Days with any activity, most recent first. */
    val days: List<DayActivity>,
) {
    val isEmpty: Boolean get() = days.isEmpty()
}

/** The Monday that starts the week [date] is in. Weeks run Monday to Sunday, as chore schedules do. */
fun weekStartOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** The day an entry belongs to: the day a completion was done, otherwise the day it was recorded. */
fun dayOf(activity: ChoreActivity, zone: ZoneId): LocalDate =
    activity.entry.doneOn ?: activity.entry.recordedAt.atZone(zone).toLocalDate()

/** Summarizes the [activity] that falls in the week starting [weekStart]; anything outside it is ignored. */
fun summarizeWeek(activity: List<ChoreActivity>, weekStart: LocalDate, zone: ZoneId): WeekSummary {
    val weekEnd = weekStart.plusDays(DAYS_IN_WEEK - 1)
    val inWeek = activity
        .map { it to dayOf(it, zone) }
        .filter { (_, day) -> day in weekStart..weekEnd }
    val done = inWeek.filter { (item, _) -> item.entry.type == HistoryType.Completed }
    val donePerDay = (0 until DAYS_IN_WEEK).map { offset -> done.count { (_, day) -> day == weekStart.plusDays(offset) } }
    val people = done
        .groupingBy { (item, _) -> item.entry.byName.ifBlank { UNKNOWN_PERSON } }
        .eachCount()
        .map { (name, count) -> PersonCount(name, count) }
        .sortedWith(compareByDescending<PersonCount> { it.done }.thenBy { it.name.lowercase() })
    val days = inWeek
        .groupBy({ (_, day) -> day }, { (item, _) -> item })
        .map { (day, items) -> DayActivity(day, items.sortedByDescending { it.entry.recordedAt }) }
        .sortedByDescending { it.date }
    return WeekSummary(
        weekStart = weekStart,
        doneCount = done.size,
        skippedCount = inWeek.count { (item, _) -> item.entry.type == HistoryType.Skipped },
        movedCount = inWeek.count { (item, _) -> item.entry.type in MOVES },
        donePerDay = donePerDay,
        people = people,
        days = days,
    )
}

/** "This week", "Last week", or "Week of Mar 1" for an older week, with its year when that isn't [today]'s. */
fun weekTitle(weekStart: LocalDate, today: LocalDate): String {
    val thisWeek = weekStartOf(today)
    return when (weekStart) {
        thisWeek -> "This week"
        thisWeek.minusWeeks(1) -> "Last week"
        else -> "Week of ${ChoreMakerText.shortDate(weekStart)}" + if (weekStart.year != today.year) ", ${weekStart.year}" else ""
    }
}

/**
 * The week's dates: "Mar 15 to 21", or "Feb 28 to Mar 6" across a month. The year is added when the
 * week isn't in [today]'s year ("Mar 1 to 7, 2025"), and on both ends when the week spans two years
 * ("Dec 29, 2025 to Jan 4, 2026").
 */
fun weekDates(weekStart: LocalDate, today: LocalDate): String {
    val weekEnd = weekStart.plusDays(DAYS_IN_WEEK - 1)
    val spansTwoYears = weekStart.year != weekEnd.year
    val start = ChoreMakerText.shortDate(weekStart) + if (spansTwoYears) ", ${weekStart.year}" else ""
    val end = if (weekEnd.month == weekStart.month) weekEnd.dayOfMonth.toString() else ChoreMakerText.shortDate(weekEnd)
    val endYear = if (spansTwoYears || weekEnd.year != today.year) ", ${weekEnd.year}" else ""
    return "$start to $end$endYear"
}

/** What an entry says happened: "Done", "Skipped", "Pushed to Sat, Mar 20", and so on. */
fun activityLabel(activity: ChoreActivity, today: LocalDate): String {
    val entry = activity.entry
    return when (entry.type) {
        HistoryType.Completed -> "Done"
        HistoryType.Skipped -> "Skipped"
        HistoryType.Pushed -> entry.dueDateAfter?.let { "Pushed to ${ChoreMakerText.dueDate(it, today).removePrefix("Due ")}" } ?: "Pushed"
        HistoryType.DueNow -> "Made due now"
        HistoryType.VacationMove -> "Moved for a vacation"
    }
}

private const val DAYS_IN_WEEK = 7L
private const val UNKNOWN_PERSON = "Someone"
private val MOVES = setOf(HistoryType.Pushed, HistoryType.DueNow, HistoryType.VacationMove)
