package com.thelaststudioonearth.sweephearts.ui.household

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.household.Household
import com.thelaststudioonearth.sweephearts.data.household.Invite
import com.thelaststudioonearth.sweephearts.data.household.InviteCode
import com.thelaststudioonearth.sweephearts.data.household.MemberRole
import com.thelaststudioonearth.sweephearts.ui.DataErrorBanner
import com.thelaststudioonearth.sweephearts.ui.LocalAppClock
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration

const val HOUSEHOLD_NAME_FIELD_TAG = "householdNameField"
const val HOUSEHOLD_TITLE_TAG = "householdTitle"
const val INVITE_CODE_FIELD_TAG = "inviteCodeField"
const val INVITE_CODE_TEXT_TAG = "inviteCodeText"
const val INVITE_COUNTDOWN_TAG = "inviteCountdown"
const val ADD_ADULT_TAG = "addAdult"
const val ADD_KID_TAG = "addKid"

fun memberRowTag(name: String) = "member:$name"

/** For someone who belongs to no household yet. */
@Composable
fun StartOrJoinScreen(dataErrors: DataErrors, onStart: () -> Unit, onJoin: () -> Unit) {
    HouseholdLayout(dataErrors) {
        Text("Set up your household", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Start a new household, or join one by scanning a code from someone already in it.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text("Start a new household") }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onJoin, modifier = Modifier.fillMaxWidth()) { Text("Join a household") }
    }
}

@Composable
fun NewHouseholdScreen(state: HouseholdUiState, dataErrors: DataErrors, onCreate: (String) -> Unit, onBack: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    HouseholdLayout(dataErrors) {
        Text("Name your household", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(24.dp))
        HouseholdNameField(name, state.errorMessage, onValueChange = { name = it })
        Spacer(Modifier.height(16.dp))
        Button(onClick = { onCreate(name) }, enabled = !state.isWorking, modifier = Modifier.fillMaxWidth()) {
            Text("Start household")
        }
        TextButton(onClick = onBack) { Text("Back") }
    }
}

@Composable
fun JoinHouseholdScreen(state: HouseholdUiState, dataErrors: DataErrors, onJoin: (String) -> Unit, onBack: () -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    var scanMessage by remember { mutableStateOf<String?>(null) }
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    HouseholdLayout(dataErrors) {
        Text("Join a household", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "On a phone already in the household, open Settings, then Household, then Add to household.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = {
                val currentActivity = activity ?: return@Button
                scope.launch {
                    scanMessage = null
                    val scanned = runCatching { scanQrCode(currentActivity) }
                    val scannedCode = scanned.getOrNull()?.let(InviteCode::fromQrPayload)
                    when {
                        scannedCode != null -> onJoin(scannedCode)
                        scanned.isFailure -> scanMessage = "Couldn't open the scanner. Enter the code instead."
                        scanned.getOrNull() != null -> scanMessage = "That isn't a SweepHearts code. Enter the code instead."
                    }
                }
            },
            enabled = !state.isWorking,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Scan QR code") }
        Spacer(Modifier.height(24.dp))
        Text("Or enter the code", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = code,
            onValueChange = { code = it },
            label = { Text("Invite code") },
            placeholder = { Text("K7P-29X") },
            singleLine = true,
            isError = (state.errorMessage ?: scanMessage) != null,
            supportingText = (state.errorMessage ?: scanMessage)?.let { message -> { Text(message) } },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onJoin(code) }),
            modifier = Modifier.fillMaxWidth().testTag(INVITE_CODE_FIELD_TAG),
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = { onJoin(code) }, enabled = !state.isWorking, modifier = Modifier.fillMaxWidth()) { Text("Join") }
        TextButton(onClick = onBack) { Text("Back") }
    }
}

/** The household page: members, invites, switching, renaming, leaving, and the connection test. */
@Composable
fun HouseholdScreen(
    household: Household?,
    viewerUid: String,
    otherHouseholds: List<Household>,
    state: HouseholdUiState,
    dataErrors: DataErrors,
    onAddMember: (MemberRole) -> Unit,
    onDismissInvite: () -> Unit,
    onNewInvite: (MemberRole) -> Unit,
    onJoin: () -> Unit,
    onStartNew: () -> Unit,
    onSwitch: (String) -> Unit,
    onRename: (String) -> Unit,
    onLeave: () -> Unit,
    onTestConnection: () -> Unit,
) {
    var showRename by remember { mutableStateOf(false) }
    var showLeave by remember { mutableStateOf(false) }
    var choosingRole by remember { mutableStateOf(false) }
    val canWrite = LocalCanWrite.current
    // A successful rename changes the name, which closes the dialog; a rejected name leaves it open.
    LaunchedEffect(household?.name) { showRename = false }
    // Until the household loads there is nothing to act on, and drawing the page early would make it
    // jump under the person's finger when the members and other households arrive.
    if (household == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    // The tabs around this page already show the data error banner.
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(household.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).testTag(HOUSEHOLD_TITLE_TAG))
                TextButton(onClick = { showRename = true }, enabled = canWrite) { Text("Rename") }
            }
            state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Text("Members", style = MaterialTheme.typography.titleMedium)
            household.members.forEach { member ->
                Text(
                    if (member.role == MemberRole.Kid) "${member.name} (kid)" else member.name,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.testTag(memberRowTag(member.name)),
                )
            }
            Button(onClick = { choosingRole = true }, enabled = !state.isWorking && canWrite, modifier = Modifier.fillMaxWidth()) {
                Text("Add to household")
            }

            HorizontalDivider()
            if (otherHouseholds.isNotEmpty()) {
                Text("Switch household", style = MaterialTheme.typography.titleMedium)
                otherHouseholds.forEach { other ->
                    OutlinedButton(onClick = { onSwitch(other.id) }, enabled = !state.isWorking && canWrite, modifier = Modifier.fillMaxWidth()) {
                        Text(other.name)
                    }
                }
            }
            OutlinedButton(onClick = onJoin, enabled = canWrite, modifier = Modifier.fillMaxWidth()) { Text("Join household") }
            OutlinedButton(onClick = onStartNew, enabled = canWrite, modifier = Modifier.fillMaxWidth()) { Text("Start a new household") }

            HorizontalDivider()
            OutlinedButton(onClick = onTestConnection, enabled = !state.isWorking && canWrite, modifier = Modifier.fillMaxWidth()) {
                Text("Test connection")
            }
            state.connectionResult?.let { Text(it) }

            HorizontalDivider()
            Button(
                onClick = { showLeave = true },
                enabled = !state.isWorking && canWrite,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Leave household") }
        }
    }

    if (choosingRole) {
        AlertDialog(
            onDismissRequest = { choosingRole = false },
            title = { Text("Who are you adding?") },
            text = { Text("Kids get a simpler app: their own paid chores and a wallet. This can't be changed later.") },
            confirmButton = {
                TextButton(onClick = { choosingRole = false; onAddMember(MemberRole.Kid) }, modifier = Modifier.testTag(ADD_KID_TAG)) { Text("A kid") }
            },
            dismissButton = {
                TextButton(onClick = { choosingRole = false; onAddMember(MemberRole.Parent) }, modifier = Modifier.testTag(ADD_ADULT_TAG)) { Text("An adult") }
            },
        )
    }
    state.invite?.let { invite -> InviteDialog(invite, onNewInvite = { onNewInvite(invite.role) }, onDismiss = onDismissInvite) }
    if (showRename) {
        RenameDialog(household.name, state.errorMessage, onRename = onRename, onDismiss = { showRename = false })
    }
    if (showLeave) {
        val deletesHousehold = household.isOnlyParent(viewerUid)
        AlertDialog(
            onDismissRequest = { showLeave = false },
            title = { Text("Leave ${household.name}?") },
            text = {
                Text(
                    when {
                        !deletesHousehold -> "You'll need a new invite to come back."
                        household.hasKids ->
                            "You're the only parent, so leaving deletes ${household.name} and all of its chores and lists, for the kids too."
                        else -> "You're the last member, so leaving deletes ${household.name} and all of its chores and lists."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = { showLeave = false; onLeave() }) { Text(if (deletesHousehold) "Leave and delete" else "Leave") }
            },
            dismissButton = { TextButton(onClick = { showLeave = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun InviteDialog(invite: Invite, onNewInvite: () -> Unit, onDismiss: () -> Unit) {
    val clock = LocalAppClock.current
    var remaining by remember(invite) { mutableStateOf(Duration.between(clock.instant(), invite.expiresAt)) }
    LaunchedEffect(invite) {
        while (!remaining.isNegative && !remaining.isZero) {
            delay(1_000)
            remaining = Duration.between(clock.instant(), invite.expiresAt)
        }
    }
    val isExpired = remaining.isNegative || remaining.isZero
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (invite.role == MemberRole.Kid) "Add a kid" else "Add an adult") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                QrCode(InviteCode.qrPayload(invite.code), Modifier.widthIn(max = 240.dp).fillMaxWidth())
                Spacer(Modifier.height(16.dp))
                Text(
                    InviteCode.display(invite.code),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.testTag(INVITE_CODE_TEXT_TAG),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (isExpired) "This code has expired." else "Expires in ${formatCountdown(remaining)}",
                    modifier = Modifier.testTag(INVITE_COUNTDOWN_TAG),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        dismissButton = if (isExpired) ({ TextButton(onClick = onNewInvite) { Text("New code") } }) else null,
    )
}

@Composable
private fun RenameDialog(currentName: String, errorMessage: String?, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename household") },
        text = { HouseholdNameField(name, errorMessage, onValueChange = { name = it }) },
        confirmButton = { TextButton(onClick = { onRename(name) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun HouseholdNameField(name: String, errorMessage: String?, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        onValueChange = onValueChange,
        label = { Text("Household name") },
        singleLine = true,
        isError = errorMessage != null,
        supportingText = errorMessage?.let { message -> { Text(message) } },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        modifier = Modifier.fillMaxWidth().testTag(HOUSEHOLD_NAME_FIELD_TAG),
    )
}

@Composable
private fun HouseholdLayout(dataErrors: DataErrors, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        DataErrorBanner(dataErrors)
        Column(
            Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

/** "9:05" for nine minutes and five seconds. */
internal fun formatCountdown(remaining: Duration): String {
    val seconds = remaining.seconds.coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
