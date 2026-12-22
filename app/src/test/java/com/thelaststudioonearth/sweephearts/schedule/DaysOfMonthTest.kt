package com.thelaststudioonearth.sweephearts.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Schedules with several days of the month, such as watering plants on the 10th, 20th, and last day. */
class DaysOfMonthTest {

    private val plants = Schedule.DayOfMonth(setOf(10, 20), lastDay = true)

    @Test
    fun eachCompletionMovesToTheNextPickedDay() {
        assertEquals(LocalDate.of(2027, 1, 20), next(plants, due = LocalDate.of(2027, 1, 10), doneOn = LocalDate.of(2027, 1, 10)))
        assertEquals(LocalDate.of(2027, 1, 31), next(plants, due = LocalDate.of(2027, 1, 20), doneOn = LocalDate.of(2027, 1, 20)))
        assertEquals(LocalDate.of(2027, 2, 10), next(plants, due = LocalDate.of(2027, 1, 31), doneOn = LocalDate.of(2027, 1, 31)))
    }

    @Test
    fun theLastDayFollowsEachMonthsLength() {
        assertEquals(LocalDate.of(2027, 2, 28), next(plants, due = LocalDate.of(2027, 2, 20), doneOn = LocalDate.of(2027, 2, 20)))
        assertEquals(LocalDate.of(2028, 2, 29), next(plants, due = LocalDate.of(2028, 2, 20), doneOn = LocalDate.of(2028, 2, 20)))
    }

    @Test
    fun doneLateSkipsThePickedDaysAlreadyPast() {
        // Due the 10th, done the 25th: the 20th has gone by, so the next is the month's last day.
        assertEquals(LocalDate.of(2027, 3, 31), next(plants, due = LocalDate.of(2027, 3, 10), doneOn = LocalDate.of(2027, 3, 25)))
    }

    @Test
    fun aDayAMonthLacksAndTheLastDayLandOnTheSameDateOnce() {
        val schedule = Schedule.DayOfMonth(setOf(15, 31), lastDay = true)
        // In April the 31st becomes the 30th, which is also the last day; it's one date, not two.
        assertEquals(LocalDate.of(2027, 4, 30), next(schedule, due = LocalDate.of(2027, 4, 15), doneOn = LocalDate.of(2027, 4, 15)))
        assertEquals(LocalDate.of(2027, 5, 15), next(schedule, due = LocalDate.of(2027, 4, 30), doneOn = LocalDate.of(2027, 4, 30)))
    }

    @Test
    fun theSuggestedFirstDateIsTheNearestPickedDay() {
        assertEquals(LocalDate.of(2027, 3, 20), suggestedFirstDueDate(plants, today = LocalDate.of(2027, 3, 11)))
        assertEquals(LocalDate.of(2027, 3, 10), suggestedFirstDueDate(plants, today = LocalDate.of(2027, 3, 10)))
    }

    @Test
    fun aOneDaySchedulesSingleDayIsKnownAndASeveralDayOneHasNone() {
        assertEquals(15, Schedule.DayOfMonth(15).singleDay)
        assertEquals(Schedule.DayOfMonth.LAST_DAY, Schedule.DayOfMonth(Schedule.DayOfMonth.LAST_DAY).singleDay)
        assertNull(plants.singleDay)
        assertEquals(3, plants.timesPerMonth)
        assertEquals(2, Schedule.DayOfMonth(setOf(1, 31), lastDay = true).timesPerMonth)
    }

    @Test(expected = IllegalArgumentException::class)
    fun aScheduleWithNoDaysIsRejected() {
        Schedule.DayOfMonth(emptySet(), lastDay = false)
    }

    @Test(expected = IllegalArgumentException::class)
    fun aDayPastTheThirtyFirstIsRejected() {
        Schedule.DayOfMonth(setOf(10, 32))
    }

    private fun next(schedule: Schedule, due: LocalDate, doneOn: LocalDate) =
        nextDueDate(schedule, due, ChoreAction.Completed(doneOn), today = doneOn)
}
