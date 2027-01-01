package com.thelaststudioonearth.sweephearts.ui.cleansweep

import com.thelaststudioonearth.sweephearts.data.cleansweep.ChoreStats
import com.thelaststudioonearth.sweephearts.data.cleansweep.Evidence
import com.thelaststudioonearth.sweephearts.data.cleansweep.ReviewedChore
import com.thelaststudioonearth.sweephearts.data.cleansweep.SuggestedChange
import com.thelaststudioonearth.sweephearts.data.cleansweep.Suggestion
import com.thelaststudioonearth.sweephearts.data.cleansweep.SuggestionKind
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import com.thelaststudioonearth.sweephearts.data.shopping.FinishedTrip
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate

class CleanSweepTextTest {

    @Test
    fun timeShoppingReadsInHoursAndMinutes() {
        assertEquals("12 hr 5 min", CleanSweepText.duration(Duration.ofMinutes(725)))
        assertEquals("2 hr", CleanSweepText.duration(Duration.ofHours(2)))
        assertEquals("45 min", CleanSweepText.duration(Duration.ofMinutes(45)))
        assertEquals("Under 1 min", CleanSweepText.duration(Duration.ofSeconds(59)))
    }

    @Test
    fun groceryNumbersReadInPlainWords() {
        val trip = FinishedTrip("t", LocalDate.of(2027, 3, 6), emptyList(), 118_240, null, null)
        assertEquals("$1,182.40 on Mar 6", CleanSweepText.biggestTrip(trip))
        assertEquals("1 trip", CleanSweepText.timesBought(1))
        assertEquals("12 trips", CleanSweepText.timesBought(12))
        assertEquals("1 trip has no cost, so it isn't in the amounts above.", CleanSweepText.tripsWithoutCost(1))
        assertEquals("3 trips have no cost, so they aren't in the amounts above.", CleanSweepText.tripsWithoutCost(3))
    }

    @Test
    fun theSpecsExampleReadsAsWritten() {
        val suggestion = suggestion(
            "Wipe baseboards",
            SuggestionKind.LessOften,
            SuggestedChange.NewSchedule(Schedule.EveryXDays(42)),
            Evidence.Avoided(skippedOrPushed = 7, occurrences = 10, medianDays = 42),
        )

        assertEquals("Wipe baseboards was skipped or pushed 7 of 10 times. You actually did it about every 6 weeks.", CleanSweepText.why(suggestion))
        assertEquals("Change to every 6 weeks?", CleanSweepText.question(suggestion))
    }

    @Test
    fun eachKindExplainsItselfInPlainNumbers() {
        val mop = suggestion(
            "Mop",
            SuggestionKind.DifferentDay,
            SuggestedChange.NewSchedule(Schedule.DaysOfWeek(setOf(DayOfWeek.TUESDAY))),
            Evidence.OtherWeekday(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, timesOnActual = 9, completions = 12),
        )
        assertEquals("Mop never gets done on Monday: done on Tuesday 9 times out of 12.", CleanSweepText.why(mop))
        assertEquals("Change to every week: Tue?", CleanSweepText.question(mop))

        val gutters = suggestion("Gutters", SuggestionKind.Delete, SuggestedChange.DeleteChore, Evidence.NeverDone(skips = 4, pushes = 1))
        assertEquals("Gutters wasn't done once this year: skipped 4 times and pushed 1 time.", CleanSweepText.why(gutters))
        assertEquals("Delete it?", CleanSweepText.question(gutters))

        val dishes = suggestion("Dishes", SuggestionKind.Reassign, SuggestedChange.AssignTo("mike", "Mike"), Evidence.DoneByOther("Sarah", "Mike", 8, 10))
        assertEquals("Dishes is assigned to Sarah, but Mike did it 8 of 10 times.", CleanSweepText.why(dishes))
        assertEquals("Assign it to Mike?", CleanSweepText.question(dishes))

        val rent = suggestion("Pay rent", SuggestionKind.DifferentDate, SuggestedChange.NewSchedule(Schedule.DayOfMonth(13)), Evidence.UsuallyLate(3, 11))
        assertEquals("Pay rent was usually done 3 days late, across 11 times.", CleanSweepText.why(rent))
        assertEquals("Change to monthly on the 13th?", CleanSweepText.question(rent))

        val plants = suggestion("Water plants", SuggestionKind.MoreOften, SuggestedChange.NewSchedule(Schedule.EveryXDays(2)), Evidence.DoneSooner(4, 10, 2))
        assertEquals("Water plants was made due early 4 of 10 times. You actually did it about every 2 days.", CleanSweepText.why(plants))
    }

    @Test
    fun intervalsUseWeeksWhenTheyDivideEvenly() {
        assertEquals("every day", CleanSweepText.interval(1))
        assertEquals("every week", CleanSweepText.interval(7))
        assertEquals("every 3 weeks", CleanSweepText.interval(21))
        assertEquals("every 10 days", CleanSweepText.interval(10))
    }

    @Test
    fun statsLinesMarkDeletedChoresAndRoundLateness() {
        val deleted = ReviewedChore("old", "Old chore", Schedule.EveryXDays(1), null, isDeleted = true)
        val stats = ChoreStats(deleted, done = 10, skipped = 2, pushes = 1, backdated = 0, averageDaysLate = 1.46)

        assertEquals("Old chore (deleted)", CleanSweepText.choreName(stats))
        assertEquals("Done 10 | Skipped 2 | Pushed 1 | Backdated 0 | 1.5 days late on average", CleanSweepText.statsLine(stats))
        assertEquals("Done 0 | Skipped 3 | Pushed 0 | Backdated 0", CleanSweepText.statsLine(stats.copy(done = 0, skipped = 3, pushes = 0, averageDaysLate = null)))
    }

    private fun suggestion(name: String, kind: SuggestionKind, change: SuggestedChange, evidence: Evidence) =
        Suggestion(ReviewedChore(name, name, Schedule.EveryXDays(1), null, isDeleted = false), kind, change, evidence, weight = 1)
}