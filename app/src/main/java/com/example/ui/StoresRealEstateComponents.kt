package com.example

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

// =====================================================================
// StoresRealEstateComponents.kt — Shared Core Helpers
// =====================================================================
// Modularized UI components now reside in dedicated specialized files:
//  1. SmartRecommendationsSection.kt        (SmartRecommendationsSection, RecommendationItemCard)
//  2. StoresCatalogComponents.kt            (StoresTabContent, StoreListItemCard)
//  3. PropertiesCatalogComponents.kt        (PropertiesTabContent, PropertyListItemCard)
//  4. StoreDetailsDialog.kt                 (StoreDetailsDialog)
//  5. StoreProductModals.kt                 (BulkPriceAdjusterDialog, QuickAddProductDialog)
//  6. PropertyDetailsDialog.kt              (PropertyDetailsDialog)
//  7. StoreCreateEditDialog.kt              (StoreCreateEditDialog)
//  8. PropertyCreateEditDialog.kt           (PropertyCreateEditDialog)
// =====================================================================

/**
 * Centralized Yemeni phone validator.
 * Used across StoreCreateEditDialog, PropertyCreateEditDialog, and catalog forms.
 */
internal fun isValidYemeniPhone(phone: String): Boolean {
    val clean = phone.trim().replace(" ", "").replace("+", "")
    return clean.length == 9 &&
        (clean.startsWith("77") || clean.startsWith("73") ||
         clean.startsWith("71") || clean.startsWith("70") ||
         clean.startsWith("78"))
}

/**
 * Shared Base64 ImageBitmap decoder with Compose remember caching.
 */
@Composable
fun rememberBase64Bitmap(base64Str: String): ImageBitmap? {
    val decoded by produceState<ImageBitmap?>(initialValue = null, key1 = base64Str) {
        value = if (base64Str.isNotEmpty() && !base64Str.startsWith("http") && !base64Str.startsWith("content")) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                com.example.utils.ImageUtils.decodeBase64BitmapSafely(base64Str, maxDimensionPx = 720)?.asImageBitmap()
            }
        } else {
            null
        }
    }
    return decoded
}
