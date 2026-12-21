package com.thelaststudioonearth.sweephearts.data.repository

import android.util.Log
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.thelaststudioonearth.sweephearts.data.model.Store
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.tasks.await

class StoreRepository(
    private val firestore: FirebaseFirestore = AppGraph.container.firestore
) {
    private val currentHousehold: StateFlow<String?> = AppGraph.container.currentHousehold

    // Written for the original top-level collections, these now read and write the household being
    // viewed, which is what the security rules allow. The feature rewrites replace them entirely.
    private fun storesCollection(): CollectionReference {
        val householdId = checkNotNull(currentHousehold.value) { "No household is being viewed" }
        return firestore.collection("households").document(householdId).collection("stores")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun getStores(): Flow<List<Store>> = currentHousehold.filterNotNull().flatMapLatest { householdId ->
        listen(firestore.collection("households").document(householdId).collection("stores"))
    }

    private fun listen(collection: CollectionReference): Flow<List<Store>> = callbackFlow {
        val listener = collection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val stores = snapshot.documents.mapNotNull { doc ->
                    // Documents written in the newer data model don't always fit this older class,
                    // so skip any that can't be read instead of failing the whole list.
                    runCatching { doc.toObject(Store::class.java)?.copy(id = doc.id) }
                        .onFailure { Log.w("SweepHearts", "Skipping unreadable document ${doc.reference.path}", it) }
                        .getOrNull()
                }
                trySend(stores)
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun addStore(store: Store): String {
        val docRef = if (store.id.isBlank()) {
            storesCollection().document()
        } else {
            storesCollection().document(store.id)
        }
        val storeWithId = store.copy(id = docRef.id)
        docRef.set(storeWithId).await()
        return docRef.id
    }

    suspend fun updateStore(store: Store) {
        if (store.id.isNotBlank()) {
            storesCollection().document(store.id).set(store).await()
        }
    }

    suspend fun deleteStore(storeId: String) {
        if (storeId.isNotBlank()) {
            storesCollection().document(storeId).delete().await()
        }
    }
}
