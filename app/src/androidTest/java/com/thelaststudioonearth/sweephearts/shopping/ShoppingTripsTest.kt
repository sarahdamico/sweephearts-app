package com.thelaststudioonearth.sweephearts.shopping

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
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
import com.thelaststudioonearth.sweephearts.data.shopping.BoughtItem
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
import com.thelaststudioonearth.sweephearts.harness.waitForGone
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import androidx.test.espresso.Espresso
import androidx.compose.ui.test.assertIsSelected
import com.thelaststudioonearth.sweephearts.ui.shopping.SHOPPING_MODE_TAG
import com.thelaststudioonearth.sweephearts.ui.shopping.TRIP_COST_FIELD_TAG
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
        compose.onNodeWithText("2 checked items come off the list.").assertIsDisplayed()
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
    fun finishingWithACostRecordsWhatWasBoughtWhenAndForHowMuch() {
        start { app.seed.document("households/home/stores/aldi", mapOf("name" to "Aldi")) }
        app.seed.document(
            "households/home/shoppingItems/soap",
            mapOf("name" to "Soap", "storeId" to "aldi", "position" to 1024.0, "checked" to false),
        )
        compose.waitFor(hasTestTag(shoppingItemTag("Soap")))
        startShoppingAndCheck("Milk", "Soap")

        compose.onNodeWithTag(FINISH_TRIP_TAG).performClick()
        compose.onNodeWithTag(TRIP_COST_FIELD_TAG).performTextReplacement("1082.13")
        compose.onNodeWithTag(CONFIRM_FINISH_TRIP_TAG).press()

        compose.waitFor(hasTestTag(START_SHOPPING_TAG))
        compose.onNodeWithTag(TRIP_COST_FIELD_TAG).assertDoesNotExist()
        val trip = finishedTrips().single()
        assertEquals(108_213L, trip.get("totalCents"))
        assertEquals(app.clock.today().toString(), trip.get("boughtOn"))
        assertEquals(listOf(mapOf("name" to "Soap", "storeName" to "Aldi"), mapOf("name" to "Milk", "storeName" to null)), trip.get("items"))
        assertEquals(sarah, trip.get("byUid"))
        assertEquals("Sarah", trip.get("byName"))
        val started = checkNotNull(trip.getTimestamp("startedAt"))
        assertTrue(started <= checkNotNull(trip.getTimestamp("finishedAt")))
        val expires = checkNotNull(trip.getTimestamp("expiresAt")).toDate().toInstant().atZone(app.clock.zone).toLocalDate()
        assertEquals(app.clock.today().plusMonths(18), expires)
        assertNull(household().get("shoppingTrip"))
        assertFalse(app.seed.documentExists("households/home/shoppingItems/milk"))
        assertTrue(app.seed.documentExists("households/home/shoppingItems/eggs"))
    }

    @Test
    fun aBlankCostRecordsTheTripWithoutOne() {
        start()
        startShoppingAndCheck("Milk")

        compose.onNodeWithTag(FINISH_TRIP_TAG).performClick()
        compose.onNodeWithText("1 checked item comes off the list.").assertIsDisplayed()
        compose.onNodeWithTag(CONFIRM_FINISH_TRIP_TAG).performClick()

        compose.waitFor(hasTestTag(START_SHOPPING_TAG))
        val trip = finishedTrips().single()
        assertTrue(trip.contains("totalCents"))
        assertNull(trip.get("totalCents"))
    }

    @Test
    fun anInvalidCostIsRefusedAndCanBeCorrected() {
        start()
        startShoppingAndCheck("Milk")

        compose.onNodeWithTag(FINISH_TRIP_TAG).performClick()
        compose.onNodeWithTag(TRIP_COST_FIELD_TAG).performTextReplacement("12.345")
        compose.onNodeWithTag(CONFIRM_FINISH_TRIP_TAG).press()

        compose.waitFor(hasText("Enter an amount up to $10,000.00, or leave it blank."))
        compose.onNode(hasTestTag(TRIP_COST_FIELD_TAG) and hasText("12.345")).assertExists()
        assertEquals(sarah, (household().get("shoppingTrip") as Map<*, *>)["byUid"])
        assertTrue(finishedTrips().isEmpty())

        compose.onNodeWithTag(TRIP_COST_FIELD_TAG).performTextReplacement("12.34")
        compose.onNodeWithTag(CONFIRM_FINISH_TRIP_TAG).press()
        compose.waitFor(hasTestTag(START_SHOPPING_TAG))
        assertEquals(1_234L, finishedTrips().single().get("totalCents"))
    }

    @Test
    fun finishingWithNothingCheckedCancelsTheTripWithoutAsking() {
        start()
        startShoppingAndCheck()

        compose.onNodeWithTag(FINISH_TRIP_TAG).performClick()

        assertTripWasCancelled()
    }

    @Test
    fun backWithNothingCheckedCancelsTheTripWithoutAsking() {
        start()
        startShoppingAndCheck()

        Espresso.pressBack()

        assertTripWasCancelled()
    }

    @Test
    fun uncheckingEverythingCountsAsNothingChecked() {
        start()
        startShoppingAndCheck("Milk")
        compose.onNodeWithTag(itemCheckboxTag("Milk")).performClick()
        compose.waitFor(hasTestTag(TRIP_PROGRESS_TAG) and hasText("0 of 3 in the cart"))

        compose.onNodeWithTag(FINISH_TRIP_TAG).performClick()

        assertTripWasCancelled()
    }

    @Test
    fun offlineBackWithNothingCheckedDoesntEndTheTrip() {
        start()
        startShoppingAndCheck()

        app.goOffline()
        compose.waitFor(hasTestTag(FINISH_TRIP_TAG) and isNotEnabled())
        Espresso.pressBack()
        compose.waitForIdle()
        app.goOnline()
        compose.waitFor(hasTestTag(FINISH_TRIP_TAG) and isEnabled(), timeoutMillis = 30_000)

        assertEquals(sarah, (household().get("shoppingTrip") as Map<*, *>)["byUid"])
    }

    @Test
    fun aTripWithNothingBoughtIsNeverRecorded() {
        start()
        val repository = ShoppingRepository(app.firestore, app.clock)
        val shopper = HouseholdMember(sarah, "Sarah")

        // The screen never asks for a cost with nothing checked, so this checks the rule underneath it.
        listOf(null, 0L, 500L).forEach { cents ->
            runBlocking {
                repository.startTrip("home", shopper)
                repository.finishTrip("home", shopper, emptyList(), emptyList(), cents)
            }
        }

        assertNull(household().get("shoppingTrip"))
        assertTrue(finishedTrips().isEmpty())
    }

    @Test
    fun backAsksForTheCostTooAndKeepShoppingChangesNothing() {
        start()
        startShoppingAndCheck("Milk")

        Espresso.pressBack()
        compose.waitFor(hasTestTag(TRIP_COST_FIELD_TAG))
        compose.onNodeWithText("Keep shopping").performClick()

        compose.waitForGone(hasTestTag(TRIP_COST_FIELD_TAG))
        compose.onNodeWithTag(itemCheckboxTag("Milk")).assertIsOn()
        assertEquals(sarah, (household().get("shoppingTrip") as Map<*, *>)["byUid"])
        assertTrue(finishedTrips().isEmpty())
    }

    @Test
    fun goingOfflineWhileEnteringTheCostBlocksFinishingButKeepsTheAmount() {
        start()
        startShoppingAndCheck("Milk")
        compose.onNodeWithTag(FINISH_TRIP_TAG).performClick()
        compose.onNodeWithTag(TRIP_COST_FIELD_TAG).performTextReplacement("20")

        app.goOffline()
        compose.waitFor(hasTestTag(CONFIRM_FINISH_TRIP_TAG) and isNotEnabled())
        app.goOnline()
        compose.waitFor(hasTestTag(CONFIRM_FINISH_TRIP_TAG) and isEnabled(), timeoutMillis = 30_000)

        compose.onNodeWithTag(CONFIRM_FINISH_TRIP_TAG).press()
        compose.waitFor(hasTestTag(START_SHOPPING_TAG))
        assertEquals(2_000L, finishedTrips().single().get("totalCents"))
    }

    @Test
    fun someoneTakingOverClosesTheCostDialogAndTheTripCantBeFinishedByTheFirstShopper() {
        val mike = start()
        startShoppingAndCheck("Milk")
        compose.onNodeWithTag(FINISH_TRIP_TAG).performClick()
        compose.waitFor(hasTestTag(TRIP_COST_FIELD_TAG))

        await(mike.firestore.document("households/home").update("shoppingTrip", mapOf("byUid" to mike.uid, "byName" to "Mike")))

        compose.waitFor(hasTestTag(SHOPPER_BANNER_TAG))
        compose.onNodeWithTag(TRIP_COST_FIELD_TAG).assertDoesNotExist()
        // A tap that raced Mike's take-over is refused underneath, and nothing is half-saved.
        val refused = runCatching {
            runBlocking {
                ShoppingRepository(app.firestore, app.clock)
                    .finishTrip("home", HouseholdMember(sarah, "Sarah"), listOf("milk"), listOf(BoughtItem("Milk", null)), 500)
            }
        }
        assertTrue(refused.isFailure)
        assertEquals(mike.uid, (household().get("shoppingTrip") as Map<*, *>)["byUid"])
        assertTrue(app.seed.documentExists("households/home/shoppingItems/milk"))
        assertTrue(finishedTrips().isEmpty())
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

    private fun start(othersTrip: Boolean = false, seed: () -> Unit = {}): MemberSession {
        val mike = app.otherMember(TestUser.MIKE)
        sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", mike.uid to "Mike"))
        listOf("Milk" to 1024.0, "Eggs" to 2048.0, "Bread" to 3072.0).forEach { (name, position) ->
            app.seed.document(
                "households/home/shoppingItems/${name.lowercase()}",
                mapOf("name" to name, "storeId" to null, "position" to position, "checked" to false),
            )
        }
        seed()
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

    private fun startShoppingAndCheck(vararg names: String) {
        compose.onNodeWithTag(START_SHOPPING_TAG).performClick()
        compose.waitFor(hasTestTag(itemCheckboxTag("Milk")))
        names.forEach { compose.onNodeWithTag(itemCheckboxTag(it)).performClick() }
        compose.waitFor(hasTestTag(TRIP_PROGRESS_TAG) and hasText("${names.size} of", substring = true))
    }

    private fun assertTripWasCancelled() {
        compose.waitFor(hasTestTag(START_SHOPPING_TAG))
        compose.onNodeWithTag(TRIP_COST_FIELD_TAG).assertDoesNotExist()
        assertNull(household().get("shoppingTrip"))
        assertTrue(finishedTrips().isEmpty())
        listOf("Milk", "Eggs", "Bread").forEach { compose.onNodeWithTag(shoppingItemTag(it)).assertExists() }
    }

    private fun finishedTrips(): List<DocumentSnapshot> =
        await(app.firestore.collection("households/home/shoppingTrips").get(Source.SERVER)).documents

    private fun topOf(name: String) = compose.onNodeWithTag(itemCheckboxTag(name)).fetchSemanticsNode().boundsInRoot.top

    private fun household(): DocumentSnapshot {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.document("households/home").get(Source.SERVER))
    }

}
