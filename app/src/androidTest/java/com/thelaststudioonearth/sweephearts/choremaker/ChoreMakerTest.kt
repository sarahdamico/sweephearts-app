package com.thelaststudioonearth.sweephearts.choremaker

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.press
import com.thelaststudioonearth.sweephearts.harness.expandChoreGroup
import com.thelaststudioonearth.sweephearts.harness.findChoreInMaker
import com.thelaststudioonearth.sweephearts.harness.openChoreMaker
import com.thelaststudioonearth.sweephearts.harness.waitForInList
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.pickOption
import com.thelaststudioonearth.sweephearts.harness.typeIntoDatePicker
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.ui.choremaker.ASSIGNEE_PICKER_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.CHANGE_DUE_DATE_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.CHORE_NAME_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.CHORE_SEARCH_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.CONFIRM_DELETE_CHORE_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.LAST_DAY_OF_MONTH_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.dayOfMonthTag
import com.thelaststudioonearth.sweephearts.ui.choremaker.DETAILS_DELETE_CHORE_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.DUE_DATE_TEXT_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.EDIT_CHORE_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.INTERVAL_DAYS_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.INTERVAL_WEEKS_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.REPEAT_PICKER_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.ONE_TIME_NOTE_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.ROOM_NAME_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.ROOM_PICKER_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.SAVE_CHORE_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.YEAR_DAY_PICKER_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.YEAR_MONTH_PICKER_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.choreRowTag
import com.thelaststudioonearth.sweephearts.ui.choremaker.groupHeaderTag
import com.thelaststudioonearth.sweephearts.ui.choremaker.roomMenuTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class ChoreMakerTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    // A Wednesday. Chore writes aren't checked against the server clock, so a fixed date is safe.
    private val today = LocalDate.of(2027, 3, 17)

    @Test
    fun eachScheduleTypeIsSavedWithTheRightSummaryAndFirstDueDate() {
        val sarah = startInHome()

        createChore("Gutters", listed = false) { compose.pickOption(REPEAT_PICKER_TAG, "One-time") }
        createChore("Water plants") {
            compose.pickOption(REPEAT_PICKER_TAG, "Every X days")
            compose.onNodeWithTag(INTERVAL_DAYS_FIELD_TAG).performTextReplacement("3")
        }
        createChore("Mow lawn") {
            compose.pickOption(REPEAT_PICKER_TAG, "Days of the week")
            compose.onNodeWithText("Mon").performClick()
            compose.onNodeWithText("Fri").performClick()
            compose.onNodeWithTag(INTERVAL_WEEKS_FIELD_TAG).performTextReplacement("2")
        }
        createChore("Pay rent") {
            compose.pickOption(REPEAT_PICKER_TAG, "Days of the month")
            compose.onNodeWithTag(LAST_DAY_OF_MONTH_TAG).performScrollTo().performClick()
        }
        createChore("Smoke alarms") {
            compose.pickOption(REPEAT_PICKER_TAG, "Day of the year")
            compose.pickOption(YEAR_MONTH_PICKER_TAG, "Mar")
            compose.pickOption(YEAR_DAY_PICKER_TAG, "15")
        }

        expectRow("Water plants", "Every 3 days | Due Wed, Mar 17")
        expectRow("Mow lawn", "Every 2 weeks: Mon, Fri | Due Fri, Mar 19")
        expectRow("Pay rent", "Last day of the month | Due Wed, Mar 31")
        expectRow("Smoke alarms", "Mar 15 every year | Due Wed, Mar 15, 2028")
        val chores = await(app.firestore.collection("households/home/chores").get(Source.SERVER))
        val mow = chores.documents.single { it.getString("name") == "Mow lawn" }
        assertEquals(mapOf("type" to "daysOfWeek", "daysOfWeek" to listOf(1L, 5L), "intervalWeeks" to 2L), mow.get("schedule"))
        assertEquals("2027-03-19", mow.getString("dueDate"))
        assertEquals(true, mow.getBoolean("active"))
        assertEquals("ask", mow.getString("vacationRule"))
        assertEquals(sarah, mow.getString("createdBy"))
        // One-time chores are saved but not listed here; they show on the Chores tab.
        val gutters = chores.documents.single { it.getString("name") == "Gutters" }
        assertEquals(mapOf("type" to "once"), gutters.get("schedule"))
        assertEquals("2027-03-17", gutters.getString("dueDate"))
    }

    @Test
    fun severalDaysOfTheMonthAreSavedSummarizedAndShownAgainWhenEditing() {
        startInHome()

        createChore("Water plants") {
            compose.pickOption(REPEAT_PICKER_TAG, "Days of the month")
            compose.onNodeWithTag(dayOfMonthTag(10)).performScrollTo().performClick()
            compose.onNodeWithTag(dayOfMonthTag(20)).performScrollTo().performClick()
            compose.onNodeWithTag(LAST_DAY_OF_MONTH_TAG).performScrollTo().performClick()
            compose.onNodeWithTag(DUE_DATE_TEXT_TAG).performScrollTo().assertTextEquals("Sat, Mar 20")
        }

        expectRow("Water plants", "Monthly on the 10th, 20th, and last day | Due Sat, Mar 20")
        val plants = await(app.firestore.collection("households/home/chores").get(Source.SERVER)).documents.single()
        assertEquals(mapOf("type" to "dayOfMonth", "daysOfMonth" to listOf(10L, 20L), "lastDay" to true), plants.get("schedule"))

        editChore("Water plants")
        compose.onNodeWithTag(dayOfMonthTag(10)).performScrollTo().assertIsOn()
        compose.onNodeWithTag(dayOfMonthTag(20)).assertIsOn()
        compose.onNodeWithTag(dayOfMonthTag(11)).assertIsOff()
        compose.onNodeWithTag(LAST_DAY_OF_MONTH_TAG).performScrollTo().assertIsOn()
    }

    @Test
    fun withNoDayOfTheMonthPickedTheFormSaysSo() {
        startInHome()

        compose.onNodeWithText("New chore").performClick()
        compose.onNodeWithTag(CHORE_NAME_FIELD_TAG).performTextReplacement("Water plants")
        compose.pickOption(REPEAT_PICKER_TAG, "Days of the month")
        compose.onNodeWithTag(SAVE_CHORE_TAG).performScrollTo().press()

        compose.waitFor(hasText("Pick at least one day of the month."))
        compose.onNodeWithTag(SAVE_CHORE_TAG).assertExists()
    }

    @Test
    fun aChosenDueDateIsSaved() {
        startInHome()

        createChore("Clean gutters") {
            compose.onNodeWithTag(CHANGE_DUE_DATE_TAG).performScrollTo().performClick()
            compose.typeIntoDatePicker(LocalDate.of(2027, 4, 12))
            compose.onNodeWithText("OK").performClick()
            compose.onNodeWithTag(DUE_DATE_TEXT_TAG).assertTextEquals("Mon, Apr 12")
        }

        expectRow("Clean gutters", "Every 7 days | Due Mon, Apr 12")
    }

    @Test
    fun aRoomCanBeCreatedFromTheFormAndIsSelected() {
        startInHome()

        createChore("Wipe counters") {
            compose.pickOption(ROOM_PICKER_TAG, "+ New room")
            compose.onNodeWithTag(ROOM_NAME_FIELD_TAG).performTextReplacement("Kitchen")
            compose.onNodeWithText("Save room").performClick()
            compose.waitFor(hasTestTag(ROOM_PICKER_TAG) and hasText("Kitchen"))
        }

        compose.waitForInList(hasTestTag(groupHeaderTag("Kitchen")))
        compose.onNodeWithTag(groupHeaderTag("Kitchen")).assertTextContains("Kitchen (1)")
    }

    @Test
    fun assignmentLabelsShowYouAMemberOrNothing() {
        val mike = app.otherMember(TestUser.MIKE)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", mike.uid to "Mike"))
        app.clock.setTo(today)
        launchIntoChoreMaker()

        createChore("Dishes") { compose.pickOption(ASSIGNEE_PICKER_TAG, "Sarah (you)") }
        createChore("Trash") { compose.pickOption(ASSIGNEE_PICKER_TAG, "Mike") }
        createChore("Recycling") {}

        expectRow("Dishes", "Every 7 days | Due Wed, Mar 17 | You")
        expectRow("Trash", "Every 7 days | Due Wed, Mar 17 | Mike")
        expectRow("Recycling", "Every 7 days | Due Wed, Mar 17")
    }

    @Test
    fun editingTheScheduleRefreshesTheSuggestionButAChosenDateSticks() {
        startInHome()
        createChore("Mop") {}

        editChore("Mop")
        compose.pickOption(REPEAT_PICKER_TAG, "Days of the month")
        compose.onNodeWithTag(dayOfMonthTag(1)).performScrollTo().performClick()
        compose.onNodeWithTag(DUE_DATE_TEXT_TAG).performScrollTo().assertTextEquals("Thu, Apr 1")
        compose.onNodeWithTag(CHANGE_DUE_DATE_TAG).performScrollTo().performClick()
        compose.typeIntoDatePicker(LocalDate.of(2027, 5, 1))
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithTag(dayOfMonthTag(15)).performScrollTo().performClick()
        compose.onNodeWithTag(dayOfMonthTag(1)).performScrollTo().performClick()
        compose.onNodeWithTag(DUE_DATE_TEXT_TAG).performScrollTo().assertTextEquals("Sat, May 1")
        save()
        compose.onNodeWithText("Monthly on the 15th").assertIsDisplayed()
        compose.onNodeWithText("Next: Due Sat, May 1").assertIsDisplayed()
    }

    @Test
    fun roomsCanBeRenamedAndDeletingOneMovesItsChoresToNoRoom() {
        startInHome()
        app.seed.document("households/home/rooms/kitchen", mapOf("name" to "Kitchen"))
        seedChore("dishes", "Dishes", roomId = "kitchen")
        compose.waitFor(hasTestTag(roomMenuTag("Kitchen")))

        compose.onNodeWithTag(roomMenuTag("Kitchen")).performClick()
        compose.onNodeWithText("Rename").performClick()
        compose.onNodeWithTag(ROOM_NAME_FIELD_TAG).performTextReplacement("Galley")
        compose.onNodeWithText("Save room").performClick()
        compose.waitFor(hasTestTag(roomMenuTag("Galley")))

        compose.onNodeWithTag(roomMenuTag("Galley")).performClick()
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Delete room").performClick()

        compose.waitForInList(hasTestTag(groupHeaderTag("No room")))
        compose.onNodeWithTag(groupHeaderTag("Galley")).assertDoesNotExist()
        assertNull(read("households/home/chores/dishes").getString("roomId"))
    }

    @Test
    fun deletingAChoreHidesItAndKeepsTheRecordForEighteenMonths() {
        startInHome()
        seedChore("dishes", "Dishes")

        openChore("Dishes")
        compose.onNodeWithTag(DETAILS_DELETE_CHORE_TAG).performClick()
        compose.onNodeWithTag(CONFIRM_DELETE_CHORE_TAG).performClick()

        compose.waitForGone(hasTestTag(choreRowTag("Dishes")))
        val deleted = read("households/home/chores/dishes")
        val deletedAt = checkNotNull(deleted.getTimestamp("deletedAt")).toDate().toInstant().atZone(ZoneId.of("UTC"))
        val expiresAt = checkNotNull(deleted.getTimestamp("expiresAt")).toDate().toInstant().atZone(ZoneId.of("UTC"))
        assertEquals(deletedAt.plusMonths(18), expiresAt)
    }

    @Test
    fun oneTimeChoresAreLeftOutWhetherDoneOrNot() {
        startInHome()
        seedChore("gutters", "Clean gutters", schedule = mapOf("type" to "once"))
        seedChore("fence", "Clean fence", schedule = mapOf("type" to "once"), active = false)
        seedChore("car", "Clean car")

        compose.onNodeWithTag(CHORE_SEARCH_TAG).performTextReplacement("Clean")
        compose.waitForInList(hasTestTag(choreRowTag("Clean car")))
        compose.onNodeWithTag(choreRowTag("Clean gutters")).assertDoesNotExist()
        compose.onNodeWithTag(choreRowTag("Clean fence")).assertDoesNotExist()
        compose.onNodeWithTag(CHORE_SEARCH_TAG).performTextReplacement("gutters")
        compose.waitFor(hasText("No chores match \"gutters\"."))
    }

    @Test
    fun aNewChoreStartsWeeklyAndOneTimeSaysWhereItWillShow() {
        startInHome()

        compose.onNodeWithText("New chore").performClick()
        compose.waitFor(hasTestTag(REPEAT_PICKER_TAG) and hasText("Every X days"))
        compose.onNode(hasTestTag(INTERVAL_DAYS_FIELD_TAG) and hasText("7")).assertExists()
        compose.onNodeWithTag(ONE_TIME_NOTE_TAG).assertDoesNotExist()

        compose.pickOption(REPEAT_PICKER_TAG, "One-time")
        compose.onNodeWithTag(ONE_TIME_NOTE_TAG).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun everyGroupStartsCollapsedAndOpensOnTap() {
        startInHome()
        app.seed.document("households/home/rooms/kitchen", mapOf("name" to "Kitchen"))
        seedChore("dishes", "Dishes", roomId = "kitchen")
        seedChore("recycling", "Recycling")

        compose.waitForInList(hasTestTag(groupHeaderTag("Kitchen")) and hasText("Kitchen (1)", substring = true))
        compose.waitForInList(hasTestTag(groupHeaderTag("No room")) and hasContentDescription("Expand"))
        compose.onNodeWithTag(choreRowTag("Dishes")).assertDoesNotExist()
        compose.onNodeWithTag(choreRowTag("Recycling")).assertDoesNotExist()

        compose.expandChoreGroup("Kitchen")
        compose.waitForInList(hasTestTag(choreRowTag("Dishes"))).assertIsDisplayed()
        compose.onNodeWithTag(choreRowTag("Recycling")).assertDoesNotExist()
    }

    @Test
    fun searchShowsMatchingChoresFromEveryGroupAndClearingItCollapsesThemAgain() {
        startInHome()
        app.seed.document("households/home/rooms/kitchen", mapOf("name" to "Kitchen"))
        app.seed.document("households/home/rooms/bathroom", mapOf("name" to "Bathroom"))
        seedChore("counters", "Wipe counters", roomId = "kitchen")
        seedChore("dishes", "Dishes", roomId = "kitchen")
        seedChore("mirror", "Wipe mirror", roomId = "bathroom")
        seedChore("car", "Wash car")
        compose.waitForInList(hasTestTag(groupHeaderTag("No room")))

        compose.onNodeWithTag(CHORE_SEARCH_TAG).performTextReplacement("WIPE")

        compose.waitForInList(hasTestTag(choreRowTag("Wipe mirror"))).assertIsDisplayed()
        compose.waitForInList(hasTestTag(choreRowTag("Wipe counters"))).assertIsDisplayed()
        compose.onNodeWithTag(choreRowTag("Dishes")).assertDoesNotExist()
        compose.onNodeWithTag(groupHeaderTag("No room")).assertDoesNotExist()

        compose.onNodeWithTag(CHORE_SEARCH_TAG).performTextReplacement("vacuum")
        compose.waitFor(hasText("No chores match \"vacuum\"."))

        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.waitForInList(hasTestTag(groupHeaderTag("No room")) and hasContentDescription("Expand"))
        compose.onNodeWithTag(choreRowTag("Wipe mirror")).assertDoesNotExist()
    }

    @Test
    fun theChoreMakerOpensFromSettingsAndIsNoLongerATab() {
        startInHome()

        compose.onNode(hasText("Chore Maker") and isHeading()).assertIsDisplayed()
        compose.onNode(isTab("Chore Maker")).assertDoesNotExist()
        compose.onTab("Settings").assertIsSelected()
    }

    @Test
    fun offlineTheCreateButtonsAreDisabled() {
        startInHome()

        app.goOffline()

        compose.waitFor(hasText("Not connected. Changes are paused."), timeoutMillis = 20_000)
        compose.onNodeWithText("New chore").assertIsNotEnabled()
        compose.onNodeWithText("New room").assertIsNotEnabled()
    }

    private fun startInHome(): String {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.clock.setTo(today)
        launchIntoChoreMaker()
        return sarah
    }

    private fun launchIntoChoreMaker() {
        app.launch()
        compose.openChoreMaker()
        compose.waitFor(hasText("New chore"))
    }

    /** Creates a chore through the form. One-time chores aren't listed, so pass [listed] false for them. */
    private fun createChore(name: String, listed: Boolean = true, settings: () -> Unit) {
        compose.onNodeWithText("New chore").performClick()
        compose.onNodeWithTag(CHORE_NAME_FIELD_TAG).performTextReplacement(name)
        settings()
        save()
        if (listed) compose.findChoreInMaker(name)
    }

    private fun openChore(name: String) {
        compose.findChoreInMaker(name).performClick()
        compose.waitFor(hasTestTag(EDIT_CHORE_TAG))
    }

    private fun editChore(name: String) {
        openChore(name)
        compose.onNodeWithTag(EDIT_CHORE_TAG).performClick()
        compose.waitFor(hasText("Edit chore"))
    }

    private fun save() {
        compose.onNodeWithTag(SAVE_CHORE_TAG).performScrollTo().press()
        compose.waitForGone(hasTestTag(SAVE_CHORE_TAG))
    }

    private fun expectRow(name: String, details: String) {
        compose.findChoreInMaker(name)
        compose.waitForInList(hasTestTag(choreRowTag(name)) and hasText(details))
    }

    private fun seedChore(
        id: String,
        name: String,
        roomId: String? = null,
        schedule: Map<String, Any> = mapOf("type" to "everyXDays", "intervalDays" to 7),
        active: Boolean = true,
    ) {
        app.seed.document(
            "households/home/chores/$id",
            mapOf(
                "name" to name,
                "roomId" to roomId,
                "assignedTo" to null,
                "schedule" to schedule,
                "dueDate" to today.toString(),
                "active" to active,
                "vacationRule" to "ask",
            ),
        )
    }

    private fun read(path: String) = read(app.firestore, path)

    private fun read(firestore: FirebaseFirestore, path: String) = await(firestore.document(path).get(Source.SERVER)).also {
        assertNotNull("$path should exist", it.data)
    }
}
