package com.thelaststudioonearth.sweephearts.ui.vacations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.data.vacations.HouseholdVacation
import com.thelaststudioonearth.sweephearts.data.vacations.PlannedChore
import com.thelaststudioonearth.sweephearts.schedule.VacationChoice
import com.thelaststudioonearth.sweephearts.ui.ChoicePicker
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite
import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreMakerText
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

const val NEW_VACATION_TAG = "newVacation"
const val VACATION_NAME_FIELD_TAG = "vacationNameField"
const val PICK_VACATION_DATES_TAG = "pickVacationDates"
const val VACATION_DATES_TEXT_TAG = "vacationDatesText"
const val SAVE_VACATION_TAG = "saveVacation"
const val CONFIRM_CANCEL_VACATION_TAG = "confirmCancelVacation"
const val CONFIRM_END_VACATION_TAG = "confirmEndVacation"

fun vacationRowTag(name: String) = "vacationRow:$name"

fun plannedChoreTag(name: String) = "plannedChore:$name"

fun vacationChoicePickerTag(name: String) = "vacationChoice:$name"

/** The household's vacations, and where new ones are set up. */
@Composable
fun VacationsScreen(householdId: String, onNew: () -> Unit, onEdit: (HouseholdVacation) -> Unit, viewModel: VacationsViewModel = viewModel()) {
    LaunchedEffect(householdId) { viewModel.show(householdId) }
    val vacations by viewModel.vacations.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val canWrite = LocalCanWrite.current
    val today = viewModel.today()
    var cancelling by remember { mutableStateOf<HouseholdVacation?>(null) }
    var ending by remember { mutableStateOf<HouseholdVacation?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Vacations", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            Button(onClick = { viewModel.clearError(); onNew() }, enabled = canWrite, modifier = Modifier.testTag(NEW_VACATION_TAG)) { Text("New vacation") }
        }
        ui.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val all = vacations.orEmpty()
        val (past, upcoming) = all.partition { it.end.isBefore(today) }
        if (all.isEmpty()) Text("No vacations planned.")
        upcoming.forEach { vacation ->
            val inProgress = today in vacation
            VacationRow(vacation, if (inProgress) "Happening now" else "Upcoming") {
                if (inProgress) {
                    TextButton(onClick = { ending = vacation }, enabled = canWrite) { Text("End early") }
                } else {
                    TextButton(onClick = { viewModel.clearError(); onEdit(vacation) }, enabled = canWrite) { Text("Edit") }
                    TextButton(onClick = { cancelling = vacation }, enabled = canWrite) { Text("Cancel") }
                }
            }
        }
        if (past.isNotEmpty()) {
            HorizontalDivider()
            Text("Past", style = MaterialTheme.typography.titleMedium)
            past.sortedByDescending { it.start }.forEach { vacation -> VacationRow(vacation, "Past") {} }
        }
    }

    cancelling?.let { vacation ->
        AlertDialog(
            onDismissRequest = { cancelling = null },
            title = { Text("Cancel ${vacation.name}?") },
            text = { Text("Chores it moved go back to their usual dates, unless someone has done or moved them since.") },
            confirmButton = {
                TextButton(onClick = { cancelling = null; viewModel.cancel(vacation) }, modifier = Modifier.testTag(CONFIRM_CANCEL_VACATION_TAG)) {
                    Text("Cancel vacation")
                }
            },
            dismissButton = { TextButton(onClick = { cancelling = null }) { Text("Keep it") } },
        )
    }
    ending?.let { vacation ->
        AlertDialog(
            onDismissRequest = { ending = null },
            title = { Text("End ${vacation.name} today?") },
            text = { Text("Chores due on the remaining days come due as usual.") },
            confirmButton = {
                TextButton(onClick = { ending = null; viewModel.endEarly(vacation) }, modifier = Modifier.testTag(CONFIRM_END_VACATION_TAG)) {
                    Text("End vacation")
                }
            },
            dismissButton = { TextButton(onClick = { ending = null }) { Text("Keep it") } },
        )
    }
}

@Composable
private fun VacationRow(vacation: HouseholdVacation, status: String, actions: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().testTag(vacationRowTag(vacation.name)), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(vacation.name, style = MaterialTheme.typography.titleMedium)
            Text("${vacationDates(vacation.start, vacation.end)} | $status", style = MaterialTheme.typography.bodySmall)
        }
        actions()
    }
}

/**
 * Setting up a vacation, or editing the one with [editingId]: name, dates, then what happens to each
 * affected chore. The form waits for the chores and vacations, since the review is planned from them.
 */
@Composable
fun VacationSetupScreen(
    viewer: HouseholdViewer,
    householdId: String,
    editingId: String?,
    onDone: () -> Unit,
    viewModel: VacationsViewModel = viewModel(),
) {
    LaunchedEffect(householdId) { viewModel.show(householdId) }
    val vacations by viewModel.vacations.collectAsStateWithLifecycle()
    val chores by viewModel.chores.collectAsStateWithLifecycle()
    val loadedVacations = vacations
    if (loadedVacations == null || chores == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val editing = editingId?.let { id -> loadedVacations.find { it.id == id } }
    if (editingId != null && editing == null) {
        // Someone else cancelled it while this page was opening.
        LaunchedEffect(Unit) { onDone() }
        return
    }
    key(editing?.id) { VacationSetupForm(viewer, editing, onDone, viewModel) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VacationSetupForm(viewer: HouseholdViewer, editing: HouseholdVacation?, onDone: () -> Unit, viewModel: VacationsViewModel) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val chores by viewModel.chores.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf(editing?.name.orEmpty()) }
    var start by remember { mutableStateOf(editing?.start) }
    var end by remember { mutableStateOf(editing?.end) }
    var pickingDates by remember { mutableStateOf(false) }
    val answers = remember { mutableStateMapOf<String, VacationChoice>().apply { editing?.choices?.let(::putAll) } }

    val plan: List<PlannedChore> = run {
        val first = start
        val last = end
        if (first == null || last == null || last.isBefore(first) || chores == null) emptyList()
        else viewModel.plan(first, last, answers.toMap(), editing)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (editing == null) "New vacation" else "Edit vacation", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name") },
            placeholder = { Text("Beach trip") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag(VACATION_NAME_FIELD_TAG),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            val first = start
            val last = end
            Text(
                if (first != null && last != null) vacationDates(first, last) else "No dates yet",
                modifier = Modifier.weight(1f).testTag(VACATION_DATES_TEXT_TAG),
            )
            OutlinedButton(onClick = { pickingDates = true }, modifier = Modifier.testTag(PICK_VACATION_DATES_TAG)) { Text("Pick dates") }
        }

        val automatic = plan.filter { !it.asksTheHousehold }
        val yourCall = plan.filter { it.asksTheHousehold }
        if (start != null && end != null && plan.isEmpty()) Text("No chores come due during this vacation.")
        val first = start
        val last = end
        if (automatic.isNotEmpty() && first != null && last != null) {
            Text("Moving automatically", style = MaterialTheme.typography.titleMedium)
            automatic.forEach { planned -> Text(moveSummary(planned, first, last), modifier = Modifier.testTag(plannedChoreTag(planned.chore.name))) }
        }
        if (yourCall.isNotEmpty()) {
            Text("Your call", style = MaterialTheme.typography.titleMedium)
            yourCall.forEach { planned ->
                ChoicePicker(
                    label = "${planned.chore.name} (due ${ChoreMakerText.shortDate(planned.firstInside)})",
                    selected = planned.choice?.label ?: "Choose",
                    options = VacationChoice.entries.map { it.label },
                    tag = vacationChoicePickerTag(planned.chore.name),
                ) { choice -> answers[planned.chore.id] = VacationChoice.entries.first { it.label == choice } }
            }
        }

        ui.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onDone, modifier = Modifier.weight(1f)) { Text("Back") }
            Button(
                onClick = { viewModel.save(name, start, end, plan, editing, HouseholdMember(viewer.uid, viewer.name), onDone) },
                enabled = !ui.isSaving && LocalCanWrite.current && plan.none { it.choice == null },
                modifier = Modifier.weight(1f).testTag(SAVE_VACATION_TAG),
            ) { Text("Save") }
        }
    }

    if (pickingDates) {
        val state = rememberDateRangePickerState(
            initialSelectedStartDateMillis = start?.toUtcMillis(),
            initialSelectedEndDateMillis = end?.toUtcMillis(),
            initialDisplayMode = DisplayMode.Input,
        )
        DatePickerDialog(
            onDismissRequest = { pickingDates = false },
            confirmButton = {
                TextButton(onClick = {
                    start = state.selectedStartDateMillis?.toLocalDate()
                    end = state.selectedEndDateMillis?.toLocalDate()
                    pickingDates = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDates = false }) { Text("Cancel") } },
        ) {
            DateRangePicker(state = state, modifier = Modifier.height(480.dp), title = { Text("Vacation dates", modifier = Modifier.padding(16.dp)) })
        }
    }
}

private fun LocalDate.toUtcMillis() = atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
