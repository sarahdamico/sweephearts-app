package com.thelaststudioonearth.sweephearts.ui.chore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Task
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.model.Chore
import com.thelaststudioonearth.sweephearts.data.model.FrequencyType
import com.thelaststudioonearth.sweephearts.data.model.Room
import com.thelaststudioonearth.sweephearts.ui.LocalAppClock
import com.thelaststudioonearth.sweephearts.ui.theme.SweepHeartsTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoreMakerScreen(
    viewModel: ChoreViewModel = viewModel()
) {
    val chores by viewModel.makerChores.collectAsStateWithLifecycle()
    val rooms by viewModel.rooms.collectAsStateWithLifecycle()

    var showCreateChoreDialog by remember { mutableStateOf(false) }
    var showCreateRoomDialog by remember { mutableStateOf(false) }
    var choreToEdit by remember { mutableStateOf<Chore?>(null) }
    var roomToEdit by remember { mutableStateOf<Room?>(null) }

    // Map to keep track of collapsed room states (key: roomId or "unassigned", value: isCollapsed)
    val collapsedRooms = remember { mutableStateMapOf<String, Boolean>() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Chore Maker",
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
            // Top action button section
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    // Create New Chore Button
                    Button(
                        onClick = { showCreateChoreDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Task, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Create New Chore",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            // Section Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Chores by Room",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${chores.size} Total Chores",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // List of chores grouped by room
            if (chores.isEmpty() && rooms.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MeetingRoom,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = "No rooms or chores added yet.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Start by adding rooms in Settings and creating chores above!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            } else {
                val choresByRoomId = remember(chores) {
                    chores.groupBy { it.roomId }
                }
                val validRoomIds = remember(rooms) { rooms.map { it.id }.toSet() }
                val unassignedChores = remember(chores, validRoomIds) {
                    chores.filter { it.roomId.isBlank() || !validRoomIds.contains(it.roomId) }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Defined rooms
                    items(rooms, key = { it.id }) { room ->
                        val roomChores = choresByRoomId[room.id] ?: emptyList()
                        val isCollapsed = collapsedRooms[room.id] ?: false

                        RoomChoreSection(
                            room = room,
                            chores = roomChores,
                            isCollapsed = isCollapsed,
                            onToggleCollapse = {
                                collapsedRooms[room.id] = !isCollapsed
                            },
                            onEditRoom = { roomToEdit = room },
                            onDeleteRoom = { viewModel.deleteRoom(room.id) },
                            onEditChore = { chore -> choreToEdit = chore },
                            onDeleteChore = { chore -> viewModel.deleteChore(chore) }
                        )
                    }

                    // 2. Unassigned chores section if any chores don't match existing rooms
                    if (unassignedChores.isNotEmpty()) {
                        item(key = "unassigned_section") {
                            val isCollapsed = collapsedRooms["unassigned"] ?: false
                            RoomChoreSection(
                                room = Room(id = "unassigned", name = "General / Unassigned"),
                                chores = unassignedChores,
                                isCollapsed = isCollapsed,
                                isUnassignedSection = true,
                                onToggleCollapse = {
                                    collapsedRooms["unassigned"] = !isCollapsed
                                },
                                onEditRoom = {},
                                onDeleteRoom = {},
                                onEditChore = { chore -> choreToEdit = chore },
                                onDeleteChore = { chore -> viewModel.deleteChore(chore) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialog: Create Room
    if (showCreateRoomDialog) {
        RoomDialog(
            title = "Add Room",
            initialName = "",
            onDismiss = { showCreateRoomDialog = false },
            onConfirm = { name ->
                viewModel.addRoom(name)
                showCreateRoomDialog = false
            }
        )
    }

    // Dialog: Edit Room
    if (roomToEdit != null) {
        RoomDialog(
            title = "Edit Room",
            initialName = roomToEdit!!.name,
            onDismiss = { roomToEdit = null },
            onConfirm = { newName ->
                viewModel.updateRoom(roomToEdit!!.copy(name = newName))
                roomToEdit = null
            }
        )
    }

    // Dialog: Create Chore
    if (showCreateChoreDialog) {
        ChoreDialog(
            title = "Create New Chore",
            rooms = rooms,
            initialChore = null,
            onDismiss = { showCreateChoreDialog = false },
            onConfirm = { title, roomId, roomName, freqType, freqDetails, assignedTo, dueDate ->
                viewModel.addChore(
                    title = title,
                    roomId = roomId,
                    roomName = roomName,
                    frequencyType = freqType,
                    frequencyDetails = freqDetails,
                    assignedTo = assignedTo,
                    dueDate = dueDate
                )
                showCreateChoreDialog = false
            }
        )
    }

    // Dialog: Edit Chore
    if (choreToEdit != null) {
        ChoreDialog(
            title = "Edit Chore",
            rooms = rooms,
            initialChore = choreToEdit,
            onDismiss = { choreToEdit = null },
            onConfirm = { title, roomId, roomName, freqType, freqDetails, assignedTo, dueDate ->
                viewModel.updateChore(
                    choreToEdit!!.copy(
                        title = title,
                        roomId = roomId,
                        roomName = roomName,
                        frequencyType = freqType,
                        frequencyDetails = freqDetails,
                        assignedTo = assignedTo,
                        dueDate = dueDate
                    )
                )
                choreToEdit = null
            }
        )
    }
}

@Composable
fun RoomChoreSection(
    room: Room,
    chores: List<Chore>,
    isCollapsed: Boolean,
    isUnassignedSection: Boolean = false,
    onToggleCollapse: () -> Unit,
    onEditRoom: () -> Unit,
    onDeleteRoom: () -> Unit,
    onEditChore: (Chore) -> Unit,
    onDeleteChore: (Chore) -> Unit
) {
    var showRoomMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Room Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleCollapse() }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isCollapsed) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isCollapsed) "Expand" else "Collapse",
                    tint = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.width(8.dp))

                Icon(
                    imageVector = if (isUnassignedSection) Icons.Default.FolderOpen else Icons.Default.MeetingRoom,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = room.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )

                // Chore count pill
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "${chores.size} chore${if (chores.size != 1) "s" else ""}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (!isUnassignedSection) {
                    Box {
                        IconButton(onClick = { showRoomMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Room options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DropdownMenu(
                            expanded = showRoomMenu,
                            onDismissRequest = { showRoomMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit Room Name") },
                                onClick = {
                                    showRoomMenu = false
                                    onEditRoom()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Edit, contentDescription = null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Room") },
                                onClick = {
                                    showRoomMenu = false
                                    onDeleteRoom()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                }
                            )
                        }
                    }
                }
            }

            // Collapsible chores list
            AnimatedVisibility(visible = !isCollapsed) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.padding(bottom = 4.dp))

                    if (chores.isEmpty()) {
                        Text(
                            text = "No chores in this room yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        chores.forEach { chore ->
                            ChoreMakerItemRow(
                                chore = chore,
                                onEditChore = { onEditChore(chore) },
                                onDeleteChore = { onDeleteChore(chore) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChoreMakerItemRow(
    chore: Chore,
    onEditChore: () -> Unit,
    onDeleteChore: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chore.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Frequency Chip
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        val freqLabel = if (chore.frequencyDetails.isNotBlank()) {
                            "${chore.frequencyType}: ${chore.frequencyDetails}"
                        } else {
                            chore.frequencyType
                        }
                        Text(
                            text = freqLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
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
                }
            }

            IconButton(onClick = onEditChore, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit Chore",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            IconButton(onClick = onDeleteChore, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete Chore",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoreDialog(
    title: String,
    rooms: List<Room>,
    initialChore: Chore?,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        roomId: String,
        roomName: String,
        frequencyType: String,
        frequencyDetails: String,
        assignedTo: String,
        dueDate: String
    ) -> Unit
) {
    val today = LocalDate.now(LocalAppClock.current)
    var choreTitle by remember { mutableStateOf(initialChore?.title ?: "") }
    var selectedRoomId by remember { mutableStateOf(initialChore?.roomId ?: "") }
    var selectedRoomName by remember { mutableStateOf(initialChore?.roomName ?: "") }

    var selectedFreqType by remember {
        mutableStateOf(
            FrequencyType.fromDisplayName(initialChore?.frequencyType ?: FrequencyType.ONE_TIME.displayName)
        )
    }

    var everyXDaysValue by remember {
        mutableStateOf(
            if (initialChore?.frequencyType == FrequencyType.EVERY_X_DAYS.displayName)
                initialChore.frequencyDetails.filter { it.isDigit() }
            else "1"
        )
    }

    val daysOfWeekOptions = remember { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") }
    val selectedDaysOfWeek = remember {
        mutableStateListOf<String>().apply {
            if (initialChore?.frequencyType == FrequencyType.DAYS_OF_WEEK.displayName && initialChore.frequencyDetails.isNotBlank()) {
                addAll(initialChore.frequencyDetails.split(", "))
            }
        }
    }

    var dayOfMonthValue by remember {
        mutableStateOf(
            if (initialChore?.frequencyType == FrequencyType.DAY_OF_MONTH.displayName)
                initialChore.frequencyDetails.filter { it.isDigit() }
            else "1"
        )
    }

    var specificDateValue by remember {
        mutableStateOf(
            if (initialChore?.frequencyType == FrequencyType.SPECIFIC_DATE.displayName)
                initialChore.frequencyDetails
            else initialChore?.dueDate ?: today.format(DateTimeFormatter.ISO_LOCAL_DATE)
        )
    }

    var assignedTo by remember { mutableStateOf(initialChore?.assignedTo ?: "") }

    var roomDropdownExpanded by remember { mutableStateOf(false) }
    var freqDropdownExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Chore Title Input
                OutlinedTextField(
                    value = choreTitle,
                    onValueChange = { choreTitle = it },
                    label = { Text("Chore Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Room Picker Dropdown
                ExposedDropdownMenuBox(
                    expanded = roomDropdownExpanded,
                    onExpandedChange = { roomDropdownExpanded = it },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = if (selectedRoomName.isNotBlank()) selectedRoomName else "Select Room (Optional)",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Room") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roomDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                            .fillMaxWidth()
                    )

                    ExposedDropdownMenu(
                        expanded = roomDropdownExpanded,
                        onDismissRequest = { roomDropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("No Room / Unassigned") },
                            onClick = {
                                selectedRoomId = ""
                                selectedRoomName = ""
                                roomDropdownExpanded = false
                            }
                        )
                        rooms.forEach { room ->
                            DropdownMenuItem(
                                text = { Text(room.name) },
                                onClick = {
                                    selectedRoomId = room.id
                                    selectedRoomName = room.name
                                    roomDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                // Frequency Type Picker Dropdown
                ExposedDropdownMenuBox(
                    expanded = freqDropdownExpanded,
                    onExpandedChange = { freqDropdownExpanded = it },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedFreqType.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Frequency Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = freqDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                            .fillMaxWidth()
                    )

                    ExposedDropdownMenu(
                        expanded = freqDropdownExpanded,
                        onDismissRequest = { freqDropdownExpanded = false }
                    ) {
                        FrequencyType.entries.forEach { freq ->
                            DropdownMenuItem(
                                text = { Text(freq.displayName) },
                                onClick = {
                                    selectedFreqType = freq
                                    freqDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                // Frequency Details specific fields
                when (selectedFreqType) {
                    FrequencyType.ONE_TIME -> {
                        Text(
                            text = "This chore will be scheduled as a one-off task.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FrequencyType.EVERY_X_DAYS -> {
                        OutlinedTextField(
                            value = everyXDaysValue,
                            onValueChange = { everyXDaysValue = it.filter { char -> char.isDigit() } },
                            label = { Text("Repeat Every (Number of Days)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    FrequencyType.DAYS_OF_WEEK -> {
                        Column {
                            Text(
                                text = "Select Day(s) of the Week:",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                daysOfWeekOptions.forEach { day ->
                                    val isSelected = selectedDaysOfWeek.contains(day)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            if (isSelected) selectedDaysOfWeek.remove(day)
                                            else selectedDaysOfWeek.add(day)
                                        },
                                        label = {
                                            Text(
                                                text = day,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier.padding(horizontal = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    FrequencyType.DAY_OF_MONTH -> {
                        OutlinedTextField(
                            value = dayOfMonthValue,
                            onValueChange = { dayOfMonthValue = it.filter { char -> char.isDigit() } },
                            label = { Text("Day of Month (1 - 31)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    FrequencyType.SPECIFIC_DATE -> {
                        OutlinedTextField(
                            value = specificDateValue,
                            onValueChange = { specificDateValue = it },
                            label = { Text("Specific Date (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Assigned To input
                OutlinedTextField(
                    value = assignedTo,
                    onValueChange = { assignedTo = it },
                    label = { Text("Assigned Person (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (choreTitle.isNotBlank()) {
                        val freqDetails = when (selectedFreqType) {
                            FrequencyType.ONE_TIME -> ""
                            FrequencyType.EVERY_X_DAYS -> if (everyXDaysValue.isBlank()) "1 day" else "$everyXDaysValue days"
                            FrequencyType.DAYS_OF_WEEK -> selectedDaysOfWeek.joinToString(", ")
                            FrequencyType.DAY_OF_MONTH -> if (dayOfMonthValue.isBlank()) "1st" else "${dayOfMonthValue}th of month"
                            FrequencyType.SPECIFIC_DATE -> specificDateValue
                        }

                        val calculatedDueDate = calculateNextDueDate(
                            selectedFreqType,
                            freqDetails,
                            specificDateValue,
                            today
                        )

                        onConfirm(
                            choreTitle.trim(),
                            selectedRoomId,
                            selectedRoomName,
                            selectedFreqType.displayName,
                            freqDetails,
                            assignedTo.trim(),
                            calculatedDueDate
                        )
                    }
                },
                enabled = choreTitle.isNotBlank()
            ) {
                Text(if (initialChore == null) "Create Chore" else "Save Changes")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun calculateNextDueDate(
    freqType: FrequencyType,
    freqDetails: String,
    specificDateValue: String,
    today: LocalDate
): String {
    return when (freqType) {
        FrequencyType.SPECIFIC_DATE -> {
            if (specificDateValue.isNotBlank()) specificDateValue.trim()
            else today.format(DateTimeFormatter.ISO_LOCAL_DATE)
        }

        FrequencyType.DAYS_OF_WEEK -> {
            val selectedDays = freqDetails.split(", ").mapNotNull { parseDayOfWeek(it) }.toSet()
            if (selectedDays.isEmpty()) {
                today.format(DateTimeFormatter.ISO_LOCAL_DATE)
            } else {
                var d = today
                var found: LocalDate? = null
                for (step in 0..7) {
                    if (selectedDays.contains(d.dayOfWeek)) {
                        found = d
                        break
                    }
                    d = d.plusDays(1)
                }
                (found ?: today).format(DateTimeFormatter.ISO_LOCAL_DATE)
            }
        }

        FrequencyType.DAY_OF_MONTH -> {
            val dayNum = freqDetails.filter { it.isDigit() }.toIntOrNull()
            if (dayNum != null && dayNum in 1..31) {
                val targetDate = try {
                    if (today.dayOfMonth <= dayNum) {
                        today.withDayOfMonth(dayNum)
                    } else {
                        today.plusMonths(1).withDayOfMonth(dayNum)
                    }
                } catch (_: Exception) {
                    today
                }
                targetDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
            } else {
                today.format(DateTimeFormatter.ISO_LOCAL_DATE)
            }
        }

        FrequencyType.EVERY_X_DAYS, FrequencyType.ONE_TIME -> {
            today.format(DateTimeFormatter.ISO_LOCAL_DATE)
        }
    }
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

@Composable
fun RoomDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String) -> Unit
) {
    var roomName by remember { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = roomName,
                    onValueChange = { roomName = it },
                    label = { Text("Room Name (e.g. Kitchen, Living Room)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (roomName.isNotBlank()) {
                        onConfirm(roomName.trim())
                    }
                },
                enabled = roomName.isNotBlank()
            ) {
                Text(if (initialName.isBlank()) "Add Room" else "Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Preview(name = "Chore Maker Screen Preview", showBackground = true)
@Composable
fun ChoreMakerScreenPreview() {
    SweepHeartsTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Button 1: Create New Chore
                Button(
                    onClick = { },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Task, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Create New Chore", style = MaterialTheme.typography.titleMedium)
                }

                Spacer(modifier = Modifier.height(16.dp))

                RoomChoreSection(
                    room = Room(id = "1", name = "Kitchen"),
                    chores = listOf(
                        Chore(id = "c1", title = "Wipe down counters", frequencyType = "Every X days", frequencyDetails = "3 days"),
                        Chore(id = "c2", title = "Empty trash", frequencyType = "Day(s) of the week", frequencyDetails = "Mon, Thu")
                    ),
                    isCollapsed = false,
                    onToggleCollapse = {},
                    onEditRoom = {},
                    onDeleteRoom = {},
                    onEditChore = {},
                    onDeleteChore = {}
                )
            }
        }
    }
}
