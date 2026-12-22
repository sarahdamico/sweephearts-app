package com.thelaststudioonearth.sweephearts.ui.history

import com.thelaststudioonearth.sweephearts.data.chores.HistoryEntry
import com.thelaststudioonearth.sweephearts.data.chores.HistoryType
import com.thelaststudioonearth.sweephearts.data.history.ChoreActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class HistoryWeekTest {

    private val zone = ZoneId.of("America/New_York")

    // Monday, Mar 15, 2027 starts the week; Wednesday, Mar 17 is "today".
    private val monday = LocalDate.of(2027, 3, 15)
    private val today = LocalDate.of(2027, 3, 17)

    @Test
    fun weeksStartOnMonday() {
        assertEquals(monday, weekStartOf(monday))
        assertEquals(monday, weekStartOf(today))
        assertEquals(monday, weekStartOf(LocalDate.of(2027, 3, 21)))
        assertEquals(LocalDate.of(2027, 3, 22), weekStartOf(LocalDate.of(2027, 3, 22)))
    }

    @Test
    fun countsAndTheChartCoverOnlyTheWeekByTheDayThingsHappened() {
        val activity = listOf(
            done("Dishes", "Sarah", on = monday),
            done("Trash", "Mike", on = monday),
            done("Mop", "Sarah", on = today),
            skipped("Laundry", recordedOn = today),
            pushed("Gutters", recordedOn = today),
            // Done the Sunday before, recorded on Monday: it belongs to last week.
            done("Sweep", "Sarah", on = monday.minusDays(1), recordedOn = monday),
            // Next Monday is outside this week.
            done("Windows", "Mike", on = monday.plusWeeks(1)),
        )

        val summary = summarizeWeek(activity, monday, zone)

        assertEquals(3, summary.doneCount)
        assertEquals(1, summary.skippedCount)
        assertEquals(1, summary.movedCount)
        assertEquals(listOf(2, 0, 1, 0, 0, 0, 0), summary.donePerDay)
    }

    @Test
    fun peopleAreRankedByHowManyTheyDidThenByName() {
        val activity = listOf(
            done("Dishes", "mike", on = monday),
            done("Trash", "Sarah", on = monday),
            done("Mop", "Sarah", on = today),
            done("Dust", "Alex", on = today),
            skipped("Laundry", recordedOn = today, by = "Zed"),
        )

        val people = summarizeWeek(activity, monday, zone).people

        assertEquals(listOf(PersonCount("Sarah", 2), PersonCount("Alex", 1), PersonCount("mike", 1)), people)
    }

    @Test
    fun daysAreNewestFirstAndEntriesWithinADayAreNewestFirst() {
        val activity = listOf(
            done("Dishes", "Sarah", on = monday, minute = 1),
            done("Mop", "Sarah", on = today, minute = 1),
            done("Trash", "Sarah", on = today, minute = 30),
        )

        val days = summarizeWeek(activity, monday, zone).days

        assertEquals(listOf(today, monday), days.map { it.date })
        assertEquals(listOf("Trash", "Mop"), days.first().items.map { it.choreName })
    }

    @Test
    fun aWeekWithNothingInItIsEmpty() {
        val summary = summarizeWeek(listOf(done("Dishes", "Sarah", on = monday.minusWeeks(1))), monday, zone)

        assertTrue(summary.isEmpty)
        assertEquals(0, summary.doneCount)
        assertEquals(List(7) { 0 }, summary.donePerDay)
    }

    @Test
    fun titlesNameThisWeekLastWeekAndOlderWeeks() {
        assertEquals("This week", weekTitle(monday, today))
        assertEquals("Last week", weekTitle(monday.minusWeeks(1), today))
        assertEquals("Week of Mar 1", weekTitle(monday.minusWeeks(2), today))
        assertEquals("Week of Mar 2, 2026", weekTitle(LocalDate.of(2026, 3, 2), today))
    }

    @Test
    fun weekDatesNameTheMonthOnceUnlessTheWeekCrossesIntoTheNext() {
        assertEquals("Mar 15 to 21", weekDates(monday, today))
        assertEquals("Mar 29 to Apr 4", weekDates(LocalDate.of(2027, 3, 29), today))
    }

    @Test
    fun weekDatesSayTheYearOutsideThisYearAndOnBothEndsAcrossNewYear() {
        assertEquals("Mar 2 to 8, 2026", weekDates(LocalDate.of(2026, 3, 2), today))
        assertEquals("Dec 28, 2026 to Jan 3, 2027", weekDates(LocalDate.of(2026, 12, 28), today))
    }

    @Test
    fun labelsSayWhatHappened() {
        assertEquals("Done", activityLabel(done("Dishes", "Sarah", on = today), today))
        assertEquals("Skipped", activityLabel(skipped("Dishes", recordedOn = today), today))
        assertEquals("Pushed to Sat, Mar 20", activityLabel(pushed("Gutters", recordedOn = today), today))
    }

    private fun done(chore: String, by: String, on: LocalDate, recordedOn: LocalDate = on, minute: Int = 0) =
        activity(chore, HistoryType.Completed, by, recordedOn, doneOn = on, minute = minute)

    private fun skipped(chore: String, recordedOn: LocalDate, by: String = "Sarah") = activity(chore, HistoryType.Skipped, by, recordedOn)

    private fun pushed(chore: String, recordedOn: LocalDate) =
        activity(chore, HistoryType.Pushed, "Sarah", recordedOn, dueDateAfter = LocalDate.of(2027, 3, 20))

    private fun activity(
        chore: String,
        type: HistoryType,
        by: String,
        recordedOn: LocalDate,
        doneOn: LocalDate? = null,
        dueDateAfter: LocalDate? = null,
        minute: Int = 0,
    ) = ChoreActivity(
        choreId = chore.lowercase(),
        choreName = chore,
        roomName = null,
        entry = HistoryEntry(
            id = "$chore-$type-$recordedOn-$minute",
            type = type,
            doneOn = doneOn,
            byName = by,
            recordedAt = recordedOn.atTime(12, minute).atZone(zone).toInstant(),
            dueDateBefore = recordedOn,
            dueDateAfter = dueDateAfter,
        ),
    )
}
