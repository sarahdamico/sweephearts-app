package com.thelaststudioonearth.sweephearts.ui.kids

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.chores.ChoresRepository
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.data.vacations.HouseholdVacation
import com.thelaststudioonearth.sweephearts.data.vacations.VacationsRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class KidToDoViewModel(
    private val chores: ChoresRepository = ChoresRepository(),
    private val vacationsRepository: VacationsRepository = VacationsRepository(),
    private val clock: Clock = AppGraph.container.clock,
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private data class Target(val householdId: String, val kidUid: String)

    private val target = MutableStateFlow<Target?>(null)

    /** The kid's chores, or null until they have loaded. */
    val kidChores: StateFlow<List<HouseholdChore>?> = target.filterNotNull()
        .flatMapLatest { chores.choresAssignedTo(it.householdId, it.kidUid) }
        .reportFailures("load your chores", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val vacations: StateFlow<List<HouseholdVacation>> = target.filterNotNull()
        .flatMapLatest { vacationsRepository.vacations(it.householdId) }
        .reportFailures("load vacations", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun show(householdId: String, kidUid: String) {
        target.value = Target(householdId, kidUid)
    }

    fun today(): LocalDate = LocalDate.now(clock)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
