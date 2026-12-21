package com.thelaststudioonearth.sweephearts.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.thelaststudioonearth.sweephearts.data.model.ShoppingItem
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ShoppingRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance().apply {
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
            .build()
    }
) {
    private val shoppingCollection = firestore.collection("shopping_items")

    fun getShoppingItems(): Flow<List<ShoppingItem>> = callbackFlow {
        val listener = shoppingCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val items = snapshot.documents.mapNotNull { doc ->
                    val item = doc.toObject(ShoppingItem::class.java)
                    item?.copy(id = doc.id)
                }
                trySend(items)
            }
        }
        awaitClose { listener.remove() }
    }

    suspend fun addItem(item: ShoppingItem) {
        val docRef = if (item.id.isBlank()) {
            shoppingCollection.document()
        } else {
            shoppingCollection.document(item.id)
        }
        val itemWithId = item.copy(id = docRef.id)
        docRef.set(itemWithId).await()
    }

    suspend fun updateItem(item: ShoppingItem) {
        if (item.id.isNotBlank()) {
            shoppingCollection.document(item.id).set(item).await()
        }
    }

    suspend fun updateItemCompletion(itemId: String, isCompleted: Boolean) {
        if (itemId.isNotBlank()) {
            shoppingCollection.document(itemId).update("isCompleted", isCompleted).await()
        }
    }

    suspend fun deleteItem(itemId: String) {
        if (itemId.isNotBlank()) {
            shoppingCollection.document(itemId).delete().await()
        }
    }
}
