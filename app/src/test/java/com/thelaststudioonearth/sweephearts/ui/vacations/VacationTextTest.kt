package com.thelaststudioonearth.sweephearts.ui.vacations

import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.VacationRule
import com.thelaststudioonearth.sweephearts.data.vacations.PlannedChore
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import com.thelaststudioonearth.sweephearts.schedule.VacationChoice
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class VacationTextTest {

    private val start = LocalDate.of(2027, 7, 7)
    private val end = LocalDate.of(2027, 7, 13)

    @Test
    fun eachChoiceSaysWhereTheFirstOccurrenceInsideGoes() {
        assertEquals("Mow lawn: Jul 9 -> Jul 6", summary("Mow lawn", VacationChoice.Before))
        assertEquals("Mow lawn: Jul 9 -> Jul 14", summary("Mow lawn", VacationChoice.After))
        assertEquals("Mow lawn: Jul 9 -> Jul 6 and Jul 14", summary("Mow lawn", VacationChoice.BeforeAndAfter))
        assertEquals("Mow lawn: Jul 9 -> skipped", summary("Mow lawn", VacationChoice.Skip))
    }

    @Test
    fun datesAndLabelsReadNaturally() {
        assertEquals("Jul 7 - Jul 13", vacationDates(start, end))
        assertEquals(listOf("Before", "After", "Before and after", "Skip"), VacationChoice.entries.map { it.label })
    }

    private fun summary(name: String, choice: VacationChoice): String {
        val chore = HouseholdChore(name, name, null, null, Schedule.EveryXDays(7), LocalDate.of(2027, 7, 9), true, VacationRule.Ask)
        return moveSummary(PlannedChore(chore, LocalDate.of(2027, 7, 9), choice, asksTheHousehold = true), start, end)
    }
}