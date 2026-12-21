package com.thelaststudioonearth.sweephearts.data.vacations

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.WriteBatch
import com.thelaststudioonearth.sweephearts.data.chores.ChoresRepository
import com.thelaststudioonearth.sweephearts.data.chores.HistoryType
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.di.AppGraph
import com.thelaststudioonearth.sweephearts.schedule.VacationChoice
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Clock
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.Date

/** A household's vacations, and the chore moves that come with them. */
class VacationsRepository(
    private val firestore: FirebaseFirestore = AppGraph.container.firestore,
    private val clock: Clock = AppGraph.container.clock,
) {
    private fun household(householdId: String) = firestore.collection("households").document(householdId)
    private fun vacationsCollection(householdId: String) = household(householdId).collection("vacations")
    private fun chore(householdId: String, choreId: String) = household(householdId).collection("chores").document(choreId)

    fun vacations(householdId: String): Flow<List<HouseholdVacation>> = callbackFlow {
        val registration = vacationsCollection(householdId).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            when {
                error != null -> close(error)
                snapshot != null && !snapshot.metadata.isFromCache ->
                    trySend(snapshot.documents.mapNotNull { it.toVacation() }.sortedBy { it.start })
            }
        }
        awaitClose { registration.remove() }
    }

    /**
     * Saves a vacation and applies its moves together: every planned chore whose due date changes is
     * moved (or retired) and gets a vacationMove history entry.
     */
    suspend fun create(householdId: String, name: String, start: LocalDate, end: LocalDate, plan: List<PlannedChore>, actor: HouseholdMember) {
        firestore.batch().apply { writeVacation(householdId, vacationsCollection(householdId).document(), name, start, end, plan, actor) }.commit().await()
    }

    /**
     * Rewrites [replacing] with new details in one write: its moves are undone and the new plan's are
     * applied, so a failure can't leave the household with neither. The vacation keeps its ID. [plan]
     * must be planned from the chores as they'll be once [replacing]'s moves are undone.
     */
    suspend fun replace(
        householdId: String,
        replacing: HouseholdVacation,
        chores: List<HouseholdChore>,
        name: String,
        start: LocalDate,
        end: LocalDate,
        plan: List<PlannedChore>,
        actor: HouseholdMember,
    ) {
        firestore.batch().apply {
            undoMoves(householdId, replacing, chores) { it }
            writeVacation(householdId, vacationsCollection(householdId).document(replacing.id), name, start, end, plan, actor)
        }.commit().await()
    }

    // Sets the whole document, so a rewritten vacation keeps none of its old moves or choices.
    private fun WriteBatch.writeVacation(
        householdId: String,
        vacation: DocumentReference,
        name: String,
        start: LocalDate,
        end: LocalDate,
        plan: List<PlannedChore>,
        actor: HouseholdMember,
    ) {
        val expiresAt = Timestamp(Date.from(ZonedDateTime.now(clock).plusMonths(ChoresRepository.RETENTION_MONTHS).toInstant()))
        val choices = mutableMapOf<String, String>()
        val originals = mutableMapOf<String, String>()
        val moved = mutableMapOf<String, String>()
        val entries = mutableMapOf<String, String>()
        plan.forEach { planned ->
            val choice = checkNotNull(planned.choice) { "${planned.chore.name} has no vacation choice yet" }
            choices[planned.chore.id] = choice.stored
            val newDue = planned.newDueDate(start, end)
            if (newDue == planned.chore.dueDate) return@forEach
            val choreDocument = chore(householdId, planned.chore.id)
            val entry = choreDocument.collection("history").document()
            originals[planned.chore.id] = planned.chore.dueDate.toString()
            newDue?.let { moved[planned.chore.id] = it.toString() }
            entries[planned.chore.id] = entry.id
            set(
                entry,
                mapOf(
                    "type" to HistoryType.VacationMove.stored,
                    "vacationId" to vacation.id,
                    "byUid" to actor.uid,
                    "byName" to actor.name,
                    "recordedAt" to FieldValue.serverTimestamp(),
                    "dueDateBefore" to planned.chore.dueDate.toString(),
                    "dueDateAfter" to newDue?.toString(),
                    "expiresAt" to expiresAt,
                ),
            )
            update(choreDocument, if (newDue == null) mapOf("active" to false) else mapOf("dueDate" to newDue.toString(), "active" to true))
        }
        set(
            vacation,
            mapOf(
                "name" to name,
                "startDate" to start.toString(),
                "endDate" to end.toString(),
                "choices" to choices,
                "originalDueDates" to originals,
                "movedDueDates" to moved,
                "moveEntryIds" to entries,
                "createdAt" to FieldValue.serverTimestamp(),
                "createdBy" to actor.uid,
            ),
        )
    }

    /**
     * Cancels an upcoming vacation, undoing its moves for chores still where it put them; a chore
     * someone has since done or moved keeps its newer state.
     */
    suspend fun cancel(householdId: String, vacation: HouseholdVacation, chores: List<HouseholdChore>) {
        firestore.batch().apply {
            undoMoves(householdId, vacation, chores) { it }
            delete(vacationsCollection(householdId).document(vacation.id))
        }.commit().await()
    }

    /**
     * Ends a vacation in progress today: it keeps the days already passed, and chores it moved past
     * today come due as they would have without it (today at the latest).
     */
    suspend fun endEarly(householdId: String, vacation: HouseholdVacation, chores: List<HouseholdChore>, today: LocalDate) {
        firestore.batch().apply {
            undoMoves(householdId, vacation, chores) { original -> maxOf(original, today) }
            update(vacationsCollection(householdId).document(vacation.id), "endDate", today.minusDays(1).toString())
        }.commit().await()
    }

    private fun WriteBatch.undoMoves(
        householdId: String,
        vacation: HouseholdVacation,
        chores: List<HouseholdChore>,
        restoredDate: (original: LocalDate) -> LocalDate,
    ) {
        val choresById = chores.associateBy { it.id }
        vacation.originalDueDates.forEach { (choreId, original) ->
            if (!vacation.stillHasItsMove(choreId, choresById[choreId])) return@forEach
            val choreDocument = chore(householdId, choreId)
            update(choreDocument, mapOf("dueDate" to restoredDate(original).toString(), "active" to true))
            vacation.moveEntryIds[choreId]?.let { delete(choreDocument.collection("history").document(it)) }
        }
    }

    private fun DocumentSnapshot.toVacation(): HouseholdVacation? {
        val start = getString("startDate")?.let(LocalDate::parse) ?: return null
        val end = getString("endDate")?.let(LocalDate::parse) ?: return null
        @Suppress("UNCHECKED_CAST")
        fun stringMap(field: String) = (get(field) as? Map<String, Any?>).orEmpty().mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap()
        return HouseholdVacation(
            id = id,
            name = getString("name").orEmpty(),
            start = start,
            end = end,
            choices = stringMap("choices").mapNotNull { (id, value) -> VacationChoice.fromStored(value)?.let { id to it } }.toMap(),
            originalDueDates = stringMap("originalDueDates").mapValues { LocalDate.parse(it.value) },
            movedDueDates = stringMap("movedDueDates").mapValues { LocalDate.parse(it.value) },
            moveEntryIds = stringMap("moveEntryIds"),
        )
    }
}
