package com.thelaststudioonearth.sweephearts.ui.chores

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite
import com.thelaststudioonearth.sweephearts.ui.choremaker.assigneeLabel
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer
import java.time.LocalDate

const val UNDO_BAR_TAG = "undoBar"

fun choreCardTag(choreName: String) = "choreCard:$choreName"

fun choreCheckboxTag(choreName: String) = "choreCheckbox:$choreName"

fun sectionHeaderTag(title: String) = "section:$title"

@Composable
fun ChoresScreen(viewer: HouseholdViewer, householdId: String, viewModel: ChoresViewModel = viewModel()) {
    LaunchedEffect(householdId) { viewModel.show(householdId) }
    val chores by viewModel.choreList.collectAsStateWithLifecycle()
    val rooms by viewModel.rooms.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val lastAction by viewModel.lastAction.collectAsStateWithLifecycle()
    var range by rememberSaveable { mutableStateOf(DateRange.Today) }
    var whose by rememberSaveable { mutableStateOf(Whose.Mine) }
    val canWrite = LocalCanWrite.current
    val actor = HouseholdMember(viewer.uid, viewer.name)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateRange.entries.forEach { option ->
                    FilterChip(selected = range == option, onClick = { range = option }, label = { Text(option.label) })
                }
            }
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Whose.entries.forEach { option ->
                    FilterChip(selected = whose == option, onClick = { whose = option }, label = { Text(option.label) })
                }
            }
            val loaded = chores
            if (loaded == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                val today = viewModel.today()
                val sections = sectionChores(loaded, today, range, whose, viewer.uid)
                if (sections.isEmpty()) {
                    Text("Nothing to do. Enjoy your day.", modifier = Modifier.padding(16.dp))
                }
                val roomNames = rooms.associate { it.id to it.name }
                val memberNames = members.associate { it.uid to it.name }
                LazyColumn(Modifier.fillMaxSize()) {
                    sections.forEach { section ->
                        item(key = "section:${section.title}") {
                            Text(
                                section.title,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp).testTag(sectionHeaderTag(section.title)),
                            )
                        }
                        items(section.chores, key = { it.id }) { chore ->
                            ChoreCard(
                                chore = chore,
                                roomName = chore.roomId?.let(roomNames::get),
                                assignee = assigneeLabel(chore.assignedTo, viewer.uid, memberNames),
                                today = today,
                                canWrite = canWrite,
                                onDone = { viewModel.complete(chore, actor) },
                            )
                        }
                    }
                }
            }
        }
        lastAction?.let { action ->
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth().testTag(UNDO_BAR_TAG),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp)) {
                    Text("${action.choreName} done", modifier = Modifier.weight(1f))
                    TextButton(onClick = viewModel::undo) { Text("Undo") }
                }
            }
        }
    }
}

@Composable
private fun ChoreCard(
    chore: HouseholdChore,
    roomName: String?,
    assignee: String?,
    today: LocalDate,
    canWrite: Boolean,
    onDone: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp).testTag(choreCardTag(chore.name)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = false,
            onCheckedChange = { onDone() },
            enabled = canWrite,
            modifier = Modifier.testTag(choreCheckboxTag(chore.name)),
        )
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(chore.name, style = MaterialTheme.typography.bodyLarge)
            val details = listOfNotNull(
                roomName,
                assignee,
                if (chore.dueDate < today) overdueLabel(chore.dueDate, today) else null,
            )
            if (details.isNotEmpty()) {
                Text(details.joinToString(" | "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
