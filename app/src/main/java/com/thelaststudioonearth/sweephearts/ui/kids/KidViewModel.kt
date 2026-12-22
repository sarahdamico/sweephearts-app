package com.thelaststudioonearth.sweephearts.ui.kids

import com.thelaststudioonearth.sweephearts.ui.PullRefresh
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.chores.ChoresRepository
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.data.kids.MessagesSeenRepository
import com.thelaststudioonearth.sweephearts.data.kids.Submission
import com.thelaststudioonearth.sweephearts.data.kids.SubmissionsRepository
import com.thelaststudioonearth.sweephearts.data.kids.WalletEntry
import com.thelaststudioonearth.sweephearts.data.kids.WalletsRepository
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.data.vacations.HouseholdVacation
import com.thelaststudioonearth.sweephearts.data.vacations.VacationsRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class SendUiState(val isSending: Boolean = false, val errorMessage: String? = null)

/** Everything a kid's app shows in one household: their chores, what they sent, and their messages. */
@OptIn(ExperimentalCoroutinesApi::class)
class KidViewModel(
    private val chores: ChoresRepository = ChoresRepository(),
    private val vacationsRepository: VacationsRepository = VacationsRepository(),
    private val submissionsRepository: SubmissionsRepository = SubmissionsRepository(),
    private val seenRepository: MessagesSeenRepository = MessagesSeenRepository(),
    private val walletsRepository: WalletsRepository = WalletsRepository(),
    private val clock: Clock = AppGraph.container.clock,
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private data class Target(val householdId: String, val kid: HouseholdMember)

    private val target = MutableStateFlow<Target?>(null)

    private val pullRefresh = PullRefresh(viewModelScope, AppGraph.container.connection::retry)
    private val shownTarget = pullRefresh.restartOnRefresh(target.filterNotNull())

    /** Whether a pull to refresh is still waiting for fresh data. */
    val isRefreshing: StateFlow<Boolean> = pullRefresh.isRefreshing

    fun refresh() = pullRefresh.refresh()

    /** The kid's chores, or null until they have loaded. */
    val kidChores: StateFlow<List<HouseholdChore>?> = shownTarget
        .flatMapLatest { pullRefresh.endsRefresh(chores.choresAssignedTo(it.householdId, it.kid.uid)) }
        .reportFailures("load your chores", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val vacations: StateFlow<List<HouseholdVacation>> = shownTarget
        .flatMapLatest { vacationsRepository.vacations(it.householdId) }
        .reportFailures("load vacations", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** Everything the kid sent in this household. */
    val submissions: StateFlow<List<Submission>> = shownTarget
        .flatMapLatest { submissionsRepository.forKid(it.householdId, it.kid.uid) }
        .reportFailures("load your messages", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** Whether a parent decided something since the kid last opened Messages. */
    val hasUnseenMessages: StateFlow<Boolean> = target.filterNotNull()
        .flatMapLatest { target -> combine(submissions, seenRepository.seenAt(target.kid.uid, target.householdId), ::hasUnseen) }
        .reportFailures("load your messages", false, dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    /** The kid's wallet balance in this household, or null until it has loaded. */
    val balance: StateFlow<Long?> = shownTarget
        .flatMapLatest { walletsRepository.balance(it.householdId, it.kid.uid) }
        .reportFailures("load your wallet", 0L, dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** What changed the kid's wallet, newest first. */
    val walletEntries: StateFlow<List<WalletEntry>> = shownTarget
        .flatMapLatest { walletsRepository.entries(it.householdId, it.kid.uid) }
        .reportFailures("load your wallet", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val sending = MutableStateFlow(SendUiState())
    val send: StateFlow<SendUiState> = sending.asStateFlow()

    fun show(householdId: String, kid: HouseholdMember) {
        target.value = Target(householdId, kid)
    }

    fun today(): LocalDate = LocalDate.now(clock)

    /** Sends [chore], done today, to the parents with an optional [comment], then calls [onSent]. */
    fun sendForReview(chore: HouseholdChore, comment: String, onSent: () -> Unit) {
        val current = target.value ?: return
        if (sending.value.isSending) return
        sending.value = SendUiState(isSending = true)
        viewModelScope.launch {
            val errorMessage = try {
                submissionsRepository.send(current.householdId, chore, current.kid, today(), comment)
                onSent()
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "Couldn't send ${chore.name}", error)
                "Couldn't send it. Check your connection and try again."
            }
            sending.value = SendUiState(errorMessage = errorMessage)
        }
    }

    fun clearSendError() {
        sending.value = SendUiState()
    }

    fun markMessagesSeen() {
        val current = target.value ?: return
        viewModelScope.launch {
            try {
                seenRepository.markSeen(current.kid.uid, current.householdId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Couldn't mark messages seen", error)
            }
        }
    }

    private companion object {
        const val TAG = "SweepHearts"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
