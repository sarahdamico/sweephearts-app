package com.thelaststudioonearth.sweephearts.chores

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.assertInListOrder
import com.thelaststudioonearth.sweephearts.harness.waitForInList
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.markChoreDone
import com.thelaststudioonearth.sweephearts.harness.pickPeople
import com.thelaststudioonearth.sweephearts.harness.pickTimeFrame
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.ui.chores.UNDO_BAR_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.choreCardTag
import com.thelaststudioonearth.sweephearts.ui.chores.ALL_DONE_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.ALL_DONE_TEXT
import com.thelaststudioonearth.sweephearts.ui.chores.ChoreSwipeAction
import com.thelaststudioonearth.sweephearts.ui.chores.PEOPLE_FILTER_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.TIME_FRAME_FILTER_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.choreDoneTag
import com.thelaststudioonearth.sweephearts.ui.chores.choreRoomTag
import com.thelaststudioonearth.sweephearts.ui.chores.swipeActionTag
import com.thelaststudioonearth.sweephearts.ui.chores.sectionHeaderTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ChoresTabTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    // A Wednesday. History writes aren't checked against the server clock, so a fixed date is safe.
    private val today = LocalDate.of(2027, 3, 17)
    private val daily = mapOf("type" to "everyXDays", "intervalDays" to 1)

    @Test
    fun eachDateFilterShowsItsDaysPlusEverythingOverdue() {
        startWith {
            seedChore("overdue", "Overdue chore", today.minusDays(1))
            seedChore("today", "Today chore", today)
            seedChore("tomorrow", "Tomorrow chore", today.plusDays(1))
            seedChore("soon", "Soon chore", today.plusDays(3))
            seedChore("later", "Later chore", today.plusDays(10))
        }

        expectShown("Overdue chore", "Today chore")
        expectHidden("Tomorrow chore", "Soon chore", "Later chore")
        compose.pickTimeFrame("Today & tomorrow")
        expectShown("Overdue chore", "Today chore", "Tomorrow chore")
        expectHidden("Soon chore", "Later chore")
        compose.pickTimeFrame("Next 7 days")
        expectShown("Overdue chore", "Today chore", "Tomorrow chore", "Soon chore")
        expectHidden("Later chore")
        compose.pickTimeFrame("All dates")
        expectShown("Later chore")
        compose.waitForInList(hasTestTag(choreCardTag("Overdue chore")) and hasAnyDescendant(hasText("due Tue"))).assertIsDisplayed()
    }

    @Test
    fun sectionsAreInOrderAndAlphabetical() {
        startWith {
            seedChore("b", "Wipe counters", today)
            seedChore("a", "Dishes", today)
            seedChore("c", "Mop", today.minusDays(2))
            seedChore("d", "Laundry", today.plusDays(3))
        }
        compose.pickTimeFrame("All dates")

        compose.waitForInList(hasTestTag(sectionHeaderTag("Sat, Mar 20")))
        compose.assertInListOrder(
            hasTestTag(sectionHeaderTag("Overdue")),
            hasTestTag(sectionHeaderTag("Today")),
            hasTestTag(sectionHeaderTag("Sat, Mar 20")),
        )
        compose.assertInListOrder(hasTestTag(choreCardTag("Dishes")), hasTestTag(choreCardTag("Wipe counters")))
    }

    @Test
    fun mineShowsMyChoresAndAnyonesAndLabelsShowWhoseTheyAre() {
        val mike = app.otherMember(TestUser.MIKE)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", mike.uid to "Mike"))
        app.clock.setTo(today)
        seedChore("mine", "My chore", today, assignedTo = sarah)
        seedChore("anyone", "Anyone chore", today)
        seedChore("mikes", "Mike chore", today, assignedTo = mike.uid)
        launchToChores()

        expectShown("My chore", "Anyone chore")
        expectHidden("Mike chore")
        compose.waitFor(hasTestTag(choreCardTag("My chore")) and hasAnyDescendant(hasText("You")))
        compose.pickPeople("Everyone")
        compose.waitFor(hasTestTag(choreCardTag("Mike chore")) and hasAnyDescendant(hasText("Mike")))
        compose.onNode(hasTestTag(choreCardTag("Anyone chore")) and hasAnyDescendant(hasText("Anyone"))).assertDoesNotExist()
    }

    @Test
    fun checkingOffRecordsHistoryAndMovesAWeeklyChoreToItsNextDate() {
        val sarah = startWith {
            seedChore("mow", "Mow lawn", today, schedule = mapOf("type" to "daysOfWeek", "daysOfWeek" to listOf(3, 6), "intervalWeeks" to 1))
        }

        compose.markChoreDone("Mow lawn")

        compose.waitForGone(hasTestTag(choreCardTag("Mow lawn")))
        await(app.firestore.waitForPendingWrites())
        val chore = await(app.firestore.document("households/home/chores/mow").get(Source.SERVER))
        assertEquals("2027-03-20", chore.getString("dueDate"))
        val entry = await(app.firestore.collection("households/home/chores/mow/history").get(Source.SERVER)).documents.single()
        assertEquals("completed", entry.getString("type"))
        assertEquals("2027-03-17", entry.getString("doneOn"))
        assertEquals(sarah, entry.getString("byUid"))
        assertEquals("Sarah", entry.getString("byName"))
        assertEquals("2027-03-17", entry.getString("dueDateBefore"))
        assertEquals("2027-03-20", entry.getString("dueDateAfter"))
        assertNotNull(entry.getTimestamp("recordedAt"))
        val expiresAt = checkNotNull(entry.getTimestamp("expiresAt")).toDate().toInstant()
        assertEquals(today.plusMonths(18), expiresAt.atZone(app.clock.zone).toLocalDate())
    }

    @Test
    fun undoRestoresTheChoreAndRemovesTheEntry() {
        startWith { seedChore("dishes", "Dishes", today) }

        compose.markChoreDone("Dishes")
        compose.waitFor(hasTestTag(UNDO_BAR_TAG))
        compose.onNodeWithText("Undo").performClick()

        compose.waitFor(hasTestTag(choreCardTag("Dishes")))
        await(app.firestore.waitForPendingWrites())
        assertEquals("2027-03-17", await(app.firestore.document("households/home/chores/dishes").get(Source.SERVER)).getString("dueDate"))
        assertTrue(await(app.firestore.collection("households/home/chores/dishes/history").get(Source.SERVER)).isEmpty)
    }

    @Test
    fun theUndoOfferGoesAwayAfterFiveSeconds() {
        startWith { seedChore("dishes", "Dishes", today) }

        compose.markChoreDone("Dishes")
        compose.waitFor(hasTestTag(UNDO_BAR_TAG))
        val shownAt = Instant.now()

        compose.waitForGone(hasTestTag(UNDO_BAR_TAG), timeoutMillis = 10_000)
        assertTrue("The Undo offer should last about five seconds", Instant.now().toEpochMilli() - shownAt.toEpochMilli() >= 4_000)
    }

    @Test
    fun aWeeklyChoreMissedThreeTimesShowsOnceAndMovesPastToday() {
        startWith {
            seedChore("mow", "Mow lawn", today.minusWeeks(3), schedule = mapOf("type" to "daysOfWeek", "daysOfWeek" to listOf(3), "intervalWeeks" to 1))
        }

        compose.waitFor(hasTestTag(choreCardTag("Mow lawn")) and hasAnyDescendant(hasText("due Feb 24")))
        compose.markChoreDone("Mow lawn")

        compose.waitForGone(hasTestTag(choreCardTag("Mow lawn")))
        await(app.firestore.waitForPendingWrites())
        assertEquals("2027-03-24", await(app.firestore.document("households/home/chores/mow").get(Source.SERVER)).getString("dueDate"))
    }

    @Test
    fun retiredAndDeletedChoresNeverShow() {
        startWith {
            seedChore("visible", "Visible chore", today)
            seedChore("retired", "Retired chore", today, active = false)
            seedChore("deleted", "Deleted chore", today, deleted = true)
        }
        compose.pickTimeFrame("All dates")

        expectShown("Visible chore")
        expectHidden("Retired chore", "Deleted chore")
    }

    @Test
    fun eachCardShowsItsRoomSoSameNamedChoresCanBeToldApart() {
        startWith {
            app.seed.document("households/home/rooms/upstairs", mapOf("name" to "Upstairs bath"))
            app.seed.document("households/home/rooms/downstairs", mapOf("name" to "Downstairs bath"))
            seedChore("toilet1", "Clean toilet", today, roomId = "upstairs")
            seedChore("toilet2", "Clean toilet", today, roomId = "downstairs")
            seedChore("trash", "Trash", today)
        }

        compose.waitForInList(hasTestTag(choreRoomTag("Clean toilet")) and hasAnyDescendant(hasText("Upstairs bath"))).assertIsDisplayed()
        compose.waitForInList(hasTestTag(choreRoomTag("Clean toilet")) and hasAnyDescendant(hasText("Downstairs bath"))).assertIsDisplayed()
        compose.waitForInList(hasTestTag(choreCardTag("Trash")))
        compose.onNodeWithTag(choreRoomTag("Trash")).assertDoesNotExist()
    }

    @Test
    fun withNothingToDoTheTabSaysAllDone() {
        startWith { seedChore("later", "Later chore", today.plusDays(3)) }

        compose.waitFor(hasTestTag(ALL_DONE_TAG))
        compose.onNodeWithText(ALL_DONE_TEXT).assertIsDisplayed()

        compose.pickTimeFrame("Next 7 days")
        compose.waitForInList(hasTestTag(choreCardTag("Later chore")))
        compose.onNodeWithTag(ALL_DONE_TAG).assertDoesNotExist()
    }

    @Test
    fun theFiltersAreDropdownsThatShowTheirChoice() {
        startWith { seedChore("dishes", "Dishes", today) }

        // Each pill is one tappable node, so its text belongs to the pill itself.
        compose.onNode(hasTestTag(TIME_FRAME_FILTER_TAG) and hasText("Today")).assertIsDisplayed()
        compose.onNode(hasTestTag(PEOPLE_FILTER_TAG) and hasText("Mine")).assertIsDisplayed()

        compose.pickTimeFrame("All dates")
        compose.pickPeople("Everyone")

        compose.waitFor(hasTestTag(TIME_FRAME_FILTER_TAG) and hasText("All dates"))
        compose.waitFor(hasTestTag(PEOPLE_FILTER_TAG) and hasText("Everyone"))
    }

    @Test
    fun theFiltersAreRememberedAfterTheAppCloses() {
        startWith { seedChore("dishes", "Dishes", today) }
        compose.pickTimeFrame("Next 7 days")
        compose.pickPeople("Everyone")

        app.launch()

        compose.waitFor(hasTestTag(TIME_FRAME_FILTER_TAG) and hasText("Next 7 days"))
        compose.onNode(hasTestTag(PEOPLE_FILTER_TAG) and hasText("Everyone")).assertIsDisplayed()
    }

    @Test
    fun eachPersonOnThePhoneHasTheirOwnRememberedFilters() {
        val mike = app.otherMember(TestUser.MIKE)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", mike.uid to "Mike"))
        app.clock.setTo(today)
        launchToChores()
        compose.pickTimeFrame("All dates")

        app.signInAs(TestUser.MIKE)
        app.launch()

        compose.waitFor(hasTestTag(TIME_FRAME_FILTER_TAG) and hasText("Today"))
    }

    @Test
    fun offlineAChoreCantBeSwipedOpen() {
        startWith { seedChore("dishes", "Dishes", today) }

        app.goOffline()

        compose.waitFor(hasText("Not connected. Changes are paused."), timeoutMillis = 20_000)
        compose.waitForInList(hasTestTag(choreCardTag("Dishes"))).performTouchInput { swipeLeft() }
        compose.onNodeWithTag(choreDoneTag("Dishes")).assertDoesNotExist()
        compose.onNodeWithTag(choreCardTag("Dishes")).performTouchInput { swipeRight() }
        compose.onNodeWithTag(swipeActionTag("Dishes", ChoreSwipeAction.Skip)).assertDoesNotExist()
        assertFalse(await(app.firestore.collection("households/home/chores/dishes/history").get()).documents.isNotEmpty())
    }

    private fun startWith(seed: () -> Unit): String {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.clock.setTo(today)
        seed()
        launchToChores()
        return sarah
    }

    private fun launchToChores() {
        app.launch()
        compose.waitFor(isTab("Chores"))
        compose.waitFor(hasTestTag(TIME_FRAME_FILTER_TAG))
    }

    private fun expectShown(vararg names: String) = names.forEach { compose.waitForInList(hasTestTag(choreCardTag(it))) }

    private fun expectHidden(vararg names: String) = names.forEach { compose.onNodeWithTag(choreCardTag(it)).assertDoesNotExist() }

    private fun seedChore(
        id: String,
        name: String,
        dueDate: LocalDate,
        assignedTo: String? = null,
        roomId: String? = null,
        schedule: Map<String, Any> = daily,
        active: Boolean = true,
        deleted: Boolean = false,
    ) {
        val fields = mutableMapOf<String, Any?>(
            "name" to name,
            "roomId" to roomId,
            "assignedTo" to assignedTo,
            "schedule" to schedule,
            "dueDate" to dueDate.toString(),
            "active" to active,
            "vacationRule" to "ask",
        )
        if (deleted) fields["deletedAt"] = app.clock.instant()
        app.seed.document("households/home/chores/$id", fields)
    }
}
