package com.thelaststudioonearth.sweephearts.data.shopping

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class FinishedTripTest {

    private val started = Instant.parse("2027-03-06T15:00:00Z")
    private val finished = Instant.parse("2027-03-06T15:45:00Z")

    @Test
    fun aStoredTripReadsBack() {
        val fields = mapOf(
            "boughtOn" to "2027-03-06",
            "items" to listOf(mapOf("name" to "Milk", "storeName" to "Aldi"), mapOf("name" to "Eggs", "storeName" to null)),
            "totalCents" to 4_210L,
        )

        assertEquals(
            FinishedTrip("t1", LocalDate.of(2027, 3, 6), listOf(BoughtItem("Milk", "Aldi"), BoughtItem("Eggs", null)), 4_210, started, finished),
            FinishedTrip.decode("t1", fields, started, finished),
        )
    }

    @Test
    fun aTripWithoutACostOrTimesStillReads() {
        val trip = FinishedTrip.decode("t1", mapOf("boughtOn" to "2027-03-06", "items" to emptyList<Any>(), "totalCents" to null), null, null)

        assertEquals(FinishedTrip("t1", LocalDate.of(2027, 3, 6), emptyList(), null, null, null), trip)
    }

    @Test
    fun aTripWithoutAValidDayIsIgnored() {
        assertNull(FinishedTrip.decode("t1", mapOf("totalCents" to 100L), started, finished))
        assertNull(FinishedTrip.decode("t1", mapOf("boughtOn" to "March 6"), started, finished))
    }

    @Test
    fun malformedItemsAreSkipped() {
        val fields = mapOf("boughtOn" to "2027-03-06", "items" to listOf("Milk", mapOf("storeName" to "Aldi"), mapOf("name" to "Eggs")))

        assertEquals(listOf(BoughtItem("Eggs", null)), FinishedTrip.decode("t1", fields, null, null)?.items)
    }

    @Test
    fun onlyCheckedItemsAreBoughtAndTheyKeepTheirStoresName() {
        val stores = listOf(ShoppingStore("t", "Target"), ShoppingStore("a", "Aldi"))
        val items = listOf(
            item("Soap", "t", checked = true),
            item("Gum", null, checked = true),
            item("Milk", "a", checked = true),
            item("Bread", "a", checked = false),
            item("Nails", "deletedStore", checked = true, position = 2.0),
        )

        assertEquals(
            listOf(BoughtItem("Milk", "Aldi"), BoughtItem("Soap", "Target"), BoughtItem("Gum", null), BoughtItem("Nails", null)),
            boughtItems(items, stores),
        )
    }

    @Test
    fun aTypedCostIsKnownUnknownOrInvalid() {
        assertEquals(TripCost.Known(8_213), TripCost.parse("82.13"))
        assertEquals(TripCost.Known(0), TripCost.parse("0"))
        assertEquals(TripCost.Known(125_000), TripCost.parse("1250"))
        assertEquals(TripCost.Known(1_000_000), TripCost.parse("10000.00"))
        assertEquals(TripCost.Unknown, TripCost.parse(""))
        assertEquals(TripCost.Unknown, TripCost.parse("  "))
        assertEquals(TripCost.Invalid, TripCost.parse("10000.01"))
        assertEquals(TripCost.Invalid, TripCost.parse("1.2.3"))
        assertEquals(TripCost.Invalid, TripCost.parse("."))
    }

    @Test
    fun onlyATripWithNothingBoughtAndNoCostIsNotKept() {
        val milk = listOf(BoughtItem("Milk", null))
        assertTrue(isWorthRecording(milk, 500))
        assertTrue(isWorthRecording(milk, null))
        assertTrue(isWorthRecording(emptyList(), 500))
        assertFalse(isWorthRecording(emptyList(), null))
    }

    private fun item(name: String, storeId: String?, checked: Boolean, position: Double = 1.0) = ShoppingListItem(name, name, storeId, position, checked)
}
