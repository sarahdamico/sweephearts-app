package com.thelaststudioonearth.sweephearts.ui.reminders

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.household.Household
import com.thelaststudioonearth.sweephearts.data.household.MemberRole
import com.thelaststudioonearth.sweephearts.data.reminders.ChoreReminder
import com.thelaststudioonearth.sweephearts.data.reminders.ReminderText
import com.thelaststudioonearth.sweephearts.reminders.ReminderAlarms
import com.thelaststudioonearth.sweephearts.reminders.ReminderNotifications
import com.thelaststudioonearth.sweephearts.ui.ChoicePicker
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite
import com.thelaststudioonearth.sweephearts.ui.design.SectionLabel
import com.thelaststudioonearth.sweephearts.ui.design.SweepCard
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

const val SAVE_REMINDER_TAG = "saveReminder"
const val DELETE_REMINDER_TAG = "deleteReminder"
const val REMINDER_HOUR_TAG = "reminderHour"
const val REMINDER_MINUTE_TAG = "reminderMinute"
const val REMINDER_AM_PM_TAG = "reminderAmPm"
const val NOTIFICATIONS_OFF_TAG = "notificationsOff"
const val ALARMS_LATE_TAG = "alarmsLate"

fun addReminderTag(forUid: String) = "addReminder:$forUid"

fun reminderCardTag(forUid: String, time: String) = "reminder:$forUid:$time"

fun reminderSwitchTag(forUid: String, time: String) = "reminderSwitch:$forUid:$time"

fun reminderDayTag(day: DayOfWeek) = "reminderDay:${day.name}"

fun reminderPersonTag(uid: String) = "reminderPerson:$uid"

const val REMINDER_ANYONE_TAG = "reminderPerson:anyone"

fun kidPhoneNoteTag(forUid: String) = "kidPhoneNote:$forUid"

/** What a parent needs to know about a kid's reminders: they ring on the kid's phone, which must allow notifications. */
fun kidPhoneNote(kidName: String) =
    "These ring on $kidName's phone, which needs SweepHearts and notifications allowed. The app asks $kidName the next time it opens."

/**
 * Chore reminders (docs/features/reminders.md): the viewer's own, and each kid's for a parent. A
 * reminder rings on the phone of the person it's for, so one set up for a kid rings on the kid's.
 */
@Composable
fun RemindersScreen(viewer: HouseholdViewer, householdId: String, viewModel: RemindersViewModel = viewModel()) {
    val context = LocalContext.current
    val household by viewModel.household.collectAsStateWithLifecycle()
    val reminderList by viewModel.reminderList.collectAsStateWithLifecycle()
    val canWrite = LocalCanWrite.current
    var editing by remember { mutableStateOf<ChoreReminder?>(null) }
    // Rechecked whenever the page comes back, since both are changed in Android's settings.
    var notificationsAllowed by remember { mutableStateOf(ReminderNotifications.canPost(context)) }
    var ringsOnTime by remember { mutableStateOf(ReminderAlarms.canRingOnTime(context)) }
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = ReminderNotifications.canPost(context)
        ringsOnTime = ReminderAlarms.canRingOnTime(context)
        onPauseOrDispose { }
    }
    val askForNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsAllowed = ReminderNotifications.canPost(context)
    }

    val loadedHousehold = household
    LaunchedEffect(householdId, viewer.uid) { viewModel.show(householdId, viewer.uid) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Reminders", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Text(
            "At each reminder's time, its phone gets one notification listing the chores due that day.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!notificationsAllowed) {
            Notice(
                "Notifications are off for SweepHearts on this phone, so your reminders can't show.",
                action = "Turn on",
                tag = NOTIFICATIONS_OFF_TAG,
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }
            }
        }
        if (!ringsOnTime) {
            Notice(
                "Reminders may come a little late while your phone is asleep. Allow alarms for on-time reminders.",
                action = "Allow",
                tag = ALARMS_LATE_TAG,
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                }
            }
        }

        val reminders = reminderList
        if (loadedHousehold != null && reminders != null) {
            RemindersViewModel.targets(loadedHousehold, viewer.uid).forEach { forUid ->
                val name = loadedHousehold.members.firstOrNull { it.uid == forUid }?.name.orEmpty()
                SectionLabel(if (forUid == viewer.uid) "Your reminders" else "$name's reminders", Modifier.padding(top = 8.dp))
                if (forUid != viewer.uid) {
                    Text(
                        kidPhoneNote(name),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag(kidPhoneNoteTag(forUid)),
                    )
                }
                val theirs = reminders.filter { it.forUid == forUid }.sortedBy { it.time }
                if (theirs.isEmpty()) {
                    Text("No reminders yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                theirs.forEach { reminder ->
                    ReminderCard(
                        reminder = reminder,
                        household = loadedHousehold,
                        canWrite = canWrite,
                        onOpen = { editing = reminder },
                        onToggle = { viewModel.setEnabled(reminder, it) },
                    )
                }
                TextButton(onClick = { editing = newReminder(householdId, forUid, loadedHousehold) }, enabled = canWrite, modifier = Modifier.testTag(addReminderTag(forUid))) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add reminder")
                }
            }
        }
    }

    val open = editing
    if (open != null && loadedHousehold != null) {
        ReminderEditor(
            reminder = open,
            household = loadedHousehold,
            onSave = { saved ->
                editing = null
                viewModel.save(saved)
                // A reminder for this phone needs notifications; one for a kid rings on the kid's phone.
                val needsPermission = saved.forUid == viewer.uid && saved.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                if (needsPermission && !ReminderNotifications.canPost(context)) askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            },
            onDelete = { editing = null; viewModel.delete(open) },
            onDismiss = { editing = null },
        )
    }
}

/** A new reminder for [forUid]: 7:00 AM every day. A kid's covers their own chores; anyone else's starts with their own and Anyone's. */
private fun newReminder(householdId: String, forUid: String, household: Household): ChoreReminder {
    val isKid = household.roleOf(forUid) == MemberRole.Kid
    return ChoreReminder(
        id = "",
        householdId = householdId,
        forUid = forUid,
        time = LocalTime.of(7, 0),
        days = DayOfWeek.entries.toSet(),
        people = setOf(forUid),
        includesAnyone = !isKid,
        enabled = true,
    )
}

@Composable
private fun Notice(text: String, action: String, tag: String, onAction: () -> Unit) {
    SweepCard(Modifier.testTag(tag)) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onAction, modifier = Modifier.align(Alignment.End)) { Text(action) }
    }
}

@Composable
private fun ReminderCard(reminder: ChoreReminder, household: Household, canWrite: Boolean, onOpen: () -> Unit, onToggle: (Boolean) -> Unit) {
    val time = ReminderText.time(reminder.time)
    SweepCard(Modifier.testTag(reminderCardTag(reminder.forUid, time)), onClick = onOpen.takeIf { canWrite }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(time, style = MaterialTheme.typography.titleLarge)
                Text(ReminderText.days(reminder.days), style = MaterialTheme.typography.bodyMedium)
                Text(
                    ReminderText.people(reminder, household.members.map { it.uid to it.name }),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = reminder.enabled,
                onCheckedChange = onToggle,
                enabled = canWrite,
                modifier = Modifier.testTag(reminderSwitchTag(reminder.forUid, time)),
            )
        }
    }
}

/**
 * Adding or changing a reminder: its time, its days, and whose chores it covers. A kid's phone can
 * read only the kid's own chores, so a kid's reminder covers just them.
 */
@Composable
private fun ReminderEditor(reminder: ChoreReminder, household: Household, onSave: (ChoreReminder) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var hour by remember { mutableIntStateOf(reminder.time.hour) }
    var minute by remember { mutableIntStateOf(reminder.time.minute) }
    var days by remember { mutableStateOf(reminder.days) }
    var people by remember { mutableStateOf(reminder.people) }
    var includesAnyone by remember { mutableStateOf(reminder.includesAnyone) }
    var problem by remember { mutableStateOf<String?>(null) }
    val forKid = household.roleOf(reminder.forUid) == MemberRole.Kid
    val forName = household.members.firstOrNull { it.uid == reminder.forUid }?.name.orEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (reminder.id.isEmpty()) "New reminder" else "Edit reminder") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val shownHour = (hour % 12).let { if (it == 0) 12 else it }
                    ChoicePicker("Hour", shownHour.toString(), (1..12).map { it.toString() }, REMINDER_HOUR_TAG, Modifier.weight(1f)) { choice ->
                        hour = (choice.toInt() % 12) + if (hour >= 12) 12 else 0
                    }
                    ChoicePicker("Min", "%02d".format(minute), (0..59).map { "%02d".format(it) }, REMINDER_MINUTE_TAG, Modifier.weight(1f)) { choice ->
                        minute = choice.toInt()
                    }
                    ChoicePicker("", if (hour < 12) "AM" else "PM", listOf("AM", "PM"), REMINDER_AM_PM_TAG, Modifier.weight(1f)) { choice ->
                        hour = (hour % 12) + if (choice == "PM") 12 else 0
                    }
                }
                Text("Days", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        FilterChip(
                            selected = day in days,
                            onClick = { days = if (day in days) days - day else days + day },
                            label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.US)) },
                            modifier = Modifier.testTag(reminderDayTag(day)),
                        )
                    }
                }
                Text("Chores of", style = MaterialTheme.typography.labelLarge)
                if (forKid) {
                    Text("$forName's own chores", style = MaterialTheme.typography.bodyMedium)
                    Text(kidPhoneNote(forName), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    household.members.forEach { member ->
                        CheckRow(member.name, member.uid in people, reminderPersonTag(member.uid)) { checked ->
                            people = if (checked) people + member.uid else people - member.uid
                        }
                    }
                    CheckRow("Anyone (unassigned chores)", includesAnyone, REMINDER_ANYONE_TAG) { includesAnyone = it }
                }
                problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (reminder.id.isNotEmpty()) {
                    TextButton(onClick = onDelete, modifier = Modifier.testTag(DELETE_REMINDER_TAG)) {
                        Text("Delete reminder", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    problem = when {
                        days.isEmpty() -> "Pick at least one day."
                        !forKid && people.isEmpty() && !includesAnyone -> "Pick whose chores to remind about."
                        else -> null
                    }
                    if (problem == null) {
                        onSave(
                            reminder.copy(
                                time = LocalTime.of(hour, minute),
                                days = days,
                                people = if (forKid) setOf(reminder.forUid) else people,
                                includesAnyone = !forKid && includesAnyone,
                            ),
                        )
                    }
                },
                modifier = Modifier.testTag(SAVE_REMINDER_TAG),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}
