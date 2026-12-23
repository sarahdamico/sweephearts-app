package com.thelaststudioonearth.sweephearts.ui.chores

import com.thelaststudioonearth.sweephearts.data.MemoryPhonePreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChoresFiltersTest {

    @Test
    fun savedChoicesReadBack() {
        assertEquals(DateRange.Next7Days, ChoresFilters.timeFrame(DateRange.Next7Days.name))
        assertEquals(Whose.Everyone, ChoresFilters.people(Whose.Everyone.name))
    }

    @Test
    fun nothingSavedOrSomethingUnknownMeansTheDefaults() {
        assertEquals(DateRange.Today, ChoresFilters.timeFrame(null))
        assertEquals(Whose.Mine, ChoresFilters.people(null))
        assertEquals(DateRange.Today, ChoresFilters.timeFrame("Fortnight"))
        assertEquals(Whose.Mine, ChoresFilters.people("AllChores"))
    }

    @Test
    fun eachPersonHasTheirOwnSavedChoices() {
        val preferences = MemoryPhonePreferences()
        preferences.set("sarah", ChoresFilters.TIME_FRAME_KEY, DateRange.All.name)

        assertEquals(DateRange.All.name, preferences.get("sarah", ChoresFilters.TIME_FRAME_KEY))
        assertNull(preferences.get("mike", ChoresFilters.TIME_FRAME_KEY))
    }
}