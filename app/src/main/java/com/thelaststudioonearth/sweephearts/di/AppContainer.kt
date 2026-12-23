package com.thelaststudioonearth.sweephearts.di

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.thelaststudioonearth.sweephearts.R
import com.thelaststudioonearth.sweephearts.auth.GoogleCredentialSignInProvider
import com.thelaststudioonearth.sweephearts.auth.SignInProvider
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.MemoryPhonePreferences
import com.thelaststudioonearth.sweephearts.data.PhonePreferences
import com.thelaststudioonearth.sweephearts.data.SharedPhonePreferences
import com.thelaststudioonearth.sweephearts.data.connection.ConnectionMonitor
import com.thelaststudioonearth.sweephearts.reminders.ReminderScheduler
import com.thelaststudioonearth.sweephearts.reminders.WorkReminderScheduler
import java.time.Clock

/**
 * The dependencies shared across the app. Code reads dates and times only from [clock], so tests
 * can control "today", and reaches Firebase only through [auth] and [firestore], so tests can
 * point it at the emulators. [phonePreferences] starts empty in tests, so no test sees another's,
 * and [reminderScheduler] does nothing in tests, so they never set the emulator's real alarms.
 * [showsWelcomeTour] is off in tests, so the tour doesn't cover every test's first screen.
 */
class AppContainer(
    val clock: Clock,
    val auth: FirebaseAuth,
    val firestore: FirebaseFirestore,
    val signInProvider: SignInProvider,
    val connection: ConnectionMonitor,
    val dataErrors: DataErrors = DataErrors(),
    val phonePreferences: PhonePreferences = MemoryPhonePreferences(),
    val reminderScheduler: ReminderScheduler = ReminderScheduler.None,
    val showsWelcomeTour: Boolean = false,
) {

    companion object {
        fun production(context: Context): AppContainer {
            val auth = FirebaseAuth.getInstance()
            val firestore = FirebaseFirestore.getInstance().apply {
                // The app is online-only, so Firestore must not keep a copy of data on disk.
                firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                    .build()
            }
            return AppContainer(
                clock = Clock.systemDefaultZone(),
                auth = auth,
                firestore = firestore,
                // The Google Services plugin generates this string from google-services.json.
                signInProvider = GoogleCredentialSignInProvider(auth, context.getString(R.string.default_web_client_id)),
                connection = ConnectionMonitor(context, auth, firestore),
                phonePreferences = SharedPhonePreferences(context),
                reminderScheduler = WorkReminderScheduler(context),
                showsWelcomeTour = true,
            )
        }
    }
}

/** Holds the process's [AppContainer]. The application installs it at startup; tests replace it. */
object AppGraph {
    @Volatile
    private var installed: AppContainer? = null

    val container: AppContainer
        get() = checkNotNull(installed) { "No AppContainer is installed; the Application installs one at startup." }

    fun install(container: AppContainer) {
        installed = container
    }
}
