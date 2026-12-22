package com.thelaststudioonearth.sweephearts.chores

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.pickTimeFrame
import com.thelaststudioonearth.sweephearts.harness.revealDone
import com.thelaststudioonearth.sweephearts.harness.revealSwipeActions
import com.thelaststudioonearth.sweephearts.harness.typeIntoDatePicker
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.harness.waitForInList
import com.thelaststudioonearth.sweephearts.ui.chores.ChoreSwipeAction
import com.thelaststudioonearth.sweephearts.ui.chores.TIME_FRAME_FILTER_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.UNDO_BAR_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.choreDoneTag
import com.thelaststudioonearth.sweephearts.ui.chores.choreCardTag
import com.thelaststudioonearth.sweephearts.ui.chores.swipeActionTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ChoreSwipeActionsTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    // A Wednesday.
    private val today = LocalDate.of(2027, 3, 17)
    private val everyThreeDays = mapOf("type" to "everyXDays", "intervalDays" to 3)

    @Test
    fun swipingRevealsThreeActionsOrFourForAFutureChore() {
        startWith {
            seedChore("today", "Today chore", today)
            seedChore("later", "Later chore", today.plusDays(2))
        }
        compose.pickTimeFrame("All dates")

        swipe("Today chore")
        val todayLefts = listOf(ChoreSwipeAction.Backdate, ChoreSwipeAction.Push, ChoreSwipeAction.Skip).map { leftOf("Today chore", it) }
        assertEquals(todayLefts.sorted(), todayLefts)
        compose.onNodeWithTag(swipeActionTag("Today chore", ChoreSwipeAction.DueNow)).assertDoesNotExist()

        swipe("Later chore")
        compose.waitFor(hasTestTag(swipeActionTag("Later chore", ChoreSwipeAction.DueNow)))
        assertTrue(leftOf("Later chore", ChoreSwipeAction.Skip) < leftOf("Later chore", ChoreSwipeAction.DueNow))
    }

    @Test
    fun everyActionShowsItsWholeLabelInsideTheCard() {
        startWith { seedChore("later", "Later chore", today.plusDays(2)) }
        compose.pickTimeFrame("All dates")

        swipe("Later chore")

        val card = compose.onNodeWithTag(choreCardTag("Later chore")).fetchSemanticsNode().boundsInRoot
        ChoreSwipeAction.entries.forEach { action ->
            // The button is one tappable node, so its label belongs to the button itself.
            val button = compose.onNode(hasTestTag(swipeActionTag("Later chore", action)) and hasText(action.label))
            button.assertIsDisplayed()
            val bounds = button.fetchSemanticsNode().boundsInRoot
            assertTrue("${action.label} should sit inside the card", bounds.left >= card.left && bounds.right <= card.right)
        }
    }

    @Test
    fun swipingLeftUncoversDoneWhichCompletesTheChore() {
        startWith { seedChore("plants", "Water plants", today, schedule = everyThreeDays) }

        compose.revealDone("Water plants")
        compose.onNodeWithTag(swipeActionTag("Water plants", ChoreSwipeAction.Skip)).assertDoesNotExist()
        compose.onNodeWithTag(choreDoneTag("Water plants")).performClick()

        compose.waitFor(hasTestTag(UNDO_BAR_TAG) and hasAnyDescendant(hasText("Water plants done")))
        compose.waitForGone(hasTestTag(choreCardTag("Water plants")))
        assertEquals("completed", onlyEntry("plants").getString("type"))
        assertEquals("2027-03-20", chore("plants").getString("dueDate"))
    }

    @Test
    fun backdatingToYesterdayRecordsTheDayItWasDone() {
        // The spec's example: an every-3-days chore due Monday and done Wednesday is next due
        // Saturday. Here it was due Monday and is backdated to Tuesday, so it's next due Friday.
        startWith { seedChore("plants", "Water plants", today.minusDays(2), schedule = everyThreeDays) }

        swipe("Water plants")
        tap("Water plants", ChoreSwipeAction.Backdate)
        compose.typeIntoDatePicker(today.minusDays(1))
        compose.onNodeWithText("OK").performClick()

        compose.waitFor(hasTestTag(UNDO_BAR_TAG) and hasAnyDescendant(hasText("Water plants done on Mar 16")))
        val entry = onlyEntry("plants")
        assertEquals("completed", entry.getString("type"))
        assertEquals("2027-03-16", entry.getString("doneOn"))
        assertEquals("2027-03-19", chore("plants").getString("dueDate"))
    }

    @Test
    fun backdatingWontAllowTomorrowAndPushingWontAllowYesterday() {
        startWith { seedChore("dishes", "Dishes", today) }

        swipe("Dishes")
        tap("Dishes", ChoreSwipeAction.Backdate)
        compose.typeIntoDatePicker(today.plusDays(1))
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("OK").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()

        swipe("Dishes")
        tap("Dishes", ChoreSwipeAction.Push)
        compose.typeIntoDatePicker(today.minusDays(1))
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("OK").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()

        assertTrue(await(app.firestore.collection("households/home/chores/dishes/history").get(Source.SERVER)).isEmpty)
    }

    @Test
    fun pushingMovesTheChoreToTheChosenDate() {
        startWith { seedChore("dishes", "Dishes", today) }

        swipe("Dishes")
        tap("Dishes", ChoreSwipeAction.Push)
        compose.typeIntoDatePicker(today.plusDays(3))
        compose.onNodeWithText("OK").performClick()

        compose.waitForGone(hasTestTag(choreCardTag("Dishes")))
        compose.pickTimeFrame("All dates")
        compose.waitForInList(hasText("Sat, Mar 20"))
        assertEquals("pushed", onlyEntry("dishes").getString("type"))
        assertEquals("2027-03-20", chore("dishes").getString("dueDate"))
    }

    @Test
    fun skippingARepeatingChoreMovesItToItsNextOccurrence() {
        startWith { seedChore("plants", "Water plants", today, schedule = everyThreeDays) }

        swipe("Water plants")
        tap("Water plants", ChoreSwipeAction.Skip)

        compose.waitForGone(hasTestTag(choreCardTag("Water plants")))
        assertEquals("skipped", onlyEntry("plants").getString("type"))
        assertEquals("2027-03-20", chore("plants").getString("dueDate"))
    }

    @Test
    fun skippingAOneTimeChoreRetiresIt() {
        startWith { seedChore("gutters", "Gutters", today, schedule = mapOf("type" to "once")) }

        swipe("Gutters")
        tap("Gutters", ChoreSwipeAction.Skip)

        compose.waitForGone(hasTestTag(choreCardTag("Gutters")))
        val entry = onlyEntry("gutters")
        assertEquals("skipped", entry.getString("type"))
        assertNull(entry.getString("dueDateAfter"))
        assertEquals(false, chore("gutters").getBoolean("active"))
    }

    @Test
    fun dueNowBringsAFutureChoreIntoToday() {
        startWith { seedChore("laundry", "Laundry", today.plusDays(4)) }
        compose.pickTimeFrame("All dates")

        swipe("Laundry")
        tap("Laundry", ChoreSwipeAction.DueNow)
        compose.pickTimeFrame("Today")

        compose.waitForInList(hasTestTag(choreCardTag("Laundry")))
        assertEquals("dueNow", onlyEntry("laundry").getString("type"))
        assertEquals("2027-03-17", chore("laundry").getString("dueDate"))
    }

    @Test
    fun undoReversesASwipeAction() {
        startWith { seedChore("plants", "Water plants", today, schedule = everyThreeDays) }

        swipe("Water plants")
        tap("Water plants", ChoreSwipeAction.Skip)
        compose.waitFor(hasTestTag(UNDO_BAR_TAG))
        compose.onNodeWithText("Undo").performClick()

        compose.waitForInList(hasTestTag(choreCardTag("Water plants")))
        await(app.firestore.waitForPendingWrites())
        assertEquals("2027-03-17", chore("plants").getString("dueDate"))
        assertTrue(await(app.firestore.collection("households/home/chores/plants/history").get(Source.SERVER)).isEmpty)
    }

    private fun startWith(seed: () -> Unit) {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.clock.setTo(today)
        seed()
        app.launch()
        compose.waitFor(isTab("Chores"))
        compose.waitFor(hasTestTag(TIME_FRAME_FILTER_TAG))
    }

    private fun swipe(choreName: String) = compose.revealSwipeActions(choreName)

    private fun tap(choreName: String, action: ChoreSwipeAction) {
        compose.onNodeWithTag(swipeActionTag(choreName, action)).performClick()
    }

    private fun leftOf(choreName: String, action: ChoreSwipeAction) =
        compose.onNodeWithTag(swipeActionTag(choreName, action)).fetchSemanticsNode().boundsInRoot.left

    private fun chore(id: String): DocumentSnapshot {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.document("households/home/chores/$id").get(Source.SERVER))
    }

    private fun onlyEntry(choreId: String): DocumentSnapshot {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.collection("households/home/chores/$choreId/history").get(Source.SERVER)).documents.single()
    }

    private fun seedChore(id: String, name: String, dueDate: LocalDate, schedule: Map<String, Any> = mapOf("type" to "everyXDays", "intervalDays" to 1)) {
        app.seed.document(
            "households/home/chores/$id",
            mapOf(
                "name" to name,
                "roomId" to null,
                "assignedTo" to null,
                "schedule" to schedule,
                "dueDate" to dueDate.toString(),
                "active" to true,
                "vacationRule" to "ask",
            ),
        )
    }
}
