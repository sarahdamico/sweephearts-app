package com.thelaststudioonearth.sweephearts.schedule

import java.time.LocalDate

/**
 * What happens to a chore's occurrences inside one vacation (docs/features/vacations.md). [stored] is
 * the value kept in a vacation's `choices`.
 */
enum class VacationChoice(val stored: String) {
    Before("before"),
    After("after"),
    BeforeAndAfter("beforeAndAfter"),
    Skip("skip"),
    ;

    companion object {
        fun fromStored(value: String?): VacationChoice? = entries.firstOrNull { it.stored == value }
    }
}

/** A vacation from [start] to [end] (both inclusive) as it applies to one chore. */
data class ChoreVacation(val start: LocalDate, val end: LocalDate, val choice: VacationChoice) {
    init {
        require(!end.isBefore(start)) { "A vacation can't end ($end) before it starts ($start)" }
    }

    operator fun contains(date: LocalDate) = !date.isBefore(start) && !date.isAfter(end)
}

/**
 * Replaces [candidate], the schedule's own next date, when it falls inside a vacation. However many
 * occurrences fall inside, they collapse into the vacation's replacements: the day before (Before),
 * the day after (After), the day before and then the day after (BeforeAndAfter), or none (Skip,
 * meaning the first occurrence after the vacation). A replacement on or before [basis] (the date the
 * last action covered) has already happened, so the next one applies instead.
 *
 * Returns null when nothing is left, such as a one-time chore whose only occurrence is skipped.
 */
fun applyVacations(schedule: Schedule, candidate: LocalDate, basis: LocalDate, vacations: List<ChoreVacation>): LocalDate? {
    var date = candidate
    // Vacations can't overlap, but a replacement can land in the next one; each pass moves past one.
    repeat(vacations.size + 1) {
        val vacation = vacations.firstOrNull { date in it } ?: return date
        val dayBefore = vacation.start.minusDays(1).takeIf { it.isAfter(basis) }
        date = when (vacation.choice) {
            VacationChoice.Before -> dayBefore ?: firstOccurrenceAfter(schedule, date, vacation.end) ?: return null
            VacationChoice.After -> vacation.end.plusDays(1)
            VacationChoice.BeforeAndAfter -> dayBefore ?: vacation.end.plusDays(1)
            VacationChoice.Skip -> firstOccurrenceAfter(schedule, date, vacation.end) ?: return null
        }
    }
    return date
}

/**
 * The first date the schedule allows after [end], following on from [from] as if every occurrence
 * were done on time. Null for a one-time chore, which has no later occurrence.
 */
fun firstOccurrenceAfter(schedule: Schedule, from: LocalDate, end: LocalDate): LocalDate? {
    var occurrence = from
    while (!occurrence.isAfter(end)) {
        occurrence = naturalNextDueDate(schedule, occurrence, ChoreAction.Completed(occurrence), occurrence) ?: return null
    }
    return occurrence
}

/**
 * The chore's first occurrence inside [vacation], starting from its current due date and following its
 * schedule, or null when none falls inside. This decides whether a vacation affects the chore.
 */
fun firstOccurrenceInside(schedule: Schedule, dueDate: LocalDate, vacation: ChoreVacation): LocalDate? {
    var occurrence = dueDate
    while (!occurrence.isAfter(vacation.end)) {
        if (occurrence in vacation) return occurrence
        occurrence = naturalNextDueDate(schedule, occurrence, ChoreAction.Completed(occurrence), occurrence) ?: return null
    }
    return null
}

/**
 * Where a chore currently due on [dueDate] goes when a vacation is set up: its replacement date when
 * the due date falls inside [vacation], [dueDate] unchanged when it doesn't, or null when a one-time
 * chore is skipped. Later occurrences inside the vacation are handled as they come up, by
 * [nextDueDate].
 */
fun dueDateWithVacation(schedule: Schedule, dueDate: LocalDate, vacation: ChoreVacation): LocalDate? =
    if (dueDate in vacation) applyVacations(schedule, dueDate, basis = LocalDate.MIN, listOf(vacation)) else dueDate
