package com.thelaststudioonearth.sweephearts.ui.choremaker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.Money
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdRoom
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer
import java.time.LocalDate

const val ROOM_NAME_FIELD_TAG = "roomNameField"
const val CHORE_SEARCH_TAG = "choreSearch"

fun choreRowTag(choreName: String) = "choreRow:$choreName"

fun groupHeaderTag(title: String) = "groupHeader:$title"

fun roomMenuTag(roomName: String) = "roomMenu:$roomName"

@Composable
fun ChoreMakerScreen(
    viewer: HouseholdViewer,
    householdId: String,
    onOpenChore: (String) -> Unit,
    viewModel: ChoreMakerViewModel = viewModel(),
) {
    LaunchedEffect(householdId) { viewModel.show(householdId) }
    val chores by viewModel.choreList.collectAsStateWithLifecycle()
    val rooms by viewModel.rooms.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val vacations by viewModel.vacations.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val canWrite = LocalCanWrite.current

    var creating by remember { mutableStateOf(false) }
    var newRoom by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<HouseholdRoom?>(null) }
    var deletingRoom by remember { mutableStateOf<HouseholdRoom?>(null) }
    // Every group starts collapsed, so a long list opens as a short list of rooms. Saved so the
    // groups stay as they were after opening a chore and coming back.
    var expanded by rememberSaveable { mutableStateOf(setOf<String>()) }
    var search by rememberSaveable { mutableStateOf("") }
    val isSearching = search.isNotBlank()

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Chore Maker", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.clearError(); newRoom = true }, enabled = canWrite, modifier = Modifier.weight(1f)) { Text("New room") }
                Button(onClick = { viewModel.clearError(); creating = true }, enabled = canWrite, modifier = Modifier.weight(1f)) { Text("New chore") }
            }
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search chores") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = if (search.isEmpty()) {
                    null
                } else {
                    { IconButton(onClick = { search = "" }) { Icon(Icons.Default.Close, contentDescription = "Clear search") } }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth().testTag(CHORE_SEARCH_TAG),
            )
        }
        val loaded = chores
        if (loaded == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            val allGroups = groupChores(loaded, rooms)
            val groups = searchChores(allGroups, search)
            when {
                allGroups.isEmpty() -> Text(
                    "No chores yet. Add rooms and chores with the buttons above.",
                    modifier = Modifier.padding(16.dp),
                )
                groups.isEmpty() -> Text("No chores match \"${search.trim()}\".", modifier = Modifier.padding(16.dp))
            }
            val memberNames = members.associate { it.uid to it.name }
            val today = viewModel.today()
            LazyColumn(Modifier.fillMaxSize()) {
                groups.forEach { group ->
                    // While searching, every group with a match is open so the matches show.
                    val isCollapsed = !isSearching && group.title !in expanded
                    item(key = "header:${group.kind}:${group.room?.id ?: group.title}") {
                        GroupHeader(
                            group = group,
                            isCollapsed = isCollapsed,
                            canWrite = canWrite,
                            onToggle = { if (!isSearching) expanded = if (isCollapsed) expanded + group.title else expanded - group.title },
                            onRename = { renaming = group.room },
                            onDelete = { deletingRoom = group.room },
                        )
                    }
                    if (!isCollapsed) {
                        if (group.chores.isEmpty()) {
                            item(key = "empty:${group.room?.id}") {
                                Text("No chores in this room yet.", modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                            }
                        }
                        items(group.chores, key = { it.id }) { chore ->
                            ChoreRow(chore, assigneeLabel(chore.assignedTo, viewer.uid, memberNames), today) { onOpenChore(chore.id) }
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        ChoreEditorDialog(
            existing = null,
            rooms = rooms,
            members = members,
            viewerUid = viewer.uid,
            today = viewModel.today(),
            state = ui,
            vacations = vacations,
            onAddRoom = viewModel::addRoom,
            onSave = { form, answers -> viewModel.save(form, answers, editingChoreId = null, createdBy = viewer.uid) { creating = false } },
            onDismiss = { creating = false },
            fromChoreMaker = true,
        )
    }
    if (newRoom) {
        RoomNameDialog("New room", "", ui.errorMessage, onSave = { name -> viewModel.addRoom(name) { newRoom = false } }, onDismiss = { newRoom = false })
    }
    renaming?.let { room ->
        RoomNameDialog("Rename room", room.name, ui.errorMessage, onSave = { name -> viewModel.renameRoom(room.id, name) { renaming = null } }, onDismiss = { renaming = null })
    }
    deletingRoom?.let { room ->
        AlertDialog(
            onDismissRequest = { deletingRoom = null },
            title = { Text("Delete ${room.name}?") },
            text = { Text("Its chores move to No room.") },
            confirmButton = { TextButton(onClick = { deletingRoom = null; viewModel.deleteRoom(room.id) }) { Text("Delete room") } },
            dismissButton = { TextButton(onClick = { deletingRoom = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun GroupHeader(
    group: ChoreGroup,
    isCollapsed: Boolean,
    canWrite: Boolean,
    onToggle: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column {
        HorizontalDivider()
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(start = 8.dp).testTag(groupHeaderTag(group.title)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (isCollapsed) Icons.Default.KeyboardArrowRight else Icons.Default.KeyboardArrowDown,
                contentDescription = if (isCollapsed) "Expand" else "Collapse",
            )
            Text("${group.title} (${group.chores.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
            if (group.kind == ChoreGroup.Kind.Room) {
                Box {
                    IconButton(onClick = { menuOpen = true }, enabled = canWrite, modifier = Modifier.testTag(roomMenuTag(group.title))) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Room options")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; onRename() })
                        DropdownMenuItem(text = { Text("Delete") }, onClick = { menuOpen = false; onDelete() })
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoreRow(chore: HouseholdChore, assignee: String?, today: LocalDate, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 10.dp).testTag(choreRowTag(chore.name)),
    ) {
        Text(chore.name, style = MaterialTheme.typography.bodyLarge)
        val details = listOfNotNull(
            ChoreMakerText.scheduleSummary(chore.schedule),
            if (chore.active) ChoreMakerText.dueDate(chore.dueDate, today) else null,
            assignee,
            chore.rewardCents?.let(Money::format),
        )
        Text(details.joinToString(" | "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun RoomNameDialog(title: String, initialName: String, errorMessage: String?, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Room name") },
                singleLine = true,
                isError = errorMessage != null,
                supportingText = errorMessage?.let { message -> { Text(message) } },
                modifier = Modifier.fillMaxWidth().testTag(ROOM_NAME_FIELD_TAG),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(name) }) { Text("Save room") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
