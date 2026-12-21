package com.thelaststudioonearth.sweephearts.schedule

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.Month

/** Schedules the data model doesn't allow are rejected when built, and bad inputs are refused. */
class ScheduleValidationTest {

    @Test(expected = IllegalArgumentException::class)
    fun everyZeroDaysIsRejected() {
        Schedule.EveryXDays(0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun daysOfWeekWithNoWeekdaysIsRejected() {
        Schedule.DaysOfWeek(emptySet())
    }

    @Test(expected = IllegalArgumentException::class)
    fun everyZeroWeeksIsRejected() {
        Schedule.DaysOfWeek(setOf(DayOfWeek.MONDAY), intervalWeeks = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun dayOfMonthAbove31IsRejected() {
        Schedule.DayOfMonth(32)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeDayOfMonthIsRejected() {
        Schedule.DayOfMonth(-1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun dayOfYearZeroIsRejected() {
        Schedule.DayOfYear(Month.MARCH, 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun dayOfYearPastTheMonthsEndIsRejected() {
        Schedule.DayOfYear(Month.APRIL, 31)
    }

    @Test
    fun feb29IsAValidDayOfYear() {
        assertEquals(29, Schedule.DayOfYear(Month.FEBRUARY, 29).dayOfMonth)
    }

    @Test
    fun isoWeekdayNumbersMapToWeekdays() {
        val schedule = Schedule.DaysOfWeek.fromIsoWeekdays(listOf(1, 3, 7), intervalWeeks = 2)
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.SUNDAY), schedule.daysOfWeek)
        assertEquals(2, schedule.intervalWeeks)
    }

    @Test(expected = IllegalArgumentException::class)
    fun isoWeekdayOutOfRangeIsRejected() {
        Schedule.DaysOfWeek.fromIsoWeekdays(listOf(0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun completionDatedAfterTodayIsRefused() {
        nextDueDate(
            Schedule.EveryXDays(3),
            currentDueDate = date("2026-12-21"),
            action = ChoreAction.Completed(doneOn = date("2026-12-22")),
            today = date("2026-12-21"),
        )
    }
}
