package com.thelaststudioonearth.sweephearts.data.chores

import com.thelaststudioonearth.sweephearts.schedule.Schedule
import java.time.LocalDate

/** A chore as stored under `households/{id}/chores`, in the shape docs/data-model.md defines. */
data class HouseholdChore(
    val id: String,
    val name: String,
    val roomId: String?,
    /** A member's user ID, or null for Anyone. */
    val assignedTo: String?,
    val schedule: Schedule,
    val dueDate: LocalDate,
    /** False once a one-time chore is completed or skipped. */
    val active: Boolean,
    val vacationRule: VacationRule,
    /** What an approved completion pays the kid it's assigned to; null for anyone else's chore. */
    val rewardCents: Long? = null,
)

/** What the Chore Maker form produces: everything about a chore that a person chooses. */
data class ChoreDraft(
    val name: String,
    val roomId: String?,
    val assignedTo: String?,
    val schedule: Schedule,
    val dueDate: LocalDate,
    val vacationRule: VacationRule,
    /** Set only when [assignedTo] is a kid. */
    val rewardCents: Long? = null,
)

data class HouseholdRoom(val id: String, val name: String)

/** What happens to a chore's occurrences that fall inside a vacation. */
enum class VacationRule(val stored: String, val label: String) {
    Before("before", "Before"),
    After("after", "After"),
    BeforeAndAfter("beforeAndAfter", "Before and after"),

    /** Drop the occurrences inside a vacation: the chore comes back at its first one after it. */
    Skip("skip", "Skip"),
    Ask("ask", "Ask");

    companion object {
        /** Unknown or missing values count as [Ask], the default. */
        fun fromStored(value: String?): VacationRule = entries.firstOrNull { it.stored == value } ?: Ask
    }
}
