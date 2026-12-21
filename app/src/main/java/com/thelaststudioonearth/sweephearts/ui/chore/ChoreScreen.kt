package com.thelaststudioonearth.sweephearts.ui.chore

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thelaststudioonearth.sweephearts.data.model.Chore
import com.thelaststudioonearth.sweephearts.data.model.FrequencyType
import com.thelaststudioonearth.sweephearts.ui.LocalAppClock
import com.thelaststudioonearth.sweephearts.ui.theme.SweepHeartsTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class ChoreFilter(val label: String) {
    TODAY("Today"),
    TODAY_TOMORROW("Today + tomorrow"),
    NEXT_7_DAYS("Next 7 days"),
    ALL("All")
}

private fun parseDayOfWeek(dayStr: String): java.time.DayOfWeek? {
    return when (dayStr.trim().lowercase()) {
        "mon", "monday" -> java.time.DayOfWeek.MONDAY
        "tue", "tuesday" -> java.time.DayOfWeek.TUESDAY
        "wed", "wednesday" -> java.time.DayOfWeek.WEDNESDAY
        "thu", "thursday" -> java.time.DayOfWeek.THURSDAY
        "fri", "friday" -> java.time.DayOfWeek.FRIDAY
        "sat", "saturday" -> java.time.DayOfWeek.SATURDAY
        "sun", "sunday" -> java.time.DayOfWeek.SUNDAY
        else -> null
    }
}

private fun isChoreInFilter(chore: Chore, filter: ChoreFilter, today: LocalDate): Boolean {
    if (filter == ChoreFilter.ALL) return true

    val startDate = today
    val endDate = when (filter) {
        ChoreFilter.TODAY -> today
        ChoreFilter.TODAY_TOMORROW -> today.plusDays(1)
        ChoreFilter.NEXT_7_DAYS -> today.plusDays(6)
        ChoreFilter.ALL -> today
    }

    val freqType = FrequencyType.fromDisplayName(chore.frequencyType)

    // Check frequency: Day(s) of the week (e.g. "Tue" or "Mon, Wed, Fri")
    if (freqType == FrequencyType.DAYS_OF_WEEK && chore.frequencyDetails.isNotBlank()) {
        val selectedDays = chore.frequencyDetails.split(", ").mapNotNull { parseDayOfWeek(it) }.toSet()
        if (selectedDays.isNotEmpty()) {
            var d = startDate
            while (!d.isAfter(endDate)) {
                if (selectedDays.contains(d.dayOfWeek)) {
                    return true
                }
                d = d.plusDays(1)
            }
            return false
        }
    }

    // Check frequency: Day of the month (e.g. "15th of month")
    if (freqType == FrequencyType.DAY_OF_MONTH && chore.frequencyDetails.isNotBlank()) {
        val dayNum = chore.frequencyDetails.filter { it.isDigit() }.toIntOrNull()
        if (dayNum != null && dayNum in 1..31) {
            var d = startDate
            while (!d.isAfter(endDate)) {
                if (d.dayOfMonth == dayNum) {
                    return true
                }
                d = d.plusDays(1)
            }
            return false
        }
    }

    // Fallback: Check standard due date
    if (chore.dueDate.isBlank()) return true

    val choreDate = try {
        LocalDate.parse(chore.dueDate, DateTimeFormatter.ISO_LOCAL_DATE)
    } catch (_: Exception) {
        return true
    }

    return choreDate <= endDate
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoreScreen(
    viewModel: ChoreViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val chores by viewModel.chores.collectAsStateWithLifecycle()
    var selectedFilter by remember { mutableStateOf(ChoreFilter.TODAY) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Chores",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Filter option buttons row
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChoreFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) }
                        )
                    }
                }
            }

            // Filtered chores list or empty state
            val today = LocalDate.now(LocalAppClock.current)
            val filteredChores = remember(chores, selectedFilter, today) {
                chores.filter { isChoreInFilter(it, selectedFilter, today) }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) {
                if (filteredChores.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        val emptyMessage = when (selectedFilter) {
                            ChoreFilter.TODAY -> "No chores due for today! Enjoy your day."
                            ChoreFilter.TODAY_TOMORROW -> "No chores due today or tomorrow!"
                            ChoreFilter.NEXT_7_DAYS -> "No chores due in the next 7 days!"
                            ChoreFilter.ALL -> "No chores added yet."
                        }
                        Text(
                            text = emptyMessage,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredChores, key = { it.id }) { chore ->
                            ChoreItemCard(
                                chore = chore,
                                onToggleCompletion = { viewModel.toggleChoreCompletion(chore) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChoreItemCard(
    chore: Chore,
    onToggleCompletion: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (chore.isCompleted)
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            else
                MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = chore.isCompleted,
                onCheckedChange = { onToggleCompletion() }
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = chore.title,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (chore.isCompleted) TextDecoration.LineThrough else null,
                    color = if (chore.isCompleted)
                        MaterialTheme.colorScheme.onSurfaceVariant
                    else
                        MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (chore.roomName.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = chore.roomName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (chore.assignedTo.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Assigned To",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = chore.assignedTo,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (chore.dueDate.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = "Due Date",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = chore.dueDate,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Chore Screen Preview", showBackground = true)
@Composable
fun ChoreScreenPreview() {
    SweepHeartsTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(16.dp)) {
                ChoreItemCard(
                    chore = Chore(id = "1", title = "Clean the kitchen", roomName = "Kitchen", assignedTo = "Alex", dueDate = "2026-06-07", isCompleted = false),
                    onToggleCompletion = {}
                )
                Spacer(modifier = Modifier.height(8.dp))
                ChoreItemCard(
                    chore = Chore(id = "2", title = "Walk the dog", roomName = "Living Room", assignedTo = "Sam", dueDate = "2026-06-07", isCompleted = true),
                    onToggleCompletion = {}
                )
            }
        }
    }
}
