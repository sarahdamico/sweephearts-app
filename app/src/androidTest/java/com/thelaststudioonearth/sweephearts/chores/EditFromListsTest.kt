package com.thelaststudioonearth.sweephearts.chores

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import com.thelaststudioonearth.sweephearts.harness.press
import com.thelaststudioonearth.sweephearts.harness.revealSwipeActions
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.harness.waitForInList
import com.thelaststudioonearth.sweephearts.ui.choremaker.CHORE_NAME_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.CONFIRM_DELETE_CHORE_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.EDITOR_DELETE_CHORE_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.SAVE_CHORE_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.ChoreSwipeAction
import com.thelaststudioonearth.sweephearts.ui.chores.TIME_FRAME_FILTER_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.choreCardTag
import com.thelaststudioonearth.sweephearts.ui.chores.swipeActionTag
import com.thelaststudioonearth.sweephearts.ui.history.historyItemTag
import com.thelaststudioonearth.sweephearts.ui.OFFLINE_BANNER_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Opening a chore's editor from where it's listed: a card on the Chores tab, or an entry in History. */
@RunWith(AndroidJUnit4::class)
class EditFromListsTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    // A Wednesday.
    private val today = LocalDate.of(2027, 3, 17)

    @Test
    fun tappingAChoreOpensItsEditorAndSavingRenamesIt() {
        startOnChores { seedChore("dishes", "Dishes") }

        compose.waitForInList(hasTestTag(choreCardTag("Dishes"))).performClick()
        compose.waitFor(hasText("Edit chore"))
        compose.onNodeWithTag(CHORE_NAME_FIELD_TAG).performTextReplacement("Unload the dishwasher")
        compose.onNodeWithTag(SAVE_CHORE_TAG).performScrollTo().press()

        compose.waitForInList(hasTestTag(choreCardTag("Unload the dishwasher")))
        compose.onNodeWithText("Edit chore").assertDoesNotExist()
        assertEquals("Unload the dishwasher", chore("dishes").getString("name"))
    }

    @Test
    fun holdingAChoreOpensItsEditor() {
        startOnChores { seedChore("dishes", "Dishes") }

        compose.waitForInList(hasTestTag(choreCardTag("Dishes"))).performTouchInput { longClick() }

        compose.waitFor(hasText("Edit chore"))
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForGone(hasText("Edit chore"))
    }

    @Test
    fun deletingFromTheEditorRemovesTheChore() {
        startOnChores { seedChore("dishes", "Dishes") }

        compose.waitForInList(hasTestTag(choreCardTag("Dishes"))).performClick()
        compose.waitFor(hasTestTag(EDITOR_DELETE_CHORE_TAG))
        compose.onNodeWithTag(EDITOR_DELETE_CHORE_TAG).performScrollTo().performClick()
        compose.onNodeWithTag(CONFIRM_DELETE_CHORE_TAG).performClick()

        compose.waitForGone(hasTestTag(choreCardTag("Dishes")))
        compose.onNodeWithText("Edit chore").assertDoesNotExist()
        assertNotNull(chore("dishes").get("deletedAt"))
    }

    @Test
    fun tappingASwipedOpenCardClosesItWithoutOpeningTheEditor() {
        startOnChores { seedChore("dishes", "Dishes") }

        compose.revealSwipeActions("Dishes")
        compose.onNodeWithTag(choreCardTag("Dishes")).performClick()

        compose.waitForGone(hasTestTag(swipeActionTag("Dishes", ChoreSwipeAction.Backdate)))
        compose.onNodeWithText("Edit chore").assertDoesNotExist()
    }

    @Test
    fun offlineTappingAChoreOpensNothing() {
        startOnChores { seedChore("dishes", "Dishes") }
        compose.waitForInList(hasTestTag(choreCardTag("Dishes")))

        app.goOffline()
        compose.waitFor(hasTestTag(OFFLINE_BANNER_TAG))
        compose.onNodeWithTag(choreCardTag("Dishes")).performClick()

        compose.onNodeWithText("Edit chore").assertDoesNotExist()
    }

    @Test
    fun tappingAHistoryEntryOpensItsChoresEditor() {
        start {
            seedChore("plants", "Water plants", dueDate = today.plusDays(2))
            seedCompletion("plants", "p1", on = today)
        }
        compose.onTab("History").performClick()

        compose.waitForInList(hasTestTag(historyItemTag("Water plants"))).performClick()

        compose.waitFor(hasText("Edit chore"))
        compose.onNode(hasTestTag(CHORE_NAME_FIELD_TAG) and hasText("Water plants")).assertExists()
    }

    private fun startOnChores(seed: () -> Unit) {
        start(seed)
        compose.waitFor(hasTestTag(TIME_FRAME_FILTER_TAG))
    }

    private fun start(seed: () -> Unit) {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.clock.setTo(today)
        seed()
        app.launch()
        compose.waitFor(isTab("Chores"))
    }

    private fun seedChore(id: String, name: String, dueDate: LocalDate = today) {
        app.seed.document(
            "households/home/chores/$id",
            mapOf(
                "name" to name,
                "roomId" to null,
                "assignedTo" to null,
                "schedule" to mapOf("type" to "everyXDays", "intervalDays" to 2),
                "dueDate" to dueDate.toString(),
                "active" to true,
                "vacationRule" to "ask",
            ),
        )
    }

    private fun seedCompletion(choreId: String, id: String, on: LocalDate) {
        val recordedAt = on.atTime(12, 0).atZone(app.clock.zone).toInstant()
        app.seed.document(
            "households/home/chores/$choreId/history/$id",
            mapOf(
                "type" to "completed",
                "doneOn" to on.toString(),
                "byUid" to "sarah",
                "byName" to "Sarah",
                "recordedAt" to recordedAt,
                "dueDateBefore" to on.toString(),
                "dueDateAfter" to on.plusDays(2).toString(),
                "expiresAt" to recordedAt.plusSeconds(60L * 60 * 24 * 540),
            ),
        )
    }

    private fun chore(id: String): DocumentSnapshot {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.document("households/home/chores/$id").get(Source.SERVER))
    }
}
