package com.thelaststudioonearth.sweephearts.data.shopping

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingListTest {

    private val costco = ShoppingStore("costco", "Costco")
    private val aldi = ShoppingStore("aldi", "aldi")

    @Test
    fun positionsGoBetweenNeighboursAndPastTheEnds() {
        assertEquals(1024.0, positionBetween(null, null), 0.0)
        assertEquals(2048.0, positionBetween(1024.0, null), 0.0)
        assertEquals(0.0, positionBetween(null, 1024.0), 0.0)
        assertEquals(1536.0, positionBetween(1024.0, 2048.0), 0.0)
    }

    @Test
    fun manyReordersIntoTheSameGapStayDistinctAndOrdered() {
        var low = 1024.0
        val high = 2048.0
        repeat(40) {
            val next = positionBetween(low, high)
            assertTrue("Position $it collided", next > low && next < high)
            low = next
        }
    }

    @Test
    fun newItemsGoToTheBottomOfTheirStore() {
        val items = listOf(item("milk", "costco", 1024.0), item("eggs", "costco", 2048.0), item("bread", null, 9000.0))
        assertEquals(3072.0, positionAtEnd(items, "costco"), 0.0)
        assertEquals(1024.0, positionAtEnd(items, "aldi"), 0.0)
        assertEquals(10024.0, positionAtEnd(items, null), 0.0)
    }

    @Test
    fun duplicatesMatchIgnoringCaseAndSpacesOnTheSameStoreOnly() {
        val items = listOf(item("Milk", "costco", 1.0))
        assertEquals("Milk", findDuplicate(items, "  milk ", "costco")?.name)
        assertNull(findDuplicate(items, "milk", "aldi"))
        assertNull(findDuplicate(items, "milk", null))
    }

    @Test
    fun aCheckedItemIsntADuplicate() {
        assertNull(findDuplicate(listOf(item("Milk", "costco", 1.0, checked = true)), "milk", "costco"))
    }

    @Test
    fun allGroupsEveryStoreAlphabeticallyThenAnyStore() {
        val items = listOf(item("bread", null, 1.0), item("milk", "costco", 1.0))
        val groups = groupItems(items, listOf(costco, aldi), StoreFilter.All)
        assertEquals(listOf("aldi", "Costco", "Any store"), groups.map { it.title })
        assertEquals(emptyList<ShoppingListItem>(), groups.first().items)
    }

    @Test
    fun aStoreChipShowsThatStorePlusAnyStore() {
        val items = listOf(item("bread", null, 1.0), item("milk", "costco", 1.0), item("chips", "aldi", 1.0))
        val groups = groupItems(items, listOf(costco, aldi), StoreFilter.Store("costco"))
        assertEquals(listOf("Costco", "Any store"), groups.map { it.title })
        assertEquals(listOf("milk"), groups.first().items.map { it.name })
    }

    @Test
    fun anyStoreAppearsOnlyWithItemsAndCollectsItemsWhoseStoreIsGone() {
        assertEquals(listOf("Costco"), groupItems(emptyList(), listOf(costco), StoreFilter.All).map { it.title })
        val orphan = item("soap", "deleted-store", 1.0)
        assertEquals(listOf("soap"), groupItems(listOf(orphan), listOf(costco), StoreFilter.All).last().items.map { it.name })
    }

    @Test
    fun itemsKeepTheHouseholdsOrder() {
        val items = listOf(item("c", "costco", 3.0), item("a", "costco", 1.0), item("b", "costco", 2.0))
        assertEquals(listOf("a", "b", "c"), groupItems(items, listOf(costco), StoreFilter.All).single().items.map { it.name })
    }

    @Test
    fun movingDownTwoPlacesLandsBetweenTheNewNeighbours() {
        val group = listOf(item("a", "costco", 1.0), item("b", "costco", 2.0), item("c", "costco", 3.0), item("d", "costco", 4.0))
        assertEquals(3.5, positionAfterMove(group, group[0], steps = 2)!!, 0.0)
        assertEquals(1.5, positionAfterMove(group, group[3], steps = -2)!!, 0.0)
    }

    @Test
    fun movingPastTheEndsStopsAtTheEnds() {
        val group = listOf(item("a", "costco", 1.0), item("b", "costco", 2.0))
        assertEquals(1026.0, positionAfterMove(group, group[0], steps = 10)!!, 0.0)
        assertEquals(1.0 - 1024.0, positionAfterMove(group, group[1], steps = -10)!!, 0.0)
        assertNull(positionAfterMove(group, group[0], steps = 0))
        assertNull(positionAfterMove(group, group[0], steps = -1))
    }

    private fun item(name: String, storeId: String?, position: Double, checked: Boolean = false) =
        ShoppingListItem(id = name, name = name, storeId = storeId, position = position, checked = checked)
}
