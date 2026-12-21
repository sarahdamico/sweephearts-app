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
import com.thelaststudioonearth.sweephearts.data.cleansweep.Headline
import com.thelaststudioonearth.sweephearts.data.cleansweep.Suggestion
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite

const val CONFIRM_APPLY_SUGGESTION_TAG = "confirmApplySuggestion"

fun headlineTag(stat: String) = "headline:$stat"

fun suggestionCardTag(key: String) = "suggestion:$key"

fun applySuggestionTag(key: String) = "applySuggestion:$key"

fun dismissSuggestionTag(key: String) = "dismissSuggestion:$key"

fun choreStatsTag(choreName: String) = "choreStats:$choreName"

/** The [year]'s Clean Sweep: headline numbers, suggestions to apply, then every chore's year. */
@Composable
fun CleanSweepScreen(householdId: String, year: Int, viewModel: CleanSweepViewModel = viewModel()) {
    LaunchedEffect(householdId, year) { viewModel.show(householdId, year) }
    val report by viewModel.report.collectAsStateWithLifecycle()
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
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag(headlineTag(stat))) {
            Text(label, modifier = Modifier.weight(1f))
            Text(value, fontWeight = FontWeight.Bold)
        }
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
