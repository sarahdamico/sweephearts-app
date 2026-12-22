package com.thelaststudioonearth.sweephearts.ui.chores

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.Money
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.ui.DatePickerDialogFor
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite
import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreMakerText
import com.thelaststudioonearth.sweephearts.ui.choremaker.assigneeLabel
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

const val UNDO_BAR_TAG = "undoBar"
const val VACATION_BANNER_TAG = "vacationBanner"
const val CLEAN_SWEEP_CARD_TAG = "cleanSweepCard"
const val OPEN_CLEAN_SWEEP_TAG = "openCleanSweep"
const val DISMISS_CLEAN_SWEEP_CARD_TAG = "dismissCleanSweepCard"

fun choreCardTag(choreName: String) = "choreCard:$choreName"

fun choreCheckboxTag(choreName: String) = "choreCheckbox:$choreName"

fun sectionHeaderTag(title: String) = "section:$title"

fun swipeActionTag(choreName: String, action: ChoreSwipeAction) = "swipeAction:$choreName:${action.label}"

@Composable
fun ChoresScreen(
    viewer: HouseholdViewer,
    householdId: String,
    onOpenCleanSweep: (year: Int) -> Unit = {},
    viewModel: ChoresViewModel = viewModel(),
) {
    LaunchedEffect(householdId) { viewModel.show(householdId) }
    val chores by viewModel.choreList.collectAsStateWithLifecycle()
    val rooms by viewModel.rooms.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val lastAction by viewModel.lastAction.collectAsStateWithLifecycle()
    val vacations by viewModel.vacations.collectAsStateWithLifecycle()
    val cleanSweepCard by viewModel.cleanSweepCard.collectAsStateWithLifecycle()
    var range by rememberSaveable { mutableStateOf(DateRange.Today) }
    var whose by rememberSaveable { mutableStateOf(Whose.Mine) }
    val canWrite = LocalCanWrite.current
    val actor = HouseholdMember(viewer.uid, viewer.name)
    var picking by remember { mutableStateOf<Pair<HouseholdChore, ChoreSwipeAction>?>(null) }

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
            cleanSweepCard?.takeIf { viewer.uid !in it.dismissedBy }?.let { card ->
                CleanSweepCardView(
                    onOpen = { onOpenCleanSweep(card.year) },
                    onDismiss = { viewModel.dismissCleanSweepCard(card.year, viewer.uid) },
                )
            }
            val loaded = chores
            val loadedVacations = vacations
            val today = viewModel.today()
            val currentVacation = loadedVacations?.firstOrNull { today in it }
            if (loaded == null || loadedVacations == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else if (currentVacation != null) {
                // Nothing is due on vacation days, overdue chores included; they come back the day after.
                Text(
                    "On vacation: ${currentVacation.name}, back ${ChoreMakerText.shortDate(currentVacation.end.plusDays(1))}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp).testTag(VACATION_BANNER_TAG),
                )
            } else {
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
                                onAction = { action ->
                                    when (action) {
                                        ChoreSwipeAction.Skip -> viewModel.skip(chore, actor)
                                        ChoreSwipeAction.DueNow -> viewModel.makeDueNow(chore, actor)
                                        ChoreSwipeAction.Backdate, ChoreSwipeAction.Push -> picking = chore to action
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        picking?.let { (chore, action) ->
            val today = viewModel.today()
            DatePickerDialogFor(
                initial = if (action == ChoreSwipeAction.Backdate) today else maxOf(today, chore.dueDate),
                isAllowed = { date ->
                    if (action == ChoreSwipeAction.Backdate) date <= today
                    else date >= today && vacations.orEmpty().none { date in it }
                },
                onPicked = { date ->
                    picking = null
                    if (action == ChoreSwipeAction.Backdate) viewModel.completeOn(chore, date, actor) else viewModel.push(chore, date, actor)
                },
                onDismiss = { picking = null },
            )
        }
        lastAction?.let { action ->
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth().testTag(UNDO_BAR_TAG),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp)) {
                    Text(action.summary, modifier = Modifier.weight(1f))
                    TextButton(onClick = viewModel::undo) { Text("Undo") }
                }
            }
        }
    }
}

@Composable
private fun CleanSweepCardView(onOpen: () -> Unit, onDismiss: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag(CLEAN_SWEEP_CARD_TAG)) {
        Column(Modifier.padding(16.dp)) {
            Text("The Clean Sweep is here", style = MaterialTheme.typography.titleMedium)
            Text("Your year of chores, and what to change for the next one.", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onOpen, modifier = Modifier.testTag(OPEN_CLEAN_SWEEP_TAG)) { Text("Open") }
                TextButton(onClick = onDismiss, modifier = Modifier.testTag(DISMISS_CLEAN_SWEEP_CARD_TAG)) { Text("Dismiss") }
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
    onAction: (ChoreSwipeAction) -> Unit,
) {
    val actions = swipeActionsFor(chore, today)
    val revealWidth = with(LocalDensity.current) { (SWIPE_ACTION_WIDTH * actions.size).toPx() }
    val offset = remember(chore.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val runAction: (ChoreSwipeAction) -> Unit = { action ->
        scope.launch { offset.animateTo(0f) }
        onAction(action)
    }
    Box(Modifier.fillMaxWidth().testTag(choreCardTag(chore.name))) {
        // The buttons exist only while the card is pulled aside, so a tap on a closed card can't
        // reach a hidden button underneath it.
        if (offset.value > 0f) {
            Row(Modifier.matchParentSize()) {
                actions.forEach { action ->
                    TextButton(
                        onClick = { runAction(action) },
                        enabled = canWrite,
                        modifier = Modifier.width(SWIPE_ACTION_WIDTH).fillMaxHeight().testTag(swipeActionTag(chore.name, action)),
                    ) { Text(action.label, style = MaterialTheme.typography.labelMedium) }
                }
            }
        }
        Row(
            Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                // The drag handler comes before the padding, so a swipe can start anywhere on the card.
                .pointerInput(canWrite, revealWidth) {
                    if (!canWrite) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = { scope.launch { offset.animateTo(if (offset.value > revealWidth / 2) revealWidth else 0f) } },
                    ) { change, dragAmount ->
                        change.consume()
                        scope.launch { offset.snapTo((offset.value + dragAmount).coerceIn(0f, revealWidth)) }
                    }
                }
                .semantics {
                    if (canWrite) customActions = actions.map { action -> CustomAccessibilityAction(action.label) { runAction(action); true } }
                }
                .padding(horizontal = 8.dp),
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
                    chore.rewardCents?.let(Money::format),
                    if (chore.dueDate < today) overdueLabel(chore.dueDate, today) else null,
                )
                if (details.isNotEmpty()) {
                    Text(details.joinToString(" | "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private val SWIPE_ACTION_WIDTH = 72.dp
