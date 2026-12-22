package com.thelaststudioonearth.sweephearts.data.chores

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import com.thelaststudioonearth.sweephearts.di.AppGraph
import com.thelaststudioonearth.sweephearts.schedule.VacationChoice
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Clock
import java.time.ZonedDateTime
import java.util.Date

/** A household's chores and rooms, as docs/data-model.md stores them. */
class ChoresRepository(
    private val firestore: FirebaseFirestore = AppGraph.container.firestore,
    private val clock: Clock = AppGraph.container.clock,
) {
    private fun household(householdId: String) = firestore.collection("households").document(householdId)
    private fun choresCollection(householdId: String) = household(householdId).collection("chores")
    private fun roomsCollection(householdId: String) = household(householdId).collection("rooms")

    /** Every chore that hasn't been deleted, as the server has them. */
    fun chores(householdId: String): Flow<List<HouseholdChore>> = callbackFlow {
        val registration = choresCollection(householdId).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            when {
                error != null -> close(error)
                snapshot != null && !snapshot.metadata.isFromCache ->
                    trySend(snapshot.documents.mapNotNull { ChoreDocument.decode(it.id, it.data.orEmpty()) })
            }
        }
        awaitClose { registration.remove() }
    }

    /**
     * The chores assigned to [uid], as the server has them. A kid may read only these, so a kid's
     * screens must ask for exactly this set.
     */
    fun choresAssignedTo(householdId: String, uid: String): Flow<List<HouseholdChore>> = callbackFlow {
        val registration = choresCollection(householdId).whereEqualTo("assignedTo", uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                when {
                    error != null -> close(error)
                    snapshot != null && !snapshot.metadata.isFromCache ->
                        trySend(snapshot.documents.mapNotNull { ChoreDocument.decode(it.id, it.data.orEmpty()) })
                }
            }
        awaitClose { registration.remove() }
    }

    fun rooms(householdId: String): Flow<List<HouseholdRoom>> = callbackFlow {
        val registration = roomsCollection(householdId).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            when {
                error != null -> close(error)
                snapshot != null && !snapshot.metadata.isFromCache -> trySend(
                    snapshot.documents.mapNotNull { room -> room.getString("name")?.let { HouseholdRoom(room.id, it) } },
                )
            }
        }
        awaitClose { registration.remove() }
    }

    /**
     * Creates a chore. [vacationChoices] holds the household's answer, by vacation id, for each
     * upcoming vacation the chore has an occurrence inside; they're saved with the chore.
     */
    suspend fun create(householdId: String, draft: ChoreDraft, createdBy: String, vacationChoices: Map<String, VacationChoice> = emptyMap()): String {
        val chore = choresCollection(householdId).document()
        firestore.batch().apply {
            set(
                chore,
                ChoreDocument.encodeDraft(draft) + mapOf(
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "createdBy" to createdBy,
                ),
            )
            saveVacationChoices(householdId, chore.id, vacationChoices)
        }.commit().await()
        return chore.id
    }

    /** Saves an edit. An edited chore is active again, since its schedule or due date was just set. */
    suspend fun update(householdId: String, choreId: String, draft: ChoreDraft, vacationChoices: Map<String, VacationChoice> = emptyMap()) {
        firestore.batch().apply {
            update(choresCollection(householdId).document(choreId), ChoreDocument.encodeDraft(draft) + ("active" to true))
            saveVacationChoices(householdId, choreId, vacationChoices)
        }.commit().await()
    }

    private fun WriteBatch.saveVacationChoices(householdId: String, choreId: String, choices: Map<String, VacationChoice>) {
        choices.forEach { (vacationId, choice) ->
            update(household(householdId).collection("vacations").document(vacationId), FieldPath.of("choices", choreId), choice.stored)
        }
    }

    /**
     * Hides the chore everywhere for good. The document and its history stay for the year-end review
     * until the daily cleanup removes them [RETENTION_MONTHS] months later.
     */
    suspend fun delete(householdId: String, choreId: String) {
        choresCollection(householdId).document(choreId).update(deletionFields()).await()
    }

    /** The fields that mark a chore deleted as of now, for writing in a batch with other changes. */
    fun deletionFields(): Map<String, Any> {
        val now = ZonedDateTime.now(clock)
        return mapOf(
            "deletedAt" to Timestamp(Date.from(now.toInstant())),
            "expiresAt" to Timestamp(Date.from(now.plusMonths(RETENTION_MONTHS).toInstant())),
        )
    }

    suspend fun addRoom(householdId: String, name: String): String {
        val room = roomsCollection(householdId).document()
        room.set(mapOf("name" to name)).await()
        return room.id
    }

    suspend fun renameRoom(householdId: String, roomId: String, name: String) {
        roomsCollection(householdId).document(roomId).update("name", name).await()
    }

    /** Deletes the room and moves its chores to No room, together. */
    suspend fun deleteRoom(householdId: String, roomId: String) {
        val choresInRoom = choresCollection(householdId).whereEqualTo("roomId", roomId).get(Source.SERVER).await()
        firestore.batch().apply {
            choresInRoom.documents.forEach { update(it.reference, "roomId", null) }
            delete(roomsCollection(householdId).document(roomId))
        }.commit().await()
    }

    companion object {
        const val RETENTION_MONTHS = 18L
    }
}
