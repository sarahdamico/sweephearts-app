package com.thelaststudioonearth.sweephearts.data.user

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** A person's profile, stored in `users/{uid}`. */
data class UserProfile(
    val name: String?,
    val householdIds: List<String>,
    val currentHouseholdId: String?,
)

class UserRepository(private val firestore: FirebaseFirestore = AppGraph.container.firestore) {

    private fun userDocument(uid: String) = firestore.collection("users").document(uid)

    /**
     * The profile as the server has it, or null when the document doesn't exist. Snapshots served
     * from the local cache are skipped: offline, the cache would claim the profile is missing and
     * send a returning user back to the name step.
     */
    fun profile(uid: String): Flow<UserProfile?> = callbackFlow {
        val registration = userDocument(uid).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            when {
                error != null -> close(error)
                // A write still on its way (joining a household, say) isn't shown until the server has it,
                // so nothing acts on a household the rules don't yet let this person see.
                snapshot != null && !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites() ->
                    trySend(snapshot.toUserProfile())
            }
        }
        awaitClose { registration.remove() }
    }

    /** Sets the user's name, creating their profile if this is their first time. */
    suspend fun saveName(uid: String, name: String) {
        val document = userDocument(uid)
        firestore.runTransaction { transaction ->
            if (transaction.get(document).exists()) {
                transaction.update(document, "name", name)
            } else {
                transaction.set(
                    document,
                    mapOf(
                        "name" to name,
                        "householdIds" to emptyList<String>(),
                        "currentHouseholdId" to null,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
        }.await()
    }

    /**
     * Changes the user's name on their profile and on their member entry in every household, in one
     * batch, so other members see the new name everywhere at once.
     */
    suspend fun rename(uid: String, name: String, householdIds: List<String>) {
        firestore.batch().apply {
            update(userDocument(uid), "name", name)
            householdIds.forEach { householdId ->
                update(firestore.collection("households").document(householdId), FieldPath.of("members", uid, "name"), name)
            }
        }.commit().await()
    }

    private fun DocumentSnapshot.toUserProfile(): UserProfile? {
        if (!exists()) return null
        @Suppress("UNCHECKED_CAST")
        val householdIds = (get("householdIds") as? List<String>).orEmpty()
        return UserProfile(
            name = getString("name"),
            householdIds = householdIds,
            currentHouseholdId = getString("currentHouseholdId"),
        )
    }
}
