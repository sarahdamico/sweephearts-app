package com.thelaststudioonearth.sweephearts.schedule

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

/**
 * Days of the week, every W weeks: the first scheduled weekday after the later of D and the current
 * due date, in an "on" week. Weeks run Monday-Sunday; the current due date's week is on, and so is
 * every Wth week after it.
 *
 * Calendar used below: Mondays Nov 30, Dec 7, 14, 21, 28 (2026), Jan 4, 11, 18 (2027).
 */
@RunWith(Parameterized::class)
class DaysOfWeekNextDueDateTest(private val case: NextDueCase) {

    @Test
    fun nextDueDate() = case.assertNextDueDate()

    companion object {
        private val monWedFri = weekly(MONDAY, WEDNESDAY, FRIDAY)
        private val monThuEvery2 = weekly(MONDAY, THURSDAY, everyWeeks = 2)
        private val mondays = weekly(MONDAY)
        private val mondaysEvery2 = weekly(MONDAY, everyWeeks = 2)
        private val mondaysEvery3 = weekly(MONDAY, everyWeeks = 3)
        private val monWedFriEvery2 = weekly(MONDAY, WEDNESDAY, FRIDAY, everyWeeks = 2)
        private val sundays = weekly(SUNDAY)
        private val sunMonEvery2 = weekly(SUNDAY, MONDAY, everyWeeks = 2)
        private val saturdaysEvery2 = weekly(SATURDAY, everyWeeks = 2)
        private val everyDay = Schedule.DaysOfWeek(DayOfWeek.entries.toSet())

        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases() = listOf(
            // Spec examples.
            completed(
                "spec: Mon/Wed/Fri due Wednesday, done Tuesday, next due Friday",
                monWedFri, due = wed("2026-12-23"), doneOn = tue("2026-12-22"),
                expected = fri("2026-12-25"),
            ),
            completed(
                "spec: Mon/Thu every 2 weeks, due Thursday of week 1, done on time, next due Monday of week 3",
                monThuEvery2, due = thu("2026-12-24"), doneOn = thu("2026-12-24"),
                expected = mon("2027-01-04"),
            ),
            completed(
                "spec: weekly chore missed several times, done today, next due the next scheduled day after today",
                mondays, due = mon("2026-11-30"), doneOn = mon("2026-12-21"),
                expected = mon("2026-12-28"),
            ),

            // Every week.
            completed(
                "Mon/Wed/Fri done on Friday rolls into next week",
                monWedFri, due = fri("2026-12-25"), doneOn = fri("2026-12-25"),
                expected = mon("2026-12-28"),
            ),
            completed(
                "Mon/Wed/Fri done late on Thursday, next due Friday",
                monWedFri, due = wed("2026-12-23"), doneOn = thu("2026-12-24"),
                expected = fri("2026-12-25"),
            ),
            completed(
                "backdated to the week before the due date counts from the due date",
                monWedFri, due = wed("2026-12-23"), doneOn = fri("2026-12-18"),
                today = wed("2026-12-23"), expected = fri("2026-12-25"),
            ),
            completed(
                "backdated after the due date counts from the backdated day",
                monWedFri, due = mon("2026-12-21"), doneOn = wed("2026-12-23"),
                today = fri("2026-12-25"), expected = fri("2026-12-25"),
            ),
            completed(
                "Sunday is the last day of the week, so the next Sunday is 7 days later",
                sundays, due = sun("2026-12-27"), doneOn = sun("2026-12-27"),
                expected = sun("2027-01-03"),
            ),
            completed(
                "every day of the week behaves like every day",
                everyDay, due = thu("2026-12-31"), doneOn = thu("2026-12-31"),
                expected = fri("2027-01-01"),
            ),
            completed(
                "due date pushed to an unscheduled weekday, done then, next due the next scheduled day",
                weekly(MONDAY, THURSDAY), due = tue("2026-12-22"), doneOn = tue("2026-12-22"),
                expected = thu("2026-12-24"),
            ),
            skipped(
                "skipped before its due date counts from the due date",
                monWedFri, due = wed("2026-12-23"), today = mon("2026-12-21"),
                expected = fri("2026-12-25"),
            ),
            skipped(
                "skipped when overdue counts from today",
                monWedFri, due = mon("2026-12-14"), today = tue("2026-12-22"),
                expected = wed("2026-12-23"),
            ),

            // Every W weeks.
            completed(
                "every 3 weeks on Monday, done on time",
                mondaysEvery3, due = mon("2026-12-21"), doneOn = mon("2026-12-21"),
                expected = mon("2027-01-11"),
            ),
            completed(
                "every 2 weeks with several weekdays: the rest of the on-week comes first",
                monWedFriEvery2, due = mon("2026-12-21"), doneOn = mon("2026-12-21"),
                expected = wed("2026-12-23"),
            ),
            completed(
                "every 2 weeks with several weekdays: after the last one, skips the off week",
                monWedFriEvery2, due = fri("2026-12-25"), doneOn = fri("2026-12-25"),
                expected = mon("2027-01-04"),
            ),
            completed(
                "every 2 weeks, done late but in the same week, skips the off week",
                monWedFriEvery2, due = mon("2026-12-21"), doneOn = sat("2026-12-26"),
                expected = mon("2027-01-04"),
            ),
            completed(
                "every 2 weeks, done during the off week, next due in the following on-week",
                monThuEvery2, due = thu("2026-12-24"), doneOn = wed("2026-12-30"),
                expected = mon("2027-01-04"),
            ),
            completed(
                "every 2 weeks, done mid on-week two weeks late, next due later that week",
                monThuEvery2, due = thu("2026-12-24"), doneOn = tue("2027-01-05"),
                expected = thu("2027-01-07"),
            ),
            completed(
                "every 2 weeks, done backdated before the due date, still skips the off week",
                monThuEvery2, due = thu("2026-12-24"), doneOn = mon("2026-12-21"),
                today = thu("2026-12-24"), expected = mon("2027-01-04"),
            ),
            completed(
                "every 2 weeks, missed several times, done on an on-week Monday, next due two weeks later",
                mondaysEvery2, due = mon("2026-12-07"), doneOn = mon("2026-12-21"),
                expected = mon("2027-01-04"),
            ),
            completed(
                "every 2 weeks, missed several times, done in an off week, next due the following Monday",
                mondaysEvery2, due = mon("2026-11-30"), doneOn = tue("2026-12-22"),
                expected = mon("2026-12-28"),
            ),
            completed(
                "weeks run Monday-Sunday: Sunday is in the same on-week as the Monday before it",
                sunMonEvery2, due = mon("2026-12-21"), doneOn = mon("2026-12-21"),
                expected = sun("2026-12-27"),
            ),
            completed(
                "weeks run Monday-Sunday: the Monday after an on-week Sunday is in the off week",
                sunMonEvery2, due = sun("2026-12-27"), doneOn = sun("2026-12-27"),
                expected = mon("2027-01-04"),
            ),
            completed(
                "due date pushed into what was an off week moves the cycle with it",
                mondaysEvery2, due = wed("2026-12-30"), doneOn = wed("2026-12-30"),
                expected = mon("2027-01-11"),
            ),
            skipped(
                "every 2 weeks, skipped on its due date, skips the off week",
                monThuEvery2, due = thu("2026-12-24"), today = thu("2026-12-24"),
                expected = mon("2027-01-04"),
            ),

            // Year boundaries. 2026 has an ISO week 53 (Dec 28 - Jan 3), so counting by ISO week
            // number instead of whole weeks would get these wrong.
            completed(
                "every 2 weeks across the year boundary from ISO week 53",
                mondaysEvery2, due = mon("2026-12-28"), doneOn = mon("2026-12-28"),
                expected = mon("2027-01-11"),
            ),
            completed(
                "every 2 weeks on Saturday in the week that spans the new year",
                saturdaysEvery2, due = sat("2027-01-02"), doneOn = sat("2027-01-02"),
                expected = sat("2027-01-16"),
            ),
            completed(
                "weekly, done on New Year's Eve, next due in the new year",
                monWedFri, due = thu("2026-12-31"), doneOn = thu("2026-12-31"),
                expected = fri("2027-01-01"),
            ),
            completed(
                "weekly Tuesday lands on Feb 29 in a leap year",
                weekly(TUESDAY), due = tue("2028-02-22"),
                doneOn = tue("2028-02-22"), expected = tue("2028-02-29"),
            ),
            completed(
                "weekly Monday steps over the end of February in a non-leap year",
                mondays, due = mon("2027-02-22"), doneOn = mon("2027-02-22"),
                expected = mon("2027-03-01"),
            ),
        )
    }
}
