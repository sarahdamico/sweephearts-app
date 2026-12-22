package com.thelaststudioonearth.sweephearts.ui.chores

import com.thelaststudioonearth.sweephearts.ui.PullRefresh
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.chores.ChoreHistoryRepository
import com.thelaststudioonearth.sweephearts.data.cleansweep.CleanSweepCalendar
import com.thelaststudioonearth.sweephearts.data.cleansweep.CleanSweepRepository
import com.thelaststudioonearth.sweephearts.data.chores.ChoresRepository
import com.thelaststudioonearth.sweephearts.data.chores.HistoryType
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdRoom
import com.thelaststudioonearth.sweephearts.data.chores.RecordedAction
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.data.household.HouseholdRepository
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.data.vacations.HouseholdVacation
import com.thelaststudioonearth.sweephearts.data.vacations.VacationsRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import com.thelaststudioonearth.sweephearts.schedule.ChoreAction
import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreMakerText
import com.thelaststudioonearth.sweephearts.schedule.nextDueDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/** A year's Clean Sweep card, and the people who dismissed it for themselves. */
data class CleanSweepCard(val year: Int, val dismissedBy: Set<String>)

@OptIn(ExperimentalCoroutinesApi::class)
class ChoresViewModel(
    private val chores: ChoresRepository = ChoresRepository(),
    private val history: ChoreHistoryRepository = ChoreHistoryRepository(),
    private val households: HouseholdRepository = HouseholdRepository(),
    private val vacationsRepository: VacationsRepository = VacationsRepository(),
    private val cleanSweep: CleanSweepRepository = CleanSweepRepository(),
    private val clock: Clock = AppGraph.container.clock,
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private val householdId = MutableStateFlow<String?>(null)

    private val pullRefresh = PullRefresh(viewModelScope, AppGraph.container.connection::retry)
    private val shownHousehold = pullRefresh.restartOnRefresh(householdId.filterNotNull())

    /** Whether a pull to refresh is still waiting for fresh data. */
    val isRefreshing: StateFlow<Boolean> = pullRefresh.isRefreshing

    fun refresh() = pullRefresh.refresh()

    /** The household's chores, or null until they have loaded. */
    val choreList: StateFlow<List<HouseholdChore>?> = shownHousehold
        .flatMapLatest { id -> pullRefresh.endsRefresh(chores.chores(id)) }
        .reportFailures("load chores", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val rooms: StateFlow<List<HouseholdRoom>> = shownHousehold
        .flatMapLatest { id -> chores.rooms(id) }
        .reportFailures("load rooms", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val members: StateFlow<List<HouseholdMember>> = shownHousehold
        .flatMapLatest { id -> households.household(id) }
        .map { it?.members.orEmpty() }
        .reportFailures("load members", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** The household's vacations, or null until they have loaded. */
    val vacations: StateFlow<List<HouseholdVacation>?> = shownHousehold
        .flatMapLatest { id -> vacationsRepository.vacations(id) }
        .reportFailures("load vacations", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** The Clean Sweep card this season, or null outside Christmas Eve through January. */
    val cleanSweepCard: StateFlow<CleanSweepCard?> = householdId.filterNotNull()
        .flatMapLatest { id ->
            val year = CleanSweepCalendar.cardYear(today()) ?: return@flatMapLatest flowOf(null)
            cleanSweep.state(id, year).map { state -> CleanSweepCard(year, state.cardDismissedBy) }
        }
        .reportFailures("load The Clean Sweep", null, dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun dismissCleanSweepCard(year: Int, uid: String) {
        val id = householdId.value ?: return
        viewModelScope.launch {
            try {
                cleanSweep.dismissCard(id, year, uid)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                dataErrors.report("dismiss The Clean Sweep card", error)
            }
        }
    }

    private val undoable = MutableStateFlow<RecordedAction?>(null)

    /** The last action, while it can still be undone. */
    val lastAction: StateFlow<RecordedAction?> = undoable.asStateFlow()

    private var undoExpiry: Job? = null

    fun show(householdId: String) {
        this.householdId.value = householdId
    }

    fun today(): LocalDate = LocalDate.now(clock)

    /** Marks [chore] done today, moving it to its next due date or retiring it. */
    fun complete(chore: HouseholdChore, actor: HouseholdMember) = completeOn(chore, today(), actor)

    /** Records [chore] as done on [doneOn], which is today or earlier. */
    fun completeOn(chore: HouseholdChore, doneOn: LocalDate, actor: HouseholdMember) {
        val today = today()
        val nextDue = nextDueDate(chore.schedule, chore.dueDate, ChoreAction.Completed(doneOn), today, vacationsFor(chore))
        val summary = if (doneOn == today) "${chore.name} done" else "${chore.name} done on ${ChoreMakerText.shortDate(doneOn)}"
        act("mark ${chore.name} done") { id ->
            history.record(id, chore, HistoryType.Completed, actor, nextDue, summary, doneOn = doneOn)
        }
    }

    /** Skips this occurrence: the chore moves to its next one, or a one-time chore is retired undone. */
    fun skip(chore: HouseholdChore, actor: HouseholdMember) {
        val today = today()
        val nextDue = nextDueDate(chore.schedule, chore.dueDate, ChoreAction.Skipped, today, vacationsFor(chore))
        act("skip ${chore.name}") { id -> history.record(id, chore, HistoryType.Skipped, actor, nextDue, "${chore.name} skipped") }
    }

    /** Moves the chore's due date to [date], which is today or later. */
    fun push(chore: HouseholdChore, date: LocalDate, actor: HouseholdMember) {
        act("push ${chore.name}") { id ->
            history.record(id, chore, HistoryType.Pushed, actor, date, "${chore.name} pushed to ${ChoreMakerText.shortDate(date)}")
        }
    }

    /** Makes a future chore due today. */
    fun makeDueNow(chore: HouseholdChore, actor: HouseholdMember) {
        act("make ${chore.name} due now") { id ->
            history.record(id, chore, HistoryType.DueNow, actor, today(), "${chore.name} is due now")
        }
    }

    private fun vacationsFor(chore: HouseholdChore) = vacations.value.orEmpty().map { it.forChore(chore) }

    fun undo() {
        val action = undoable.value ?: return
        val id = householdId.value ?: return
        clearUndo()
        viewModelScope.launch {
            try {
                history.undo(id, action)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                dataErrors.report("undo that", error)
            }
        }
    }

    private fun act(description: String, record: suspend (householdId: String) -> RecordedAction) {
        val id = householdId.value ?: return
        viewModelScope.launch {
            try {
                offerUndo(record(id))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "Couldn't $description", error)
                dataErrors.report(description, error)
            }
        }
    }

    // The Undo offer lasts UNDO_WINDOW_MS of real time, timed here rather than in the UI so it
    // doesn't depend on screen animations.
    private fun offerUndo(action: RecordedAction) {
        undoExpiry?.cancel()
        undoable.value = action
        undoExpiry = viewModelScope.launch {
            delay(UNDO_WINDOW_MS)
            undoable.value = null
        }
    }

    private fun clearUndo() {
        undoExpiry?.cancel()
        undoable.value = null
    }

    private companion object {
        const val TAG = "SweepHearts"
        const val STOP_TIMEOUT_MS = 5_000L
        const val UNDO_WINDOW_MS = 5_000L
    }
}
