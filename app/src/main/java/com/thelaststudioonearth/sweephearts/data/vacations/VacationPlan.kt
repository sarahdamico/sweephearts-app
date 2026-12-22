package com.thelaststudioonearth.sweephearts.data.vacations

import com.thelaststudioonearth.sweephearts.data.chores.ChoreDraft
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.VacationRule
import com.thelaststudioonearth.sweephearts.schedule.ChoreVacation
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import com.thelaststudioonearth.sweephearts.schedule.VacationChoice
import com.thelaststudioonearth.sweephearts.schedule.applyVacations
import com.thelaststudioonearth.sweephearts.schedule.dueDateWithVacation
import com.thelaststudioonearth.sweephearts.schedule.firstOccurrenceInside
import java.time.LocalDate

/** A vacation stored under `households/{id}/vacations`. */
data class HouseholdVacation(
    val id: String,
    val name: String,
    val start: LocalDate,
    val end: LocalDate,
    /** Every affected chore's choice for this vacation. */
    val choices: Map<String, VacationChoice>,
    /** The due date each chore had before this vacation moved it. */
    val originalDueDates: Map<String, LocalDate>,
    /** Where this vacation moved each chore; absent for a one-time chore it retired. */
    val movedDueDates: Map<String, LocalDate>,
    /** The vacationMove history entry written for each moved chore. */
    val moveEntryIds: Map<String, String>,
) {
    operator fun contains(date: LocalDate) = !date.isBefore(start) && !date.isAfter(end)

    /** This vacation as it applies to [chore], using its stored choice or, failing that, the chore's rule. */
    fun forChore(chore: HouseholdChore) = ChoreVacation(start, end, choices[chore.id] ?: chore.vacationRule.defaultChoice())

    /**
     * Whether the chore [choreId], currently [current] (null when it's not in the active list), is
     * still where this vacation put it. Only then is undoing the move safe; a chore someone has since
     * done, pushed, or edited keeps its newer state.
     */
    fun stillHasItsMove(choreId: String, current: HouseholdChore?): Boolean {
        if (choreId !in originalDueDates) return false
        // A missing move means the vacation retired a one-time chore.
        val movedTo = movedDueDates[choreId] ?: return current == null || !current.active
        return current?.dueDate == movedTo
    }

    /** [chores] as they'd be with this vacation's moves undone, for planning an edit of it. */
    fun undoMovesIn(chores: List<HouseholdChore>): List<HouseholdChore> = chores.map { chore ->
        val original = originalDueDates[chore.id]
        if (original != null && stillHasItsMove(chore.id, chore)) chore.copy(dueDate = original, active = true) else chore
    }
}

/** The choice a chore's rule makes on its own, or Skip for Ask when no answer was given. */
fun VacationRule.defaultChoice(): VacationChoice = when (this) {
    VacationRule.Before -> VacationChoice.Before
    VacationRule.After -> VacationChoice.After
    VacationRule.BeforeAndAfter -> VacationChoice.BeforeAndAfter
    VacationRule.Skip, VacationRule.Ask -> VacationChoice.Skip
}

/** One chore a vacation affects, and what happens to it. */
data class PlannedChore(
    val chore: HouseholdChore,
    /** The chore's first occurrence inside the vacation. */
    val firstInside: LocalDate,
    /** Null for an Ask chore that hasn't been answered yet. */
    val choice: VacationChoice?,
    val asksTheHousehold: Boolean,
) {
    /** The chore's due date once the vacation is saved; null means a one-time chore is retired. */
    fun newDueDate(start: LocalDate, end: LocalDate): LocalDate? {
        val decided = choice ?: return chore.dueDate
        return dueDateWithVacation(chore.schedule, chore.dueDate, ChoreVacation(start, end, decided))
    }
}

/**
 * The chores a vacation from [start] to [end] affects: active chores with an occurrence inside it.
 * Chores with a Before / After / Before and after / Skip rule are decided; Ask chores take their choice from
 * [answers], or stay undecided until answered.
 */
fun planVacation(chores: List<HouseholdChore>, start: LocalDate, end: LocalDate, answers: Map<String, VacationChoice>): List<PlannedChore> =
    chores.filter { it.active }.mapNotNull { chore ->
        val probe = ChoreVacation(start, end, VacationChoice.Skip)
        val firstInside = firstOccurrenceInside(chore.schedule, chore.dueDate, probe) ?: return@mapNotNull null
        val asks = chore.vacationRule == VacationRule.Ask
        PlannedChore(chore, firstInside, if (asks) answers[chore.id] else chore.vacationRule.defaultChoice(), asks)
    }.sortedWith(compareBy<PlannedChore> { it.chore.name.lowercase() }.thenBy { it.chore.name })

/** The first problem with a vacation's dates, or null when they can be saved. */
fun vacationDatesProblem(start: LocalDate?, end: LocalDate?, today: LocalDate, others: List<HouseholdVacation>): String? = when {
    start == null || end == null -> "Pick the first and last days."
    start.isBefore(today) -> "A vacation can start today at the earliest."
    end.isBefore(start) -> "The last day can't be before the first."
    others.any { !start.isAfter(it.end) && !end.isBefore(it.start) } -> "That overlaps another vacation."
    else -> null
}

/** The vacations, not yet over by [today], that a chore with [schedule] due on [dueDate] has an occurrence inside. */
fun vacationsCovering(schedule: Schedule, dueDate: LocalDate, vacations: List<HouseholdVacation>, today: LocalDate): List<HouseholdVacation> =
    vacations.filter { vacation ->
        !vacation.end.isBefore(today) &&
            firstOccurrenceInside(schedule, dueDate, ChoreVacation(vacation.start, vacation.end, VacationChoice.Skip)) != null
    }

/**
 * [draft] as it should be saved alongside [vacations]: a first due date inside one of them moves the
 * way the chore's answer in [answers] (by vacation id), or else its rule, says. A one-time chore the
 * vacation would skip keeps its date, since retiring a chore as it's saved would make no sense.
 */
fun ChoreDraft.withDueDateOutside(vacations: List<HouseholdVacation>, answers: Map<String, VacationChoice>): ChoreDraft {
    val applied = vacations.map { ChoreVacation(it.start, it.end, answers[it.id] ?: vacationRule.defaultChoice()) }
    return copy(dueDate = applyVacations(schedule, dueDate, basis = LocalDate.MIN, applied) ?: dueDate)
}
