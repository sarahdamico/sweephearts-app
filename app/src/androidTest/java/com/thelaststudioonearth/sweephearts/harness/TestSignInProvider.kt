package com.thelaststudioonearth.sweephearts.harness

import android.app.Activity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.thelaststudioonearth.sweephearts.auth.SignInProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Replaces Google's sign-in sheet in UI tests: when the app asks to sign in, [nextUser] is signed
 * in through the Auth emulator.
 */
class TestSignInProvider(private val auth: FirebaseAuth) : SignInProvider {
    @Volatile
    var nextUser: TestUser = TestUser.SARAH

    /** When set, the next sign-in attempt throws this instead of signing in, then it's cleared. */
    @Volatile
    var nextFailure: Exception? = null

    /** How many times the app asked to sign in, including re-authenticating before account deletion. */
    @Volatile
    var signInCount = 0
        private set

    /** How many times the app cleared saved credentials, which it does when signing out. */
    @Volatile
    var clearedCredentialsCount = 0
        private set

    override suspend fun clearSavedCredentials(activity: Activity) {
        clearedCredentialsCount++
    }

    override suspend fun signIn(activity: Activity): FirebaseUser = withContext(Dispatchers.IO) {
        signInCount++
        nextFailure?.let { failure ->
            nextFailure = null
            throw failure
        }
        nextUser.signIn(auth)
        checkNotNull(auth.currentUser)
    }
}
