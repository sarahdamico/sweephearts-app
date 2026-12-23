package com.thelaststudioonearth.sweephearts.kids

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.markChoreDone
import com.thelaststudioonearth.sweephearts.harness.pickPeople
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.harness.waitForInList
import com.thelaststudioonearth.sweephearts.ui.SOMETHING_NEW
import com.thelaststudioonearth.sweephearts.ui.CENTER_TAB_TAG
import com.thelaststudioonearth.sweephearts.ui.centerMenuItemTag
import com.thelaststudioonearth.sweephearts.ui.chores.choreCardTag
import com.thelaststudioonearth.sweephearts.ui.chores.PEOPLE_FILTER_TAG
import com.thelaststudioonearth.sweephearts.ui.kids.CONFIRM_DECISION_TAG
import com.thelaststudioonearth.sweephearts.ui.kids.DECISION_COMMENT_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.kids.SEND_COMMENT_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.kids.SEND_FOR_REVIEW_TAG
import com.thelaststudioonearth.sweephearts.ui.kids.approveTag
import com.thelaststudioonearth.sweephearts.ui.kids.denyTag
import com.thelaststudioonearth.sweephearts.ui.kids.kidChoreCheckboxTag
import com.thelaststudioonearth.sweephearts.ui.kids.kidChoreTag
import com.thelaststudioonearth.sweephearts.ui.kids.messageTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import com.thelaststudioonearth.sweephearts.harness.press

@RunWith(AndroidJUnit4::class)
class KidReviewsTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    // Chore and submission writes aren't checked against the server clock, so a fixed date is safe.
    private val today = LocalDate.of(2027, 3, 17)

    @Test
    fun aKidSendsAChoreAndItWaitsAsPending() {
        val sarah = app.otherMember(TestUser.SARAH)
        val alex = app.signInAs(TestUser.ALEX)
        familyWith(parent = sarah.uid, kid = alex)
        seedCatChore(alex)
        app.launch()

        compose.waitFor(hasTestTag(kidChoreCheckboxTag("Feed the cat")))
        compose.onNodeWithTag(kidChoreCheckboxTag("Feed the cat")).performClick()
        compose.onNodeWithTag(SEND_COMMENT_FIELD_TAG).performTextReplacement("Fed her twice")
        compose.onNodeWithTag(SEND_FOR_REVIEW_TAG).press()

        compose.waitFor(hasTestTag(kidChoreTag("Feed the cat")) and hasText("Pending", substring = true))
        compose.onNodeWithTag(kidChoreCheckboxTag("Feed the cat")).assertIsNotEnabled()
        val sent = read(app.firestore.collection("households/home/submissions").whereEqualTo("kidUid", alex)).single()
        assertEquals("pending", sent.getString("status"))
        assertEquals("cat", sent.getString("choreId"))
        assertEquals("Fed her twice", sent.getString("comment"))
        assertEquals(150L, sent.getLong("rewardCents"))
        assertEquals(today.toString(), sent.getString("doneOn"))
    }

    @Test
    fun approvingCompletesTheChoreAsTheKidAndPaysThem() {
        val alex = app.otherMember(TestUser.ALEX)
        val sarah = app.signInAs(TestUser.SARAH)
        familyWith(parent = sarah, kid = alex.uid)
        seedCatChore(alex.uid)
        seedSubmission(alex.uid)
        app.launch()

        compose.waitFor(centerTabShowsDot())
        openParentMessages()
        compose.waitFor(hasTestTag(approveTag("Feed the cat")))
        compose.onNodeWithTag(approveTag("Feed the cat")).performClick()
        compose.onNodeWithTag(DECISION_COMMENT_FIELD_TAG).performTextReplacement("Great job")
        compose.onNodeWithTag(CONFIRM_DECISION_TAG).press()

        compose.waitFor(hasTestTag(messageTag("Feed the cat")) and hasAnyDescendant(hasText("Approved by Sarah", substring = true)))
        compose.waitForGone(centerTabShowsDot())
        assertEquals(150L, read(app.firestore, "households/home/wallets/${alex.uid}").getLong("balanceCents"))
        val entry = read(app.firestore.collection("households/home/wallets/${alex.uid}/entries")).single()
        assertEquals("approved", entry.getString("type"))
        assertEquals(150L, entry.getLong("deltaCents"))
        assertEquals(today.plusDays(1).toString(), read(app.firestore, "households/home/chores/cat").getString("dueDate"))
        val history = read(app.firestore.collection("households/home/chores/cat/history")).single()
        assertEquals("completed", history.getString("type"))
        assertEquals(alex.uid, history.getString("byUid"))
        assertEquals(today.toString(), history.getString("doneOn"))
        val decided = read(app.firestore, "households/home/submissions/sent")
        assertEquals("approved", decided.getString("status"))
        assertEquals("Great job", decided.getString("decisionComment"))
    }

    @Test
    fun denyingChangesNothingAboutTheChore() {
        val alex = app.otherMember(TestUser.ALEX)
        val sarah = app.signInAs(TestUser.SARAH)
        familyWith(parent = sarah, kid = alex.uid)
        seedCatChore(alex.uid)
        seedSubmission(alex.uid)
        app.launch()

        openParentMessages()
        compose.waitFor(hasTestTag(denyTag("Feed the cat")))
        compose.onNodeWithTag(denyTag("Feed the cat")).performClick()
        compose.onNodeWithTag(DECISION_COMMENT_FIELD_TAG).performTextReplacement("The bowl is still empty")
        compose.onNodeWithTag(CONFIRM_DECISION_TAG).press()

        compose.waitFor(hasTestTag(messageTag("Feed the cat")) and hasAnyDescendant(hasText("Denied by Sarah", substring = true)))
        assertEquals("denied", read(app.firestore, "households/home/submissions/sent").getString("status"))
        assertEquals(today.toString(), read(app.firestore, "households/home/chores/cat").getString("dueDate"))
        assertFalse(app.seed.documentExists("households/home/wallets/${alex.uid}"))
    }

    @Test
    fun aParentFinishingAPendingChoreClosesTheSendUnpaid() {
        val alex = app.otherMember(TestUser.ALEX)
        val sarah = app.signInAs(TestUser.SARAH)
        familyWith(parent = sarah, kid = alex.uid)
        seedCatChore(alex.uid)
        seedSubmission(alex.uid)
        app.launch()

        // The kid's chore isn't the parent's own, so it shows under Everyone.
        compose.waitFor(hasTestTag(PEOPLE_FILTER_TAG))
        compose.pickPeople("Everyone")
        compose.markChoreDone("Feed the cat")

        compose.waitForGone(centerTabShowsDot())
        assertEquals("doneByParent", read(app.firestore, "households/home/submissions/sent").getString("status"))
        assertFalse(app.seed.documentExists("households/home/wallets/${alex.uid}"))
    }

    @Test
    fun aKidSeesDecisionsWithARedDotUntilTheyLook() {
        val sarah = app.otherMember(TestUser.SARAH)
        val alex = app.signInAs(TestUser.ALEX)
        familyWith(parent = sarah.uid, kid = alex)
        seedCatChore(alex)
        // Decisions and "seen" are both stamped by the server's clock in the app, so the decision is dated
        // safely before now rather than by the test's clock, which is set ahead.
        val decidedAt = java.time.Instant.parse("2020-01-01T00:00:00Z")
        seedSubmission(alex, status = "approved", decision = mapOf("decidedByName" to "Sarah", "decidedAt" to decidedAt, "decisionComment" to "Great job"))
        app.launch()

        compose.waitFor(centerTabShowsDot())
        compose.onNodeWithTag(CENTER_TAB_TAG).performClick()
        compose.waitFor(hasTestTag(messageTag("Feed the cat")))
        compose.onNodeWithTag(messageTag("Feed the cat")).assertTextContains("Approved: Feed the cat, $1.50 added", substring = true)
        compose.onNodeWithTag(messageTag("Feed the cat")).assertTextContains("\"Great job\"", substring = true)
        compose.waitForGone(centerTabShowsDot())
        assertNotNull(read(app.firestore, "users/$alex").get("kidMessagesSeenAt"))
    }

    @Test
    fun aHouseholdWithoutKidsHasNoKidsTab() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.launch()

        compose.waitFor(isTab("Chores"))
        compose.onNodeWithTag(CENTER_TAB_TAG).assertDoesNotExist()
    }

    // The red dot is announced as the tab's state, which is also how a screen reader hears it.
    private fun centerTabShowsDot() = hasTestTag(CENTER_TAB_TAG) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, SOMETHING_NEW)

    private fun familyWith(parent: String, kid: String) {
        app.seed.household("home", "Home", mapOf(parent to "Sarah", kid to "Alex"), kids = listOf(kid))
        app.clock.setTo(today)
    }

    private fun openParentMessages() {
        compose.waitFor(hasTestTag(CENTER_TAB_TAG))
        compose.onNodeWithTag(CENTER_TAB_TAG).performClick()
        compose.onNodeWithTag(centerMenuItemTag("Messages")).performClick()
    }

    private fun seedCatChore(kid: String) {
        app.seed.document(
            "households/home/chores/cat",
            mapOf(
                "name" to "Feed the cat", "roomId" to null, "assignedTo" to kid,
                "schedule" to mapOf("type" to "everyXDays", "intervalDays" to 1),
                "dueDate" to today.toString(), "active" to true, "vacationRule" to "ask", "rewardCents" to 150,
            ),
        )
    }

    private fun seedSubmission(kid: String, status: String = "pending", decision: Map<String, Any?> = emptyMap()) {
        app.seed.document(
            "households/home/submissions/sent",
            mapOf(
                "choreId" to "cat", "choreName" to "Feed the cat", "kidUid" to kid, "kidName" to "Alex", "rewardCents" to 150,
                "doneOn" to today.toString(), "sentAt" to app.clock.instant(), "comment" to "Fed her twice", "status" to status,
            ) + decision,
        )
    }

    // Waits for this client's own writes to reach the server first, so a check can't race the commit.
    private fun read(firestore: FirebaseFirestore, path: String): DocumentSnapshot {
        await(firestore.waitForPendingWrites())
        return await(firestore.document(path).get(Source.SERVER))
    }

    private fun read(query: Query): List<DocumentSnapshot> {
        await(app.firestore.waitForPendingWrites())
        return await(query.get(Source.SERVER)).documents
    }
}
