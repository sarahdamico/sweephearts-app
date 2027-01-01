package com.thelaststudioonearth.sweephearts.ui.shopping

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
import com.thelaststudioonearth.sweephearts.ui.design.FilterDropdown
import com.thelaststudioonearth.sweephearts.ui.design.MenuAction
import com.thelaststudioonearth.sweephearts.ui.design.SectionLabel
import com.thelaststudioonearth.sweephearts.ui.design.SweepCard
import com.thelaststudioonearth.sweephearts.ui.household.HouseholdViewer
import com.thelaststudioonearth.sweephearts.ui.theme.Tone
import kotlin.math.roundToInt

const val STORE_FILTER_TAG = "storeFilter"
const val ADD_STORE_TAG = "addStore"
const val ADD_ITEM_BUTTON_TAG = "addItemButton"
const val ADD_ITEM_FIELD_TAG = "addItemField"
const val ADD_ITEM_STORE_PICKER_TAG = "addItemStorePicker"
const val CONFIRM_ADD_ITEM_TAG = "confirmAddItem"
const val STORE_NAME_FIELD_TAG = "storeNameField"
const val ITEM_NAME_FIELD_TAG = "itemNameField"
const val ITEM_STORE_PICKER_TAG = "itemStorePicker"
const val START_SHOPPING_TAG = "startShopping"
const val SHOPPING_MODE_TAG = "shoppingMode"
const val TRIP_PROGRESS_TAG = "tripProgress"
const val FINISH_TRIP_TAG = "finishTrip"
const val CONFIRM_FINISH_TRIP_TAG = "confirmFinishTrip"
const val TRIP_COST_FIELD_TAG = "tripCostField"
const val TAKE_OVER_TAG = "takeOverTrip"
const val CONFIRM_TAKE_OVER_TAG = "confirmTakeOver"
const val SHOPPER_BANNER_TAG = "shopperBanner"
const val ALL_IN_CART_TAG = "allInCart"

// Room for the largest amount allowed, "10000.00".
private const val MAX_COST_LENGTH = 8

fun shoppingItemTag(name: String) = "shoppingItem:$name"

fun dragHandleTag(name: String) = "dragHandle:$name"

/** The big tap-to-check card for an item in shopping mode. */
fun itemCheckboxTag(name: String) = "itemCheckbox:$name"

fun editItemTag(name: String) = "editItem:$name"

fun storeGroupTag(title: String) = "storeGroup:$title"

fun storeMenuTag(title: String) = "storeMenu:$title"

/** "5 of 12 in the cart". */
fun cartProgress(checked: Int, total: Int) = "$checked of $total in the cart"

/**
 * The Shopping tab. While the viewer is the one shopping it is the full-screen shopping mode, which
 * the tabs make room for; otherwise it is the list, grouped by store.
 */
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
    var confirmingFinish by rememberSaveable { mutableStateOf(false) }
    var confirmingTakeOver by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf<StoreFilter>(StoreFilter.All) }
    var addingItem by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ShoppingListItem?>(null) }
    var addingStore by remember { mutableStateOf(false) }
    var renamingStore by remember { mutableStateOf<ShoppingStore?>(null) }
    var deletingStore by remember { mutableStateOf<ShoppingStore?>(null) }
    val sortedStores = stores.sortedWith(compareBy<ShoppingStore> { it.name.lowercase() }.thenBy { it.name })

    // A deleted store can't stay selected.
    LaunchedEffect(stores) {
        val selected = filter
        if (selected is StoreFilter.Store && stores.none { it.id == selected.storeId }) filter = StoreFilter.All
    }
    // Someone taking the trip over, or finishing it, leaves nothing here to confirm.
    LaunchedEffect(iAmShopping) { if (!iAmShopping) confirmingFinish = false }
    val openAddItem = { viewModel.clearError(); addingItem = true }

    if (iAmShopping) {
        ShoppingMode(
            items = items,
            stores = stores,
            canWrite = canWrite,
            onToggle = viewModel::toggleChecked,
            onAddItem = openAddItem,
            errorMessage = ui.errorMessage.takeUnless { addingItem || confirmingFinish },
            onFinish = {
                viewModel.clearError()
                when {
                    // Until the list loads, nobody can tell whether anything is checked.
                    items == null -> Unit
                    items.orEmpty().any { it.checked } -> confirmingFinish = true
                    // With nothing in the cart there's nothing to confirm or record: the trip is just cancelled.
                    canWrite -> viewModel.finishTrip(me, costText = "", onFinished = {})
                }
            },
        )
    } else {
        ShoppingList(
            items = items,
            stores = stores,
            sortedStores = sortedStores,
            filter = filter,
            highlightedItemId = ui.highlightedItemId,
            trip = trip,
            canWrite = canWrite,
            canManage = canManage,
            errorMessage = ui.errorMessage.takeUnless { addingItem || addingStore || renamingStore != null },
            onFilter = { filter = it },
            onAddStore = { viewModel.clearError(); addingStore = true },
            onAddItem = openAddItem,
            onStart = { viewModel.startTrip(me) },
            onTakeOver = { confirmingTakeOver = true },
            onEdit = { viewModel.clearError(); editing = it },
            onMoved = { item, groupItems, steps -> viewModel.reorder(item, groupItems, steps) },
            onRenameStore = { renamingStore = it },
            onDeleteStore = { deletingStore = it },
        )
    }

    if (addingItem) {
        AddItemDialog(
            stores = sortedStores,
            initialStoreId = (filter as? StoreFilter.Store)?.storeId,
            errorMessage = ui.errorMessage,
            onAdd = { name, storeId -> if (viewModel.add(name, storeId, viewer.uid)) addingItem = false },
            onDismiss = { addingItem = false },
        )
    }
    if (confirmingFinish && iAmShopping) {
        FinishTripDialog(
            checkedCount = items.orEmpty().count { it.checked },
            errorMessage = ui.errorMessage,
            canFinish = canWrite && !ui.isFinishingTrip,
            onFinish = { cost -> viewModel.finishTrip(me, cost) { confirmingFinish = false } },
            onDismiss = { confirmingFinish = false },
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
private fun ShoppingList(
    items: List<ShoppingListItem>?,
    stores: List<ShoppingStore>,
    sortedStores: List<ShoppingStore>,
    filter: StoreFilter,
    highlightedItemId: String?,
    trip: ShoppingTrip?,
    canWrite: Boolean,
    canManage: Boolean,
    errorMessage: String?,
    onFilter: (StoreFilter) -> Unit,
    onAddStore: () -> Unit,
    onAddItem: () -> Unit,
    onStart: () -> Unit,
    onTakeOver: () -> Unit,
    onEdit: (ShoppingListItem) -> Unit,
    onMoved: (item: ShoppingListItem, groupItems: List<ShoppingListItem>, steps: Int) -> Unit,
    onRenameStore: (ShoppingStore) -> Unit,
    onDeleteStore: (ShoppingStore) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterDropdown(
                selected = filter,
                options = listOf<StoreFilter>(StoreFilter.All) + sortedStores.map { StoreFilter.Store(it.id) },
                label = { option ->
                    when (option) {
                        StoreFilter.All -> ALL_STORES
                        is StoreFilter.Store -> sortedStores.find { it.id == option.storeId }?.name.orEmpty()
                    }
                },
                icon = Icons.Rounded.Storefront,
                onSelect = onFilter,
                actions = listOf(MenuAction("Add store", Icons.Rounded.AddBusiness, enabled = canManage, tag = ADD_STORE_TAG, onClick = onAddStore)),
                modifier = Modifier.testTag(STORE_FILTER_TAG),
            )
            Spacer(Modifier.weight(1f))
            FilledTonalButton(onClick = onAddItem, enabled = canWrite, modifier = Modifier.testTag(ADD_ITEM_BUTTON_TAG)) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add item")
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            if (trip == null) {
                Button(onClick = onStart, enabled = canWrite, modifier = Modifier.fillMaxWidth().height(52.dp).testTag(START_SHOPPING_TAG)) {
                    Icon(Icons.Rounded.ShoppingCart, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Start shopping", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().testTag(SHOPPER_BANNER_TAG),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp)) {
                        Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${trip.byName} is shopping", modifier = Modifier.weight(1f))
                        TextButton(onClick = onTakeOver, enabled = canWrite, modifier = Modifier.testTag(TAKE_OVER_TAG)) { Text("Take over") }
                    }
                }
            }
        }
        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp)) }

        if (items == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        val groups = groupItems(items, stores, filter)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (groups.isEmpty()) {
                Text(
                    "The list is empty. Add what you need with Add item.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
            groups.forEach { group ->
                StoreHeader(
                    group = group,
                    canWrite = canManage,
                    onRename = { group.store?.let(onRenameStore) },
                    onDelete = { group.store?.let(onDeleteStore) },
                )
                if (group.items.isEmpty()) {
                    Text("Nothing for this store.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp))
                }
                group.items.forEach { item ->
                    ItemCard(
                        item = item,
                        isHighlighted = item.id == highlightedItemId,
                        canWrite = canManage,
                        onEdit = { onEdit(item) },
                        onMoved = { steps -> onMoved(item, group.items, steps) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StoreHeader(group: StoreGroup, canWrite: Boolean, onRename: () -> Unit, onDelete: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).testTag(storeGroupTag(group.title)), verticalAlignment = Alignment.CenterVertically) {
        SectionLabel(group.title, Modifier.weight(1f))
        if (group.store != null) {
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = canWrite, modifier = Modifier.testTag(storeMenuTag(group.title))) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Store options")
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
 * One item as a card. Dragging its handle moves it within its group: the card follows the finger, and
 * on release it moves one place per card height travelled.
 */
@Composable
private fun ItemCard(
    item: ShoppingListItem,
    isHighlighted: Boolean,
    canWrite: Boolean,
    onEdit: () -> Unit,
    onMoved: (steps: Int) -> Unit,
) {
    var cardHeight by remember { mutableIntStateOf(0) }
    var dragOffset by remember(item.id, item.position) { mutableFloatStateOf(0f) }
    val highlight = if (isHighlighted) Modifier.border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), MaterialTheme.shapes.medium) else Modifier
    SweepCard(
        Modifier
            .onSizeChanged { cardHeight = it.height }
            .zIndex(if (dragOffset != 0f) 1f else 0f)
            .graphicsLayer { translationY = dragOffset }
            .then(highlight)
            .semantics { selected = isHighlighted }
            .testTag(shoppingItemTag(item.name)),
        contentPadding = PaddingValues(0.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(48.dp)
                    .testTag(dragHandleTag(item.name))
                    .pointerInput(canWrite, item.id) {
                        if (!canWrite) return@pointerInput
                        detectDragGestures(
                            onDragEnd = {
                                val steps = if (cardHeight > 0) (dragOffset / cardHeight).roundToInt() else 0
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
                Icon(
                    Icons.Rounded.DragHandle,
                    contentDescription = "Drag to reorder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            }
            Text(item.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onEdit, enabled = canWrite, modifier = Modifier.testTag(editItemTag(item.name))) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${item.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * The full screen for whoever is shopping: progress at the top, every item by store as a big card to
 * tap into the cart, and the button that ends the trip. Back does the same as the button.
 */
@Composable
private fun ShoppingMode(
    items: List<ShoppingListItem>?,
    stores: List<ShoppingStore>,
    canWrite: Boolean,
    errorMessage: String?,
    onToggle: (ShoppingListItem) -> Unit,
    onAddItem: () -> Unit,
    onFinish: () -> Unit,
) {
    BackHandler(onBack = onFinish)
    val all = items.orEmpty()
    val checked = all.count { it.checked }
    Column(Modifier.fillMaxSize().testTag(SHOPPING_MODE_TAG)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ShoppingCart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}.testTag(TRIP_PROGRESS_TAG)) {
                Text("Happy shopping!", style = MaterialTheme.typography.titleLarge)
                Text(cartProgress(checked, all.size), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onAddItem, enabled = canWrite) { Icon(Icons.Rounded.Add, contentDescription = "Add item") }
        }
        LinearProgressIndicator(
            progress = { if (all.isEmpty()) 0f else checked.toFloat() / all.size },
            trackColor = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(8.dp).clip(CircleShape),
        )
        if (items == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            val groups = groupItems(all, stores, StoreFilter.All).filter { it.items.isNotEmpty() }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (all.isNotEmpty() && checked == all.size) {
                    item(key = "allInCart") { AllInCart() }
                }
                groups.forEach { group ->
                    item(key = "store:${group.title}") { SectionLabel(group.title, Modifier.padding(top = 8.dp)) }
                    // Checked items stay where they are, so the list doesn't jump around mid-trip.
                    items(group.items, key = { it.id }) { item -> CartCard(item, canWrite) { onToggle(item) } }
                }
            }
        }
        errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp)) }
        Button(
            onClick = onFinish,
            enabled = canWrite && items != null,
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp).testTag(FINISH_TRIP_TAG),
        ) { Text("Finish shopping trip", style = MaterialTheme.typography.titleMedium) }
    }
}

/** An item in shopping mode: tap anywhere on it to put it in the cart or take it back out. */
@Composable
private fun CartCard(item: ShoppingListItem, canWrite: Boolean, onToggle: () -> Unit) {
    SweepCard(
        Modifier
            .clip(MaterialTheme.shapes.medium)
            .toggleable(value = item.checked, enabled = canWrite, role = Role.Checkbox, onValueChange = { onToggle() })
            .testTag(itemCheckboxTag(item.name)),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val ring = if (item.checked) Tone.Green else MaterialTheme.colorScheme.outline
            Box(
                Modifier.size(32.dp).clip(CircleShape)
                    .background(if (item.checked) Tone.Green else Color.Transparent)
                    .border(2.dp, ring, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (item.checked) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(16.dp))
            Text(
                item.name,
                style = MaterialTheme.typography.titleLarge,
                textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun AllInCart() {
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp).testTag(ALL_IN_CART_TAG), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(8.dp))
        Text("Everything's in the cart!", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

/** Ending a trip: what it cost, which can be left blank. Stays open until the trip is saved. */
@Composable
private fun FinishTripDialog(
    checkedCount: Int,
    errorMessage: String?,
    canFinish: Boolean,
    onFinish: (cost: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var cost by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Finish shopping?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (checkedCount == 1) "1 checked item comes off the list." else "$checkedCount checked items come off the list.",
                )
                OutlinedTextField(
                    value = cost,
                    onValueChange = { cost = it.filter { char -> char.isDigit() || char == '.' }.take(MAX_COST_LENGTH) },
                    label = { Text("Total cost") },
                    prefix = { Text("$") },
                    singleLine = true,
                    isError = errorMessage != null,
                    supportingText = { Text(errorMessage ?: "Leave it blank if you don't know.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (canFinish) onFinish(cost) }),
                    modifier = Modifier.fillMaxWidth().testTag(TRIP_COST_FIELD_TAG),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onFinish(cost) }, enabled = canFinish, modifier = Modifier.testTag(CONFIRM_FINISH_TRIP_TAG)) { Text("Finish") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep shopping") } },
    )
}

/** Adding an item: its name and the store it's for, which starts as the store the list is filtered to. */
@Composable
private fun AddItemDialog(
    stores: List<ShoppingStore>,
    initialStoreId: String?,
    errorMessage: String?,
    onAdd: (name: String, storeId: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var storeId by remember { mutableStateOf(initialStoreId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item") },
                    placeholder = { Text("Milk") },
                    singleLine = true,
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { message -> { Text(message) } },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onAdd(name, storeId) }),
                    modifier = Modifier.fillMaxWidth().testTag(ADD_ITEM_FIELD_TAG),
                )
                ChoicePicker(
                    label = "Store",
                    selected = stores.find { it.id == storeId }?.name ?: StoreGroup.ANY_STORE,
                    options = listOf(StoreGroup.ANY_STORE) + stores.map { it.name },
                    tag = ADD_ITEM_STORE_PICKER_TAG,
                ) { choice -> storeId = stores.find { it.name == choice }?.id }
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(name, storeId) }, modifier = Modifier.testTag(CONFIRM_ADD_ITEM_TAG)) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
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
                placeholder = { Text("Costco") },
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

private const val ALL_STORES = "All stores"
