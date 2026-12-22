package com.thelaststudioonearth.sweephearts.data.kids

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Instant

/**
 * When a kid last opened Messages in each household, kept in their own `users/{uid}` as
 * `kidMessagesSeenAt.{householdId}`, so marking them seen needs nothing more than writing to it.
 */
class MessagesSeenRepository(private val firestore: FirebaseFirestore = AppGraph.container.firestore) {
    private fun user(uid: String) = firestore.collection("users").document(uid)

    /** When [uid] last opened Messages in [householdId], or null if never. */
    fun seenAt(uid: String, householdId: String): Flow<Instant?> = callbackFlow {
        val registration = user(uid).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            when {
                error != null -> close(error)
                snapshot != null && !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites() ->
                    trySend((snapshot.get(FieldPath.of("kidMessagesSeenAt", householdId)) as? Timestamp)?.toDate()?.toInstant())
            }
        }
        awaitClose { registration.remove() }
    }

    suspend fun markSeen(uid: String, householdId: String) {
        user(uid).update(FieldPath.of("kidMessagesSeenAt", householdId), FieldValue.serverTimestamp()).await()
    }
}