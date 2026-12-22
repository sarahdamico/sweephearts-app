package com.thelaststudioonearth.sweephearts.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.ui.onboarding.NAME_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.onboarding.SIGN_IN_ICON_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import com.thelaststudioonearth.sweephearts.harness.press
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class SignInAndNameTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    @Test
    fun newUserSignsInConfirmsTheirGoogleNameAndIsAskedToSetUpAHousehold() {
        app.launch()

        compose.onNodeWithText("Sign in with Google").performClick()
        compose.waitFor(hasTestTag(NAME_FIELD_TAG))
        compose.onNodeWithTag(NAME_FIELD_TAG).assertTextContains("Sarah")
        compose.onNodeWithText("Save").performScrollTo().performClick()

        compose.waitFor(hasText("Set up your household"))
        val profile = await(app.firestore.document("users/${currentUid()}").get(Source.SERVER))
        assertEquals("Sarah", profile.getString("name"))
        assertEquals(emptyList<String>(), profile.get("householdIds"))
        assertNull(profile.getString("currentHouseholdId"))
        assertNotNull(profile.getTimestamp("createdAt"))
    }

    @Test
    fun anEditedNameIsSavedWithoutSurroundingSpaces() {
        app.launch()

        compose.onNodeWithText("Sign in with Google").performClick()
        compose.waitFor(hasTestTag(NAME_FIELD_TAG))
        compose.onNodeWithTag(NAME_FIELD_TAG).performTextReplacement("  Sare  ")
        compose.onNodeWithText("Save").performScrollTo().performClick()

        compose.waitFor(hasText("Set up your household"))
        val profile = await(app.firestore.document("users/${currentUid()}").get(Source.SERVER))
        assertEquals("Sare", profile.getString("name"))
    }

    @Test
    fun anEmptyNameIsRejected() {
        app.launch()
        compose.onNodeWithText("Sign in with Google").performClick()
        compose.waitFor(hasTestTag(NAME_FIELD_TAG))

        compose.onNodeWithTag(NAME_FIELD_TAG).performTextReplacement("   ")
        compose.onNodeWithText("Save").performScrollTo().press()

        // The keyboard is still sliding in and moving the form, so the error is scrolled to first.
        compose.waitFor(hasText("Enter your name."))
        compose.onNodeWithText("Enter your name.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("What should we call you?").assertIsDisplayed()
        assertProfileNotCreated()
    }

    @Test
    fun aNameOverFortyCharactersIsRejected() {
        app.launch()
        compose.onNodeWithText("Sign in with Google").performClick()
        compose.waitFor(hasTestTag(NAME_FIELD_TAG))

        compose.onNodeWithTag(NAME_FIELD_TAG).performTextReplacement("a".repeat(41))
        compose.onNodeWithText("Save").performScrollTo().press()

        compose.waitFor(hasText("Use 40 characters or fewer."))
        compose.onNodeWithText("Use 40 characters or fewer.").performScrollTo().assertIsDisplayed()
        assertProfileNotCreated()
    }

    @Test
    fun aReturningUserWithANameSkipsSignInAndTheNameStep() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))

        app.launch()

        compose.waitFor(isTab("Chores"))
        compose.onTab("Chores").assertIsDisplayed()
        compose.onNodeWithText("Sign in with Google").assertDoesNotExist()
        compose.onNodeWithText("What should we call you?").assertDoesNotExist()
    }

    @Test
    fun aSignedInUserWithoutAProfileGoesStraightToTheNameStep() {
        app.signInAs(TestUser.SARAH)

        app.launch()

        compose.waitFor(hasText("What should we call you?"))
        compose.onNodeWithTag(NAME_FIELD_TAG).assertTextContains("Sarah")
    }

    @Test
    fun signInShowsTheIconAndNameWithoutABlurb() {
        app.launch()

        compose.waitFor(hasText("Sign in with Google"))
        compose.onNodeWithTag(SIGN_IN_ICON_TAG).assertIsDisplayed()
        compose.onNodeWithText("SweepHearts").assertIsDisplayed()
        compose.onNodeWithText("Chores and shopping lists", substring = true).assertDoesNotExist()
    }

    @Test
    fun aFailedSignInShowsAnErrorAndStaysOnSignIn() {
        app.signInProvider.nextFailure = IOException("No network")
        app.launch()

        compose.onNodeWithText("Sign in with Google").performClick()

        compose.waitFor(hasText("Couldn't sign in. Check your connection and try again."))
        compose.onNodeWithText("Couldn't sign in. Check your connection and try again.").assertIsDisplayed()
        compose.onNodeWithText("Sign in with Google").assertIsDisplayed()
        assertNull(app.auth.currentUser)
    }

    @Test
    fun aCancelledSignInSaysSoAndStaysOnSignIn() {
        app.signInProvider.nextFailure = GetCredentialCancellationException()
        app.launch()

        compose.onNodeWithText("Sign in with Google").performClick()

        compose.waitFor(hasText("Sign-in was cancelled."))
        compose.onNodeWithText("Sign-in was cancelled.").assertIsDisplayed()
        compose.onNodeWithText("Sign in with Google").assertIsDisplayed()
    }

    private fun currentUid(): String = checkNotNull(app.auth.currentUser).uid

    private fun assertProfileNotCreated() {
        assertFalse(app.seed.documentExists("users/${currentUid()}"))
    }
}
