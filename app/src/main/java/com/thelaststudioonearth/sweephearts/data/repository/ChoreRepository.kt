package com.thelaststudioonearth.sweephearts.data.repository

import android.util.Log
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.thelaststudioonearth.sweephearts.data.model.Chore
import com.thelaststudioonearth.sweephearts.di.AppGraph
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.tasks.await

class ChoreRepository(
    private val firestore: FirebaseFirestore = AppGraph.container.firestore,
    private val clock: Clock = AppGraph.container.clock,
) {
    private val currentHousehold: StateFlow<String?> = AppGraph.container.currentHousehold

    // Written for the original top-level collections, these now read and write the household being
    // viewed, which is what the security rules allow. The feature rewrites replace them entirely.
    private fun choresCollection(): CollectionReference {
        val householdId = checkNotNull(currentHousehold.value) { "No household is being viewed" }
        return firestore.collection("households").document(householdId).collection("chores")
    }

    companion object {
        const val ONE_YEAR_MS = 365L * 24L * 60L * 60L * 1000L
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun getChores(): Flow<List<Chore>> = currentHousehold.filterNotNull().flatMapLatest { householdId ->
        listen(firestore.collection("households").document(householdId).collection("chores"))
    }

    private fun listen(collection: CollectionReference): Flow<List<Chore>> = callbackFlow {
        val listener = collection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val now = clock.millis()
                val chores = snapshot.documents.mapNotNull { doc ->
                    // Documents written in the newer data model don't always fit this older class,
                    // so skip any that can't be read instead of failing the whole list.
                    runCatching { doc.toObject(Chore::class.java)?.copy(id = doc.id) }
                        .onFailure { Log.w("SweepHearts", "Skipping unreadable document ${doc.reference.path}", it) }
                        .getOrNull()
                }

                // 1-Year Retention Auto-Delete check
                chores.filter { it.isArchived && it.completedAt > 0L && (now - it.completedAt > ONE_YEAR_MS) }
                    .forEach { expiredChore ->
                        if (expiredChore.id.isNotBlank()) {
                            collection.document(expiredChore.id).delete()
                        }
                    }

                // Send active non-expired chores to flow
                val validChores = chores.filter { !(it.isArchived && it.completedAt > 0L && (now - it.completedAt > ONE_YEAR_MS)) }
                trySend(validChores)
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun addChore(chore: Chore) {
        val docRef = if (chore.id.isBlank()) {
            choresCollection().document()
        } else {
            choresCollection().document(chore.id)
        }
        val choreWithId = chore.copy(id = docRef.id)
        docRef.set(choreWithId).await()
    }

    suspend fun updateChore(chore: Chore) {
        if (chore.id.isNotBlank()) {
            choresCollection().document(chore.id).set(chore).await()
        }
    }

    suspend fun archiveChore(chore: Chore) {
        if (chore.id.isNotBlank()) {
            val archivedChore = chore.copy(
                isCompleted = true,
                isArchived = true,
                completedAt = if (chore.completedAt > 0L) chore.completedAt else clock.millis()
            )
            choresCollection().document(chore.id).set(archivedChore).await()
        }
    }

    suspend fun restoreChore(chore: Chore) {
        if (chore.id.isNotBlank()) {
            val restoredChore = chore.copy(
                isCompleted = false,
                isArchived = false,
                completedAt = 0L
            )
            choresCollection().document(chore.id).set(restoredChore).await()
        }
    }

    suspend fun deleteChorePermanently(choreId: String) {
        if (choreId.isNotBlank()) {
            choresCollection().document(choreId).delete().await()
        }
    }
}
