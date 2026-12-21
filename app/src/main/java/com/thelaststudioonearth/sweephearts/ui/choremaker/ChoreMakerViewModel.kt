package com.thelaststudioonearth.sweephearts.ui.choremaker

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.chores.ChoresRepository
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdRoom
import com.thelaststudioonearth.sweephearts.data.chores.VacationRule
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.data.household.HouseholdRepository
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.data.user.DisplayName
import com.thelaststudioonearth.sweephearts.data.vacations.HouseholdVacation
import com.thelaststudioonearth.sweephearts.data.vacations.VacationsRepository
import com.thelaststudioonearth.sweephearts.data.vacations.vacationsCovering
import com.thelaststudioonearth.sweephearts.data.vacations.withDueDateOutside
import com.thelaststudioonearth.sweephearts.di.AppGraph
import com.thelaststudioonearth.sweephearts.schedule.VacationChoice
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class ChoreMakerUiState(val isSaving: Boolean = false, val errorMessage: String? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class ChoreMakerViewModel(
    private val chores: ChoresRepository = ChoresRepository(),
    private val households: HouseholdRepository = HouseholdRepository(),
    private val vacationsRepository: VacationsRepository = VacationsRepository(),
    private val clock: Clock = AppGraph.container.clock,
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private val householdId = MutableStateFlow<String?>(null)

    /** The household's chores, or null until they have loaded. */
    val choreList: StateFlow<List<HouseholdChore>?> = householdId.filterNotNull()
        .flatMapLatest { id -> chores.chores(id) }
        .reportFailures("load chores", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val rooms: StateFlow<List<HouseholdRoom>> = householdId.filterNotNull()
        .flatMapLatest { id -> chores.rooms(id) }
        .reportFailures("load rooms", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val members: StateFlow<List<HouseholdMember>> = householdId.filterNotNull()
        .flatMapLatest { id -> households.household(id) }
        .map { it?.members.orEmpty() }
        .reportFailures("load members", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** The household's vacations; empty until they have loaded. */
    val vacations: StateFlow<List<HouseholdVacation>> = householdId.filterNotNull()
        .flatMapLatest { id -> vacationsRepository.vacations(id) }
        .reportFailures("load vacations", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val progress = MutableStateFlow(ChoreMakerUiState())
    val ui: StateFlow<ChoreMakerUiState> = progress.asStateFlow()

    fun show(householdId: String) {
        this.householdId.value = householdId
    }

    fun today(): LocalDate = LocalDate.now(clock)

    fun clearError() = progress.update { it.copy(errorMessage = null) }

    /**
     * Creates a chore, or updates [editingChoreId] when editing, then calls [onSaved]. An Ask chore
     * needs an answer in [vacationAnswers] (by vacation id) for every upcoming vacation it has an
     * occurrence inside.
     */
    fun save(form: ChoreForm, vacationAnswers: Map<String, VacationChoice>, editingChoreId: String?, createdBy: String, onSaved: () -> Unit) {
        val draft = form.toDraft()
        if (draft == null) {
            progress.update { it.copy(errorMessage = form.problem()) }
            return
        }
        val covering = vacationsCovering(draft.schedule, draft.dueDate, vacations.value, today())
        val answers = if (draft.vacationRule == VacationRule.Ask) {
            covering.associate { vacation -> vacation.id to (vacationAnswers[vacation.id] ?: editingChoreId?.let(vacation.choices::get)) }
        } else {
            emptyMap()
        }
        answers.entries.firstOrNull { it.value == null }?.let { unanswered ->
            val name = covering.first { it.id == unanswered.key }.name
            progress.update { it.copy(errorMessage = "Choose what happens to this chore during $name.") }
            return
        }
        val decided = answers.mapNotNull { (id, choice) -> choice?.let { id to it } }.toMap()
        val placed = draft.withDueDateOutside(covering, decided)
        run("save the chore") { householdId ->
            if (editingChoreId == null) chores.create(householdId, placed, createdBy, decided)
            else chores.update(householdId, editingChoreId, placed, decided)
            onSaved()
        }
    }

    fun delete(choreId: String, onDeleted: () -> Unit) = run("delete the chore") { householdId ->
        chores.delete(householdId, choreId)
        onDeleted()
    }

    fun addRoom(name: String, onAdded: (String) -> Unit) {
        val validName = validRoomName(name) ?: return
        run("add the room") { householdId -> onAdded(chores.addRoom(householdId, validName)) }
    }

    fun renameRoom(roomId: String, name: String, onRenamed: () -> Unit) {
        val validName = validRoomName(name) ?: return
        run("rename the room") { householdId ->
            chores.renameRoom(householdId, roomId, validName)
            onRenamed()
        }
    }

    fun deleteRoom(roomId: String) = run("delete the room") { householdId -> chores.deleteRoom(householdId, roomId) }

    private fun validRoomName(input: String): String? = when (val validation = DisplayName.validate(input)) {
        is DisplayName.Validation.Valid -> validation.name
        DisplayName.Validation.Empty -> null.also { progress.update { it.copy(errorMessage = "Enter a name for the room.") } }
        DisplayName.Validation.TooLong ->
            null.also { progress.update { it.copy(errorMessage = "Use ${DisplayName.MAX_LENGTH} characters or fewer.") } }
    }

    // Every change needs the server, so each shows as in progress and a failure becomes a message.
    private fun run(action: String, block: suspend (householdId: String) -> Unit) {
        val id = householdId.value ?: return
        if (progress.value.isSaving) return
        progress.value = ChoreMakerUiState(isSaving = true)
        viewModelScope.launch {
            val errorMessage = try {
                block(id)
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "Couldn't $action", error)
                "Couldn't $action. Check your connection and try again."
            }
            progress.value = ChoreMakerUiState(errorMessage = errorMessage)
        }
    }

    private companion object {
        const val TAG = "SweepHearts"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
