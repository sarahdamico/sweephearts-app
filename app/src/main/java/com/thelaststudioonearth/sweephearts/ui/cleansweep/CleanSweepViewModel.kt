package com.thelaststudioonearth.sweephearts.ui.cleansweep

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.cleansweep.CleanSweepInput
import com.thelaststudioonearth.sweephearts.data.cleansweep.CleanSweepReport
import com.thelaststudioonearth.sweephearts.data.cleansweep.CleanSweepRepository
import com.thelaststudioonearth.sweephearts.data.cleansweep.CleanSweepState
import com.thelaststudioonearth.sweephearts.data.cleansweep.GroceryReview
import com.thelaststudioonearth.sweephearts.data.cleansweep.Suggestion
import com.thelaststudioonearth.sweephearts.data.cleansweep.buildCleanSweep
import com.thelaststudioonearth.sweephearts.data.cleansweep.buildGroceryReview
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class CleanSweepUiState(val isSaving: Boolean = false, val errorMessage: String? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class CleanSweepViewModel(
    private val repository: CleanSweepRepository = CleanSweepRepository(),
    private val clock: Clock = AppGraph.container.clock,
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private data class Target(val householdId: String, val year: Int)

    private val target = MutableStateFlow<Target?>(null)
    private val input = MutableStateFlow<CleanSweepInput?>(null)

    private val state: StateFlow<CleanSweepState?> = target.filterNotNull()
        .flatMapLatest { repository.state(it.householdId, it.year) }
        .reportFailures("load The Clean Sweep", CleanSweepState.EMPTY, dataErrors)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The year's review, or null until its history has loaded. */
    val report: StateFlow<CleanSweepReport?> = combine(target, input, state) { target, input, state ->
        if (target == null || input == null || state == null) {
            null
        } else {
            buildCleanSweep(target.year, input.chores, input.vacations, input.members, state.dismissedSuggestions, clock.zone)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The year's grocery numbers, or null until they have loaded or when no trips were recorded. */
    val groceries: StateFlow<GroceryReview?> = combine(target, input) { target, input ->
        if (target == null || input == null) null else buildGroceryReview(target.year, input.shoppingTrips, LocalDate.now(clock))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val progress = MutableStateFlow(CleanSweepUiState())
    val ui: StateFlow<CleanSweepUiState> = progress.asStateFlow()

    fun show(householdId: String, year: Int) {
        val requested = Target(householdId, year)
        if (target.value == requested) return
        target.value = requested
        input.value = null
        viewModelScope.launch {
            try {
                input.value = repository.load(householdId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "Couldn't load the year's history", error)
                dataErrors.report("load The Clean Sweep", error)
            }
        }
    }

    fun apply(suggestion: Suggestion) = run("apply the suggestion") { repository.apply(it.householdId, it.year, suggestion) }

    fun dismiss(suggestion: Suggestion) = run("dismiss the suggestion") { repository.dismiss(it.householdId, it.year, suggestion) }

    private fun run(action: String, block: suspend (Target) -> Unit) {
        val current = target.value ?: return
        if (progress.value.isSaving) return
        progress.value = CleanSweepUiState(isSaving = true)
        viewModelScope.launch {
            val errorMessage = try {
                block(current)
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "Couldn't $action", error)
                "Couldn't $action. Check your connection and try again."
            }
            progress.value = CleanSweepUiState(errorMessage = errorMessage)
        }
    }

    private companion object {
        const val TAG = "SweepHearts"
    }
}
