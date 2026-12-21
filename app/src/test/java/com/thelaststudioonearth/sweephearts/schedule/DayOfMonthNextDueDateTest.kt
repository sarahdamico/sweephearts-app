package com.thelaststudioonearth.sweephearts.schedule

import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Day of the month: the first scheduled day of month after the later of D and the current due date.
 * Last day is its own option, and a numbered day the month doesn't have falls on its last day.
 */
@RunWith(Parameterized::class)
class DayOfMonthNextDueDateTest(private val case: NextDueCase) {

    @Test
    fun nextDueDate() = case.assertNextDueDate()

    companion object {
        private val first = Schedule.DayOfMonth(1)
        private val fifteenth = Schedule.DayOfMonth(15)
        private val twentyNinth = Schedule.DayOfMonth(29)
        private val thirtieth = Schedule.DayOfMonth(30)
        private val thirtyFirst = Schedule.DayOfMonth(31)
        private val lastDay = Schedule.DayOfMonth(Schedule.DayOfMonth.LAST_DAY)

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases() = listOf(
            // Spec example: missed several times collapses to the next date after today.
            completed(
                "spec: missed several times, done today, next due the next 15th after today",
                fifteenth, due = date("2026-09-15"), doneOn = date("2026-12-21"),
                expected = date("2027-01-15"),
            ),
            completed(
                "missed several times, done just before this month's 15th, next due this month",
                fifteenth, due = date("2026-09-15"), doneOn = date("2026-12-14"),
                expected = date("2026-12-15"),
            ),

            completed(
                "done on its due date",
                fifteenth, due = date("2026-12-15"), doneOn = date("2026-12-15"),
                expected = date("2027-01-15"),
            ),
            completed(
                "done early counts from the due date",
                fifteenth, due = date("2026-12-15"), doneOn = date("2026-12-10"),
                expected = date("2027-01-15"),
            ),
            completed(
                "backdated before the due date counts from the due date",
                fifteenth, due = date("2026-12-15"), doneOn = date("2026-12-01"),
                today = date("2026-12-16"), expected = date("2027-01-15"),
            ),
            completed(
                "done late in the same month",
                fifteenth, due = date("2026-12-15"), doneOn = date("2026-12-28"),
                expected = date("2027-01-15"),
            ),
            completed(
                "due date pushed past the next occurrence, done early, counts from the pushed date",
                fifteenth, due = date("2027-01-20"), doneOn = date("2026-12-21"),
                expected = date("2027-02-15"),
            ),
            completed(
                "due date pushed before the scheduled day, done then, next due later that month",
                fifteenth, due = date("2026-12-03"), doneOn = date("2026-12-03"),
                expected = date("2026-12-15"),
            ),
            completed(
                "the 1st crosses the year boundary",
                first, due = date("2026-12-01"), doneOn = date("2026-12-01"),
                expected = date("2027-01-01"),
            ),
            completed(
                "the 31st crosses the year boundary",
                thirtyFirst, due = date("2026-12-31"), doneOn = date("2026-12-31"),
                expected = date("2027-01-31"),
            ),
            skipped(
                "skipped before its due date counts from the due date",
                fifteenth, due = date("2026-12-15"), today = date("2026-12-10"),
                expected = date("2027-01-15"),
            ),
            skipped(
                "skipped when overdue counts from today",
                fifteenth, due = date("2026-10-15"), today = date("2026-12-21"),
                expected = date("2027-01-15"),
            ),

            // Days a month doesn't have fall on its last day.
            completed(
                "the 31st falls on Apr 30 in a 30-day month",
                thirtyFirst, due = date("2027-03-31"), doneOn = date("2027-03-31"),
                expected = date("2027-04-30"),
            ),
            completed(
                "the 31st returns to the 31st after a 30-day month",
                thirtyFirst, due = date("2027-04-30"), doneOn = date("2027-04-30"),
                expected = date("2027-05-31"),
            ),
            completed(
                "the 31st falls on Feb 28 in a non-leap year",
                thirtyFirst, due = date("2027-01-31"), doneOn = date("2027-01-31"),
                expected = date("2027-02-28"),
            ),
            completed(
                "the 31st falls on Feb 29 in a leap year",
                thirtyFirst, due = date("2028-01-31"), doneOn = date("2028-01-31"),
                expected = date("2028-02-29"),
            ),
            completed(
                "the 30th falls on Feb 28 and then returns to Mar 30",
                thirtieth, due = date("2027-02-28"), doneOn = date("2027-02-28"),
                expected = date("2027-03-30"),
            ),
            completed(
                "the 29th falls on Feb 28 in a non-leap year",
                twentyNinth, due = date("2027-01-29"), doneOn = date("2027-01-29"),
                expected = date("2027-02-28"),
            ),
            completed(
                "the 29th is Feb 29 in a leap year",
                twentyNinth, due = date("2028-01-29"), doneOn = date("2028-01-29"),
                expected = date("2028-02-29"),
            ),
            completed(
                "the 31st done late in a 30-day month skips to the next month",
                thirtyFirst, due = date("2027-03-31"), doneOn = date("2027-04-30"),
                expected = date("2027-05-31"),
            ),

            // Last day.
            completed(
                "last day after a 31-day month is Feb 28 in a non-leap year",
                lastDay, due = date("2027-01-31"), doneOn = date("2027-01-31"),
                expected = date("2027-02-28"),
            ),
            completed(
                "last day after a 31-day month is Feb 29 in a leap year",
                lastDay, due = date("2028-01-31"), doneOn = date("2028-01-31"),
                expected = date("2028-02-29"),
            ),
            completed(
                "last day after February is Mar 31",
                lastDay, due = date("2027-02-28"), doneOn = date("2027-02-28"),
                expected = date("2027-03-31"),
            ),
            completed(
                "last day of a 31-day month is followed by the 30th of a 30-day month",
                lastDay, due = date("2027-03-31"), doneOn = date("2027-03-31"),
                expected = date("2027-04-30"),
            ),
            completed(
                "last day done late, early the next month, next due that month's last day",
                lastDay, due = date("2026-11-30"), doneOn = date("2026-12-02"),
                expected = date("2026-12-31"),
            ),
            completed(
                "last day crosses the year boundary",
                lastDay, due = date("2026-12-31"), doneOn = date("2026-12-31"),
                expected = date("2027-01-31"),
            ),
        )
    }
}
