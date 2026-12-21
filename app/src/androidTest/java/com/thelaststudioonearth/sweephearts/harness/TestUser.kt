package com.thelaststudioonearth.sweephearts.harness

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import org.json.JSONObject

/** A made-up Google account that the Auth emulator signs in without contacting Google. */
data class TestUser(val googleSubject: String, val name: String) {
    val email: String get() = "$googleSubject@example.com"

    /** An unsigned Google ID token. Only the Auth emulator accepts these. */
    fun googleIdToken(): String = JSONObject()
        .put("sub", googleSubject)
        .put("email", email)
        .put("email_verified", true)
        .put("name", name)
        .toString()

    /** Signs this user in on [auth] and returns their Firebase user ID, which the emulator assigns. */
    fun signIn(auth: FirebaseAuth): String {
        val credential = GoogleAuthProvider.getCredential(googleIdToken(), null)
        return checkNotNull(await(auth.signInWithCredential(credential)).user).uid
    }

    companion object {
        val SARAH = TestUser("sarah", "Sarah")
        val MIKE = TestUser("mike", "Mike")
        val ALEX = TestUser("alex", "Alex")
    }
}
