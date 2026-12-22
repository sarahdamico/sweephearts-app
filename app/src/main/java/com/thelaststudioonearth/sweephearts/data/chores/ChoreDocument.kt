package com.thelaststudioonearth.sweephearts.data.chores

import com.thelaststudioonearth.sweephearts.schedule.Schedule
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeParseException

/**
 * Converts chores and their schedules to and from Firestore field maps, following the field names
 * in docs/data-model.md.
 */
object ChoreDocument {

    fun encodeSchedule(schedule: Schedule): Map<String, Any> = when (schedule) {
        Schedule.Once -> mapOf("type" to "once")
        is Schedule.EveryXDays -> mapOf("type" to "everyXDays", "intervalDays" to schedule.intervalDays)
        is Schedule.DaysOfWeek -> mapOf(
            "type" to "daysOfWeek",
            "daysOfWeek" to schedule.daysOfWeek.map { it.value }.sorted(),
            "intervalWeeks" to schedule.intervalWeeks,
        )
        is Schedule.DayOfMonth -> buildMap {
            put("type", "dayOfMonth")
            put("daysOfMonth", schedule.days.sorted())
            put("lastDay", schedule.lastDay)
            // Older versions of the app read only this field, so a one-day schedule keeps writing it.
            schedule.singleDay?.let { put("dayOfMonth", it) }
        }
        is Schedule.DayOfYear -> mapOf("type" to "dayOfYear", "month" to schedule.month.value, "dayOfMonth" to schedule.dayOfMonth)
    }

    /** The schedule in [fields], or null when it is missing or doesn't fit the data model. */
    fun decodeSchedule(fields: Map<*, *>?): Schedule? = runCatching {
        fun int(key: String) = (fields?.get(key) as? Number)?.toInt()
        when (fields?.get("type")) {
            "once" -> Schedule.Once
            "everyXDays" -> Schedule.EveryXDays(checkNotNull(int("intervalDays")))
            "daysOfWeek" -> Schedule.DaysOfWeek.fromIsoWeekdays(
                (fields["daysOfWeek"] as List<*>).map { (it as Number).toInt() },
                int("intervalWeeks") ?: 1,
            )
            // Chores saved before several days were allowed have only the one-day field.
            "dayOfMonth" -> (fields["daysOfMonth"] as? List<*>)
                ?.let { days -> Schedule.DayOfMonth(days.map { (it as Number).toInt() }.toSet(), lastDay = fields["lastDay"] == true) }
                ?: Schedule.DayOfMonth(checkNotNull(int("dayOfMonth")))
            "dayOfYear" -> Schedule.DayOfYear(Month.of(checkNotNull(int("month"))), checkNotNull(int("dayOfMonth")))
            else -> null
        }
    }.getOrNull()

    /**
     * The chore stored as [fields] under [id], or null when it is deleted or doesn't fit the data
     * model (such as a document written by an older version of the app).
     */
    fun decode(id: String, fields: Map<String, Any?>): HouseholdChore? {
        if (fields["deletedAt"] != null) return null
        val name = fields["name"] as? String ?: return null
        val schedule = decodeSchedule(fields["schedule"] as? Map<*, *>) ?: return null
        val dueDate = parseDate(fields["dueDate"] as? String) ?: return null
        return HouseholdChore(
            id = id,
            name = name,
            roomId = fields["roomId"] as? String,
            assignedTo = fields["assignedTo"] as? String,
            schedule = schedule,
            dueDate = dueDate,
            active = fields["active"] as? Boolean ?: true,
            vacationRule = VacationRule.fromStored(fields["vacationRule"] as? String),
            rewardCents = (fields["rewardCents"] as? Number)?.toLong(),
        )
    }

    /** The fields a person chooses in the Chore Maker, ready to write. */
    fun encodeDraft(draft: ChoreDraft): Map<String, Any?> = mapOf(
        "name" to draft.name,
        "roomId" to draft.roomId,
        "assignedTo" to draft.assignedTo,
        "schedule" to encodeSchedule(draft.schedule),
        "dueDate" to draft.dueDate.toString(),
        "vacationRule" to draft.vacationRule.stored,
        "rewardCents" to draft.rewardCents,
    )

    private fun parseDate(value: String?): LocalDate? = try {
        value?.let(LocalDate::parse)
    } catch (invalid: DateTimeParseException) {
        null
    }
}
