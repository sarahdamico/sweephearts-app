package com.thelaststudioonearth.sweephearts.shell

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.thelaststudioonearth.sweephearts.CHORES_REFRESH_TAG
import com.thelaststudioonearth.sweephearts.SHOPPING_REFRESH_TAG
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.harness.waitForInList
import com.thelaststudioonearth.sweephearts.ui.REFRESHING
import com.thelaststudioonearth.sweephearts.ui.chores.ALL_DONE_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.choreCardTag
import com.thelaststudioonearth.sweephearts.ui.kids.KID_TO_DO_TAG
import com.thelaststudioonearth.sweephearts.ui.kids.kidChoreTag
import com.thelaststudioonearth.sweephearts.ui.shopping.shoppingItemTag
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class PullToRefreshTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    private val today = LocalDate.of(2027, 3, 17)

    @Test
    fun pullingTheChoresTabRefreshesAndKeepsTheList() {
        start { seedChore("dishes", "Dishes", assignedTo = null) }
        compose.waitForInList(hasTestTag(choreCardTag("Dishes")))

        pull(CHORES_REFRESH_TAG)

        compose.waitForGone(hasStateDescription(REFRESHING))
        compose.waitForInList(hasTestTag(choreCardTag("Dishes"))).assertIsDisplayed()
    }

    @Test
    fun anEmptyChoresTabCanStillBePulled() {
        start {}
        compose.waitFor(hasTestTag(ALL_DONE_TAG))

        pull(CHORES_REFRESH_TAG)

        compose.waitForGone(hasStateDescription(REFRESHING))
        compose.onNodeWithTag(ALL_DONE_TAG).assertIsDisplayed()
    }

    @Test
    fun pullingTheShoppingTabRefreshesAndKeepsTheList() {
        start {
            app.seed.document("households/home/shoppingItems/milk", mapOf("name" to "Milk", "storeId" to null, "position" to 1.0, "checked" to false))
        }
        compose.onTab("Shopping").performClick()
        compose.waitFor(hasTestTag(shoppingItemTag("Milk")))

        pull(SHOPPING_REFRESH_TAG)

        compose.waitForGone(hasStateDescription(REFRESHING))
        compose.onNodeWithTag(shoppingItemTag("Milk")).assertIsDisplayed()
    }

    @Test
    fun aKidsToDoCanBePulled() {
        val sarah = app.otherMember(TestUser.SARAH)
        val alex = app.signInAs(TestUser.ALEX)
        app.seed.household("home", "Home", mapOf(sarah.uid to "Sarah", alex to "Alex"), kids = listOf(alex))
        app.clock.setTo(today)
        seedChore("cat", "Feed the cat", assignedTo = alex)
        app.launch()
        compose.waitFor(hasTestTag(kidChoreTag("Feed the cat")))

        compose.onNodeWithTag(KID_TO_DO_TAG).performTouchInput { swipeDown() }

        compose.waitForGone(hasStateDescription(REFRESHING))
        compose.onNodeWithTag(kidChoreTag("Feed the cat")).assertIsDisplayed()
    }

    @Test
    fun offlineAPullShowsNoSpinnerAndTheBannerStays() {
        start { seedChore("dishes", "Dishes", assignedTo = null) }
        compose.waitForInList(hasTestTag(choreCardTag("Dishes")))
        app.goOffline()
        compose.waitFor(hasText("Not connected. Changes are paused."), timeoutMillis = 20_000)

        pull(CHORES_REFRESH_TAG)

        compose.onNode(hasStateDescription(REFRESHING)).assertDoesNotExist()
        compose.onNodeWithText("Not connected. Changes are paused.").assertIsDisplayed()
    }

    private fun start(seed: () -> Unit) {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.clock.setTo(today)
        seed()
        app.launch()
        compose.waitFor(isTab("Chores"))
    }

    private fun pull(tag: String) {
        compose.onNodeWithTag(tag).performTouchInput { swipeDown(startY = top + height * 0.3f, endY = bottom) }
    }

    private fun seedChore(id: String, name: String, assignedTo: String?) {
        app.seed.document(
            "households/home/chores/$id",
            mapOf(
                "name" to name,
                "roomId" to null,
                "assignedTo" to assignedTo,
                "schedule" to mapOf("type" to "everyXDays", "intervalDays" to 1),
                "dueDate" to today.toString(),
                "active" to true,
                "vacationRule" to "ask",
            ),
        )
    }
}
