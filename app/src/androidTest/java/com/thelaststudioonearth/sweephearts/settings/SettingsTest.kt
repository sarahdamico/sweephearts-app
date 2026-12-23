package com.thelaststudioonearth.sweephearts.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.BuildConfig
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.ui.settings.ABOUT_TAG
import com.thelaststudioonearth.sweephearts.ui.settings.APP_VERSION_TAG
import com.thelaststudioonearth.sweephearts.ui.settings.CHANGE_NAME_TAG
import com.thelaststudioonearth.sweephearts.ui.settings.SETTINGS_NAME_FIELD_TAG
import org.junit.Assert.assertEquals
import com.thelaststudioonearth.sweephearts.ui.settings.openCleanSweepTag
import java.time.LocalDate
import androidx.compose.ui.test.hasTestTag
import com.thelaststudioonearth.sweephearts.ui.settings.STUDIO_LOGO_TAG
import androidx.compose.ui.test.hasContentDescription
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.thelaststudioonearth.sweephearts.harness.press

@RunWith(AndroidJUnit4::class)
class SettingsTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    @Test
    fun itemsAreInSpecOrderAndTheOldOnesAreGone() {
        signInToHome()
        openSettings()

        // Measured without scrolling, so every position comes from the same scroll offset. The page
        // is a plain scrolling column, so items below the fold are laid out too. Their bounds are
        // clipped to the screen, so this reads the unclipped position instead.
        val tops = listOf("Your name", "Household", "Current household", "Chore Maker", "Vacations", "Account", "Sign out", "Delete account").map {
            compose.onNodeWithText(it).fetchSemanticsNode().positionInRoot.y
        }
        assertEquals(tops.sorted(), tops)
        compose.onNodeWithText("Sarah").assertIsDisplayed()
        // Once in the household switcher above the tabs, once as Settings' household.
        assertEquals(2, compose.onAllNodesWithText("Home").fetchSemanticsNodes().size)
        // The version isn't advertised on the page; it's in About, with the studio's logo.
        compose.onNodeWithTag(APP_VERSION_TAG).assertDoesNotExist()
        compose.onNodeWithTag(ABOUT_TAG).performScrollTo().performClick()
        // The version name alone, without the build number.
        compose.onNodeWithTag(APP_VERSION_TAG).assertTextEquals("Version ${BuildConfig.VERSION_NAME}")
        // The logo carries the studio's name, so there's no separate "Made by" line.
        compose.onNodeWithText("Made by", substring = true).assertDoesNotExist()
        compose.onNode(hasTestTag(STUDIO_LOGO_TAG) and hasContentDescription("thelaststudioonearth logo")).assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        for (gone in listOf("Completed Chores", "Store Management", "Make Rooms", "Make Stores", "Pair Code", "Test Firebase Connection")) {
            compose.onNodeWithText(gone, substring = true).assertDoesNotExist()
        }
    }

    @Test
    fun changingYourNameUpdatesItInEveryHousehold() {
        val mike = app.otherMember(TestUser.MIKE)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", mike.uid to "Mike"), withUserDocuments = false)
        app.seed.household("cabin", "Cabin", mapOf(sarah to "Sarah"), withUserDocuments = false)
        app.seed.user(sarah, "Sarah", householdIds = listOf("home", "cabin"), currentHouseholdId = "home")
        app.launch()
        openSettings()

        compose.onNodeWithTag(CHANGE_NAME_TAG).performClick()
        compose.onNodeWithTag(SETTINGS_NAME_FIELD_TAG).performTextReplacement("  Sare ")
        compose.onNodeWithText("Save").press()

        compose.waitFor(hasText("Sare"))
        await(app.firestore.waitForPendingWrites())
        assertEquals("Sare", await(app.firestore.document("users/$sarah").get(Source.SERVER)).getString("name"))
        for (household in listOf("home", "cabin")) {
            val members = await(app.firestore.document("households/$household").get(Source.SERVER)).get("members") as Map<*, *>
            assertEquals("Sare", (members[sarah] as Map<*, *>)["name"])
        }
        val homeAsMike = await(mike.firestore.document("households/home").get(Source.SERVER)).get("members") as Map<*, *>
        assertEquals("Sare", (homeAsMike[sarah] as Map<*, *>)["name"])
    }

    @Test
    fun anEmptyNameIsRejected() {
        signInToHome()
        openSettings()

        compose.onNodeWithTag(CHANGE_NAME_TAG).performClick()
        compose.onNodeWithTag(SETTINGS_NAME_FIELD_TAG).performTextReplacement(" ")
        compose.onNodeWithText("Save").press()

        compose.onNodeWithText("Enter your name.").assertIsDisplayed()
    }

    @Test
    fun onAnOrdinaryDayTheCleanSweepOffersThisYearSoFar() {
        // August: last year's history has expired and Christmas Eve is months away.
        app.clock.setTo(LocalDate.of(2027, 8, 10))
        signInToHome()
        openSettings()

        compose.onNode(hasTestTag(openCleanSweepTag(2027)) and hasText("2027 so far")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(openCleanSweepTag(2026)).assertDoesNotExist()
    }

    private fun signInToHome() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.launch()
    }

    private fun openSettings() {
        compose.waitFor(isTab("Settings"))
        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("Your name"))
    }
}
