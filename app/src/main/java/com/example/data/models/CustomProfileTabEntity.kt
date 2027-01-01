package com.example.data

import androidx.annotation.Keep
import com.google.firebase.firestore.PropertyName

@Keep
data class CustomProfileTabEntity(
    val id: String = "",
    val title: String = "",
    val icon: String = "📑",
    val targetType: String = "ALL", // "ALL", "PROVIDERS", "STORES", "PROPERTIES"
    val contentHtmlOrText: String = "",
    @get:PropertyName("isEnabled") @PropertyName("isEnabled")
    val isEnabled: Boolean = true,
    val displayOrder: Int = 0,
    val updatedAt: Long = 0L
)

@Keep
data class ColorPaletteEntity(
    val id: String = "",
    val name: String = "",
    val primaryHex: String = "#059669",
    val secondaryHex: String = "#115E59",
    val backgroundHex: String = "#0A0F0D",
    val surfaceHex: String = "#121D18",
    val updatedAt: Long = 0L
)
