package com.thelaststudioonearth.sweephearts.ui.cleansweep

import com.thelaststudioonearth.sweephearts.data.cleansweep.ChoreStats
import com.thelaststudioonearth.sweephearts.data.cleansweep.Evidence
import com.thelaststudioonearth.sweephearts.data.cleansweep.SuggestedChange
import com.thelaststudioonearth.sweephearts.data.cleansweep.Suggestion
import com.thelaststudioonearth.sweephearts.data.Money
import com.thelaststudioonearth.sweephearts.data.shopping.FinishedTrip
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreMakerText
import java.time.DayOfWeek
import java.time.Duration
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** The Clean Sweep's wording. English only for now, so the locale is fixed. */
object CleanSweepText {
    private val locale = Locale.US

    /** "every day", "every week", "every 6 weeks", or "every 10 days". */
    fun interval(days: Int): String = when {
        days == 1 -> "every day"
        days == DAYS_PER_WEEK -> "every week"
        days % DAYS_PER_WEEK == 0 -> "every ${days / DAYS_PER_WEEK} weeks"
        else -> "every $days days"
    }

    /** Why the suggestion is made, in plain numbers. */
    fun why(suggestion: Suggestion): String {
        val name = suggestion.chore.name
        return when (val evidence = suggestion.evidence) {
            is Evidence.Avoided ->
                "$name was skipped or pushed ${evidence.skippedOrPushed} of ${evidence.occurrences} times. " +
                    "You actually did it about ${interval(evidence.medianDays)}."
            is Evidence.DoneSooner ->
                if (evidence.dueNows > 0) {
                    "$name was made due early ${evidence.dueNows} of ${evidence.occurrences} times. " +
                        "You actually did it about ${interval(evidence.medianDays)}."
                } else {
                    "You actually did $name about ${interval(evidence.medianDays)}, more often than it's scheduled."
                }
            is Evidence.OtherWeekday ->
                "$name never gets done on ${weekday(evidence.scheduled)}: " +
                    "done on ${weekday(evidence.actual)} ${evidence.timesOnActual} times out of ${evidence.completions}."
            is Evidence.UsuallyLate ->
                "$name was usually done ${times(evidence.medianDaysLate, "day")} late, across ${times(evidence.completions, "time")}."
            is Evidence.NeverDone -> {
                val avoided = listOfNotNull(
                    "skipped ${times(evidence.skips, "time")}".takeIf { evidence.skips > 0 },
                    "pushed ${times(evidence.pushes, "time")}".takeIf { evidence.pushes > 0 },
                )
                "$name wasn't done once this year: ${avoided.joinToString(" and ")}."
            }
            is Evidence.DoneByOther ->
                "$name is assigned to ${evidence.assigneeName ?: "someone who left"}, " +
                    "but ${evidence.otherName} did it ${evidence.timesByOther} of ${evidence.completions} times."
        }
    }

    /** What applying the suggestion would do, as a question. */
    fun question(suggestion: Suggestion): String = when (val change = suggestion.change) {
        is SuggestedChange.NewSchedule -> "Change to ${scheduleWords(change.schedule)}?"
        SuggestedChange.DeleteChore -> "Delete it?"
        is SuggestedChange.AssignTo -> "Assign it to ${change.name}?"
    }

    /** "Done 10 | Skipped 2 | Pushed 1 | Backdated 0 | 1.5 days late on average". */
    fun statsLine(stats: ChoreStats): String {
        val lateness = stats.averageDaysLate?.let { average ->
            val rounded = (average * 10).roundToInt() / 10.0
            if (rounded == 0.0) "on time on average" else "$rounded days late on average"
        }
        return listOfNotNull(
            "Done ${stats.done}",
            "Skipped ${stats.skipped}",
            "Pushed ${stats.pushes}",
            "Backdated ${stats.backdated}",
            lateness,
        ).joinToString(" | ")
    }

    fun choreName(stats: ChoreStats): String = if (stats.chore.isDeleted) "${stats.chore.name} (deleted)" else stats.chore.name

    private fun scheduleWords(schedule: Schedule): String = when (schedule) {
        is Schedule.EveryXDays -> interval(schedule.intervalDays)
        else -> ChoreMakerText.scheduleSummary(schedule).replaceFirstChar { it.lowercase(locale) }
    }

    /** "12 hr 5 min", "2 hr", "45 min", or "Under 1 min". */
    fun duration(duration: Duration): String {
        val hours = duration.toHours()
        val minutes = duration.toMinutes() % MINUTES_PER_HOUR
        return listOfNotNull("$hours hr".takeIf { hours > 0 }, "$minutes min".takeIf { minutes > 0 }).joinToString(" ").ifEmpty { "Under 1 min" }
    }

    /** "$182.40 on Mar 6". */
    fun biggestTrip(trip: FinishedTrip): String = "${Money.format(trip.totalCents ?: 0L)} on ${ChoreMakerText.shortDate(trip.boughtOn)}"

    /** "3 trips have no cost, so they aren't in the amounts above." */
    fun tripsWithoutCost(count: Int): String =
        if (count == 1) "1 trip has no cost, so it isn't in the amounts above." else "$count trips have no cost, so they aren't in the amounts above."

    fun timesBought(trips: Int): String = times(trips, "trip")

    fun weekday(day: DayOfWeek): String = day.getDisplayName(TextStyle.FULL, locale)

    private fun times(count: Int, unit: String) = if (count == 1) "1 $unit" else "$count ${unit}s"

    private const val DAYS_PER_WEEK = 7
    private const val MINUTES_PER_HOUR = 60
}
