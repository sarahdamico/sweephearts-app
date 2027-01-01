package com.thelaststudioonearth.sweephearts.households

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SERVER_WAIT_MS
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.ui.household.ADD_ADULT_TAG
import com.thelaststudioonearth.sweephearts.ui.household.HOUSEHOLD_NAME_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.household.HOUSEHOLD_TITLE_TAG
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewModel
import com.thelaststudioonearth.sweephearts.ui.household.INVITE_CODE_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.household.INVITE_CODE_TEXT_TAG
import com.thelaststudioonearth.sweephearts.ui.household.INVITE_COUNTDOWN_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import com.thelaststudioonearth.sweephearts.harness.press

@RunWith(AndroidJUnit4::class)
class HouseholdsTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    @Test
    fun startingAHouseholdOpensIt() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.user(sarah, "Sarah")
        app.launch()

        compose.waitFor(hasText("Start a new household"))
        compose.onNodeWithText("Start a new household").performScrollTo().performClick()
        compose.onNodeWithTag(HOUSEHOLD_NAME_FIELD_TAG).performTextReplacement("  Home ")
        compose.onNodeWithText("Start household").performScrollTo().press()

        compose.waitFor(isTab("Chores"))
        val user = read(app.firestore, "users/$sarah")
        val householdId = checkNotNull(user.getString("currentHouseholdId"))
        assertEquals(listOf(householdId), user.get("householdIds"))
        val household = read(app.firestore, "households/$householdId")
        assertEquals("Home", household.getString("name"))
        assertEquals(setOf(sarah), (household.get("members") as Map<*, *>).keys)
    }

    @Test
    fun aHouseholdNeedsAName() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.user(sarah, "Sarah")
        app.launch()

        compose.waitFor(hasText("Start a new household"))
        compose.onNodeWithText("Start a new household").performScrollTo().performClick()
        compose.onNodeWithText("Start household").performScrollTo().performClick()

        compose.onNodeWithText("Enter a name for the household.").assertIsDisplayed()
    }

    @Test
    fun addToHouseholdShowsACodeAndCountdownBackedByAnInvite() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.launch()
        openHouseholdPage()

        compose.onNodeWithText("Add to household").performScrollTo().performClick()
        compose.onNodeWithTag(ADD_ADULT_TAG).performClick()

        compose.waitFor(hasTestTag(INVITE_CODE_TEXT_TAG))
        val shownCode = textOf(INVITE_CODE_TEXT_TAG)
        assertTrue(shownCode, Regex("[2-9A-HJKMNP-Z]{3}-[2-9A-HJKMNP-Z]{3}").matches(shownCode))
        assertEquals("Expires in 10:00", textOf(INVITE_COUNTDOWN_TAG))
        val invite = read(app.firestore, "invites/${shownCode.replace("-", "")}")
        assertEquals("home", invite.getString("householdId"))
        assertEquals("parent", invite.getString("role"))
        assertEquals(sarah, invite.getString("createdBy"))
        assertEquals(app.clock.instant() + Duration.ofMinutes(10), invite.getTimestamp("expiresAt")?.toDate()?.toInstant())
    }

    @Test
    fun joiningWithATypedCodeAddsYouToTheHousehold() {
        val mike = app.otherMember(TestUser.MIKE)
        app.seed.household("cabin", "Cabin", mapOf(mike.uid to "Mike"))
        app.seed.invite("K7P29X", "cabin", mike.uid, app.clock.instant() + Duration.ofMinutes(5))
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.user(sarah, "Sarah")
        app.launch()

        compose.waitFor(hasText("Join a household"))
        compose.onNodeWithText("Join a household").performScrollTo().performClick()
        compose.onNodeWithTag(INVITE_CODE_FIELD_TAG).performTextReplacement("k7p 29x")
        compose.onNodeWithText("Join").performScrollTo().press()

        compose.waitFor(isTab("Chores"))
        openHouseholdPage()
        compose.waitFor(hasText("Mike"))
        compose.onNodeWithTag(HOUSEHOLD_TITLE_TAG).assertTextEquals("Cabin")
        compose.onNodeWithText("Sarah").assertIsDisplayed()
        assertEquals(listOf("cabin"), read(app.firestore, "users/$sarah").get("householdIds"))
    }

    @Test
    fun anExpiredCodeIsRefused() {
        val mike = app.otherMember(TestUser.MIKE)
        app.seed.household("cabin", "Cabin", mapOf(mike.uid to "Mike"))
        app.seed.invite("K7P29X", "cabin", mike.uid, app.clock.instant() + Duration.ofMinutes(10))
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.user(sarah, "Sarah")
        app.clock.advanceBy(Duration.ofMinutes(11))
        app.launch()

        compose.waitFor(hasText("Join a household"))
        compose.onNodeWithText("Join a household").performScrollTo().performClick()
        compose.onNodeWithTag(INVITE_CODE_FIELD_TAG).performTextReplacement("K7P-29X")
        compose.onNodeWithText("Join").performScrollTo().press()

        compose.waitFor(hasText(HouseholdViewModel.EXPIRED_OR_UNKNOWN))
        compose.onNodeWithTag(INVITE_CODE_FIELD_TAG).assertIsDisplayed()
        assertEquals(emptyList<String>(), read(app.firestore, "users/$sarah").get("householdIds"))
    }

    @Test
    fun anUnknownCodeIsRefused() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.user(sarah, "Sarah")
        app.launch()

        compose.waitFor(hasText("Join a household"))
        compose.onNodeWithText("Join a household").performScrollTo().performClick()
        compose.onNodeWithTag(INVITE_CODE_FIELD_TAG).performTextReplacement("ZZZ-ZZZ")
        compose.onNodeWithText("Join").performScrollTo().press()

        compose.waitFor(hasText(HouseholdViewModel.EXPIRED_OR_UNKNOWN))
    }

    @Test
    fun joiningAHouseholdYouAreAlreadyInSwitchesToIt() {
        val mike = app.otherMember(TestUser.MIKE)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"), withUserDocuments = false)
        app.seed.household("cabin", "Cabin", mapOf(mike.uid to "Mike", sarah to "Sarah"), withUserDocuments = false)
        app.seed.user(sarah, "Sarah", householdIds = listOf("home", "cabin"), currentHouseholdId = "home")
        app.seed.invite("K7P29X", "cabin", mike.uid, app.clock.instant() + Duration.ofMinutes(5))
        app.launch()
        openHouseholdPage()

        compose.onNodeWithText("Join household").performScrollTo().performClick()
        compose.onNodeWithTag(INVITE_CODE_FIELD_TAG).performTextReplacement("K7P29X")
        // Submit with the keyboard's Go key, the way people usually finish typing a code.
        compose.onNodeWithTag(INVITE_CODE_FIELD_TAG).performImeAction()

        compose.waitFor(hasText("Members"))
        compose.waitFor(hasText("Mike"))
        val user = read(app.firestore, "users/$sarah")
        assertEquals("cabin", user.getString("currentHouseholdId"))
        assertEquals(listOf("home", "cabin"), user.get("householdIds"))
    }

    @Test
    fun switchingHouseholdsIsRememberedAcrossLaunches() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"), withUserDocuments = false)
        app.seed.household("cabin", "Cabin", mapOf(sarah to "Sarah"), withUserDocuments = false)
        app.seed.user(sarah, "Sarah", householdIds = listOf("home", "cabin"), currentHouseholdId = "home")
        val firstLaunch = app.launch()
        openHouseholdPage()

        compose.onNodeWithText("Cabin").performScrollTo().performClick()

        compose.waitFor(hasText("Home"))
        assertEquals("cabin", read(app.firestore, "users/$sarah").getString("currentHouseholdId"))
        firstLaunch.close()
        app.launch()
        openHouseholdPage()
        compose.waitFor(hasText("Home"))
        compose.onNodeWithTag(HOUSEHOLD_TITLE_TAG).assertTextEquals("Cabin")
        // The other household is offered as the one to switch to, so Home is the button now.
        compose.onNodeWithText("Switch household").assertIsDisplayed()
    }

    @Test
    fun anyMemberCanRenameTheHouseholdForEveryone() {
        val mike = app.otherMember(TestUser.MIKE)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", mike.uid to "Mike"))
        app.launch()
        openHouseholdPage()

        compose.onNodeWithText("Rename").performScrollTo().performClick()
        compose.onNodeWithTag(HOUSEHOLD_NAME_FIELD_TAG).performTextReplacement("The Smiths")
        compose.onNodeWithText("Save").press()

        compose.waitFor(hasText("The Smiths"))
        assertEquals("The Smiths", read(mike.firestore, "households/home").getString("name"))
    }

    @Test
    fun leavingWhileOthersRemainMovesYouOnAndUnassignsYourChores() {
        val mike = app.otherMember(TestUser.MIKE)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", mike.uid to "Mike"), withUserDocuments = false)
        app.seed.household("cabin", "Cabin", mapOf(sarah to "Sarah"), withUserDocuments = false)
        app.seed.user(sarah, "Sarah", householdIds = listOf("home", "cabin"), currentHouseholdId = "home")
        app.seed.chore("home", "dishes", "Dishes", assignedTo = sarah)
        app.launch()
        openHouseholdPage()

        compose.onNodeWithText("Leave household").performScrollTo().performClick()
        compose.onNodeWithText("You'll need a new invite to come back.").assertIsDisplayed()
        compose.onNodeWithText("Leave").performClick()

        compose.waitForGone(hasText("Members"))
        val user = read(app.firestore, "users/$sarah")
        assertEquals("cabin", user.getString("currentHouseholdId"))
        assertEquals(listOf("cabin"), user.get("householdIds"))
        val home = read(mike.firestore, "households/home")
        assertEquals(setOf(mike.uid), (home.get("members") as Map<*, *>).keys)
        assertNull(read(mike.firestore, "households/home/chores/dishes").getString("assignedTo"))
    }

    @Test
    fun leavingYourOnlyHouseholdReturnsToStartOrJoin() {
        val mike = app.otherMember(TestUser.MIKE)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", mike.uid to "Mike"))
        app.launch()
        openHouseholdPage()

        compose.onNodeWithText("Leave household").performScrollTo().performClick()
        compose.onNodeWithText("Leave").performClick()

        compose.waitFor(hasText("Set up your household"))
        assertTrue(app.seed.documentExists("households/home"))
    }

    @Test
    fun theLastMemberLeavingDeletesTheHouseholdAndEverythingInIt() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.seed.chore("home", "dishes", "Dishes")
        app.seed.document("households/home/chores/dishes/history/entry1", mapOf("type" to "completed"))
        app.seed.document("households/home/rooms/kitchen", mapOf("name" to "Kitchen"))
        app.seed.document("households/home/shoppingTrips/trip1", mapOf("boughtOn" to "2027-03-06", "totalCents" to 1_000))
        app.launch()
        openHouseholdPage()

        compose.onNodeWithText("Leave household").performScrollTo().performClick()
        compose.onNodeWithText("You're the last member, so leaving deletes Home and all of its chores and lists.").assertIsDisplayed()
        compose.onNodeWithText("Leave and delete").performClick()

        compose.waitFor(hasText("Set up your household"))
        for (path in listOf("households/home", "households/home/chores/dishes", "households/home/chores/dishes/history/entry1", "households/home/rooms/kitchen", "households/home/shoppingTrips/trip1")) {
            assertFalse("$path should be deleted", app.seed.documentExists(path))
        }
        assertEquals(emptyList<String>(), read(app.firestore, "users/$sarah").get("householdIds"))
    }

    @Test
    fun theMemberListUpdatesLiveWhenSomeoneJoins() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.seed.invite("K7P29X", "home", sarah, app.clock.instant() + Duration.ofMinutes(5))
        app.launch()
        openHouseholdPage()
        compose.onNodeWithText("Mike").assertDoesNotExist()

        val mike = app.otherMember(TestUser.MIKE)
        await(
            mike.firestore.document("households/home").update(
                FieldPath.of("members", mike.uid),
                mapOf("name" to "Mike", "inviteCode" to "K7P29X"),
            ),
        )

        compose.waitFor(hasText("Mike"))
    }

    @Test
    fun theConnectionTestReportsSuccess() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.launch()
        openHouseholdPage()

        compose.onNodeWithText("Test connection").performScrollTo().performClick()

        compose.waitFor(hasText("Connected. Saved and read back in", substring = true))
        assertTrue(app.seed.documentExists("households/home/connectionTests/$sarah"))
    }

    @Test
    fun theHouseholdPageOffersNothingToTapWhileOffline() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.launch()
        compose.waitFor(isTab("Settings"))
        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("Open household"))

        // The shell has already loaded the household, so the page shows it, but nothing on it can
        // reach the server.
        app.goOffline()
        compose.onNodeWithText("Open household").performClick()
        compose.waitFor(hasText("Members"))
        compose.onNodeWithText("Leave household").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Rename").assertIsNotEnabled()

        app.goOnline()
        compose.waitUntil(SERVER_WAIT_MS) {
            compose.onAllNodes(hasText("Leave household") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun openHouseholdPage() {
        compose.waitFor(isTab("Settings"))
        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("Open household"))
        compose.onNodeWithText("Open household").performClick()
        compose.waitFor(hasText("Members"))
    }

    private fun textOf(tag: String): String =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)?.joinToString("").orEmpty()

    // Waits for this client's own writes to reach the server first. The screen updates as soon as a
    // write is applied on the phone, so without this a check can race the commit.
    private fun read(firestore: FirebaseFirestore, path: String): DocumentSnapshot {
        await(firestore.waitForPendingWrites())
        return await(firestore.document(path).get(Source.SERVER))
    }
}
