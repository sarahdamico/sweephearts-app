package com.thelaststudioonearth.sweephearts.shell

import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.openChoreMaker
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.HOUSEHOLD_SWITCHER_TAG
import com.thelaststudioonearth.sweephearts.ui.OFFLINE_BANNER_TAG
import com.thelaststudioonearth.sweephearts.ui.onboarding.LOADING_SCREEN_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.choreCardTag
import com.thelaststudioonearth.sweephearts.ui.chores.choreDoneTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.thelaststudioonearth.sweephearts.harness.waitForInList
import com.thelaststudioonearth.sweephearts.ui.shopping.ADD_ITEM_BUTTON_TAG
import com.thelaststudioonearth.sweephearts.ui.household.INVITE_CODE_FIELD_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ShellTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    @Test
    fun theTabsAreInOrderAndChoresOpensFirst() {
        signInToHome()
        app.launch()

        compose.waitFor(isTab("Chores"))
        compose.onTab("Chores").assertIsSelected()
        val lefts = listOf("Chores", "History", "Shopping", "Settings")
            .map { compose.onTab(it).fetchSemanticsNode().boundsInRoot.left }
        assertEquals(lefts.sorted(), lefts)
        // The Chore Maker lives in Settings now.
        compose.onNode(isTab("Chore Maker")).assertDoesNotExist()
        compose.onNode(isTab("Kids")).assertDoesNotExist()
    }

    @Test
    fun aTabKeepsItsPlaceAndTappingItAgainGoesBackToItsFirstPage() {
        signInToHome()
        app.launch()
        compose.openChoreMaker()

        compose.onTab("Chores").performClick()
        compose.waitForGone(hasText("New chore"))
        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("New chore"))

        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("Delete account"))
        compose.waitForGone(hasText("New chore"))
    }

    @Test
    fun withKidsTheKidsTabSitsBetweenChoresAndHistory() {
        val alex = app.otherMember(TestUser.ALEX)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", alex.uid to "Alex"), kids = listOf(alex.uid))
        app.launch()

        compose.waitFor(isTab("Kids"))
        val lefts = listOf("Chores", "Kids", "History", "Shopping", "Settings")
            .map { compose.onTab(it).fetchSemanticsNode().boundsInRoot.left }
        assertEquals(lefts.sorted(), lefts)
    }

    @Test
    fun theTopBarSwitchesHouseholds() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"), withUserDocuments = false)
        app.seed.household("cabin", "Cabin", mapOf(sarah to "Sarah"), withUserDocuments = false)
        app.seed.user(sarah, "Sarah", householdIds = listOf("home", "cabin"), currentHouseholdId = "home")
        app.launch()

        compose.waitFor(hasTestTag(HOUSEHOLD_SWITCHER_TAG) and hasText("Home"))
        compose.onNodeWithTag(HOUSEHOLD_SWITCHER_TAG).performClick()
        compose.onNodeWithText("Cabin").performClick()

        compose.waitFor(hasTestTag(HOUSEHOLD_SWITCHER_TAG) and hasText("Cabin"))
        await(app.firestore.waitForPendingWrites())
        val user = await(app.firestore.document("users/$sarah").get(Source.SERVER))
        assertEquals("cabin", user.getString("currentHouseholdId"))
    }

    @Test
    fun launchingOfflineShowsCantConnectUntilTheConnectionReturns() {
        signInToHome()
        app.goOffline()

        app.launch()

        compose.waitFor(hasText("Can't connect to SweepHearts"), timeoutMillis = OFFLINE_DETECTION_MS)
        app.goOnline()
        // The app usually notices the server is back on its own; Retry covers the times it doesn't.
        compose.onAllNodes(hasText("Retry")).fetchSemanticsNodes().firstOrNull()?.let {
            runCatching { compose.onNodeWithText("Retry").performClick() }
        }
        compose.waitFor(isTab("Chores"))
    }

    @Test
    fun launchingWithACachedProfileKeepsLoadingUntilTheFirstAttemptFails() {
        signInToHome()
        app.launch().also { compose.waitFor(isTab("Chores")) }.close()
        app.goOffline()

        app.launch()

        // The profile comes back from the cache at once, which must not count as being offline.
        compose.waitFor(hasTestTag(LOADING_SCREEN_TAG))
        val stillLoadingUntil = SystemClock.uptimeMillis() + STILL_LOADING_MS
        while (SystemClock.uptimeMillis() < stillLoadingUntil) {
            compose.onNodeWithText(CANT_CONNECT).assertDoesNotExist()
            compose.onNodeWithTag(LOADING_SCREEN_TAG).assertIsDisplayed()
            Thread.sleep(POLL_MS)
        }
        compose.waitFor(hasText(CANT_CONNECT), timeoutMillis = OFFLINE_DETECTION_MS)
        compose.onNodeWithTag(LOADING_SCREEN_TAG).assertDoesNotExist()
    }

    @Test
    fun losingTheConnectionShowsTheBannerAndBlocksChangesUntilItReturns() {
        signInToHome()
        app.seed.document(
            "households/home/chores/dishes",
            mapOf(
                "name" to "Dishes", "roomId" to null, "assignedTo" to null, "schedule" to mapOf("type" to "once"),
                "dueDate" to LocalDate.now(app.clock).toString(), "active" to true, "vacationRule" to "ask",
            ),
        )
        app.launch()
        compose.waitFor(isTab("Settings"))
        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("Delete account"))

        app.goOffline()

        compose.waitFor(hasTestTag(OFFLINE_BANNER_TAG), timeoutMillis = OFFLINE_DETECTION_MS)
        compose.onNodeWithText("Not connected. Changes are paused.").assertIsDisplayed()
        compose.onNodeWithText("Delete account").performScrollTo().assertIsNotEnabled()
        compose.onTab("Chores").performClick()
        compose.waitForInList(hasTestTag(choreCardTag("Dishes"))).performTouchInput { swipeLeft() }
        compose.onNodeWithTag(choreDoneTag("Dishes")).assertDoesNotExist()
        compose.openChoreMaker()
        compose.waitFor(hasText("New chore"))
        compose.onNodeWithText("New chore").assertIsNotEnabled()
        compose.onTab("Shopping").performClick()
        compose.waitFor(hasTestTag(ADD_ITEM_BUTTON_TAG))
        compose.onNodeWithTag(ADD_ITEM_BUTTON_TAG).assertIsNotEnabled()

        app.goOnline()

        compose.waitForGone(hasTestTag(OFFLINE_BANNER_TAG))
        compose.onNodeWithTag(ADD_ITEM_BUTTON_TAG).assertIsEnabled()
        // Settings opens on the Chore Maker, where it was left; a second tap goes back to Settings.
        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("New chore"))
        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("Delete account"))
        compose.onNodeWithText("Delete account").performScrollTo().performClick()
        compose.waitFor(hasText("Delete your account?"))
    }

    @Test
    fun aWriteTheServerRejectsShowsAMessage() {
        val mike = app.otherMember(TestUser.MIKE)
        app.seed.household("cabin", "Cabin", mapOf(mike.uid to "Mike"))
        // Expired by the server's clock, but the app's clock is set back far enough to think the
        // invite is still valid, so the join reaches the rules and is rejected there.
        app.seed.invite("K7P29X", "cabin", mike.uid, app.clock.instant() - Duration.ofMinutes(1))
        app.clock.advanceBy(Duration.ofMinutes(-30))
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.launch()
        compose.waitFor(isTab("Settings"))
        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("Open household"))
        compose.onNodeWithText("Open household").performClick()
        compose.waitFor(hasText("Members"))
        compose.onNodeWithText("Join household").performScrollTo().performClick()

        compose.onNodeWithTag(INVITE_CODE_FIELD_TAG).performTextReplacement("K7P29X")
        compose.onNodeWithTag(INVITE_CODE_FIELD_TAG).performImeAction()

        compose.waitFor(hasText("Couldn't join the household. Check your connection and try again."))
        assertTrue(app.seed.documentExists("users/$sarah"))
    }

    private fun signInToHome(): String {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        return sarah
    }

    private companion object {
        // The app waits up to 10 seconds for a first answer before calling itself offline.
        const val OFFLINE_DETECTION_MS = 20_000L

        // Well inside the 10 seconds the app waits for a first answer.
        const val STILL_LOADING_MS = 4_000L
        const val POLL_MS = 250L
        const val CANT_CONNECT = "Can't connect to SweepHearts"
    }
}
