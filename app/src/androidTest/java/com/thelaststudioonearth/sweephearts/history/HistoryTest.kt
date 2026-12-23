package com.thelaststudioonearth.sweephearts.history

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForInList
import com.thelaststudioonearth.sweephearts.ui.history.DONE_COUNT_TAG
import com.thelaststudioonearth.sweephearts.ui.history.HISTORY_LIST_TAG
import com.thelaststudioonearth.sweephearts.ui.history.MOVED_COUNT_TAG
import com.thelaststudioonearth.sweephearts.ui.history.NEXT_WEEK_TAG
import com.thelaststudioonearth.sweephearts.ui.history.PREVIOUS_WEEK_TAG
import com.thelaststudioonearth.sweephearts.ui.history.QUIET_WEEK_TAG
import com.thelaststudioonearth.sweephearts.ui.history.SKIPPED_COUNT_TAG
import com.thelaststudioonearth.sweephearts.ui.history.WEEK_TITLE_TAG
import com.thelaststudioonearth.sweephearts.ui.history.dayBarTag
import com.thelaststudioonearth.sweephearts.ui.history.historyDayTag
import com.thelaststudioonearth.sweephearts.ui.history.historyItemTag
import com.thelaststudioonearth.sweephearts.ui.history.personBadgeTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.swipeLeft
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.ui.history.CONFIRM_DELETE_HISTORY_TAG
import com.thelaststudioonearth.sweephearts.ui.history.historyDeleteTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class HistoryTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    // A Wednesday; its week starts Monday, Mar 15.
    private val today = LocalDate.of(2027, 3, 17)
    private val monday = LocalDate.of(2027, 3, 15)

    @Test
    fun thisWeekShowsCountsAChartByDayWhoDidWhatAndEachDaysActivity() {
        start {
            app.seed.document("households/home/rooms/kitchen", mapOf("name" to "Kitchen"))
            seedChore("dishes", "Dishes", roomId = "kitchen")
            seedChore("trash", "Trash")
            seedChore("laundry", "Laundry")
            seedEntry("dishes", "d1", "completed", by = "Sarah", on = monday)
            seedEntry("dishes", "d2", "completed", by = "Sarah", on = today)
            seedEntry("trash", "t1", "completed", by = "Mike", on = today)
            seedEntry("laundry", "l1", "skipped", by = "Sarah", on = today)
        }

        compose.waitFor(hasTestTag(DONE_COUNT_TAG) and hasText("3"))
        compose.onNode(hasTestTag(SKIPPED_COUNT_TAG) and hasText("1")).assertIsDisplayed()
        compose.onNode(hasTestTag(MOVED_COUNT_TAG) and hasText("0")).assertIsDisplayed()
        compose.onNode(hasTestTag(dayBarTag(DayOfWeek.MONDAY)) and hasContentDescription("Monday: 1 done")).assertIsDisplayed()
        compose.onNode(hasTestTag(dayBarTag(DayOfWeek.WEDNESDAY)) and hasContentDescription("Wednesday: 2 done")).assertIsDisplayed()
        compose.onNode(hasTestTag(dayBarTag(DayOfWeek.FRIDAY)) and hasContentDescription("Friday: 0 done")).assertIsDisplayed()
        compose.waitForInList(hasTestTag(personBadgeTag("Sarah")) and hasAnyDescendant(hasText("Sarah 2")))
        compose.waitForInList(hasTestTag(personBadgeTag("Mike")) and hasAnyDescendant(hasText("Mike 1")))

        compose.waitForInList(hasTestTag(historyDayTag(today)) and hasText("Today"))
        compose.waitForInList(hasTestTag(historyItemTag("Laundry")) and hasText("Skipped"))
        compose.waitForInList(hasTestTag(historyDayTag(monday)) and hasText("Mon, Mar 15"))
        compose.waitForInList(hasTestTag(historyItemTag("Dishes")) and hasText("Kitchen") and hasText("Sarah"))
    }

    @Test
    fun pagingBackShowsEarlierWeeksButNotPastThisOne() {
        start {
            seedChore("gutters", "Gutters")
            seedEntry("gutters", "g1", "completed", by = "Mike", on = monday.minusDays(3))
        }

        compose.waitFor(hasTestTag(WEEK_TITLE_TAG) and hasText("This week"))
        compose.waitFor(hasTestTag(QUIET_WEEK_TAG))
        compose.onNodeWithTag(NEXT_WEEK_TAG).assertIsNotEnabled()

        compose.onNodeWithTag(PREVIOUS_WEEK_TAG).performClick()

        compose.waitFor(hasTestTag(WEEK_TITLE_TAG) and hasText("Last week") and hasText("Mar 8 to 14"))
        compose.waitForInList(hasTestTag(historyItemTag("Gutters")) and hasText("Mike"))
        compose.onNodeWithTag(NEXT_WEEK_TAG).assertIsEnabled()

        compose.onNodeWithTag(PREVIOUS_WEEK_TAG).performClick()
        compose.waitFor(hasTestTag(WEEK_TITLE_TAG) and hasText("Week of Mar 1"))
        compose.waitFor(hasTestTag(QUIET_WEEK_TAG))

        compose.onNodeWithTag(NEXT_WEEK_TAG).performClick()
        compose.onNodeWithTag(NEXT_WEEK_TAG).performClick()
        compose.waitFor(hasTestTag(WEEK_TITLE_TAG) and hasText("This week"))
    }

    @Test
    fun aBackdatedCompletionCountsOnTheDayItWasDone() {
        start {
            seedChore("mop", "Mop")
            // Recorded today but done last Saturday, so it belongs to last week.
            seedEntry("mop", "m1", "completed", by = "Sarah", on = monday.minusDays(2), recordedOn = today)
        }

        compose.waitFor(hasTestTag(DONE_COUNT_TAG) and hasText("0"))
        compose.onNodeWithTag(PREVIOUS_WEEK_TAG).performClick()
        compose.waitFor(hasTestTag(DONE_COUNT_TAG) and hasText("1"))
        compose.onNode(hasTestTag(dayBarTag(DayOfWeek.SATURDAY)) and hasContentDescription("Saturday: 1 done")).assertIsDisplayed()
    }

    @Test
    fun pullingDownReloadsTheWeek() {
        start {
            seedChore("dishes", "Dishes")
            seedEntry("dishes", "d1", "completed", by = "Sarah", on = monday)
        }
        compose.waitFor(hasTestTag(DONE_COUNT_TAG) and hasText("1"))

        // Recorded on another phone after the tab opened.
        seedEntry("dishes", "d2", "completed", by = "Mike", on = today)
        compose.onNodeWithTag(HISTORY_LIST_TAG).performTouchInput { swipeDown() }

        compose.waitFor(hasTestTag(DONE_COUNT_TAG) and hasText("2"))
        compose.waitForInList(hasTestTag(personBadgeTag("Mike")))
    }

    @Test
    fun swipingLeftDeletesAChoresLatestEntryAndPutsTheChoreBack() {
        start {
            seedChore("mop", "Mop")
            seedEntry("mop", "m1", "completed", by = "Sarah", on = today)
        }
        compose.waitFor(hasTestTag(DONE_COUNT_TAG) and hasText("1"))

        compose.waitForInList(hasTestTag(historyItemTag("Mop"))).performTouchInput { swipeLeft() }
        compose.waitFor(hasTestTag(historyDeleteTag("Mop")))
        compose.onNodeWithTag(historyDeleteTag("Mop")).performClick()
        compose.onNodeWithTag(CONFIRM_DELETE_HISTORY_TAG).performClick()

        compose.waitFor(hasTestTag(DONE_COUNT_TAG) and hasText("0"))
        compose.onNodeWithTag(historyItemTag("Mop")).assertDoesNotExist()
        assertFalse(app.seed.documentExists("households/home/chores/mop/history/m1"))
        // It was the chore's latest entry, so the chore is due again on the day it was done.
        assertEquals(today.toString(), chore("mop").getString("dueDate"))
    }

    @Test
    fun deletingTheLatestEntryOfAFinishedOneTimeChoreBringsItBack() {
        // One-time chores aren't in the Chore Maker, so History is where a finished one is undone.
        start {
            app.seed.document(
                "households/home/chores/gutters",
                mapOf(
                    "name" to "Clean gutters",
                    "roomId" to null,
                    "assignedTo" to null,
                    "schedule" to mapOf("type" to "once"),
                    "dueDate" to today.toString(),
                    "active" to false,
                    "vacationRule" to "ask",
                ),
            )
            val recordedAt = today.atTime(12, 0).atZone(app.clock.zone).toInstant()
            app.seed.document(
                "households/home/chores/gutters/history/g1",
                mapOf(
                    "type" to "completed",
                    "doneOn" to today.toString(),
                    "byUid" to "sarah",
                    "byName" to "Sarah",
                    "recordedAt" to recordedAt,
                    "dueDateBefore" to today.toString(),
                    "dueDateAfter" to null,
                    "expiresAt" to recordedAt.plusSeconds(60L * 60 * 24 * 540),
                ),
            )
        }

        compose.waitForInList(hasTestTag(historyItemTag("Clean gutters"))).performTouchInput { swipeLeft() }
        compose.waitFor(hasTestTag(historyDeleteTag("Clean gutters")))
        compose.onNodeWithTag(historyDeleteTag("Clean gutters")).performClick()
        compose.onNodeWithTag(CONFIRM_DELETE_HISTORY_TAG).performClick()

        compose.waitForGone(hasTestTag(historyItemTag("Clean gutters")))
        assertEquals(true, chore("gutters").getBoolean("active"))
        assertEquals(today.toString(), chore("gutters").getString("dueDate"))
    }

    @Test
    fun deletingAnOlderEntryLeavesTheChoresDueDateAlone() {
        start {
            seedChore("dishes", "Dishes")
            seedEntry("dishes", "d1", "completed", by = "Mike", on = monday)
            seedEntry("dishes", "d2", "completed", by = "Sarah", on = today)
        }

        compose.waitForInList(hasTestTag(historyItemTag("Dishes")) and hasText("Mike")).performTouchInput { swipeLeft() }
        compose.waitFor(hasTestTag(historyDeleteTag("Dishes")))
        compose.onNodeWithTag(historyDeleteTag("Dishes")).performClick()
        compose.onNodeWithTag(CONFIRM_DELETE_HISTORY_TAG).performClick()

        compose.waitForGone(hasTestTag(historyItemTag("Dishes")) and hasText("Mike"))
        assertFalse(app.seed.documentExists("households/home/chores/dishes/history/d1"))
        assertTrue(app.seed.documentExists("households/home/chores/dishes/history/d2"))
        assertEquals(today.plusDays(1).toString(), chore("dishes").getString("dueDate"))
    }

    @Test
    fun cancellingKeepsTheEntryAndOfflineNothingSwipesOpen() {
        start {
            seedChore("mop", "Mop")
            seedEntry("mop", "m1", "completed", by = "Sarah", on = today)
        }
        compose.waitForInList(hasTestTag(historyItemTag("Mop"))).performTouchInput { swipeLeft() }
        compose.waitFor(hasTestTag(historyDeleteTag("Mop")))
        compose.onNodeWithTag(historyDeleteTag("Mop")).performClick()
        compose.onNodeWithText("Cancel").performClick()
        assertTrue(app.seed.documentExists("households/home/chores/mop/history/m1"))

        app.goOffline()
        compose.waitFor(hasText("Not connected. Changes are paused."), timeoutMillis = 20_000)
        compose.onNodeWithTag(historyItemTag("Mop")).performTouchInput { swipeLeft() }
        compose.onNodeWithTag(historyDeleteTag("Mop")).assertDoesNotExist()
    }

    private fun chore(id: String): DocumentSnapshot {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.document("households/home/chores/$id").get(Source.SERVER))
    }

    private fun start(seed: () -> Unit) {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.clock.setTo(today)
        seed()
        app.launch()
        compose.waitFor(isTab("History"))
        compose.onTab("History").performClick()
    }

    private fun seedChore(id: String, name: String, roomId: String? = null) {
        app.seed.document(
            "households/home/chores/$id",
            mapOf(
                "name" to name,
                "roomId" to roomId,
                "assignedTo" to null,
                "schedule" to mapOf("type" to "everyXDays", "intervalDays" to 1),
                "dueDate" to today.plusDays(1).toString(),
                "active" to true,
                "vacationRule" to "ask",
            ),
        )
    }

    private fun seedEntry(choreId: String, id: String, type: String, by: String, on: LocalDate, recordedOn: LocalDate = on) {
        val recordedAt = recordedOn.atTime(12, 0).atZone(app.clock.zone).toInstant()
        app.seed.document(
            "households/home/chores/$choreId/history/$id",
            buildMap {
                put("type", type)
                if (type == "completed") put("doneOn", on.toString())
                put("byUid", by.lowercase())
                put("byName", by)
                put("recordedAt", recordedAt)
                put("dueDateBefore", on.toString())
                put("dueDateAfter", on.plusDays(1).toString())
                put("expiresAt", recordedAt.plusSeconds(60L * 60 * 24 * 540))
            },
        )
    }
}
