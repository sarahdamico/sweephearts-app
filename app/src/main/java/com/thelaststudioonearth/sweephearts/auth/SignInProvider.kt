package com.thelaststudioonearth.sweephearts.auth

import android.app.Activity
import com.google.firebase.auth.FirebaseUser

/** Signs the user in to Firebase Auth with a Google account. */
interface SignInProvider {
    suspend fun signIn(activity: Activity): FirebaseUser
}

/** Stands in until Google sign-in through Credential Manager exists, and fails loudly if used. */
object NotYetBuiltSignInProvider : SignInProvider {
    override suspend fun signIn(activity: Activity): FirebaseUser =
        throw NotImplementedError("Google sign-in isn't built yet.")
}
