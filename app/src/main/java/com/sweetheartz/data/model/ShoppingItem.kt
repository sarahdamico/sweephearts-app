package com.sweetheartz.data.model

import com.google.firebase.firestore.PropertyName
import kotlinx.serialization.Serializable

@Serializable
data class ShoppingItem(
    val id: String = "",
    val name: String = "",
    val storeId: String = "",
    val storeName: String = "",
    @get:PropertyName("isCompleted")
    @field:PropertyName("isCompleted")
    val isCompleted: Boolean = false
)
