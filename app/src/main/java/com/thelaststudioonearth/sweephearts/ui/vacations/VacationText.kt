package com.thelaststudioonearth.sweephearts.ui.vacations

import com.thelaststudioonearth.sweephearts.data.vacations.PlannedChore
import com.thelaststudioonearth.sweephearts.schedule.VacationChoice
import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreMakerText
import java.time.LocalDate

/** The labels people pick from when a chore's vacation rule is Ask. */
val VacationChoice.label: String
    get() = when (this) {
        VacationChoice.Before -> "Before"
        VacationChoice.After -> "After"
        VacationChoice.BeforeAndAfter -> "Before and after"
        VacationChoice.Skip -> "Skip"
    }

/** "Jul 7 - Jul 13". */
fun vacationDates(start: LocalDate, end: LocalDate) = "${ChoreMakerText.shortDate(start)} - ${ChoreMakerText.shortDate(end)}"

/**
 * What a vacation from [start] to [end] does to [planned]'s first occurrence inside it:
 * "Mow lawn: Jul 9 -> Jul 14", "Water plants: Jul 8 -> Jul 6 and Jul 14", or "Clean fridge: Jul 10 -> skipped".
 */
fun moveSummary(planned: PlannedChore, start: LocalDate, end: LocalDate): String {
    val dayBefore = ChoreMakerText.shortDate(start.minusDays(1))
    val dayAfter = ChoreMakerText.shortDate(end.plusDays(1))
    val target = when (planned.choice) {
        VacationChoice.Before -> dayBefore
        VacationChoice.After -> dayAfter
        VacationChoice.BeforeAndAfter -> "$dayBefore and $dayAfter"
        VacationChoice.Skip, null -> "skipped"
    }
    return "${planned.chore.name}: ${ChoreMakerText.shortDate(planned.firstInside)} -> $target"
}