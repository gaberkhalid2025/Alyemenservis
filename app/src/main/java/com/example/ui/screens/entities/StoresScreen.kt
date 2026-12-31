package com.example.ui.screens.entities

import android.content.Intent
import com.example.ui.*
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StoreEntity
import com.example.ui.MainViewModel
import com.example.ui.components.GenericEntityReviewsDialog
import com.example.ui.components.SmartAsyncImage
import com.example.utils.VisualThemePalette
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun StoresScreen(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onStoreClick: (StoreEntity) -> Unit,
    onChatClick: (StoreEntity) -> Unit,
    onRequestServiceClick: (StoreEntity) -> Unit
) {
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val cities by viewModel.cities.collectAsStateWithLifecycle()

    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()
    val isAdminUser = adminRole == "ADMIN" || adminRole == "SUPER_ADMIN" || adminRole == "MAIN_ADMIN" || adminRole == "OWNER"
    val isLoggedIn = currentUserId.isNotBlank() && currentUserId != "guest"
    val normalizedUserPhone = remember(currentUserPhone) { com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(currentUserPhone) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("الكل") }
    var selectedCityId by remember { mutableStateOf("الكل") }
    var selectedMinRating by remember { mutableStateOf(0.0f) }
    var showCreateStoreDialog by remember { mutableStateOf(false) }

    val categories = remember { com.example.ui.categories.AppCategoryTaxonomy.storesSubCategories.map { it.name } }

    var initialLoadWaitDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1800)
        initialLoadWaitDone = true
    }
    val isLoading = remember(stores, initialLoadWaitDone) { stores.isEmpty() && !initialLoadWaitDone }

    val filteredStores = remember(stores, searchQuery, selectedCategory, selectedCityId, selectedMinRating, currentUserId, normalizedUserPhone, adminRole) {
        stores.filter { store ->
            val storePhoneNorm = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(store.phone)
            val isStoreOwner = (currentUserId.isNotBlank() && store.ownerId == currentUserId) ||
                (normalizedUserPhone.isNotBlank() && storePhoneNorm == normalizedUserPhone)
            val isApprovedOrOwner = store.isApproved || isStoreOwner || isAdminUser
            val sec = store.sectionId.lowercase()
            val cat = store.categoryId.lowercase()
            val isPureStore = sec != "restaurants" && !sec.startsWith("restaurant") &&
                    sec != "medical" && !sec.startsWith("medical") &&
                    store.medicalLicenseNo.isBlank() &&
                    !cat.contains("rest") &&
                    !cat.contains("food") &&
                    !cat.contains("med") &&
                    !cat.contains("طبي") &&
                    !cat.contains("عياد") &&
                    !cat.contains("صيدل") &&
                    !store.name.contains("مطعم", ignoreCase = true) &&
                    !store.isDeleted

            val matchesSearch = searchQuery.isBlank() ||
                    store.name.contains(searchQuery, ignoreCase = true) ||
                    store.localNeighborhood.contains(searchQuery, ignoreCase = true) ||
                    store.description.contains(searchQuery, ignoreCase = true)

            val matchesCat = com.example.ui.categories.AppCategoryTaxonomy.matchesStoreSubCategory(store, selectedCategory)

            val matchesCity = com.example.domain.YemenCities.matchesCityFilter(store.cityId, store.localNeighborhood, selectedCityId)

            val matchesRating = store.rating >= selectedMinRating

            isApprovedOrOwner && isPureStore && matchesSearch && matchesCat && matchesCity && matchesRating
        }
    }

    var showGuestDialog by remember { mutableStateOf(false) }

    if (showCreateStoreDialog) {
        com.example.StoreCreateEditDialog(
            store = null,
            viewModel = viewModel,
            themeColors = themeColors,
            sectionId = "stores",
            onDismiss = { showCreateStoreDialog = false }
        )
    }

    if (showGuestDialog) {
        com.example.ui.screens.register.GuestRegistrationDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { showGuestDialog = false },
            onRegisterCompleted = { _, _, _, _ -> showGuestDialog = false }
        )
    }

    GenericSectionView(
        themeColors = themeColors,
        items = filteredStores,
        isLoading = isLoading,
        title = "المحلات والمتاجر والمراكز التجارية",
        titleIcon = "🛍️",
        searchPlaceholder = "بحث في المحلات والمتاجر ومراكز التسوق...",
        categories = categories,
        cities = cities,
        onSearchQueryChanged = { searchQuery = it },
        onCategorySelected = { selectedCategory = it },
        onCitySelected = { selectedCityId = it },
        onMinRatingSelected = { selectedMinRating = it },
        emptyMessage = "لا توجد متاجر تجارية مطابقة للبحث حالياً",
        extraHeaderContent = {
            Button(
                onClick = {
                    viewModel.setTargetRegistrationType("store")
                    viewModel.navigateToScreen(AppScreens.REGISTER_FORM)
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent, contentColor = themeColors.scheme.onTertiary),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("➕ تسجيل وإضافة متجر تجاري جديد", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        },
        itemContent = { store ->
            com.example.ui.components.StoreListItemCard(
                store = store,
                themeColors = themeColors,
                onClick = { onStoreClick(store) },
                viewModel = viewModel,
                onChatClick = {
                    if (!isLoggedIn) {
                        showGuestDialog = true
                    } else {
                        onChatClick(store)
                    }
                }
            )
        }
    )
}
