package com.thelaststudioonearth.sweephearts.ui.cleansweep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.cleansweep.ChoreStats
import com.thelaststudioonearth.sweephearts.data.Money
import com.thelaststudioonearth.sweephearts.data.cleansweep.GroceryReview
import com.thelaststudioonearth.sweephearts.data.cleansweep.Headline
import com.thelaststudioonearth.sweephearts.data.cleansweep.Suggestion
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite

const val CONFIRM_APPLY_SUGGESTION_TAG = "confirmApplySuggestion"

fun headlineTag(stat: String) = "headline:$stat"

const val NO_GROCERIES_TAG = "noGroceries"

fun groceryStatTag(stat: String) = "grocery:$stat"

fun popularItemTag(name: String) = "popularItem:$name"

fun suggestionCardTag(key: String) = "suggestion:$key"

fun applySuggestionTag(key: String) = "applySuggestion:$key"

fun dismissSuggestionTag(key: String) = "dismissSuggestion:$key"

fun choreStatsTag(choreName: String) = "choreStats:$choreName"

/** The [year]'s Clean Sweep: headline numbers, suggestions to apply, groceries, then every chore's year. */
@Composable
fun CleanSweepScreen(householdId: String, year: Int, viewModel: CleanSweepViewModel = viewModel()) {
    LaunchedEffect(householdId, year) { viewModel.show(householdId, year) }
    val report by viewModel.report.collectAsStateWithLifecycle()
    val groceries by viewModel.groceries.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val canWrite = LocalCanWrite.current
    var applying by remember { mutableStateOf<Suggestion?>(null) }

    val loaded = report
    if (loaded == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("The Clean Sweep $year", style = MaterialTheme.typography.headlineSmall)
        Text("When the dust settles...", style = MaterialTheme.typography.titleLarge)
        HeadlineNumbers(loaded.headline)

        HorizontalDivider()
        Text("Suggestions", style = MaterialTheme.typography.titleMedium)
        ui.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (loaded.suggestions.isEmpty()) Text("Nothing to change. The schedule fits how you really do things.")
        loaded.suggestions.forEach { suggestion ->
            SuggestionCard(
                suggestion,
                enabled = canWrite && !ui.isSaving,
                onApply = { applying = suggestion },
                onDismiss = { viewModel.dismiss(suggestion) },
            )
        }

        HorizontalDivider()
        Text("Groceries", style = MaterialTheme.typography.titleMedium)
        Groceries(groceries)

        HorizontalDivider()
        Text("Chore by chore", style = MaterialTheme.typography.titleMedium)
        if (loaded.choreStats.isEmpty()) Text("No chores were done, skipped, or pushed this year.")
        loaded.choreStats.forEach { stats -> ChoreStatsRow(stats) }
    }

    applying?.let { suggestion ->
        AlertDialog(
            onDismissRequest = { applying = null },
            title = { Text(CleanSweepText.question(suggestion)) },
            text = { Text("This changes ${suggestion.chore.name} for everyone in the household.") },
            confirmButton = {
                TextButton(onClick = { applying = null; viewModel.apply(suggestion) }, modifier = Modifier.testTag(CONFIRM_APPLY_SUGGESTION_TAG)) {
                    Text("Apply")
                }
            },
            dismissButton = { TextButton(onClick = { applying = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun HeadlineNumbers(headline: Headline) {
    val numbers = listOf(
        Triple("done", "Chores done", headline.done.toString()),
        Triple("onTime", "Done on time", headline.onTimePercent?.let { "$it%" } ?: "-"),
        Triple("skips", "Skips", headline.skips.toString()),
        Triple("pushes", "Pushes", headline.pushes.toString()),
        Triple("backdates", "Backdates", headline.backdates.toString()),
        Triple("vacationDays", "Days on vacation", headline.vacationDays.toString()),
    )
    numbers.forEach { (stat, label, value) ->
        NumberRow(label, value, headlineTag(stat))
    }
}

@Composable
private fun NumberRow(label: String, value: String, tag: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag(tag), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, modifier = Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Bold)
    }
}

/** The year's shopping trips in numbers. A number nobody can know yet, such as a tied top store, is left out. */
@Composable
private fun Groceries(review: GroceryReview?) {
    if (review == null) {
        Text("No shopping trips were recorded this year.", modifier = Modifier.testTag(NO_GROCERIES_TAG))
        return
    }
    val numbers = listOf(
        Triple("total", "Total spent", review.totalCents?.let(Money::format)),
        Triple("perWeek", "Average per week", review.averageWeekCents?.let(Money::format)),
        Triple("perTrip", "Average per trip", review.averageTripCents?.let(Money::format)),
        Triple("biggest", "Biggest trip", review.biggestTrip?.let(CleanSweepText::biggestTrip)),
        Triple("trips", "Shopping trips", review.trips.toString()),
        Triple("time", "Time shopping", review.timeShopping?.let(CleanSweepText::duration)),
        Triple("timePerTrip", "Average time per trip", review.averageTripTime?.let(CleanSweepText::duration)),
        Triple("usualDay", "Usual shopping day", review.usualDay?.let(CleanSweepText::weekday)),
        Triple("topStore", "Top store", review.topStore),
    )
    numbers.forEach { (stat, label, value) -> if (value != null) NumberRow(label, value, groceryStatTag(stat)) }
    if (review.tripsWithoutCost > 0) {
        Text(
            CleanSweepText.tripsWithoutCost(review.tripsWithoutCost),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (review.popularItems.isNotEmpty()) {
        Text("Most bought", style = MaterialTheme.typography.titleSmall)
        review.popularItems.forEach { item -> NumberRow(item.name, CleanSweepText.timesBought(item.trips), popularItemTag(item.name)) }
    }
}

@Composable
private fun SuggestionCard(suggestion: Suggestion, enabled: Boolean, onApply: () -> Unit, onDismiss: () -> Unit) {
    Card(Modifier.fillMaxWidth().testTag(suggestionCardTag(suggestion.key))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(CleanSweepText.why(suggestion))
            Text(CleanSweepText.question(suggestion), fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onApply, enabled = enabled, modifier = Modifier.testTag(applySuggestionTag(suggestion.key))) { Text("Apply") }
                OutlinedButton(onClick = onDismiss, enabled = enabled, modifier = Modifier.testTag(dismissSuggestionTag(suggestion.key))) { Text("Dismiss") }
            }
        }
    }
}

@Composable
private fun ChoreStatsRow(stats: ChoreStats) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag(choreStatsTag(stats.chore.name))) {
        Text(CleanSweepText.choreName(stats), style = MaterialTheme.typography.bodyLarge)
        Text(CleanSweepText.statsLine(stats), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
