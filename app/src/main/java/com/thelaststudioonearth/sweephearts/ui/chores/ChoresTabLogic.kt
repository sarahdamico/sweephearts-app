package com.thelaststudioonearth.sweephearts.ui.chores

import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreMakerText
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The Chores tab's time frame filter. [lastDayOffset] is how many days after today it reaches. */
enum class DateRange(val label: String, val lastDayOffset: Long?) {
    Today("Today", 0),
    TodayAndTomorrow("Today & tomorrow", 1),
    Next7Days("Next 7 days", 6),
    All("All dates", null),
}

/** The Chores tab's people filter. */
enum class Whose(val label: String) {
    /** Assigned to the viewer or to Anyone. */
    Mine("Mine"),
    Everyone("Everyone"),
}

/**
 * The Chores tab's filters as the phone remembers them for a person. An unknown or missing value,
 * such as one from an older version of the app, falls back to the default.
 */
object ChoresFilters {
    const val TIME_FRAME_KEY = "choresTimeFrame"
    const val PEOPLE_KEY = "choresPeople"

    fun timeFrame(stored: String?): DateRange = DateRange.entries.firstOrNull { it.name == stored } ?: DateRange.Today

    fun people(stored: String?): Whose = Whose.entries.firstOrNull { it.name == stored } ?: Whose.Mine
}

data class ChoreSection(val title: String, val chores: List<HouseholdChore>)

/**
 * The chores the tab shows, in sections: Overdue, Today, Tomorrow, then one per later date. Overdue
 * chores always show, whatever [range]. Retired chores never show. Chores are alphabetical within a
 * section.
 */
fun sectionChores(
    chores: List<HouseholdChore>,
    today: LocalDate,
    range: DateRange,
    whose: Whose,
    viewerUid: String,
): List<ChoreSection> {
    val lastDay = range.lastDayOffset?.let(today::plusDays)
    val shown = chores.filter { chore ->
        val isTheirs = whose == Whose.Everyone || chore.assignedTo == null || chore.assignedTo == viewerUid
        val isInRange = chore.dueDate < today || lastDay == null || chore.dueDate <= lastDay
        chore.active && isTheirs && isInRange
    }
    val byName = compareBy<HouseholdChore> { it.name.lowercase() }.thenBy { it.name }
    return shown
        .groupBy { if (it.dueDate < today) null else it.dueDate }
        .entries
        .sortedWith(compareBy(nullsFirst()) { it.key })
        .map { (date, sectionChores) -> ChoreSection(sectionTitle(date, today), sectionChores.sortedWith(byName)) }
}

/** "Overdue" for a null date, then "Today", "Tomorrow", or "Thu, Dec 24" (with the year if it differs). */
fun sectionTitle(date: LocalDate?, today: LocalDate): String = when (date) {
    null -> "Overdue"
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    else -> ChoreMakerText.dueDate(date, today).removePrefix("Due ")
}

/** An overdue chore's due date: "due Tue" within the last week, otherwise "due Mar 9". */
fun overdueLabel(dueDate: LocalDate, today: LocalDate): String {
    val daysAgo = ChronoUnit.DAYS.between(dueDate, today)
    return if (daysAgo < 7) "due ${ChoreMakerText.weekdayName(dueDate.dayOfWeek)}"
    else "due ${ChoreMakerText.monthName(dueDate.month)} ${dueDate.dayOfMonth}"
}

/** The actions a chore card reveals when swiped. */
enum class ChoreSwipeAction(val label: String) {
    Backdate("Backdate"),
    Push("Push"),
    Skip("Skip"),
    DueNow("Due now"),
}

/** Backdate, Push, and Skip for every chore, plus Due now for chores not yet due. */
fun swipeActionsFor(chore: HouseholdChore, today: LocalDate): List<ChoreSwipeAction> {
    val always = listOf(ChoreSwipeAction.Backdate, ChoreSwipeAction.Push, ChoreSwipeAction.Skip)
    return if (chore.dueDate > today) always + ChoreSwipeAction.DueNow else always
}
