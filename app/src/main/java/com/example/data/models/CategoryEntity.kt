package com.example.data

import androidx.annotation.Keep
import com.google.firebase.firestore.PropertyName

@Keep
data class CategoryEntity(
    val id: String = "",
    val name: String = "",
    val icon: String = "",
    val order: Int = 0,
    @get:PropertyName("isPinned") @PropertyName("isPinned")
    val isPinned: Boolean = false,
    val parentId: String = "",
    @get:PropertyName("isMainCategory") @PropertyName("isMainCategory")
    val isMainCategory: Boolean = true,
    val nameEn: String = "",
    val description: String = "",
    val updatedAt: Long = 0L
)
