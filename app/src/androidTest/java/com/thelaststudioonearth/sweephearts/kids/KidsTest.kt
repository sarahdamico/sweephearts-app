package com.thelaststudioonearth.sweephearts.kids

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.KID_SETTINGS_TAG
import com.thelaststudioonearth.sweephearts.data.household.HouseholdRepository
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.ui.CENTER_TAB_TAG
import com.thelaststudioonearth.sweephearts.ui.household.ADD_KID_TAG
import com.thelaststudioonearth.sweephearts.ui.household.INVITE_CODE_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.household.INVITE_CODE_TEXT_TAG
import com.thelaststudioonearth.sweephearts.ui.household.memberRowTag
import com.thelaststudioonearth.sweephearts.ui.kids.KID_MESSAGES_TAG
import com.thelaststudioonearth.sweephearts.ui.kids.KID_TO_DO_TAG
import com.thelaststudioonearth.sweephearts.ui.kids.KID_WALLET_TAG
import com.thelaststudioonearth.sweephearts.ui.settings.CONFIRM_LEAVE_HOUSEHOLD_TAG
import com.thelaststudioonearth.sweephearts.ui.settings.LEAVE_HOUSEHOLD_TAG
import com.thelaststudioonearth.sweephearts.ui.settings.OPEN_CHORE_MAKER_TAG
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import com.thelaststudioonearth.sweephearts.harness.press

@RunWith(AndroidJUnit4::class)
class KidsTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    @Test
    fun aParentCanInviteAKid() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.launch()
        compose.waitFor(isTab("Settings"))
        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("Open household"))
        compose.onNodeWithText("Open household").performClick()
        compose.waitFor(hasText("Members"))

        compose.onNodeWithText("Add to household").performScrollTo().performClick()
        compose.onNodeWithTag(ADD_KID_TAG).performClick()

        compose.waitFor(hasTestTag(INVITE_CODE_TEXT_TAG))
        compose.onNodeWithText("Add a kid").assertIsDisplayed()
        val code = compose.onNodeWithTag(INVITE_CODE_TEXT_TAG).fetchSemanticsNode()
            .config[SemanticsProperties.Text].joinToString("").replace("-", "")
        assertEquals("kid", read(app.firestore, "invites/$code").getString("role"))
    }

    @Test
    fun joiningWithAKidInviteOpensTheKidsApp() {
        val sarah = app.otherMember(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah.uid to "Sarah"))
        app.seed.invite("K7P29X", "home", sarah.uid, app.clock.instant() + Duration.ofMinutes(5), role = "kid")
        val alex = app.signInAs(TestUser.ALEX)
        app.seed.user(alex, "Alex")
        app.launch()

        compose.waitFor(hasText("Join a household"))
        compose.onNodeWithText("Join a household").performScrollTo().performClick()
        compose.onNodeWithTag(INVITE_CODE_FIELD_TAG).performTextReplacement("K7P29X")
        compose.onNodeWithText("Join").performScrollTo().press()

        compose.waitFor(isTab("To do"))
        compose.onNodeWithTag(KID_TO_DO_TAG).assertIsDisplayed()
        compose.onNode(isTab("Chores")).assertDoesNotExist()
        compose.onNode(isTab("Shopping")).assertDoesNotExist()
        compose.onNode(isTab("History")).assertDoesNotExist()
        compose.onNodeWithTag(CENTER_TAB_TAG).performClick()
        compose.waitFor(hasTestTag(KID_MESSAGES_TAG))
        compose.onTab("Wallet").performClick()
        compose.waitFor(hasTestTag(KID_WALLET_TAG))
        assertEquals(listOf(alex), read(app.firestore, "households/home").get("kids"))
    }

    @Test
    fun theHouseholdPageMarksKids() {
        val alex = app.otherMember(TestUser.ALEX)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", alex.uid to "Alex"), kids = listOf(alex.uid))
        app.launch()
        compose.waitFor(isTab("Settings"))
        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("Open household"))
        compose.onNodeWithText("Open household").performClick()

        compose.waitFor(hasTestTag(memberRowTag("Alex")) and hasText("Alex (kid)"))
        compose.waitFor(hasTestTag(memberRowTag("Sarah")) and hasText("Sarah"))
    }

    @Test
    fun aKidCanLeaveFromSettings() {
        val sarah = app.otherMember(TestUser.SARAH)
        val alex = app.signInAs(TestUser.ALEX)
        app.seed.household("home", "Home", mapOf(sarah.uid to "Sarah", alex to "Alex"), kids = listOf(alex))
        app.launch()
        compose.waitFor(isTab("To do"))

        compose.onNodeWithTag(KID_SETTINGS_TAG).performClick()
        compose.waitFor(hasTestTag(LEAVE_HOUSEHOLD_TAG))
        // Kids don't make chores, so their Settings has no way into the Chore Maker.
        compose.onNodeWithTag(OPEN_CHORE_MAKER_TAG).assertDoesNotExist()
        compose.onNodeWithTag(LEAVE_HOUSEHOLD_TAG).performScrollTo().performClick()
        compose.onNodeWithTag(CONFIRM_LEAVE_HOUSEHOLD_TAG).performClick()

        compose.waitFor(hasText("Join a household"))
        val household = read(sarah.firestore, "households/home")
        assertFalse((household.get("members") as Map<*, *>).containsKey(alex))
        assertEquals(emptyList<String>(), household.get("kids"))
    }

    @Test
    fun whenTheLastParentLeavesTheHouseholdIsDeletedAndTheKidStartsOver() {
        val sarah = app.otherMember(TestUser.SARAH)
        val alex = app.signInAs(TestUser.ALEX)
        app.seed.household("home", "Home", mapOf(sarah.uid to "Sarah", alex to "Alex"), kids = listOf(alex))
        app.launch()
        compose.waitFor(isTab("To do"))

        runBlocking { HouseholdRepository(sarah.firestore, app.clock).leave(sarah.uid, "home", "home", listOf("home")) }

        compose.waitFor(hasText("Join a household"))
        assertFalse(app.seed.documentExists("households/home"))
        assertEquals(emptyList<String>(), read(app.firestore, "users/$alex").get("householdIds"))
    }

    // Waits for this client's own writes to reach the server first, so a check can't race the commit.
    private fun read(firestore: FirebaseFirestore, path: String): DocumentSnapshot {
        await(firestore.waitForPendingWrites())
        return await(firestore.document(path).get(Source.SERVER))
    }
}
