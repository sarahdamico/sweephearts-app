package com.thelaststudioonearth.sweephearts.ui.vacations

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.chores.ChoresRepository
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.data.user.DisplayName
import com.thelaststudioonearth.sweephearts.data.vacations.HouseholdVacation
import com.thelaststudioonearth.sweephearts.data.vacations.PlannedChore
import com.thelaststudioonearth.sweephearts.data.vacations.VacationsRepository
import com.thelaststudioonearth.sweephearts.data.vacations.planVacation
import com.thelaststudioonearth.sweephearts.data.vacations.vacationDatesProblem
import com.thelaststudioonearth.sweephearts.di.AppGraph
import com.thelaststudioonearth.sweephearts.schedule.VacationChoice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class VacationsUiState(val isSaving: Boolean = false, val errorMessage: String? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class VacationsViewModel(
    private val vacationsRepository: VacationsRepository = VacationsRepository(),
    private val choresRepository: ChoresRepository = ChoresRepository(),
    private val clock: Clock = AppGraph.container.clock,
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private val householdId = MutableStateFlow<String?>(null)

    /** The household's vacations, earliest first, or null until they have loaded. */
    val vacations: StateFlow<List<HouseholdVacation>?> = householdId.filterNotNull()
        .flatMapLatest { id -> vacationsRepository.vacations(id) }
        .reportFailures("load vacations", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val chores: StateFlow<List<HouseholdChore>?> = householdId.filterNotNull()
        .flatMapLatest { id -> choresRepository.chores(id) }
        .reportFailures("load chores", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val progress = MutableStateFlow(VacationsUiState())
    val ui: StateFlow<VacationsUiState> = progress.asStateFlow()

    fun show(householdId: String) {
        this.householdId.value = householdId
    }

    fun today(): LocalDate = LocalDate.now(clock)

    fun clearError() = progress.update { it.copy(errorMessage = null) }

    /**
     * The chores a vacation from [start] to [end] would affect. When [replacing] is an existing
     * vacation being edited, chores are planned as they'd be once its moves are undone.
     */
    fun plan(start: LocalDate, end: LocalDate, answers: Map<String, VacationChoice>, replacing: HouseholdVacation?): List<PlannedChore> {
        val current = chores.value.orEmpty()
        val baseline = replacing?.undoMovesIn(current) ?: current
        return planVacation(baseline, start, end, answers)
    }

    /** The first problem with the form, or null when it can be saved. */
    fun problem(name: String, start: LocalDate?, end: LocalDate?, plan: List<PlannedChore>, replacing: HouseholdVacation?): String? {
        val others = vacations.value.orEmpty().filter { it.id != replacing?.id }
        return when (DisplayName.validate(name)) {
            DisplayName.Validation.Empty -> "Enter a name for the vacation."
            DisplayName.Validation.TooLong -> "Use ${DisplayName.MAX_LENGTH} characters or fewer."
            is DisplayName.Validation.Valid -> vacationDatesProblem(start, end, today(), others)
                ?: if (plan.any { it.choice == null }) "Choose what happens to every chore under Your call." else null
        }
    }

    fun save(name: String, start: LocalDate?, end: LocalDate?, plan: List<PlannedChore>, replacing: HouseholdVacation?, actor: HouseholdMember, onSaved: () -> Unit) {
        val problem = problem(name, start, end, plan, replacing)
        if (problem != null || start == null || end == null) {
            progress.update { it.copy(errorMessage = problem) }
            return
        }
        run("save the vacation") { id ->
            if (replacing == null) vacationsRepository.create(id, name.trim(), start, end, plan, actor)
            else vacationsRepository.replace(id, replacing, loadedChores(), name.trim(), start, end, plan, actor)
            onSaved()
        }
    }

    fun cancel(vacation: HouseholdVacation) = run("cancel the vacation") { id ->
        vacationsRepository.cancel(id, vacation, loadedChores())
    }

    fun endEarly(vacation: HouseholdVacation) = run("end the vacation") { id ->
        vacationsRepository.endEarly(id, vacation, loadedChores(), today())
    }

    // Undoing a vacation's moves needs every chore's current due date, and a screen may not be
    // showing the chores, so this waits for them rather than reading whatever has loaded so far.
    private suspend fun loadedChores(): List<HouseholdChore> = chores.filterNotNull().first()

    private fun run(action: String, block: suspend (householdId: String) -> Unit) {
        val id = householdId.value ?: return
        if (progress.value.isSaving) return
        progress.value = VacationsUiState(isSaving = true)
        viewModelScope.launch {
            val errorMessage = try {
                block(id)
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("SweepHearts", "Couldn't $action", error)
                "Couldn't $action. Check your connection and try again."
            }
            progress.value = VacationsUiState(errorMessage = errorMessage)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
