package com.thelaststudioonearth.sweephearts.ui.chores

import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.VacationRule
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ChoresTabLogicTest {

    // A Wednesday.
    private val today = LocalDate.of(2027, 3, 17)
    private val me = "sarah"

    private val overdue = chore("Overdue chore", today.minusDays(2))
    private val dueToday = chore("Today chore", today)
    private val dueTomorrow = chore("Tomorrow chore", today.plusDays(1))
    private val inThreeDays = chore("Three days chore", today.plusDays(3))
    private val inTenDays = chore("Ten days chore", today.plusDays(10))
    private val all = listOf(inTenDays, inThreeDays, dueTomorrow, dueToday, overdue)

    @Test
    fun eachRangeShowsItsDaysPlusEverythingOverdue() {
        assertEquals(listOf("Overdue chore", "Today chore"), shown(DateRange.Today))
        assertEquals(listOf("Overdue chore", "Today chore", "Tomorrow chore"), shown(DateRange.TodayAndTomorrow))
        assertEquals(listOf("Overdue chore", "Today chore", "Tomorrow chore", "Three days chore"), shown(DateRange.Next7Days))
        assertEquals(listOf("Overdue chore", "Today chore", "Tomorrow chore", "Three days chore", "Ten days chore"), shown(DateRange.All))
    }

    @Test
    fun theSeventhDayIsIncludedAndTheEighthIsNot() {
        val sixDaysOut = chore("Day six", today.plusDays(6))
        val sevenDaysOut = chore("Day seven", today.plusDays(7))
        val names = sectionChores(listOf(sixDaysOut, sevenDaysOut), today, DateRange.Next7Days, Whose.AllChores, me)
            .flatMap { it.chores }.map { it.name }
        assertEquals(listOf("Day six"), names)
    }

    @Test
    fun sectionsComeInOrderWithTheirTitles() {
        val titles = sectionChores(all, today, DateRange.All, Whose.AllChores, me).map { it.title }
        assertEquals(listOf("Overdue", "Today", "Tomorrow", "Sat, Mar 20", "Sat, Mar 27"), titles)
    }

    @Test
    fun overdueChoresShareOneSectionWhateverTheirDate() {
        val longOverdue = chore("Long overdue", today.minusDays(30))
        val sections = sectionChores(listOf(overdue, longOverdue), today, DateRange.Today, Whose.AllChores, me)
        assertEquals(1, sections.size)
        assertEquals(listOf("Long overdue", "Overdue chore"), sections.single().chores.map { it.name })
    }

    @Test
    fun choresAreAlphabeticalWithinASection() {
        val sections = sectionChores(
            listOf(chore("wipe", today), chore("Dishes", today), chore("mop", today)),
            today, DateRange.Today, Whose.AllChores, me,
        )
        assertEquals(listOf("Dishes", "mop", "wipe"), sections.single().chores.map { it.name })
    }

    @Test
    fun mineMeansAssignedToMeOrToAnyone() {
        val chores = listOf(
            chore("Mine", today, assignedTo = me),
            chore("Anyone's", today, assignedTo = null),
            chore("Mike's", today, assignedTo = "mike"),
        )
        assertEquals(listOf("Anyone's", "Mine"), sectionChores(chores, today, DateRange.Today, Whose.Mine, me).flatMap { it.chores }.map { it.name })
        assertEquals(3, sectionChores(chores, today, DateRange.Today, Whose.AllChores, me).flatMap { it.chores }.size)
    }

    @Test
    fun retiredChoresNeverShow() {
        val retired = chore("Retired", today).copy(active = false)
        assertEquals(emptyList<ChoreSection>(), sectionChores(listOf(retired), today, DateRange.All, Whose.AllChores, me))
    }

    @Test
    fun overdueLabelsUseTheWeekdayWithinAWeek() {
        assertEquals("due Mon", overdueLabel(today.minusDays(2), today))
        assertEquals("due Thu", overdueLabel(today.minusDays(6), today))
        assertEquals("due Mar 10", overdueLabel(today.minusDays(7), today))
    }

    @Test
    fun futureChoresAlsoOfferDueNow() {
        val actions = listOf(ChoreSwipeAction.Backdate, ChoreSwipeAction.Push, ChoreSwipeAction.Skip)
        assertEquals(actions, swipeActionsFor(overdue, today))
        assertEquals(actions, swipeActionsFor(dueToday, today))
        assertEquals(actions + ChoreSwipeAction.DueNow, swipeActionsFor(dueTomorrow, today))
    }

    private fun shown(range: DateRange) =
        sectionChores(all, today, range, Whose.AllChores, me).flatMap { it.chores }.map { it.name }

    private fun chore(name: String, dueDate: LocalDate, assignedTo: String? = null) = HouseholdChore(
        id = name,
        name = name,
        roomId = null,
        assignedTo = assignedTo,
        schedule = Schedule.EveryXDays(1),
        dueDate = dueDate,
        active = true,
        vacationRule = VacationRule.Ask,
    )
}
