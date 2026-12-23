package com.thelaststudioonearth.sweephearts.ui.choremaker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.thelaststudioonearth.sweephearts.data.household.MemberRole
import com.thelaststudioonearth.sweephearts.data.vacations.HouseholdVacation
import com.thelaststudioonearth.sweephearts.data.vacations.vacationsCovering
import com.thelaststudioonearth.sweephearts.schedule.Schedule
import com.thelaststudioonearth.sweephearts.schedule.VacationChoice
import com.thelaststudioonearth.sweephearts.ui.ChoicePicker
import com.thelaststudioonearth.sweephearts.ui.DatePickerDialogFor
import com.thelaststudioonearth.sweephearts.ui.vacations.label
import com.thelaststudioonearth.sweephearts.ui.vacations.vacationDates
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

const val CHORE_NAME_FIELD_TAG = "choreNameField"
const val ROOM_PICKER_TAG = "roomPicker"
const val ASSIGNEE_PICKER_TAG = "assigneePicker"
const val REPEAT_PICKER_TAG = "repeatPicker"
const val VACATION_PICKER_TAG = "vacationPicker"
const val CHORE_AMOUNT_FIELD_TAG = "choreAmountField"
const val INTERVAL_DAYS_FIELD_TAG = "intervalDaysField"
const val INTERVAL_WEEKS_FIELD_TAG = "intervalWeeksField"
const val LAST_DAY_OF_MONTH_TAG = "lastDayOfMonth"

fun dayOfMonthTag(day: Int) = "dayOfMonth:$day"
const val YEAR_MONTH_PICKER_TAG = "yearMonthPicker"
const val YEAR_DAY_PICKER_TAG = "yearDayPicker"
const val DUE_DATE_TEXT_TAG = "dueDateText"
const val CHANGE_DUE_DATE_TAG = "changeDueDate"
const val SAVE_CHORE_TAG = "saveChore"
const val CONFIRM_DELETE_CHORE_TAG = "confirmDeleteChore"
const val EDITOR_DELETE_CHORE_TAG = "editorDeleteChore"
const val ONE_TIME_NOTE_TAG = "oneTimeNote"

fun vacationQuestionTag(vacationName: String) = "vacationQuestion:$vacationName"

private const val NEW_ROOM_OPTION = "+ New room"
private const val NO_ROOM_OPTION = "No room"
private const val ANYONE_OPTION = "Anyone"
private const val MAX_AMOUNT_LENGTH = 7
private const val CHOOSE_OPTION = "Choose"

/**
 * The Chore Maker's create and edit form, shown full screen. Given [onDelete], it also offers Delete,
 * after a confirmation. [fromChoreMaker] is for the Chore Maker, which lists only chores that repeat:
 * a new chore starts as every 7 days, and choosing One-time notes that the chore shows on the Chores
 * tab instead.
 */
@Composable
fun ChoreEditorDialog(
    existing: HouseholdChore?,
    rooms: List<HouseholdRoom>,
    members: List<HouseholdMember>,
    viewerUid: String,
    today: LocalDate,
    state: ChoreMakerUiState,
    vacations: List<HouseholdVacation>,
    onAddRoom: (String, (String) -> Unit) -> Unit,
    onSave: (form: ChoreForm, vacationAnswers: Map<String, VacationChoice>) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    fromChoreMaker: Boolean = false,
) {
    var form by remember(existing?.id) {
        mutableStateOf(
            existing?.let { chore -> ChoreForm.editing(chore, assigneeIsKid = members.any { it.uid == chore.assignedTo && it.role == MemberRole.Kid }) }
                ?: ChoreForm.new(today, repeatsWeekly = fromChoreMaker),
        )
    }
    val vacationAnswers = remember(existing?.id) {
        mutableStateMapOf<String, VacationChoice>().apply {
            existing?.let { chore -> vacations.forEach { vacation -> vacation.choices[chore.id]?.let { put(vacation.id, it) } } }
        }
    }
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
                ) { choice ->
                    val uid = memberOptions.find { it.first == choice }?.second
                    val isKid = members.any { it.uid == uid && it.role == MemberRole.Kid }
                    form = form.copy(assignedTo = uid, assigneeIsKid = isKid, amount = if (isKid) form.amount else "")
                }
                if (form.assigneeIsKid) {
                    OutlinedTextField(
                        value = form.amount,
                        onValueChange = { form = form.copy(amount = it.filter { char -> char.isDigit() || char == '.' }.take(MAX_AMOUNT_LENGTH)) },
                        label = { Text("Pays (dollars)") },
                        prefix = { Text("$") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag(CHORE_AMOUNT_FIELD_TAG),
                    )
                }

                ChoicePicker(
                    label = "Repeat",
                    selected = form.repeat.label,
                    options = RepeatKind.entries.map { it.label },
                    tag = REPEAT_PICKER_TAG,
                ) { choice -> updateSchedule { it.copy(repeat = RepeatKind.entries.first { kind -> kind.label == choice }) } }
                if (fromChoreMaker && form.repeat == RepeatKind.Once) {
                    Text(
                        "One-time chores show on the Chores tab, not in the Chore Maker.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag(ONE_TIME_NOTE_TAG),
                    )
                }

                ScheduleSettings(form, updateSchedule)

                ChoicePicker(
                    label = "During vacations",
                    selected = form.vacationRule.label,
                    options = VacationRule.entries.map { it.label },
                    tag = VACATION_PICKER_TAG,
                ) { choice -> form = form.copy(vacationRule = VacationRule.entries.first { it.label == choice }) }

                val draft = form.toDraft()
                val asking = if (draft == null || draft.vacationRule != VacationRule.Ask) emptyList()
                else vacationsCovering(draft.schedule, draft.dueDate, vacations, today)
                asking.forEach { vacation ->
                    ChoicePicker(
                        label = "During ${vacation.name} (${vacationDates(vacation.start, vacation.end)})",
                        selected = vacationAnswers[vacation.id]?.label ?: CHOOSE_OPTION,
                        options = VacationChoice.entries.map { it.label },
                        tag = vacationQuestionTag(vacation.name),
                    ) { choice -> vacationAnswers[vacation.id] = VacationChoice.entries.first { it.label == choice } }
                }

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
                    Button(onClick = { onSave(form, vacationAnswers.filterKeys { id -> asking.any { it.id == id } }) }, enabled = !state.isSaving, modifier = Modifier.weight(1f).testTag(SAVE_CHORE_TAG)) {
                        Text("Save")
                    }
                }
                if (onDelete != null && existing != null) {
                    TextButton(
                        onClick = { confirmingDelete = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.align(Alignment.CenterHorizontally).testTag(EDITOR_DELETE_CHORE_TAG),
                    ) { Text("Delete chore") }
                }
            }
        }
    }

    if (confirmingDelete && onDelete != null && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text("Delete ${existing.name}?") },
            text = { Text("It disappears from every screen. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { confirmingDelete = false; onDelete() }, modifier = Modifier.testTag(CONFIRM_DELETE_CHORE_TAG)) { Text("Delete chore") }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text("Cancel") } },
        )
    }

    if (addingRoom) {
        RoomNameDialog(
            "New room", "", state.errorMessage,
            onSave = { name -> onAddRoom(name) { roomId -> form = form.copy(roomId = roomId); addingRoom = false } },
            onDismiss = { addingRoom = false },
        )
    }
    if (pickingDate) {
        DatePickerDialogFor(form.dueDate, onPicked = { form = form.withChosenDueDate(it); pickingDate = false }, onDismiss = { pickingDate = false })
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
        RepeatKind.DayOfMonth -> DaysOfMonthPicker(
            days = form.daysOfMonth,
            lastDay = form.lastDayOfMonth,
            onToggleDay = { day -> update { it.copy(daysOfMonth = if (day in it.daysOfMonth) it.daysOfMonth - day else it.daysOfMonth + day) } },
            onToggleLastDay = { update { it.copy(lastDayOfMonth = !it.lastDayOfMonth) } },
        )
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

/**
 * A calendar-like grid of 1-31 to pick any number of days, and a separate **Last day of the month**,
 * since months end on different days.
 */
@Composable
private fun DaysOfMonthPicker(days: Set<Int>, lastDay: Boolean, onToggleDay: (Int) -> Unit, onToggleLastDay: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Days of the month", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp), maxItemsInEachRow = 7) {
            (1..31).forEach { day ->
                val selected = day in days
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggleDay(day) })
                        .testTag(dayOfMonthTag(day)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        day.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().toggleable(value = lastDay, role = Role.Checkbox, onValueChange = { onToggleLastDay() }).testTag(LAST_DAY_OF_MONTH_TAG),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = lastDay, onCheckedChange = null)
            Spacer(Modifier.width(8.dp))
            Text("Last day of the month")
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
