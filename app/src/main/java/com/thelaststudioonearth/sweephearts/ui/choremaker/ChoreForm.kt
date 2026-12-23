package com.thelaststudioonearth.sweephearts.ui.choremaker

import com.thelaststudioonearth.sweephearts.data.Money
import com.thelaststudioonearth.sweephearts.data.chores.ChoreDraft
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.VacationRule
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import com.thelaststudioonearth.sweephearts.schedule.suggestedFirstDueDate
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

enum class RepeatKind(val label: String) {
    Once("One-time"),
    EveryXDays("Every X days"),
    DaysOfWeek("Days of the week"),
    DayOfMonth("Days of the month"),
    DayOfYear("Day of the year"),
}

/**
 * Everything typed into the Chore Maker form. Number fields are kept as text so a half-typed value
 * can be shown; [toDraft] checks them. The due date follows the schedule's suggestion until the person
 * picks a date themselves.
 */
data class ChoreForm(
    val name: String = "",
    val roomId: String? = null,
    val assignedTo: String? = null,
    val repeat: RepeatKind = RepeatKind.Once,
    val intervalDays: String = "1",
    val weekdays: Set<DayOfWeek> = emptySet(),
    val intervalWeeks: String = "1",
    /** The days of the month picked, 1-31. */
    val daysOfMonth: Set<Int> = emptySet(),
    /** Whether the month's last day is picked too. */
    val lastDayOfMonth: Boolean = false,
    val yearMonth: Month = Month.JANUARY,
    val yearDay: Int = 1,
    val vacationRule: VacationRule = VacationRule.Ask,
    val dueDate: LocalDate,
    val dueDateChosen: Boolean = false,
    /** Whether [assignedTo] is a kid, whose chores pay [amount]. */
    val assigneeIsKid: Boolean = false,
    /** Dollars as typed, such as "1.50"; only used for a kid's chore. */
    val amount: String = "",
) {
    /** The schedule the form describes, or null while a setting is missing or out of range. */
    fun schedule(): Schedule? = runCatching {
        when (repeat) {
            RepeatKind.Once -> Schedule.Once
            RepeatKind.EveryXDays -> Schedule.EveryXDays(checkNotNull(intervalDays.trim().toIntOrNull()))
            RepeatKind.DaysOfWeek -> Schedule.DaysOfWeek(weekdays, checkNotNull(intervalWeeks.trim().toIntOrNull()))
            RepeatKind.DayOfMonth -> Schedule.DayOfMonth(daysOfMonth, lastDayOfMonth)
            RepeatKind.DayOfYear -> Schedule.DayOfYear(yearMonth, yearDay)
        }
    }.getOrNull()

    /** Applies a change to the schedule settings, moving the due date to the new suggestion unless one was chosen. */
    fun withSchedule(today: LocalDate, change: (ChoreForm) -> ChoreForm): ChoreForm {
        val changed = change(this)
        val schedule = changed.schedule() ?: return changed
        return if (changed.dueDateChosen) changed else changed.copy(dueDate = suggestedFirstDueDate(schedule, today))
    }

    fun withChosenDueDate(date: LocalDate) = copy(dueDate = date, dueDateChosen = true)

    /** The first problem to fix before saving, or null when the form can be saved. */
    fun problem(): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Enter a name for the chore."
            trimmed.length > MAX_NAME_LENGTH -> "Use $MAX_NAME_LENGTH characters or fewer."
            repeat == RepeatKind.EveryXDays && intervalDays.trim().toIntOrNull()?.takeIf { it >= 1 } == null ->
                "Repeat every 1 day or more."
            repeat == RepeatKind.DaysOfWeek && weekdays.isEmpty() -> "Pick at least one day of the week."
            repeat == RepeatKind.DaysOfWeek && intervalWeeks.trim().toIntOrNull()?.takeIf { it >= 1 } == null ->
                "Repeat every 1 week or more."
            repeat == RepeatKind.DayOfMonth && daysOfMonth.isEmpty() && !lastDayOfMonth -> "Pick at least one day of the month."
            schedule() == null -> "Check the repeat settings."
            assigneeIsKid && (Money.parseCents(amount) ?: 0L) <= 0L ->
                "Enter what the chore pays, from ${Money.format(1)} to ${Money.format(Money.MAX_CENTS)}."
            else -> null
        }
    }

    fun toDraft(): ChoreDraft? {
        if (problem() != null) return null
        return ChoreDraft(
            name = name.trim(),
            roomId = roomId,
            assignedTo = assignedTo,
            schedule = checkNotNull(schedule()),
            dueDate = dueDate,
            vacationRule = vacationRule,
            rewardCents = if (assigneeIsKid) Money.parseCents(amount) else null,
        )
    }

    companion object {
        const val MAX_NAME_LENGTH = 60

        /**
         * A blank form for a new chore, due on the first date its schedule allows. It starts as a
         * one-time chore, or as every 7 days when [repeatsWeekly], for places that list only chores
         * that repeat.
         */
        fun new(today: LocalDate, repeatsWeekly: Boolean = false): ChoreForm =
            if (repeatsWeekly) {
                ChoreForm(repeat = RepeatKind.EveryXDays, intervalDays = "7", dueDate = suggestedFirstDueDate(Schedule.EveryXDays(7), today))
            } else {
                ChoreForm(dueDate = suggestedFirstDueDate(Schedule.Once, today))
            }

        /** The form for editing [chore], keeping its current due date. [assigneeIsKid] says who it's assigned to. */
        fun editing(chore: HouseholdChore, assigneeIsKid: Boolean = false): ChoreForm {
            val base = ChoreForm(
                name = chore.name,
                roomId = chore.roomId,
                assignedTo = chore.assignedTo,
                vacationRule = chore.vacationRule,
                dueDate = chore.dueDate,
                // An existing due date was chosen once already; keep it until the schedule changes.
                dueDateChosen = false,
                assigneeIsKid = assigneeIsKid,
                amount = chore.rewardCents?.let { Money.plain(it) }.orEmpty(),
            )
            return when (val schedule = chore.schedule) {
                Schedule.Once -> base.copy(repeat = RepeatKind.Once)
                is Schedule.EveryXDays -> base.copy(repeat = RepeatKind.EveryXDays, intervalDays = schedule.intervalDays.toString())
                is Schedule.DaysOfWeek -> base.copy(
                    repeat = RepeatKind.DaysOfWeek,
                    weekdays = schedule.daysOfWeek,
                    intervalWeeks = schedule.intervalWeeks.toString(),
                )
                is Schedule.DayOfMonth -> base.copy(repeat = RepeatKind.DayOfMonth, daysOfMonth = schedule.days, lastDayOfMonth = schedule.lastDay)
                is Schedule.DayOfYear -> base.copy(repeat = RepeatKind.DayOfYear, yearMonth = schedule.month, yearDay = schedule.dayOfMonth)
            }
        }
    }
}
