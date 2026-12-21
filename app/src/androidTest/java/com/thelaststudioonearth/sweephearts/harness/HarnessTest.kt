package com.thelaststudioonearth.sweephearts.harness

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.di.AppGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.LocalDate
import java.util.concurrent.ExecutionException

/** Checks the harness itself, so a broken harness fails here instead of silently in every test. */
@RunWith(AndroidJUnit4::class)
class HarnessTest {

    @get:Rule
    val app = SweepHeartsTestRule()

    @Test
    fun theAppUsesTheTestClock() {
        app.clock.setTo(LocalDate.of(2027, 7, 9))
        assertEquals(LocalDate.of(2027, 7, 9), LocalDate.now(AppGraph.container.clock))

        app.clock.advanceBy(Duration.ofDays(1))
        assertEquals(LocalDate.of(2027, 7, 10), LocalDate.now(AppGraph.container.clock))
    }

    @Test
    fun theAppUsesTheEmulatorBackedFirebaseAndTestSignIn() {
        assertSame(app.firestore, AppGraph.container.firestore)
        assertSame(app.auth, AppGraph.container.auth)
        assertSame(app.signInProvider, AppGraph.container.signInProvider)
        assertEquals(FirebaseEmulators.PROJECT_ID, app.firestore.app.options.projectId)
    }

    @Test
    fun signedInMemberReadsSeededDataThroughTheRules() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))

        val household = await(app.firestore.document("households/home").get(Source.SERVER))

        assertEquals("Home", household.getString("name"))
        assertEquals(sarah, app.auth.currentUser?.uid)
    }

    @Test
    fun anotherMemberIsAPermissionCheckedSeparateUser() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))

        val mike = app.otherMember(TestUser.MIKE)

        assertNotEquals(sarah, mike.uid)
        assertFirestoreError(FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            await(mike.firestore.document("households/home").get(Source.SERVER))
        }
    }

    @Test
    fun clearingTheEmulatorsRemovesDataAndAccounts() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
        assertTrue(app.seed.documentExists("households/home"))

        FirebaseEmulators.clearAll()

        assertFalse(app.seed.documentExists("households/home"))
        // Sarah's account is gone too, so signing in again creates a different user.
        app.auth.signOut()
        assertNotEquals(sarah, app.signInAs(TestUser.SARAH))
    }

    @Test
    fun goingOfflineCutsTheAppOffFromTheServer() {
        val sarah = app.signInAs(TestUser.SARAH)
        app.seed.household("home", "Home", mapOf(sarah to "Sarah"))

        app.goOffline()
        assertFirestoreError(FirebaseFirestoreException.Code.UNAVAILABLE) {
            await(app.firestore.document("households/home").get(Source.SERVER))
        }

        app.goOnline()
        assertTrue(await(app.firestore.document("households/home").get(Source.SERVER)).exists())
    }

    private fun assertFirestoreError(expected: FirebaseFirestoreException.Code, block: () -> Unit) {
        try {
            block()
            fail("Expected Firestore to fail with $expected")
        } catch (error: ExecutionException) {
            val cause = error.cause
            assertTrue("Expected a FirebaseFirestoreException but got $cause", cause is FirebaseFirestoreException)
            assertEquals(expected, (cause as FirebaseFirestoreException).code)
        }
    }
}
