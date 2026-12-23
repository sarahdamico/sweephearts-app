package com.thelaststudioonearth.sweephearts.ui.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.household.Household
import com.thelaststudioonearth.sweephearts.data.household.HouseholdRepository
import com.thelaststudioonearth.sweephearts.data.household.MemberRole
import com.thelaststudioonearth.sweephearts.data.reminders.ChoreReminder
import com.thelaststudioonearth.sweephearts.data.reminders.RemindersRepository
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.di.AppGraph
import com.thelaststudioonearth.sweephearts.reminders.ReminderScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The Reminders page: the household, and the reminders the viewer may see in it. */
@OptIn(ExperimentalCoroutinesApi::class)
class RemindersViewModel(
    private val reminders: RemindersRepository = RemindersRepository(),
    private val households: HouseholdRepository = HouseholdRepository(),
    private val scheduler: ReminderScheduler = AppGraph.container.reminderScheduler,
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private data class Target(val householdId: String, val viewerUid: String)

    private val target = MutableStateFlow<Target?>(null)

    val household: StateFlow<Household?> = target.filterNotNull()
        .flatMapLatest { households.household(it.householdId) }
        .reportFailures("load the household", null, dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /**
     * Every reminder in the household for a parent; a kid's own for a kid, which is all a kid may
     * read. It waits for the household so the first query already knows which. Null until loaded.
     */
    val reminderList: StateFlow<List<ChoreReminder>?> = target.filterNotNull()
        .flatMapLatest { target ->
            households.household(target.householdId).filterNotNull()
                .map { it.roleOf(target.viewerUid) == MemberRole.Kid }
                .distinctUntilChanged()
                .flatMapLatest { viewerIsKid -> reminders.reminders(target.householdId, forUid = target.viewerUid.takeIf { viewerIsKid }) }
        }
        .reportFailures("load reminders", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun show(householdId: String, viewerUid: String) {
        target.value = Target(householdId, viewerUid)
    }

    fun save(reminder: ChoreReminder) = change("save the reminder") { reminders.save(reminder) }

    fun setEnabled(reminder: ChoreReminder, enabled: Boolean) = change("turn the reminder ${if (enabled) "on" else "off"}") {
        reminders.setEnabled(reminder, enabled)
    }

    fun delete(reminder: ChoreReminder) = change("delete the reminder") { reminders.delete(reminder) }

    /** Runs [write], then resets this phone's alarms; a reminder for someone else rings on their phone after its next sync. */
    private fun change(action: String, write: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                write()
                scheduler.sync()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                dataErrors.report(action, error)
            }
        }
    }

    companion object {
        /** Who the viewer sets reminders for: themselves, and every kid when they're a parent. */
        fun targets(household: Household, viewerUid: String): List<String> {
            val viewerIsKid = household.roleOf(viewerUid) == MemberRole.Kid
            val kids = if (viewerIsKid) emptyList() else household.members.filter { it.role == MemberRole.Kid }.map { it.uid }
            return listOf(viewerUid) + kids.filter { it != viewerUid }
        }
    }
}

private const val STOP_TIMEOUT_MS = 5_000L
