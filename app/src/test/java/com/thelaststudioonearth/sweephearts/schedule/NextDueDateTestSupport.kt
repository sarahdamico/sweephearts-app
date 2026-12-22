package com.thelaststudioonearth.sweephearts.schedule

import org.junit.Assert.assertEquals
import java.time.DayOfWeek
import java.time.LocalDate

/*
 * Shared helpers for the schedule tests. Weekday-named date helpers check the weekday, so a typo in
 * a test's calendar fails loudly instead of silently testing the wrong case.
 */

fun date(isoDate: String): LocalDate = LocalDate.parse(isoDate)

private fun dateOn(isoDate: String, weekday: DayOfWeek): LocalDate {
    val parsed = date(isoDate)
    check(parsed.dayOfWeek == weekday) { "$isoDate is a ${parsed.dayOfWeek}, not a $weekday" }
    return parsed
}

fun mon(isoDate: String) = dateOn(isoDate, DayOfWeek.MONDAY)
fun tue(isoDate: String) = dateOn(isoDate, DayOfWeek.TUESDAY)
fun wed(isoDate: String) = dateOn(isoDate, DayOfWeek.WEDNESDAY)
fun thu(isoDate: String) = dateOn(isoDate, DayOfWeek.THURSDAY)
fun fri(isoDate: String) = dateOn(isoDate, DayOfWeek.FRIDAY)
fun sat(isoDate: String) = dateOn(isoDate, DayOfWeek.SATURDAY)
fun sun(isoDate: String) = dateOn(isoDate, DayOfWeek.SUNDAY)

fun weekly(vararg days: DayOfWeek, everyWeeks: Int = 1) =
    Schedule.DaysOfWeek(days.toSet(), everyWeeks)

/** One row of a table-driven next-due-date test. toString is the name JUnit shows for the row. */
data class NextDueCase(
    val name: String,
    val schedule: Schedule,
    val currentDueDate: LocalDate,
    val action: ChoreAction,
    val today: LocalDate,
    val expected: LocalDate?,
) {
    override fun toString() = name

    fun assertNextDueDate() {
        assertEquals(
            "$name: $schedule due $currentDueDate, $action, today $today",
            expected,
            nextDueDate(schedule, currentDueDate, action, today),
        )
    }
}

/** A completion on [doneOn]; today defaults to the same day (done on time or late, not backdated). */
fun completed(
    name: String,
    schedule: Schedule,
    due: LocalDate,
    doneOn: LocalDate,
    expected: LocalDate?,
    today: LocalDate = doneOn,
) = NextDueCase(name, schedule, due, ChoreAction.Completed(doneOn), today, expected)

fun skipped(
    name: String,
    schedule: Schedule,
    due: LocalDate,
    today: LocalDate,
    expected: LocalDate?,
) = NextDueCase(name, schedule, due, ChoreAction.Skipped, today, expected)

/**
 * An independent restatement of which dates a schedule allows, used as the oracle in the walk and
 * invariant tests. Written by brute force from the spec's wording, deliberately not reusing the
 * engine's helpers.
 *
 * [anchor] means: for days of the week, any date in an "on" week; for every X days, a due date
 * that the allowed dates are counted from in steps of X; for one-time, the only allowed date. Day
 * of the month and day of the year ignore it.
 */
fun scheduleAllows(schedule: Schedule, candidate: LocalDate, anchor: LocalDate): Boolean =
    when (schedule) {
        Schedule.Once -> candidate == anchor
        is Schedule.EveryXDays -> {
            val daysFromAnchor = candidate.toEpochDay() - anchor.toEpochDay()
            daysFromAnchor % schedule.intervalDays == 0L
        }
        is Schedule.DaysOfWeek ->
            candidate.dayOfWeek in schedule.daysOfWeek &&
                isOnWeek(candidate, anchor, schedule.intervalWeeks)
        is Schedule.DayOfMonth -> {
            val monthLength = candidate.lengthOfMonth()
            val isLastDay = candidate.dayOfMonth == monthLength
            val isAPickedDay = schedule.days.any { wanted -> candidate.dayOfMonth == if (wanted > monthLength) monthLength else wanted }
            isAPickedDay || (schedule.lastDay && isLastDay)
        }
        is Schedule.DayOfYear -> {
            val scheduledDay = minOf(schedule.dayOfMonth, candidate.lengthOfMonth())
            candidate.month == schedule.month && candidate.dayOfMonth == scheduledDay
        }
    }

/** Whether [candidate]'s Monday-Sunday week is a whole multiple of [intervalWeeks] from [anchor]'s. */
fun isOnWeek(candidate: LocalDate, anchor: LocalDate, intervalWeeks: Int): Boolean {
    val candidateMonday = candidate.toEpochDay() - (candidate.dayOfWeek.value - 1)
    val anchorMonday = anchor.toEpochDay() - (anchor.dayOfWeek.value - 1)
    val weeksApart = (candidateMonday - anchorMonday) / 7
    return Math.floorMod(weeksApart, intervalWeeks.toLong()) == 0L
}

/** Every date from [first] through [last] inclusive. */
fun datesBetween(first: LocalDate, last: LocalDate): Sequence<LocalDate> =
    generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }
