package com.thelaststudioonearth.sweephearts.vacations

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.MainActivity
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.openChoreMaker
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.press
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.pickOption
import com.thelaststudioonearth.sweephearts.harness.typeIntoDatePicker
import com.thelaststudioonearth.sweephearts.harness.typeIntoDateRangePicker
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.ui.choremaker.CHANGE_DUE_DATE_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.CHORE_NAME_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.VACATION_PICKER_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.SAVE_CHORE_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.vacationQuestionTag
import com.thelaststudioonearth.sweephearts.ui.chores.ChoreSwipeAction
import com.thelaststudioonearth.sweephearts.ui.chores.VACATION_BANNER_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.choreCardTag
import com.thelaststudioonearth.sweephearts.ui.chores.swipeActionTag
import com.thelaststudioonearth.sweephearts.ui.vacations.CONFIRM_CANCEL_VACATION_TAG
import com.thelaststudioonearth.sweephearts.ui.vacations.CONFIRM_END_VACATION_TAG
import com.thelaststudioonearth.sweephearts.ui.vacations.NEW_VACATION_TAG
import com.thelaststudioonearth.sweephearts.ui.vacations.PICK_VACATION_DATES_TAG
import com.thelaststudioonearth.sweephearts.ui.vacations.SAVE_VACATION_TAG
import com.thelaststudioonearth.sweephearts.ui.vacations.VACATION_NAME_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.vacations.plannedChoreTag
import com.thelaststudioonearth.sweephearts.ui.vacations.vacationChoicePickerTag
import com.thelaststudioonearth.sweephearts.ui.vacations.vacationRowTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import com.thelaststudioonearth.sweephearts.ui.choremaker.REPEAT_PICKER_TAG

@RunWith(AndroidJUnit4::class)
class VacationsTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    // A Thursday. Vacation and chore writes aren't checked against the server clock, so a fixed date
    // is safe. The vacation is the spec's example: Jul 7 to Jul 13.
    private val today = LocalDate.of(2027, 7, 1)
    private val start = LocalDate.of(2027, 7, 7)
    private val end = LocalDate.of(2027, 7, 13)
    private val weeklyOnFriday = mapOf("type" to "daysOfWeek", "daysOfWeek" to listOf(5), "intervalWeeks" to 1)
    private val everyTwoDays = mapOf("type" to "everyXDays", "intervalDays" to 2)
    private val onTheTenth = mapOf("type" to "dayOfMonth", "dayOfMonth" to 10)

    @Test
    fun theSpecsExamplesMoveWhenTheVacationIsSaved() {
        launchWith {
            seedChore("plants", "Water plants", LocalDate.of(2027, 7, 8), everyTwoDays, "beforeAndAfter")
            seedChore("lawn", "Mow lawn", LocalDate.of(2027, 7, 9), weeklyOnFriday, "after")
            seedChore("fridge", "Clean fridge", LocalDate.of(2027, 7, 10), onTheTenth, "ask")
        }
        openNewVacation()

        fillIn("Beach trip", start, end)

        compose.waitFor(hasTestTag(plannedChoreTag("Mow lawn")))
        compose.onNodeWithTag(plannedChoreTag("Mow lawn")).assertTextEquals("Mow lawn: Jul 9 -> Jul 14")
        compose.onNodeWithTag(plannedChoreTag("Water plants")).assertTextEquals("Water plants: Jul 8 -> Jul 6 and Jul 14")
        // Clean fridge asks, so Save waits for an answer.
        compose.onNodeWithTag(SAVE_VACATION_TAG).performScrollTo().assertIsNotEnabled()
        compose.pickOption(vacationChoicePickerTag("Clean fridge"), "Skip")
        compose.onNodeWithTag(SAVE_VACATION_TAG).performScrollTo().assertIsEnabled().performClick()

        compose.waitFor(hasTestTag(vacationRowTag("Beach trip")))
        assertEquals("2027-07-06", chore("plants").getString("dueDate"))
        assertEquals("2027-07-14", chore("lawn").getString("dueDate"))
        assertEquals("2027-08-10", chore("fridge").getString("dueDate"))
        val vacation = onlyVacation()
        assertEquals("Beach trip", vacation.getString("name"))
        assertEquals("2027-07-07", vacation.getString("startDate"))
        assertEquals("2027-07-13", vacation.getString("endDate"))
        assertEquals(mapOf("plants" to "beforeAndAfter", "lawn" to "after", "fridge" to "skip"), vacation.get("choices"))
        assertEquals(mapOf("plants" to "2027-07-08", "lawn" to "2027-07-09", "fridge" to "2027-07-10"), vacation.get("originalDueDates"))
        val lawnMove = onlyHistory("lawn")
        assertEquals("vacationMove", lawnMove.getString("type"))
        assertEquals(vacation.id, lawnMove.getString("vacationId"))
        assertEquals("2027-07-09", lawnMove.getString("dueDateBefore"))
        assertEquals("2027-07-14", lawnMove.getString("dueDateAfter"))
    }

    @Test
    fun aChoreCanBeSetToSkipVacations() {
        launchWith {}
        compose.openChoreMaker()
        compose.waitFor(hasText("New chore"))
        compose.onNodeWithText("New chore").performClick()
        compose.onNodeWithTag(CHORE_NAME_FIELD_TAG).performTextReplacement("Water plants")

        compose.pickOption(VACATION_PICKER_TAG, "Skip")
        compose.onNodeWithTag(SAVE_CHORE_TAG).performScrollTo().press()

        compose.waitForGone(hasTestTag(SAVE_CHORE_TAG))
        val plants = await(app.firestore.collection("households/home/chores").get(Source.SERVER)).documents.single()
        assertEquals("skip", plants.getString("vacationRule"))
    }

    @Test
    fun aSkipChoreMovesAutomaticallyPastTheVacationWithoutAsking() {
        launchWith {
            seedChore("plants", "Water plants", LocalDate.of(2027, 7, 10), onTheTenth, "skip")
            seedChore("lawn", "Mow lawn", LocalDate.of(2027, 7, 9), weeklyOnFriday, "skip")
        }
        openNewVacation()

        fillIn("Beach trip", start, end)

        compose.waitFor(hasTestTag(plannedChoreTag("Water plants")))
        compose.onNodeWithText("Moving automatically").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(plannedChoreTag("Water plants")).assertTextEquals("Water plants: Jul 10 -> skipped")
        compose.onNodeWithTag(plannedChoreTag("Mow lawn")).assertTextEquals("Mow lawn: Jul 9 -> skipped")
        // Nothing asks, so the vacation can be saved straight away.
        compose.onNodeWithTag(SAVE_VACATION_TAG).performScrollTo().assertIsEnabled().performClick()

        compose.waitFor(hasTestTag(vacationRowTag("Beach trip")))
        assertEquals("2027-08-10", chore("plants").getString("dueDate"))
        assertEquals("2027-07-16", chore("lawn").getString("dueDate"))
        assertEquals(mapOf("plants" to "skip", "lawn" to "skip"), onlyVacation().get("choices"))
    }

    @Test
    fun aStartInThePastAndAnOverlapAreRefused() {
        launchWith { seedVacation("beach", "Beach trip", start, end) }
        openNewVacation()

        fillIn("Ski trip", today.minusDays(1), today.plusDays(2))
        compose.onNodeWithTag(SAVE_VACATION_TAG).performScrollTo().performClick()
        compose.waitFor(hasText("A vacation can start today at the earliest."))

        fillIn("Ski trip", end, end.plusDays(3), renaming = false)
        compose.onNodeWithTag(SAVE_VACATION_TAG).performScrollTo().performClick()
        compose.waitFor(hasText("That overlaps another vacation."))

        assertEquals(1, vacations().size)
    }

    @Test
    fun onAVacationDayTheChoresTabShowsOnlyTheBannerAndOverdueChoresReturnAfter() {
        app.clock.setTo(LocalDate.of(2027, 7, 9))
        val first = launchWith(clockAlreadySet = true) {
            seedVacation("beach", "Beach trip", start, end)
            seedChore("dishes", "Dishes", LocalDate.of(2027, 7, 5), everyTwoDays, "ask")
        }

        compose.waitFor(hasTestTag(VACATION_BANNER_TAG))
        compose.onNodeWithTag(VACATION_BANNER_TAG).assertTextEquals("On vacation: Beach trip, back Jul 14")
        compose.onNodeWithTag(choreCardTag("Dishes")).assertDoesNotExist()

        first.close()
        app.clock.setTo(LocalDate.of(2027, 7, 14))
        app.launch()
        compose.waitFor(hasTestTag(choreCardTag("Dishes")))
        compose.onNodeWithTag(VACATION_BANNER_TAG).assertDoesNotExist()
    }

    @Test
    fun pushingCantPickAVacationDay() {
        launchWith {
            seedVacation("beach", "Beach trip", start, end)
            seedChore("dishes", "Dishes", today, everyTwoDays, "ask")
        }
        compose.waitFor(hasTestTag(choreCardTag("Dishes")))
        compose.onNodeWithTag(choreCardTag("Dishes")).performTouchInput { swipeRight() }
        compose.waitFor(hasTestTag(swipeActionTag("Dishes", ChoreSwipeAction.Push)))
        compose.onNodeWithTag(swipeActionTag("Dishes", ChoreSwipeAction.Push)).performClick()

        compose.typeIntoDatePicker(LocalDate.of(2027, 7, 9))
        compose.onNodeWithText("OK").performClick()
        // The picker refuses the date and stays open.
        compose.onNodeWithText("OK").assertExists()
        compose.typeIntoDatePicker(LocalDate.of(2027, 7, 14))
        compose.onNodeWithText("OK").performClick()

        compose.waitForGone(hasTestTag(choreCardTag("Dishes")))
        assertEquals("2027-07-14", chore("dishes").getString("dueDate"))
    }

    @Test
    fun aNewAskChoreInsideAnUpcomingVacationAsksAndMovesItsFirstDueDate() {
        launchWith { seedVacation("beach", "Beach trip", start, end) }
        compose.openChoreMaker()
        compose.waitFor(hasText("New chore"))
        compose.onNodeWithText("New chore").performClick()
        compose.onNodeWithTag(CHORE_NAME_FIELD_TAG).performTextReplacement("Gutters")
        compose.pickOption(REPEAT_PICKER_TAG, "One-time")
        // Due today, before the vacation, so nothing to ask yet.
        compose.onNodeWithTag(vacationQuestionTag("Beach trip")).assertDoesNotExist()

        compose.onNodeWithTag(CHANGE_DUE_DATE_TAG).performScrollTo().press()
        compose.typeIntoDatePicker(LocalDate.of(2027, 7, 9))
        compose.onNodeWithText("OK").performClick()
        compose.waitFor(hasTestTag(vacationQuestionTag("Beach trip")))
        compose.onNodeWithTag(SAVE_CHORE_TAG).performScrollTo().press()
        compose.waitFor(hasText("Choose what happens to this chore during Beach trip."))
        compose.pickOption(vacationQuestionTag("Beach trip"), "After")
        compose.onNodeWithTag(SAVE_CHORE_TAG).performScrollTo().performClick()

        compose.waitForGone(hasTestTag(SAVE_CHORE_TAG))
        val gutters = await(app.firestore.collection("households/home/chores").get(Source.SERVER)).documents.single()
        assertEquals("2027-07-14", gutters.getString("dueDate"))
        assertEquals(mapOf(gutters.id to "after"), vacation("beach").get("choices"))
    }

    @Test
    fun cancellingUndoesMovesButLeavesChoresChangedSince() {
        launchWith {
            seedChore("lawn", "Mow lawn", LocalDate.of(2027, 7, 14), weeklyOnFriday, "after")
            seedChore("plants", "Water plants", LocalDate.of(2027, 7, 20), everyTwoDays, "beforeAndAfter")
            seedHistory("lawn", "lawn-move", "2027-07-09", "2027-07-14")
            seedHistory("plants", "plants-move", "2027-07-08", "2027-07-06")
            // Water plants was pushed to Jul 20 after the vacation moved it, so it stays there.
            seedVacation(
                "beach", "Beach trip", start, end,
                original = mapOf("lawn" to "2027-07-09", "plants" to "2027-07-08"),
                moved = mapOf("lawn" to "2027-07-14", "plants" to "2027-07-06"),
                entries = mapOf("lawn" to "lawn-move", "plants" to "plants-move"),
            )
        }
        openVacations()

        compose.waitFor(hasTestTag(vacationRowTag("Beach trip")))
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithTag(CONFIRM_CANCEL_VACATION_TAG).performClick()

        compose.waitForGone(hasTestTag(vacationRowTag("Beach trip")))
        assertEquals("2027-07-09", chore("lawn").getString("dueDate"))
        assertFalse(app.seed.documentExists("households/home/chores/lawn/history/lawn-move"))
        assertEquals("2027-07-20", chore("plants").getString("dueDate"))
        assertTrue(app.seed.documentExists("households/home/chores/plants/history/plants-move"))
    }

    @Test
    fun editingToNewDatesRedoesTheMoves() {
        launchWith {
            seedChore("lawn", "Mow lawn", LocalDate.of(2027, 7, 14), weeklyOnFriday, "after")
            seedHistory("lawn", "lawn-move", "2027-07-09", "2027-07-14")
            seedVacation(
                "beach", "Beach trip", start, end,
                original = mapOf("lawn" to "2027-07-09"),
                moved = mapOf("lawn" to "2027-07-14"),
                entries = mapOf("lawn" to "lawn-move"),
            )
        }
        openVacations()

        compose.waitFor(hasTestTag(vacationRowTag("Beach trip")))
        compose.onNodeWithText("Edit").performClick()
        // Tuesday to Thursday: no Friday inside, so Mow lawn goes back to its usual day.
        fillIn("Beach trip", LocalDate.of(2027, 7, 20), LocalDate.of(2027, 7, 22), renaming = false)
        compose.waitFor(hasText("No chores come due during this vacation."))
        compose.onNodeWithTag(SAVE_VACATION_TAG).performScrollTo().performClick()

        compose.waitFor(hasTestTag(vacationRowTag("Beach trip")) and hasAnyDescendant(hasText("Jul 20 - Jul 22", substring = true)))
        assertEquals("2027-07-09", chore("lawn").getString("dueDate"))
        val edited = onlyVacation()
        assertEquals("2027-07-20", edited.getString("startDate"))
        assertEquals(emptyMap<String, Any>(), edited.get("originalDueDates"))
        assertFalse(app.seed.documentExists("households/home/chores/lawn/history/lawn-move"))
    }

    @Test
    fun endingEarlyBringsMovedChoresBackFromToday() {
        app.clock.setTo(LocalDate.of(2027, 7, 9))
        launchWith(clockAlreadySet = true) {
            seedChore("lawn", "Mow lawn", LocalDate.of(2027, 7, 14), weeklyOnFriday, "after")
            seedHistory("lawn", "lawn-move", "2027-07-09", "2027-07-14")
            seedVacation(
                "beach", "Beach trip", start, end,
                original = mapOf("lawn" to "2027-07-09"),
                moved = mapOf("lawn" to "2027-07-14"),
                entries = mapOf("lawn" to "lawn-move"),
            )
        }
        openVacations()

        compose.waitFor(hasTestTag(vacationRowTag("Beach trip")) and hasAnyDescendant(hasText("Happening now", substring = true)))
        compose.onNodeWithText("End early").performClick()
        compose.onNodeWithTag(CONFIRM_END_VACATION_TAG).performClick()

        compose.waitFor(hasTestTag(vacationRowTag("Beach trip")) and hasAnyDescendant(hasText("Past", substring = true)))
        assertEquals("2027-07-08", vacation("beach").getString("endDate"))
        assertEquals("2027-07-09", chore("lawn").getString("dueDate"))
    }

    private fun launchWith(clockAlreadySet: Boolean = false, seed: () -> Unit): ActivityScenario<MainActivity> {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        if (!clockAlreadySet) app.clock.setTo(today)
        seed()
        return app.launch().also { compose.waitFor(isTab("Chores")) }
    }

    private fun openVacations() {
        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("Open vacations"))
        compose.onNodeWithText("Open vacations").performScrollTo().performClick()
    }

    private fun openNewVacation() {
        openVacations()
        compose.waitFor(hasTestTag(NEW_VACATION_TAG))
        compose.onNodeWithTag(NEW_VACATION_TAG).performClick()
        compose.waitFor(hasTestTag(VACATION_NAME_FIELD_TAG))
    }

    private fun fillIn(name: String, first: LocalDate, last: LocalDate, renaming: Boolean = true) {
        if (renaming) compose.onNodeWithTag(VACATION_NAME_FIELD_TAG).performTextReplacement(name)
        compose.onNodeWithTag(PICK_VACATION_DATES_TAG).performScrollTo().press()
        compose.typeIntoDateRangePicker(first, last)
        compose.onNodeWithText("OK").performClick()
    }

    private fun seedChore(id: String, name: String, dueDate: LocalDate, schedule: Map<String, Any>, rule: String) {
        app.seed.document(
            "households/home/chores/$id",
            mapOf(
                "name" to name,
                "roomId" to null,
                "assignedTo" to null,
                "schedule" to schedule,
                "dueDate" to dueDate.toString(),
                "active" to true,
                "vacationRule" to rule,
            ),
        )
    }

    private fun seedHistory(choreId: String, entryId: String, before: String, after: String) {
        app.seed.document(
            "households/home/chores/$choreId/history/$entryId",
            mapOf(
                "type" to "vacationMove",
                "vacationId" to "beach",
                "byUid" to "seed",
                "byName" to "Sarah",
                "dueDateBefore" to before,
                "dueDateAfter" to after,
            ),
        )
    }

    private fun seedVacation(
        id: String,
        name: String,
        first: LocalDate,
        last: LocalDate,
        original: Map<String, String> = emptyMap(),
        moved: Map<String, String> = emptyMap(),
        entries: Map<String, String> = emptyMap(),
    ) {
        app.seed.document(
            "households/home/vacations/$id",
            mapOf(
                "name" to name,
                "startDate" to first.toString(),
                "endDate" to last.toString(),
                "choices" to original.mapValues { "after" },
                "originalDueDates" to original,
                "movedDueDates" to moved,
                "moveEntryIds" to entries,
                "createdBy" to "seed",
            ),
        )
    }

    // Waits for this client's own writes to reach the server first, so a check can't race the commit.
    private fun chore(id: String): DocumentSnapshot {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.document("households/home/chores/$id").get(Source.SERVER))
    }

    private fun vacation(id: String): DocumentSnapshot {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.document("households/home/vacations/$id").get(Source.SERVER))
    }

    private fun vacations(): List<DocumentSnapshot> {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.collection("households/home/vacations").get(Source.SERVER)).documents
    }

    private fun onlyVacation(): DocumentSnapshot = vacations().single()

    private fun onlyHistory(choreId: String): DocumentSnapshot {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.collection("households/home/chores/$choreId/history").get(Source.SERVER)).documents.single()
    }
}
