package com.thelaststudioonearth.sweephearts.data.repository

import android.util.Log
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.thelaststudioonearth.sweephearts.data.model.ShoppingItem
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.tasks.await

class ShoppingRepository(
    private val firestore: FirebaseFirestore = AppGraph.container.firestore
) {
    private val currentHousehold: StateFlow<String?> = AppGraph.container.currentHousehold

    // Written for the original top-level collections, these now read and write the household being
    // viewed, which is what the security rules allow. The feature rewrites replace them entirely.
    private fun shoppingCollection(): CollectionReference {
        val householdId = checkNotNull(currentHousehold.value) { "No household is being viewed" }
        return firestore.collection("households").document(householdId).collection("shoppingItems")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun getShoppingItems(): Flow<List<ShoppingItem>> = currentHousehold.filterNotNull().flatMapLatest { householdId ->
        listen(firestore.collection("households").document(householdId).collection("shoppingItems"))
    }

    private fun listen(collection: CollectionReference): Flow<List<ShoppingItem>> = callbackFlow {
        val listener = collection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val items = snapshot.documents.mapNotNull { doc ->
                    // Documents written in the newer data model don't always fit this older class,
                    // so skip any that can't be read instead of failing the whole list.
                    runCatching { doc.toObject(ShoppingItem::class.java)?.copy(id = doc.id) }
                        .onFailure { Log.w("SweepHearts", "Skipping unreadable document ${doc.reference.path}", it) }
                        .getOrNull()
                }
                trySend(items)
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun addItem(item: ShoppingItem) {
        val docRef = if (item.id.isBlank()) {
            shoppingCollection().document()
        } else {
            shoppingCollection().document(item.id)
        }
        val itemWithId = item.copy(id = docRef.id)
        docRef.set(itemWithId).await()
    }

    suspend fun updateItem(item: ShoppingItem) {
        if (item.id.isNotBlank()) {
            shoppingCollection().document(item.id).set(item).await()
        }
    }

    suspend fun updateItemCompletion(itemId: String, isCompleted: Boolean) {
        if (itemId.isNotBlank()) {
            shoppingCollection().document(itemId).update("isCompleted", isCompleted).await()
        }
    }

    suspend fun deleteItem(itemId: String) {
        if (itemId.isNotBlank()) {
            shoppingCollection().document(itemId).delete().await()
        }
    }
}
