package com.thelaststudioonearth.sweephearts.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import kotlin.random.Random

/**
 * Checks the spec's rules hold across many generated situations: random schedules, due dates,
 * backdated, early, late, and very late completions, and skips. The seed is fixed so a failure
 * reproduces exactly.
 */
class NextDueDateInvariantsTest {

    private val random = Random(seed = 20261221)

    private val firstDueDate = date("2026-01-01")
    private val dueDateRangeDays = 365 * 6

    @Test
    fun nextDueDateIsTheFirstAllowedDateAfterTheBasis() {
        repeat(20_000) { iteration ->
            val schedule = randomRepeatingSchedule()
            val currentDueDate = firstDueDate.plusDays(random.nextLong(dueDateRangeDays.toLong()))
            // Today anywhere from two months before the due date to a year after it.
            val today = currentDueDate.plusDays(random.nextLong(-60, 366))
            val action = if (random.nextBoolean()) {
                ChoreAction.Skipped
            } else {
                // Backdated up to 90 days, which can be well before the due date.
                ChoreAction.Completed(doneOn = today.minusDays(random.nextLong(0, 91)))
            }
            val context = "#$iteration: $schedule due $currentDueDate, $action, today $today"

            val next = nextDueDate(schedule, currentDueDate, action, today)
            requireNotNull(next) { "$context: only one-time chores retire" }

            val basis = basisFromSpec(schedule, currentDueDate, action, today)
            assertTrue("$context: next $next must be after basis $basis", next.isAfter(basis))

            if (schedule is Schedule.EveryXDays) {
                assertEquals(context, basis.plusDays(schedule.intervalDays.toLong()), next)
            } else {
                // The anchor only matters for days of the week, where the current due date's week
                // is on.
                val firstAllowed = generateSequence(basis.plusDays(1)) { it.plusDays(1) }
                    .first { scheduleAllows(schedule, it, anchor = currentDueDate) }
                assertEquals(context, firstAllowed, next)
            }

            if (schedule is Schedule.DaysOfWeek) {
                assertTrue("$context: $next is not a scheduled weekday", next.dayOfWeek in schedule.daysOfWeek)
                assertTrue(
                    "$context: $next is not in an on-week",
                    isOnWeek(next, currentDueDate, schedule.intervalWeeks),
                )
            }
        }
    }

    @Test
    fun oneTimeChoresAlwaysRetire() {
        repeat(1_000) {
            val currentDueDate = firstDueDate.plusDays(random.nextLong(dueDateRangeDays.toLong()))
            val today = currentDueDate.plusDays(random.nextLong(-60, 366))
            val action = if (random.nextBoolean()) {
                ChoreAction.Skipped
            } else {
                ChoreAction.Completed(doneOn = today.minusDays(random.nextLong(0, 91)))
            }
            assertNull(nextDueDate(Schedule.Once, currentDueDate, action, today))
        }
    }

    @Test
    fun suggestedFirstDueDateIsTheFirstAllowedDateFromToday() {
        repeat(5_000) { iteration ->
            val schedule = randomRepeatingSchedule()
            val today = firstDueDate.plusDays(random.nextLong(dueDateRangeDays.toLong()))
            val suggested = suggestedFirstDueDate(schedule, today)
            val context = "#$iteration: $schedule today $today"

            val firstAllowed = when (schedule) {
                // Any day can start these.
                Schedule.Once, is Schedule.EveryXDays -> today
                // The first due date defines the on-weeks, so any scheduled weekday qualifies.
                is Schedule.DaysOfWeek -> generateSequence(today) { it.plusDays(1) }
                    .first { it.dayOfWeek in schedule.daysOfWeek }
                is Schedule.DayOfMonth, is Schedule.DayOfYear ->
                    generateSequence(today) { it.plusDays(1) }
                        .first { scheduleAllows(schedule, it, anchor = today) }
            }
            assertEquals(context, firstAllowed, suggested)
        }
    }

    /** The date the spec's table counts from, written out separately from the engine. */
    private fun basisFromSpec(
        schedule: Schedule,
        currentDueDate: LocalDate,
        action: ChoreAction,
        today: LocalDate,
    ): LocalDate {
        val actionDate = (action as? ChoreAction.Completed)?.doneOn ?: today
        return if (schedule is Schedule.EveryXDays && action is ChoreAction.Completed) {
            actionDate
        } else {
            maxOf(actionDate, currentDueDate)
        }
    }

    private fun randomRepeatingSchedule(): Schedule = when (random.nextInt(4)) {
        0 -> Schedule.EveryXDays(random.nextInt(1, 61))
        1 -> {
            val weekdays = DayOfWeek.entries.filter { random.nextBoolean() }
                .ifEmpty { listOf(DayOfWeek.entries.random(random)) }
            Schedule.DaysOfWeek(weekdays.toSet(), intervalWeeks = random.nextInt(1, 7))
        }
        2 -> Schedule.DayOfMonth(random.nextInt(Schedule.DayOfMonth.LAST_DAY, 32))
        else -> {
            val month = Month.entries.random(random)
            Schedule.DayOfYear(month, random.nextInt(1, month.maxLength() + 1))
        }
    }
}
