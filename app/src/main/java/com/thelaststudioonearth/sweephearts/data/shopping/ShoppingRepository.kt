package com.thelaststudioonearth.sweephearts.data.shopping

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.data.chores.ChoresRepository
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Clock
import java.time.ZonedDateTime
import java.util.Date

/** Thrown when starting a trip that another member started first. */
class TripInProgress(val shopperName: String) : IllegalStateException("$shopperName is already shopping")

/** A household's stores and shopping items, as docs/data-model.md stores them. */
class ShoppingRepository(
    private val firestore: FirebaseFirestore = AppGraph.container.firestore,
    private val clock: Clock = AppGraph.container.clock,
) {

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

    /** Starts a trip with [shopper] as the shopper. Fails with [TripInProgress] if someone else got there first. */
    suspend fun startTrip(householdId: String, shopper: HouseholdMember) {
        val household = household(householdId)
        firestore.runTransaction { transaction ->
            @Suppress("UNCHECKED_CAST")
            val current = transaction.get(household).get("shoppingTrip") as? Map<String, Any?>
            if (current != null) throw TripInProgress(current["byName"] as? String ?: "Someone")
            transaction.update(household, "shoppingTrip", tripFields(shopper))
        }.await()
    }

    /** Makes [shopper] the shopper of a trip someone else started, keeping what's checked. */
    suspend fun takeOverTrip(householdId: String, shopper: HouseholdMember) {
        household(householdId).update("shoppingTrip", tripFields(shopper)).await()
    }

    suspend fun setChecked(householdId: String, itemId: String, checked: Boolean) {
        itemsCollection(householdId).document(itemId).update("checked", checked).await()
    }

    /**
     * Deletes the checked items, ends [shopper]'s trip, and keeps a record of it if there's anything
     * to record, together. Fails if the trip has already ended or someone else has taken it over, so
     * one trip can't be recorded twice.
     */
    suspend fun finishTrip(householdId: String, shopper: HouseholdMember, checkedItemIds: List<String>, bought: List<BoughtItem>, totalCents: Long?) {
        val household = household(householdId)
        val record = household.collection("shoppingTrips").document()
        val now = ZonedDateTime.now(clock)
        firestore.runTransaction { transaction ->
            val trip = transaction.get(household).get("shoppingTrip") as? Map<*, *>
            check(trip?.get("byUid") == shopper.uid) { "The trip is no longer ${shopper.name}'s to finish" }
            checkedItemIds.forEach { transaction.delete(itemsCollection(householdId).document(it)) }
            transaction.update(household, "shoppingTrip", null)
            if (isWorthRecording(bought, totalCents)) {
                transaction.set(
                    record,
                    mapOf(
                        "boughtOn" to now.toLocalDate().toString(),
                        "items" to bought.map { mapOf("name" to it.name, "storeName" to it.storeName) },
                        "totalCents" to totalCents,
                        "byUid" to shopper.uid,
                        "byName" to shopper.name,
                        "startedAt" to trip?.get("startedAt"),
                        "finishedAt" to FieldValue.serverTimestamp(),
                        "expiresAt" to Timestamp(Date.from(now.plusMonths(ChoresRepository.RETENTION_MONTHS).toInstant())),
                    ),
                )
            }
        }.await()
    }

    /** Every finished trip still kept, read once from the server. */
    suspend fun finishedTrips(householdId: String): List<FinishedTrip> =
        household(householdId).collection("shoppingTrips").get(Source.SERVER).await().documents.mapNotNull { trip ->
            FinishedTrip.decode(
                trip.id,
                trip.data.orEmpty(),
                startedAt = trip.getTimestamp("startedAt")?.toDate()?.toInstant(),
                finishedAt = trip.getTimestamp("finishedAt")?.toDate()?.toInstant(),
            )
        }

    private fun tripFields(shopper: HouseholdMember) =
        mapOf("byUid" to shopper.uid, "byName" to shopper.name, "startedAt" to FieldValue.serverTimestamp())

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
