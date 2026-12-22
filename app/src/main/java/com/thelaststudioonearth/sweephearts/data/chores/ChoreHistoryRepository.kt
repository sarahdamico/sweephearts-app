package com.thelaststudioonearth.sweephearts.data.chores

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.data.kids.SubmissionsRepository
import com.thelaststudioonearth.sweephearts.data.kids.closeAsDoneByParent
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.tasks.await
import java.time.Clock
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.Date
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** The kinds of history entry, as stored in `history.type`. */
enum class HistoryType(val stored: String) {
    Completed("completed"),
    Skipped("skipped"),
    Pushed("pushed"),
    DueNow("dueNow"),
    VacationMove("vacationMove"),
}

/** Enough about a recorded action to undo it. */
data class RecordedAction(
    val choreId: String,
    val entryId: String,
    val dueDateBefore: LocalDate,
    /** What happened, for the Undo bar: "Dishes done", "Dishes skipped", and so on. */
    val summary: String,
)

/**
 * Chore history: every completion, skip, and reschedule is an entry under the chore, written in the
 * same batch as its effect on the chore so the two can't disagree.
 */
class ChoreHistoryRepository(
    private val firestore: FirebaseFirestore = AppGraph.container.firestore,
    private val clock: Clock = AppGraph.container.clock,
) {
    private fun chore(householdId: String, choreId: String) =
        firestore.collection("households").document(householdId).collection("chores").document(choreId)

    /**
     * Records [type] for [chore] by [actor] and moves the chore to [newDueDate], or retires it when
     * that is null. [doneOn] is the day a completion happened.
     */
    suspend fun record(
        householdId: String,
        chore: HouseholdChore,
        type: HistoryType,
        actor: HouseholdMember,
        newDueDate: LocalDate?,
        summary: String,
        doneOn: LocalDate? = null,
    ): RecordedAction {
        val choreDocument = chore(householdId, chore.id)
        val entry = choreDocument.collection("history").document()
        // A kid's chore waiting for review is settled by what the parent just did, so the send closes.
        val pendingSends = SubmissionsRepository(firestore, clock).pendingFor(householdId, chore.id)
        firestore.batch().apply {
            set(entry, historyEntryFields(type, actor, chore.dueDate, newDueDate, doneOn))
            update(choreDocument, choreChange(newDueDate))
            pendingSends.forEach { closeAsDoneByParent(it, actor) }
        }.commit().await()
        return RecordedAction(chore.id, entry.id, chore.dueDate, summary)
    }

    /** The fields of a history entry, shared by every way a chore's occurrence gets recorded. */
    internal fun historyEntryFields(
        type: HistoryType,
        actor: HouseholdMember,
        dueDateBefore: LocalDate,
        dueDateAfter: LocalDate?,
        doneOn: LocalDate?,
    ): Map<String, Any?> = buildMap {
        put("type", type.stored)
        if (doneOn != null) put("doneOn", doneOn.toString())
        put("byUid", actor.uid)
        put("byName", actor.name)
        put("recordedAt", FieldValue.serverTimestamp())
        put("dueDateBefore", dueDateBefore.toString())
        put("dueDateAfter", dueDateAfter?.toString())
        put("expiresAt", Timestamp(Date.from(ZonedDateTime.now(clock).plusMonths(ChoresRepository.RETENTION_MONTHS).toInstant())))
    }

    /** The change to a chore when an occurrence moves it to [newDueDate], or retires it when that's null. */
    internal fun choreChange(newDueDate: LocalDate?): Map<String, Any> =
        if (newDueDate == null) mapOf("active" to false) else mapOf("dueDate" to newDueDate.toString(), "active" to true)

    /** The chore's history as the server has it, newest first. */
    fun history(householdId: String, choreId: String): Flow<List<HistoryEntry>> = callbackFlow {
        val registration = chore(householdId, choreId).collection("history")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                when {
                    error != null -> close(error)
                    snapshot != null && !snapshot.metadata.isFromCache -> trySend(
                        snapshot.documents.mapNotNull { entry ->
                            HistoryEntry.decode(entry.id, entry.data.orEmpty(), entry.getTimestamp("recordedAt")?.toDate()?.toInstant())
                        }.newestFirst(),
                    )
                }
            }
        awaitClose { registration.remove() }
    }

    /** The chore's whole history, read once from the server, for deciding what deleting an entry does. */
    suspend fun entries(householdId: String, choreId: String): List<HistoryEntry> =
        chore(householdId, choreId).collection("history").get(Source.SERVER).await().documents.mapNotNull { entry ->
            HistoryEntry.decode(entry.id, entry.data.orEmpty(), entry.getTimestamp("recordedAt")?.toDate()?.toInstant())
        }

    /**
     * Deletes [entry]. When [restoreChore] is true (the entry was the most recent), the chore is put
     * back to the due date it had before the entry, and made active again, in the same batch.
     */
    suspend fun deleteEntry(householdId: String, choreId: String, entry: HistoryEntry, restoreChore: Boolean) {
        val choreDocument = chore(householdId, choreId)
        firestore.batch().apply {
            delete(choreDocument.collection("history").document(entry.id))
            if (restoreChore) update(choreDocument, mapOf("dueDate" to entry.dueDateBefore.toString(), "active" to true))
        }.commit().await()
    }

    /** Deletes the entry [action] created and puts the chore back exactly as it was. */
    suspend fun undo(householdId: String, action: RecordedAction) {
        val choreDocument = chore(householdId, action.choreId)
        firestore.batch().apply {
            delete(choreDocument.collection("history").document(action.entryId))
            update(choreDocument, mapOf("dueDate" to action.dueDateBefore.toString(), "active" to true))
        }.commit().await()
    }
}
