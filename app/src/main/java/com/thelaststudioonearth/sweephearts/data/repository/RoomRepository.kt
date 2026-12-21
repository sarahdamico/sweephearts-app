package com.thelaststudioonearth.sweephearts.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.thelaststudioonearth.sweephearts.data.model.Room
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class RoomRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance().apply {
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
            .build()
    }
) {
    private val roomsCollection = firestore.collection("rooms")

    fun getRooms(): Flow<List<Room>> = callbackFlow {
        val listener = roomsCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val rooms = snapshot.documents.mapNotNull { doc ->
                    val room = doc.toObject(Room::class.java)
                    room?.copy(id = doc.id)
                }
                trySend(rooms)
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun addRoom(room: Room): String {
        val docRef = if (room.id.isBlank()) {
            roomsCollection.document()
        } else {
            roomsCollection.document(room.id)
        }
        val roomWithId = room.copy(id = docRef.id)
        docRef.set(roomWithId).await()
        return docRef.id
    }

    suspend fun updateRoom(room: Room) {
        if (room.id.isNotBlank()) {
            roomsCollection.document(room.id).set(room).await()
        }
    }

    suspend fun deleteRoom(roomId: String) {
        if (roomId.isNotBlank()) {
            roomsCollection.document(roomId).delete().await()
        }
    }
}
