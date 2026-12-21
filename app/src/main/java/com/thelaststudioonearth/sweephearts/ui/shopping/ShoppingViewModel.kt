package com.thelaststudioonearth.sweephearts.ui.shopping

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thelaststudioonearth.sweephearts.data.model.ShoppingItem
import com.thelaststudioonearth.sweephearts.data.model.Store
import com.thelaststudioonearth.sweephearts.data.repository.ShoppingRepository
import com.thelaststudioonearth.sweephearts.data.repository.StoreRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ShoppingViewModel(
    private val shoppingRepository: ShoppingRepository = ShoppingRepository(),
    private val storeRepository: StoreRepository = StoreRepository()
) : ViewModel() {

    val shoppingItems: StateFlow<List<ShoppingItem>> = shoppingRepository.getShoppingItems()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val stores: StateFlow<List<Store>> = storeRepository.getStores()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun addShoppingItem(name: String, storeId: String = "", storeName: String = "") {
        if (name.isBlank()) return
        viewModelScope.launch {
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
        viewModelScope.launch {
            val newCompletion = !item.isCompleted
            shoppingRepository.updateItemCompletion(item.id, newCompletion)
        }
    }

    fun updateItem(item: ShoppingItem) {
        if (item.name.isBlank()) return
        viewModelScope.launch {
            shoppingRepository.updateItem(item.copy(name = item.name.trim()))
        }
    }

    fun deleteItem(item: ShoppingItem) {
        viewModelScope.launch {
            shoppingRepository.deleteItem(item.id)
        }
    }

    fun addStore(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            storeRepository.addStore(Store(name = name.trim()))
        }
    }

    fun updateStore(store: Store) {
        if (store.id.isBlank() || store.name.isBlank()) return
        viewModelScope.launch {
            storeRepository.updateStore(store)
        }
    }

    fun deleteStore(storeId: String) {
        if (storeId.isBlank()) return
        viewModelScope.launch {
            storeRepository.deleteStore(storeId)
        }
    }
}
