package com.thelaststudioonearth.sweephearts.data.cleansweep

import com.thelaststudioonearth.sweephearts.data.chores.HistoryEntry
import com.thelaststudioonearth.sweephearts.data.chores.HistoryType
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Year
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

// The year-end review in docs/features/clean-sweep.md, computed on the phone from chore history.
// Everything here is pure, so each rule can be tested with a synthetic year.

/** A chore as the review sees it. Deleted chores still count in the numbers but get no suggestions. */
data class ReviewedChore(
    val id: String,
    val name: String,
    val schedule: Schedule,
    val assignedTo: String?,
    val isDeleted: Boolean,
)

/** One chore and its history entries, from any time; the review keeps the ones in its year. */
data class ChoreHistory(val chore: ReviewedChore, val entries: List<HistoryEntry>)

/** A vacation's first and last days. */
data class VacationDays(val start: LocalDate, val end: LocalDate)

data class Headline(
    val done: Int,
    /** Completions on or before their due date, as a whole percentage; null with no completions. */
    val onTimePercent: Int?,
    val skips: Int,
    val pushes: Int,
    val backdates: Int,
    val vacationDays: Int,
)

data class ChoreStats(
    val chore: ReviewedChore,
    val done: Int,
    val skipped: Int,
    val pushes: Int,
    val backdated: Int,
    /** Average days late over completions, counting on-time ones as 0; null with no completions. */
    val averageDaysLate: Double?,
)

enum class SuggestionKind(val stored: String) {
    LessOften("lessOften"),
    MoreOften("moreOften"),
    DifferentDay("differentDay"),
    DifferentDate("differentDate"),
    Delete("delete"),
    Reassign("reassign"),
}

/** What applying a suggestion does to its chore. */
sealed interface SuggestedChange {
    data class NewSchedule(val schedule: Schedule) : SuggestedChange
    data object DeleteChore : SuggestedChange
    data class AssignTo(val uid: String, val name: String) : SuggestedChange
}

/** The numbers behind a suggestion, for explaining it in plain words. */
sealed interface Evidence {
    data class Avoided(val skippedOrPushed: Int, val occurrences: Int, val medianDays: Int) : Evidence
    data class DoneSooner(val dueNows: Int, val occurrences: Int, val medianDays: Int) : Evidence
    data class OtherWeekday(val scheduled: DayOfWeek, val actual: DayOfWeek, val timesOnActual: Int, val completions: Int) : Evidence
    data class UsuallyLate(val medianDaysLate: Int, val completions: Int) : Evidence
    data class NeverDone(val skips: Int, val pushes: Int) : Evidence
    data class DoneByOther(val assigneeName: String?, val otherName: String, val timesByOther: Int, val completions: Int) : Evidence
}

data class Suggestion(
    val chore: ReviewedChore,
    val kind: SuggestionKind,
    val change: SuggestedChange,
    val evidence: Evidence,
    /** How many of the year's occurrences point to this change; larger shows first. */
    val weight: Int,
) {
    /** How `cleanSweeps/{year}.dismissedSuggestions` records it. */
    val key: String get() = "${chore.id}:${kind.stored}"
}

data class CleanSweepReport(
    val year: Int,
    val headline: Headline,
    val suggestions: List<Suggestion>,
    /** Every chore with history this year, alphabetical. */
    val choreStats: List<ChoreStats>,
)

/** Starting thresholds from the spec, kept together so they're easy to tune. */
object CleanSweepThresholds {
    const val MIN_OCCURRENCES = 4
    const val SKIPPED_OR_PUSHED_SHARE = 0.5
    const val DUE_NOW_SHARE = 0.3
    const val FASTER_THAN_SCHEDULE_SHARE = 0.75
    const val ONE_WEEKDAY_SHARE = 0.6
    const val MIN_MEDIAN_DAYS_LATE = 3
    const val ONE_MEMBER_SHARE = 0.7
}

/**
 * Builds the [year]'s review. [members] maps uid to name for reassigning; [dismissed] holds the keys of
 * suggestions already applied or dismissed. Dates of entries that aren't completions come from their
 * `recordedAt` in [zone].
 */
fun buildCleanSweep(
    year: Int,
    chores: List<ChoreHistory>,
    vacations: List<VacationDays>,
    members: Map<String, String>,
    dismissed: Set<String>,
    zone: ZoneId,
): CleanSweepReport {
    val years = chores.map { history -> ChoreYear(history.chore, history.entries.inYear(year, zone), zone) }.filter { it.entries.isNotEmpty() }
    val completions = years.flatMap { it.completions }
    val headline = Headline(
        done = completions.size,
        onTimePercent = if (completions.isEmpty()) null else (100.0 * completions.count { it.isOnTime } / completions.size).roundToInt(),
        skips = years.sumOf { it.skipped },
        pushes = years.sumOf { it.pushes },
        backdates = years.sumOf { it.backdated },
        vacationDays = vacationDaysIn(year, vacations),
    )
    val suggestions = years
        .filter { !it.chore.isDeleted && it.occurrences >= CleanSweepThresholds.MIN_OCCURRENCES }
        .flatMap { it.suggestions(members) }
        .filterNot { it.key in dismissed }
        .sortedWith(compareByDescending<Suggestion> { it.weight }.thenBy { it.chore.name.lowercase() }.thenBy { it.kind.ordinal })
    val stats = years.map { it.stats() }.sortedWith(compareBy<ChoreStats> { it.chore.name.lowercase() }.thenBy { it.chore.name })
    return CleanSweepReport(year, headline, suggestions, stats)
}

/** The schedule a chore actually done every [medianDays] days would have, or null for a one-time chore. */
fun scheduleForInterval(current: Schedule, medianDays: Int): Schedule? = when (current) {
    Schedule.Once -> null
    is Schedule.EveryXDays -> Schedule.EveryXDays(medianDays.coerceAtLeast(1))
    is Schedule.DaysOfWeek -> current.copy(intervalWeeks = (medianDays / 7.0).roundToInt().coerceAtLeast(1))
    // A date-based schedule can't express another interval, so it becomes Every X days.
    is Schedule.DayOfMonth, is Schedule.DayOfYear -> Schedule.EveryXDays(medianDays.coerceAtLeast(1))
}

/** The schedule's average days between occurrences, or null for a one-time chore. */
fun scheduledIntervalDays(schedule: Schedule): Double? = when (schedule) {
    Schedule.Once -> null
    is Schedule.EveryXDays -> schedule.intervalDays.toDouble()
    is Schedule.DaysOfWeek -> 7.0 * schedule.intervalWeeks / schedule.daysOfWeek.size
    is Schedule.DayOfMonth -> DAYS_PER_YEAR / (12 * schedule.timesPerMonth)
    is Schedule.DayOfYear -> DAYS_PER_YEAR
}

private const val DAYS_PER_YEAR = 365.25

/** The median of [values], rounded to a whole number of days; null when there are none. */
internal fun medianOf(values: List<Long>): Int? {
    if (values.isEmpty()) return null
    val sorted = values.sorted()
    val middle = sorted.size / 2
    val median = if (sorted.size % 2 == 1) sorted[middle].toDouble() else (sorted[middle - 1] + sorted[middle]) / 2.0
    return median.roundToInt()
}

private fun vacationDaysIn(year: Int, vacations: List<VacationDays>): Int {
    val first = LocalDate.of(year, 1, 1)
    val last = LocalDate.of(year, 12, 31)
    return vacations.sumOf { vacation ->
        val start = maxOf(vacation.start, first)
        val end = minOf(vacation.end, last)
        if (end.isBefore(start)) 0 else ChronoUnit.DAYS.between(start, end).toInt() + 1
    }
}

/** The day an entry counts on: the day it was done for a completion, otherwise the day it was recorded. */
private fun HistoryEntry.countsOn(zone: ZoneId): LocalDate = doneOn ?: recordedAt.atZone(zone).toLocalDate()

private fun List<HistoryEntry>.inYear(year: Int, zone: ZoneId): List<HistoryEntry> =
    filter { it.type != HistoryType.VacationMove && it.countsOn(zone).year == year }
        .sortedWith(compareBy<HistoryEntry> { it.recordedAt }.thenBy { it.id })

private class Completion(val doneOn: LocalDate, val dueDate: LocalDate, val byUid: String, val isBackdated: Boolean) {
    val daysLate: Long get() = ChronoUnit.DAYS.between(dueDate, doneOn).coerceAtLeast(0)
    val isOnTime: Boolean get() = !doneOn.isAfter(dueDate)
}

/** One chore's year, with the spec's definitions of occurrence and pushed. */
private class ChoreYear(val chore: ReviewedChore, val entries: List<HistoryEntry>, zone: ZoneId) {
    val completions = entries.filter { it.type == HistoryType.Completed }.map { entry ->
        val doneOn = entry.doneOn ?: entry.recordedAt.atZone(zone).toLocalDate()
        Completion(doneOn, entry.dueDateBefore, entry.byUid, isBackdated = doneOn.isBefore(entry.recordedAt.atZone(zone).toLocalDate()))
    }
    val skipped = entries.count { it.type == HistoryType.Skipped }
    val pushes = entries.count { it.type == HistoryType.Pushed }
    val dueNows = entries.count { it.type == HistoryType.DueNow }
    val backdated = completions.count { it.isBackdated }

    // An occurrence is closed by a completion or a skip, and was pushed if any Push came since the
    // previous one closed.
    val occurrences = completions.size + skipped
    val pushedOccurrences: Int = run {
        var count = 0
        var pushedSinceLast = false
        entries.forEach { entry ->
            when (entry.type) {
                HistoryType.Pushed -> pushedSinceLast = true
                HistoryType.Completed, HistoryType.Skipped -> {
                    if (pushedSinceLast) count++
                    pushedSinceLast = false
                }
                else -> Unit
            }
        }
        count
    }

    private val medianDaysBetween: Int? = medianOf(completions.map { it.doneOn }.sorted().zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b) })

    fun stats() = ChoreStats(
        chore = chore,
        done = completions.size,
        skipped = skipped,
        pushes = pushes,
        backdated = backdated,
        averageDaysLate = if (completions.isEmpty()) null else completions.map { it.daysLate }.average(),
    )

    fun suggestions(members: Map<String, String>): List<Suggestion> =
        listOfNotNull(lessOften(), moreOften(), differentDay(), differentDate(), delete(), reassign(members))

    private fun suggestion(kind: SuggestionKind, change: SuggestedChange, evidence: Evidence, weight: Int) =
        Suggestion(chore, kind, change, evidence, weight)

    private fun lessOften(): Suggestion? {
        val avoided = skipped + pushedOccurrences
        if (avoided < CleanSweepThresholds.SKIPPED_OR_PUSHED_SHARE * occurrences) return null
        val median = medianDaysBetween ?: return null
        val schedule = scheduleForInterval(chore.schedule, median)?.takeIf { it != chore.schedule } ?: return null
        return suggestion(SuggestionKind.LessOften, SuggestedChange.NewSchedule(schedule), Evidence.Avoided(avoided, occurrences, median), avoided)
    }

    private fun moreOften(): Suggestion? {
        val median = medianDaysBetween ?: return null
        val interval = scheduledIntervalDays(chore.schedule) ?: return null
        val oftenMadeDueNow = dueNows >= CleanSweepThresholds.DUE_NOW_SHARE * occurrences
        val doneFasterThanScheduled = median <= CleanSweepThresholds.FASTER_THAN_SCHEDULE_SHARE * interval
        if (!oftenMadeDueNow && !doneFasterThanScheduled) return null
        val schedule = scheduleForInterval(chore.schedule, median)?.takeIf { it != chore.schedule } ?: return null
        return suggestion(SuggestionKind.MoreOften, SuggestedChange.NewSchedule(schedule), Evidence.DoneSooner(dueNows, occurrences, median), maxOf(dueNows, completions.size))
    }

    private fun differentDay(): Suggestion? {
        val schedule = chore.schedule as? Schedule.DaysOfWeek ?: return null
        if (completions.isEmpty()) return null
        val byWeekday = completions.groupingBy { it.doneOn.dayOfWeek }.eachCount()
        val (actual, times) = byWeekday.filterKeys { it !in schedule.daysOfWeek }.maxByOrNull { it.value } ?: return null
        if (times < CleanSweepThresholds.ONE_WEEKDAY_SHARE * completions.size) return null
        // With several scheduled days, the one it's least often done on is the one to swap.
        val replaced = schedule.daysOfWeek.sorted().minBy { byWeekday[it] ?: 0 }
        val newSchedule = schedule.copy(daysOfWeek = schedule.daysOfWeek - replaced + actual)
        return suggestion(
            SuggestionKind.DifferentDay,
            SuggestedChange.NewSchedule(newSchedule),
            Evidence.OtherWeekday(replaced, actual, times, completions.size),
            times,
        )
    }

    private fun differentDate(): Suggestion? {
        val medianLate = medianOf(completions.map { it.daysLate }) ?: return null
        if (medianLate < CleanSweepThresholds.MIN_MEDIAN_DAYS_LATE) return null
        val moved = when (val schedule = chore.schedule) {
            is Schedule.DayOfMonth -> {
                // Only a one-day schedule has a single day to move; a last-day one can't move later.
                val single = schedule.singleDay ?: return null
                if (single == Schedule.DayOfMonth.LAST_DAY) return null
                val day = single + medianLate
                Schedule.DayOfMonth(if (day > 31) Schedule.DayOfMonth.LAST_DAY else day)
            }
            is Schedule.DayOfYear -> {
                // A non-leap year, so Feb 29 never comes out of the shift.
                val date = Year.of(NON_LEAP_YEAR).atMonth(schedule.month).atDay(minOf(schedule.dayOfMonth, schedule.month.length(false))).plusDays(medianLate.toLong())
                Schedule.DayOfYear(date.month, date.dayOfMonth)
            }
            else -> return null
        }
        val lateOnes = completions.count { it.daysLate > 0 }
        return suggestion(SuggestionKind.DifferentDate, SuggestedChange.NewSchedule(moved), Evidence.UsuallyLate(medianLate, completions.size), lateOnes)
    }

    private fun delete(): Suggestion? {
        if (completions.isNotEmpty() || skipped + pushes == 0) return null
        return suggestion(SuggestionKind.Delete, SuggestedChange.DeleteChore, Evidence.NeverDone(skipped, pushes), occurrences)
    }

    private fun reassign(members: Map<String, String>): Suggestion? {
        val assignee = chore.assignedTo ?: return null
        if (completions.isEmpty()) return null
        val (other, times) = completions.groupingBy { it.byUid }.eachCount()
            .filterKeys { it != assignee && it in members }
            .maxByOrNull { it.value } ?: return null
        if (times < CleanSweepThresholds.ONE_MEMBER_SHARE * completions.size) return null
        val otherName = members.getValue(other)
        return suggestion(
            SuggestionKind.Reassign,
            SuggestedChange.AssignTo(other, otherName),
            Evidence.DoneByOther(members[assignee], otherName, times, completions.size),
            times,
        )
    }

    private companion object {
        const val NON_LEAP_YEAR = 2001
    }
}
