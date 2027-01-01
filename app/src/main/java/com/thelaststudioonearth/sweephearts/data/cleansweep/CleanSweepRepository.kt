package com.thelaststudioonearth.sweephearts.data.cleansweep

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.data.chores.ChoreDocument
import com.thelaststudioonearth.sweephearts.data.chores.ChoresRepository
import com.thelaststudioonearth.sweephearts.data.chores.HistoryEntry
import com.thelaststudioonearth.sweephearts.data.shopping.FinishedTrip
import com.thelaststudioonearth.sweephearts.data.shopping.ShoppingRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

/** What a household has recorded about one year's review. */
data class CleanSweepState(val dismissedSuggestions: Set<String>, val cardDismissedBy: Set<String>) {
    companion object {
        val EMPTY = CleanSweepState(emptySet(), emptySet())
    }
}

/** Everything the review is computed from. */
data class CleanSweepInput(
    val chores: List<ChoreHistory>,
    val vacations: List<VacationDays>,
    val members: Map<String, String>,
    val shoppingTrips: List<FinishedTrip>,
)

/** Reads what The Clean Sweep needs and records what people do with it. */
class CleanSweepRepository(
    private val firestore: FirebaseFirestore = AppGraph.container.firestore,
    private val chores: ChoresRepository = ChoresRepository(),
    private val shopping: ShoppingRepository = ShoppingRepository(),
) {
    private fun household(householdId: String) = firestore.collection("households").document(householdId)
    private fun stateDocument(householdId: String, year: Int) = household(householdId).collection("cleanSweeps").document(year.toString())

    /**
     * Every chore, deleted ones included, with its whole history, and every finished shopping trip.
     * The daily cleanup keeps both to the last 18 months. It's read once when the review opens, from the server.
     */
    suspend fun load(householdId: String): CleanSweepInput = coroutineScope {
        val household = household(householdId)
        val shoppingTrips = async { shopping.finishedTrips(householdId) }
        val choreDocuments = household.collection("chores").get(Source.SERVER).await().documents
        val histories = choreDocuments.mapNotNull { document ->
            val chore = reviewedChore(document.id, document.data.orEmpty()) ?: return@mapNotNull null
            async {
                val entries = document.reference.collection("history").get(Source.SERVER).await().documents.mapNotNull { entry ->
                    HistoryEntry.decode(entry.id, entry.data.orEmpty(), entry.getTimestamp("recordedAt")?.toDate()?.toInstant())
                }
                ChoreHistory(chore, entries)
            }
        }
        val vacations = household.collection("vacations").get(Source.SERVER).await().documents.mapNotNull { vacation ->
            val start = vacation.getString("startDate")?.let(LocalDate::parse) ?: return@mapNotNull null
            val end = vacation.getString("endDate")?.let(LocalDate::parse) ?: return@mapNotNull null
            VacationDays(start, end)
        }
        val members = (household.get(Source.SERVER).await().get("members") as? Map<*, *>).orEmpty()
            .mapNotNull { (uid, entry) -> ((entry as? Map<*, *>)?.get("name") as? String)?.let { uid as String to it } }
            .toMap()
        CleanSweepInput(histories.awaitAll(), vacations, members, shoppingTrips.await())
    }

    fun state(householdId: String, year: Int): Flow<CleanSweepState> = callbackFlow {
        val registration = stateDocument(householdId, year).addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            when {
                error != null -> close(error)
                snapshot != null && !snapshot.metadata.isFromCache -> trySend(
                    CleanSweepState(
                        dismissedSuggestions = (snapshot.get("dismissedSuggestions") as? List<*>).orEmpty().filterIsInstance<String>().toSet(),
                        cardDismissedBy = (snapshot.get("cardDismissedBy") as? List<*>).orEmpty().filterIsInstance<String>().toSet(),
                    ),
                )
            }
        }
        awaitClose { registration.remove() }
    }

    suspend fun dismissCard(householdId: String, year: Int, uid: String) {
        stateDocument(householdId, year).set(mapOf("cardDismissedBy" to FieldValue.arrayUnion(uid)), SetOptions.merge()).await()
    }

    suspend fun dismiss(householdId: String, year: Int, suggestion: Suggestion) {
        stateDocument(householdId, year).set(mapOf("dismissedSuggestions" to FieldValue.arrayUnion(suggestion.key)), SetOptions.merge()).await()
    }

    /**
     * Makes the suggested change and records the suggestion as handled, together. The change edits
     * the chore's schedule, assignee, or deletion and writes no history: the schedule changes, not an
     * occurrence. The due date stays, and the new schedule takes over from the next completion.
     */
    suspend fun apply(householdId: String, year: Int, suggestion: Suggestion) {
        val chore = household(householdId).collection("chores").document(suggestion.chore.id)
        val change: Map<String, Any?> = when (val suggested = suggestion.change) {
            is SuggestedChange.NewSchedule -> mapOf("schedule" to ChoreDocument.encodeSchedule(suggested.schedule))
            is SuggestedChange.AssignTo -> mapOf("assignedTo" to suggested.uid)
            SuggestedChange.DeleteChore -> chores.deletionFields()
        }
        firestore.batch().apply {
            update(chore, change)
            set(stateDocument(householdId, year), mapOf("dismissedSuggestions" to FieldValue.arrayUnion(suggestion.key)), SetOptions.merge())
        }.commit().await()
    }

    private fun reviewedChore(id: String, fields: Map<String, Any?>): ReviewedChore? {
        val name = fields["name"] as? String ?: return null
        val schedule = ChoreDocument.decodeSchedule(fields["schedule"] as? Map<*, *>) ?: return null
        return ReviewedChore(id, name, schedule, fields["assignedTo"] as? String, isDeleted = fields["deletedAt"] != null)
    }
}
