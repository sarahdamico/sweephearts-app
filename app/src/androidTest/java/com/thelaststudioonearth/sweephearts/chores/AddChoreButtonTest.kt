package com.thelaststudioonearth.sweephearts.chores

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.markChoreDone
import com.thelaststudioonearth.sweephearts.harness.press
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.harness.waitForInList
import com.thelaststudioonearth.sweephearts.ui.OFFLINE_BANNER_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.CHORE_NAME_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.REPEAT_PICKER_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.SAVE_CHORE_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.ADD_CHORE_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.TIME_FRAME_FILTER_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.UNDO_BAR_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.choreCardTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** The + button on the Chores tab, which adds a chore without going through the Chore Maker. */
@RunWith(AndroidJUnit4::class)
class AddChoreButtonTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    // A Wednesday.
    private val today = LocalDate.of(2027, 3, 17)

    @Test
    fun theButtonAddsAOneTimeChoreThatShowsOnTheChoresTab() {
        val sarah = start()

        compose.onNodeWithTag(ADD_CHORE_TAG).performClick()
        compose.waitFor(hasText("New chore"))
        compose.onNode(hasTestTag(REPEAT_PICKER_TAG) and hasText("One-time")).assertExists()
        compose.onNodeWithTag(CHORE_NAME_FIELD_TAG).performTextReplacement("Return library books")
        compose.onNodeWithTag(SAVE_CHORE_TAG).performScrollTo().press()

        compose.waitForGone(hasTestTag(SAVE_CHORE_TAG))
        compose.waitForInList(hasTestTag(choreCardTag("Return library books")))
        await(app.firestore.waitForPendingWrites())
        val saved = await(app.firestore.collection("households/home/chores").get(Source.SERVER)).documents
            .single { it.getString("name") == "Return library books" }
        assertEquals(mapOf("type" to "once"), saved.get("schedule"))
        assertEquals(today.toString(), saved.getString("dueDate"))
        assertEquals(sarah, saved.getString("createdBy"))
    }

    @Test
    fun theButtonMovesAboveTheUndoBar() {
        start { seedChore("dishes", "Dishes") }

        compose.markChoreDone("Dishes")
        compose.waitFor(hasTestTag(UNDO_BAR_TAG))
        compose.waitForIdle()

        val button = compose.onNodeWithTag(ADD_CHORE_TAG).fetchSemanticsNode().boundsInRoot
        val undoBar = compose.onNodeWithTag(UNDO_BAR_TAG).fetchSemanticsNode().boundsInRoot
        assertTrue("The button ($button) should sit above the Undo bar ($undoBar)", button.bottom <= undoBar.top)
    }

    @Test
    fun offlineTheButtonIsHidden() {
        start()
        compose.waitFor(hasTestTag(ADD_CHORE_TAG))

        app.goOffline()
        compose.waitFor(hasTestTag(OFFLINE_BANNER_TAG))

        compose.waitForGone(hasTestTag(ADD_CHORE_TAG))
    }

    private fun start(seed: () -> Unit = {}): String {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.clock.setTo(today)
        seed()
        app.launch()
        compose.waitFor(isTab("Chores"))
        compose.waitFor(hasTestTag(TIME_FRAME_FILTER_TAG))
        return sarah
    }

    private fun seedChore(id: String, name: String) {
        app.seed.document(
            "households/home/chores/$id",
            mapOf(
                "name" to name,
                "roomId" to null,
                "assignedTo" to null,
                "schedule" to mapOf("type" to "everyXDays", "intervalDays" to 2),
                "dueDate" to today.toString(),
                "active" to true,
                "vacationRule" to "ask",
            ),
        )
    }
}
