package com.thelaststudioonearth.sweephearts.data.vacations

import com.thelaststudioonearth.sweephearts.data.chores.ChoreDraft
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.VacationRule
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import com.thelaststudioonearth.sweephearts.schedule.VacationChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

class VacationPlanTest {

    private val start = LocalDate.of(2027, 7, 7)
    private val end = LocalDate.of(2027, 7, 13)
    private val today = LocalDate.of(2027, 7, 1)

    @Test
    fun onlyChoresWithAnOccurrenceInsideAreAffected() {
        val inside = chore("Mow lawn", Schedule.DaysOfWeek(setOf(DayOfWeek.FRIDAY)), LocalDate.of(2027, 7, 2), VacationRule.After)
        val outside = chore("Pay rent", Schedule.DayOfMonth(20), LocalDate.of(2027, 7, 20), VacationRule.After)
        val retired = chore("Gutters", Schedule.Once, LocalDate.of(2027, 7, 9), VacationRule.After).copy(active = false)

        val plan = planVacation(listOf(inside, outside, retired), start, end, emptyMap())

        assertEquals(listOf("Mow lawn"), plan.map { it.chore.name })
        assertEquals(LocalDate.of(2027, 7, 9), plan.single().firstInside)
    }

    @Test
    fun rulesDecideOnTheirOwnAndAskWaitsForAnAnswer() {
        val decided = chore("Water plants", Schedule.EveryXDays(1), LocalDate.of(2027, 7, 9), VacationRule.BeforeAndAfter)
        val asks = chore("Clean fridge", Schedule.DayOfMonth(10), LocalDate.of(2027, 7, 10), VacationRule.Ask)

        val unanswered = planVacation(listOf(decided, asks), start, end, emptyMap())
        assertEquals(VacationChoice.BeforeAndAfter, unanswered.single { it.chore.name == "Water plants" }.choice)
        assertNull(unanswered.single { it.chore.name == "Clean fridge" }.choice)

        val answered = planVacation(listOf(decided, asks), start, end, mapOf(asks.id to VacationChoice.Skip))
        val fridge = answered.single { it.chore.name == "Clean fridge" }
        assertEquals(VacationChoice.Skip, fridge.choice)
        assertEquals(LocalDate.of(2027, 8, 10), fridge.newDueDate(start, end))
    }

    @Test
    fun anUnansweredChoreKeepsItsDueDateAndASkippedOneTimeChoreRetires() {
        val oneTime = chore("Gutters", Schedule.Once, LocalDate.of(2027, 7, 9), VacationRule.Ask)
        assertEquals(oneTime.dueDate, planVacation(listOf(oneTime), start, end, emptyMap()).single().newDueDate(start, end))
        assertNull(planVacation(listOf(oneTime), start, end, mapOf(oneTime.id to VacationChoice.Skip)).single().newDueDate(start, end))
    }

    @Test
    fun theAskRuleFallsBackToSkipWithoutAStoredChoice() {
        assertEquals(VacationChoice.Skip, VacationRule.Ask.defaultChoice())
        assertEquals(VacationChoice.Before, VacationRule.Before.defaultChoice())
        assertEquals(VacationChoice.Skip, VacationRule.Skip.defaultChoice())
    }

    @Test
    fun aSkipChoreIsDecidedWithoutAskingAndMovesExactlyLikeAnAskChoreAnsweredSkip() {
        val schedules = listOf(
            Schedule.EveryXDays(2) to LocalDate.of(2027, 7, 9),
            Schedule.DaysOfWeek(setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY)) to LocalDate.of(2027, 7, 9),
            Schedule.DayOfMonth(setOf(10, 20), lastDay = true) to LocalDate.of(2027, 7, 10),
            Schedule.DayOfYear(Month.JULY, 8) to LocalDate.of(2027, 7, 8),
            Schedule.Once to LocalDate.of(2027, 7, 9),
        )
        for ((schedule, due) in schedules) {
            val skips = chore("Skips", schedule, due, VacationRule.Skip)
            val asks = chore("Asks", schedule, due, VacationRule.Ask)

            val planned = planVacation(listOf(skips), start, end, emptyMap()).single()
            val answered = planVacation(listOf(asks), start, end, mapOf(asks.id to VacationChoice.Skip)).single()

            assertFalse("$schedule shouldn't ask", planned.asksTheHousehold)
            assertEquals(VacationChoice.Skip, planned.choice)
            assertEquals("$schedule", answered.newDueDate(start, end), planned.newDueDate(start, end))
        }
    }

    @Test
    fun aSkipChoreComesBackAtItsFirstNormalOccurrenceAfterTheVacation() {
        fun movedTo(schedule: Schedule, due: LocalDate) =
            planVacation(listOf(chore("Chore", schedule, due, VacationRule.Skip)), start, end, emptyMap()).single().newDueDate(start, end)

        assertEquals(LocalDate.of(2027, 7, 16), movedTo(Schedule.DaysOfWeek(setOf(DayOfWeek.FRIDAY)), LocalDate.of(2027, 7, 9)))
        assertEquals(LocalDate.of(2027, 7, 20), movedTo(Schedule.DayOfMonth(setOf(10, 20), lastDay = true), LocalDate.of(2027, 7, 10)))
        assertEquals(LocalDate.of(2028, 7, 8), movedTo(Schedule.DayOfYear(Month.JULY, 8), LocalDate.of(2027, 7, 8)))
        // A one-time chore inside the vacation is retired.
        assertNull(movedTo(Schedule.Once, LocalDate.of(2027, 7, 9)))
    }

    @Test
    fun datesMustBeCompleteInOrderFromTodayAndNotOverlap() {
        val existing = HouseholdVacation("v", "Beach", start, end, emptyMap(), emptyMap(), emptyMap(), emptyMap())
        assertEquals("Pick the first and last days.", vacationDatesProblem(null, end, today, emptyList()))
        assertEquals("A vacation can start today at the earliest.", vacationDatesProblem(today.minusDays(1), end, today, emptyList()))
        assertEquals("The last day can't be before the first.", vacationDatesProblem(end, start, today, emptyList()))
        assertEquals("That overlaps another vacation.", vacationDatesProblem(end, end.plusDays(3), today, listOf(existing)))
        assertNull(vacationDatesProblem(end.plusDays(1), end.plusDays(3), today, listOf(existing)))
        assertNull(vacationDatesProblem(today, today, today, emptyList()))
    }

    @Test
    fun aChoreIsAskedAboutOnlyVacationsNotYetOverThatCoverOneOfItsOccurrences() {
        val beach = vacation("beach", start, end)
        val past = vacation("past", LocalDate.of(2027, 6, 1), LocalDate.of(2027, 6, 5))
        val later = vacation("later", LocalDate.of(2027, 9, 1), LocalDate.of(2027, 9, 3))
        val weekly = Schedule.DaysOfWeek(setOf(DayOfWeek.FRIDAY))

        val covering = vacationsCovering(weekly, LocalDate.of(2027, 7, 2), listOf(past, beach, later), today)

        assertEquals(listOf("beach", "later"), covering.map { it.id })
        assertEquals(emptyList<HouseholdVacation>(), vacationsCovering(Schedule.Once, LocalDate.of(2027, 7, 20), listOf(beach), today))
    }

    @Test
    fun aFirstDueDateInsideAVacationMovesByTheAnswerOrTheRule() {
        val beach = vacation("beach", start, end)
        val asks = draft(Schedule.EveryXDays(7), LocalDate.of(2027, 7, 9), VacationRule.Ask)
        val after = draft(Schedule.EveryXDays(7), LocalDate.of(2027, 7, 9), VacationRule.After)

        assertEquals(LocalDate.of(2027, 7, 6), asks.withDueDateOutside(listOf(beach), mapOf("beach" to VacationChoice.Before)).dueDate)
        assertEquals(LocalDate.of(2027, 7, 14), after.withDueDateOutside(listOf(beach), emptyMap()).dueDate)
        // Outside the vacation, nothing moves.
        assertEquals(LocalDate.of(2027, 7, 20), after.copy(dueDate = LocalDate.of(2027, 7, 20)).withDueDateOutside(listOf(beach), emptyMap()).dueDate)
    }

    @Test
    fun aOneTimeChoreTheVacationWouldSkipKeepsItsFirstDueDate() {
        val beach = vacation("beach", start, end)
        val oneTime = draft(Schedule.Once, LocalDate.of(2027, 7, 9), VacationRule.Ask)

        assertEquals(oneTime.dueDate, oneTime.withDueDateOutside(listOf(beach), mapOf("beach" to VacationChoice.Skip)).dueDate)
    }

    @Test
    fun aMoveIsUndoneOnlyWhileTheChoreIsStillWhereTheVacationPutIt() {
        val beach = HouseholdVacation(
            "beach", "Beach trip", start, end, emptyMap(),
            originalDueDates = mapOf("lawn" to LocalDate.of(2027, 7, 9), "gutters" to LocalDate.of(2027, 7, 9)),
            movedDueDates = mapOf("lawn" to LocalDate.of(2027, 7, 14)),
            moveEntryIds = emptyMap(),
        )
        val lawn = chore("lawn", Schedule.EveryXDays(7), LocalDate.of(2027, 7, 14), VacationRule.After)
        val gutters = chore("gutters", Schedule.Once, LocalDate.of(2027, 7, 9), VacationRule.Ask).copy(active = false)

        assertTrue(beach.stillHasItsMove("lawn", lawn))
        // Pushed since the vacation moved it.
        assertFalse(beach.stillHasItsMove("lawn", lawn.copy(dueDate = LocalDate.of(2027, 7, 20))))
        // A retired one-time chore is still retired, or gone from the list; reactivated, it's been edited.
        assertTrue(beach.stillHasItsMove("gutters", gutters))
        assertTrue(beach.stillHasItsMove("gutters", null))
        assertFalse(beach.stillHasItsMove("gutters", gutters.copy(active = true)))
        // A chore the vacation never moved has nothing to undo.
        assertFalse(beach.stillHasItsMove("dishes", lawn.copy(id = "dishes")))
    }

    @Test
    fun undoingMovesForAnEditRestoresOnlyChoresStillInPlace() {
        val beach = HouseholdVacation(
            "beach", "Beach trip", start, end, emptyMap(),
            originalDueDates = mapOf("lawn" to LocalDate.of(2027, 7, 9), "plants" to LocalDate.of(2027, 7, 8)),
            movedDueDates = mapOf("lawn" to LocalDate.of(2027, 7, 14), "plants" to LocalDate.of(2027, 7, 6)),
            moveEntryIds = emptyMap(),
        )
        val lawn = chore("lawn", Schedule.EveryXDays(7), LocalDate.of(2027, 7, 14), VacationRule.After)
        val plants = chore("plants", Schedule.EveryXDays(2), LocalDate.of(2027, 7, 20), VacationRule.BeforeAndAfter)

        val undone = beach.undoMovesIn(listOf(lawn, plants)).associate { it.id to it.dueDate }

        assertEquals(LocalDate.of(2027, 7, 9), undone["lawn"])
        assertEquals(LocalDate.of(2027, 7, 20), undone["plants"])
    }

    private fun vacation(id: String, start: LocalDate, end: LocalDate) =
        HouseholdVacation(id, id, start, end, emptyMap(), emptyMap(), emptyMap(), emptyMap())

    private fun draft(schedule: Schedule, dueDate: LocalDate, rule: VacationRule) = ChoreDraft("Chore", null, null, schedule, dueDate, rule)

    private fun chore(name: String, schedule: Schedule, dueDate: LocalDate, rule: VacationRule) =
        HouseholdChore(name, name, null, null, schedule, dueDate, true, rule)
}
