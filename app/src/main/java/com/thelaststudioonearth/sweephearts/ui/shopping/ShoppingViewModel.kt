package com.thelaststudioonearth.sweephearts.ui.shopping

import com.thelaststudioonearth.sweephearts.ui.PullRefresh
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.Money
import com.thelaststudioonearth.sweephearts.data.household.HouseholdMember
import com.thelaststudioonearth.sweephearts.data.household.HouseholdRepository
import com.thelaststudioonearth.sweephearts.data.household.ShoppingTrip
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.data.shopping.ShoppingListItem
import com.thelaststudioonearth.sweephearts.data.shopping.ShoppingRepository
import com.thelaststudioonearth.sweephearts.data.shopping.ShoppingStore
import com.thelaststudioonearth.sweephearts.data.shopping.TripCost
import com.thelaststudioonearth.sweephearts.data.shopping.TripInProgress
import com.thelaststudioonearth.sweephearts.data.shopping.boughtItems
import com.thelaststudioonearth.sweephearts.data.shopping.findDuplicate
import com.thelaststudioonearth.sweephearts.data.shopping.positionAfterMove
import com.thelaststudioonearth.sweephearts.data.shopping.positionAtEnd
import com.thelaststudioonearth.sweephearts.data.user.DisplayName
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShoppingUiState(val errorMessage: String? = null, val highlightedItemId: String? = null, val isFinishingTrip: Boolean = false)

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingViewModel(
    private val shopping: ShoppingRepository = ShoppingRepository(),
    private val households: HouseholdRepository = HouseholdRepository(),
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private val householdId = MutableStateFlow<String?>(null)

    private val pullRefresh = PullRefresh(viewModelScope, AppGraph.container.connection::retry)
    private val shownHousehold = pullRefresh.restartOnRefresh(householdId.filterNotNull())

    /** Whether a pull to refresh is still waiting for fresh data. */
    val isRefreshing: StateFlow<Boolean> = pullRefresh.isRefreshing

    fun refresh() = pullRefresh.refresh()

    /** The household's items, or null until they have loaded. */
    val items: StateFlow<List<ShoppingListItem>?> = shownHousehold
        .flatMapLatest { id -> pullRefresh.endsRefresh(shopping.items(id)) }
        .reportFailures("load the shopping list", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val stores: StateFlow<List<ShoppingStore>> = shownHousehold
        .flatMapLatest { id -> shopping.stores(id) }
        .reportFailures("load stores", emptyList(), dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** The trip in progress, or null when nobody is shopping. */
    val trip: StateFlow<ShoppingTrip?> = shownHousehold
        .flatMapLatest { id -> households.household(id) }
        .map { it?.shoppingTrip }
        .reportFailures("load the shopping trip", null, dataErrors)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val progress = MutableStateFlow(ShoppingUiState())
    val ui: StateFlow<ShoppingUiState> = progress.asStateFlow()

    private var highlightTimeout: Job? = null

    fun show(householdId: String) {
        this.householdId.value = householdId
    }

    fun clearError() = progress.update { it.copy(errorMessage = null) }

    /**
     * Adds [name] to the bottom of [storeId]'s list (null for Any store), unless it's already there
     * unchecked, in which case the existing item is highlighted instead. Returns false when nothing
     * was added or found, so the input box keeps its text.
     */
    fun add(name: String, storeId: String?, createdBy: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.length > MAX_ITEM_NAME_LENGTH) {
            progress.update { it.copy(errorMessage = "Use $MAX_ITEM_NAME_LENGTH characters or fewer.") }
            return false
        }
        val current = items.value.orEmpty()
        findDuplicate(current, trimmed, storeId)?.let { duplicate ->
            highlight(duplicate.id)
            return true
        }
        run("add $trimmed") { id -> shopping.addItem(id, trimmed, storeId, positionAtEnd(current, storeId), createdBy) }
        return true
    }

    fun rename(item: ShoppingListItem, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_ITEM_NAME_LENGTH) {
            progress.update { it.copy(errorMessage = "Enter a name of 1 to $MAX_ITEM_NAME_LENGTH characters.") }
            return
        }
        run("rename ${item.name}") { id -> shopping.renameItem(id, item.id, trimmed) }
    }

    /** Moves [item] to the bottom of [storeId]'s list. */
    fun moveToStore(item: ShoppingListItem, storeId: String?) {
        if (item.storeId == storeId) return
        val current = items.value.orEmpty()
        run("move ${item.name}") { id -> shopping.moveItem(id, item.id, storeId, positionAtEnd(current, storeId)) }
    }

    /** Moves [item] [steps] places within [group] (negative is up). */
    fun reorder(item: ShoppingListItem, group: List<ShoppingListItem>, steps: Int) {
        val position = positionAfterMove(group, item, steps) ?: return
        run("move ${item.name}") { id -> shopping.moveItem(id, item.id, item.storeId, position) }
    }

    fun delete(item: ShoppingListItem) = run("delete ${item.name}") { id -> shopping.deleteItem(id, item.id) }

    fun addStore(name: String, onAdded: () -> Unit) {
        val validName = validStoreName(name) ?: return
        run("add the store") { id ->
            shopping.addStore(id, validName)
            onAdded()
        }
    }

    fun renameStore(store: ShoppingStore, name: String, onRenamed: () -> Unit) {
        val validName = validStoreName(name) ?: return
        run("rename the store") { id ->
            shopping.renameStore(id, store.id, validName)
            onRenamed()
        }
    }

    fun deleteStore(store: ShoppingStore) = run("delete the store") { id -> shopping.deleteStore(id, store.id) }

    fun startTrip(shopper: HouseholdMember) {
        val id = householdId.value ?: return
        progress.update { it.copy(errorMessage = null) }
        viewModelScope.launch {
            try {
                shopping.startTrip(id, shopper)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Firestore may wrap an exception thrown inside a transaction, so look through causes.
                val beatenBy = generateSequence<Throwable>(error) { it.cause }.filterIsInstance<TripInProgress>().firstOrNull()
                val message = if (beatenBy != null) "${beatenBy.shopperName} just started shopping."
                else "Couldn't start shopping. Check your connection and try again."
                if (beatenBy == null) Log.e(TAG, "Couldn't start the trip", error)
                progress.update { it.copy(errorMessage = message) }
            }
        }
    }

    fun takeOverTrip(shopper: HouseholdMember) = run("take over the trip") { id -> shopping.takeOverTrip(id, shopper) }

    fun toggleChecked(item: ShoppingListItem) = run("update ${item.name}") { id -> shopping.setChecked(id, item.id, !item.checked) }

    /**
     * Ends [shopper]'s trip, recording what's checked and [costText], which is what they typed as the
     * total. [onFinished] runs only once it's saved, so the dialog keeps the amount if it fails.
     */
    fun finishTrip(shopper: HouseholdMember, costText: String, onFinished: () -> Unit) {
        if (progress.value.isFinishingTrip) return
        val totalCents = when (val cost = TripCost.parse(costText)) {
            is TripCost.Known -> cost.cents
            TripCost.Unknown -> null
            TripCost.Invalid -> {
                progress.update { it.copy(errorMessage = "Enter an amount up to ${Money.format(TripCost.MAX_CENTS)}, or leave it blank.") }
                return
            }
        }
        val checked = items.value.orEmpty().filter { it.checked }
        val bought = boughtItems(checked, stores.value)
        progress.update { it.copy(isFinishingTrip = true) }
        run("finish the trip") { id ->
            try {
                shopping.finishTrip(id, shopper, checked.map { it.id }, bought, totalCents)
                onFinished()
            } finally {
                progress.update { it.copy(isFinishingTrip = false) }
            }
        }
    }

    private fun highlight(itemId: String) {
        highlightTimeout?.cancel()
        progress.update { it.copy(highlightedItemId = itemId) }
        highlightTimeout = viewModelScope.launch {
            delay(HIGHLIGHT_MS)
            progress.update { it.copy(highlightedItemId = null) }
        }
    }

    private fun validStoreName(input: String): String? = when (val validation = DisplayName.validate(input)) {
        is DisplayName.Validation.Valid -> validation.name
        DisplayName.Validation.Empty -> null.also { progress.update { it.copy(errorMessage = "Enter a name for the store.") } }
        DisplayName.Validation.TooLong ->
            null.also { progress.update { it.copy(errorMessage = "Use ${DisplayName.MAX_LENGTH} characters or fewer.") } }
    }

    private fun run(action: String, block: suspend (householdId: String) -> Unit) {
        val id = householdId.value ?: return
        progress.update { it.copy(errorMessage = null) }
        viewModelScope.launch {
            try {
                block(id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "Couldn't $action", error)
                progress.update { it.copy(errorMessage = "Couldn't $action. Check your connection and try again.") }
            }
        }
    }

    companion object {
        const val MAX_ITEM_NAME_LENGTH = 100
        private const val TAG = "SweepHearts"
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val HIGHLIGHT_MS = 2_000L
    }
}
