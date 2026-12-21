package com.thelaststudioonearth.sweephearts.schedule

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.Month

/** The Chore Maker form's pre-filled due date: the first date on or after today the schedule allows. */
@RunWith(Parameterized::class)
class SuggestedFirstDueDateTest(private val case: Case) {

    data class Case(
        val name: String,
        val schedule: Schedule,
        val today: LocalDate,
        val expected: LocalDate,
    ) {
        override fun toString() = name
    }

    @Test
    fun suggestedFirstDueDate() {
        assertEquals(case.name, case.expected, suggestedFirstDueDate(case.schedule, case.today))
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases() = listOf(
            Case("one-time suggests today", Schedule.Once, mon("2026-12-21"), mon("2026-12-21")),
            Case(
                "every X days suggests today",
                Schedule.EveryXDays(5), mon("2026-12-21"), mon("2026-12-21"),
            ),
            Case(
                "weekly suggests today when today is scheduled",
                weekly(MONDAY, WEDNESDAY, FRIDAY), mon("2026-12-21"), mon("2026-12-21"),
            ),
            Case(
                "weekly suggests the next scheduled weekday",
                weekly(MONDAY, WEDNESDAY, FRIDAY), tue("2026-12-22"), wed("2026-12-23"),
            ),
            Case(
                "weekly suggests next week when this week's days have passed",
                weekly(MONDAY, WEDNESDAY), sat("2026-12-26"), mon("2026-12-28"),
            ),
            Case(
                "every 3 weeks still suggests the nearest scheduled weekday",
                weekly(THURSDAY, everyWeeks = 3), mon("2026-12-21"), thu("2026-12-24"),
            ),
            Case(
                "weekly across the year boundary",
                weekly(MONDAY, everyWeeks = 2), tue("2026-12-29"), mon("2027-01-04"),
            ),
            Case(
                "day of month suggests today when today is the day",
                Schedule.DayOfMonth(21), date("2026-12-21"), date("2026-12-21"),
            ),
            Case(
                "day of month later this month",
                Schedule.DayOfMonth(28), date("2026-12-21"), date("2026-12-28"),
            ),
            Case(
                "day of month already passed suggests next month",
                Schedule.DayOfMonth(15), date("2026-12-21"), date("2027-01-15"),
            ),
            Case(
                "the 31st in a 30-day month suggests that month's last day",
                Schedule.DayOfMonth(31), date("2027-04-10"), date("2027-04-30"),
            ),
            Case(
                "the 30th in February suggests Feb 28 in a non-leap year",
                Schedule.DayOfMonth(30), date("2027-02-01"), date("2027-02-28"),
            ),
            Case(
                "the 30th in February suggests Feb 29 in a leap year",
                Schedule.DayOfMonth(30), date("2028-02-01"), date("2028-02-29"),
            ),
            Case(
                "last day suggests today on the last day",
                Schedule.DayOfMonth(Schedule.DayOfMonth.LAST_DAY), date("2026-12-31"), date("2026-12-31"),
            ),
            Case(
                "last day suggests the end of this month",
                Schedule.DayOfMonth(Schedule.DayOfMonth.LAST_DAY), date("2027-02-03"), date("2027-02-28"),
            ),
            Case(
                "day of year suggests today when today is the day",
                Schedule.DayOfYear(Month.DECEMBER, 21), date("2026-12-21"), date("2026-12-21"),
            ),
            Case(
                "day of year later this year",
                Schedule.DayOfYear(Month.DECEMBER, 25), date("2026-12-21"), date("2026-12-25"),
            ),
            Case(
                "day of year already passed suggests next year",
                Schedule.DayOfYear(Month.MARCH, 15), date("2026-12-21"), date("2027-03-15"),
            ),
            Case(
                "Feb 29 suggests Feb 28 in a non-leap year",
                Schedule.DayOfYear(Month.FEBRUARY, 29), date("2027-01-10"), date("2027-02-28"),
            ),
            Case(
                "Feb 29 suggests Feb 29 in a leap year",
                Schedule.DayOfYear(Month.FEBRUARY, 29), date("2028-01-10"), date("2028-02-29"),
            ),
            Case(
                "Feb 29 after Feb 28 of a non-leap year suggests the next year",
                Schedule.DayOfYear(Month.FEBRUARY, 29), date("2027-03-01"), date("2028-02-29"),
            ),
        )
    }
}
