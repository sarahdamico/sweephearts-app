package com.thelaststudioonearth.sweephearts.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.thelaststudioonearth.sweephearts.data.model.Store
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class StoreRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance().apply {
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
            .build()
    }
) {
    private val storesCollection = firestore.collection("stores")

    fun getStores(): Flow<List<Store>> = callbackFlow {
        val listener = storesCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val stores = snapshot.documents.mapNotNull { doc ->
                    val store = doc.toObject(Store::class.java)
                    store?.copy(id = doc.id)
                }
                trySend(stores)
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun addStore(store: Store): String {
        val docRef = if (store.id.isBlank()) {
            storesCollection.document()
        } else {
            storesCollection.document(store.id)
        }
        val storeWithId = store.copy(id = docRef.id)
        docRef.set(storeWithId).await()
        return docRef.id
    }

    suspend fun updateStore(store: Store) {
        if (store.id.isNotBlank()) {
            storesCollection.document(store.id).set(store).await()
        }
    }

    suspend fun deleteStore(storeId: String) {
        if (storeId.isNotBlank()) {
            storesCollection.document(storeId).delete().await()
        }
    }
}
