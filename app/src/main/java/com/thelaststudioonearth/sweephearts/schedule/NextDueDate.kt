package com.thelaststudioonearth.sweephearts.schedule

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/*
 * The next-due-date rules from docs/features/chores.md ("Next due date"). Pure functions of their
 * arguments: callers pass "today" from the injected clock, so nothing here reads the system clock.
 */

/**
 * The chore's due date after [action], or null when the chore is retired (a one-time chore that was
 * completed or skipped).
 *
 * [currentDueDate] is the chore's due date before the action. For days-of-week schedules it also
 * anchors the "on" weeks: its week is on, and so is every `intervalWeeks`th week after it.
 *
 * [vacations] are the household's vacations as they apply to this chore: a date that would land
 * inside one is replaced according to its choice (see [applyVacations]).
 */
fun nextDueDate(
    schedule: Schedule,
    currentDueDate: LocalDate,
    action: ChoreAction,
    today: LocalDate,
    vacations: List<ChoreVacation> = emptyList(),
): LocalDate? {
    val natural = naturalNextDueDate(schedule, currentDueDate, action, today) ?: return null
    val actionDate = if (action is ChoreAction.Completed) action.doneOn else today
    return applyVacations(schedule, natural, basis = maxOf(actionDate, currentDueDate), vacations)
}

/** [nextDueDate] without vacations: the schedule's own next date. */
internal fun naturalNextDueDate(
    schedule: Schedule,
    currentDueDate: LocalDate,
    action: ChoreAction,
    today: LocalDate,
): LocalDate? {
    // D in the spec: the completion date, or today for a skip.
    val actionDate = when (action) {
        is ChoreAction.Completed -> {
            // Backdate only offers today or earlier; a future date means the caller mixed up dates.
            require(!action.doneOn.isAfter(today)) {
                "doneOn ${action.doneOn} is after today $today"
            }
            action.doneOn
        }
        ChoreAction.Skipped -> today
    }
    // Acting early never pulls the schedule forward, and acting late never makes the chore owe the
    // occurrences it missed: either way the next date comes after whichever is later.
    val basis = maxOf(actionDate, currentDueDate)

    return when (schedule) {
        Schedule.Once -> null
        // Every X days counts from when it was actually done, even if that was before the due date,
        // because the point is the gap between doings. A skip has no doing, so it counts from the
        // basis instead.
        is Schedule.EveryXDays -> when (action) {
            is ChoreAction.Completed -> action.doneOn.plusDays(schedule.intervalDays.toLong())
            ChoreAction.Skipped -> basis.plusDays(schedule.intervalDays.toLong())
        }
        is Schedule.DaysOfWeek -> firstScheduledWeekdayAfter(
            basis = basis,
            schedule = schedule,
            anchorWeekStart = weekStart(currentDueDate),
        )
        is Schedule.DayOfMonth -> firstDayOfMonthAfter(basis, schedule)
        is Schedule.DayOfYear -> firstDayOfYearAfter(basis, schedule)
    }
}

/**
 * The Chore Maker form's suggested due date: the first date on or after [today] that [schedule]
 * allows.
 *
 * For days-of-week schedules any scheduled weekday qualifies, because the chosen due date is what
 * defines the "on" weeks from then on.
 */
fun suggestedFirstDueDate(schedule: Schedule, today: LocalDate): LocalDate {
    // "On or after today" is "after yesterday", which lets the monthly and yearly helpers do the
    // work.
    val yesterday = today.minusDays(1)
    return when (schedule) {
        Schedule.Once, is Schedule.EveryXDays -> today
        // No week is "on" yet: the chosen date will anchor the cycle, so the interval doesn't
        // apply and the nearest scheduled weekday, at most 6 days away, is the suggestion.
        is Schedule.DaysOfWeek -> generateSequence(today) { it.plusDays(1) }
            .first { it.dayOfWeek in schedule.daysOfWeek }
        is Schedule.DayOfMonth -> firstDayOfMonthAfter(yesterday, schedule)
        is Schedule.DayOfYear -> firstDayOfYearAfter(yesterday, schedule)
    }
}

/** The Monday starting the Monday-Sunday week that contains [date]. */
private fun weekStart(date: LocalDate): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

private fun firstScheduledWeekdayAfter(
    basis: LocalDate,
    schedule: Schedule.DaysOfWeek,
    anchorWeekStart: LocalDate,
): LocalDate {
    val intervalWeeks = schedule.intervalWeeks.toLong()
    var candidate = basis.plusDays(1)
    // Terminates within intervalWeeks + 1 weeks: every on-week contains each scheduled weekday.
    while (true) {
        val candidateWeekStart = weekStart(candidate)
        // Counted in whole weeks from the anchor rather than by ISO week number, so a 53-week year
        // doesn't shift the cycle.
        val weeksIntoCycle = Math.floorMod(
            ChronoUnit.WEEKS.between(anchorWeekStart, candidateWeekStart),
            intervalWeeks,
        )
        if (weeksIntoCycle != 0L) {
            candidate = candidateWeekStart.plusWeeks(intervalWeeks - weeksIntoCycle)
        } else if (candidate.dayOfWeek in schedule.daysOfWeek) {
            return candidate
        } else {
            candidate = candidate.plusDays(1)
        }
    }
}

private fun firstDayOfMonthAfter(basis: LocalDate, schedule: Schedule.DayOfMonth): LocalDate {
    val firstOfMonth = basis.withDayOfMonth(1)
    return occurrencesInMonth(firstOfMonth, schedule).firstOrNull { it.isAfter(basis) }
        ?: occurrencesInMonth(firstOfMonth.plusMonths(1), schedule).first()
}

/** The schedule's dates in the month starting [firstOfMonth], in order, each day the month lacks moved to its last day. */
private fun occurrencesInMonth(firstOfMonth: LocalDate, schedule: Schedule.DayOfMonth): List<LocalDate> {
    val monthLength = firstOfMonth.lengthOfMonth()
    val days = schedule.days.map { minOf(it, monthLength) } + listOfNotNull(monthLength.takeIf { schedule.lastDay })
    return days.distinct().sorted().map(firstOfMonth::withDayOfMonth)
}

/** The schedule's day in the month starting [firstOfMonth], moved to the last day if it's missing. */
private fun occurrenceInMonth(firstOfMonth: LocalDate, dayOfMonth: Int): LocalDate {
    val monthLength = firstOfMonth.lengthOfMonth()
    val day = if (dayOfMonth == Schedule.DayOfMonth.LAST_DAY) {
        monthLength
    } else {
        minOf(dayOfMonth, monthLength)
    }
    return firstOfMonth.withDayOfMonth(day)
}

private fun firstDayOfYearAfter(basis: LocalDate, schedule: Schedule.DayOfYear): LocalDate {
    val thisYear = occurrenceInYear(basis.year, schedule)
    return if (thisYear.isAfter(basis)) thisYear else occurrenceInYear(basis.year + 1, schedule)
}

private fun occurrenceInYear(year: Int, schedule: Schedule.DayOfYear): LocalDate =
    occurrenceInMonth(LocalDate.of(year, schedule.month, 1), schedule.dayOfMonth)
