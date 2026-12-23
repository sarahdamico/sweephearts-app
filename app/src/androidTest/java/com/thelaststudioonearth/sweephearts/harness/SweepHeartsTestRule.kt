package com.thelaststudioonearth.sweephearts.harness

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.thelaststudioonearth.sweephearts.MainActivity
import com.thelaststudioonearth.sweephearts.data.connection.ConnectionMonitor
import com.thelaststudioonearth.sweephearts.di.AppContainer
import com.thelaststudioonearth.sweephearts.di.AppGraph
import org.junit.rules.ExternalResource

/**
 * Runs each UI test against clean Firebase emulators, with a controllable clock and test sign-in
 * installed in place of the real ones. Seed data and sign in first, then [launch] the app:
 *
 * ```
 * @get:Rule val app = SweepHeartsTestRule()
 * @get:Rule val compose = createEmptyComposeRule()
 *
 * val sarah = app.signInAs(TestUser.SARAH)
 * app.seed.household("home", "Home", mapOf(sarah to "Sarah"))
 * app.launch()
 * ```
 */
/** [showsWelcomeTour] turns on the welcome tour, which is off so it doesn't cover other tests' screens. */
class SweepHeartsTestRule(private val showsWelcomeTour: Boolean = false) : ExternalResource() {

    val clock: MutableClock = MutableClock.startingNow()
    val seed = Seeder(clock)

    lateinit var auth: FirebaseAuth
        private set
    lateinit var firestore: FirebaseFirestore
        private set
    lateinit var signInProvider: TestSignInProvider
        private set

    private lateinit var productionContainer: AppContainer
    private var scenario: ActivityScenario<MainActivity>? = null
    private val memberSessions = mutableListOf<MemberSession>()

    override fun before() {
        FirebaseEmulators.clearAll()
        val app = FirebaseEmulators.app(APP_FIREBASE_NAME)
        auth = FirebaseEmulators.auth(app).also { it.signOut() }
        firestore = FirebaseEmulators.freshFirestore(app)
        signInProvider = TestSignInProvider(auth)
        productionContainer = AppGraph.container
        AppGraph.install(
            AppContainer(
                clock = clock,
                auth = auth,
                firestore = firestore,
                signInProvider = signInProvider,
                connection = ConnectionMonitor(InstrumentationRegistry.getInstrumentation().targetContext, auth, firestore),
                showsWelcomeTour = showsWelcomeTour,
            ),
        )
    }

    override fun after() {
        scenario?.close()
        memberSessions.forEach(MemberSession::shutDown)
        FirebaseEmulators.shutDownFirestore(FirebaseEmulators.app(APP_FIREBASE_NAME))
        auth.signOut()
        AppGraph.install(productionContainer)
    }

    /** Signs [user] in as the app's user and returns their user ID. */
    fun signInAs(user: TestUser): String = user.signIn(auth)

    /** Signs [user] in on a separate client, as if on their own phone. */
    fun otherMember(user: TestUser): MemberSession = MemberSession.signIn(user).also { memberSessions += it }

    /** Starts the app. Call after seeding, since screens start reading data as soon as they open. */
    fun launch(): ActivityScenario<MainActivity> =
        ActivityScenario.launch(MainActivity::class.java).also { scenario = it }

    /** Cuts the app's connection to Firestore, as losing signal would. */
    fun goOffline() {
        await(firestore.disableNetwork())
    }

    fun goOnline() {
        await(firestore.enableNetwork())
    }

    private companion object {
        const val APP_FIREBASE_NAME = "sweephearts-under-test"
    }
}
