package com.thelaststudioonearth.sweephearts.shell

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.thelaststudioonearth.sweephearts.KID_SETTINGS_TAG
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.ui.chores.choreCardTag
import com.thelaststudioonearth.sweephearts.ui.settings.SHOW_TOUR_TAG
import com.thelaststudioonearth.sweephearts.ui.tour.ADD_CHORE_TARGET
import com.thelaststudioonearth.sweephearts.ui.tour.CHORE_FILTERS_TARGET
import com.thelaststudioonearth.sweephearts.ui.tour.FIRST_CHORE_TARGET
import com.thelaststudioonearth.sweephearts.ui.tour.KID_SETTINGS_TARGET
import com.thelaststudioonearth.sweephearts.ui.tour.TOUR_NEXT_TAG
import com.thelaststudioonearth.sweephearts.ui.tour.TOUR_SKIP_TAG
import com.thelaststudioonearth.sweephearts.ui.tour.TOUR_TAG
import com.thelaststudioonearth.sweephearts.ui.tour.tabTarget
import com.thelaststudioonearth.sweephearts.ui.tour.tourHighlightDescription
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** The welcome tour: shown once per person on a phone, stepped through over the real screen, and replayed from Settings. */
@RunWith(AndroidJUnit4::class)
class WelcomeTourTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule(showsWelcomeTour = true)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    private val today = LocalDate.of(2027, 3, 17)

    @Test
    fun aParentStepsThroughTheTourAcrossTheTabs() {
        startAsParent()

        expectStep("Welcome to SweepHearts", "1 of 7")
        next()
        expectStep("Your chores", "2 of 7", FIRST_CHORE_TARGET)
        next()
        expectStep("Choose what you see", "3 of 7", CHORE_FILTERS_TARGET)
        next()
        expectStep("Add a chore", "4 of 7", ADD_CHORE_TARGET)
        next()
        expectStep("History", "5 of 7", tabTarget("History"))
        compose.onNode(isTab("History") and isSelected()).assertExists()
        next()
        expectStep("Shopping", "6 of 7", tabTarget("Shopping"))
        compose.onNode(isTab("Shopping") and isSelected()).assertExists()
        next()
        expectStep("Settings", "7 of 7", tabTarget("Settings"))
        compose.onNodeWithTag(TOUR_SKIP_TAG).assertDoesNotExist()
        compose.onNode(hasTestTag(TOUR_NEXT_TAG) and hasText("Done")).performClick()

        compose.waitForGone(hasTestTag(TOUR_TAG))
        compose.onNode(isTab("Chores") and isSelected()).assertExists()
    }

    @Test
    fun theScreenUnderTheTourDoesNothingWhenTapped() {
        startAsParent()
        next()
        expectStep("Your chores", "2 of 7", FIRST_CHORE_TARGET)

        compose.onNodeWithTag(choreCardTag("Dishes")).performClick()

        compose.onNodeWithText("Edit chore").assertDoesNotExist()
        expectStep("Your chores", "2 of 7", FIRST_CHORE_TARGET)
    }

    @Test
    fun skippingEndsTheTourAndItDoesntComeBack() {
        val firstLaunch = startAsParent()

        compose.onNodeWithTag(TOUR_SKIP_TAG).performClick()
        compose.waitForGone(hasTestTag(TOUR_TAG))

        firstLaunch.close()
        app.launch()
        compose.waitFor(hasTestTag(choreCardTag("Dishes")))
        compose.onNodeWithTag(TOUR_TAG).assertDoesNotExist()
    }

    @Test
    fun settingsReplaysTheTourFromTheStart() {
        startAsParent()
        compose.onNodeWithTag(TOUR_SKIP_TAG).performClick()
        compose.waitForGone(hasTestTag(TOUR_TAG))

        compose.onTab("Settings").performClick()
        compose.waitFor(hasTestTag(SHOW_TOUR_TAG))
        compose.onNodeWithTag(SHOW_TOUR_TAG).performScrollTo().performClick()

        expectStep("Welcome to SweepHearts", "1 of 7")
        compose.onNode(isTab("Chores") and isSelected()).assertExists()
    }

    @Test
    fun withKidsTheParentsTourShowsTheKidsTab() {
        val mara = app.otherMember(TestUser.ALEX)
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah", mara.uid to "Alex"), kids = listOf(mara.uid))
        app.clock.setTo(today)
        app.launch()

        expectStep("Welcome to SweepHearts", "1 of 8")
        repeat(6) { next() }
        expectStep("Kids", "7 of 8", tabTarget("Kids"))
    }

    @Test
    fun aKidGetsTheirOwnShorterTour() {
        val sarah = app.otherMember(TestUser.SARAH)
        val alex = app.signInAs(TestUser.ALEX)
        app.seed.household("home", "Home", mapOf(sarah.uid to "Sarah", alex to "Alex"), kids = listOf(alex))
        app.clock.setTo(today)
        app.launch()

        expectStep("Welcome to SweepHearts", "1 of 5")
        next()
        expectStep("Your chores", "2 of 5", tabTarget("To do"))
        next()
        expectStep("Messages", "3 of 5", tabTarget("Messages"))
        compose.onNode(isTab("Messages") and isSelected()).assertExists()
        next()
        expectStep("Your wallet", "4 of 5", tabTarget("Wallet"))
        next()
        expectStep("Settings", "5 of 5", KID_SETTINGS_TARGET)
        compose.onNode(hasTestTag(TOUR_NEXT_TAG) and hasText("Done")).performClick()
        compose.waitForGone(hasTestTag(TOUR_TAG))

        // A kid replays it from their Settings too.
        compose.onNodeWithTag(KID_SETTINGS_TAG).performClick()
        compose.waitFor(hasTestTag(SHOW_TOUR_TAG))
        compose.onNodeWithTag(SHOW_TOUR_TAG).performScrollTo().performClick()
        expectStep("Welcome to SweepHearts", "1 of 5")
    }

    private fun startAsParent() = run {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.clock.setTo(today)
        app.seed.document(
            "households/home/chores/dishes",
            mapOf(
                "name" to "Dishes",
                "roomId" to null,
                "assignedTo" to null,
                "schedule" to mapOf("type" to "everyXDays", "intervalDays" to 2),
                "dueDate" to today.toString(),
                "active" to true,
                "vacationRule" to "ask",
            ),
        )
        app.launch().also { compose.waitFor(hasTestTag(choreCardTag("Dishes"))) }
    }

    private fun expectStep(title: String, count: String, target: String? = null) {
        compose.waitFor(hasTestTag(TOUR_TAG))
        compose.waitFor(hasText(title))
        compose.onNodeWithText(count).assertExists()
        if (target != null) compose.waitFor(hasContentDescription(tourHighlightDescription(target)))
    }

    private fun next() {
        compose.onNodeWithTag(TOUR_NEXT_TAG).performClick()
    }
}
