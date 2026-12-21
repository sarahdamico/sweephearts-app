package com.thelaststudioonearth.sweephearts.ui.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.DataErrors
import com.thelaststudioonearth.sweephearts.data.model.ShoppingItem
import com.thelaststudioonearth.sweephearts.data.model.Store
import com.thelaststudioonearth.sweephearts.data.reportFailures
import com.thelaststudioonearth.sweephearts.data.repository.ShoppingRepository
import com.thelaststudioonearth.sweephearts.data.repository.StoreRepository
import com.thelaststudioonearth.sweephearts.di.AppGraph
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ShoppingViewModel(
    private val shoppingRepository: ShoppingRepository = ShoppingRepository(),
    private val storeRepository: StoreRepository = StoreRepository(),
    private val dataErrors: DataErrors = AppGraph.container.dataErrors,
) : ViewModel() {

    private val saveFailures = dataErrors.handlerFor("save your change")

    val shoppingItems: StateFlow<List<ShoppingItem>> = shoppingRepository.getShoppingItems()
        .reportFailures("load the shopping list", emptyList(), dataErrors)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val stores: StateFlow<List<Store>> = storeRepository.getStores()
        .reportFailures("load stores", emptyList(), dataErrors)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun addShoppingItem(name: String, storeId: String = "", storeName: String = "") {
        if (name.isBlank()) return
        viewModelScope.launch(saveFailures) {
            val item = ShoppingItem(
                name = name.trim(),
                storeId = storeId,
                storeName = storeName,
                isCompleted = false
            )
            shoppingRepository.addItem(item)
        }
    }

    fun toggleItemCompletion(item: ShoppingItem) {
        viewModelScope.launch(saveFailures) {
            val newCompletion = !item.isCompleted
            shoppingRepository.updateItemCompletion(item.id, newCompletion)
        }
    }

    fun updateItem(item: ShoppingItem) {
        if (item.name.isBlank()) return
        viewModelScope.launch(saveFailures) {
            shoppingRepository.updateItem(item.copy(name = item.name.trim()))
        }
    }

    fun deleteItem(item: ShoppingItem) {
        viewModelScope.launch(saveFailures) {
            shoppingRepository.deleteItem(item.id)
        }
    }

    fun addStore(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch(saveFailures) {
            storeRepository.addStore(Store(name = name.trim()))
        }
    }

    fun updateStore(store: Store) {
        if (store.id.isBlank() || store.name.isBlank()) return
        viewModelScope.launch(saveFailures) {
            storeRepository.updateStore(store)
        }
    }

    fun deleteStore(storeId: String) {
        if (storeId.isBlank()) return
        viewModelScope.launch(saveFailures) {
            storeRepository.deleteStore(storeId)
        }
    }
}
