package com.thelaststudioonearth.sweephearts.shopping

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.pickOption
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.ui.shopping.ADD_ITEM_BUTTON_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.ADD_ITEM_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.ADD_ITEM_STORE_PICKER_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.ITEM_STORE_PICKER_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.dragHandleTag
import com.thelaststudioonearth.sweephearts.ui.shopping.editItemTag
import com.thelaststudioonearth.sweephearts.ui.shopping.shoppingItemTag
import com.thelaststudioonearth.sweephearts.ui.shopping.storeGroupTag
import com.thelaststudioonearth.sweephearts.ui.shopping.storeMenuTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.isPopup
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.ui.shopping.STORE_FILTER_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.ADD_STORE_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.CONFIRM_ADD_ITEM_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.STORE_NAME_FIELD_TAG
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.thelaststudioonearth.sweephearts.harness.press

@RunWith(AndroidJUnit4::class)
class ShoppingListsTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    @Test
    fun theStoreDropdownListsStoresAlphabeticallyAndAStoreShowsItsItemsAndAnyStores() {
        start {
            store("costco", "Costco")
            store("aldi", "Aldi")
            item("milk", "Milk", "costco", 1.0)
            item("chips", "Chips", "aldi", 1.0)
            item("soap", "Soap", null, 1.0)
        }
        compose.onNode(hasTestTag(STORE_FILTER_TAG) and hasText("All stores")).assertIsDisplayed()
        expectItems("Milk", "Chips", "Soap")

        compose.onNodeWithTag(STORE_FILTER_TAG).performClick()
        val menuTops = listOf("All stores", "Aldi", "Costco", "Add store").map {
            compose.onNode(hasText(it) and hasAnyAncestor(isPopup())).fetchSemanticsNode().boundsInRoot.top
        }
        assertEquals(menuTops.sorted(), menuTops)
        compose.onNode(hasText("Costco") and hasAnyAncestor(isPopup())).performClick()

        compose.waitFor(hasTestTag(STORE_FILTER_TAG) and hasText("Costco"))
        expectItems("Milk", "Soap")
        compose.onNodeWithTag(shoppingItemTag("Chips")).assertDoesNotExist()
        compose.onNodeWithTag(storeGroupTag("Aldi")).assertDoesNotExist()
    }

    @Test
    fun theStoreFilterIsNotRememberedAfterTheAppCloses() {
        start {
            store("costco", "Costco")
            item("milk", "Milk", "costco", 1.0)
        }
        compose.pickOption(STORE_FILTER_TAG, "Costco")
        compose.waitFor(hasTestTag(STORE_FILTER_TAG) and hasText("Costco"))

        app.launch()
        compose.waitFor(isTab("Shopping"))
        compose.onTab("Shopping").performClick()

        compose.waitFor(hasTestTag(STORE_FILTER_TAG) and hasText("All stores"))
    }

    @Test
    fun aStoreIsAddedFromTheStoreDropdown() {
        start { item("soap", "Soap", null, 1.0) }

        compose.onNodeWithTag(STORE_FILTER_TAG).performClick()
        compose.onNodeWithTag(ADD_STORE_TAG).performClick()
        compose.onNodeWithTag(STORE_NAME_FIELD_TAG).performTextReplacement("Target")
        compose.onNodeWithText("Save store").press()

        compose.waitFor(hasTestTag(storeGroupTag("Target")))
        compose.pickOption(STORE_FILTER_TAG, "Target")
        compose.waitFor(hasTestTag(STORE_FILTER_TAG) and hasText("Target"))
    }

    @Test
    fun addingAnItemOpensADialogWhoseStoreStartsAsTheFilteredStoreAndItGoesToTheBottom() {
        start {
            store("costco", "Costco")
            item("milk", "Milk", "costco", 1024.0)
        }
        compose.onNodeWithTag(ADD_ITEM_BUTTON_TAG).performClick()
        compose.onNodeWithTag(ADD_ITEM_STORE_PICKER_TAG).assertTextEquals("Store", "Any store")
        compose.onNodeWithText("Cancel").performClick()

        compose.pickOption(STORE_FILTER_TAG, "Costco")
        compose.onNodeWithTag(ADD_ITEM_BUTTON_TAG).performClick()
        compose.onNodeWithTag(ADD_ITEM_STORE_PICKER_TAG).assertTextEquals("Store", "Costco")
        compose.onNodeWithTag(ADD_ITEM_FIELD_TAG).performTextReplacement("Eggs")
        compose.onNodeWithTag(CONFIRM_ADD_ITEM_TAG).press()
        compose.waitForGone(hasTestTag(ADD_ITEM_FIELD_TAG))

        compose.waitFor(hasTestTag(shoppingItemTag("Eggs")))
        assertTrue(topOf("Milk") < topOf("Eggs"))
        val eggs = itemNamed("Eggs")
        assertEquals("costco", eggs.getString("storeId"))
        assertTrue((eggs.getDouble("position") ?: 0.0) > 1024.0)
        assertEquals(false, eggs.getBoolean("checked"))
    }

    @Test
    fun aDuplicateIsHighlightedInsteadOfAddedButTheSameNameElsewhereIsAdded() {
        start {
            store("costco", "Costco")
            item("milk", "Milk", "costco", 1.0)
        }
        compose.pickOption(STORE_FILTER_TAG, "Costco")

        addItem("  milk ")
        compose.onNodeWithTag(shoppingItemTag("Milk")).assertIsSelected()
        assertEquals(1, items().size)

        compose.pickOption(STORE_FILTER_TAG, "All stores")
        addItem("milk")
        compose.waitFor(hasTestTag(shoppingItemTag("milk")))
        assertEquals(2, items().size)
    }

    @Test
    fun draggingReordersAndOnlyTheMovedItemChanges() {
        start {
            store("costco", "Costco")
            item("a", "Apples", "costco", 1024.0)
            item("b", "Bread", "costco", 2048.0)
            item("c", "Cheese", "costco", 3072.0)
        }
        val rowHeight = compose.onNodeWithTag(shoppingItemTag("Apples")).fetchSemanticsNode().size.height.toFloat()

        compose.onNodeWithTag(dragHandleTag("Apples")).performTouchInput {
            down(center)
            moveBy(Offset(0f, rowHeight * 2), delayMillis = 100)
            up()
        }

        compose.waitUntil(5_000) { (item("a").getDouble("position") ?: 0.0) > 3072.0 }
        assertEquals(2048.0, item("b").getDouble("position") ?: 0.0, 0.0)
        assertEquals(3072.0, item("c").getDouble("position") ?: 0.0, 0.0)
        app.launch()
        compose.onTab("Shopping").performClick()
        compose.waitFor(hasTestTag(shoppingItemTag("Apples")))
        assertTrue(topOf("Cheese") < topOf("Apples"))
    }

    @Test
    fun movingAnItemToAnotherStorePutsItAtTheBottomThere() {
        start {
            store("costco", "Costco")
            store("aldi", "Aldi")
            item("milk", "Milk", "costco", 1.0)
            item("chips", "Chips", "aldi", 5000.0)
        }

        compose.onNodeWithTag(editItemTag("Milk")).performClick()
        compose.pickOption(ITEM_STORE_PICKER_TAG, "Aldi")
        compose.onNodeWithText("Save").performClick()

        compose.waitUntil(5_000) { item("milk").getString("storeId") == "aldi" }
        assertTrue((item("milk").getDouble("position") ?: 0.0) > 5000.0)
    }

    @Test
    fun deletingAStoreMovesItsItemsToTheEndOfAnyStore() {
        start {
            store("costco", "Costco")
            item("milk", "Milk", "costco", 1.0)
            item("soap", "Soap", null, 7000.0)
        }

        compose.onNodeWithTag(storeMenuTag("Costco")).performClick()
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Delete store").performClick()

        compose.waitFor(hasTestTag(storeGroupTag("Any store")))
        compose.onNodeWithTag(storeGroupTag("Costco")).assertDoesNotExist()
        val milk = item("milk")
        assertNull(milk.getString("storeId"))
        assertTrue((milk.getDouble("position") ?: 0.0) > 7000.0)
    }

    @Test
    fun thereAreNoCheckboxesOutsideATrip() {
        start {
            store("costco", "Costco")
            item("milk", "Milk", "costco", 1.0)
        }

        compose.onNodeWithTag(shoppingItemTag("Milk")).assertIsDisplayed()
        assertEquals(0, compose.onAllNodes(isToggleable() and hasAnyAncestor(hasTestTag(shoppingItemTag("Milk")))).fetchSemanticsNodes().size)
    }

    private fun start(seed: () -> Unit) {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        seed()
        app.launch()
        compose.waitFor(isTab("Shopping"))
        compose.onTab("Shopping").performClick()
        compose.waitFor(hasTestTag(ADD_ITEM_BUTTON_TAG))
    }

    private fun addItem(name: String) {
        compose.onNodeWithTag(ADD_ITEM_BUTTON_TAG).performClick()
        compose.onNodeWithTag(ADD_ITEM_FIELD_TAG).performTextReplacement(name)
        compose.onNodeWithTag(CONFIRM_ADD_ITEM_TAG).press()
        compose.waitForGone(hasTestTag(ADD_ITEM_FIELD_TAG))
    }

    private fun expectItems(vararg names: String) = names.forEach { compose.waitFor(hasTestTag(shoppingItemTag(it))) }

    private fun topOf(name: String) = compose.onNodeWithTag(shoppingItemTag(name)).fetchSemanticsNode().boundsInRoot.top

    private fun store(id: String, name: String) = app.seed.document("households/home/stores/$id", mapOf("name" to name))

    private fun item(id: String, name: String, storeId: String?, position: Double) = app.seed.document(
        "households/home/shoppingItems/$id",
        mapOf("name" to name, "storeId" to storeId, "position" to position, "checked" to false, "createdBy" to "seed"),
    )

    private fun items(): List<DocumentSnapshot> {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.collection("households/home/shoppingItems").get(Source.SERVER)).documents
    }

    private fun item(id: String): DocumentSnapshot {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.document("households/home/shoppingItems/$id").get(Source.SERVER))
    }

    private fun itemNamed(name: String): DocumentSnapshot {
        compose.waitUntil(5_000) { items().any { it.getString("name") == name } }
        return items().single { it.getString("name") == name }
    }
}
