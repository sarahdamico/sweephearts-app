package com.thelaststudioonearth.sweephearts.ui.kids

import com.thelaststudioonearth.sweephearts.ui.PullRefresh
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.Money
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.data.kids.BelowZero
import com.thelaststudioonearth.sweephearts.data.kids.WalletsRepository
import com.thelaststudioonearth.sweephearts.data.reportFailures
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WalletUiState(val isSaving: Boolean = false, val errorMessage: String? = null)

/** Every kid's wallet in a household, for parents to add to or take from. */
@OptIn(ExperimentalCoroutinesApi::class)
class ParentWalletsViewModel(
    private val repository: WalletsRepository = WalletsRepository(),
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private data class Target(val householdId: String, val kids: List<HouseholdMember>)

    private val target = MutableStateFlow<Target?>(null)

    private val pullRefresh = PullRefresh(viewModelScope, AppGraph.container.connection::retry)
    private val shownTarget = pullRefresh.restartOnRefresh(target.filterNotNull())

    /** Whether a pull to refresh is still waiting for fresh data. */
    val isRefreshing: StateFlow<Boolean> = pullRefresh.isRefreshing

    fun refresh() = pullRefresh.refresh()

    /** Each kid's balance in cents, by uid; null until they have loaded. */
    val balances: StateFlow<Map<String, Long>?> = shownTarget
        .flatMapLatest { target ->
            if (target.kids.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(target.kids.map { kid -> repository.balance(target.householdId, kid.uid) }) { values ->
                    target.kids.map { it.uid }.zip(values.toList()).toMap()
                }
            }
        }
        .let(pullRefresh::endsRefresh)
        .reportFailures("load the wallets", emptyMap(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val progress = MutableStateFlow(WalletUiState())
    val ui: StateFlow<WalletUiState> = progress.asStateFlow()

    fun show(householdId: String, kids: List<HouseholdMember>) {
        target.value = Target(householdId, kids)
    }

    fun clearError() {
        progress.value = WalletUiState()
    }

    /** Adds the amount typed as [amountText] to [kid]'s wallet, or takes it out, then calls [onDone]. */
    fun adjust(kid: HouseholdMember, amountText: String, adding: Boolean, parent: HouseholdMember, onDone: () -> Unit) {
        val householdId = target.value?.householdId ?: return
        val amount = Money.parseCents(amountText)?.takeIf { it > 0 }
        if (amount == null) {
            progress.value = WalletUiState(errorMessage = "Enter an amount from ${Money.format(1)} to ${Money.format(Money.MAX_CENTS)}.")
            return
        }
        if (progress.value.isSaving) return
        progress.value = WalletUiState(isSaving = true)
        viewModelScope.launch {
            val errorMessage = try {
                repository.adjust(householdId, kid, amount, adding, parent)
                onDone()
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // A transaction wraps what its body threw, so look for the reason underneath too.
                if (generateSequence<Throwable>(error) { it.cause }.any { it is BelowZero }) {
                    "That's more than ${kid.name} has."
                } else {
                    Log.e(TAG, "Couldn't change ${kid.name}'s wallet", error)
                    "Couldn't change the wallet. Check your connection and try again."
                }
            }
            progress.value = WalletUiState(errorMessage = errorMessage)
        }
    }

    private companion object {
        const val TAG = "SweepHearts"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}