package com.thelaststudioonearth.sweephearts.data.reminders

import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.vacations.HouseholdVacation
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale

/**
 * A chore reminder stored under `households/{id}/reminders` (docs/features/reminders.md): at
 * [time] on each of [days], the phone of [forUid] sums up the chores due for [people], and for
 * unassigned chores too when [includesAnyone] is set.
 */
data class ChoreReminder(
    val id: String,
    val householdId: String,
    val forUid: String,
    val time: LocalTime,
    val days: Set<DayOfWeek>,
    val people: Set<String>,
    val includesAnyone: Boolean,
    val enabled: Boolean,
) {
    /** When this reminder next rings after [now], or null when it's off or has no days. */
    fun nextRingAfter(now: ZonedDateTime): ZonedDateTime? {
        if (!enabled || days.isEmpty()) return null
        // A week and a day covers every weekday, including today when its time has already passed.
        return (0L..DAYS_IN_WEEK).asSequence()
            .map { offset -> now.toLocalDate().plusDays(offset) }
            .filter { it.dayOfWeek in days }
            .map { date -> ZonedDateTime.of(date, time, now.zone) }
            .firstOrNull { it.isAfter(now) }
    }

    /**
     * The chores this reminder mentions on [today]: active ones due today or earlier that belong to
     * its people, or are unassigned when it covers Anyone. A vacation day has nothing due, as on the
     * Chores tab.
     */
    fun choresToMention(chores: List<HouseholdChore>, today: LocalDate, vacations: List<HouseholdVacation>): List<HouseholdChore> {
        if (vacations.any { today in it }) return emptyList()
        return chores
            .filter { it.active && !it.dueDate.isAfter(today) }
            .filter { chore -> chore.assignedTo?.let { it in people } ?: includesAnyone }
            .sortedWith(compareBy<HouseholdChore> { it.name.lowercase() }.thenBy { it.name })
    }

    private companion object {
        const val DAYS_IN_WEEK = 7L
    }
}

/** The words for a reminder: on its card, and in the notification it posts. */
object ReminderText {
    private val locale = Locale.US

    /** "7:00 AM". */
    fun time(time: LocalTime): String {
        val hour = when (val h = time.hour % 12) { 0 -> 12; else -> h }
        val amPm = if (time.hour < 12) "AM" else "PM"
        return "%d:%02d %s".format(hour, time.minute, amPm)
    }

    /** "Every day", "Weekdays", "Weekends", or the days in order: "Mon, Wed, Fri". */
    fun days(days: Set<DayOfWeek>): String {
        val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        return when (days) {
            DayOfWeek.entries.toSet() -> "Every day"
            DayOfWeek.entries.toSet() - weekend -> "Weekdays"
            weekend -> "Weekends"
            else -> days.sorted().joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
        }
    }

    /** Who a reminder covers, by name in the household's order, with "Anyone" last: "Sarah, Alex, Anyone". */
    fun people(reminder: ChoreReminder, memberNames: List<Pair<String, String>>): String =
        (memberNames.filter { (uid, _) -> uid in reminder.people }.map { it.second } + listOfNotNull("Anyone".takeIf { reminder.includesAnyone }))
            .joinToString(", ")

    /** The notification's title: "3 chores due today", or "1 chore due today". */
    fun title(count: Int): String = "$count ${if (count == 1) "chore" else "chores"} due today"

    /**
     * The notification's text: the chores by name, up to [MAX_NAMED], then how many more:
     * "Dishes, Trash, Mop, Laundry, Dust, and 2 more".
     */
    fun body(chores: List<HouseholdChore>): String {
        val names = chores.map { it.name }
        if (names.size <= MAX_NAMED) return names.joinToString(", ")
        return names.take(MAX_NAMED).joinToString(", ") + ", and ${names.size - MAX_NAMED} more"
    }

    private const val MAX_NAMED = 5
}
