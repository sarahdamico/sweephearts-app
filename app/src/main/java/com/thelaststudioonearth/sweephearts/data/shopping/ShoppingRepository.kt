package com.thelaststudioonearth.sweephearts.data.shopping

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** A household's stores and shopping items, as docs/data-model.md stores them. */
class ShoppingRepository(private val firestore: FirebaseFirestore = AppGraph.container.firestore) {

    private fun household(householdId: String) = firestore.collection("households").document(householdId)
    private fun storesCollection(householdId: String) = household(householdId).collection("stores")
    private fun itemsCollection(householdId: String) = household(householdId).collection("shoppingItems")

    fun stores(householdId: String): Flow<List<ShoppingStore>> = callbackFlow {
        val registration = storesCollection(householdId).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            when {
                error != null -> close(error)
                snapshot != null && !snapshot.metadata.isFromCache ->
                    trySend(snapshot.documents.mapNotNull { store -> store.getString("name")?.let { ShoppingStore(store.id, it) } })
            }
        }
        awaitClose { registration.remove() }
    }

    fun items(householdId: String): Flow<List<ShoppingListItem>> = callbackFlow {
        val registration = itemsCollection(householdId).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            when {
                error != null -> close(error)
                snapshot != null && !snapshot.metadata.isFromCache -> trySend(
                    snapshot.documents.mapNotNull { item ->
                        val name = item.getString("name") ?: return@mapNotNull null
                        ShoppingListItem(
                            id = item.id,
                            name = name,
                            storeId = item.getString("storeId"),
                            position = item.getDouble("position") ?: 0.0,
                            checked = item.getBoolean("checked") ?: false,
                        )
                    },
                )
            }
        }
        awaitClose { registration.remove() }
    }

    suspend fun addItem(householdId: String, name: String, storeId: String?, position: Double, createdBy: String) {
        itemsCollection(householdId).document().set(
            mapOf(
                "name" to name,
                "storeId" to storeId,
                "position" to position,
                "checked" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "createdBy" to createdBy,
            ),
        ).await()
    }

    suspend fun renameItem(householdId: String, itemId: String, name: String) {
        itemsCollection(householdId).document(itemId).update("name", name).await()
    }

    /** Moves the item to [storeId] (null for Any store) at [position]; also used to reorder within a store. */
    suspend fun moveItem(householdId: String, itemId: String, storeId: String?, position: Double) {
        itemsCollection(householdId).document(itemId).update(mapOf("storeId" to storeId, "position" to position)).await()
    }

    suspend fun deleteItem(householdId: String, itemId: String) {
        itemsCollection(householdId).document(itemId).delete().await()
    }

    suspend fun addStore(householdId: String, name: String): String {
        val store = storesCollection(householdId).document()
        store.set(mapOf("name" to name)).await()
        return store.id
    }

    suspend fun renameStore(householdId: String, storeId: String, name: String) {
        storesCollection(householdId).document(storeId).update("name", name).await()
    }

    /** Deletes the store and moves its items, in their order, to the end of Any store, together. */
    suspend fun deleteStore(householdId: String, storeId: String) {
        val items = itemsCollection(householdId).get(Source.SERVER).await().documents
        val storeItems = items.filter { it.getString("storeId") == storeId }.sortedBy { it.getDouble("position") ?: 0.0 }
        var position = items.filter { it.getString("storeId") == null }.maxOfOrNull { it.getDouble("position") ?: 0.0 }
        firestore.batch().apply {
            storeItems.forEach { item ->
                position = positionBetween(position, null)
                update(item.reference, mapOf("storeId" to null, "position" to position))
            }
            delete(storesCollection(householdId).document(storeId))
        }.commit().await()
    }
}
