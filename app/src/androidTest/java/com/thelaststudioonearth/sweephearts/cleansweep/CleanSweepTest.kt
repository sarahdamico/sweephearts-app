package com.thelaststudioonearth.sweephearts.cleansweep

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.onTab
import com.thelaststudioonearth.sweephearts.harness.waitFor
import com.thelaststudioonearth.sweephearts.harness.waitForGone
import com.thelaststudioonearth.sweephearts.ui.chores.CLEAN_SWEEP_CARD_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.TIME_FRAME_FILTER_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.DISMISS_CLEAN_SWEEP_CARD_TAG
import com.thelaststudioonearth.sweephearts.ui.chores.OPEN_CLEAN_SWEEP_TAG
import com.thelaststudioonearth.sweephearts.ui.cleansweep.CONFIRM_APPLY_SUGGESTION_TAG
import com.thelaststudioonearth.sweephearts.ui.cleansweep.applySuggestionTag
import com.thelaststudioonearth.sweephearts.ui.cleansweep.dismissSuggestionTag
import com.thelaststudioonearth.sweephearts.ui.cleansweep.NO_GROCERIES_TAG
import com.thelaststudioonearth.sweephearts.ui.cleansweep.groceryStatTag
import com.thelaststudioonearth.sweephearts.ui.cleansweep.headlineTag
import com.thelaststudioonearth.sweephearts.ui.cleansweep.popularItemTag
import com.thelaststudioonearth.sweephearts.ui.cleansweep.suggestionCardTag
import org.junit.Assert.assertEquals
import com.thelaststudioonearth.sweephearts.ui.settings.openCleanSweepTag
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class CleanSweepTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    // Clean Sweep writes aren't checked against the server clock, so fixed dates are safe.
    private val christmasEve = LocalDate.of(2027, 12, 24)

    @Test
    fun theDayBeforeChristmasEveThereIsNoCardButSettingsOpensTheYearSoFar() {
        launchOn(christmasEve.minusDays(1)) { seedWipeBaseboardsYear() }

        compose.waitFor(hasTestTag(TIME_FRAME_FILTER_TAG))
        compose.onNodeWithTag(CLEAN_SWEEP_CARD_TAG).assertDoesNotExist()
        openSettings()
        compose.onNodeWithTag(openCleanSweepTag(2026)).assertDoesNotExist()
        compose.onNode(hasTestTag(openCleanSweepTag(2027)) and hasText("2027 so far")).performScrollTo().performClick()
        compose.waitFor(hasText("The Clean Sweep 2027"))
        compose.waitFor(hasTestTag(headlineTag("done")))
        compose.onNodeWithTag(headlineTag("done")).assertTextContains("4")
    }

    @Test
    fun dismissingTheCardHidesItForMeButNotForMike() {
        val mike = app.otherMember(TestUser.MIKE)
        val first = launchOn(christmasEve, members = { sarah -> mapOf(sarah to "Sarah", mike.uid to "Mike") })

        compose.waitFor(hasTestTag(CLEAN_SWEEP_CARD_TAG))
        compose.onNodeWithTag(DISMISS_CLEAN_SWEEP_CARD_TAG).performClick()
        compose.waitForGone(hasTestTag(CLEAN_SWEEP_CARD_TAG))
        assertEquals(listOf(app.auth.currentUser!!.uid), state().get("cardDismissedBy"))

        first.close()
        app.signInAs(TestUser.MIKE)
        app.launch()
        compose.waitFor(hasTestTag(CLEAN_SWEEP_CARD_TAG))
    }

    @Test
    fun aSeededYearGivesExactNumbersAndWordedSuggestions() {
        launchOn(christmasEve) { seedWipeBaseboardsYear() }
        openFromCard()

        compose.waitFor(hasTestTag(headlineTag("done")))
        compose.onNodeWithTag(headlineTag("done")).assertTextContains("4")
        compose.onNodeWithTag(headlineTag("onTime")).assertTextContains("100%")
        compose.onNodeWithTag(headlineTag("skips")).assertTextContains("4")
        compose.onNodeWithTag(headlineTag("pushes")).assertTextContains("0")
        compose.onNodeWithTag(headlineTag("backdates")).assertTextContains("1")
        compose.onNodeWithTag(headlineTag("vacationDays")).assertTextContains("3")
        compose.waitFor(
            hasTestTag(suggestionCardTag("wipe:lessOften")) and
                hasAnyDescendant(hasText("Wipe baseboards was skipped or pushed 4 of 8 times. You actually did it about every week.")) and
                hasAnyDescendant(hasText("Change to every week?")),
        )
    }

    @Test
    fun applyingChangesTheScheduleWithoutHistoryAndDismissingLasts() {
        launchOn(christmasEve) {
            seedWipeBaseboardsYear()
            seedChore("gutters", "Clean gutters", mapOf("type" to "everyXDays", "intervalDays" to 30))
            (1..4).forEach { week -> seedEntry("gutters", "g$week", "skipped", LocalDate.of(2027, 3, 1).plusWeeks(week.toLong())) }
        }
        openFromCard()

        compose.waitFor(hasTestTag(applySuggestionTag("wipe:lessOften")))
        compose.onNodeWithTag(applySuggestionTag("wipe:lessOften")).performScrollTo().performClick()
        compose.onNodeWithTag(CONFIRM_APPLY_SUGGESTION_TAG).performClick()
        compose.waitForGone(hasTestTag(suggestionCardTag("wipe:lessOften")))

        val wipe = server("households/home/chores/wipe")
        assertEquals(mapOf("type" to "everyXDays", "intervalDays" to 7L), wipe.get("schedule"))
        assertEquals(8, await(app.firestore.collection("households/home/chores/wipe/history").get(Source.SERVER)).size())

        compose.onNodeWithTag(dismissSuggestionTag("gutters:delete")).performScrollTo().performClick()
        compose.waitForGone(hasTestTag(suggestionCardTag("gutters:delete")))
        assertEquals(listOf("wipe:lessOften", "gutters:delete"), state().get("dismissedSuggestions"))
        assertEquals(null, server("households/home/chores/gutters").get("deletedAt"))
    }

    @Test
    fun inFebruaryTheCardIsGoneButSettingsStillOpensLastYearsReview() {
        launchOn(LocalDate.of(2028, 2, 1)) { seedWipeBaseboardsYear() }

        compose.waitFor(hasTestTag(TIME_FRAME_FILTER_TAG))
        compose.onNodeWithTag(CLEAN_SWEEP_CARD_TAG).assertDoesNotExist()
        openSettings()
        compose.onNode(hasTestTag(openCleanSweepTag(2028)) and hasText("2028 so far")).assertExists()
        compose.onNode(hasTestTag(openCleanSweepTag(2027)) and hasText("2027")).performScrollTo().performClick()
        compose.waitFor(hasText("The Clean Sweep 2027"))
        compose.waitFor(hasTestTag(suggestionCardTag("wipe:lessOften")))
    }

    @Test
    fun onChristmasEveSettingsOffersThisYearInFull() {
        launchOn(christmasEve) { seedWipeBaseboardsYear() }

        openSettings()
        // Nothing in Settings is only for test builds any more.
        compose.onNodeWithText("Preview this year").assertDoesNotExist()
        compose.onNode(hasTestTag(openCleanSweepTag(2027)) and hasText("2027")).performScrollTo().performClick()
        compose.waitFor(hasText("The Clean Sweep 2027"))
    }

    @Test
    fun theGroceriesSectionShowsExactNumbersFromTheYearsTrips() {
        launchOn(christmasEve) { seedGroceryYear() }
        openFromCard()
        compose.waitFor(hasTestTag(groceryStatTag("total")))

        // Dec 11 through Dec 24 is exactly 2 weeks.
        mapOf(
            "total" to "$300.00", "perWeek" to "$150.00", "perTrip" to "$150.00", "biggest" to "$182.40 on Dec 18", "trips" to "3",
            "time" to "1 hr 30 min", "timePerTrip" to "45 min", "usualDay" to "Saturday", "topStore" to "Aldi",
        ).forEach { (stat, value) -> compose.onNodeWithTag(groceryStatTag(stat)).performScrollTo().assertTextContains(value) }
        compose.onNodeWithText("1 trip has no cost, so it isn't in the amounts above.").assertExists()
        compose.onNodeWithTag(popularItemTag("Milk")).performScrollTo().assertTextContains("3 trips")
        compose.onNodeWithTag(popularItemTag("Eggs")).performScrollTo().assertTextContains("1 trip")
    }

    @Test
    fun aYearWithoutTripsSaysSo() {
        launchOn(christmasEve) { seedTrip("lastYear", LocalDate.of(2026, 12, 20), 5_000, minutes = 30, items = listOf("Milk" to "Aldi")) }
        openFromCard()

        compose.waitFor(hasTestTag(NO_GROCERIES_TAG))
        compose.onNodeWithTag(groceryStatTag("total")).assertDoesNotExist()
    }

    // Two 45-minute Saturday trips with a cost, and a Monday one left open overnight without one.
    private fun seedGroceryYear() {
        seedTrip("first", LocalDate.of(2027, 12, 11), 11_760, minutes = 45, items = listOf("Milk" to "Aldi", "Eggs" to "Aldi"))
        seedTrip("second", LocalDate.of(2027, 12, 18), 18_240, minutes = 45, items = listOf("milk" to "Aldi"))
        seedTrip("third", LocalDate.of(2027, 12, 20), null, minutes = 900, items = listOf("Milk" to "Target"))
    }

    private fun seedTrip(id: String, boughtOn: LocalDate, totalCents: Int?, minutes: Long, items: List<Pair<String, String?>>) {
        val started = boughtOn.atTime(10, 0).atZone(app.clock.zone).toInstant()
        app.seed.document(
            "households/home/shoppingTrips/$id",
            mapOf(
                "boughtOn" to boughtOn.toString(),
                "items" to items.map { (name, store) -> mapOf("name" to name, "storeName" to store) },
                "totalCents" to totalCents,
                "byUid" to "seed",
                "byName" to "Sarah",
                "startedAt" to started,
                "finishedAt" to started.plusSeconds(minutes * 60),
                "expiresAt" to boughtOn.plusMonths(18).atTime(10, 0).atZone(app.clock.zone).toInstant(),
            ),
        )
    }

    private fun launchOn(
        date: LocalDate,
        members: (sarah: String) -> Map<String, String> = { sarah -> mapOf(sarah to "Sarah") },
        seed: () -> Unit = {},
    ) = run {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", members(sarah))
        app.clock.setTo(date)
        seed()
        app.launch().also { compose.waitFor(isTab("Chores")) }
    }

    private fun openSettings() {
        compose.onTab("Settings").performClick()
        compose.waitFor(hasText("Account"))
    }

    private fun openFromCard() {
        compose.waitFor(hasTestTag(OPEN_CLEAN_SWEEP_TAG))
        compose.onNodeWithTag(OPEN_CLEAN_SWEEP_TAG).performClick()
        compose.waitFor(hasText("When the dust settles..."))
    }

    // Scheduled every 3 days but done weekly in January, skipped 4 times in February: 4 of its 8
    // occurrences avoided, so it suggests every week. One completion is backdated, and a 3-day
    // vacation falls in July.
    private fun seedWipeBaseboardsYear() {
        seedChore("wipe", "Wipe baseboards", mapOf("type" to "everyXDays", "intervalDays" to 3))
        (0 until 4).forEach { week ->
            val day = LocalDate.of(2027, 1, 4).plusWeeks(week.toLong())
            seedEntry("wipe", "done$week", "completed", day, doneOn = day, recordedOn = if (week == 0) day.plusDays(1) else day)
        }
        (0 until 4).forEach { week -> seedEntry("wipe", "skip$week", "skipped", LocalDate.of(2027, 2, 1).plusWeeks(week.toLong())) }
        app.seed.document(
            "households/home/vacations/lake",
            mapOf("name" to "Lake", "startDate" to "2027-07-07", "endDate" to "2027-07-09", "choices" to emptyMap<String, String>()),
        )
    }

    private fun seedChore(id: String, name: String, schedule: Map<String, Any>) {
        app.seed.document(
            "households/home/chores/$id",
            mapOf(
                "name" to name, "roomId" to null, "assignedTo" to null, "schedule" to schedule,
                "dueDate" to "2028-01-03", "active" to true, "vacationRule" to "ask",
            ),
        )
    }

    private fun seedEntry(choreId: String, entryId: String, type: String, due: LocalDate, doneOn: LocalDate? = null, recordedOn: LocalDate = due) {
        app.seed.document(
            "households/home/chores/$choreId/history/$entryId",
            mapOf(
                "type" to type,
                "doneOn" to doneOn?.toString(),
                "byUid" to "seed",
                "byName" to "Sarah",
                "recordedAt" to recordedOn.atTime(12, 0).atZone(app.clock.zone).toInstant(),
                "dueDateBefore" to due.toString(),
                "dueDateAfter" to due.plusDays(3).toString(),
            ),
        )
    }

    private fun state(): DocumentSnapshot = server("households/home/cleanSweeps/2027")

    // Waits for this client's own writes to reach the server first, so a check can't race the commit.
    private fun server(path: String): DocumentSnapshot {
        await(app.firestore.waitForPendingWrites())
        return await(app.firestore.document(path).get(Source.SERVER))
    }
}
