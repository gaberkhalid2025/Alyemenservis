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
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.MainViewModel
import com.example.ui.components.GenericEntityReviewsDialog
import com.example.ui.components.SmartAsyncImage
import com.example.ui.helpers.AppPreferenceHelper
import com.example.utils.VisualThemePalette
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private sealed class UnifiedMedicalItem {
    data class FromProvider(val provider: ProviderEntity) : UnifiedMedicalItem()
    data class FromStore(val store: StoreEntity, val asProvider: ProviderEntity) : UnifiedMedicalItem()
}

@Composable
fun MedicalCentersScreen(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onMedicalCenterClick: (ProviderEntity) -> Unit,
    onChatClick: (ProviderEntity) -> Unit,
    onBookAppointmentClick: (ProviderEntity) -> Unit,
    onMedicalStoreClick: ((StoreEntity) -> Unit)? = null,
    onMedicalStoreChatClick: ((StoreEntity) -> Unit)? = null
) {
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val isProvidersLoading by viewModel.isProvidersLoading.collectAsStateWithLifecycle()
    val cities by viewModel.cities.collectAsStateWithLifecycle()

    var initialLoadWaitDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1800)
        initialLoadWaitDone = true
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("الكل") }
    var selectedCityId by remember { mutableStateOf("الكل") }
    var selectedMinRating by remember { mutableStateOf(0.0f) }

    val categories = remember { com.example.ui.categories.AppCategoryTaxonomy.medicalSubCategories.map { it.name } }

    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()
    val isAdminUser = adminRole == "ADMIN" || adminRole == "SUPER_ADMIN" || adminRole == "MAIN_ADMIN" || adminRole == "OWNER"
    val isLoggedIn = currentUserId.isNotBlank() && currentUserId != "guest"
    val normalizedUserPhone = remember(currentUserPhone) { AppPreferenceHelper.normalizePhoneNumber(currentUserPhone) }

    var showCreateMedicalDialog by remember { mutableStateOf(false) }

    val unifiedMedicalItems = remember(providers, stores, searchQuery, selectedCategory, selectedCityId, selectedMinRating, currentUserId, normalizedUserPhone, adminRole) {
        val provItems = providers.filter { provider ->
            val provPhoneNorm = AppPreferenceHelper.normalizePhoneNumber(provider.phone)
            val isOwner = (currentUserId.isNotBlank() && (provider.id == currentUserId || provider.phone == currentUserId)) ||
                (normalizedUserPhone.isNotBlank() && provPhoneNorm == normalizedUserPhone)
            val isApprovedOrOwner = provider.subscriptionStatus == "APPROVED" || provider.isVerified || isOwner || isAdminUser
            val isMedical = provider.providerType.contains("medical", ignoreCase = true) ||
                    provider.categoryId == "medical" ||
                    provider.categoryId == "health" ||
                    provider.categoryId.contains("med", ignoreCase = true) ||
                    provider.categoryId.contains("health", ignoreCase = true) ||
                    provider.categoryId.contains("طبي", ignoreCase = true) ||
                    provider.categoryId.contains("مستشفى", ignoreCase = true) ||
                    provider.categoryId.contains("صيدل", ignoreCase = true) ||
                    provider.profession.contains("طب", ignoreCase = true) ||
                    provider.profession.contains("صيدل", ignoreCase = true) ||
                    provider.profession.contains("مستشفى", ignoreCase = true) ||
                    provider.profession.contains("عيادة", ignoreCase = true) ||
                    provider.profession.contains("مختبر", ignoreCase = true) ||
                    provider.profession.contains("أشعة", ignoreCase = true) ||
                    provider.specialization.contains("طب", ignoreCase = true) ||
                    provider.specialization.contains("صيدل", ignoreCase = true) ||
                    provider.specialization.contains("عيادة", ignoreCase = true) ||
                    provider.customCategoryName.contains("طبي", ignoreCase = true) ||
                    provider.customCategoryName.contains("مستشفى", ignoreCase = true) ||
                    provider.customCategoryName.contains("صيدلية", ignoreCase = true)

            val matchesSearch = searchQuery.isBlank() ||
                    provider.name.contains(searchQuery, ignoreCase = true) ||
                    provider.profession.contains(searchQuery, ignoreCase = true) ||
                    provider.specialization.contains(searchQuery, ignoreCase = true)

            val matchesCat = com.example.ui.categories.AppCategoryTaxonomy.matchesMedicalSubCategory(provider, selectedCategory)
            val matchesCity = com.example.domain.YemenCities.matchesCityFilter(provider.cityId, "${provider.area} ${provider.localNeighborhood}", selectedCityId)
            val matchesRating = provider.rating >= selectedMinRating

            isApprovedOrOwner && !provider.isDeleted && isMedical && matchesSearch && matchesCat && matchesCity && matchesRating
        }.map { UnifiedMedicalItem.FromProvider(it) }

        val existingPhones = provItems.map { AppPreferenceHelper.normalizePhoneNumber(it.provider.phone) }.filter { it.isNotBlank() }.toSet()
        val existingIds = provItems.map { it.provider.id }.toSet()

        val storeItems = stores.filter { store ->
            val sec = store.sectionId.lowercase()
            val cat = store.categoryId.lowercase()
            val isMedStore = (sec == "medical" || sec.startsWith("medical") ||
                    store.medicalLicenseNo.isNotBlank() ||
                    cat.contains("med") || cat.contains("health") ||
                    cat.contains("طبي") || cat.contains("عياد") || cat.contains("صيدل") || cat.contains("مستشفى") ||
                    store.name.contains("طبي", ignoreCase = true) || store.name.contains("عيادة", ignoreCase = true) ||
                    store.name.contains("مستشفى", ignoreCase = true) || store.name.contains("صيدل", ignoreCase = true)) && !store.isDeleted
            val cleanPhone = AppPreferenceHelper.normalizePhoneNumber(store.phone)
            val isStoreOwner = (currentUserId.isNotBlank() && store.ownerId == currentUserId) ||
                (normalizedUserPhone.isNotBlank() && cleanPhone == normalizedUserPhone)
            val isApprovedOrOwner = store.isApproved || isStoreOwner || isAdminUser
            val notDup = store.id !in existingIds && (cleanPhone.isBlank() || cleanPhone !in existingPhones)
            val matchesSearch = searchQuery.isBlank() ||
                    store.name.contains(searchQuery, ignoreCase = true) ||
                    store.description.contains(searchQuery, ignoreCase = true) ||
                    store.localNeighborhood.contains(searchQuery, ignoreCase = true)
            val matchesCity = com.example.domain.YemenCities.matchesCityFilter(store.cityId, store.localNeighborhood, selectedCityId)
            val matchesRating = store.rating >= selectedMinRating
            val matchesCat = selectedCategory == "الكل" ||
                    store.categoryId.contains(selectedCategory, ignoreCase = true) ||
                    store.description.contains(selectedCategory, ignoreCase = true) ||
                    store.name.contains(selectedCategory, ignoreCase = true)

            isMedStore && isApprovedOrOwner && notDup && matchesSearch && matchesCity && matchesRating && matchesCat
        }.map { store ->
            val mappedProvider = ProviderEntity(
                id = store.id,
                name = store.name,
                phone = store.phone,
                categoryId = "medical",
                customCategoryName = store.categoryId.ifBlank { "مركز طبي" },
                profession = store.description.ifBlank { "مركز طبي / عيادة" },
                specialization = store.description.ifBlank { "خدمات طبية متكاملة" },
                cityId = store.cityId,
                localNeighborhood = store.localNeighborhood,
                area = store.localNeighborhood.ifBlank { store.cityId },
                profileImage = store.logoImage,
                coverImage = store.coverImage,
                rating = store.rating,
                numReviews = store.numReviews,
                isVerified = store.isVerified || store.isApproved,
                isVip = store.isVip,
                isAvailable = store.isActive && store.isOpen,
                providerType = "medical",
                subscriptionStatus = if (store.isApproved || store.isActive) "APPROVED" else "PENDING",
                latitude = store.latitude,
                longitude = store.longitude
            )
            UnifiedMedicalItem.FromStore(store, mappedProvider)
        }

        storeItems + provItems
    }

    var showGuestDialog by remember { mutableStateOf(false) }

    if (showCreateMedicalDialog) {
        com.example.StoreCreateEditDialog(
            store = null,
            viewModel = viewModel,
            themeColors = themeColors,
            sectionId = "medical",
            onDismiss = { showCreateMedicalDialog = false }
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
        items = unifiedMedicalItems,
        isLoading = isProvidersLoading && unifiedMedicalItems.isEmpty() && !initialLoadWaitDone,
        title = "المراكز الطبية والعيادات التخصصية",
        titleIcon = "🏥",
        searchPlaceholder = "بحث عن مركز طبي، عيادة، أو طبيب... 🏥",
        categories = categories,
        cities = cities,
        onSearchQueryChanged = { searchQuery = it },
        onCategorySelected = { selectedCategory = it },
        onCitySelected = { selectedCityId = it },
        onMinRatingSelected = { selectedMinRating = it },
        emptyMessage = "لا توجد مراكز طبية مطابقة للتصفية الحالية",
        extraHeaderContent = {
            Button(
                onClick = { 
                    viewModel.setTargetRegistrationType("medical")
                    viewModel.navigateToScreen(AppScreens.REGISTER_FORM) 
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
            ) {
                Text("➕ تسجيل وإضافة مركز طبي / صيدلية", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
            }
        },
        itemContent = { item ->
            val cardProvider = when (item) {
                is UnifiedMedicalItem.FromProvider -> item.provider
                is UnifiedMedicalItem.FromStore -> item.asProvider
            }
            MedicalCenterCard(
                provider = cardProvider,
                themeColors = themeColors,
                onClick = {
                    when (item) {
                        is UnifiedMedicalItem.FromProvider -> onMedicalCenterClick(item.provider)
                        is UnifiedMedicalItem.FromStore -> {
                            if (onMedicalStoreClick != null) {
                                onMedicalStoreClick(item.store)
                            } else {
                                viewModel.selectedStore = item.store
                                viewModel.selectedProvider = null
                                viewModel.selectedProperty = null
                                viewModel.selectedJob = null
                                viewModel.navigateToScreen(AppScreens.DYNAMIC_PROFILE)
                            }
                        }
                    }
                },
                onChatClick = {
                    if (!isLoggedIn) {
                        showGuestDialog = true
                    } else {
                        when (item) {
                            is UnifiedMedicalItem.FromProvider -> onChatClick(item.provider)
                            is UnifiedMedicalItem.FromStore -> {
                                if (onMedicalStoreChatClick != null) {
                                    onMedicalStoreChatClick(item.store)
                                } else {
                                    onChatClick(item.asProvider)
                                }
                            }
                        }
                    }
                },
                onBookAppointmentClick = { onBookAppointmentClick(cardProvider) }
            )
        }
    )
}

