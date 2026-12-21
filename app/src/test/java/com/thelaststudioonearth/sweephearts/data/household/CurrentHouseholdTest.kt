package com.thelaststudioonearth.sweephearts.data.household

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurrentHouseholdTest {

    @Test
    fun keepsTheStoredChoiceWhileTheyStillBelong() {
        assertEquals("cabin", resolveCurrentHousehold("cabin", listOf("home", "cabin")))
    }

    @Test
    fun fallsBackToTheFirstHouseholdWhenTheStoredOneIsGone() {
        assertEquals("home", resolveCurrentHousehold("deleted", listOf("home", "cabin")))
        assertEquals("home", resolveCurrentHousehold(null, listOf("home", "cabin")))
    }

    @Test
    fun isNullWithNoHouseholds() {
        assertNull(resolveCurrentHousehold("home", emptyList()))
        assertNull(resolveCurrentHousehold(null, emptyList()))
    }

    @Test
    fun leavingTheCurrentHouseholdMovesToAnotherOne() {
        assertEquals("cabin", householdAfterLeaving("home", "home", listOf("home", "cabin")))
    }

    @Test
    fun leavingAnotherHouseholdKeepsTheCurrentOne() {
        assertEquals("home", householdAfterLeaving("cabin", "home", listOf("home", "cabin", "beach")))
    }

    @Test
    fun leavingTheOnlyHouseholdLeavesNone() {
        assertNull(householdAfterLeaving("home", "home", listOf("home")))
    }
}
