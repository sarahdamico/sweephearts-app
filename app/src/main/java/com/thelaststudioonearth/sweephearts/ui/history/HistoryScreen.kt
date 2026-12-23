package com.thelaststudioonearth.sweephearts.ui.history

import com.thelaststudioonearth.sweephearts.ui.design.SwipeRevealCard
import com.thelaststudioonearth.sweephearts.ui.design.RevealedButton
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.chores.HistoryType
import com.thelaststudioonearth.sweephearts.data.history.ChoreActivity
import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreMakerText
import com.thelaststudioonearth.sweephearts.ui.design.Pill
import com.thelaststudioonearth.sweephearts.ui.design.PillRow
import com.thelaststudioonearth.sweephearts.ui.design.SectionLabel
import com.thelaststudioonearth.sweephearts.ui.design.SweepCard
import com.thelaststudioonearth.sweephearts.ui.theme.Tone
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import com.thelaststudioonearth.sweephearts.ui.choremaker.EditChoreDialog
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer
import androidx.compose.runtime.saveable.rememberSaveable

const val PREVIOUS_WEEK_TAG = "previousWeek"
const val NEXT_WEEK_TAG = "nextWeek"
const val WEEK_TITLE_TAG = "weekTitle"
const val DONE_COUNT_TAG = "doneCount"
const val SKIPPED_COUNT_TAG = "skippedCount"
const val MOVED_COUNT_TAG = "movedCount"
const val QUIET_WEEK_TAG = "quietWeek"
const val HISTORY_LIST_TAG = "historyList"

fun dayBarTag(day: DayOfWeek) = "dayBar:${day.name}"

fun personBadgeTag(name: String) = "personBadge:$name"

fun historyDayTag(date: LocalDate) = "historyDay:$date"

fun historyItemTag(choreName: String) = "historyItem:$choreName"

fun historyDeleteTag(choreName: String) = "historyDelete:$choreName"

const val CONFIRM_DELETE_HISTORY_TAG = "confirmDeleteHistory"

/**
 * The household's chore activity a week at a time: counts, a chart by day, who did what, and every
 * entry. It's read once when the tab opens, so pulling down reloads it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(viewer: HouseholdViewer, householdId: String, viewModel: HistoryViewModel = viewModel()) {
    LaunchedEffect(householdId) { viewModel.show(householdId) }
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val today = viewModel.today()
    val isThisWeek = ui.weekStart == weekStartOf(today)
    var deleting by remember { mutableStateOf<ChoreActivity?>(null) }
    var editingChoreId by rememberSaveable { mutableStateOf<String?>(null) }
    val canWrite = LocalCanWrite.current

    Column(Modifier.fillMaxSize()) {
        WeekNavigator(
            title = weekTitle(ui.weekStart, today),
            dates = weekDates(ui.weekStart, today),
            canGoNext = !isThisWeek,
            onPrevious = viewModel::previousWeek,
            onNext = viewModel::nextWeek,
        )
        val summary = ui.summary
        when {
            ui.errorMessage != null -> Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ui.errorMessage.orEmpty(), textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Button(onClick = viewModel::retry) { Text("Try again") }
            }
            summary == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else -> PullToRefreshBox(
                isRefreshing = ui.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxSize().testTag(HISTORY_LIST_TAG),
            ) { WeekDashboard(summary, today, onEdit = if (canWrite) { activity -> editingChoreId = activity.choreId } else null, onDelete = { deleting = it }) }
        }
    }

    editingChoreId?.let { choreId -> EditChoreDialog(viewer, householdId, choreId, onClose = { editingChoreId = null }) }

    deleting?.let { activity ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete this entry?") },
            text = {
                Text(
                    "${activity.choreName}: ${activityLabel(activity, today)}. If it's the chore's latest entry, the chore " +
                        "goes back to the due date it had before.",
                )
            },
            confirmButton = {
                TextButton(onClick = { deleting = null; viewModel.delete(activity) }, modifier = Modifier.testTag(CONFIRM_DELETE_HISTORY_TAG)) {
                    Text("Delete")
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun WeekNavigator(title: String, dates: String, canGoNext: Boolean, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious, modifier = Modifier.testTag(PREVIOUS_WEEK_TAG)) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous week")
        }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}.testTag(WEEK_TITLE_TAG), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(dates, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onNext, enabled = canGoNext, modifier = Modifier.testTag(NEXT_WEEK_TAG)) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next week")
        }
    }
}

@Composable
private fun WeekDashboard(summary: WeekSummary, today: LocalDate, onEdit: ((ChoreActivity) -> Unit)?, onDelete: (ChoreActivity) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "counts") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CountTile("Done", summary.doneCount, DONE_COUNT_TAG, Modifier.weight(1f))
                CountTile("Skipped", summary.skippedCount, SKIPPED_COUNT_TAG, Modifier.weight(1f))
                CountTile("Moved", summary.movedCount, MOVED_COUNT_TAG, Modifier.weight(1f))
            }
        }
        if (summary.isEmpty) {
            item(key = "quiet") { QuietWeek() }
            return@LazyColumn
        }
        item(key = "chart") {
            SweepCard {
                Text("Done each day", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(12.dp))
                DoneByDayChart(summary.donePerDay)
            }
        }
        if (summary.people.isNotEmpty()) {
            item(key = "people") {
                Column {
                    SectionLabel("Who did what")
                    PillRow {
                        summary.people.forEach { person ->
                            Pill("${person.name} ${person.done}", Modifier.testTag(personBadgeTag(person.name)), tone = Tone.Violet, icon = Icons.Rounded.Person)
                        }
                    }
                }
            }
        }
        summary.days.forEach { day ->
            item(key = "day:${day.date}") {
                SectionLabel(dayHeading(day.date, today), Modifier.padding(top = 8.dp).testTag(historyDayTag(day.date)))
            }
            items(day.items, key = { "${it.choreId}:${it.entry.id}" }) { activity ->
                ActivityCard(activity, today, onEdit = onEdit?.let { edit -> { edit(activity) } }) { onDelete(activity) }
            }
        }
    }
}

/** A headline number with its label. */
@Composable
private fun CountTile(label: String, count: Int, tag: String, modifier: Modifier) {
    SweepCard(modifier.semantics(mergeDescendants = true) {}.testTag(tag), contentPadding = PaddingValues(12.dp)) {
        Text(count.toString(), style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Completions per day as one-color bars on a shared baseline, Monday first. Only the busiest day is
 * labeled with its number; each bar tells screen readers its day and count, and the list below the
 * chart has every entry.
 */
@Composable
private fun DoneByDayChart(donePerDay: List<Int>) {
    val most = donePerDay.maxOrNull() ?: 0
    val busiest = if (most > 0) donePerDay.indexOf(most) else -1
    Column {
        Row(Modifier.fillMaxWidth().height(CHART_HEIGHT), verticalAlignment = Alignment.Bottom) {
            donePerDay.forEachIndexed { index, count ->
                val day = DayOfWeek.MONDAY.plus(index.toLong())
                val dayName = day.getDisplayName(TextStyle.FULL, Locale.US)
                // Each day takes the chart's full height, so a day with nothing done still has a place.
                Column(
                    Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = "$dayName: $count done" }.testTag(dayBarTag(day)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    if (index == busiest) {
                        Text(count.toString(), style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(2.dp))
                    }
                    if (count > 0) {
                        val barHeight = BAR_MAX_HEIGHT * (count.toFloat() / most)
                        Box(
                            Modifier.width(BAR_WIDTH).height(barHeight)
                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            DayOfWeek.entries.forEach { day ->
                Text(
                    day.getDisplayName(TextStyle.SHORT, Locale.US),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QuietWeek() {
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp).testTag(QUIET_WEEK_TAG), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.SelfImprovement, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text("Nothing recorded this week.", style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
/** One history entry. Swiping it left uncovers Delete, the way a chore card uncovers Done; [onEdit] opens its chore. */
private fun ActivityCard(activity: ChoreActivity, today: LocalDate, onEdit: (() -> Unit)?, onDelete: () -> Unit) {
    SwipeRevealCard(
        endButton = RevealedButton("Delete", Icons.Rounded.Delete, Tone.Red, historyDeleteTag(activity.choreName), onDelete),
        enabled = LocalCanWrite.current,
        modifier = Modifier.semantics(mergeDescendants = true) {}.testTag(historyItemTag(activity.choreName)),
        resetKey = "${activity.choreId}:${activity.entry.id}",
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        onOpen = onEdit,
        openLabel = "Edit chore",
    ) {
        Text(activity.choreName, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        PillRow {
            Pill(activityLabel(activity, today), tone = toneFor(activity.entry.type))
            activity.entry.byName.takeIf { it.isNotBlank() }?.let { Pill(it, tone = Tone.Violet, icon = Icons.Rounded.Person) }
            activity.roomName?.let { Pill(it, tone = Tone.Blue, icon = Icons.Rounded.MeetingRoom) }
        }
    }
}

private fun toneFor(type: HistoryType): Color = when (type) {
    HistoryType.Completed -> Tone.Green
    HistoryType.Skipped -> Tone.Orange
    HistoryType.Pushed, HistoryType.DueNow, HistoryType.VacationMove -> Tone.Teal
}

/** "Today", "Yesterday", or "Mon, Mar 15". */
private fun dayHeading(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> ChoreMakerText.dueDate(date, today).removePrefix("Due ")
}

private val CHART_HEIGHT = 140.dp
private val BAR_MAX_HEIGHT = 110.dp
private val BAR_WIDTH = 18.dp
