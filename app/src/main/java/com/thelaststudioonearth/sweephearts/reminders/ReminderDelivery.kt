package com.thelaststudioonearth.sweephearts.reminders

import com.google.firebase.auth.FirebaseAuth
import com.thelaststudioonearth.sweephearts.data.chores.ChoresRepository
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.household.HouseholdRepository
import com.thelaststudioonearth.sweephearts.data.household.MemberRole
import com.thelaststudioonearth.sweephearts.data.reminders.ChoreReminder
import com.thelaststudioonearth.sweephearts.data.reminders.ReminderText
import com.thelaststudioonearth.sweephearts.data.reminders.RemindersRepository
import com.thelaststudioonearth.sweephearts.data.vacations.VacationsRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate

/** What a reminder posts: its title, the chores named in its text, and the household it's about. */
data class ReminderMessage(val reminder: ChoreReminder, val householdName: String, val chores: List<HouseholdChore>) {
    val title: String get() = ReminderText.title(chores.size)
    val body: String get() = ReminderText.body(chores)
}

/**
 * Works out what a ringing reminder should say, reading the latest from the server: the reminder
 * itself, since it may have changed on another phone, and the chores due today. Returns null when
 * there's nothing to post: the reminder is gone or off, belongs to someone else, isn't for today,
 * or no chores are due.
 */
class ReminderDelivery(
    private val auth: FirebaseAuth = AppGraph.container.auth,
    private val clock: Clock = AppGraph.container.clock,
    private val reminders: RemindersRepository = RemindersRepository(),
    private val households: HouseholdRepository = HouseholdRepository(),
    private val chores: ChoresRepository = ChoresRepository(),
    private val vacations: VacationsRepository = VacationsRepository(),
) {
    suspend fun messageFor(householdId: String, reminderId: String): ReminderMessage? {
        val uid = auth.currentUser?.uid ?: return null
        val reminder = reminders.reminder(householdId, reminderId) ?: return null
        val today = LocalDate.now(clock)
        val ringsToday = reminder.enabled && reminder.forUid == uid && today.dayOfWeek in reminder.days
        if (!ringsToday) return null
        val household = households.household(householdId).first() ?: return null
        // A kid may read only the chores assigned to them, so a kid's phone asks for just those.
        val choreList = if (household.roleOf(uid) == MemberRole.Kid) {
            chores.choresAssignedTo(householdId, uid).first()
        } else {
            chores.chores(householdId).first()
        }
        val due = reminder.choresToMention(choreList, today, vacations.vacations(householdId).first())
        return if (due.isEmpty()) null else ReminderMessage(reminder, household.name, due)
    }
}
