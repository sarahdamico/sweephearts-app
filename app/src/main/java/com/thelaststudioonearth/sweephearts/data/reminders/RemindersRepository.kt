package com.thelaststudioonearth.sweephearts.data.reminders

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.DayOfWeek
import java.time.LocalTime

/** Chore reminders, stored under `households/{id}/reminders` as docs/data-model.md describes. */
class RemindersRepository(private val firestore: FirebaseFirestore = AppGraph.container.firestore) {

    private fun reminders(householdId: String) = firestore.collection("households").document(householdId).collection("reminders")

    /**
     * The household's reminders as the server has them: every one for a parent, or only [forUid]'s
     * when that's set, which is all a kid may read.
     */
    fun reminders(householdId: String, forUid: String?): Flow<List<ChoreReminder>> = callbackFlow {
        val query: Query = forUid?.let { reminders(householdId).whereEqualTo("forUid", it) } ?: reminders(householdId)
        val registration = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            when {
                error != null -> close(error)
                snapshot != null && !snapshot.metadata.isFromCache -> trySend(snapshot.documents.mapNotNull { it.toReminder(householdId) })
            }
        }
        awaitClose { registration.remove() }
    }

    /** [uid]'s reminders in each of [householdIds], read once from the server, for scheduling them on this phone. */
    suspend fun remindersFor(uid: String, householdIds: List<String>): List<ChoreReminder> = householdIds.flatMap { householdId ->
        reminders(householdId).whereEqualTo("forUid", uid).get(Source.SERVER).await().documents.mapNotNull { it.toReminder(householdId) }
    }

    /** One reminder, read from the server, or null when it's gone. */
    suspend fun reminder(householdId: String, reminderId: String): ChoreReminder? =
        reminders(householdId).document(reminderId).get(Source.SERVER).await().toReminder(householdId)

    /** Adds [reminder], or replaces it when its id is set; returns its id. */
    suspend fun save(reminder: ChoreReminder): String {
        val document = if (reminder.id.isEmpty()) reminders(reminder.householdId).document() else reminders(reminder.householdId).document(reminder.id)
        document.set(encode(reminder)).await()
        return document.id
    }

    suspend fun setEnabled(reminder: ChoreReminder, enabled: Boolean) {
        reminders(reminder.householdId).document(reminder.id).update(mapOf("enabled" to enabled, "updatedAt" to FieldValue.serverTimestamp())).await()
    }

    suspend fun delete(reminder: ChoreReminder) {
        reminders(reminder.householdId).document(reminder.id).delete().await()
    }

    companion object {
        /** The stored fields of [reminder]; the time is minutes after midnight so it sorts and compares simply. */
        fun encode(reminder: ChoreReminder): Map<String, Any> = mapOf(
            "forUid" to reminder.forUid,
            "minuteOfDay" to reminder.time.hour * MINUTES_PER_HOUR + reminder.time.minute,
            "daysOfWeek" to reminder.days.map { it.value }.sorted(),
            "people" to reminder.people.sorted(),
            "includesAnyone" to reminder.includesAnyone,
            "enabled" to reminder.enabled,
            "updatedAt" to FieldValue.serverTimestamp(),
        )

        /** The reminder stored as [fields], or null when they don't fit the data model. */
        fun decode(id: String, householdId: String, fields: Map<String, Any?>): ChoreReminder? {
            val forUid = fields["forUid"] as? String ?: return null
            val minute = (fields["minuteOfDay"] as? Number)?.toInt()?.takeIf { it in 0 until MINUTES_PER_DAY } ?: return null
            val days = (fields["daysOfWeek"] as? List<*>).orEmpty().mapNotNull { (it as? Number)?.toInt()?.takeIf { day -> day in 1..7 } }.map(DayOfWeek::of).toSet()
            return ChoreReminder(
                id = id,
                householdId = householdId,
                forUid = forUid,
                time = LocalTime.of(minute / MINUTES_PER_HOUR, minute % MINUTES_PER_HOUR),
                days = days,
                people = (fields["people"] as? List<*>).orEmpty().filterIsInstance<String>().toSet(),
                includesAnyone = fields["includesAnyone"] as? Boolean ?: false,
                enabled = fields["enabled"] as? Boolean ?: true,
            )
        }

        private const val MINUTES_PER_HOUR = 60
        private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
    }
}

private fun DocumentSnapshot.toReminder(householdId: String): ChoreReminder? =
    if (exists()) RemindersRepository.decode(id, householdId, data.orEmpty()) else null
