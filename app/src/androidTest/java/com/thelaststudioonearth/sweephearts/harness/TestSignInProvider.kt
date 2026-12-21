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

    override suspend fun signIn(activity: Activity): FirebaseUser = withContext(Dispatchers.IO) {
        nextUser.signIn(auth)
        checkNotNull(auth.currentUser)
    }
}
