package com.thelaststudioonearth.sweephearts.data.cleansweep

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CleanSweepCalendarTest {

    @Test
    fun theYearsReviewUnlocksOnChristmasEve() {
        assertEquals(2027, CleanSweepCalendar.latestYear(LocalDate.of(2027, 12, 24)))
        assertEquals(2027, CleanSweepCalendar.latestYear(LocalDate.of(2027, 12, 31)))
    }

    @Test
    fun lastYearsReviewStaysOpenWhileItsHistoryLasts() {
        assertEquals(2026, CleanSweepCalendar.latestYear(LocalDate.of(2027, 2, 1)))
        assertEquals(2026, CleanSweepCalendar.latestYear(LocalDate.of(2027, 6, 30)))
        assertNull(CleanSweepCalendar.latestYear(LocalDate.of(2027, 7, 1)))
        assertNull(CleanSweepCalendar.latestYear(LocalDate.of(2027, 12, 23)))
    }

    @Test
    fun theCardShowsFromChristmasEveThroughJanuary() {
        assertNull(CleanSweepCalendar.cardYear(LocalDate.of(2027, 12, 23)))
        assertEquals(2027, CleanSweepCalendar.cardYear(LocalDate.of(2027, 12, 24)))
        assertEquals(2027, CleanSweepCalendar.cardYear(LocalDate.of(2028, 1, 31)))
        assertNull(CleanSweepCalendar.cardYear(LocalDate.of(2028, 2, 1)))
    }
}