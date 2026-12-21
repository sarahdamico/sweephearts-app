package com.thelaststudioonearth.sweephearts.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.ui.settings.CONFIRM_DELETE_ACCOUNT_TAG
import com.thelaststudioonearth.sweephearts.ui.settings.CONFIRM_SIGN_OUT_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration

@RunWith(AndroidJUnit4::class)
class AccountTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    @Test
    fun signingOutReturnsToSignInAndStaysSignedOut() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        val firstLaunch = app.launch()
        openSettings()

        compose.onNodeWithText("Sign out").performScrollTo().performClick()
        compose.onNodeWithText("You can sign back in with the same Google account any time.").assertIsDisplayed()
        compose.onNodeWithTag(CONFIRM_SIGN_OUT_TAG).performClick()

        compose.waitFor(hasText("Sign in with Google"))
        assertNull(app.auth.currentUser)
        assertEquals(1, app.signInProvider.clearedCredentialsCount)
        firstLaunch.close()
        app.launch()
        compose.waitFor(hasText("Sign in with Google"))
    }

    @Test
    fun deletingTheAccountAsTheOnlyMemberDeletesTheirHouseholdToo() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.seed.chore("home", "dishes", "Dishes")
        app.launch()

        deleteAccountThroughSettings()

        compose.waitFor(hasText("Sign in with Google"))
        assertNull(app.auth.currentUser)
        for (path in listOf("users/$sarah", "households/home", "households/home/chores/dishes")) {
            assertFalse("$path should be deleted", app.seed.documentExists(path))
        }
        // The account itself is gone, so the same Google account comes back as a new user.
        assertNotEquals(sarah, app.signInAs(TestUser.SARAH))
    }

    @Test
    fun deletingTheAccountLeavesSharedHouseholdsToTheOtherMembers() {
        val mike = app.otherMember(TestUser.MIKE)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", mike.uid to "Mike"))
        app.launch()

        deleteAccountThroughSettings()

        compose.waitFor(hasText("Sign in with Google"))
        val home = await(mike.firestore.document("households/home").get(Source.SERVER))
        assertEquals(setOf(mike.uid), (home.get("members") as Map<*, *>).keys)
        assertFalse(app.seed.documentExists("users/$sarah"))
    }

    @Test
    fun signingInAgainAfterDeletingStartsFresh() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.launch()
        deleteAccountThroughSettings()
        compose.waitFor(hasText("Sign in with Google"))

        compose.onNodeWithText("Sign in with Google").performClick()

        compose.waitFor(hasText("What should we call you?"))
    }

    @Test
    fun aStaleSessionSignsInAgainBeforeAnythingIsDeleted() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.launch()
        app.clock.advanceBy(Duration.ofMinutes(10))

        deleteAccountThroughSettings()

        compose.waitFor(hasText("Sign in with Google"))
        assertEquals(1, app.signInProvider.signInCount)
        assertFalse(app.seed.documentExists("households/home"))
    }

    private fun openSettings() {
        compose.waitFor(isTab("Settings"))
        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("Account"))
    }

    private fun deleteAccountThroughSettings() {
        openSettings()
        compose.onNodeWithText("Delete account").performScrollTo().performClick()
        compose.waitFor(hasText("Delete your account?"))
        compose.onNodeWithTag(CONFIRM_DELETE_ACCOUNT_TAG).performClick()
    }
}
