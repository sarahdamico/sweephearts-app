package com.thelaststudioonearth.sweephearts.schedule

import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Every X days: a completion on D is next due D + X; a skip is next due X days after the later of
 * today and the current due date.
 */
@RunWith(Parameterized::class)
class EveryXDaysNextDueDateTest(private val case: NextDueCase) {

    @Test
    fun nextDueDate() = case.assertNextDueDate()

    companion object {
        private val every1 = Schedule.EveryXDays(1)
        private val every2 = Schedule.EveryXDays(2)
        private val every3 = Schedule.EveryXDays(3)
        private val every10 = Schedule.EveryXDays(10)

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases() = listOf(
            // Spec examples.
            completed(
                "spec: every 3 days, due Monday, done Wednesday, next due Saturday",
                every3, due = mon("2026-12-21"), doneOn = wed("2026-12-23"),
                expected = sat("2026-12-26"),
            ),
            completed(
                "spec: missed several times, done today, next due X days after today",
                every2, due = date("2026-12-01"), doneOn = date("2026-12-21"),
                expected = date("2026-12-23"),
            ),

            // Completions count from the day it was done.
            completed(
                "done on its due date",
                every3, due = mon("2026-12-21"), doneOn = mon("2026-12-21"),
                expected = thu("2026-12-24"),
            ),
            completed(
                "done early counts from the early day, even before the old due date",
                every10, due = date("2026-12-28"), doneOn = date("2026-12-15"),
                expected = date("2026-12-25"),
            ),
            completed(
                "backdated before the due date counts from the backdated day",
                every3, due = mon("2026-12-21"), doneOn = sun("2026-12-20"),
                today = wed("2026-12-23"), expected = wed("2026-12-23"),
            ),
            completed(
                "backdated long ago can come out already overdue",
                every3, due = date("2026-12-15"), doneOn = date("2026-12-01"),
                today = date("2026-12-21"), expected = date("2026-12-04"),
            ),
            completed(
                "every day, done on time",
                every1, due = date("2026-12-31"), doneOn = date("2026-12-31"),
                expected = date("2027-01-01"),
            ),
            completed(
                "crosses a year boundary",
                every10, due = date("2026-12-25"), doneOn = date("2026-12-25"),
                expected = date("2027-01-04"),
            ),
            completed(
                "crosses Feb 29 in a leap year",
                every2, due = date("2028-02-28"), doneOn = date("2028-02-28"),
                expected = date("2028-03-01"),
            ),
            completed(
                "crosses the end of February in a non-leap year",
                every2, due = date("2027-02-28"), doneOn = date("2027-02-28"),
                expected = date("2027-03-02"),
            ),

            // Skips count from the later of today and the current due date.
            skipped(
                "skipped when overdue counts from today",
                every3, due = mon("2026-12-21"), today = wed("2026-12-23"),
                expected = sat("2026-12-26"),
            ),
            skipped(
                "skipped on its due date",
                every3, due = mon("2026-12-21"), today = mon("2026-12-21"),
                expected = thu("2026-12-24"),
            ),
            skipped(
                "skipped before its due date counts from the due date",
                every3, due = date("2026-12-28"), today = date("2026-12-21"),
                expected = date("2026-12-31"),
            ),
            skipped(
                "skipped after missing several times counts from today",
                every2, due = date("2026-11-01"), today = date("2026-12-21"),
                expected = date("2026-12-23"),
            ),
        )
    }
}
