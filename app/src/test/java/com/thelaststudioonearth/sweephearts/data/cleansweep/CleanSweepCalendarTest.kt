package com.thelaststudioonearth.sweephearts.data.cleansweep

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CleanSweepCalendarTest {

    @Test
    fun thisYearCanAlwaysBeOpenedAndIsSoFarUntilChristmasEve() {
        assertEquals(listOf(2027), CleanSweepCalendar.openableYears(LocalDate.of(2027, 7, 1)))
        assertEquals(listOf(2027), CleanSweepCalendar.openableYears(LocalDate.of(2027, 12, 31)))
        assertTrue(CleanSweepCalendar.isSoFar(2027, LocalDate.of(2027, 12, 23)))
        assertFalse(CleanSweepCalendar.isSoFar(2027, LocalDate.of(2027, 12, 24)))
        assertFalse(CleanSweepCalendar.isSoFar(2026, LocalDate.of(2027, 3, 1)))
    }

    @Test
    fun lastYearsReviewStaysOpenWhileItsHistoryLasts() {
        assertEquals(listOf(2027, 2026), CleanSweepCalendar.openableYears(LocalDate.of(2027, 1, 1)))
        assertEquals(listOf(2027, 2026), CleanSweepCalendar.openableYears(LocalDate.of(2027, 6, 30)))
        assertEquals(listOf(2027), CleanSweepCalendar.openableYears(LocalDate.of(2027, 7, 1)))
    }

    @Test
    fun theCardShowsFromChristmasEveThroughJanuary() {
        assertNull(CleanSweepCalendar.cardYear(LocalDate.of(2027, 12, 23)))
        assertEquals(2027, CleanSweepCalendar.cardYear(LocalDate.of(2027, 12, 24)))
        assertEquals(2027, CleanSweepCalendar.cardYear(LocalDate.of(2028, 1, 31)))
        assertNull(CleanSweepCalendar.cardYear(LocalDate.of(2028, 2, 1)))
    }
}