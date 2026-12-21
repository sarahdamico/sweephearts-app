package com.thelaststudioonearth.sweephearts.data.shopping

/** A store under `households/{id}/stores`. */
data class ShoppingStore(val id: String, val name: String)

/** An item under `households/{id}/shoppingItems`. */
data class ShoppingListItem(
    val id: String,
    val name: String,
    /** Null for Any store. */
    val storeId: String?,
    /** Sort key within the store's group, ascending. */
    val position: Double,
    /** Only true during a shopping trip. */
    val checked: Boolean,
)

/** Which items the store chips show: everything, or one store plus Any store. */
sealed interface StoreFilter {
    data object All : StoreFilter
    data class Store(val storeId: String) : StoreFilter
}

/** One store's group of items as the list shows it; [store] is null for Any store. */
data class StoreGroup(val store: ShoppingStore?, val items: List<ShoppingListItem>) {
    val title: String get() = store?.name ?: ANY_STORE

    companion object {
        const val ANY_STORE = "Any store"
    }
}

/** Gap between neighbouring positions when an item is added at an end of its group. */
private const val POSITION_STEP = 1024.0

/**
 * A position that sorts between [before] and [after], either of which may be null for the start or
 * end of the group. Only the moved item gets a new position, so a reorder writes one document.
 */
fun positionBetween(before: Double?, after: Double?): Double = when {
    before != null && after != null -> (before + after) / 2
    before != null -> before + POSITION_STEP
    after != null -> after - POSITION_STEP
    else -> POSITION_STEP
}

/** The position for a new item at the bottom of [storeId]'s group. */
fun positionAtEnd(items: List<ShoppingListItem>, storeId: String?): Double =
    positionBetween(items.filter { it.storeId == storeId }.maxOfOrNull { it.position }, null)

/** The unchecked item on [storeId]'s list with the same name, ignoring case and surrounding spaces. */
fun findDuplicate(items: List<ShoppingListItem>, name: String, storeId: String?): ShoppingListItem? {
    val wanted = name.trim().lowercase()
    return items.firstOrNull { !it.checked && it.storeId == storeId && it.name.trim().lowercase() == wanted }
}

/**
 * The groups [filter] shows: every store alphabetically then Any store for [StoreFilter.All], or one
 * store then Any store. Stores show even when empty; Any store only when it has items. Items keep
 * the household's order.
 */
fun groupItems(items: List<ShoppingListItem>, stores: List<ShoppingStore>, filter: StoreFilter): List<StoreGroup> {
    val storeIds = stores.map { it.id }.toSet()
    fun itemsOf(storeId: String?) = items
        // An item whose store was deleted elsewhere counts as Any store.
        .filter { if (storeId == null) it.storeId == null || it.storeId !in storeIds else it.storeId == storeId }
        .sortedBy { it.position }
    val shownStores = when (filter) {
        StoreFilter.All -> stores.sortedWith(compareBy<ShoppingStore> { it.name.lowercase() }.thenBy { it.name })
        is StoreFilter.Store -> stores.filter { it.id == filter.storeId }
    }
    val anyStore = itemsOf(null)
    return shownStores.map { StoreGroup(it, itemsOf(it.id)) } + listOfNotNull(anyStore.takeIf { it.isNotEmpty() }?.let { StoreGroup(null, it) })
}

/**
 * Where [item] lands when moved [steps] places within its group (negative is up): the new position
 * between its new neighbours, or null when it wouldn't move.
 */
fun positionAfterMove(group: List<ShoppingListItem>, item: ShoppingListItem, steps: Int): Double? {
    val from = group.indexOfFirst { it.id == item.id }
    if (from < 0) return null
    val to = (from + steps).coerceIn(0, group.lastIndex)
    if (to == from) return null
    val others = group.filter { it.id != item.id }
    return positionBetween(others.getOrNull(to - 1)?.position, others.getOrNull(to)?.position)
}
