package com.thelaststudioonearth.sweephearts.data.user

import android.app.Activity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.firestore.FirebaseFirestore
import com.thelaststudioonearth.sweephearts.auth.SignInProvider
import com.thelaststudioonearth.sweephearts.data.household.HouseholdRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.tasks.await
import java.time.Clock
import java.time.Duration

/** Deleting a person's account and everything that's only theirs. */
class AccountRepository(
    private val auth: FirebaseAuth = AppGraph.container.auth,
    private val firestore: FirebaseFirestore = AppGraph.container.firestore,
    private val signInProvider: SignInProvider = AppGraph.container.signInProvider,
    private val clock: Clock = AppGraph.container.clock,
    private val householdRepository: HouseholdRepository = HouseholdRepository(),
) {

    /**
     * Leaves every household (deleting any where this person is the last member), deletes their
     * profile, then deletes their Firebase Auth account.
     */
    suspend fun deleteAccount(activity: Activity, profile: UserProfile) {
        // Firebase only deletes accounts that signed in recently. Signing in again first, before
        // anything is deleted, avoids ending up with the data gone but the account still there.
        if (!signedInRecently()) signInProvider.signIn(activity)
        val uid = checkNotNull(auth.currentUser).uid

        var remaining = profile.householdIds
        for (householdId in profile.householdIds) {
            householdRepository.leave(uid, householdId, storedCurrentId = null, householdIds = remaining)
            remaining = remaining - householdId
        }
        firestore.collection("users").document(uid).delete().await()

        try {
            checkNotNull(auth.currentUser).delete().await()
        } catch (staleSession: FirebaseAuthRecentLoginRequiredException) {
            signInProvider.signIn(activity)
            checkNotNull(auth.currentUser).delete().await()
        }
    }

    private fun signedInRecently(): Boolean {
        val lastSignInMillis = auth.currentUser?.metadata?.lastSignInTimestamp ?: return false
        return clock.millis() - lastSignInMillis < RECENT_SIGN_IN.toMillis()
    }

    private companion object {
        // Firebase treats a sign-in within about five minutes as recent enough to delete an account.
        val RECENT_SIGN_IN: Duration = Duration.ofMinutes(5)
    }
}
