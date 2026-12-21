package com.thelaststudioonearth.sweephearts.auth

import android.app.Activity
import com.google.firebase.auth.FirebaseUser

/** Signs the user in to Firebase Auth with a Google account. */
interface SignInProvider {
    suspend fun signIn(activity: Activity): FirebaseUser
}
