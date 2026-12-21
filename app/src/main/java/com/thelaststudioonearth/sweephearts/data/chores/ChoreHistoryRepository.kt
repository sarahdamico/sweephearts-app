package com.thelaststudioonearth.sweephearts.data.chores

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.tasks.await
import java.time.Clock
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.Date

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
        val now = ZonedDateTime.now(clock)
        val fields = buildMap<String, Any?> {
            put("type", type.stored)
            if (doneOn != null) put("doneOn", doneOn.toString())
            put("byUid", actor.uid)
            put("byName", actor.name)
            put("recordedAt", FieldValue.serverTimestamp())
            put("dueDateBefore", chore.dueDate.toString())
            put("dueDateAfter", newDueDate?.toString())
            put("expiresAt", Timestamp(Date.from(now.plusMonths(ChoresRepository.RETENTION_MONTHS).toInstant())))
        }
        val choreChange: Map<String, Any> =
            if (newDueDate == null) mapOf("active" to false) else mapOf("dueDate" to newDueDate.toString(), "active" to true)
        firestore.batch().apply {
            set(entry, fields)
            update(choreDocument, choreChange)
        }.commit().await()
        return RecordedAction(chore.id, entry.id, chore.dueDate, summary)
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
