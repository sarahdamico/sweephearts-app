package com.thelaststudioonearth.sweephearts.ui.history

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.chores.ChoreHistoryRepository
import com.thelaststudioonearth.sweephearts.data.chores.deletingRestoresChore
import com.thelaststudioonearth.sweephearts.data.history.ChoreActivity
import com.thelaststudioonearth.sweephearts.data.history.HouseholdHistoryRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/** The History tab's state: the week on show and, once loaded, its summary. */
data class HistoryUiState(
    val weekStart: LocalDate,
    val summary: WeekSummary? = null,
    val errorMessage: String? = null,
    /** A pull to refresh is reloading the week while its last summary stays on screen. */
    val isRefreshing: Boolean = false,
) {
    val isLoading: Boolean get() = summary == null && errorMessage == null
}

class HistoryViewModel(
    private val history: HouseholdHistoryRepository = HouseholdHistoryRepository(),
    private val choreHistory: ChoreHistoryRepository = ChoreHistoryRepository(),
    private val clock: Clock = AppGraph.container.clock,
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {
    private val state = MutableStateFlow(HistoryUiState(weekStartOf(today())))
    val ui: StateFlow<HistoryUiState> = state.asStateFlow()

    private var householdId: String? = null
    private var loading: Job? = null

    fun today(): LocalDate = LocalDate.now(clock)

    /** Shows this week for [householdId], reloading it every time the tab opens so it's current. */
    fun show(householdId: String) {
        this.householdId = householdId
        load(weekStartOf(today()))
    }

    fun previousWeek() = load(state.value.weekStart.minusWeeks(1))

    /** Moves a week later, but never past this week. */
    fun nextWeek() {
        val next = state.value.weekStart.plusWeeks(1)
        if (next <= weekStartOf(today())) load(next)
    }

    fun retry() = load(state.value.weekStart)

    /**
     * Deletes [activity]'s entry, then reloads the week. Like deleting from the chore's details page,
     * deleting the chore's most recent entry puts the chore back to the due date it had before it.
     */
    fun delete(activity: ChoreActivity) {
        val householdId = householdId ?: return
        viewModelScope.launch {
            try {
                val all = choreHistory.entries(householdId, activity.choreId)
                choreHistory.deleteEntry(householdId, activity.choreId, activity.entry, restoreChore = deletingRestoresChore(activity.entry, all))
                refresh()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                dataErrors.report("delete that history entry", error)
            }
        }
    }

    /** Reloads the week on show, keeping it on screen until the new one arrives. */
    fun refresh() = load(state.value.weekStart, keepShowing = true)

    private fun load(weekStart: LocalDate, keepShowing: Boolean = false) {
        val householdId = householdId ?: return
        loading?.cancel()
        state.value = if (keepShowing) state.value.copy(isRefreshing = true) else HistoryUiState(weekStart)
        loading = viewModelScope.launch {
            state.value = try {
                // A completion can be backdated after the week ends, so read a little past it.
                val activity = history.recordedBetween(householdId, weekStart, weekStart.plusWeeks(1).plusDays(BACKDATE_GRACE_DAYS), clock.zone)
                HistoryUiState(weekStart, summary = summarizeWeek(activity, weekStart, clock.zone))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("SweepHearts", "Couldn't load history", error)
                HistoryUiState(weekStart, errorMessage = "Couldn't load this week. Check your connection and try again.")
            }
        }
    }

    private companion object {
        const val BACKDATE_GRACE_DAYS = 14L
    }
}
