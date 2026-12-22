package com.thelaststudioonearth.sweephearts.data.history

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.data.chores.HistoryEntry
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/** One history entry with the chore it belongs to, as the History tab lists it. */
data class ChoreActivity(val choreId: String, val choreName: String, val roomName: String?, val entry: HistoryEntry)

/** Reads the whole household's chore history for a stretch of days. */
class HouseholdHistoryRepository(private val firestore: FirebaseFirestore = AppGraph.container.firestore) {

    /**
     * Every history entry recorded from the start of [from] up to, not including, the start of
     * [until], across all chores, deleted ones included, read once from the server. A backdated
     * completion is recorded after the day it was done, so callers that sort by the day something
     * happened should ask for a few days past the range they show.
     */
    suspend fun recordedBetween(householdId: String, from: LocalDate, until: LocalDate, zone: ZoneId): List<ChoreActivity> = coroutineScope {
        val household = firestore.collection("households").document(householdId)
        val start = Timestamp(Date.from(from.atStartOfDay(zone).toInstant()))
        val end = Timestamp(Date.from(until.atStartOfDay(zone).toInstant()))
        val roomNames = household.collection("rooms").get(Source.SERVER).await().documents
            .mapNotNull { room -> room.getString("name")?.let { room.id to it } }
            .toMap()
        household.collection("chores").get(Source.SERVER).await().documents.mapNotNull { chore ->
            val name = chore.getString("name") ?: return@mapNotNull null
            val roomName = chore.getString("roomId")?.let(roomNames::get)
            async {
                chore.reference.collection("history")
                    .whereGreaterThanOrEqualTo("recordedAt", start)
                    .whereLessThan("recordedAt", end)
                    .get(Source.SERVER).await().documents
                    .mapNotNull { entry ->
                        HistoryEntry.decode(entry.id, entry.data.orEmpty(), entry.getTimestamp("recordedAt")?.toDate()?.toInstant())
                            ?.let { ChoreActivity(chore.id, name, roomName, it) }
                    }
            }
        }.awaitAll().flatten()
    }
}
