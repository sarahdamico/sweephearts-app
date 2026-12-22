package com.thelaststudioonearth.sweephearts.kids

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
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
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.KID_SETTINGS_TAG
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.ui.CENTER_TAB_TAG
import com.thelaststudioonearth.sweephearts.ui.centerMenuItemTag
import com.thelaststudioonearth.sweephearts.ui.kids.CONFIRM_ADJUST_TAG
import com.thelaststudioonearth.sweephearts.ui.kids.NEW_BALANCE_TAG
import com.thelaststudioonearth.sweephearts.ui.kids.WALLET_AMOUNT_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.kids.WALLET_BALANCE_TAG
import com.thelaststudioonearth.sweephearts.ui.kids.addMoneyTag
import com.thelaststudioonearth.sweephearts.ui.kids.kidWalletTag
import com.thelaststudioonearth.sweephearts.ui.kids.subtractMoneyTag
import com.thelaststudioonearth.sweephearts.ui.settings.CONFIRM_LEAVE_HOUSEHOLD_TAG
import com.thelaststudioonearth.sweephearts.ui.settings.LEAVE_HOUSEHOLD_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class KidWalletsTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    @Test
    fun aParentAddsAndSubtractsSeeingTheNewBalanceAsTheyType() {
        val alex = app.otherMember(TestUser.ALEX)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", alex.uid to "Alex"), kids = listOf(alex.uid))
        app.seed.document("households/home/wallets/${alex.uid}", mapOf("balanceCents" to 500))
        app.launch()
        openWallets()

        compose.waitFor(hasTestTag(kidWalletTag("Alex")) and hasAnyDescendant(hasText("Alex: $5.00")))
        compose.onNodeWithTag(addMoneyTag("Alex")).performClick()
        compose.onNodeWithTag(WALLET_AMOUNT_FIELD_TAG).performTextReplacement("2.50")
        compose.onNodeWithTag(NEW_BALANCE_TAG).assertTextEquals("New balance: $7.50")
        compose.onNodeWithTag(CONFIRM_ADJUST_TAG).performClick()
        compose.waitFor(hasTestTag(kidWalletTag("Alex")) and hasAnyDescendant(hasText("Alex: $7.50")))

        compose.onNodeWithTag(subtractMoneyTag("Alex")).performClick()
        compose.onNodeWithTag(WALLET_AMOUNT_FIELD_TAG).performTextReplacement("10")
        compose.onNodeWithTag(NEW_BALANCE_TAG).assertTextEquals("That's more than Alex has.")
        compose.onNodeWithTag(CONFIRM_ADJUST_TAG).assertIsNotEnabled()
        compose.onNodeWithTag(WALLET_AMOUNT_FIELD_TAG).performTextReplacement("7.50")
        compose.onNodeWithTag(NEW_BALANCE_TAG).assertTextEquals("New balance: $0.00")
        compose.onNodeWithTag(CONFIRM_ADJUST_TAG).performClick()
        compose.waitFor(hasTestTag(kidWalletTag("Alex")) and hasAnyDescendant(hasText("Alex: $0.00")))

        await(app.firestore.waitForPendingWrites())
        assertEquals(0L, await(app.firestore.document("households/home/wallets/${alex.uid}").get(Source.SERVER)).getLong("balanceCents"))
        val entries = await(app.firestore.collection("households/home/wallets/${alex.uid}/entries").get(Source.SERVER)).documents
        assertEquals(setOf("added" to 250L, "subtracted" to -750L), entries.map { it.getString("type") to it.getLong("deltaCents") }.toSet())
    }

    @Test
    fun aKidSeesTheirBalanceAndWhatChangedIt() {
        val sarah = app.otherMember(TestUser.SARAH)
        val alex = app.signInAs(TestUser.ALEX)
        app.seed.household("home", "Home", mapOf(sarah.uid to "Sarah", alex to "Alex"), kids = listOf(alex))
        app.seed.document("households/home/wallets/$alex", mapOf("balanceCents" to 650))
        app.seed.document(
            "households/home/wallets/$alex/entries/first",
            mapOf("type" to "added", "deltaCents" to 500, "balanceAfterCents" to 500, "byName" to "Sarah", "at" to Instant.parse("2027-03-01T12:00:00Z")),
        )
        app.seed.document(
            "households/home/wallets/$alex/entries/second",
            mapOf("type" to "approved", "deltaCents" to 150, "balanceAfterCents" to 650, "choreName" to "Feed the cat", "byName" to "Sarah", "at" to Instant.parse("2027-03-02T12:00:00Z")),
        )
        app.launch()

        compose.waitFor(isTab("Wallet"))
        compose.onTab("Wallet").performClick()
        compose.waitFor(hasTestTag(WALLET_BALANCE_TAG) and hasText("$6.50"))
        compose.onNodeWithTag("walletEntry:second").assertTextContains("Feed the cat", substring = true)
        compose.onNodeWithTag("walletEntry:second").assertTextContains("+$1.50", substring = true)
        compose.onNodeWithTag("walletEntry:first").assertTextContains("Added by Sarah", substring = true)
    }

    @Test
    fun leavingTakesTheKidsWalletWithThem() {
        val sarah = app.otherMember(TestUser.SARAH)
        val alex = app.signInAs(TestUser.ALEX)
        app.seed.household("home", "Home", mapOf(sarah.uid to "Sarah", alex to "Alex"), kids = listOf(alex))
        app.seed.document("households/home/wallets/$alex", mapOf("balanceCents" to 650))
        app.seed.document("households/home/wallets/$alex/entries/first", mapOf("type" to "added", "deltaCents" to 650))
        app.launch()
        compose.waitFor(isTab("To do"))

        compose.onNodeWithTag(KID_SETTINGS_TAG).performClick()
        compose.onNodeWithTag(LEAVE_HOUSEHOLD_TAG).performScrollTo().performClick()
        compose.onNodeWithTag(CONFIRM_LEAVE_HOUSEHOLD_TAG).performClick()

        compose.waitFor(hasText("Join a household"))
        assertFalse(app.seed.documentExists("households/home/wallets/$alex"))
        assertFalse(app.seed.documentExists("households/home/wallets/$alex/entries/first"))
    }

    private fun openWallets() {
        compose.waitFor(hasTestTag(CENTER_TAB_TAG))
        compose.onNodeWithTag(CENTER_TAB_TAG).performClick()
        compose.onNodeWithTag(centerMenuItemTag("Wallets")).performClick()
    }
}
