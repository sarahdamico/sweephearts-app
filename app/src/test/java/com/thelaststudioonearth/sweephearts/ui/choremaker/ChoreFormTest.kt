package com.thelaststudioonearth.sweephearts.ui.choremaker

import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.VacationRule
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

class ChoreFormTest {

    // A Wednesday.
    private val today = LocalDate.of(2027, 3, 17)

    @Test
    fun aNewChoreIsOneTimeAndDueToday() {
        val form = ChoreForm.new(today)
        assertEquals(RepeatKind.Once, form.repeat)
        assertEquals(today, form.dueDate)
        assertEquals(VacationRule.Ask, form.vacationRule)
        assertNull(form.assignedTo)
    }

    @Test
    fun aNewChoreFromTheChoreMakerRepeatsEverySevenDaysFromToday() {
        val form = ChoreForm.new(today, repeatsWeekly = true)
        assertEquals(RepeatKind.EveryXDays, form.repeat)
        assertEquals("7", form.intervalDays)
        assertEquals(today, form.dueDate)
        assertEquals(Schedule.EveryXDays(7), form.copy(name = "Mop").toDraft()?.schedule)
    }

    @Test
    fun changingTheScheduleMovesTheDueDateToTheNewSuggestion() {
        val form = ChoreForm.new(today)
            .withSchedule(today) { it.copy(repeat = RepeatKind.DaysOfWeek, weekdays = setOf(DayOfWeek.FRIDAY)) }
        assertEquals(LocalDate.of(2027, 3, 19), form.dueDate)

        val monthly = form.withSchedule(today) { it.copy(repeat = RepeatKind.DayOfMonth, daysOfMonth = setOf(1)) }
        assertEquals(LocalDate.of(2027, 4, 1), monthly.dueDate)
    }

    @Test
    fun daysOfTheMonthNeedAtLeastOneDayAndKeepEveryPick() {
        val today = LocalDate.of(2027, 3, 11)
        val empty = ChoreForm.new(today).copy(name = "Water plants").withSchedule(today) { it.copy(repeat = RepeatKind.DayOfMonth) }
        assertEquals("Pick at least one day of the month.", empty.problem())

        val picked = empty.withSchedule(today) { it.copy(daysOfMonth = setOf(10, 20), lastDayOfMonth = true) }
        assertNull(picked.problem())
        assertEquals(Schedule.DayOfMonth(setOf(10, 20), lastDay = true), picked.toDraft()?.schedule)
        assertEquals(LocalDate.of(2027, 3, 20), picked.dueDate)
    }

    @Test
    fun aChosenDueDateSurvivesScheduleChanges() {
        val chosen = LocalDate.of(2027, 4, 12)
        val form = ChoreForm.new(today).withChosenDueDate(chosen)
            .withSchedule(today) { it.copy(repeat = RepeatKind.DayOfMonth, daysOfMonth = setOf(1)) }
        assertEquals(chosen, form.dueDate)
    }

    @Test
    fun anIncompleteScheduleLeavesTheDueDateAlone() {
        val form = ChoreForm.new(today).copy(name = "Mow").withSchedule(today) { it.copy(repeat = RepeatKind.DaysOfWeek) }
        assertEquals(today, form.dueDate)
        assertEquals("Pick at least one day of the week.", form.problem())
    }

    @Test
    fun namesAreRequiredAndAtMostSixtyCharacters() {
        assertEquals("Enter a name for the chore.", ChoreForm.new(today).copy(name = "  ").problem())
        assertNull(ChoreForm.new(today).copy(name = "a".repeat(60)).problem())
        assertEquals("Use 60 characters or fewer.", ChoreForm.new(today).copy(name = "a".repeat(61)).problem())
    }

    @Test
    fun intervalsMustBeAtLeastOne() {
        val base = ChoreForm.new(today).copy(name = "Water plants")
        assertEquals("Repeat every 1 day or more.", base.copy(repeat = RepeatKind.EveryXDays, intervalDays = "0").problem())
        assertEquals("Repeat every 1 day or more.", base.copy(repeat = RepeatKind.EveryXDays, intervalDays = "").problem())
        assertEquals(
            "Repeat every 1 week or more.",
            base.copy(repeat = RepeatKind.DaysOfWeek, weekdays = setOf(DayOfWeek.MONDAY), intervalWeeks = "0").problem(),
        )
    }

    @Test
    fun aValidFormBecomesADraftWithATrimmedName() {
        val draft = ChoreForm.new(today).copy(
            name = "  Water plants ",
            roomId = "kitchen",
            assignedTo = "sarah",
            repeat = RepeatKind.EveryXDays,
            intervalDays = "3",
            vacationRule = VacationRule.BeforeAndAfter,
        ).toDraft()
        assertEquals("Water plants", draft?.name)
        assertEquals(Schedule.EveryXDays(3), draft?.schedule)
        assertEquals("kitchen", draft?.roomId)
        assertEquals("sarah", draft?.assignedTo)
        assertEquals(VacationRule.BeforeAndAfter, draft?.vacationRule)
    }

    @Test
    fun editingAChoreRestoresEveryScheduleAndRoundTrips() {
        val schedules = listOf(
            Schedule.Once,
            Schedule.EveryXDays(4),
            Schedule.DaysOfWeek(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY), 3),
            Schedule.DayOfMonth(Schedule.DayOfMonth.LAST_DAY),
            Schedule.DayOfMonth(setOf(10, 20), lastDay = true),
            Schedule.DayOfYear(Month.FEBRUARY, 29),
        )
        for (schedule in schedules) {
            val chore = HouseholdChore("id", "Chore", "room", "mike", schedule, LocalDate.of(2027, 5, 1), true, VacationRule.After)
            val draft = ChoreForm.editing(chore).toDraft()
            assertEquals(schedule, draft?.schedule)
            assertEquals(LocalDate.of(2027, 5, 1), draft?.dueDate)
            assertEquals("mike", draft?.assignedTo)
        }
    }

    @Test
    fun aKidsChoreNeedsAnAmountAndKeepsItInCents() {
        val form = ChoreForm.new(today).copy(name = "Feed the cat", assignedTo = "kid", assigneeIsKid = true)

        assertEquals("Enter what the chore pays, from $0.01 to $1,000.00.", form.problem())
        assertEquals("Enter what the chore pays, from $0.01 to $1,000.00.", form.copy(amount = "0").problem())
        assertEquals(150L, form.copy(amount = "1.50").toDraft()?.rewardCents)
    }

    @Test
    fun anAdultsChoreSavesNoAmount() {
        val form = ChoreForm.new(today).copy(name = "Mow lawn", assignedTo = "sarah", assigneeIsKid = false, amount = "5")

        assertEquals(null, form.toDraft()?.rewardCents)
    }
}