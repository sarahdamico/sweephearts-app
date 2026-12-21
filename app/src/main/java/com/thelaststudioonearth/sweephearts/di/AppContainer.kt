package com.thelaststudioonearth.sweephearts.di

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.thelaststudioonearth.sweephearts.auth.NotYetBuiltSignInProvider
import com.thelaststudioonearth.sweephearts.auth.SignInProvider
import com.thelaststudioonearth.sweephearts.data.DataErrors
import java.time.Clock

/**
 * The dependencies shared across the app. Code reads dates and times only from [clock], so tests
 * can control "today", and reaches Firebase only through [auth] and [firestore], so tests can
 * point it at the emulators.
 */
class AppContainer(
    val clock: Clock,
    val auth: FirebaseAuth,
    val firestore: FirebaseFirestore,
    val signInProvider: SignInProvider,
    val dataErrors: DataErrors = DataErrors(),
) {
    companion object {
        fun production(): AppContainer {
            val firestore = FirebaseFirestore.getInstance().apply {
                // The app is online-only, so Firestore must not keep a copy of data on disk.
                firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                    .build()
            }
            return AppContainer(
                clock = Clock.systemDefaultZone(),
                auth = FirebaseAuth.getInstance(),
                firestore = firestore,
                signInProvider = NotYetBuiltSignInProvider,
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
