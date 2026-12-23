package com.thelaststudioonearth.sweephearts.ui.chores

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.Money
import com.thelaststudioonearth.sweephearts.di.AppGraph
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.ui.DatePickerDialogFor
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite
import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreMakerText
import com.thelaststudioonearth.sweephearts.ui.choremaker.assigneeLabel
import com.thelaststudioonearth.sweephearts.ui.design.FilterDropdown
import com.thelaststudioonearth.sweephearts.ui.design.Pill
import com.thelaststudioonearth.sweephearts.ui.design.PillRow
import com.thelaststudioonearth.sweephearts.ui.design.SectionLabel
import com.thelaststudioonearth.sweephearts.ui.design.RevealedButton
import com.thelaststudioonearth.sweephearts.ui.design.SwipeRevealCard
import com.thelaststudioonearth.sweephearts.ui.design.SweepCard
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer
import com.thelaststudioonearth.sweephearts.ui.theme.Tone
import java.time.LocalDate
import com.thelaststudioonearth.sweephearts.ui.choremaker.EditChoreDialog
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
import com.thelaststudioonearth.sweephearts.ui.choremaker.NewChoreDialog
import com.thelaststudioonearth.sweephearts.ui.tour.ADD_CHORE_TARGET
import com.thelaststudioonearth.sweephearts.ui.tour.CHORE_FILTERS_TARGET
import com.thelaststudioonearth.sweephearts.ui.tour.FIRST_CHORE_TARGET
import com.thelaststudioonearth.sweephearts.ui.tour.tourTarget
import com.thelaststudioonearth.sweephearts.ui.tour.tourReveal

const val ADD_CHORE_TAG = "addChore"
const val UNDO_BAR_TAG = "undoBar"
const val VACATION_BANNER_TAG = "vacationBanner"
const val CLEAN_SWEEP_CARD_TAG = "cleanSweepCard"
const val OPEN_CLEAN_SWEEP_TAG = "openCleanSweep"
const val DISMISS_CLEAN_SWEEP_CARD_TAG = "dismissCleanSweepCard"
const val TIME_FRAME_FILTER_TAG = "timeFrameFilter"
const val PEOPLE_FILTER_TAG = "peopleFilter"
const val ALL_DONE_TAG = "allDone"
const val ALL_DONE_TEXT = "All done for today. Enjoy your home!"

/** What the Done button and its accessibility action are called. */
const val DONE_LABEL = "Done"

fun choreCardTag(choreName: String) = "choreCard:$choreName"

fun choreDoneTag(choreName: String) = "choreDone:$choreName"

fun choreRoomTag(choreName: String) = "choreRoom:$choreName"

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
    // The filters come back as the person last left them, even after the app is closed.
    val phonePreferences = AppGraph.container.phonePreferences
    var range by rememberSaveable(viewer.uid) { mutableStateOf(ChoresFilters.timeFrame(phonePreferences.get(viewer.uid, ChoresFilters.TIME_FRAME_KEY))) }
    var whose by rememberSaveable(viewer.uid) { mutableStateOf(ChoresFilters.people(phonePreferences.get(viewer.uid, ChoresFilters.PEOPLE_KEY))) }
    val canWrite = LocalCanWrite.current
    val actor = HouseholdMember(viewer.uid, viewer.name)
    var picking by remember { mutableStateOf<Pair<HouseholdChore, ChoreSwipeAction>?>(null) }
    var editingChoreId by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var undoBarHeight by remember { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).tourTarget(CHORE_FILTERS_TARGET), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterDropdown(
                    selected = range,
                    options = DateRange.entries,
                    label = { it.label },
                    icon = Icons.Rounded.DateRange,
                    onSelect = { range = it; phonePreferences.set(viewer.uid, ChoresFilters.TIME_FRAME_KEY, it.name) },
                    modifier = Modifier.testTag(TIME_FRAME_FILTER_TAG),
                )
                FilterDropdown(
                    selected = whose,
                    options = Whose.entries,
                    label = { it.label },
                    icon = if (whose == Whose.Mine) Icons.Rounded.Person else Icons.Rounded.People,
                    onSelect = { whose = it; phonePreferences.set(viewer.uid, ChoresFilters.PEOPLE_KEY, it.name) },
                    modifier = Modifier.testTag(PEOPLE_FILTER_TAG),
                )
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
                SweepCard(Modifier.padding(16.dp).semantics(mergeDescendants = true) {}.testTag(VACATION_BANNER_TAG)) {
                    Text(
                        "On vacation: ${currentVacation.name}, back ${ChoreMakerText.shortDate(currentVacation.end.plusDays(1))}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            } else {
                // Remembered, so opening a dialog over the list doesn't sort every chore again.
                val sections = remember(loaded, today, range, whose, viewer.uid) { sectionChores(loaded, today, range, whose, viewer.uid) }
                val roomNames = remember(rooms) { rooms.associate { it.id to it.name } }
                val memberNames = remember(members) { members.associate { it.uid to it.name } }
                val firstChoreId = sections.firstOrNull()?.chores?.firstOrNull()?.id
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Inside the list rather than above it, so pull to refresh works on an empty tab too.
                    if (sections.isEmpty()) item(key = "allDone") { AllDone() }
                    sections.forEach { section ->
                        item(key = "section:${section.title}") {
                            SectionLabel(section.title, Modifier.padding(top = 8.dp).testTag(sectionHeaderTag(section.title)))
                        }
                        items(section.chores, key = { it.id }) { chore ->
                            ChoreCard(
                                chore = chore,
                                roomName = chore.roomId?.let(roomNames::get),
                                assignee = assigneeLabel(chore.assignedTo, viewer.uid, memberNames),
                                today = today,
                                canWrite = canWrite,
                                onDone = { viewModel.complete(chore, actor) },
                                onEdit = if (canWrite) { { editingChoreId = chore.id } } else null,
                                isFirst = chore.id == firstChoreId,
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
        editingChoreId?.let { choreId -> EditChoreDialog(viewer, householdId, choreId, onClose = { editingChoreId = null }) }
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
        if (canWrite) {
            // While the Undo bar shows, the button sits just above it rather than covering its Undo.
            val raisedBy by animateDpAsState(if (lastAction != null) with(LocalDensity.current) { undoBarHeight.toDp() } + 16.dp else 0.dp)
            FloatingActionButton(
                onClick = { creating = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).padding(bottom = raisedBy).tourTarget(ADD_CHORE_TARGET).testTag(ADD_CHORE_TAG),
            ) { Icon(Icons.Rounded.Add, contentDescription = "Add chore") }
        }
        if (creating) NewChoreDialog(viewer, householdId, onClose = { creating = false })
        lastAction?.let { action ->
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth()
                    .onSizeChanged { undoBarHeight = it.height }.testTag(UNDO_BAR_TAG),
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
private fun AllDone() {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp).testTag(ALL_DONE_TAG),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(16.dp))
        Text(ALL_DONE_TEXT, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CleanSweepCardView(onOpen: () -> Unit, onDismiss: () -> Unit) {
    SweepCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).testTag(CLEAN_SWEEP_CARD_TAG)) {
        Text("The Clean Sweep is here", style = MaterialTheme.typography.titleMedium)
        Text("Your year of chores, and what to change for the next one.", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onOpen, modifier = Modifier.testTag(OPEN_CLEAN_SWEEP_TAG)) { Text("Open") }
            TextButton(onClick = onDismiss, modifier = Modifier.testTag(DISMISS_CLEAN_SWEEP_CARD_TAG)) { Text("Dismiss") }
        }
    }
}

/**
 * A chore as a card. Dragging it right uncovers the reschedule actions on its left; dragging it left
 * uncovers a green Done button on its right. Accessibility services get every one as an action.
 */
@Composable
private fun ChoreCard(
    chore: HouseholdChore,
    roomName: String?,
    assignee: String?,
    today: LocalDate,
    canWrite: Boolean,
    onDone: () -> Unit,
    onEdit: (() -> Unit)?,
    onAction: (ChoreSwipeAction) -> Unit,
    isFirst: Boolean = false,
) {
    val actions = swipeActionsFor(chore, today)
    SwipeRevealCard(
        endButton = RevealedButton(DONE_LABEL, Icons.Rounded.Check, Tone.Green, choreDoneTag(chore.name), onDone),
        enabled = canWrite,
        modifier = (if (isFirst) Modifier.tourTarget(FIRST_CHORE_TARGET) else Modifier).testTag(choreCardTag(chore.name)),
        resetKey = chore.id,
        startActionsWidth = SWIPE_ACTION_WIDTH * actions.size,
        startActions = { close ->
            actions.forEach { action -> SwipeActionButton(chore.name, action, canWrite) { close(); onAction(action) } }
        },
        otherActions = actions.map { action -> action.label to { onAction(action) } },
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = CARD_VERTICAL_PADDING),
        onOpen = onEdit,
        reveal = if (isFirst) tourReveal(FIRST_CHORE_TARGET) else null,
    ) {
            // The actions behind the card are as tall as their icon and label, so a card with only a
            // name stays at least that tall, with the name centered, rather than cutting them off.
            Column(Modifier.heightIn(min = swipeActionHeight()), verticalArrangement = Arrangement.Center) {
                Text(chore.name, style = MaterialTheme.typography.titleMedium)
                val hasBadges = roomName != null || assignee != null || chore.rewardCents != null || chore.dueDate < today
                if (hasBadges) {
                    Spacer(Modifier.height(6.dp))
                    PillRow {
                        roomName?.let { Pill(it, Modifier.testTag(choreRoomTag(chore.name)), tone = Tone.Blue, icon = Icons.Rounded.MeetingRoom) }
                        assignee?.let { Pill(it, tone = Tone.Violet, icon = Icons.Rounded.Person) }
                        chore.rewardCents?.let { Pill(Money.format(it), tone = Tone.Green) }
                        if (chore.dueDate < today) Pill(overdueLabel(chore.dueDate, today), tone = Tone.Red, icon = Icons.Rounded.Schedule)
                    }
                }
            }
    }
}

/** One of the reschedule actions behind a card: a colored circle with an icon over a short label. */
@Composable
private fun SwipeActionButton(choreName: String, action: ChoreSwipeAction, enabled: Boolean, onClick: () -> Unit) {
    val (icon, tone) = action.look()
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = Color.Transparent,
        modifier = Modifier.width(SWIPE_ACTION_WIDTH).fillMaxHeight().testTag(swipeActionTag(choreName, action)),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(SWIPE_ICON_SIZE).clip(CircleShape).background(tone), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(SWIPE_LABEL_GAP))
            Text(action.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

private fun ChoreSwipeAction.look(): Pair<ImageVector, Color> = when (this) {
    ChoreSwipeAction.Backdate -> Icons.Rounded.History to Tone.Violet
    ChoreSwipeAction.Push -> Icons.Rounded.EventRepeat to Tone.Blue
    ChoreSwipeAction.Skip -> Icons.Rounded.SkipNext to Tone.Orange
    ChoreSwipeAction.DueNow -> Icons.Rounded.Bolt to Tone.Teal
}

private val SWIPE_ACTION_WIDTH = 64.dp
private val CARD_VERTICAL_PADDING = 12.dp
private val SWIPE_ICON_SIZE = 36.dp
private val SWIPE_LABEL_GAP = 2.dp

/**
 * How tall a swipe action is: its icon, the gap, and one line of its label at the phone's font size,
 * which grows when the phone uses larger text. The card's own padding gives the space around it.
 */
@Composable
private fun swipeActionHeight(): Dp {
    val labelLine = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() }
    return SWIPE_ICON_SIZE + SWIPE_LABEL_GAP + labelLine
}
