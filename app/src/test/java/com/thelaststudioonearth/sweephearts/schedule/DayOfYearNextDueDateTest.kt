package com.thelaststudioonearth.sweephearts.schedule

import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.Month

/**
 * Day of the year: the first occurrence of the month and day after the later of D and the current
 * due date. Feb 29 falls on Feb 28 in non-leap years.
 */
@RunWith(Parameterized::class)
class DayOfYearNextDueDateTest(private val case: NextDueCase) {

    @Test
    fun nextDueDate() = case.assertNextDueDate()

    companion object {
        private val march15 = Schedule.DayOfYear(Month.MARCH, 15)
        private val feb29 = Schedule.DayOfYear(Month.FEBRUARY, 29)
        private val jan1 = Schedule.DayOfYear(Month.JANUARY, 1)
        private val dec31 = Schedule.DayOfYear(Month.DECEMBER, 31)

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases() = listOf(
            // Spec example: missed several times collapses to the next date after today.
            completed(
                "spec: missed several years, done today, next due the next Mar 15 after today",
                march15, due = date("2024-03-15"), doneOn = date("2026-12-21"),
                expected = date("2027-03-15"),
            ),
            completed(
                "missed several years, done just before this year's date, next due this year",
                march15, due = date("2024-03-15"), doneOn = date("2026-03-01"),
                expected = date("2026-03-15"),
            ),

            completed(
                "done on its due date",
                march15, due = date("2026-03-15"), doneOn = date("2026-03-15"),
                expected = date("2027-03-15"),
            ),
            completed(
                "done early counts from the due date",
                march15, due = date("2027-03-15"), doneOn = date("2027-01-10"),
                expected = date("2028-03-15"),
            ),
            completed(
                "backdated before the due date counts from the due date",
                march15, due = date("2027-03-15"), doneOn = date("2027-03-01"),
                today = date("2027-03-20"), expected = date("2028-03-15"),
            ),
            completed(
                "done late in the same year",
                march15, due = date("2027-03-15"), doneOn = date("2027-11-01"),
                expected = date("2028-03-15"),
            ),
            completed(
                "due date pushed before the scheduled day, done then, next due that year",
                march15, due = date("2027-02-01"), doneOn = date("2027-02-01"),
                expected = date("2027-03-15"),
            ),
            skipped(
                "skipped before its due date counts from the due date",
                march15, due = date("2027-03-15"), today = date("2026-12-21"),
                expected = date("2028-03-15"),
            ),
            skipped(
                "skipped when overdue counts from today",
                march15, due = date("2026-03-15"), today = date("2026-12-21"),
                expected = date("2027-03-15"),
            ),
            completed(
                "Jan 1 rolls over the year boundary",
                jan1, due = date("2027-01-01"), doneOn = date("2027-01-01"),
                expected = date("2028-01-01"),
            ),
            completed(
                "Dec 31 done late on Jan 1 is next due at the end of that year",
                dec31, due = date("2026-12-31"), doneOn = date("2027-01-01"),
                expected = date("2027-12-31"),
            ),

            // Feb 29.
            completed(
                "Feb 29 from a leap year falls on Feb 28 the next year",
                feb29, due = date("2028-02-29"), doneOn = date("2028-02-29"),
                expected = date("2029-02-28"),
            ),
            completed(
                "Feb 29 stays on Feb 28 between non-leap years",
                feb29, due = date("2029-02-28"), doneOn = date("2029-02-28"),
                expected = date("2030-02-28"),
            ),
            completed(
                "Feb 29 returns to Feb 29 in the next leap year",
                feb29, due = date("2027-02-28"), doneOn = date("2027-02-28"),
                expected = date("2028-02-29"),
            ),
            completed(
                "Feb 29 done on Feb 28 of a leap year is still due the next day",
                feb29, due = date("2027-02-28"), doneOn = date("2028-02-28"),
                expected = date("2028-02-29"),
            ),
            completed(
                "Feb 29 skips 2100, which isn't a leap year",
                feb29, due = date("2096-02-29"), doneOn = date("2099-03-01"),
                expected = date("2100-02-28"),
            ),
        )
    }
}
