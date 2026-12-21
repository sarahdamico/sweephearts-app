package com.thelaststudioonearth.sweephearts.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class VacationsTest {

    // The spec's example vacation: Wed Jul 7 to Tue Jul 13, 2027.
    private val start = LocalDate.of(2027, 7, 7)
    private val end = LocalDate.of(2027, 7, 13)

    private fun vacation(choice: VacationChoice) = ChoreVacation(start, end, choice)

    @Test
    fun specExampleWaterPlantsBeforeAndAfter() {
        // Every 2 days, due the day before the vacation. Done that day, the next natural date (Jul 8)
        // falls inside, and the day-before slot has just been used, so it comes due the day after.
        val schedule = Schedule.EveryXDays(2)
        val dueJul6 = LocalDate.of(2027, 7, 6)
        assertEquals(dueJul6, dueDateWithVacation(schedule, dueJul6, vacation(VacationChoice.BeforeAndAfter)))
        assertEquals(
            LocalDate.of(2027, 7, 14),
            nextDueDate(schedule, dueJul6, ChoreAction.Completed(dueJul6), dueJul6, listOf(vacation(VacationChoice.BeforeAndAfter))),
        )
    }

    @Test
    fun specExampleMowLawnAfterThenBackToItsWeekday() {
        val fridays = Schedule.DaysOfWeek(setOf(DayOfWeek.FRIDAY))
        val dueFriJul9 = LocalDate.of(2027, 7, 9)
        val moved = dueDateWithVacation(fridays, dueFriJul9, vacation(VacationChoice.After))
        assertEquals(LocalDate.of(2027, 7, 14), moved)
        assertEquals(
            LocalDate.of(2027, 7, 16),
            nextDueDate(fridays, moved!!, ChoreAction.Completed(moved), moved, listOf(vacation(VacationChoice.After))),
        )
    }

    @Test
    fun specExampleCleanFridgeSkipped() {
        assertEquals(
            LocalDate.of(2027, 8, 10),
            dueDateWithVacation(Schedule.DayOfMonth(10), LocalDate.of(2027, 7, 10), vacation(VacationChoice.Skip)),
        )
    }

    @Test
    fun aDueDateInsideMovesPerChoice() {
        val daily = Schedule.EveryXDays(1)
        val dueJul9 = LocalDate.of(2027, 7, 9)
        assertEquals(LocalDate.of(2027, 7, 6), dueDateWithVacation(daily, dueJul9, vacation(VacationChoice.Before)))
        assertEquals(LocalDate.of(2027, 7, 14), dueDateWithVacation(daily, dueJul9, vacation(VacationChoice.After)))
        assertEquals(LocalDate.of(2027, 7, 6), dueDateWithVacation(daily, dueJul9, vacation(VacationChoice.BeforeAndAfter)))
        assertEquals(LocalDate.of(2027, 7, 14), dueDateWithVacation(daily, dueJul9, vacation(VacationChoice.Skip)))
    }

    @Test
    fun aDueDateOutsideIsLeftAlone() {
        val dueJul20 = LocalDate.of(2027, 7, 20)
        assertEquals(dueJul20, dueDateWithVacation(Schedule.EveryXDays(1), dueJul20, vacation(VacationChoice.Before)))
    }

    @Test
    fun aDailyChoreCollapsesAWeekIntoOneOccurrence() {
        // Done the day before, a daily Before chore has no more occurrences until after the vacation.
        val daily = Schedule.EveryXDays(1)
        val dayBefore = LocalDate.of(2027, 7, 6)
        assertEquals(
            LocalDate.of(2027, 7, 14),
            nextDueDate(daily, dayBefore, ChoreAction.Completed(dayBefore), dayBefore, listOf(vacation(VacationChoice.Before))),
        )
    }

    @Test
    fun aCompletionThatWouldLandInsideTakesTheDayBeforeWhenItIsStillAhead() {
        // Every 5 days, done Jul 3: Jul 8 is inside, and Jul 6 is still ahead, so Before gives Jul 6.
        val jul3 = LocalDate.of(2027, 7, 3)
        assertEquals(
            LocalDate.of(2027, 7, 6),
            nextDueDate(Schedule.EveryXDays(5), jul3, ChoreAction.Completed(jul3), jul3, listOf(vacation(VacationChoice.Before))),
        )
    }

    @Test
    fun skippingAOneTimeChoreInsideRetiresIt() {
        assertNull(dueDateWithVacation(Schedule.Once, LocalDate.of(2027, 7, 9), vacation(VacationChoice.Skip)))
        assertEquals(LocalDate.of(2027, 7, 6), dueDateWithVacation(Schedule.Once, LocalDate.of(2027, 7, 9), vacation(VacationChoice.Before)))
    }

    @Test
    fun aReplacementLandingInTheNextVacationMovesAgain() {
        val first = ChoreVacation(start, end, VacationChoice.After)
        val second = ChoreVacation(end.plusDays(1), end.plusDays(5), VacationChoice.After)
        assertEquals(LocalDate.of(2027, 7, 19), dueDateWithVacation(Schedule.EveryXDays(1), LocalDate.of(2027, 7, 9), first).let {
            applyVacations(Schedule.EveryXDays(1), it!!, LocalDate.MIN, listOf(first, second))
        })
    }

    @Test
    fun findsTheFirstOccurrenceInsideAVacation() {
        val fridays = Schedule.DaysOfWeek(setOf(DayOfWeek.FRIDAY))
        assertEquals(LocalDate.of(2027, 7, 9), firstOccurrenceInside(fridays, LocalDate.of(2027, 7, 2), vacation(VacationChoice.Skip)))
        assertNull(firstOccurrenceInside(Schedule.DayOfMonth(20), LocalDate.of(2027, 6, 20), vacation(VacationChoice.Skip)))
        assertNull(firstOccurrenceInside(Schedule.Once, LocalDate.of(2027, 7, 1), vacation(VacationChoice.Skip)))
    }
}
