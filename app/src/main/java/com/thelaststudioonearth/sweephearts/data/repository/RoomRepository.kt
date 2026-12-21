package com.thelaststudioonearth.sweephearts.data.repository

import android.util.Log
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.thelaststudioonearth.sweephearts.data.model.Room
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.tasks.await

class RoomRepository(
    private val firestore: FirebaseFirestore = AppGraph.container.firestore
) {
    private val currentHousehold: StateFlow<String?> = AppGraph.container.currentHousehold

    // Written for the original top-level collections, these now read and write the household being
    // viewed, which is what the security rules allow. The feature rewrites replace them entirely.
    private fun roomsCollection(): CollectionReference {
        val householdId = checkNotNull(currentHousehold.value) { "No household is being viewed" }
        return firestore.collection("households").document(householdId).collection("rooms")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun getRooms(): Flow<List<Room>> = currentHousehold.filterNotNull().flatMapLatest { householdId ->
        listen(firestore.collection("households").document(householdId).collection("rooms"))
    }

    private fun listen(collection: CollectionReference): Flow<List<Room>> = callbackFlow {
        val listener = collection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val rooms = snapshot.documents.mapNotNull { doc ->
                    // Documents written in the newer data model don't always fit this older class,
                    // so skip any that can't be read instead of failing the whole list.
                    runCatching { doc.toObject(Room::class.java)?.copy(id = doc.id) }
                        .onFailure { Log.w("SweepHearts", "Skipping unreadable document ${doc.reference.path}", it) }
                        .getOrNull()
                }
                trySend(rooms)
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun addRoom(room: Room): String {
        val docRef = if (room.id.isBlank()) {
            roomsCollection().document()
        } else {
            roomsCollection().document(room.id)
        }
        val roomWithId = room.copy(id = docRef.id)
        docRef.set(roomWithId).await()
        return docRef.id
    }

    suspend fun updateRoom(room: Room) {
        if (room.id.isNotBlank()) {
            roomsCollection().document(room.id).set(room).await()
        }
    }

    suspend fun deleteRoom(roomId: String) {
        if (roomId.isNotBlank()) {
            roomsCollection().document(roomId).delete().await()
        }
    }
}
