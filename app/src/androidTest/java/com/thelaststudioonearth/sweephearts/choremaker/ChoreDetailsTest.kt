package com.thelaststudioonearth.sweephearts.choremaker

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.harness.waitForInList
import com.thelaststudioonearth.sweephearts.ui.choremaker.CONFIRM_DELETE_ENTRY_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.EDIT_CHORE_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.choreRowTag
import com.thelaststudioonearth.sweephearts.ui.choremaker.deleteHistoryEntryTag
import com.thelaststudioonearth.sweephearts.ui.choremaker.historyEntryTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import com.thelaststudioonearth.sweephearts.harness.isTab as isNavigationTab

@RunWith(AndroidJUnit4::class)
class ChoreDetailsTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    // A Wednesday.
    private val today = LocalDate.of(2027, 3, 17)

    @Test
    fun detailsShowTheChoreAndItsHistoryNewestFirstInPlainWords() {
        start()
        entry("e1", "completed", minutesAgo = 50, before = "2027-03-10", after = "2027-03-13", doneOn = "2027-03-10")
        entry("e2", "completed", minutesAgo = 40, before = "2027-03-13", after = "2027-03-15", doneOn = "2027-03-12")
        entry("e3", "skipped", minutesAgo = 30, before = "2027-03-15", after = "2027-03-16")
        entry("e4", "pushed", minutesAgo = 20, before = "2027-03-16", after = "2027-03-18")
        entry("e5", "dueNow", minutesAgo = 10, before = "2027-03-18", after = "2027-03-17")
        openDetails()

        compose.waitForInList(hasTestTag(historyEntryTag(4)))
        val expected = listOf(
            "Made due now by Mike | Mar 18 -> Mar 17",
            "Pushed by Mike | Mar 16 -> Mar 18",
            "Skipped by Mike | Mar 15",
            "Done by Mike | Mar 12 (backdated, recorded Mar 17)",
            "Done by Mike | Mar 10 (backdated, recorded Mar 17)",
        )
        expected.forEachIndexed { index, text ->
            compose.waitForInList(hasTestTag(historyEntryTag(index)) and hasAnyDescendant(hasText(text))).assertIsDisplayed()
        }
        compose.waitForInList(hasText("Kitchen")).assertIsDisplayed()
        compose.waitForInList(hasText("Every 3 days")).assertIsDisplayed()
        compose.waitForInList(hasText("Next: Due Wed, Mar 17")).assertIsDisplayed()
    }

    @Test
    fun deletingTheLatestEntryPutsTheChoreBack() {
        start(dueDate = "2027-03-20")
        entry("e1", "completed", minutesAgo = 5, before = "2027-03-17", after = "2027-03-20", doneOn = "2027-03-17")
        openDetails()

        deleteEntry(0)

        compose.waitForGone(hasTestTag(historyEntryTag(0)))
        assertEquals("2027-03-17", chore().getString("dueDate"))
        compose.onTab("Chores").performClick()
        compose.waitFor(hasText("Water plants"))
    }

    @Test
    fun deletingAnOlderEntryLeavesTheDueDateAlone() {
        start(dueDate = "2027-03-23")
        entry("e1", "completed", minutesAgo = 50, before = "2027-03-14", after = "2027-03-17", doneOn = "2027-03-14")
        entry("e2", "completed", minutesAgo = 5, before = "2027-03-17", after = "2027-03-20", doneOn = "2027-03-17")
        openDetails()
        compose.waitForInList(hasTestTag(historyEntryTag(1)))

        deleteEntry(1)

        compose.waitForGone(hasTestTag(historyEntryTag(1)))
        assertEquals("2027-03-23", chore().getString("dueDate"))
        assertTrue(app.seed.documentExists("households/home/chores/plants/history/e2"))
        assertFalse(app.seed.documentExists("households/home/chores/plants/history/e1"))
    }

    @Test
    fun deletingTheLatestEntryOfARetiredOneTimeChoreReactivatesIt() {
        start(schedule = mapOf("type" to "once"), active = false)
        entry("e1", "completed", minutesAgo = 5, before = "2027-03-17", after = null, doneOn = "2027-03-17")
        compose.onTab("Chore Maker").performClick()
        compose.waitForInList(hasText("Finished (1)")).performClick()
        openDetails()

        deleteEntry(0)

        compose.waitForGone(hasTestTag(historyEntryTag(0)))
        assertEquals(true, chore().getBoolean("active"))
    }

    @Test
    fun editOpensTheFormForThisChore() {
        start()
        openDetails()

        compose.onNodeWithTag(EDIT_CHORE_TAG).performClick()

        compose.waitFor(hasText("Edit chore"))
        compose.onNodeWithText("Next due").performScrollTo().assertIsDisplayed()
    }

    private fun start(dueDate: String = today.toString(), schedule: Map<String, Any> = mapOf("type" to "everyXDays", "intervalDays" to 3), active: Boolean = true) {
        val mike = app.otherMember(TestUser.MIKE)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", mike.uid to "Mike"))
        app.clock.setTo(today)
        app.seed.document("households/home/rooms/kitchen", mapOf("name" to "Kitchen"))
        app.seed.document(
            "households/home/chores/plants",
            mapOf(
                "name" to "Water plants",
                "roomId" to "kitchen",
                "assignedTo" to null,
                "schedule" to schedule,
                "dueDate" to dueDate,
                "active" to active,
                "vacationRule" to "ask",
            ),
        )
        app.launch()
        compose.waitFor(isNavigationTab("Chore Maker"))
    }

    private fun entry(id: String, type: String, minutesAgo: Long, before: String, after: String?, doneOn: String? = null) {
        val recordedAt = today.atTime(12, 0).atZone(ZoneId.of("America/New_York")).toInstant().minusSeconds(minutesAgo * 60)
        app.seed.document(
            "households/home/chores/plants/history/$id",
            buildMap {
                put("type", type)
                if (doneOn != null) put("doneOn", doneOn)
                put("byUid", "mike")
                put("byName", "Mike")
                put("recordedAt", recordedAt)
                put("dueDateBefore", before)
                put("dueDateAfter", after)
                put("expiresAt", recordedAt.plusSeconds(60L * 60 * 24 * 540))
            },
        )
    }

    private fun openDetails() {
        compose.onTab("Chore Maker").performClick()
        compose.waitFor(hasTestTag(choreRowTag("Water plants")))
        compose.onNodeWithTag(choreRowTag("Water plants")).performClick()
        compose.waitFor(hasTestTag(EDIT_CHORE_TAG))
    }

    private fun deleteEntry(index: Int) {
        // The history arrives from the server after the page opens.
        compose.waitForInList(hasTestTag(deleteHistoryEntryTag(index))).performClick()
        compose.onNodeWithTag(CONFIRM_DELETE_ENTRY_TAG).performClick()
    }

    private fun chore(): DocumentSnapshot {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.document("households/home/chores/plants").get(Source.SERVER))
    }

}
