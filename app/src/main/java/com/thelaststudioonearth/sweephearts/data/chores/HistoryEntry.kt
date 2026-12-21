package com.thelaststudioonearth.sweephearts.data.chores

import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** One entry from a chore's `history` subcollection. */
data class HistoryEntry(
    val id: String,
    val type: HistoryType,
    /** The day a completion happened; null for other types. */
    val doneOn: LocalDate?,
    val byName: String,
    val recordedAt: Instant,
    val dueDateBefore: LocalDate,
    /** Null when the entry retired a one-time chore. */
    val dueDateAfter: LocalDate?,
    /** Who recorded it. */
    val byUid: String = "",
) {
    companion object {
        /** The entry stored as [fields] under [id], or null when it doesn't fit the data model. */
        fun decode(id: String, fields: Map<String, Any?>, recordedAt: Instant?): HistoryEntry? {
            val type = HistoryType.entries.firstOrNull { it.stored == fields["type"] } ?: return null
            return HistoryEntry(
                id = id,
                type = type,
                doneOn = parseDate(fields["doneOn"] as? String),
                byName = fields["byName"] as? String ?: "",
                recordedAt = recordedAt ?: return null,
                dueDateBefore = parseDate(fields["dueDateBefore"] as? String) ?: return null,
                dueDateAfter = parseDate(fields["dueDateAfter"] as? String),
                byUid = fields["byUid"] as? String ?: "",
            )
        }

        private fun parseDate(value: String?): LocalDate? = try {
            value?.let(LocalDate::parse)
        } catch (invalid: DateTimeParseException) {
            null
        }
    }
}

/** Newest first, which is how the details page lists them and how "most recent" is decided. */
fun List<HistoryEntry>.newestFirst(): List<HistoryEntry> = sortedWith(compareByDescending<HistoryEntry> { it.recordedAt }.thenByDescending { it.id })

/**
 * Whether deleting [entry] should restore its chore: only the most recent entry describes the
 * chore's current due date, so only deleting that one puts the chore back as it was before it.
 */
fun deletingRestoresChore(entry: HistoryEntry, allEntries: List<HistoryEntry>): Boolean =
    allEntries.newestFirst().firstOrNull()?.id == entry.id
