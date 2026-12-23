package com.thelaststudioonearth.sweephearts.shopping

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.data.shopping.ShoppingRepository
import com.thelaststudioonearth.sweephearts.data.shopping.TripInProgress
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.MemberSession
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.ui.shopping.ADD_ITEM_BUTTON_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.ADD_ITEM_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.CONFIRM_FINISH_TRIP_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.CONFIRM_TAKE_OVER_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.FINISH_TRIP_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.SHOPPER_BANNER_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.START_SHOPPING_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.TAKE_OVER_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.dragHandleTag
import com.thelaststudioonearth.sweephearts.ui.shopping.editItemTag
import com.thelaststudioonearth.sweephearts.ui.shopping.itemCheckboxTag
import com.thelaststudioonearth.sweephearts.ui.shopping.shoppingItemTag
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import androidx.test.espresso.Espresso
import androidx.compose.ui.test.assertIsSelected
import com.thelaststudioonearth.sweephearts.ui.shopping.SHOPPING_MODE_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.TRIP_PROGRESS_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.STORE_FILTER_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.ADD_STORE_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.CONFIRM_ADD_ITEM_TAG
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.thelaststudioonearth.sweephearts.harness.press

@RunWith(AndroidJUnit4::class)
class ShoppingTripsTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    private lateinit var sarah: String

    @Test
    fun startingATripOpensShoppingModeWithoutTabsAndCheckedItemsStayInPlace() {
        start()

        compose.onNodeWithTag(START_SHOPPING_TAG).performClick()
        compose.waitFor(hasTestTag(SHOPPING_MODE_TAG))
        compose.onNode(isTab("Shopping")).assertDoesNotExist()
        compose.onNode(isTab("Chores")).assertDoesNotExist()
        compose.waitFor(hasTestTag(TRIP_PROGRESS_TAG) and hasText("0 of 3 in the cart"))
        val milkTop = topOf("Milk")
        compose.onNodeWithTag(itemCheckboxTag("Milk")).performClick()

        compose.waitFor(hasTestTag(TRIP_PROGRESS_TAG) and hasText("1 of 3 in the cart"))
        compose.onNodeWithTag(itemCheckboxTag("Milk")).assertIsOn()
        assertEquals(milkTop, topOf("Milk"))
        compose.onNodeWithTag(itemCheckboxTag("Milk")).performClick()
        compose.waitFor(hasTestTag(TRIP_PROGRESS_TAG) and hasText("0 of 3 in the cart"))
        compose.onNodeWithTag(itemCheckboxTag("Milk")).assertIsOff()
        assertEquals(sarah, (household().get("shoppingTrip") as Map<*, *>)["byUid"])
    }

    @Test
    fun finishingRemovesTheCheckedItemsAndEndsTheTrip() {
        start()
        compose.onNodeWithTag(START_SHOPPING_TAG).performClick()
        compose.waitFor(hasTestTag(itemCheckboxTag("Milk")))
        compose.onNodeWithTag(itemCheckboxTag("Milk")).performClick()
        compose.onNodeWithTag(itemCheckboxTag("Eggs")).performClick()
        compose.waitFor(hasTestTag(TRIP_PROGRESS_TAG) and hasText("2 of 3 in the cart"))

        compose.onNodeWithTag(FINISH_TRIP_TAG).performClick()
        compose.onNodeWithText("Remove 2 checked items?").assertIsDisplayed()
        compose.onNodeWithTag(CONFIRM_FINISH_TRIP_TAG).performClick()

        // Back to the list, with the tabs where they were.
        compose.waitFor(hasTestTag(START_SHOPPING_TAG))
        compose.onTab("Shopping").assertIsSelected()
        compose.onNodeWithTag(shoppingItemTag("Milk")).assertDoesNotExist()
        compose.onNodeWithTag(shoppingItemTag("Eggs")).assertDoesNotExist()
        compose.onNodeWithTag(shoppingItemTag("Bread")).assertIsDisplayed()
        compose.onNodeWithTag(itemCheckboxTag("Bread")).assertDoesNotExist()
        assertNull(household().get("shoppingTrip"))
    }

    @Test
    fun relaunchingMidTripResumesItWithTheSameChecks() {
        start()
        compose.onNodeWithTag(START_SHOPPING_TAG).performClick()
        compose.waitFor(hasTestTag(itemCheckboxTag("Milk")))
        compose.onNodeWithTag(itemCheckboxTag("Milk")).performClick()
        compose.waitFor(hasTestTag(TRIP_PROGRESS_TAG) and hasText("1 of 3 in the cart"))
        await(app.firestore.waitForPendingWrites())

        // The trip is still on, so the app opens straight into shopping mode.
        app.launch()

        compose.waitFor(hasTestTag(itemCheckboxTag("Milk")))
        compose.onNodeWithTag(itemCheckboxTag("Milk")).assertIsOn()
        compose.onNodeWithTag(itemCheckboxTag("Eggs")).assertIsOff()
    }

    @Test
    fun whileSomeoneElseShopsYouCanAddButNotRearrange() {
        val mike = start(othersTrip = true)

        compose.waitFor(hasTestTag(SHOPPER_BANNER_TAG))
        compose.onNodeWithText("Mike is shopping").assertIsDisplayed()
        compose.onNodeWithTag(START_SHOPPING_TAG).assertDoesNotExist()
        compose.onNodeWithTag(itemCheckboxTag("Milk")).assertDoesNotExist()
        compose.onNodeWithTag(editItemTag("Milk")).assertIsNotEnabled()
        compose.onNodeWithTag(STORE_FILTER_TAG).performClick()
        compose.onNodeWithTag(ADD_STORE_TAG).assertIsNotEnabled()
        Espresso.pressBack()

        compose.onNodeWithTag(ADD_ITEM_BUTTON_TAG).assertIsEnabled().performClick()
        compose.onNodeWithTag(ADD_ITEM_FIELD_TAG).performTextReplacement("Coffee")
        compose.onNodeWithTag(CONFIRM_ADD_ITEM_TAG).press()

        compose.waitFor(hasTestTag(shoppingItemTag("Coffee")))
        val itemsMikeSees = await(mike.firestore.collection("households/home/shoppingItems").get(Source.SERVER)).documents
        assertTrue(itemsMikeSees.any { it.getString("name") == "Coffee" })
        val rowHeight = compose.onNodeWithTag(shoppingItemTag("Milk")).fetchSemanticsNode().size.height.toFloat()
        compose.onNodeWithTag(dragHandleTag("Milk")).performTouchInput { down(center); moveBy(Offset(0f, rowHeight * 2), delayMillis = 100); up() }
        compose.waitForIdle()
        await(app.firestore.waitForPendingWrites())
        assertEquals(1024.0, await(app.firestore.document("households/home/shoppingItems/milk").get(Source.SERVER)).getDouble("position") ?: 0.0, 0.0)
    }

    @Test
    fun takingOverKeepsTheChecks() {
        start(othersTrip = true)
        app.seed.document("households/home/shoppingItems/eggs-checked", mapOf("name" to "Butter", "storeId" to null, "position" to 9000.0, "checked" to true))

        compose.waitFor(hasTestTag(TAKE_OVER_TAG))
        compose.onNodeWithTag(TAKE_OVER_TAG).performClick()
        compose.onNodeWithText("Mike is shopping. Take over Mike's trip?").assertIsDisplayed()
        compose.onNodeWithTag(CONFIRM_TAKE_OVER_TAG).performClick()

        compose.waitFor(hasTestTag(TRIP_PROGRESS_TAG) and hasText("1 of 4 in the cart"))
        compose.onNodeWithTag(itemCheckboxTag("Butter")).assertIsOn()
        assertEquals(sarah, (household().get("shoppingTrip") as Map<*, *>)["byUid"])
    }

    @Test
    fun startingATripSomeoneElseJustStartedIsRefused() {
        val mike = start(othersTrip = true)
        val repository = ShoppingRepository(app.firestore)

        // The screen would already show Mike's banner, so this checks the guard underneath it: the
        // transaction refuses a second trip even if a tap raced Mike's start.
        try {
            runBlocking { repository.startTrip("home", HouseholdMember(sarah, "Sarah")) }
            fail("Starting a second trip should have been refused")
        } catch (refused: Exception) {
            val tripInProgress = generateSequence<Throwable>(refused) { it.cause }.filterIsInstance<TripInProgress>().firstOrNull()
            assertEquals("Mike", tripInProgress?.shopperName)
        }
        assertEquals(mike.uid, (household().get("shoppingTrip") as Map<*, *>)["byUid"])
    }

    private fun start(othersTrip: Boolean = false): MemberSession {
        val mike = app.otherMember(TestUser.MIKE)
        sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", mike.uid to "Mike"))
        listOf("Milk" to 1024.0, "Eggs" to 2048.0, "Bread" to 3072.0).forEach { (name, position) ->
            app.seed.document(
                "households/home/shoppingItems/${name.lowercase()}",
                mapOf("name" to name, "storeId" to null, "position" to position, "checked" to false),
            )
        }
        if (othersTrip) {
            await(mike.firestore.document("households/home").update("shoppingTrip", mapOf("byUid" to mike.uid, "byName" to "Mike")))
        }
        app.launch()
        openShopping()
        return mike
    }

    private fun openShopping() {
        compose.waitFor(isTab("Shopping"))
        compose.onTab("Shopping").performClick()
        compose.waitFor(hasTestTag(shoppingItemTag("Milk")))
    }

    private fun topOf(name: String) = compose.onNodeWithTag(itemCheckboxTag(name)).fetchSemanticsNode().boundsInRoot.top

    private fun household(): DocumentSnapshot {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.document("households/home").get(Source.SERVER))
    }

}
