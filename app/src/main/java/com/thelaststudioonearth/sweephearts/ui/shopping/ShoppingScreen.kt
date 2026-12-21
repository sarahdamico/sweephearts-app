package com.thelaststudioonearth.sweephearts.ui.shopping

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.data.household.ShoppingTrip
import com.thelaststudioonearth.sweephearts.data.shopping.ShoppingListItem
import com.thelaststudioonearth.sweephearts.data.shopping.ShoppingStore
import com.thelaststudioonearth.sweephearts.data.shopping.StoreFilter
import com.thelaststudioonearth.sweephearts.data.shopping.StoreGroup
import com.thelaststudioonearth.sweephearts.data.shopping.groupItems
import com.thelaststudioonearth.sweephearts.ui.ChoicePicker
import com.thelaststudioonearth.sweephearts.ui.LocalCanWrite
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer
import kotlin.math.roundToInt

const val ADD_ITEM_FIELD_TAG = "addItemField"
const val ADD_ITEM_STORE_PICKER_TAG = "addItemStorePicker"
const val ADD_ITEM_BUTTON_TAG = "addItemButton"
const val STORE_NAME_FIELD_TAG = "storeNameField"
const val ITEM_NAME_FIELD_TAG = "itemNameField"
const val ITEM_STORE_PICKER_TAG = "itemStorePicker"
const val START_SHOPPING_TAG = "startShopping"
const val FINISH_TRIP_TAG = "finishTrip"
const val CONFIRM_FINISH_TRIP_TAG = "confirmFinishTrip"
const val TAKE_OVER_TAG = "takeOverTrip"
const val CONFIRM_TAKE_OVER_TAG = "confirmTakeOver"
const val SHOPPER_BANNER_TAG = "shopperBanner"

fun shoppingItemTag(name: String) = "shoppingItem:$name"

fun dragHandleTag(name: String) = "dragHandle:$name"

fun itemCheckboxTag(name: String) = "itemCheckbox:$name"

fun editItemTag(name: String) = "editItem:$name"

fun storeGroupTag(title: String) = "storeGroup:$title"

fun storeMenuTag(title: String) = "storeMenu:$title"

@Composable
fun ShoppingScreen(viewer: HouseholdViewer, householdId: String, viewModel: ShoppingViewModel = viewModel()) {
    LaunchedEffect(householdId) { viewModel.show(householdId) }
    val items by viewModel.items.collectAsStateWithLifecycle()
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val trip by viewModel.trip.collectAsStateWithLifecycle()
    val canWrite = LocalCanWrite.current
    val me = HouseholdMember(viewer.uid, viewer.name)
    val iAmShopping = trip?.byUid == viewer.uid
    val someoneElseIsShopping = trip != null && !iAmShopping
    // While someone else shops, others can still add items, but nothing that would rearrange their list.
    val canManage = canWrite && !someoneElseIsShopping
    var confirmingFinish by remember { mutableStateOf(false) }
    var confirmingTakeOver by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf<StoreFilter>(StoreFilter.All) }
    var newItemName by rememberSaveable { mutableStateOf("") }
    var newItemStoreId by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<ShoppingListItem?>(null) }
    var addingStore by remember { mutableStateOf(false) }
    var renamingStore by remember { mutableStateOf<ShoppingStore?>(null) }
    var deletingStore by remember { mutableStateOf<ShoppingStore?>(null) }
    val sortedStores = stores.sortedWith(compareBy<ShoppingStore> { it.name.lowercase() }.thenBy { it.name })

    // A deleted store can't stay selected.
    LaunchedEffect(stores) {
        val selected = filter
        if (selected is StoreFilter.Store && stores.none { it.id == selected.storeId }) filter = StoreFilter.All
        if (newItemStoreId != null && stores.none { it.id == newItemStoreId }) newItemStoreId = null
    }
    val addItem = {
        if (viewModel.add(newItemName, newItemStoreId, viewer.uid)) newItemName = ""
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(selected = filter == StoreFilter.All, onClick = { filter = StoreFilter.All; newItemStoreId = null }, label = { Text("All") })
            sortedStores.forEach { store ->
                FilterChip(
                    selected = filter == StoreFilter.Store(store.id),
                    onClick = { filter = StoreFilter.Store(store.id); newItemStoreId = store.id },
                    label = { Text(store.name) },
                )
            }
            OutlinedButton(onClick = { viewModel.clearError(); addingStore = true }, enabled = canManage) { Text("New store") }
        }
        TripBar(
            trip = trip,
            iAmShopping = iAmShopping,
            checkedCount = items.orEmpty().count { it.checked },
            canWrite = canWrite,
            onStart = { viewModel.startTrip(me) },
            onFinish = { confirmingFinish = true },
            onTakeOver = { confirmingTakeOver = true },
        )
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = newItemName,
                onValueChange = { newItemName = it },
                label = { Text("Add an item") },
                singleLine = true,
                enabled = canWrite,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addItem() }),
                modifier = Modifier.weight(1f).testTag(ADD_ITEM_FIELD_TAG),
            )
            Button(onClick = addItem, enabled = canWrite, modifier = Modifier.testTag(ADD_ITEM_BUTTON_TAG)) { Text("Add") }
        }
        ChoicePicker(
            label = "Store",
            selected = sortedStores.find { it.id == newItemStoreId }?.name ?: StoreGroup.ANY_STORE,
            options = listOf(StoreGroup.ANY_STORE) + sortedStores.map { it.name },
            tag = ADD_ITEM_STORE_PICKER_TAG,
            enabled = canWrite,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
        ) { choice -> newItemStoreId = sortedStores.find { it.name == choice }?.id }
        ui.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp)) }

        val loaded = items
        if (loaded == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            val groups = groupItems(loaded, stores, filter)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                if (groups.isEmpty()) Text("The list is empty.", modifier = Modifier.padding(16.dp))
                groups.forEach { group ->
                    StoreHeader(
                        group = group,
                        canWrite = canManage,
                        onRename = { renamingStore = group.store },
                        onDelete = { deletingStore = group.store },
                    )
                    if (group.items.isEmpty()) {
                        Text("Nothing for this store.", modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                    }
                    group.items.forEach { item ->
                        ItemRow(
                            item = item,
                            isHighlighted = item.id == ui.highlightedItemId,
                            canWrite = canManage,
                            showCheckbox = iAmShopping,
                            canCheck = canWrite,
                            onToggle = { viewModel.toggleChecked(item) },
                            onEdit = { viewModel.clearError(); editing = item },
                            onMoved = { steps -> viewModel.reorder(item, group.items, steps) },
                        )
                    }
                }
            }
        }
    }

    if (confirmingFinish) {
        val count = items.orEmpty().count { it.checked }
        AlertDialog(
            onDismissRequest = { confirmingFinish = false },
            title = { Text("Remove $count checked ${if (count == 1) "item" else "items"}?") },
            text = { Text("Checked items come off the list and the trip ends.") },
            confirmButton = {
                TextButton(onClick = { confirmingFinish = false; viewModel.finishTrip() }, modifier = Modifier.testTag(CONFIRM_FINISH_TRIP_TAG)) {
                    Text("Remove")
                }
            },
            dismissButton = { TextButton(onClick = { confirmingFinish = false }) { Text("Cancel") } },
        )
    }
    if (confirmingTakeOver) {
        val shopper = trip?.byName.orEmpty()
        AlertDialog(
            onDismissRequest = { confirmingTakeOver = false },
            title = { Text("Take over the trip?") },
            text = { Text("$shopper is shopping. Take over $shopper's trip?") },
            confirmButton = {
                TextButton(onClick = { confirmingTakeOver = false; viewModel.takeOverTrip(me) }, modifier = Modifier.testTag(CONFIRM_TAKE_OVER_TAG)) {
                    Text("Take over")
                }
            },
            dismissButton = { TextButton(onClick = { confirmingTakeOver = false }) { Text("Cancel") } },
        )
    }
    editing?.let { item ->
        ItemDialog(
            item = item,
            stores = sortedStores,
            onSave = { name, storeId ->
                if (name.trim() != item.name) viewModel.rename(item, name)
                viewModel.moveToStore(item, storeId)
                editing = null
            },
            onDelete = { viewModel.delete(item); editing = null },
            onDismiss = { editing = null },
        )
    }
    if (addingStore) {
        StoreNameDialog("New store", "", ui.errorMessage, onSave = { viewModel.addStore(it) { addingStore = false } }, onDismiss = { addingStore = false })
    }
    renamingStore?.let { store ->
        StoreNameDialog("Rename store", store.name, ui.errorMessage, onSave = { viewModel.renameStore(store, it) { renamingStore = null } }, onDismiss = { renamingStore = null })
    }
    deletingStore?.let { store ->
        AlertDialog(
            onDismissRequest = { deletingStore = null },
            title = { Text("Delete ${store.name}?") },
            text = { Text("Its items move to Any store.") },
            confirmButton = { TextButton(onClick = { deletingStore = null; viewModel.deleteStore(store) }) { Text("Delete store") } },
            dismissButton = { TextButton(onClick = { deletingStore = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TripBar(
    trip: ShoppingTrip?,
    iAmShopping: Boolean,
    checkedCount: Int,
    canWrite: Boolean,
    onStart: () -> Unit,
    onFinish: () -> Unit,
    onTakeOver: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        when {
            trip == null -> Button(onClick = onStart, enabled = canWrite, modifier = Modifier.fillMaxWidth().testTag(START_SHOPPING_TAG)) {
                Text("Start shopping")
            }
            iAmShopping -> Button(onClick = onFinish, enabled = canWrite, modifier = Modifier.fillMaxWidth().testTag(FINISH_TRIP_TAG)) {
                Text("Finish shopping trip ($checkedCount checked)")
            }
            else -> Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().testTag(SHOPPER_BANNER_TAG),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp)) {
                    Text("${trip.byName} is shopping", modifier = Modifier.weight(1f))
                    TextButton(onClick = onTakeOver, enabled = canWrite, modifier = Modifier.testTag(TAKE_OVER_TAG)) { Text("Take over") }
                }
            }
        }
    }
}

@Composable
private fun StoreHeader(group: StoreGroup, canWrite: Boolean, onRename: () -> Unit, onDelete: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    HorizontalDivider()
    Row(Modifier.fillMaxWidth().padding(start = 16.dp).testTag(storeGroupTag(group.title)), verticalAlignment = Alignment.CenterVertically) {
        Text(group.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
        if (group.store != null) {
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = canWrite, modifier = Modifier.testTag(storeMenuTag(group.title))) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Store options")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; onRename() })
                    DropdownMenuItem(text = { Text("Delete") }, onClick = { menuOpen = false; onDelete() })
                }
            }
        }
    }
}

/**
 * One item. Dragging its handle moves it within its group: the row follows the finger, and on release
 * it moves one place per row height travelled.
 */
@Composable
private fun ItemRow(
    item: ShoppingListItem,
    isHighlighted: Boolean,
    canWrite: Boolean,
    showCheckbox: Boolean,
    canCheck: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onMoved: (steps: Int) -> Unit,
) {
    var rowHeight by remember { mutableIntStateOf(0) }
    var dragOffset by remember(item.id, item.position) { mutableFloatStateOf(0f) }
    val background = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    Row(
        Modifier
            .fillMaxWidth()
            .onSizeChanged { rowHeight = it.height }
            .zIndex(if (dragOffset != 0f) 1f else 0f)
            .graphicsLayer { translationY = dragOffset }
            .background(background)
            .semantics { selected = isHighlighted }
            .testTag(shoppingItemTag(item.name)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(48.dp)
                .testTag(dragHandleTag(item.name))
                .pointerInput(canWrite, item.id) {
                    if (!canWrite) return@pointerInput
                    detectDragGestures(
                        onDragEnd = {
                            val steps = if (rowHeight > 0) (dragOffset / rowHeight).roundToInt() else 0
                            dragOffset = 0f
                            if (steps != 0) onMoved(steps)
                        },
                        onDragCancel = { dragOffset = 0f },
                    ) { change, amount ->
                        change.consume()
                        dragOffset += amount.y
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.DragHandle, contentDescription = "Drag to reorder", modifier = Modifier.padding(vertical = 12.dp))
        }
        if (showCheckbox) {
            Checkbox(checked = item.checked, onCheckedChange = { onToggle() }, enabled = canCheck, modifier = Modifier.testTag(itemCheckboxTag(item.name)))
        }
        // Checked items stay where they are, crossed out, so the list doesn't jump around mid-trip.
        Text(
            item.name,
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (item.checked) TextDecoration.LineThrough else null,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onEdit, enabled = canWrite, modifier = Modifier.testTag(editItemTag(item.name))) {
            Icon(Icons.Default.Edit, contentDescription = "Edit ${item.name}")
        }
    }
}

@Composable
private fun ItemDialog(
    item: ShoppingListItem,
    stores: List<ShoppingStore>,
    onSave: (name: String, storeId: String?) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(item.name) }
    var storeId by remember { mutableStateOf(item.storeId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag(ITEM_NAME_FIELD_TAG),
                )
                ChoicePicker(
                    label = "Store",
                    selected = stores.find { it.id == storeId }?.name ?: StoreGroup.ANY_STORE,
                    options = listOf(StoreGroup.ANY_STORE) + stores.map { it.name },
                    tag = ITEM_STORE_PICKER_TAG,
                ) { choice -> storeId = stores.find { it.name == choice }?.id }
                TextButton(onClick = onDelete) { Text("Delete item", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, storeId) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun StoreNameDialog(title: String, initialName: String, errorMessage: String?, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Store name") },
                singleLine = true,
                isError = errorMessage != null,
                supportingText = errorMessage?.let { message -> { Text(message) } },
                modifier = Modifier.fillMaxWidth().testTag(STORE_NAME_FIELD_TAG),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(name) }) { Text("Save store") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
