package com.thelaststudioonearth.sweephearts.data.cleansweep

import com.thelaststudioonearth.sweephearts.data.chores.HistoryEntry
import com.thelaststudioonearth.sweephearts.data.chores.HistoryType
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.ZoneOffset

class CleanSweepTest {

    private val year = 2027
    private val zone = ZoneOffset.UTC
    private val members = mapOf("sarah" to "Sarah", "mike" to "Mike")
    private var sequence = 0

    // Less often

    @Test
    fun lessOftenFiresWhenHalfTheOccurrencesWereSkippedOrPushed() {
        // Scheduled every 3 days but done weekly: 50 of 100 occurrences skipped.
        val chore = chore("Wipe baseboards", Schedule.EveryXDays(3))
        val history = completions(50, everyDays = 7) + skips(50)

        val suggestion = suggestionsFor(chore, history).single { it.kind == SuggestionKind.LessOften }

        assertEquals(SuggestedChange.NewSchedule(Schedule.EveryXDays(7)), suggestion.change)
        assertEquals(Evidence.Avoided(skippedOrPushed = 50, occurrences = 100, medianDays = 7), suggestion.evidence)
    }

    @Test
    fun lessOftenDoesNotFireJustUnderHalf() {
        val chore = chore("Wipe baseboards", Schedule.EveryXDays(3))
        val history = completions(51, everyDays = 7) + skips(49)

        assertTrue(suggestionsFor(chore, history).none { it.kind == SuggestionKind.LessOften })
    }

    @Test
    fun pushedOccurrencesCountTowardLessOften() {
        // Every completion had a push before it.
        val chore = chore("Mop", Schedule.EveryXDays(3))
        val history = (0 until 6).flatMap { week ->
            val due = LocalDate.of(year, 1, 4).plusWeeks(week.toLong())
            listOf(entry(HistoryType.Pushed, due = due, recorded = due), entry(HistoryType.Completed, doneOn = due.plusDays(1), due = due.plusDays(1)))
        }

        val suggestion = suggestionsFor(chore, history).single { it.kind == SuggestionKind.LessOften }

        assertEquals(Evidence.Avoided(skippedOrPushed = 6, occurrences = 6, medianDays = 7), suggestion.evidence)
    }

    // More often

    @Test
    fun moreOftenFiresWhenDueNowIsUsedOnThirtyPercent() {
        // Every 10 days, done every 8: not quick enough for the interval rule, so Due now decides.
        val chore = chore("Water plants", Schedule.EveryXDays(10))
        val history = completions(40, everyDays = 8) + dueNows(12)

        val suggestion = suggestionsFor(chore, history).single { it.kind == SuggestionKind.MoreOften }

        assertEquals(SuggestedChange.NewSchedule(Schedule.EveryXDays(8)), suggestion.change)
        assertEquals(Evidence.DoneSooner(dueNows = 12, occurrences = 40, medianDays = 8), suggestion.evidence)
    }

    @Test
    fun moreOftenDoesNotFireBelowThirtyPercentDueNow() {
        val chore = chore("Water plants", Schedule.EveryXDays(10))
        val history = completions(40, everyDays = 8) + dueNows(11)

        assertTrue(suggestionsFor(chore, history).none { it.kind == SuggestionKind.MoreOften })
    }

    @Test
    fun moreOftenFiresWhenDoneWithinThreeQuartersOfTheInterval() {
        val atThreeQuarters = suggestionsFor(chore("Dust", Schedule.EveryXDays(8)), completions(10, everyDays = 6))
        val aboveThreeQuarters = suggestionsFor(chore("Dust", Schedule.EveryXDays(8)), completions(10, everyDays = 7))

        assertEquals(SuggestedChange.NewSchedule(Schedule.EveryXDays(6)), atThreeQuarters.single { it.kind == SuggestionKind.MoreOften }.change)
        assertTrue(aboveThreeQuarters.none { it.kind == SuggestionKind.MoreOften })
    }

    // Different day

    @Test
    fun differentDayFiresWhenSixtyPercentFallOnAnotherWeekday() {
        val chore = chore("Mop", Schedule.DaysOfWeek(setOf(DayOfWeek.MONDAY)))
        val history = completionsOn(DayOfWeek.TUESDAY, 6) + completionsOn(DayOfWeek.MONDAY, 4, startWeek = 10)

        val suggestion = suggestionsFor(chore, history).single { it.kind == SuggestionKind.DifferentDay }

        assertEquals(SuggestedChange.NewSchedule(Schedule.DaysOfWeek(setOf(DayOfWeek.TUESDAY))), suggestion.change)
        assertEquals(Evidence.OtherWeekday(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, timesOnActual = 6, completions = 10), suggestion.evidence)
    }

    @Test
    fun differentDayDoesNotFireBelowSixtyPercent() {
        val chore = chore("Mop", Schedule.DaysOfWeek(setOf(DayOfWeek.MONDAY)))
        val history = completionsOn(DayOfWeek.TUESDAY, 5) + completionsOn(DayOfWeek.MONDAY, 5, startWeek = 10)

        assertTrue(suggestionsFor(chore, history).none { it.kind == SuggestionKind.DifferentDay })
    }

    @Test
    fun differentDaySwapsTheScheduledDayItIsLeastOftenDoneOn() {
        val chore = chore("Trash", Schedule.DaysOfWeek(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)))
        val history = completionsOn(DayOfWeek.FRIDAY, 7) + completionsOn(DayOfWeek.MONDAY, 3, startWeek = 10)

        val suggestion = suggestionsFor(chore, history).single { it.kind == SuggestionKind.DifferentDay }

        assertEquals(SuggestedChange.NewSchedule(Schedule.DaysOfWeek(setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY))), suggestion.change)
    }

    // Different date

    @Test
    fun differentDateMovesADayOfTheMonthByTheMedianLateness() {
        val chore = chore("Pay rent", Schedule.DayOfMonth(10))
        val threeLate = monthlyCompletions(day = 10, daysLate = 3, months = 5)
        val twoLate = monthlyCompletions(day = 10, daysLate = 2, months = 5)

        assertEquals(
            SuggestedChange.NewSchedule(Schedule.DayOfMonth(13)),
            suggestionsFor(chore, threeLate).single { it.kind == SuggestionKind.DifferentDate }.change,
        )
        assertTrue(suggestionsFor(chore, twoLate).none { it.kind == SuggestionKind.DifferentDate })
    }

    @Test
    fun differentDateMovesADayOfTheYearAcrossMonths() {
        val chore = chore("Smoke alarms", Schedule.DayOfYear(Month.MARCH, 30))
        val history = (0 until 4).map { entry(HistoryType.Completed, doneOn = LocalDate.of(year, 4, 3), due = LocalDate.of(year, 3, 30)) }

        val suggestion = suggestionsFor(chore, history).single { it.kind == SuggestionKind.DifferentDate }

        assertEquals(SuggestedChange.NewSchedule(Schedule.DayOfYear(Month.APRIL, 3)), suggestion.change)
    }

    // Delete it?

    @Test
    fun deleteFiresForAChoreNeverDoneWithEnoughOccurrences() {
        val chore = chore("Clean gutters", Schedule.EveryXDays(30))

        val suggestion = suggestionsFor(chore, skips(4) + pushes(2)).single { it.kind == SuggestionKind.Delete }

        assertEquals(SuggestedChange.DeleteChore, suggestion.change)
        assertEquals(Evidence.NeverDone(skips = 4, pushes = 2), suggestion.evidence)
        assertTrue(suggestionsFor(chore, skips(3) + completions(1, everyDays = 1)).none { it.kind == SuggestionKind.Delete })
    }

    // Reassign

    @Test
    fun reassignFiresWhenSeventyPercentWereDoneByAnotherMember() {
        val chore = chore("Dishes", Schedule.EveryXDays(1), assignedTo = "sarah")
        val history = completions(7, everyDays = 1, by = "mike") + completions(3, everyDays = 1, by = "sarah", startDay = 20)

        val suggestion = suggestionsFor(chore, history).single { it.kind == SuggestionKind.Reassign }

        assertEquals(SuggestedChange.AssignTo("mike", "Mike"), suggestion.change)
        assertEquals(Evidence.DoneByOther("Sarah", "Mike", timesByOther = 7, completions = 10), suggestion.evidence)
    }

    @Test
    fun reassignDoesNotFireBelowSeventyPercentOrForSomeoneWhoLeft() {
        val chore = chore("Dishes", Schedule.EveryXDays(1), assignedTo = "sarah")
        val belowThreshold = completions(6, everyDays = 1, by = "mike") + completions(4, everyDays = 1, by = "sarah", startDay = 20)
        val byFormerMember = completions(10, everyDays = 1, by = "alex")

        assertTrue(suggestionsFor(chore, belowThreshold).none { it.kind == SuggestionKind.Reassign })
        assertTrue(suggestionsFor(chore, byFormerMember).none { it.kind == SuggestionKind.Reassign })
    }

    // Eligibility and definitions

    @Test
    fun aChoreNeedsFourOccurrencesForAnySuggestion() {
        val chore = chore("Clean gutters", Schedule.EveryXDays(30))

        assertTrue(suggestionsFor(chore, skips(3)).isEmpty())
        assertEquals(listOf(SuggestionKind.Delete), suggestionsFor(chore, skips(4)).map { it.kind })
    }

    @Test
    fun deletedChoresCountInTheNumbersButGetNoSuggestions() {
        val deleted = chore("Old chore", Schedule.EveryXDays(30)).copy(isDeleted = true)

        val report = report(ChoreHistory(deleted, skips(6)))

        assertTrue(report.suggestions.isEmpty())
        assertEquals(6, report.headline.skips)
        assertEquals(listOf("Old chore"), report.choreStats.map { it.chore.name })
    }

    @Test
    fun anOccurrenceIsPushedWhenAnyPushCameBeforeItClosed() {
        val chore = chore("Mop", Schedule.EveryXDays(3))
        val due = LocalDate.of(year, 2, 1)
        val history = listOf(
            entry(HistoryType.Pushed, due = due),
            entry(HistoryType.Pushed, due = due.plusDays(1)),
            entry(HistoryType.Completed, doneOn = due.plusDays(2), due = due.plusDays(2)),
            entry(HistoryType.Completed, doneOn = due.plusDays(9), due = due.plusDays(9)),
            entry(HistoryType.Skipped, due = due.plusDays(16)),
            entry(HistoryType.Skipped, due = due.plusDays(23)),
        )

        val report = report(ChoreHistory(chore, history))

        // Two pushes before the first completion make one pushed occurrence. With the two skips, 3 of
        // the 4 occurrences were avoided.
        assertEquals(2, report.choreStats.single().pushes)
        val lessOften = report.suggestions.single { it.kind == SuggestionKind.LessOften }
        assertEquals(Evidence.Avoided(skippedOrPushed = 3, occurrences = 4, medianDays = 7), lessOften.evidence)
    }

    @Test
    fun backdatedCompletionsCountOnTheDayTheyWereDone() {
        val chore = chore("Dishes", Schedule.EveryXDays(1))
        val history = listOf(
            // Done Dec 31 of the year before, recorded on Jan 2.
            entry(HistoryType.Completed, doneOn = LocalDate.of(year - 1, 12, 31), due = LocalDate.of(year - 1, 12, 31), recorded = LocalDate.of(year, 1, 2)),
            // Done Mar 3 and recorded Mar 5, so it's a backdate.
            entry(HistoryType.Completed, doneOn = LocalDate.of(year, 3, 3), due = LocalDate.of(year, 3, 3), recorded = LocalDate.of(year, 3, 5)),
        )

        val headline = report(ChoreHistory(chore, history)).headline

        assertEquals(1, headline.done)
        assertEquals(1, headline.backdates)
    }

    @Test
    fun vacationMovesAreLeftOutOfEveryCount() {
        val chore = chore("Mow lawn", Schedule.EveryXDays(7))
        val history = skips(3) + (0 until 5).map { entry(HistoryType.VacationMove, due = LocalDate.of(year, 7, 9)) }

        val report = report(ChoreHistory(chore, history))

        assertEquals(3, report.headline.skips)
        assertEquals(0, report.headline.pushes)
        assertTrue(report.suggestions.isEmpty())
    }

    @Test
    fun headlineNumbersSumTheYear() {
        val dishes = chore("Dishes", Schedule.EveryXDays(1))
        val lawn = chore("Mow lawn", Schedule.EveryXDays(7))
        val dishesHistory = listOf(
            entry(HistoryType.Completed, doneOn = LocalDate.of(year, 1, 1), due = LocalDate.of(year, 1, 1)),
            entry(HistoryType.Completed, doneOn = LocalDate.of(year, 1, 3), due = LocalDate.of(year, 1, 2)),
            entry(HistoryType.Skipped, due = LocalDate.of(year, 1, 4)),
        )
        val lawnHistory = listOf(
            entry(HistoryType.Pushed, due = LocalDate.of(year, 5, 1)),
            entry(HistoryType.Completed, doneOn = LocalDate.of(year, 5, 2), due = LocalDate.of(year, 5, 2)),
            entry(HistoryType.Completed, doneOn = LocalDate.of(year, 5, 9), due = LocalDate.of(year, 5, 9)),
        )
        val vacations = listOf(
            VacationDays(LocalDate.of(year, 7, 7), LocalDate.of(year, 7, 13)),
            // Only Dec 30 and 31 fall in the year.
            VacationDays(LocalDate.of(year, 12, 30), LocalDate.of(year + 1, 1, 2)),
        )

        val headline = buildCleanSweep(year, listOf(ChoreHistory(dishes, dishesHistory), ChoreHistory(lawn, lawnHistory)), vacations, members, emptySet(), zone).headline

        assertEquals(Headline(done = 4, onTimePercent = 75, skips = 1, pushes = 1, backdates = 0, vacationDays = 9), headline)
    }

    @Test
    fun choreByChoreIsAlphabeticalWithAverageLateness() {
        val report = report(
            ChoreHistory(chore("mop", Schedule.EveryXDays(7)), listOf(entry(HistoryType.Completed, doneOn = LocalDate.of(year, 2, 4), due = LocalDate.of(year, 2, 1)))),
            ChoreHistory(chore("Dishes", Schedule.EveryXDays(1)), listOf(entry(HistoryType.Completed, doneOn = LocalDate.of(year, 2, 1), due = LocalDate.of(year, 2, 1)))),
            ChoreHistory(chore("Unused", Schedule.EveryXDays(1)), emptyList()),
        )

        assertEquals(listOf("Dishes", "mop"), report.choreStats.map { it.chore.name })
        assertEquals(3.0, report.choreStats.last().averageDaysLate!!, 0.0)
    }

    @Test
    fun dismissedSuggestionsStayHiddenAndTheRestAreOrderedByWeight() {
        val gutters = chore("Clean gutters", Schedule.EveryXDays(30))
        val dishes = chore("Dishes", Schedule.EveryXDays(1), assignedTo = "sarah")
        val histories = listOf(
            ChoreHistory(gutters, skips(4)),
            ChoreHistory(dishes, completions(9, everyDays = 1, by = "mike") + completions(1, everyDays = 1, by = "sarah", startDay = 20)),
        )

        val all = buildCleanSweep(year, histories, emptyList(), members, emptySet(), zone).suggestions
        val afterDismissing = buildCleanSweep(year, histories, emptyList(), members, setOf("Dishes:reassign"), zone).suggestions

        assertEquals(listOf("Dishes:reassign", "Clean gutters:delete"), all.map { it.key })
        assertEquals(listOf("Clean gutters:delete"), afterDismissing.map { it.key })
    }

    // Interval conversion

    @Test
    fun intervalsBecomeSchedulesOfTheSameKindWhereTheyCan() {
        assertEquals(Schedule.EveryXDays(42), scheduleForInterval(Schedule.EveryXDays(7), 42))
        val weekly = Schedule.DaysOfWeek(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY))
        assertEquals(weekly.copy(intervalWeeks = 3), scheduleForInterval(weekly, 20))
        assertEquals(weekly.copy(intervalWeeks = 1), scheduleForInterval(weekly, 3))
        assertEquals(Schedule.EveryXDays(45), scheduleForInterval(Schedule.DayOfMonth(15), 45))
        assertEquals(Schedule.EveryXDays(200), scheduleForInterval(Schedule.DayOfYear(Month.MARCH, 15), 200))
        assertNull(scheduleForInterval(Schedule.Once, 10))
    }

    @Test
    fun theMedianRoundsBetweenTheMiddleTwo() {
        assertEquals(4, medianOf(listOf(1L, 4L, 9L)))
        assertEquals(5, medianOf(listOf(9L, 1L, 4L, 6L)))
        assertNull(medianOf(emptyList()))
    }

    private fun chore(name: String, schedule: Schedule, assignedTo: String? = null) = ReviewedChore(name, name, schedule, assignedTo, isDeleted = false)

    private fun suggestionsFor(chore: ReviewedChore, history: List<HistoryEntry>) = report(ChoreHistory(chore, history)).suggestions

    private fun report(vararg histories: ChoreHistory) = buildCleanSweep(year, histories.toList(), emptyList(), members, emptySet(), zone)

    private fun entry(type: HistoryType, doneOn: LocalDate? = null, due: LocalDate, recorded: LocalDate = doneOn ?: due, by: String = "sarah"): HistoryEntry {
        sequence++
        // Entries recorded on the same day keep the order they were made in.
        val recordedAt = recorded.atStartOfDay(zone).toInstant().plusSeconds(sequence.toLong())
        return HistoryEntry("e$sequence", type, doneOn, members[by] ?: by, recordedAt, due, null, by)
    }

    private fun completions(count: Int, everyDays: Int, by: String = "sarah", startDay: Int = 0) = (0 until count).map { index ->
        val day = LocalDate.of(year, 1, 1).plusDays((startDay + index * everyDays).toLong())
        entry(HistoryType.Completed, doneOn = day, due = day, by = by)
    }

    private fun completionsOn(weekday: DayOfWeek, count: Int, startWeek: Int = 0) = (0 until count).map { index ->
        // Jan 4, 2027 is a Monday.
        val day = LocalDate.of(year, 1, 4).plusWeeks((startWeek + index).toLong()).plusDays((weekday.value - 1).toLong())
        entry(HistoryType.Completed, doneOn = day, due = day)
    }

    private fun monthlyCompletions(day: Int, daysLate: Int, months: Int) = (1..months).map { month ->
        val due = LocalDate.of(year, month, day)
        entry(HistoryType.Completed, doneOn = due.plusDays(daysLate.toLong()), due = due)
    }

    private fun skips(count: Int) = (0 until count).map { entry(HistoryType.Skipped, due = LocalDate.of(year, 6, 1).plusDays(it.toLong())) }

    private fun pushes(count: Int) = (0 until count).map { entry(HistoryType.Pushed, due = LocalDate.of(year, 6, 1).plusDays(it.toLong())) }

    private fun dueNows(count: Int) = (0 until count).map { entry(HistoryType.DueNow, due = LocalDate.of(year, 1, 1).plusDays(it.toLong())) }
}
