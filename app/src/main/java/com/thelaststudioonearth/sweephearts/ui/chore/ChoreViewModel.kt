package com.thelaststudioonearth.sweephearts.ui.chore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.model.Chore
import com.thelaststudioonearth.sweephearts.data.model.FrequencyType
import com.thelaststudioonearth.sweephearts.data.model.Room
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.data.repository.ChoreRepository
import com.thelaststudioonearth.sweephearts.data.repository.RoomRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import java.time.Clock
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class ChoreViewModel(
    private val choreRepository: ChoreRepository = ChoreRepository(),
    private val roomRepository: RoomRepository = RoomRepository(),
    private val clock: Clock = AppGraph.container.clock,
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private val saveFailures = dataErrors.handlerFor("save your change")

    // Active uncompleted chores shown in Chores view
    val chores: StateFlow<List<Chore>> = choreRepository.getChores()
        .map { list -> list.filter { !it.isArchived && !it.isCompleted } }
        .reportFailures("load chores", emptyList(), dataErrors)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // All active chores shown in Chore Maker view
    val makerChores: StateFlow<List<Chore>> = choreRepository.getChores()
        .map { list -> list.filter { !it.isArchived } }
        .reportFailures("load chores", emptyList(), dataErrors)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val rooms: StateFlow<List<Room>> = roomRepository.getRooms()
        .reportFailures("load rooms", emptyList(), dataErrors)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun addRoom(name: String, onCreated: ((String) -> Unit)? = null) {
        if (name.isBlank()) return
        viewModelScope.launch(saveFailures) {
            val roomId = roomRepository.addRoom(Room(name = name.trim()))
            onCreated?.invoke(roomId)
        }
    }

    fun updateRoom(room: Room) {
        if (room.id.isBlank() || room.name.isBlank()) return
        viewModelScope.launch(saveFailures) {
            roomRepository.updateRoom(room)
        }
    }

    fun deleteRoom(roomId: String) {
        if (roomId.isBlank()) return
        viewModelScope.launch(saveFailures) {
            roomRepository.deleteRoom(roomId)
        }
    }

    fun addChore(
        title: String,
        roomId: String = "",
        roomName: String = "",
        frequencyType: String = FrequencyType.ONE_TIME.displayName,
        frequencyDetails: String = "",
        assignedTo: String = "",
        dueDate: String = ""
    ) {
        if (title.isBlank()) return
        viewModelScope.launch(saveFailures) {
            val formattedDueDate = if (dueDate.isBlank()) {
                LocalDate.now(clock).format(DateTimeFormatter.ISO_LOCAL_DATE)
            } else {
                dueDate.trim()
            }

            val chore = Chore(
                title = title.trim(),
                roomId = roomId,
                roomName = roomName,
                frequencyType = frequencyType,
                frequencyDetails = frequencyDetails,
                assignedTo = assignedTo.trim(),
                dueDate = formattedDueDate,
                isCompleted = false,
                isArchived = false,
                isTemplate = false
            )
            choreRepository.addChore(chore)
        }
    }

    fun updateChore(chore: Chore) {
        if (chore.id.isBlank()) return
        viewModelScope.launch(saveFailures) {
            choreRepository.updateChore(chore)
        }
    }

    fun toggleChoreCompletion(chore: Chore) {
        viewModelScope.launch(saveFailures) {
            if (chore.isArchived || chore.isCompleted) return@launch

            val now = clock.millis()
            val freqType = FrequencyType.fromDisplayName(chore.frequencyType)

            if (freqType != FrequencyType.ONE_TIME && freqType != FrequencyType.SPECIFIC_DATE) {
                // 1. Log a completed record in Settings -> Completed Chores
                val completedRecord = chore.copy(
                    id = "",
                    isCompleted = true,
                    isArchived = true,
                    completedAt = now
                )
                choreRepository.addChore(completedRecord)

                // 2. Instantly redate the recurring chore in-place to its next occurrence date
                val nextDueDate = calculateNextOccurrenceDate(freqType, chore.frequencyDetails, chore.dueDate)
                val updatedChore = chore.copy(
                    isCompleted = false,
                    isArchived = false,
                    dueDate = nextDueDate,
                    completedAt = 0L
                )
                choreRepository.updateChore(updatedChore)
            } else {
                // One-time chore: archive/complete it (moves to Completed Chores in Settings)
                val archivedChore = chore.copy(
                    isCompleted = true,
                    isArchived = true,
                    completedAt = now
                )
                choreRepository.updateChore(archivedChore)
            }
        }
    }

    fun deleteChore(chore: Chore) {
        viewModelScope.launch(saveFailures) {
            choreRepository.archiveChore(chore)
        }
    }

    private fun calculateNextOccurrenceDate(
        freqType: FrequencyType,
        freqDetails: String,
        currentDueDateStr: String,
        today: LocalDate = LocalDate.now(clock)
    ): String {
        return when (freqType) {
            FrequencyType.DAYS_OF_WEEK -> {
                val selectedDays = freqDetails.split(", ").mapNotNull { parseDayOfWeek(it) }.toSet()
                if (selectedDays.isEmpty()) {
                    today.plusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE)
                } else {
                    var d = today.plusDays(1)
                    var found: LocalDate? = null
                    for (step in 0..14) {
                        if (selectedDays.contains(d.dayOfWeek)) {
                            found = d
                            break
                        }
                        d = d.plusDays(1)
                    }
                    (found ?: today.plusDays(1)).format(DateTimeFormatter.ISO_LOCAL_DATE)
                }
            }

            FrequencyType.DAY_OF_MONTH -> {
                val dayNum = freqDetails.filter { it.isDigit() }.toIntOrNull()
                if (dayNum != null && dayNum in 1..31) {
                    val targetDate = try {
                        val candidate = today.withDayOfMonth(dayNum)
                        if (candidate.compareTo(today) > 0) {
                            candidate
                        } else {
                            today.plusMonths(1).withDayOfMonth(dayNum)
                        }
                    } catch (_: Exception) {
                        today.plusMonths(1)
                    }
                    targetDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
                } else {
                    today.plusMonths(1).format(DateTimeFormatter.ISO_LOCAL_DATE)
                }
            }

            FrequencyType.EVERY_X_DAYS -> {
                val interval = freqDetails.filter { it.isDigit() }.toLongOrNull() ?: 1L
                val baseDate = try {
                    val parsed = LocalDate.parse(currentDueDateStr, DateTimeFormatter.ISO_LOCAL_DATE)
                    if (parsed.compareTo(today) > 0) parsed else today
                } catch (_: Exception) {
                    today
                }
                baseDate.plusDays(interval).format(DateTimeFormatter.ISO_LOCAL_DATE)
            }

            FrequencyType.ONE_TIME, FrequencyType.SPECIFIC_DATE -> {
                currentDueDateStr
            }
        }
    }

    private fun parseDayOfWeek(dayStr: String): DayOfWeek? {
        return when (dayStr.trim().lowercase()) {
            "mon", "monday" -> DayOfWeek.MONDAY
            "tue", "tuesday" -> DayOfWeek.TUESDAY
            "wed", "wednesday" -> DayOfWeek.WEDNESDAY
            "thu", "thursday" -> DayOfWeek.THURSDAY
            "fri", "friday" -> DayOfWeek.FRIDAY
            "sat", "saturday" -> DayOfWeek.SATURDAY
            "sun", "sunday" -> DayOfWeek.SUNDAY
            else -> null
        }
    }
}
