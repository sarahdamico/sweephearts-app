package com.thelaststudioonearth.sweephearts.ui.settings

import com.thelaststudioonearth.sweephearts.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.Image
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.user.DisplayName
import com.thelaststudioonearth.sweephearts.data.user.UserRepository
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite
import com.thelaststudioonearth.sweephearts.ui.design.SectionLabel
import com.thelaststudioonearth.sweephearts.ui.design.SweepCard
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer
import com.thelaststudioonearth.sweephearts.ui.onboarding.AppIcon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.thelaststudioonearth.sweephearts.ui.tour.HOUSEHOLD_TARGET
import com.thelaststudioonearth.sweephearts.ui.tour.tourTarget

const val CONFIRM_SIGN_OUT_TAG = "confirmSignOut"
const val CONFIRM_DELETE_ACCOUNT_TAG = "confirmDeleteAccount"
const val SETTINGS_NAME_FIELD_TAG = "settingsNameField"
const val CHANGE_NAME_TAG = "changeName"
const val APP_VERSION_TAG = "appVersion"
const val ABOUT_TAG = "about"

/** The studio that makes SweepHearts. Its logo in the About dialog is described by this name. */
const val STUDIO_NAME = "thelaststudioonearth"
const val STUDIO_LOGO_TAG = "studioLogo"
// The logo image is square, but the drawing fills only its middle half vertically, with transparent
// space above and below. It's drawn at full size inside a shorter frame that clips that space.
private val STUDIO_LOGO_SIZE = 176.dp
private val STUDIO_LOGO_FRAME_HEIGHT = 104.dp
const val LEAVE_HOUSEHOLD_TAG = "leaveHousehold"
const val OPEN_CHORE_MAKER_TAG = "openChoreMaker"
const val OPEN_REMINDERS_TAG = "openReminders"
const val SHOW_TOUR_TAG = "showTour"

fun openCleanSweepTag(year: Int) = "openCleanSweep:$year"

/** A year's Clean Sweep that Settings offers, labeled like "2027 so far" or "2026". */
data class CleanSweepLink(val year: Int, val label: String)
const val CONFIRM_LEAVE_HOUSEHOLD_TAG = "confirmLeaveHousehold"

data class RenameUiState(val isSaving: Boolean = false, val errorMessage: String? = null)

class SettingsViewModel(private val users: UserRepository = UserRepository()) : ViewModel() {
    private val renameProgress = MutableStateFlow(RenameUiState())
    val rename: StateFlow<RenameUiState> = renameProgress.asStateFlow()

    fun clearRenameError() {
        renameProgress.value = RenameUiState()
    }

    /** Changes [viewer]'s name everywhere, then calls [onRenamed]. */
    fun rename(viewer: HouseholdViewer, input: String, onRenamed: () -> Unit) {
        val name = when (val validation = DisplayName.validate(input)) {
            is DisplayName.Validation.Valid -> validation.name
            DisplayName.Validation.Empty -> return run { renameProgress.value = RenameUiState(errorMessage = "Enter your name.") }
            DisplayName.Validation.TooLong ->
                return run { renameProgress.value = RenameUiState(errorMessage = "Use ${DisplayName.MAX_LENGTH} characters or fewer.") }
        }
        renameProgress.value = RenameUiState(isSaving = true)
        viewModelScope.launch {
            renameProgress.value = try {
                users.rename(viewer.uid, name, viewer.householdIds)
                onRenamed()
                RenameUiState()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("SweepHearts", "Couldn't change the name", error)
                RenameUiState(errorMessage = "Couldn't save your name. Check your connection and try again.")
            }
        }
    }
}

/**
 * Personal and account settings, and the way to the household's own pages. A kid gets no household
 * page, so [onOpenHousehold] is null for them and [onLeaveHousehold] offers leaving here instead.
 */
@Composable
fun SettingsScreen(
    viewer: HouseholdViewer,
    householdName: String,
    onOpenHousehold: (() -> Unit)?,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    isDeletingAccount: Boolean,
    accountErrorMessage: String?,
    onOpenChoreMaker: (() -> Unit)? = null,
    onOpenReminders: (() -> Unit)? = null,
    onShowTour: (() -> Unit)? = null,
    onOpenVacations: (() -> Unit)? = null,
    cleanSweeps: List<CleanSweepLink> = emptyList(),
    onOpenCleanSweep: (year: Int) -> Unit = {},
    onLeaveHousehold: (() -> Unit)? = null,
    viewModel: SettingsViewModel = viewModel(),
) {
    var confirmingLeave by remember { mutableStateOf(false) }
    val canWrite = LocalCanWrite.current
    val rename by viewModel.rename.collectAsStateWithLifecycle()
    var editingName by remember { mutableStateOf(false) }
    var confirmingSignOut by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }

    var showingAbout by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("You")
        SweepCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            SettingRow(title = "Your name", value = viewer.name) {
                TextButton(onClick = { viewModel.clearRenameError(); editingName = true }, enabled = canWrite, modifier = Modifier.testTag(CHANGE_NAME_TAG)) {
                    Text("Change")
                }
            }
            if (onOpenReminders != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingRow(title = "Reminders", value = "Chore notifications") {
                    TextButton(onClick = onOpenReminders, modifier = Modifier.testTag(OPEN_REMINDERS_TAG)) { Text("Open") }
                }
            }
            if (onShowTour != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingRow(title = "Welcome tour", value = "A quick look around the app") {
                    TextButton(onClick = onShowTour, modifier = Modifier.testTag(SHOW_TOUR_TAG)) { Text("Show") }
                }
            }
        }

        SectionLabel("Household")
        SweepCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            SettingRow(title = "Current household", value = householdName, modifier = Modifier.tourTarget(HOUSEHOLD_TARGET)) {
                when {
                    onOpenHousehold != null -> TextButton(onClick = onOpenHousehold) { Text("Open household") }
                    onLeaveHousehold != null -> TextButton(onClick = { confirmingLeave = true }, enabled = canWrite, modifier = Modifier.testTag(LEAVE_HOUSEHOLD_TAG)) {
                        Text("Leave household")
                    }
                }
            }
            if (onOpenChoreMaker != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingRow(title = "Chore Maker", value = "Rooms and chores") {
                    TextButton(onClick = onOpenChoreMaker, modifier = Modifier.testTag(OPEN_CHORE_MAKER_TAG)) { Text("Open") }
                }
            }
            if (onOpenVacations != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingRow(title = "Vacations", value = null) { TextButton(onClick = onOpenVacations) { Text("Open vacations") } }
            }
            if (cleanSweeps.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingRow(title = "The Clean Sweep", value = "Your year of chores") {
                    Column(horizontalAlignment = Alignment.End) {
                        cleanSweeps.forEach { link ->
                            TextButton(onClick = { onOpenCleanSweep(link.year) }, modifier = Modifier.testTag(openCleanSweepTag(link.year))) {
                                Text(link.label)
                            }
                        }
                    }
                }
            }
        }

        SectionLabel("Account")
        SweepCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { confirmingSignOut = true }, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
                Button(
                    onClick = { confirmingDelete = true },
                    enabled = canWrite && !isDeletingAccount,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (isDeletingAccount) "Deleting account..." else "Delete account") }
                accountErrorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }

        TextButton(onClick = { showingAbout = true }, modifier = Modifier.align(Alignment.CenterHorizontally).testTag(ABOUT_TAG)) {
            Text("About SweepHearts")
        }
    }

    if (showingAbout) {
        AlertDialog(
            onDismissRequest = { showingAbout = false },
            icon = { AppIcon(Modifier.size(72.dp)) },
            title = { Text("SweepHearts") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(appVersion(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag(APP_VERSION_TAG))
                    Spacer(Modifier.height(16.dp))
                    Box(Modifier.size(STUDIO_LOGO_SIZE, STUDIO_LOGO_FRAME_HEIGHT).clipToBounds(), contentAlignment = Alignment.Center) {
                        Image(
                            painterResource(R.drawable.studio_logo),
                            contentDescription = "$STUDIO_NAME logo",
                            modifier = Modifier.requiredSize(STUDIO_LOGO_SIZE).testTag(STUDIO_LOGO_TAG),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showingAbout = false }) { Text("Close") } },
        )
    }

    if (editingName) {
        var name by rememberSaveable { mutableStateOf(viewer.name) }
        AlertDialog(
            onDismissRequest = { editingName = false },
            title = { Text("Change your name") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    isError = rename.errorMessage != null,
                    supportingText = rename.errorMessage?.let { message -> { Text(message) } },
                    modifier = Modifier.fillMaxWidth().testTag(SETTINGS_NAME_FIELD_TAG),
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.rename(viewer, name) { editingName = false } }, enabled = !rename.isSaving) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingName = false }) { Text("Cancel") } },
        )
    }
    if (confirmingLeave && onLeaveHousehold != null) {
        AlertDialog(
            onDismissRequest = { confirmingLeave = false },
            title = { Text("Leave $householdName?") },
            text = { Text("You'll need a new invite to come back, and your wallet here goes away.") },
            confirmButton = {
                TextButton(onClick = { confirmingLeave = false; onLeaveHousehold() }, modifier = Modifier.testTag(CONFIRM_LEAVE_HOUSEHOLD_TAG)) { Text("Leave") }
            },
            dismissButton = { TextButton(onClick = { confirmingLeave = false }) { Text("Cancel") } },
        )
    }
    if (confirmingSignOut) {
        AlertDialog(
            onDismissRequest = { confirmingSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("You can sign back in with the same Google account any time.") },
            confirmButton = {
                TextButton(onClick = { confirmingSignOut = false; onSignOut() }, modifier = Modifier.testTag(CONFIRM_SIGN_OUT_TAG)) { Text("Sign out") }
            },
            dismissButton = { TextButton(onClick = { confirmingSignOut = false }) { Text("Cancel") } },
        )
    }
    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text("Delete your account?") },
            text = {
                Text(
                    "You'll leave every household. Households where you're the last member are deleted " +
                        "with all their chores and lists. This can't be undone.",
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmingDelete = false; onDeleteAccount() }, modifier = Modifier.testTag(CONFIRM_DELETE_ACCOUNT_TAG)) {
                    Text("Delete account")
                }
            },
            dismissButton = { TextButton(onClick = { confirmingDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingRow(title: String, value: String?, modifier: Modifier = Modifier, action: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        action()
    }
}

@Composable
private fun appVersion(): String {
    val context = LocalContext.current
    return remember(context) {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "Version ${info.versionName}"
    }
}
