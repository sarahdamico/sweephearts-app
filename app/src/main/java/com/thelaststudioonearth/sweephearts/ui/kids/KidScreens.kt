package com.thelaststudioonearth.sweephearts.ui.kids

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.Money
import com.thelaststudioonearth.sweephearts.data.chores.HouseholdChore
import com.thelaststudioonearth.sweephearts.data.kids.Submission
import com.thelaststudioonearth.sweephearts.data.kids.SubmissionStatus
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite
import com.thelaststudioonearth.sweephearts.ui.choremaker.ChoreMakerText
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer

const val KID_TO_DO_TAG = "kidToDo"
const val KID_WALLET_TAG = "kidWallet"
const val KID_MESSAGES_TAG = "kidMessages"
const val PARENT_MESSAGES_TAG = "parentMessages"
const val SEND_COMMENT_FIELD_TAG = "sendCommentField"
const val SEND_FOR_REVIEW_TAG = "sendForReview"
const val DECISION_COMMENT_FIELD_TAG = "decisionCommentField"
const val CONFIRM_DECISION_TAG = "confirmDecision"

fun kidChoreTag(name: String) = "kidChore:$name"

fun kidChoreCheckboxTag(name: String) = "kidChoreCheckbox:$name"

fun messageTag(choreName: String) = "message:$choreName"

fun approveTag(choreName: String) = "approve:$choreName"

fun denyTag(choreName: String) = "deny:$choreName"

/** The kid's checklist of chores to do now (docs/features/kids-mode.md, To do). */
@Composable
fun KidToDoScreen(viewer: HouseholdViewer, householdId: String, viewModel: KidViewModel = viewModel()) {
    LaunchedEffect(householdId, viewer.uid) { viewModel.show(householdId, viewer.asMember) }
    val chores by viewModel.kidChores.collectAsStateWithLifecycle()
    val vacations by viewModel.vacations.collectAsStateWithLifecycle()
    val submissions by viewModel.submissions.collectAsStateWithLifecycle()
    val sendState by viewModel.send.collectAsStateWithLifecycle()
    val canWrite = LocalCanWrite.current
    val today = viewModel.today()
    var sending by remember { mutableStateOf<HouseholdChore?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag(KID_TO_DO_TAG), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("To do", style = MaterialTheme.typography.headlineSmall)
        val loaded = chores
        val vacation = vacations.firstOrNull { today in it }
        when {
            loaded == null -> CircularProgressIndicator()
            vacation != null -> Text("On vacation: ${vacation.name}, back ${ChoreMakerText.shortDate(vacation.end.plusDays(1))}", style = MaterialTheme.typography.titleMedium)
            else -> {
                val rows = kidToDo(loaded, submissions, today)
                if (rows.isEmpty()) Text("Nothing to do right now.", style = MaterialTheme.typography.bodyLarge)
                rows.forEach { row ->
                    Row(
                        Modifier.fillMaxWidth().alpha(if (row.isPending) PENDING_ALPHA else 1f).semantics(mergeDescendants = true) {}
                            .testTag(kidChoreTag(row.chore.name)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = row.isPending,
                            onCheckedChange = { viewModel.clearSendError(); sending = row.chore },
                            enabled = canWrite && !row.isPending,
                            modifier = Modifier.testTag(kidChoreCheckboxTag(row.chore.name)),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(row.chore.name, style = MaterialTheme.typography.bodyLarge)
                            if (row.isPending) Text("Pending", style = MaterialTheme.typography.bodySmall)
                        }
                        row.chore.rewardCents?.let { Text(Money.format(it), style = MaterialTheme.typography.bodyLarge) }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    sending?.let { chore ->
        var comment by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { sending = null },
            title = { Text("I did it: ${chore.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it.take(MAX_COMMENT_LENGTH) },
                        label = { Text("Anything to tell your parents? (optional)") },
                        modifier = Modifier.fillMaxWidth().testTag(SEND_COMMENT_FIELD_TAG),
                    )
                    sendState.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.sendForReview(chore, comment) { sending = null } },
                    enabled = !sendState.isSending,
                    modifier = Modifier.testTag(SEND_FOR_REVIEW_TAG),
                ) { Text("Send to my parents") }
            },
            dismissButton = { TextButton(onClick = { sending = null }) { Text("Cancel") } },
        )
    }
}

/** The kid's wallet in this household (docs/features/kids-mode.md, Wallet). */
@Composable
fun KidWalletScreen() {
    Column(Modifier.fillMaxSize().padding(16.dp).testTag(KID_WALLET_TAG), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Wallet", style = MaterialTheme.typography.headlineSmall)
        Text("What you earn for chores shows up here.", style = MaterialTheme.typography.bodyLarge)
    }
}

/** Decisions on what the kid sent their parents (docs/features/kids-mode.md, Messages). */
@Composable
fun KidMessagesScreen(viewer: HouseholdViewer, householdId: String, viewModel: KidViewModel = viewModel()) {
    LaunchedEffect(householdId, viewer.uid) { viewModel.show(householdId, viewer.asMember) }
    val submissions by viewModel.submissions.collectAsStateWithLifecycle()
    val messages = kidMessages(submissions)
    // Looking at the page is what clears the red dot, including for decisions that arrive while it's open.
    LaunchedEffect(messages.firstOrNull()?.id) { viewModel.markMessagesSeen() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag(KID_MESSAGES_TAG), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Messages", style = MaterialTheme.typography.headlineSmall)
        if (messages.isEmpty()) Text("When a parent approves or denies a chore you did, it shows up here.", style = MaterialTheme.typography.bodyLarge)
        messages.forEach { message ->
            Card(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag(messageTag(message.choreName))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        when (message.status) {
                            SubmissionStatus.Approved -> "Approved: ${message.choreName}, ${Money.format(message.rewardCents)} added"
                            SubmissionStatus.Denied -> "Denied: ${message.choreName}"
                            SubmissionStatus.DoneByParent -> "Done by a parent: ${message.choreName}"
                            SubmissionStatus.Pending -> message.choreName
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    message.decidedByName?.let { Text("From $it", style = MaterialTheme.typography.bodySmall) }
                    message.decisionComment?.let { Text("\"$it\"", style = MaterialTheme.typography.bodyLarge) }
                }
            }
        }
    }
}

/** What kids sent, for a parent to approve or deny (docs/features/kids-mode.md, The Kids tab). */
@Composable
fun ParentMessagesScreen(viewer: HouseholdViewer, householdId: String, viewModel: ParentMessagesViewModel = viewModel()) {
    LaunchedEffect(householdId) { viewModel.show(householdId) }
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val canWrite = LocalCanWrite.current
    var deciding by remember { mutableStateOf<Pair<Submission, Boolean>?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag(PARENT_MESSAGES_TAG), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Messages", style = MaterialTheme.typography.headlineSmall)
        ui.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val loaded = messages
        when {
            loaded == null -> CircularProgressIndicator()
            loaded.isEmpty() -> Text("When a kid sends a chore they did, it shows up here for you to approve.", style = MaterialTheme.typography.bodyLarge)
        }
        loaded.orEmpty().forEach { message ->
            Card(Modifier.fillMaxWidth().testTag(messageTag(message.choreName))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${message.kidName}: ${message.choreName}", style = MaterialTheme.typography.titleMedium)
                    Text("${Money.format(message.rewardCents)} | Done ${ChoreMakerText.shortDate(message.doneOn)}", style = MaterialTheme.typography.bodySmall)
                    message.comment?.let { Text("\"$it\"", style = MaterialTheme.typography.bodyLarge) }
                    when (message.status) {
                        SubmissionStatus.Pending -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { viewModel.clearError(); deciding = message to true }, enabled = canWrite && !ui.isWorking, modifier = Modifier.testTag(approveTag(message.choreName))) {
                                Text("Approve")
                            }
                            TextButton(onClick = { viewModel.clearError(); deciding = message to false }, enabled = canWrite && !ui.isWorking, modifier = Modifier.testTag(denyTag(message.choreName))) {
                                Text("Deny")
                            }
                        }
                        else -> Text(decisionLine(message), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    deciding?.let { (message, approving) ->
        var comment by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { deciding = null },
            title = { Text(if (approving) "Approve ${message.choreName}?" else "Deny ${message.choreName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (approving) "${message.kidName} gets ${Money.format(message.rewardCents)}, and the chore counts as done on ${ChoreMakerText.shortDate(message.doneOn)}."
                        else "Nothing changes about the chore. ${message.kidName} sees that it was denied.",
                    )
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it.take(MAX_COMMENT_LENGTH) },
                        label = { Text("Message for ${message.kidName} (optional)") },
                        modifier = Modifier.fillMaxWidth().testTag(DECISION_COMMENT_FIELD_TAG),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deciding = null
                        if (approving) viewModel.approve(message, viewer.asMember, comment) else viewModel.deny(message, viewer.asMember, comment)
                    },
                    modifier = Modifier.testTag(CONFIRM_DECISION_TAG),
                ) { Text(if (approving) "Approve" else "Deny") }
            },
            dismissButton = { TextButton(onClick = { deciding = null }) { Text("Cancel") } },
        )
    }
}

private fun decisionLine(message: Submission): String {
    val by = message.decidedByName?.let { " by $it" }.orEmpty()
    val comment = message.decisionComment?.let { ": \"$it\"" }.orEmpty()
    return when (message.status) {
        SubmissionStatus.Approved -> "Approved$by$comment"
        SubmissionStatus.Denied -> "Denied$by$comment"
        SubmissionStatus.DoneByParent -> "Done$by, unpaid"
        SubmissionStatus.Pending -> ""
    }
}

private const val PENDING_ALPHA = 0.5f
private const val MAX_COMMENT_LENGTH = 300
