package com.thelaststudioonearth.sweephearts.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.thelaststudioonearth.sweephearts.data.model.Chore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ChoreRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance().apply {
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
            .build()
    }
) {
    private val choresCollection = firestore.collection("chores")

    companion object {
        const val ONE_YEAR_MS = 365L * 24L * 60L * 60L * 1000L
    }

    fun getChores(): Flow<List<Chore>> = callbackFlow {
        val listener = choresCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val now = System.currentTimeMillis()
                val chores = snapshot.documents.mapNotNull { doc ->
                    val chore = doc.toObject(Chore::class.java)
                    chore?.copy(id = doc.id)
                }

                // 1-Year Retention Auto-Delete check
                chores.filter { it.isArchived && it.completedAt > 0L && (now - it.completedAt > ONE_YEAR_MS) }
                    .forEach { expiredChore ->
                        if (expiredChore.id.isNotBlank()) {
                            choresCollection.document(expiredChore.id).delete()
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
            choresCollection.document()
        } else {
            choresCollection.document(chore.id)
        }
        val choreWithId = chore.copy(id = docRef.id)
        docRef.set(choreWithId).await()
    }

    suspend fun updateChore(chore: Chore) {
        if (chore.id.isNotBlank()) {
            choresCollection.document(chore.id).set(chore).await()
        }
    }

    suspend fun archiveChore(chore: Chore) {
        if (chore.id.isNotBlank()) {
            val archivedChore = chore.copy(
                isCompleted = true,
                isArchived = true,
                completedAt = if (chore.completedAt > 0L) chore.completedAt else System.currentTimeMillis()
            )
            choresCollection.document(chore.id).set(archivedChore).await()
        }
    }

    suspend fun restoreChore(chore: Chore) {
        if (chore.id.isNotBlank()) {
            val restoredChore = chore.copy(
                isCompleted = false,
                isArchived = false,
                completedAt = 0L
            )
            choresCollection.document(chore.id).set(restoredChore).await()
        }
    }

    suspend fun deleteChorePermanently(choreId: String) {
        if (choreId.isNotBlank()) {
            choresCollection.document(choreId).delete().await()
        }
    }
}
