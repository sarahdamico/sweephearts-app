package com.thelaststudioonearth.sweephearts.schedule

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.TUESDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.Month

/**
 * Starts each schedule at its suggested first due date and acts on it every time it comes due for a
 * whole year (or several, for yearly schedules), checking every generated date against a brute-force
 * list of the dates the schedule allows. Covers a non-leap year, a leap year, and the year boundary.
 */
@RunWith(Parameterized::class)
class FullYearWalkTest(private val walk: Walk) {

    data class Walk(val schedule: Schedule, val from: LocalDate, val through: LocalDate) {
        override fun toString() = "$schedule from $from through $through"
    }

    @Test
    fun completingOnTimeHitsEveryScheduledDate() {
        assertEquals(expectedDates(), walkDates { ChoreAction.Completed(doneOn = it) })
    }

    @Test
    fun skippingOnTheDueDateHitsEveryScheduledDate() {
        assertEquals(expectedDates(), walkDates { ChoreAction.Skipped })
    }

    /** Due dates produced by acting on each occurrence on the day it is due. */
    private fun walkDates(actionOnDueDate: (LocalDate) -> ChoreAction): List<LocalDate> {
        val dates = mutableListOf<LocalDate>()
        var due: LocalDate? = suggestedFirstDueDate(walk.schedule, today = walk.from)
        while (due != null && !due.isAfter(walk.through)) {
            dates += due
            due = nextDueDate(walk.schedule, due, actionOnDueDate(due), today = due)
        }
        return dates
    }

    private fun expectedDates(): List<LocalDate> {
        val schedule = walk.schedule
        val allDates = datesBetween(walk.from, walk.through)
        val anchor = when (schedule) {
            // The walk starts on the first allowed day, which also anchors the cycle.
            Schedule.Once, is Schedule.EveryXDays -> walk.from
            is Schedule.DaysOfWeek -> allDates.first { it.dayOfWeek in schedule.daysOfWeek }
            is Schedule.DayOfMonth, is Schedule.DayOfYear -> walk.from
        }
        return allDates.filter { scheduleAllows(schedule, it, anchor) }.toList()
    }

    companion object {
        private val year2027 = date("2027-01-01") to date("2027-12-31")
        private val leapYear2028 = date("2028-01-01") to date("2028-12-31")
        private val acrossNewYear = date("2026-07-01") to date("2027-06-30")
        private val decades = date("2027-01-01") to date("2040-12-31")

        private val schedulesWalkedForOneYear = listOf(
            Schedule.Once,
            Schedule.EveryXDays(1),
            Schedule.EveryXDays(3),
            Schedule.EveryXDays(7),
            Schedule.EveryXDays(30),
            weekly(MONDAY, WEDNESDAY, FRIDAY),
            weekly(MONDAY, THURSDAY, everyWeeks = 2),
            weekly(SUNDAY, everyWeeks = 3),
            weekly(SATURDAY, SUNDAY, everyWeeks = 2),
            weekly(TUESDAY, everyWeeks = 4),
            Schedule.DaysOfWeek(DayOfWeek.entries.toSet()),
            Schedule.DaysOfWeek(DayOfWeek.entries.toSet(), intervalWeeks = 5),
            Schedule.DayOfMonth(1),
            Schedule.DayOfMonth(15),
            Schedule.DayOfMonth(29),
            Schedule.DayOfMonth(30),
            Schedule.DayOfMonth(31),
            Schedule.DayOfMonth(Schedule.DayOfMonth.LAST_DAY),
        )

        private val yearlySchedules = listOf(
            Schedule.DayOfYear(Month.JANUARY, 1),
            Schedule.DayOfYear(Month.FEBRUARY, 29),
            Schedule.DayOfYear(Month.MARCH, 15),
            Schedule.DayOfYear(Month.DECEMBER, 31),
        )

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun walks(): List<Walk> =
            listOf(year2027, leapYear2028, acrossNewYear).flatMap { (from, through) ->
                schedulesWalkedForOneYear.map { Walk(it, from, through) }
            } + yearlySchedules.map { Walk(it, decades.first, decades.second) }
    }
}

