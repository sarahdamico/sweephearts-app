package com.thelaststudioonearth.sweephearts.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.model.Chore
import com.thelaststudioonearth.sweephearts.ui.chore.RoomDialog
import com.thelaststudioonearth.sweephearts.ui.theme.SweepHeartsTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenHousehold: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    isDeletingAccount: Boolean = false,
    accountErrorMessage: String? = null,
    viewModel: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    val completedChores by viewModel.completedChores.collectAsStateWithLifecycle()

    var showMakeRoomDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showMakeStoreDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings & Database",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "household_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Household", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Members, invites, switching households, and the connection test.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(onClick = onOpenHousehold, modifier = Modifier.fillMaxWidth()) {
                            Text("Open household")
                        }
                    }
                }
            }

            item(key = "account_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Account", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { showSignOutDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Sign out")
                        }
                        Button(
                            onClick = { showDeleteAccountDialog = true },
                            enabled = !isDeletingAccount,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isDeletingAccount) "Deleting account..." else "Delete account")
                        }
                        accountErrorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }

            item(key = "make_rooms_and_stores_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MeetingRoom,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                text = "Room & Store Management",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }

                        Text(
                            text = "Add new rooms for chores or stores to organize your shopping list by categories.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FilledTonalButton(
                            onClick = { showMakeRoomDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.MeetingRoom, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Make Rooms")
                        }

                        FilledTonalButton(
                            onClick = { showMakeStoreDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Storefront, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Make Stores")
                        }
                    }
                }
            }

            // Section 4: Completed Chores Header & Actions
            item(key = "completed_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Completed Chores (${completedChores.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (completedChores.isNotEmpty()) {
                            TextButton(onClick = { viewModel.clearAllCompletedChores() }) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Clear All")
                            }
                        }
                    }

                    Text(
                        text = "Completed chores are automatically kept for 1 year before auto-deleting.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Section 5: Completed Chores List
            if (completedChores.isEmpty()) {
                item(key = "empty_completed") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.TaskAlt,
                                contentDescription = null,
                                modifier = Modifier.size(40.dp),
                                tint = MaterialTheme.colorScheme.outline
                            )
                            Text(
                                text = "No completed chores yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Delete chores from the main list to archive them here!",
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            } else {
                items(completedChores, key = { it.id }) { chore ->
                    CompletedChoreCard(
                        chore = chore,
                        onDelete = { viewModel.deleteChore(chore) }
                    )
                }
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Sign out?") },
            text = { Text("You can sign back in with the same Google account any time.") },
            confirmButton = {
                TextButton(onClick = { showSignOutDialog = false; onSignOut() }, modifier = Modifier.testTag(CONFIRM_SIGN_OUT_TAG)) {
                    Text("Sign out")
                }
            },
            dismissButton = { TextButton(onClick = { showSignOutDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text("Delete your account?") },
            text = {
                Text(
                    "You'll leave every household. Households where you're the last member are deleted " +
                        "with all their chores and lists. This can't be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showDeleteAccountDialog = false; onDeleteAccount() },
                    modifier = Modifier.testTag(CONFIRM_DELETE_ACCOUNT_TAG)
                ) { Text("Delete account") }
            },
            dismissButton = { TextButton(onClick = { showDeleteAccountDialog = false }) { Text("Cancel") } }
        )
    }

    // Modal Dialog: Make Room
    if (showMakeRoomDialog) {
        RoomDialog(
            title = "Make Room",
            initialName = "",
            onDismiss = { showMakeRoomDialog = false },
            onConfirm = { roomName ->
                viewModel.addRoom(roomName)
                showMakeRoomDialog = false
                Toast.makeText(context, "Room '$roomName' added!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Modal Dialog: Make Store
    if (showMakeStoreDialog) {
        StoreDialog(
            title = "Make Store",
            initialName = "",
            onDismiss = { showMakeStoreDialog = false },
            onConfirm = { storeName ->
                viewModel.addStore(storeName)
                showMakeStoreDialog = false
                Toast.makeText(context, "Store '$storeName' added!", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

private fun formatCompletedDate(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return try {
        val sdf = java.text.SimpleDateFormat("MMM dd, yyyy • h:mm a", java.util.Locale.getDefault())
        sdf.format(java.util.Date(epochMillis))
    } catch (_: Exception) {
        ""
    }
}

@Composable
fun CompletedChoreCard(
    chore: Chore,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chore.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = chore.assignedTo,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (chore.completedAt > 0L) {
                        Text(
                            text = formatCompletedDate(chore.completedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete Completed Chore Permanently",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Preview(name = "Settings Screen Preview", showBackground = true)
@Composable
fun SettingsScreenPreview() {
    SweepHeartsTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Room & Store Management Card Preview
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Room & Store Management", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        FilledTonalButton(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.MeetingRoom, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Make Rooms")
                        }
                        FilledTonalButton(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Storefront, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Make Stores")
                        }
                    }
                }

                // Completed Chores Preview
                Text("Completed Chores (2)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                CompletedChoreCard(
                    chore = Chore(id = "1", title = "Clean bathroom", roomName = "Bathroom", isCompleted = true, assignedTo = "Alex", completedAt = PREVIEW_COMPLETED_AT_MS),
                    onDelete = {}
                )
            }
        }
    }
}

// A fixed moment so the preview looks the same on every render.
private const val PREVIEW_COMPLETED_AT_MS = 1_766_300_000_000L

const val CONFIRM_SIGN_OUT_TAG = "confirmSignOut"
const val CONFIRM_DELETE_ACCOUNT_TAG = "confirmDeleteAccount"
