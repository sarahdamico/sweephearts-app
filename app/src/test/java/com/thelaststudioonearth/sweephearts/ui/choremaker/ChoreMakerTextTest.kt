package com.thelaststudioonearth.sweephearts.ui.choremaker

import com.thelaststudioonearth.sweephearts.schedule.Schedule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

class ChoreMakerTextTest {

    @Test
    fun summarizesEachSchedule() {
        assertEquals("One-time", ChoreMakerText.scheduleSummary(Schedule.Once))
        assertEquals("Every day", ChoreMakerText.scheduleSummary(Schedule.EveryXDays(1)))
        assertEquals("Every 3 days", ChoreMakerText.scheduleSummary(Schedule.EveryXDays(3)))
        assertEquals(
            "Every 2 weeks: Mon, Thu",
            ChoreMakerText.scheduleSummary(Schedule.DaysOfWeek(setOf(DayOfWeek.THURSDAY, DayOfWeek.MONDAY), 2)),
        )
        assertEquals("Every week: Mon, Wed, Fri", ChoreMakerText.scheduleSummary(Schedule.DaysOfWeek(setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY))))
        assertEquals("Monthly on the 15th", ChoreMakerText.scheduleSummary(Schedule.DayOfMonth(15)))
        assertEquals("Last day of the month", ChoreMakerText.scheduleSummary(Schedule.DayOfMonth(Schedule.DayOfMonth.LAST_DAY)))
        assertEquals("Monthly on the 1st and 15th", ChoreMakerText.scheduleSummary(Schedule.DayOfMonth(setOf(15, 1))))
        assertEquals("Monthly on the 15th and last day", ChoreMakerText.scheduleSummary(Schedule.DayOfMonth(setOf(15), lastDay = true)))
        assertEquals("Monthly on the 10th, 20th, and last day", ChoreMakerText.scheduleSummary(Schedule.DayOfMonth(setOf(20, 10), lastDay = true)))
        assertEquals("Mar 15 every year", ChoreMakerText.scheduleSummary(Schedule.DayOfYear(Month.MARCH, 15)))
    }

    @Test
    fun ordinalsHandleTheTeens() {
        assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "23rd", "31st"),
            listOf(1, 2, 3, 4, 11, 12, 13, 21, 22, 23, 31).map(ChoreMakerText::ordinal))
    }

    @Test
    fun dueDatesShowTheYearOnlyWhenItDiffers() {
        val today = LocalDate.of(2027, 3, 10)
        assertEquals("Due Mon, Mar 15", ChoreMakerText.dueDate(LocalDate.of(2027, 3, 15), today))
        assertEquals("Due Sat, Jan 1, 2028", ChoreMakerText.dueDate(LocalDate.of(2028, 1, 1), today))
    }
}
