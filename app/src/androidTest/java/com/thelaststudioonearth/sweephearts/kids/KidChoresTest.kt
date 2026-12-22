package com.thelaststudioonearth.sweephearts.kids

import androidx.compose.ui.test.assertTextContains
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
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.pickOption
import com.thelaststudioonearth.sweephearts.harness.press
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.harness.waitForInList
import com.thelaststudioonearth.sweephearts.ui.choremaker.ASSIGNEE_PICKER_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.CHORE_AMOUNT_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.CHORE_NAME_FIELD_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.SAVE_CHORE_TAG
import com.thelaststudioonearth.sweephearts.ui.choremaker.choreRowTag
import com.thelaststudioonearth.sweephearts.ui.kids.kidChoreTag
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class KidChoresTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    // Chore writes aren't checked against the server clock, so a fixed date is safe.
    private val today = LocalDate.of(2027, 3, 17)

    @Test
    fun aParentAssignsAChoreToAKidWithAnAmount() {
        val alex = app.otherMember(TestUser.ALEX)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", alex.uid to "Alex"), kids = listOf(alex.uid))
        app.clock.setTo(today)
        app.launch()
        compose.waitFor(isTab("Chore Maker"))
        compose.onTab("Chore Maker").performClick()
        compose.waitFor(hasText("New chore"))
        compose.onNodeWithText("New chore").performClick()

        compose.onNodeWithTag(CHORE_NAME_FIELD_TAG).performTextReplacement("Feed the cat")
        compose.onNodeWithTag(CHORE_AMOUNT_FIELD_TAG).assertDoesNotExist()
        compose.pickOption(ASSIGNEE_PICKER_TAG, "Alex")
        compose.onNodeWithTag(SAVE_CHORE_TAG).performScrollTo().press()
        compose.waitFor(hasText("Enter what the chore pays, from $0.01 to $1,000.00."))
        compose.onNodeWithTag(CHORE_AMOUNT_FIELD_TAG).performScrollTo().performTextReplacement("1.50")
        compose.onNodeWithTag(SAVE_CHORE_TAG).performScrollTo().press()

        compose.waitForGone(hasTestTag(SAVE_CHORE_TAG))
        compose.waitForInList(hasTestTag(choreRowTag("Feed the cat"))).assertTextContains("$1.50", substring = true)
        await(app.firestore.waitForPendingWrites())
        val saved = await(app.firestore.collection("households/home/chores").get(Source.SERVER)).documents.single()
        assertEquals(alex.uid, saved.getString("assignedTo"))
        assertEquals(150L, saved.getLong("rewardCents"))
    }

    @Test
    fun aKidSeesOnlyTheirOwnChoresDueNowWithWhatTheyPay() {
        val sarah = app.otherMember(TestUser.SARAH)
        val alex = app.signInAs(TestUser.ALEX)
        app.seed.household("home", "Home", mapOf(sarah.uid to "Sarah", alex to "Alex"), kids = listOf(alex))
        app.clock.setTo(today)
        seedChore("cat", "Feed the cat", alex, today, rewardCents = 150)
        seedChore("toys", "Pick up toys", alex, today.minusDays(2), rewardCents = 50)
        seedChore("bed", "Make the bed", alex, today.plusDays(1), rewardCents = 100)
        seedChore("dishes", "Dishes", sarah.uid, today)
        seedChore("trash", "Trash", null, today)
        app.launch()

        compose.waitFor(hasTestTag(kidChoreTag("Feed the cat")))
        compose.onNodeWithTag(kidChoreTag("Feed the cat")).assertTextContains("$1.50")
        compose.onNodeWithTag(kidChoreTag("Pick up toys")).assertTextContains("$0.50")
        compose.onNodeWithTag(kidChoreTag("Make the bed")).assertDoesNotExist()
        compose.onNodeWithTag(kidChoreTag("Dishes")).assertDoesNotExist()
        compose.onNodeWithTag(kidChoreTag("Trash")).assertDoesNotExist()
        // Nothing says which chore is overdue.
        compose.onNodeWithText("overdue", substring = true).assertDoesNotExist()
    }

    @Test
    fun onAVacationDayAKidSeesTheVacationInsteadOfChores() {
        val sarah = app.otherMember(TestUser.SARAH)
        val alex = app.signInAs(TestUser.ALEX)
        app.seed.household("home", "Home", mapOf(sarah.uid to "Sarah", alex to "Alex"), kids = listOf(alex))
        app.clock.setTo(today)
        seedChore("cat", "Feed the cat", alex, today, rewardCents = 150)
        app.seed.document(
            "households/home/vacations/beach",
            mapOf("name" to "Beach trip", "startDate" to today.minusDays(1).toString(), "endDate" to today.plusDays(2).toString()),
        )
        app.launch()

        compose.waitFor(hasText("On vacation: Beach trip, back Mar 20"))
        compose.onNodeWithTag(kidChoreTag("Feed the cat")).assertDoesNotExist()
    }

    private fun seedChore(id: String, name: String, assignedTo: String?, dueDate: LocalDate, rewardCents: Long? = null) {
        app.seed.document(
            "households/home/chores/$id",
            mapOf(
                "name" to name, "roomId" to null, "assignedTo" to assignedTo,
                "schedule" to mapOf("type" to "everyXDays", "intervalDays" to 1),
                "dueDate" to dueDate.toString(), "active" to true, "vacationRule" to "ask", "rewardCents" to rewardCents,
            ),
        )
    }
}
