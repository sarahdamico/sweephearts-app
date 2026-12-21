package com.thelaststudioonearth.sweephearts.ui.choremaker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdRoom
import com.thelaststudioonearth.sweephearts.data.chores.VacationRule
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneOffset

const val CHORE_NAME_FIELD_TAG = "choreNameField"
const val ROOM_PICKER_TAG = "roomPicker"
const val ASSIGNEE_PICKER_TAG = "assigneePicker"
const val REPEAT_PICKER_TAG = "repeatPicker"
const val VACATION_PICKER_TAG = "vacationPicker"
const val INTERVAL_DAYS_FIELD_TAG = "intervalDaysField"
const val INTERVAL_WEEKS_FIELD_TAG = "intervalWeeksField"
const val DAY_OF_MONTH_PICKER_TAG = "dayOfMonthPicker"
const val YEAR_MONTH_PICKER_TAG = "yearMonthPicker"
const val YEAR_DAY_PICKER_TAG = "yearDayPicker"
const val DUE_DATE_TEXT_TAG = "dueDateText"
const val CHANGE_DUE_DATE_TAG = "changeDueDate"
const val SAVE_CHORE_TAG = "saveChore"
const val DELETE_CHORE_TAG = "deleteChore"
const val CONFIRM_DELETE_CHORE_TAG = "confirmDeleteChore"

private const val NEW_ROOM_OPTION = "+ New room"
private const val NO_ROOM_OPTION = "No room"
private const val ANYONE_OPTION = "Anyone"
private const val LAST_DAY_OPTION = "Last day"

/** The Chore Maker's create and edit form, shown full screen. */
@Composable
fun ChoreEditorDialog(
    existing: HouseholdChore?,
    rooms: List<HouseholdRoom>,
    members: List<HouseholdMember>,
    viewerUid: String,
    today: LocalDate,
    state: ChoreMakerUiState,
    onAddRoom: (String, (String) -> Unit) -> Unit,
    onSave: (ChoreForm) -> Unit,
    onDelete: (HouseholdChore) -> Unit,
    onDismiss: () -> Unit,
) {
    var form by remember(existing?.id) { mutableStateOf(existing?.let(ChoreForm::editing) ?: ChoreForm.new(today)) }
    var addingRoom by remember { mutableStateOf(false) }
    var pickingDate by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    val updateSchedule: ((ChoreForm) -> ChoreForm) -> Unit = { change -> form = form.withSchedule(today, change) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(if (existing == null) "New chore" else "Edit chore", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { form = form.copy(name = it) },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag(CHORE_NAME_FIELD_TAG),
                )

                val roomOptions = listOf(NO_ROOM_OPTION) + rooms.sortedBy { it.name.lowercase() }.map { it.name } + NEW_ROOM_OPTION
                ChoicePicker(
                    label = "Room",
                    selected = rooms.find { it.id == form.roomId }?.name ?: NO_ROOM_OPTION,
                    options = roomOptions,
                    tag = ROOM_PICKER_TAG,
                ) { choice ->
                    when (choice) {
                        NEW_ROOM_OPTION -> addingRoom = true
                        NO_ROOM_OPTION -> form = form.copy(roomId = null)
                        else -> form = form.copy(roomId = rooms.find { it.name == choice }?.id)
                    }
                }

                val memberOptions = members.map { if (it.uid == viewerUid) "${it.name} (you)" to it.uid else it.name to it.uid }
                ChoicePicker(
                    label = "Assigned to",
                    selected = memberOptions.find { it.second == form.assignedTo }?.first ?: ANYONE_OPTION,
                    options = listOf(ANYONE_OPTION) + memberOptions.map { it.first },
                    tag = ASSIGNEE_PICKER_TAG,
                ) { choice -> form = form.copy(assignedTo = memberOptions.find { it.first == choice }?.second) }

                ChoicePicker(
                    label = "Repeat",
                    selected = form.repeat.label,
                    options = RepeatKind.entries.map { it.label },
                    tag = REPEAT_PICKER_TAG,
                ) { choice -> updateSchedule { it.copy(repeat = RepeatKind.entries.first { kind -> kind.label == choice }) } }

                ScheduleSettings(form, updateSchedule)

                ChoicePicker(
                    label = "During vacations",
                    selected = form.vacationRule.label,
                    options = VacationRule.entries.map { it.label },
                    tag = VACATION_PICKER_TAG,
                ) { choice -> form = form.copy(vacationRule = VacationRule.entries.first { it.label == choice }) }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (existing == null) "First due" else "Next due", style = MaterialTheme.typography.labelLarge)
                        Text(ChoreMakerText.dueDate(form.dueDate, today).removePrefix("Due "), modifier = Modifier.testTag(DUE_DATE_TEXT_TAG))
                    }
                    TextButton(onClick = { pickingDate = true }, modifier = Modifier.testTag(CHANGE_DUE_DATE_TAG)) { Text("Change") }
                }

                state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(onClick = { onSave(form) }, enabled = !state.isSaving, modifier = Modifier.weight(1f).testTag(SAVE_CHORE_TAG)) {
                        Text("Save")
                    }
                }
                if (existing != null) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { confirmingDelete = true },
                        enabled = !state.isSaving,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().testTag(DELETE_CHORE_TAG),
                    ) { Text("Delete chore") }
                }
            }
        }
    }

    if (addingRoom) {
        RoomNameDialog(
            "New room", "", state.errorMessage,
            onSave = { name -> onAddRoom(name) { roomId -> form = form.copy(roomId = roomId); addingRoom = false } },
            onDismiss = { addingRoom = false },
        )
    }
    if (pickingDate) {
        DueDatePicker(form.dueDate, onPicked = { form = form.withChosenDueDate(it); pickingDate = false }, onDismiss = { pickingDate = false })
    }
    if (confirmingDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text("Delete ${existing.name}?") },
            text = { Text("It disappears from every screen. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { confirmingDelete = false; onDelete(existing) }, modifier = Modifier.testTag(CONFIRM_DELETE_CHORE_TAG)) {
                    Text("Delete chore")
                }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ScheduleSettings(form: ChoreForm, update: ((ChoreForm) -> ChoreForm) -> Unit) {
    when (form.repeat) {
        RepeatKind.Once -> Unit
        RepeatKind.EveryXDays -> NumberField("Repeat every (days)", form.intervalDays, INTERVAL_DAYS_FIELD_TAG) { value ->
            update { it.copy(intervalDays = value) }
        }
        RepeatKind.DaysOfWeek -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayOfWeek.entries.forEach { day ->
                    FilterChip(
                        selected = day in form.weekdays,
                        onClick = { update { it.copy(weekdays = if (day in it.weekdays) it.weekdays - day else it.weekdays + day) } },
                        label = { Text(ChoreMakerText.weekdayName(day)) },
                    )
                }
            }
            NumberField("Every how many weeks", form.intervalWeeks, INTERVAL_WEEKS_FIELD_TAG) { value ->
                update { it.copy(intervalWeeks = value) }
            }
        }
        RepeatKind.DayOfMonth -> ChoicePicker(
            label = "Day of the month",
            selected = if (form.dayOfMonth == Schedule.DayOfMonth.LAST_DAY) LAST_DAY_OPTION else form.dayOfMonth.toString(),
            options = (1..31).map { it.toString() } + LAST_DAY_OPTION,
            tag = DAY_OF_MONTH_PICKER_TAG,
        ) { choice -> update { it.copy(dayOfMonth = choice.toIntOrNull() ?: Schedule.DayOfMonth.LAST_DAY) } }
        RepeatKind.DayOfYear -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoicePicker(
                label = "Month",
                selected = ChoreMakerText.monthName(form.yearMonth),
                options = Month.entries.map(ChoreMakerText::monthName),
                tag = YEAR_MONTH_PICKER_TAG,
                modifier = Modifier.weight(1f),
            ) { choice ->
                update { current ->
                    val month = Month.entries.first { ChoreMakerText.monthName(it) == choice }
                    current.copy(yearMonth = month, yearDay = current.yearDay.coerceAtMost(month.maxLength()))
                }
            }
            ChoicePicker(
                label = "Day",
                selected = form.yearDay.toString(),
                options = (1..form.yearMonth.maxLength()).map { it.toString() },
                tag = YEAR_DAY_PICKER_TAG,
                modifier = Modifier.weight(1f),
            ) { choice -> update { it.copy(yearDay = choice.toInt()) } }
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, tag: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter(Char::isDigit).take(3)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

/** A read-only field that opens a menu of [options]. Tests tap [tag], then the option's text. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoicePicker(
    label: String,
    selected: String,
    options: List<String>,
    tag: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).testTag(tag),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { expanded = false; onSelect(option) })
            }
        }
    }
}

/** Material's date picker, opened in its typed-input mode, working in UTC days as the picker does. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueDatePicker(initial: LocalDate, onPicked: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        initialDisplayMode = DisplayMode.Input,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let { onPicked(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = pickerState)
    }
}
