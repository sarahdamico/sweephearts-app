package com.thelaststudioonearth.sweephearts.auth

import android.app.Activity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

/**
 * Signs in with the Google account on the phone through Credential Manager, then exchanges the
 * Google ID token for a Firebase Auth session.
 *
 * [webClientId] is the project's OAuth web client, which Firebase creates when Google sign-in is
 * enabled; Google issues ID tokens for that audience so Firebase can verify them.
 */
class GoogleCredentialSignInProvider(
    private val auth: FirebaseAuth,
    private val webClientId: String,
) : SignInProvider {

    override suspend fun signIn(activity: Activity): FirebaseUser {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
            .build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Expected a Google ID token credential but got ${credential.type}"
        }
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        return checkNotNull(result.user) { "Firebase sign-in succeeded without a user" }
    }

    override suspend fun clearSavedCredentials(activity: Activity) {
        CredentialManager.create(activity).clearCredentialState(ClearCredentialStateRequest())
    }
}
