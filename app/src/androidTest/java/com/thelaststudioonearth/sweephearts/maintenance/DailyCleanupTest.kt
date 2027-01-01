package com.thelaststudioonearth.sweephearts.maintenance

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.harness.FailureDiagnostics
import com.thelaststudioonearth.sweephearts.harness.SweepHeartsTestRule
import com.thelaststudioonearth.sweephearts.harness.TestUser
import com.thelaststudioonearth.sweephearts.harness.await
import com.thelaststudioonearth.sweephearts.harness.isTab
import com.thelaststudioonearth.sweephearts.harness.waitFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class DailyCleanupTest {

    @get:Rule(order = 0)
    val app = SweepHeartsTestRule()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @get:Rule(order = 2)
    val diagnostics = FailureDiagnostics(compose)

    private val today = LocalDate.of(2027, 3, 17)
    private val marker = "households/home/maintenance/cleanup"

    @Test
    fun onlyExpiredHistoryIsDeleted() {
        start {
            chore("dishes")
            entry("dishes", "old", expiresAt = now().minus(Duration.ofDays(1)))
            entry("dishes", "recent", expiresAt = now().plus(Duration.ofDays(30)))
        }

        launchAndWaitForCleanup()

        assertFalse(app.seed.documentExists("households/home/chores/dishes/history/old"))
        assertTrue(app.seed.documentExists("households/home/chores/dishes/history/recent"))
        assertTrue(app.seed.documentExists("households/home/chores/dishes"))
    }

    @Test
    fun anExpiredDeletedChoreGoesWithItsHistoryAndNothingCurrentDoes() {
        start {
            chore("gone", deletedAt = now().minus(Duration.ofDays(600)), expiresAt = now().minus(Duration.ofDays(60)))
            entry("gone", "leftover", expiresAt = now().plus(Duration.ofDays(5)))
            chore("recentlyDeleted", deletedAt = now().minus(Duration.ofDays(1)), expiresAt = now().plus(Duration.ofDays(500)))
            chore("active")
        }

        launchAndWaitForCleanup()

        assertFalse(app.seed.documentExists("households/home/chores/gone"))
        assertFalse(app.seed.documentExists("households/home/chores/gone/history/leftover"))
        assertTrue(app.seed.documentExists("households/home/chores/recentlyDeleted"))
        assertTrue(app.seed.documentExists("households/home/chores/active"))
    }

    @Test
    fun onlyExpiredShoppingTripsAreDeleted() {
        start {
            trip("old", expiresAt = now().minus(Duration.ofDays(1)))
            trip("recent", expiresAt = now().plus(Duration.ofDays(30)))
        }

        launchAndWaitForCleanup()

        assertFalse(app.seed.documentExists("households/home/shoppingTrips/old"))
        assertTrue(app.seed.documentExists("households/home/shoppingTrips/recent"))
    }

    @Test
    fun aSecondLaunchOnTheSameDayDoesntRunAgainButTheNextDayDoes() {
        start { chore("dishes") }
        val firstLaunch = launchAndWaitForCleanup()
        entry("dishes", "expiredLater", expiresAt = now().minus(Duration.ofDays(1)))
        firstLaunch.close()

        val secondLaunch = app.launch()
        compose.waitFor(isTab("Chores"))
        // Proving something doesn't happen needs a bounded wait: give the cleanup ample time to
        // have run, and check the expired entry is still there.
        val wasDeleted = runCatching {
            compose.waitUntil(NO_RUN_WAIT_MS) { !app.seed.documentExists("households/home/chores/dishes/history/expiredLater") }
        }.isSuccess
        assertFalse("The cleanup ran twice in one day", wasDeleted)
        assertEquals(today.toString(), lastRunOn())
        secondLaunch.close()

        app.clock.advanceBy(Duration.ofDays(1))
        launchAndWaitForCleanup(expectedDay = today.plusDays(1))
        assertFalse(app.seed.documentExists("households/home/chores/dishes/history/expiredLater"))
    }

    private fun start(seed: () -> Unit) {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        app.clock.setTo(today)
        seed()
    }

    private fun now(): Instant = app.clock.instant()

    // The cleanup runs quietly in the background, so wait for the day marker and then for the
    // deletes that follow it to land.
    private fun launchAndWaitForCleanup(expectedDay: LocalDate = today) = app.launch().also {
        compose.waitFor(isTab("Chores"))
        compose.waitUntil(CLEANUP_WAIT_MS) { lastRunOn() == expectedDay.toString() }
        compose.waitUntil(CLEANUP_WAIT_MS) { noExpiredLeft() }
    }

    private fun lastRunOn(): String? = await(app.firestore.document(marker).get(Source.SERVER)).getString("lastRunOn")

    private fun noExpiredLeft(): Boolean {
        val chores = await(app.firestore.collection("households/home/chores").get(Source.SERVER)).documents
        val tripExpired = await(app.firestore.collection("households/home/shoppingTrips").get(Source.SERVER)).documents
            .any { it.getTimestamp("expiresAt")?.toDate()?.toInstant()?.isBefore(now()) == true }
        return !tripExpired && chores.none { chore ->
            val choreExpired = chore.get("deletedAt") != null && (chore.getTimestamp("expiresAt")?.toDate()?.toInstant()?.isBefore(now()) == true)
            val historyExpired = await(chore.reference.collection("history").get(Source.SERVER)).documents
                .any { it.getTimestamp("expiresAt")?.toDate()?.toInstant()?.isBefore(now()) == true }
            choreExpired || historyExpired
        }
    }

    private fun chore(id: String, deletedAt: Instant? = null, expiresAt: Instant? = null) {
        val fields = mutableMapOf<String, Any?>(
            "name" to id,
            "roomId" to null,
            "assignedTo" to null,
            "schedule" to mapOf("type" to "everyXDays", "intervalDays" to 1),
            "dueDate" to today.toString(),
            "active" to true,
            "vacationRule" to "ask",
        )
        if (deletedAt != null) fields["deletedAt"] = deletedAt
        if (expiresAt != null) fields["expiresAt"] = expiresAt
        app.seed.document("households/home/chores/$id", fields)
    }

    private fun entry(choreId: String, entryId: String, expiresAt: Instant) {
        app.seed.document(
            "households/home/chores/$choreId/history/$entryId",
            mapOf(
                "type" to "completed",
                "byUid" to "someone",
                "byName" to "Someone",
                "recordedAt" to now(),
                "dueDateBefore" to today.toString(),
                "dueDateAfter" to today.plusDays(1).toString(),
                "expiresAt" to expiresAt,
            ),
        )
    }

    private fun trip(id: String, expiresAt: Instant) {
        app.seed.document(
            "households/home/shoppingTrips/$id",
            mapOf("boughtOn" to today.toString(), "items" to emptyList<Any>(), "totalCents" to 1_000, "expiresAt" to expiresAt),
        )
    }

    private companion object {
        const val CLEANUP_WAIT_MS = 15_000L
        const val NO_RUN_WAIT_MS = 5_000L
    }
}
