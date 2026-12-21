package com.thelaststudioonearth.sweephearts.ui.shopping

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thelaststudioonearth.sweephearts.data.model.ShoppingItem
import com.thelaststudioonearth.sweephearts.data.model.Store
import com.thelaststudioonearth.sweephearts.ui.settings.StoreDialog
import com.thelaststudioonearth.sweephearts.ui.theme.SweepHeartsTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingScreen(
    viewModel: ShoppingViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val items by viewModel.shoppingItems.collectAsStateWithLifecycle()
    val stores by viewModel.stores.collectAsStateWithLifecycle()

    var newItemName by remember { mutableStateOf("") }
    var selectedStoreId by remember { mutableStateOf("") }
    var selectedStoreName by remember { mutableStateOf("") }
    var storeDropdownExpanded by remember { mutableStateOf(false) }

    var itemToEdit by remember { mutableStateOf<ShoppingItem?>(null) }
    var storeToEdit by remember { mutableStateOf<Store?>(null) }
    var showCreateStoreDialog by remember { mutableStateOf(false) }

    // Map to keep track of collapsed store states (key: storeId or "unassigned", value: isCollapsed)
    val collapsedStores = remember { mutableStateMapOf<String, Boolean>() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Shopping List",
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
            // Top prominent input box section with Store selector
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = newItemName,
                            onValueChange = { newItemName = it },
                            placeholder = { Text("Add shopping item...") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (newItemName.isNotBlank()) {
                                        viewModel.addShoppingItem(
                                            name = newItemName,
                                            storeId = selectedStoreId,
                                            storeName = selectedStoreName
                                        )
                                        newItemName = ""
                                    }
                                }
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        Button(
                            onClick = {
                                if (newItemName.isNotBlank()) {
                                    viewModel.addShoppingItem(
                                        name = newItemName,
                                        storeId = selectedStoreId,
                                        storeName = selectedStoreName
                                    )
                                    newItemName = ""
                                }
                            },
                            enabled = newItemName.isNotBlank()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Item"
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add")
                        }
                    }

                    // Store selector row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box {
                            FilterChip(
                                selected = selectedStoreId.isNotBlank(),
                                onClick = { storeDropdownExpanded = true },
                                label = {
                                    Text(
                                        if (selectedStoreName.isNotBlank()) "Store: $selectedStoreName" else "Store: General / Any"
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Storefront,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null
                                    )
                                }
                            )

                            DropdownMenu(
                                expanded = storeDropdownExpanded,
                                onDismissRequest = { storeDropdownExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("General / Any Store") },
                                    onClick = {
                                        selectedStoreId = ""
                                        selectedStoreName = ""
                                        storeDropdownExpanded = false
                                    }
                                )
                                stores.forEach { store ->
                                    DropdownMenuItem(
                                        text = { Text(store.name) },
                                        onClick = {
                                            selectedStoreId = store.id
                                            selectedStoreName = store.name
                                            storeDropdownExpanded = false
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("+ Add New Store...") },
                                    onClick = {
                                        storeDropdownExpanded = false
                                        showCreateStoreDialog = true
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // List or empty state
            if (items.isEmpty() && stores.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storefront,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = "Your shopping list is empty.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Add stores in Settings or create items above!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            } else {
                val itemsByStoreId = remember(items) {
                    items.groupBy { it.storeId }
                }
                val validStoreIds = remember(stores) { stores.map { it.id }.toSet() }
                val unassignedItems = remember(items, validStoreIds) {
                    items.filter { it.storeId.isBlank() || !validStoreIds.contains(it.storeId) }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Defined Stores
                    items(stores, key = { it.id }) { store ->
                        val storeItems = itemsByStoreId[store.id] ?: emptyList()
                        val isCollapsed = collapsedStores[store.id] ?: false

                        StoreShoppingSection(
                            store = store,
                            items = storeItems,
                            isCollapsed = isCollapsed,
                            onToggleCollapse = {
                                collapsedStores[store.id] = !isCollapsed
                            },
                            onEditStore = { storeToEdit = store },
                            onDeleteStore = { viewModel.deleteStore(store.id) },
                            onToggleItemCompletion = { item -> viewModel.toggleItemCompletion(item) },
                            onEditItem = { item -> itemToEdit = item },
                            onDeleteItem = { item -> viewModel.deleteItem(item) }
                        )
                    }

                    // 2. Unassigned items section if any items don't match existing stores
                    if (unassignedItems.isNotEmpty()) {
                        item(key = "unassigned_section") {
                            val isCollapsed = collapsedStores["unassigned"] ?: false
                            StoreShoppingSection(
                                store = Store(id = "unassigned", name = "General / Unassigned"),
                                items = unassignedItems,
                                isCollapsed = isCollapsed,
                                isUnassignedSection = true,
                                onToggleCollapse = {
                                    collapsedStores["unassigned"] = !isCollapsed
                                },
                                onEditStore = {},
                                onDeleteStore = {},
                                onToggleItemCompletion = { item -> viewModel.toggleItemCompletion(item) },
                                onEditItem = { item -> itemToEdit = item },
                                onDeleteItem = { item -> viewModel.deleteItem(item) }
                            )
                        }
                    }
                }
            }
        }

        // Edit Item Dialog (rename item and change store)
        itemToEdit?.let { item ->
            EditShoppingItemDialog(
                item = item,
                stores = stores,
                onDismiss = { itemToEdit = null },
                onConfirm = { newName, newStoreId, newStoreName ->
                    viewModel.updateItem(
                        item.copy(
                            name = newName,
                            storeId = newStoreId,
                            storeName = newStoreName
                        )
                    )
                    itemToEdit = null
                }
            )
        }

        // Create Store Dialog
        if (showCreateStoreDialog) {
            StoreDialog(
                title = "Make Store",
                initialName = "",
                onDismiss = { showCreateStoreDialog = false },
                onConfirm = { name ->
                    viewModel.addStore(name)
                    showCreateStoreDialog = false
                }
            )
        }

        // Edit Store Dialog
        storeToEdit?.let { store ->
            StoreDialog(
                title = "Edit Store Name",
                initialName = store.name,
                onDismiss = { storeToEdit = null },
                onConfirm = { newName ->
                    viewModel.updateStore(store.copy(name = newName))
                    storeToEdit = null
                }
            )
        }
    }
}

@Composable
fun StoreShoppingSection(
    store: Store,
    items: List<ShoppingItem>,
    isCollapsed: Boolean,
    isUnassignedSection: Boolean = false,
    onToggleCollapse: () -> Unit,
    onEditStore: () -> Unit,
    onDeleteStore: () -> Unit,
    onToggleItemCompletion: (ShoppingItem) -> Unit,
    onEditItem: (ShoppingItem) -> Unit,
    onDeleteItem: (ShoppingItem) -> Unit
) {
    var showStoreMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Store Header Row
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
                    imageVector = if (isUnassignedSection) Icons.Default.FolderOpen else Icons.Rounded.Storefront,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = store.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )

                // Item count pill
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "${items.size} item${if (items.size != 1) "s" else ""}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (!isUnassignedSection) {
                    Box {
                        IconButton(onClick = { showStoreMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Store options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DropdownMenu(
                            expanded = showStoreMenu,
                            onDismissRequest = { showStoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit Store Name") },
                                onClick = {
                                    showStoreMenu = false
                                    onEditStore()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Edit, contentDescription = null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Store") },
                                onClick = {
                                    showStoreMenu = false
                                    onDeleteStore()
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                }
                            )
                        }
                    }
                }
            }

            // Items List
            AnimatedVisibility(visible = !isCollapsed) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (items.isEmpty()) {
                        Text(
                            text = "No items for this store yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    } else {
                        items.forEach { item ->
                            ShoppingItemRow(
                                item = item,
                                onToggleCompletion = { onToggleItemCompletion(item) },
                                onRenameClick = { onEditItem(item) },
                                onDelete = { onDeleteItem(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShoppingItemRow(
    item: ShoppingItem,
    onToggleCompletion: () -> Unit,
    onRenameClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isCompleted)
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            else
                MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.isCompleted,
                onCheckedChange = { onToggleCompletion() }
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else null,
                    color = if (item.isCompleted)
                        MaterialTheme.colorScheme.onSurfaceVariant
                    else
                        MaterialTheme.colorScheme.onSurface
                )

                if (item.storeName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.storeName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            IconButton(onClick = onRenameClick) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit Item",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete Item",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun EditShoppingItemDialog(
    item: ShoppingItem,
    stores: List<Store>,
    onDismiss: () -> Unit,
    onConfirm: (name: String, storeId: String, storeName: String) -> Unit
) {
    var name by remember { mutableStateOf(item.name) }
    var storeId by remember { mutableStateOf(item.storeId) }
    var storeName by remember { mutableStateOf(item.storeName) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Shopping Item") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = if (storeName.isNotBlank()) storeName else "General / Unassigned",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Store / Category") },
                        trailingIcon = {
                            IconButton(onClick = { dropdownExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("General / Unassigned") },
                            onClick = {
                                storeId = ""
                                storeName = ""
                                dropdownExpanded = false
                            }
                        )
                        stores.forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s.name) },
                                onClick = {
                                    storeId = s.id
                                    storeName = s.name
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name.trim(), storeId, storeName)
                    }
                },
                enabled = name.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Preview(name = "Shopping Screen Preview", showBackground = true)
@Composable
fun ShoppingScreenPreview() {
    SweepHeartsTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(16.dp)) {
                ShoppingItemRow(
                    item = ShoppingItem(id = "1", name = "Fresh Milk", storeName = "Costco", isCompleted = false),
                    onToggleCompletion = {},
                    onRenameClick = {},
                    onDelete = {}
                )
                Spacer(modifier = Modifier.height(8.dp))
                ShoppingItemRow(
                    item = ShoppingItem(id = "2", name = "Organic Avocados", storeName = "Trader Joe's", isCompleted = true),
                    onToggleCompletion = {},
                    onRenameClick = {},
                    onDelete = {}
                )
            }
        }
    }
}
