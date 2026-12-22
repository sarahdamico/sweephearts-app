package com.thelaststudioonearth.sweephearts.ui.kids

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.Money
import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreMakerText
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer

const val KID_TO_DO_TAG = "kidToDo"
const val KID_WALLET_TAG = "kidWallet"
const val KID_MESSAGES_TAG = "kidMessages"

fun kidChoreTag(name: String) = "kidChore:$name"

/** The kid's checklist of chores to do now (docs/features/kids-mode.md, To do). */
@Composable
fun KidToDoScreen(viewer: HouseholdViewer, householdId: String, viewModel: KidToDoViewModel = viewModel()) {
    LaunchedEffect(householdId, viewer.uid) { viewModel.show(householdId, viewer.uid) }
    val chores by viewModel.kidChores.collectAsStateWithLifecycle()
    val vacations by viewModel.vacations.collectAsStateWithLifecycle()
    val today = viewModel.today()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag(KID_TO_DO_TAG), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("To do", style = MaterialTheme.typography.headlineSmall)
        val loaded = chores
        val vacation = vacations.firstOrNull { today in it }
        when {
            loaded == null -> CircularProgressIndicator()
            vacation != null -> Text("On vacation: ${vacation.name}, back ${ChoreMakerText.shortDate(vacation.end.plusDays(1))}", style = MaterialTheme.typography.titleMedium)
            else -> {
                val toDo = kidToDo(loaded, today)
                if (toDo.isEmpty()) Text("Nothing to do right now.", style = MaterialTheme.typography.bodyLarge)
                toDo.forEach { chore ->
                    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag(kidChoreTag(chore.name)), verticalAlignment = Alignment.CenterVertically) {
                        Text(chore.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        chore.rewardCents?.let { Text(Money.format(it), style = MaterialTheme.typography.bodyLarge) }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

/** The kid's wallet in this household (docs/features/kids-mode.md, Wallet). */
@Composable
fun KidWalletScreen() {
    KidPage("Wallet", "What you earn for chores shows up here.", KID_WALLET_TAG)
}

/** Decisions on what the kid sent their parents (docs/features/kids-mode.md, Messages). */
@Composable
fun KidMessagesScreen() {
    KidPage("Messages", "When a parent approves or denies a chore you did, it shows up here.", KID_MESSAGES_TAG)
}

@Composable
private fun KidPage(title: String, emptyText: String, tag: String) {
    Column(Modifier.fillMaxSize().padding(16.dp).testTag(tag), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(emptyText, style = MaterialTheme.typography.bodyLarge)
    }
}
