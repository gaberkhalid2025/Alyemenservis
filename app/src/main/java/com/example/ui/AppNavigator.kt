package com.example.ui

import androidx.activity.result.ActivityResultLauncher
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.components.AppFooterBar
import com.example.ui.components.AppHeaderBar
import com.example.ui.components.MaintenanceSplashView
import com.example.ui.screens.admin.AdminPanelLayout
import com.example.ui.screens.bookings.BookingsScreenLayout
import com.example.ui.screens.bookings.InstantRequestsScreen
import com.example.ui.screens.bookings.OrdersScreenLayout
import com.example.ui.screens.chat.ChatListScreen
import com.example.ui.screens.chat.ChatScreen
import com.example.ui.screens.entities.CategoriesScreen
import com.example.ui.screens.entities.DynamicPolymorphicProfileScreen
import com.example.ui.screens.entities.MedicalCentersScreen
import com.example.ui.screens.entities.PropertiesScreen
import com.example.ui.screens.entities.RestaurantsScreen
import com.example.ui.screens.entities.StoresScreen
import com.example.ui.screens.home.FavoritesScreenLayout
import com.example.ui.screens.home.ServicesBrowserLayout
import com.example.ui.screens.map.MapScreen
import com.example.ui.screens.register.RegisterScreen
import com.example.ui.screens.status.StatusScreen
import com.example.utils.AdminSecurityManager
import com.example.utils.ChatTypeResolver
import com.example.utils.VisualThemePalette

@Composable
fun AppNavigator(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    permissionLauncher: ActivityResultLauncher<Array<String>>? = null,
    locationPermissions: Array<String> = emptyArray()
) {
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserName by viewModel.currentUserName.collectAsStateWithLifecycle()
    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val isEn = currentLang == "en"

    val showNotificationsDialog by viewModel.showNotificationsDialog.collectAsStateWithLifecycle()
    val showRestoreAccountDialog by viewModel.showRestoreAccountDialog.collectAsStateWithLifecycle()

    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val properties by viewModel.properties.collectAsStateWithLifecycle()
    val jobs by viewModel.jobs.collectAsStateWithLifecycle()
    val requestOffers by viewModel.requestOffers.collectAsStateWithLifecycle()
    val joinRequestPhone by viewModel.joinRequestPhone.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()

    val isAllowedDuringMaintenance = settingsState.adminBypassActive && AdminSecurityManager.isStaffRole(adminRole)
    if (settingsState.isMaintenanceActive && !isAllowedDuringMaintenance) {
        MaintenanceSplashView(settingsState = settingsState, themeColors = themeColors, viewModel = viewModel)
        return
    }

    val showBottomBar = ScreenRoutes.showBottomBar(currentScreen, adminRole)
    val isFullBleedScreen = currentScreen == AppScreens.CHAT_DIRECT || currentScreen == AppScreens.MAP_VIEW || currentScreen == AppScreens.SMART_ASSISTANT

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideLayout = maxWidth >= 600.dp

        Scaffold(
            topBar = {
                if (ScreenRoutes.showTopBar(currentScreen, adminRole)) {
                    AppHeaderBar(
                        viewModel = viewModel,
                        themeColors = themeColors,
                        onNotificationsClick = { viewModel.navigateToScreen(AppScreens.NOTIFICATIONS_VIEW) },
                        onChatsClick = { viewModel.navigateToScreen(AppScreens.CHAT_LIST) },
                        onMenuClick = { viewModel.toggleRestoreAccountDialog(true) }
                    )
                }
            },
            bottomBar = {
                if (showBottomBar && !isWideLayout) {
                    AppFooterBar(
                        viewModel = viewModel,
                        themeColors = themeColors,
                        onInfoClick = { viewModel.navigateToScreen(AppScreens.ABOUT_APP) }
                    )
                }
            },
            contentWindowInsets = if (isFullBleedScreen) {
                WindowInsets(0, 0, 0, 0)
            } else {
                ScaffoldDefaults.contentWindowInsets
            },
            containerColor = themeColors.background
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (isFullBleedScreen) PaddingValues(0.dp) else innerPadding)
            ) {
                if (showBottomBar && isWideLayout) {
                    AppNavigationRail(
                        currentScreen = currentScreen,
                        adminRole = adminRole,
                        settingsState = settingsState,
                        themeColors = themeColors,
                        viewModel = viewModel
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = if (!isFullBleedScreen && currentScreen != AppScreens.ADMIN_PANEL) Alignment.TopCenter else Alignment.TopStart
                ) {
                    Box(
                        modifier = if (!isFullBleedScreen && currentScreen != AppScreens.ADMIN_PANEL) {
                            Modifier.fillMaxHeight().widthIn(max = 900.dp).fillMaxWidth()
                        } else {
                            Modifier.fillMaxSize()
                        }
                    ) {
                        AnimatedContent(
                            targetState = currentScreen,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(120))
                            },
                            label = "main_nav_transition"
                        ) { activeScreen ->
                            when (activeScreen) {
                                AppScreens.USER_BROWSE, AppScreens.HOME -> {
                                    var activeSectionIdForCreation by remember { mutableStateOf("") }
                                    var preselectedRegistrationType by remember { mutableStateOf("") }
                                    ServicesBrowserLayout(
                                        viewModel = viewModel,
                                        themeColors = themeColors,
                                        activeSectionIdForCreation = activeSectionIdForCreation,
                                        onActiveSectionIdForCreationChange = { activeSectionIdForCreation = it },
                                        preselectedRegistrationType = preselectedRegistrationType,
                                        onPreselectedRegistrationTypeChange = { preselectedRegistrationType = it },
                                        onChatOpen = { targetId -> resolveHomeChatOpen(viewModel, targetId, isEn) }
                                    )
                                }
                                AppScreens.ADMIN_PANEL -> AdminPanelLayout(viewModel = viewModel, themeColors = themeColors)
                                AppScreens.OWNER_PANEL, AppScreens.PRODUCTS_MGMT_VIEW, AppScreens.PRICE_MGMT_VIEW, AppScreens.OFFERS_MGMT_VIEW, AppScreens.GALLERY_MGMT_VIEW -> {
                                    OwnerRoutesHost(
                                        activeScreen = activeScreen,
                                        viewModel = viewModel,
                                        stores = stores,
                                        providers = providers,
                                        properties = properties,
                                        jobs = jobs,
                                        joinRequestPhone = joinRequestPhone,
                                        currentUserPhone = currentUserPhone,
                                        currentUserId = currentUserId,
                                        currentUserName = currentUserName,
                                        themeColors = themeColors
                                    )
                                }
                                AppScreens.STATUS_VIEW -> StatusScreen(viewModel = viewModel, themeColors = themeColors)
                                AppScreens.CATEGORIES_VIEW -> CategoriesScreen(
                                    viewModel = viewModel,
                                    themeColors = themeColors,
                                    onCategoryClick = { cat -> viewModel.selectCategory(cat); viewModel.navigateToScreen(AppScreens.USER_BROWSE) }
                                )
                                AppScreens.STORES_VIEW -> StoresScreen(
                                    viewModel = viewModel,
                                    themeColors = themeColors,
                                    onStoreClick = { viewModel.openStoreScreen(it, AppScreens.STORE_DETAILS) },
                                    onChatClick = { store ->
                                        viewModel.openDirectChat(
                                            targetUserId = store.id,
                                            targetUserName = store.name,
                                            targetUserPhoto = store.logoImage.ifBlank { store.coverImage },
                                            relatedEntityId = store.id,
                                            relatedEntityType = ChatTypeResolver.forStore(
                                                sectionId = store.sectionId,
                                                categoryId = store.categoryId,
                                                name = store.name
                                            )
                                        )
                                    },
                                    onRequestServiceClick = { viewModel.openStoreScreen(it, AppScreens.STORE_DETAILS) }
                                )
                                AppScreens.MEDICAL_VIEW -> MedicalCentersScreen(
                                    viewModel = viewModel,
                                    themeColors = themeColors,
                                    onMedicalCenterClick = { viewModel.openProviderScreen(it, AppScreens.PROVIDER_DETAILS) },
                                    onChatClick = { med ->
                                        viewModel.openDirectChat(
                                            targetUserId = med.id.ifBlank { med.phone },
                                            targetUserName = med.name,
                                            targetUserPhoto = med.profileImage,
                                            relatedEntityId = med.id,
                                            relatedEntityType = "MEDICAL"
                                        )
                                    },
                                    onBookAppointmentClick = { viewModel.openProviderScreen(it, AppScreens.CREATE_BOOKING) },
                                    onMedicalStoreClick = { viewModel.openStoreScreen(it, AppScreens.STORE_DETAILS) },
                                    onMedicalStoreChatClick = { medStore ->
                                        viewModel.openDirectChat(
                                            targetUserId = medStore.id,
                                            targetUserName = medStore.name,
                                            targetUserPhoto = medStore.logoImage.ifBlank { medStore.coverImage },
                                            relatedEntityId = medStore.id,
                                            relatedEntityType = "MEDICAL"
                                        )
                                    }
                                )
                                AppScreens.RESTAURANTS_VIEW -> RestaurantsScreen(
                                    viewModel = viewModel,
                                    themeColors = themeColors,
                                    onRestaurantClick = { viewModel.openStoreScreen(it, AppScreens.STORE_DETAILS) },
                                    onChatClick = { rest ->
                                        viewModel.openDirectChat(
                                            targetUserId = rest.id,
                                            targetUserName = rest.name,
                                            targetUserPhoto = rest.logoImage.ifBlank { rest.coverImage },
                                            relatedEntityId = rest.id,
                                            relatedEntityType = "RESTAURANT"
                                        )
                                    },
                                    onOrderMealClick = { viewModel.openStoreScreen(it, AppScreens.STORE_DETAILS) }
                                )
                                AppScreens.PROPERTIES_VIEW -> PropertiesScreen(
                                    viewModel = viewModel,
                                    themeColors = themeColors,
                                    onPropertyClick = { viewModel.openPropertyScreen(it, AppScreens.PROPERTY_DETAILS) },
                                    onChatClick = { prop ->
                                        viewModel.openDirectChat(
                                            targetUserId = prop.id.ifBlank { prop.phone },
                                            targetUserName = prop.title.ifBlank { prop.ownerName },
                                            targetUserPhoto = prop.images.firstOrNull() ?: "",
                                            relatedEntityId = prop.id,
                                            relatedEntityType = "PROPERTY"
                                        )
                                    },
                                    onRequestInspectionClick = { viewModel.openPropertyScreen(it, AppScreens.CREATE_BOOKING) }
                                )
                                AppScreens.CHAT_LIST -> ChatListScreen(
                                    currentUserId = currentUserId,
                                    currentUserName = currentUserName,
                                    themeColors = themeColors,
                                    onChannelClick = { ch ->
                                        viewModel.targetChatChannelId = ch.id
                                        val otherId = ch.participants.firstOrNull { it != currentUserId } ?: ch.targetPhone
                                        viewModel.targetChatUserId = otherId
                                        viewModel.targetChatUserName = ch.participantNames[otherId] ?: ch.title.ifBlank { trText("محادثة", "Chat", isEn) }
                                        viewModel.targetChatUserPhoto = ch.participantPhotos[otherId] ?: ch.groupAvatarUrl
                                        viewModel.targetChatRelatedEntityId = ch.relatedEntityId
                                        viewModel.targetChatRelatedEntityType = ch.relatedEntityType
                                        viewModel.navigateToScreen(AppScreens.CHAT_DIRECT)
                                    },
                                    onBackClick = { viewModel.goBack() },
                                    onStartSupportChat = { viewModel.openSupportChat() }
                                )
                                AppScreens.CHAT_DIRECT -> ChatScreen(
                                    currentUserId = currentUserId,
                                    currentUserName = currentUserName,
                                    themeColors = themeColors,
                                    channelId = viewModel.targetChatChannelId,
                                    targetUserId = viewModel.targetChatUserId,
                                    targetUserName = viewModel.targetChatUserName,
                                    targetUserPhoto = viewModel.targetChatUserPhoto,
                                    relatedEntityId = viewModel.targetChatRelatedEntityId,
                                    relatedEntityType = viewModel.targetChatRelatedEntityType,
                                    showClientIdentityToProviders = viewModel.settings.value.showClientIdentityToProviders,
                                    onOpenLocationInApp = { lat, lng, label, startNav ->
                                        viewModel.openInAppMap(latitude = lat, longitude = lng, label = label, startNavigation = startNav)
                                    },
                                    onBackClick = {
                                        viewModel.targetChatChannelId = null
                                        viewModel.targetChatUserId = null
                                        viewModel.targetChatUserName = null
                                        viewModel.targetChatUserPhoto = null
                                        viewModel.targetChatRelatedEntityId = null
                                        viewModel.targetChatRelatedEntityType = null
                                        viewModel.goBack()
                                    }
                                )
                                AppScreens.DYNAMIC_PROFILE, AppScreens.OWNER_PROFILE_VIEW, AppScreens.PROVIDER_DETAILS, AppScreens.STORE_DETAILS, AppScreens.PROPERTY_DETAILS -> DynamicPolymorphicProfileScreen(
                                    provider = viewModel.selectedProvider,
                                    store = viewModel.selectedStore,
                                    property = viewModel.selectedProperty,
                                    job = viewModel.selectedJob,
                                    viewModel = viewModel,
                                    themeColors = themeColors,
                                    onBackClick = { viewModel.goBack() },
                                    onOpenChat = { channelId ->
                                        viewModel.targetChatChannelId = channelId
                                        viewModel.navigateToScreen(AppScreens.CHAT_DIRECT)
                                    },
                                    onRequestBooking = { viewModel.navigateToScreen(AppScreens.CREATE_BOOKING) },
                                    onOrderProduct = { viewModel.navigateToScreen(AppScreens.CREATE_BOOKING) }
                                )
                                AppScreens.BOOKINGS_VIEW -> BookingsScreenLayout(viewModel = viewModel, themeColors = themeColors)
                                AppScreens.INSTANT_REQUESTS_VIEW -> InstantRequestsScreen(viewModel = viewModel, themeColors = themeColors)
                                AppScreens.ORDERS_VIEW -> OrdersScreenLayout(viewModel = viewModel, themeColors = themeColors, onRequestQuickService = { viewModel.navigateToScreen(AppScreens.QUICK_SERVICE_REQUEST) })
                                AppScreens.MAP_VIEW -> MapScreen(
                                    viewModel = viewModel,
                                    onBackClick = { viewModel.goBack() },
                                    onOpenProviderDetails = { viewModel.openProviderScreen(it, AppScreens.PROVIDER_DETAILS) },
                                    onOpenStoreDetails = { viewModel.openStoreScreen(it, AppScreens.STORE_DETAILS) },
                                    onOpenPropertyDetails = { viewModel.openPropertyScreen(it, AppScreens.PROPERTY_DETAILS) },
                                    onRequestBooking = { entity ->
                                        when (entity) {
                                            is ProviderEntity -> viewModel.openProviderScreen(entity, AppScreens.CREATE_BOOKING)
                                            is StoreEntity -> viewModel.openStoreScreen(entity, AppScreens.CREATE_BOOKING)
                                            is PropertyEntity -> viewModel.openPropertyScreen(entity, AppScreens.CREATE_BOOKING)
                                        }
                                    }
                                )
                                AppScreens.FAVORITES_VIEW -> FavoritesScreenLayout(
                                    viewModel = viewModel,
                                    themeColors = themeColors,
                                    onBackClick = { viewModel.goBack() },
                                    onOpenProviderDetails = { viewModel.openProviderScreen(it, AppScreens.PROVIDER_DETAILS) },
                                    onOpenStoreDetails = { viewModel.openStoreScreen(it, AppScreens.STORE_DETAILS) },
                                    onOpenPropertyDetails = { viewModel.openPropertyScreen(it, AppScreens.PROPERTY_DETAILS) }
                                )
                                AppScreens.REGISTER_FORM, AppScreens.JOIN_REQUEST_STATUS, "TECHNICIAN_DASHBOARD", "STORE_DASHBOARD", "MALL_DASHBOARD", "RESTAURANT_DASHBOARD", "MEDICAL_DASHBOARD", "PROPERTY_DASHBOARD", "JOB_POSTER_DASHBOARD", "CLIENT_DASHBOARD", "DASHBOARD" -> {
                                    val roleFromRoute = if (activeScreen.endsWith("_DASHBOARD")) activeScreen else null
                                    RegisterScreen(
                                        viewModel = viewModel,
                                        themeColors = themeColors,
                                        onBackClick = { viewModel.goBack() },
                                        preferredRole = roleFromRoute
                                    )
                                }
                                else -> AppNavigatorSecondaryRoutesHost(
                                    activeScreen = activeScreen,
                                    viewModel = viewModel,
                                    settingsState = settingsState,
                                    adminRole = adminRole,
                                    currentUserId = currentUserId,
                                    requestOffers = requestOffers,
                                    isEn = isEn,
                                    themeColors = themeColors
                                )
                            }
                        }

                        AppNavigatorOverlays(
                            currentScreen = currentScreen,
                            settingsState = settingsState,
                            themeColors = themeColors,
                            showRestoreAccountDialog = showRestoreAccountDialog,
                            showNotificationsDialog = showNotificationsDialog,
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }
}
