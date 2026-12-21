package com.thelaststudioonearth.sweephearts.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.model.Chore
import com.thelaststudioonearth.sweephearts.data.model.Room
import com.thelaststudioonearth.sweephearts.data.model.Store
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.data.repository.ChoreRepository
import com.thelaststudioonearth.sweephearts.data.repository.FirebaseTestResult
import com.thelaststudioonearth.sweephearts.data.repository.HouseholdRepository
import com.thelaststudioonearth.sweephearts.data.repository.RoomRepository
import com.thelaststudioonearth.sweephearts.data.repository.StoreRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface FirebaseTestState {
    data object Idle : FirebaseTestState
    data object Testing : FirebaseTestState
    data class Completed(val result: FirebaseTestResult) : FirebaseTestState
}

class SettingsViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val householdRepository = HouseholdRepository(application)
    private val choreRepository = ChoreRepository()
    private val roomRepository = RoomRepository()
    private val storeRepository = StoreRepository()
    private val dataErrors = AppGraph.container.dataErrors
    private val saveFailures = dataErrors.handlerFor("save your change")

    val householdId: StateFlow<String> = householdRepository.householdId
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "HH-LOADING"
        )

    val completedChores: StateFlow<List<Chore>> = choreRepository.getChores()
        .map { chores -> chores.filter { it.isArchived || it.isCompleted }.sortedByDescending { it.completedAt } }
        .reportFailures("load completed chores", emptyList(), dataErrors)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _firebaseTestState = MutableStateFlow<FirebaseTestState>(FirebaseTestState.Idle)
    val firebaseTestState: StateFlow<FirebaseTestState> = _firebaseTestState.asStateFlow()

    fun runFirebaseTest() {
        viewModelScope.launch(saveFailures) {
            _firebaseTestState.value = FirebaseTestState.Testing
            val result = householdRepository.testFirebaseConnection()
            _firebaseTestState.value = FirebaseTestState.Completed(result)
        }
    }

    fun setHouseholdId(newId: String) {
        if (newId.isBlank()) return
        viewModelScope.launch(saveFailures) {
            householdRepository.setHouseholdId(newId)
        }
    }

    fun addRoom(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch(saveFailures) {
            roomRepository.addRoom(Room(name = name.trim()))
        }
    }

    fun addStore(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch(saveFailures) {
            storeRepository.addStore(Store(name = name.trim()))
        }
    }

    fun toggleChoreCompletion(chore: Chore) {
        viewModelScope.launch(saveFailures) {
            if (chore.isArchived) {
                // Uncheck/restore back to main active chores list
                choreRepository.restoreChore(chore)
            } else {
                choreRepository.updateChore(chore.copy(isCompleted = !chore.isCompleted))
            }
        }
    }

    fun deleteChore(chore: Chore) {
        viewModelScope.launch(saveFailures) {
            // Permanently delete from database
            choreRepository.deleteChorePermanently(chore.id)
        }
    }

    fun clearAllCompletedChores() {
        viewModelScope.launch(saveFailures) {
            completedChores.value.forEach { chore ->
                choreRepository.deleteChorePermanently(chore.id)
            }
        }
    }
}
