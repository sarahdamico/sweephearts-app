package com.thelaststudioonearth.sweephearts.ui.choremaker

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.chores.ChoreHistoryRepository
import com.thelaststudioonearth.sweephearts.data.chores.HistoryEntry
import com.thelaststudioonearth.sweephearts.data.chores.deletingRestoresChore
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.di.AppGraph
import com.thelaststudioonearth.sweephearts.ui.LocalAppClock
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

const val EDIT_CHORE_TAG = "editChore"
const val DETAILS_DELETE_CHORE_TAG = "detailsDeleteChore"
const val CONFIRM_DELETE_ENTRY_TAG = "confirmDeleteEntry"

fun historyEntryTag(index: Int) = "historyEntry:$index"

fun deleteHistoryEntryTag(index: Int) = "deleteHistoryEntry:$index"

@OptIn(ExperimentalCoroutinesApi::class)
class ChoreHistoryViewModel(
    private val history: ChoreHistoryRepository = ChoreHistoryRepository(),
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private val shown = MutableStateFlow<Pair<String, String>?>(null)

    /** The chore's history, newest first, or null until it has loaded. */
    val entries: StateFlow<List<HistoryEntry>?> = shown.filterNotNull()
        .flatMapLatest { (householdId, choreId) -> history.history(householdId, choreId) }
        .reportFailures("load the chore's history", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun show(householdId: String, choreId: String) {
        shown.value = householdId to choreId
    }

    fun delete(entry: HistoryEntry) {
        val (householdId, choreId) = shown.value ?: return
        val restore = deletingRestoresChore(entry, entries.value.orEmpty())
        viewModelScope.launch {
            try {
                history.deleteEntry(householdId, choreId, entry, restore)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("SweepHearts", "Couldn't delete a history entry", error)
                dataErrors.report("delete that entry", error)
            }
        }
    }
}

/** A chore's details and history, opened from Chore Maker. */
@Composable
fun ChoreDetailsScreen(
    viewer: HouseholdViewer,
    householdId: String,
    choreId: String,
    onClose: () -> Unit,
    choreMaker: ChoreMakerViewModel = viewModel(),
    historyViewModel: ChoreHistoryViewModel = viewModel(key = "history:$householdId:$choreId"),
) {
    LaunchedEffect(householdId) { choreMaker.show(householdId) }
    LaunchedEffect(householdId, choreId) { historyViewModel.show(householdId, choreId) }
    val chores by choreMaker.choreList.collectAsStateWithLifecycle()
    val rooms by choreMaker.rooms.collectAsStateWithLifecycle()
    val members by choreMaker.members.collectAsStateWithLifecycle()
    val vacations by choreMaker.vacations.collectAsStateWithLifecycle()
    val ui by choreMaker.ui.collectAsStateWithLifecycle()
    val entries by historyViewModel.entries.collectAsStateWithLifecycle()
    val canWrite = LocalCanWrite.current
    val zone = LocalAppClock.current.zone
    var editing by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var deletingEntry by remember { mutableStateOf<HistoryEntry?>(null) }

    val loaded = chores ?: return
    // A deleted chore drops out of the list, which closes its page.
    val chore = loaded.find { it.id == choreId }
    LaunchedEffect(chore == null) { if (chore == null) onClose() }
    if (chore == null) return

    val today = choreMaker.today()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item(key = "summary") {
            Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(chore.name, style = MaterialTheme.typography.headlineSmall)
                Text(rooms.find { it.id == chore.roomId }?.name ?: "No room")
                Text("Assigned to: ${assigneeLabel(chore.assignedTo, viewer.uid, members.associate { it.uid to it.name }) ?: "Anyone"}")
                Text(ChoreMakerText.scheduleSummary(chore.schedule))
                Text(if (chore.active) "Next: ${ChoreMakerText.dueDate(chore.dueDate, today)}" else "Finished")
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { choreMaker.clearError(); editing = true }, enabled = canWrite, modifier = Modifier.testTag(EDIT_CHORE_TAG)) {
                        Text("Edit")
                    }
                    Button(
                        onClick = { confirmingDelete = true },
                        enabled = canWrite,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag(DETAILS_DELETE_CHORE_TAG),
                    ) { Text("Delete") }
                }
            }
            HorizontalDivider()
            Text("History", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 12.dp))
            if (entries?.isEmpty() == true) Text("Nothing recorded yet.")
        }
        val history = entries.orEmpty()
        items(history.size, key = { history[it].id }) { index ->
            val entry = history[index]
            Row(Modifier.fillMaxWidth().testTag(historyEntryTag(index)), verticalAlignment = Alignment.CenterVertically) {
                Text(ChoreMakerText.historyEntry(entry, zone), modifier = Modifier.weight(1f).padding(vertical = 8.dp))
                IconButton(onClick = { deletingEntry = entry }, enabled = canWrite, modifier = Modifier.testTag(deleteHistoryEntryTag(index))) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete entry")
                }
            }
        }
    }

    if (editing) {
        ChoreEditorDialog(
            existing = chore,
            rooms = rooms,
            members = members,
            viewerUid = viewer.uid,
            today = today,
            state = ui,
            vacations = vacations,
            onAddRoom = choreMaker::addRoom,
            onSave = { form, answers -> choreMaker.save(form, answers, chore.id, viewer.uid) { editing = false } },
            onDismiss = { editing = false },
            fromChoreMaker = true,
        )
    }
    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text("Delete ${chore.name}?") },
            text = { Text("It disappears from every screen. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { confirmingDelete = false; choreMaker.delete(chore.id) {} }, modifier = Modifier.testTag(CONFIRM_DELETE_CHORE_TAG)) {
                    Text("Delete chore")
                }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text("Cancel") } },
        )
    }
    deletingEntry?.let { entry ->
        val restores = deletingRestoresChore(entry, entries.orEmpty())
        AlertDialog(
            onDismissRequest = { deletingEntry = null },
            title = { Text("Delete this entry?") },
            text = {
                Text(
                    if (restores) "It's the most recent entry, so the chore goes back to how it was before it."
                    else "Only the record is removed; the chore's next due date stays the same.",
                )
            },
            confirmButton = {
                TextButton(onClick = { deletingEntry = null; historyViewModel.delete(entry) }, modifier = Modifier.testTag(CONFIRM_DELETE_ENTRY_TAG)) {
                    Text("Delete entry")
                }
            },
            dismissButton = { TextButton(onClick = { deletingEntry = null }) { Text("Cancel") } },
        )
    }
}
