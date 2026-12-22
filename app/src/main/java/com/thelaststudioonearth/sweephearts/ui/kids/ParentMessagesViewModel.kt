package com.thelaststudioonearth.sweephearts.ui.kids

import com.thelaststudioonearth.sweephearts.ui.PullRefresh
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.data.kids.AlreadyDecided
import com.thelaststudioonearth.sweephearts.data.kids.Submission
import com.thelaststudioonearth.sweephearts.data.kids.SubmissionStatus
import com.thelaststudioonearth.sweephearts.data.kids.SubmissionsRepository
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.data.vacations.HouseholdVacation
import com.thelaststudioonearth.sweephearts.data.vacations.VacationsRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import com.thelaststudioonearth.sweephearts.schedule.ChoreAction
import com.thelaststudioonearth.sweephearts.schedule.nextDueDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class ReviewUiState(val isWorking: Boolean = false, val errorMessage: String? = null)

/** What kids sent in a household, for parents to approve or deny. */
@OptIn(ExperimentalCoroutinesApi::class)
class ParentMessagesViewModel(
    private val repository: SubmissionsRepository = SubmissionsRepository(),
    private val vacationsRepository: VacationsRepository = VacationsRepository(),
    private val clock: Clock = AppGraph.container.clock,
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private val householdId = MutableStateFlow<String?>(null)

    private val pullRefresh = PullRefresh(viewModelScope, AppGraph.container.connection::retry)
    private val shownHousehold = pullRefresh.restartOnRefresh(householdId.filterNotNull())

    /** Whether a pull to refresh is still waiting for fresh data. */
    val isRefreshing: StateFlow<Boolean> = pullRefresh.isRefreshing

    fun refresh() = pullRefresh.refresh()

    /** Every send, waiting ones first; null until they have loaded. */
    val messages: StateFlow<List<Submission>?> = shownHousehold
        .flatMapLatest { pullRefresh.endsRefresh(repository.all(it)) }
        .map(::parentMessages)
        .reportFailures("load the kids' messages", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Whether any send is waiting for a parent, for the red dot. */
    val hasWaiting: StateFlow<Boolean> = messages
        .map { list -> list.orEmpty().any { it.status == SubmissionStatus.Pending } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    private val vacations: StateFlow<List<HouseholdVacation>> = shownHousehold
        .flatMapLatest { vacationsRepository.vacations(it) }
        .reportFailures("load vacations", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val progress = MutableStateFlow(ReviewUiState())
    val ui: StateFlow<ReviewUiState> = progress.asStateFlow()

    fun show(householdId: String) {
        this.householdId.value = householdId
    }

    /** Approves [submission]: the chore is done as of the day the kid did it, and the kid is paid. */
    fun approve(submission: Submission, parent: HouseholdMember, comment: String) = run("approve ${submission.choreName}") { id ->
        val today = LocalDate.now(clock)
        repository.approve(id, submission.id, parent, comment) { chore, doneOn ->
            nextDueDate(chore.schedule, chore.dueDate, ChoreAction.Completed(doneOn), today, vacations.value.map { it.forChore(chore) })
        }
    }

    fun deny(submission: Submission, parent: HouseholdMember, comment: String) = run("deny ${submission.choreName}") { id ->
        repository.deny(id, submission.id, parent, comment)
    }

    fun clearError() {
        progress.value = ReviewUiState()
    }

    private fun run(action: String, block: suspend (householdId: String) -> Unit) {
        val id = householdId.value ?: return
        if (progress.value.isWorking) return
        progress.value = ReviewUiState(isWorking = true)
        viewModelScope.launch {
            val errorMessage = try {
                block(id)
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (decided: AlreadyDecided) {
                "Someone already reviewed that one."
            } catch (error: Exception) {
                // A transaction wraps what its body threw, so look for the reason underneath too.
                if (generateSequence<Throwable>(error) { it.cause }.any { it is AlreadyDecided }) {
                    "Someone already reviewed that one."
                } else {
                    Log.e(TAG, "Couldn't $action", error)
                    "Couldn't $action. Check your connection and try again."
                }
            }
            progress.value = ReviewUiState(errorMessage = errorMessage)
        }
    }

    private companion object {
        const val TAG = "SweepHearts"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
