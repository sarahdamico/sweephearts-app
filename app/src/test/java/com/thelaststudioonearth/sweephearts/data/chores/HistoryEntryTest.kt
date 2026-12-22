package com.thelaststudioonearth.sweephearts.data.chores

import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreMakerText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class HistoryEntryTest {

    private val zone = ZoneId.of("America/New_York")
    // Dec 21, 2026, mid-afternoon in New York.
    private val recordedDec21 = Instant.parse("2026-12-21T20:00:00Z")

    @Test
    fun describesEachKindOfEntry() {
        assertEquals("Done by Sarah | Dec 21, 2026", text(HistoryType.Completed, doneOn = LocalDate.of(2026, 12, 21)))
        assertEquals("Done by Sarah | Dec 20, 2026 (backdated, recorded Dec 21, 2026)", text(HistoryType.Completed, doneOn = LocalDate.of(2026, 12, 20)))
        assertEquals("Skipped by Sarah | Dec 18, 2026", text(HistoryType.Skipped, before = LocalDate.of(2026, 12, 18), after = LocalDate.of(2026, 12, 25)))
        assertEquals("Pushed by Sarah | Dec 21, 2026 -> Dec 24, 2026", text(HistoryType.Pushed, before = LocalDate.of(2026, 12, 21), after = LocalDate.of(2026, 12, 24)))
        assertEquals("Made due now by Sarah | Dec 30, 2026 -> Dec 22, 2026", text(HistoryType.DueNow, before = LocalDate.of(2026, 12, 30), after = LocalDate.of(2026, 12, 22)))
        assertEquals("Moved for a vacation | Jul 9, 2027 -> Jul 14, 2027", text(HistoryType.VacationMove, before = LocalDate.of(2027, 7, 9), after = LocalDate.of(2027, 7, 14)))
    }

    @Test
    fun theRecordedDayUsesThePhonesZone() {
        // 03:00 UTC on Dec 22 is still Dec 21 in New York, so this isn't a backdated completion.
        val entry = entry(HistoryType.Completed, doneOn = LocalDate.of(2026, 12, 21), recordedAt = Instant.parse("2026-12-22T03:00:00Z"))
        assertEquals("Done by Sarah | Dec 21, 2026", ChoreMakerText.historyEntry(entry, zone))
    }

    @Test
    fun onlyTheMostRecentEntryRestoresTheChore() {
        val older = entry(HistoryType.Completed, id = "a", recordedAt = recordedDec21)
        val newer = entry(HistoryType.Pushed, id = "b", recordedAt = recordedDec21.plusSeconds(60))
        val entries = listOf(older, newer)
        assertTrue(deletingRestoresChore(newer, entries))
        assertFalse(deletingRestoresChore(older, entries))
        assertEquals(listOf("b", "a"), entries.newestFirst().map { it.id })
    }

    @Test
    fun decodesStoredFieldsAndRejectsIncompleteOnes() {
        val fields = mapOf(
            "type" to "completed",
            "doneOn" to "2026-12-20",
            "byName" to "Sarah",
            "dueDateBefore" to "2026-12-20",
            "dueDateAfter" to null,
        )
        val decoded = HistoryEntry.decode("e1", fields, recordedDec21)
        assertEquals(HistoryType.Completed, decoded?.type)
        assertEquals(LocalDate.of(2026, 12, 20), decoded?.doneOn)
        assertNull(decoded?.dueDateAfter)
        assertNull(HistoryEntry.decode("e1", fields, recordedAt = null))
        assertNull(HistoryEntry.decode("e1", fields + ("type" to "teleported"), recordedDec21))
        assertNull(HistoryEntry.decode("e1", fields - "dueDateBefore", recordedDec21))
    }

    private fun text(type: HistoryType, doneOn: LocalDate? = null, before: LocalDate = LocalDate.of(2026, 12, 21), after: LocalDate? = null) =
        ChoreMakerText.historyEntry(entry(type, doneOn = doneOn, before = before, after = after), zone)

    private fun entry(
        type: HistoryType,
        id: String = "entry",
        doneOn: LocalDate? = null,
        recordedAt: Instant = recordedDec21,
        before: LocalDate = LocalDate.of(2026, 12, 21),
        after: LocalDate? = null,
    ) = HistoryEntry(id, type, doneOn, "Sarah", recordedAt, before, after)
}
