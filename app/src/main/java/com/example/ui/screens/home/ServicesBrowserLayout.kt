@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens.home

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.*
import com.example.ui.components.AdminCustomBannerView
import com.example.ui.components.BannerSliderView
import com.example.utils.VisualThemePalette

import com.example.data.repositories.*
import com.example.ui.screens.home.sections.*
import com.example.*
import com.example.ui.dialogs.JobApplicationDialog
import com.example.VoiceManager

/**
 * 🏠 ServicesBrowserLayout - الشاشة الرئيسية لتصفح الخدمات والمتاجر باليمن
 * مفككة ومبنية وفق معمارية Clean Architecture و MVVM النظيفة (<250 سطر)
 */
@Composable
fun ServicesBrowserLayout(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    activeSectionIdForCreation: String,
    onActiveSectionIdForCreationChange: (String) -> Unit,
    preselectedRegistrationType: String,
    onPreselectedRegistrationTypeChange: (String) -> Unit,
    onChatOpen: (String) -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext

    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val allProviders by viewModel.providers.collectAsStateWithLifecycle()
    val filteredProviders by viewModel.filteredProviders.collectAsStateWithLifecycle()
    val isProvidersLoading by viewModel.isProvidersLoading.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val properties by viewModel.properties.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val isVipOnly by viewModel.filterVipOnly.collectAsStateWithLifecycle()
    val isAvailableOnly by viewModel.filterAvailableOnly.collectAsStateWithLifecycle()
    val citiesList by viewModel.cities.collectAsStateWithLifecycle()
    val activeCityId by viewModel.filterCityId.collectAsStateWithLifecycle()
    val radiusKm by viewModel.maxKmRadius.collectAsStateWithLifecycle()
    val neighborFilter by viewModel.filterNeighborhoodName.collectAsStateWithLifecycle()
    val phoneOrNameFilter by viewModel.phoneOrNameFilter.collectAsStateWithLifecycle()
    val bannersList by viewModel.banners.collectAsStateWithLifecycle()
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()
    val paymentWallets by viewModel.paymentWallets.collectAsStateWithLifecycle()

    val filteredStores by viewModel.filteredStores.collectAsStateWithLifecycle()
    val filteredProperties by viewModel.filteredProperties.collectAsStateWithLifecycle()

    var showFiltersPanel by remember { mutableStateOf(false) }
    var selectedStoreForDetails by remember { mutableStateOf<StoreEntity?>(null) }
    var selectedPropertyForDetails by remember { mutableStateOf<PropertyEntity?>(null) }
    var selectedJobForDetails by remember { mutableStateOf<JobEntity?>(null) }
    var showJobApplicationForJob by remember { mutableStateOf<JobEntity?>(null) }
    var providersLimit by remember { mutableStateOf(10) }
    val activeTabName by viewModel.activeBrowserTab.collectAsStateWithLifecycle()

    val activeTabs = remember(settingsState) {
        val list = mutableListOf("الرئيسية")
        if (settingsState.isStoresEnabled) list.add("المحلات والمتاجر")
        list.add("المطاعم والكافيهات")
        list.add("المراكز الطبية")
        if (settingsState.isPropertiesEnabled) list.add("العقارات")
        list.add("إعلانات الوظائف")
        list.add("المفضلة")
        list.toList()
    }

    val topRatedStoresMemo = remember(stores) {
        stores.filter { !it.isDeleted && it.isApproved }.sortedByDescending { it.rating }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (activeTabName == "الرئيسية") {
            // 1. Top Custom Banner
            if (settingsState.bannerEnabled && settingsState.bannerLocation == "TOP") {
                item {
                    AdminCustomBannerView(settingsState = settingsState, themeColors = themeColors)
                }
            }

            // 2. Hero Promotional Banner Carousel (سلايدر العروض والشركاء)
            item {
                BannerSliderView(banners = bannersList, themeColors = themeColors) { catTarget ->
                    if (catTarget.isNotBlank()) {
                        val targetTrim = catTarget.trim()
                        val knownTabs = setOf("الرئيسية", "المحلات والمتاجر", "المحلات", "المطاعم والكافيهات", "المطاعم", "المراكز الطبية", "المراكز", "العقارات", "إعلانات الوظائف", "الوظائف", "المفضلة")
                        if (targetTrim in knownTabs) {
                            val tabName = when (targetTrim) {
                                "المحلات" -> "المحلات والمتاجر"
                                "المطاعم" -> "المطاعم والكافيهات"
                                "المراكز" -> "المراكز الطبية"
                                "الوظائف" -> "إعلانات الوظائف"
                                else -> targetTrim
                            }
                            viewModel.setActiveBrowserTab(tabName)
                        } else {
                            viewModel.selectCategory(targetTrim)
                        }
                    }
                }
            }

            // 3. Floating Glassmorphic Search & Filter Bar (شريط البحث الصوتي والذكي)
            item {
                val isFilterActive = phoneOrNameFilter.isNotEmpty() || neighborFilter.isNotEmpty() || isVipOnly || isAvailableOnly
                val voiceUnavailableMsg = tr("البحث الصوتي غير متاح حالياً، تم فتح البحث النصي.", "Voice search unavailable; opened text search.")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.navigateToScreen(AppScreens.UNIFIED_SEARCH) }
                ) {
                    ServicesSearchBar(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { 
                            viewModel.updateSearchQuery(it)
                            viewModel.navigateToScreen(AppScreens.UNIFIED_SEARCH)
                        },
                        isFilterActive = isFilterActive,
                        onFilterClick = { showFiltersPanel = true },
                        isSpeechSearchEnabled = settingsState.isSpeechSearchEnabled,
                        onVoiceClick = {
                            val hear = VoiceManager.onHear
                            if (hear != null) {
                                hear.invoke { heardText ->
                                    viewModel.updateSearchQuery(heardText)
                                    viewModel.navigateToScreen(AppScreens.UNIFIED_SEARCH)
                                }
                            } else {
                                viewModel.triggerNotification(voiceUnavailableMsg)
                                viewModel.navigateToScreen(AppScreens.UNIFIED_SEARCH)
                            }
                        },
                        themeColors = themeColors
                    )
                }
            }

            // 4 & 5: Category Grid (4x2) + Golden Partner CTA
            item {
                CategoryGridSection(
                    onSelectSection = { secId ->
                        when (secId) {
                            "stores" -> viewModel.setActiveBrowserTab("المحلات والمتاجر")
                            "restaurants" -> viewModel.setActiveBrowserTab("المطاعم والكافيهات")
                            "medical" -> viewModel.setActiveBrowserTab("المراكز الطبية")
                            "properties" -> viewModel.setActiveBrowserTab("العقارات")
                            "jobs" -> viewModel.setActiveBrowserTab("إعلانات الوظائف")
                            "delivery" -> viewModel.openComingSoon("التوصيل")
                            "home_services" -> viewModel.openComingSoon("الخدمات المنزلية")
                            "technicians" -> {
                                viewModel.selectCategory("")
                            }
                            else -> viewModel.setActiveBrowserTab("المحلات والمتاجر")
                        }
                    },
                    onSelectTechnicianSubCategory = { subCatName ->
                        viewModel.updateSearchQuery(subCatName)
                    },
                    topRatedProviders = emptyList(),
                    topRatedStores = topRatedStoresMemo,
                    onProviderClick = { prov ->
                        viewModel.selectedProvider = prov
                        viewModel.navigateTo("DYNAMIC_PROFILE")
                    },
                    onStoreClick = { store ->
                        selectedStoreForDetails = store
                    },
                    onJoinAsProviderClick = {
                        viewModel.setTargetRegistrationType("provider")
                        viewModel.navigateTo(AppScreens.REGISTER_FORM)
                    },
                    themeColors = themeColors,
                    onOpenChat = onChatOpen
                )
            }
        } else {
            // Back button to Home when a section tab is active
            item {
                val isEn = isEnglish()
                Surface(
                    onClick = { viewModel.setActiveBrowserTab("الرئيسية") },
                    shape = RoundedCornerShape(12.dp),
                    color = themeColors.surface,
                    border = BorderStroke(1.dp, themeColors.border),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(if (isEn) "←" else "→", color = themeColors.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(tr("العودة للرئيسية", "Back to Home"), color = themeColors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text("·", color = themeColors.textSecondary, fontSize = 12.sp)
                        Text(localizeBrowserTab(activeTabName, isEn), color = themeColors.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 5. Main Tab Content
        item {
            when (activeTabName) {
                "المفضلة" -> {
                    FavoritesScreenLayout(
                        viewModel = viewModel,
                        themeColors = themeColors,
                        onBackClick = { viewModel.setActiveBrowserTab("الرئيسية") },
                        onOpenProviderDetails = {
                            viewModel.selectedProvider = it
                            viewModel.navigateTo("DYNAMIC_PROFILE")
                        },
                        onOpenStoreDetails = { selectedStoreForDetails = it },
                        onOpenPropertyDetails = { selectedPropertyForDetails = it },
                        onOpenChat = onChatOpen,
                        isEmbedded = true
                    )
                }
                "المحلات والمتاجر", "المحلات", settingsState.storesTabName -> {
                    StoresSectionView(
                        viewModel = viewModel,
                        themeColors = themeColors,
                        onStoreClick = { 
                            viewModel.selectedStore = it
                            viewModel.navigateTo("STORE_DETAILS")
                        },
                        onCreateStoreClick = {
                            viewModel.setTargetRegistrationType("store")
                            viewModel.navigateTo(AppScreens.REGISTER_FORM)
                        }
                    )
                }
                "المطاعم والكافيهات", "المطاعم" -> {
                    RestaurantsSectionView(
                        viewModel = viewModel,
                        themeColors = themeColors,
                        onStoreClick = { 
                            viewModel.selectedStore = it
                            viewModel.navigateTo("STORE_DETAILS")
                        },
                        onCreateRestaurantClick = {
                            viewModel.setTargetRegistrationType("restaurant")
                            viewModel.navigateTo(AppScreens.REGISTER_FORM)
                        }
                    )
                }
                "المراكز الطبية", "المراكز" -> {
                    MedicalCentersSectionView(
                        viewModel = viewModel,
                        themeColors = themeColors,
                        onStoreClick = { 
                            viewModel.selectedStore = it
                            viewModel.navigateTo("STORE_DETAILS")
                        },
                        onCreateMedicalClick = {
                            viewModel.setTargetRegistrationType("medical")
                            viewModel.navigateTo(AppScreens.REGISTER_FORM)
                        }
                    )
                }
                "العقارات", settingsState.propertiesTabName -> {
                    PropertiesSectionView(
                        viewModel = viewModel,
                        themeColors = themeColors,
                        onPropertyClick = { selectedPropertyForDetails = it },
                        onCreatePropertyClick = {
                            viewModel.setTargetRegistrationType("property")
                            viewModel.navigateTo(AppScreens.REGISTER_FORM)
                        }
                    )
                }
                "إعلانات الوظائف", "الوظائف" -> {
                    JobsSectionView(
                        viewModel = viewModel,
                        themeColors = themeColors,
                        onJobClick = { selectedJobForDetails = it },
                        onCreateJobClick = {
                            viewModel.setTargetRegistrationType("job")
                            viewModel.navigateTo(AppScreens.REGISTER_FORM)
                        }
                    )
                }
                else -> {
                    val effectiveDisplayProviders = if (searchQuery.isBlank() && 
                        (selectedCategory.isNullOrBlank() || selectedCategory == "ALL" || selectedCategory == "الكل")) {
                        allProviders
                    } else {
                        filteredProviders
                    }

                    val isFilterActive = phoneOrNameFilter.isNotEmpty() || neighborFilter.isNotEmpty() || isVipOnly || isAvailableOnly

                    ServicesBrowserMainContent(
                        viewModel = viewModel,
                        themeColors = themeColors,
                        displayProviders = effectiveDisplayProviders,
                        displayStores = filteredStores,
                        displayProperties = filteredProperties,
                        isProvidersLoading = isProvidersLoading,
                        categories = categories,
                        selectedCategoryId = selectedCategory,
                        onCategorySelected = { viewModel.selectCategory(it ?: "") },
                        providersLimit = providersLimit,
                        onLoadMore = { providersLimit += 10 },
                        onStoreClick = { 
                            viewModel.selectedStore = it
                            viewModel.navigateTo("STORE_DETAILS")
                        },
                        onPropertyClick = { selectedPropertyForDetails = it },
                        onChatOpen = onChatOpen,
                        searchQuery = searchQuery,
                        isFilterActive = isFilterActive
                    )
                }
            }
        }
    }

    // Dialogs & Payment Sheets
    if (showFiltersPanel) {
        val filterByCurrentCityOnly by viewModel.homeViewModel.filterByCurrentCityOnly.collectAsStateWithLifecycle()
        val currentUserResidence by viewModel.currentUserResidence.collectAsStateWithLifecycle()
        ServicesFilterBottomSheet(
            onDismissRequest = { showFiltersPanel = false },
            phoneOrNameFilter = phoneOrNameFilter,
            onPhoneOrNameFilterChange = { viewModel.setPhoneOrNameFilter(it) },
            activeCityId = activeCityId,
            onCityIdFilterChange = { viewModel.homeViewModel.setCityFilter(it) },
            citiesList = citiesList,
            neighborFilter = neighborFilter,
            onNeighborFilterChange = { viewModel.setNeighborhoodFilter(it) },
            radiusKm = radiusKm,
            onRadiusKmChange = { viewModel.setRadiusKm(it) },
            isVipOnly = isVipOnly,
            onVipOnlyChange = { viewModel.toggleVipFilter() },
            isAvailableOnly = isAvailableOnly,
            onAvailableOnlyChange = { viewModel.toggleAvailableFilter() },
            filterByCurrentCityOnly = filterByCurrentCityOnly,
            onFilterByCurrentCityOnlyChange = { viewModel.homeViewModel.toggleFilterByCurrentCityOnly(it) },
            currentUserResidence = currentUserResidence,
            maxSearchRadiusKm = settingsState.maxSearchRadiusKm,
            onResetFilters = {
                viewModel.setPhoneOrNameFilter("")
                viewModel.homeViewModel.setCityFilter(null)
                viewModel.setNeighborhoodFilter("")
                viewModel.setRadiusKm(settingsState.maxSearchRadiusKm)
                if (isVipOnly) viewModel.toggleVipFilter()
                if (isAvailableOnly) viewModel.toggleAvailableFilter()
                if (filterByCurrentCityOnly) viewModel.homeViewModel.toggleFilterByCurrentCityOnly(false)
            },
            themeColors = themeColors
        )
    }

    selectedStoreForDetails?.let { store ->
        StoreQuickDetailsDialog(
            store = store,
            context = context,
            themeColors = themeColors,
            onDismiss = { selectedStoreForDetails = null },
            onOpenDetails = {
                val storeToOpen = store
                selectedStoreForDetails = null
                viewModel.selectedStore = storeToOpen
                viewModel.navigateTo("STORE_DETAILS")
            }
        )
    }

    selectedPropertyForDetails?.let { prop ->
        PropertyQuickDetailsDialog(
            property = prop,
            context = context,
            themeColors = themeColors,
            onDismiss = { selectedPropertyForDetails = null }
        )
    }

    selectedJobForDetails?.let { job ->
        JobQuickDetailsDialog(
            job = job,
            context = context,
            themeColors = themeColors,
            onDismiss = { selectedJobForDetails = null },
            onApply = {
                val targetJob = job
                selectedJobForDetails = null
                showJobApplicationForJob = targetJob
            }
        )
    }

    showJobApplicationForJob?.let { job ->
        JobApplicationDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            jobId = job.id,
            jobTitle = job.title,
            companyName = job.companyName,
            onDismiss = { showJobApplicationForJob = null }
        )
    }
}
