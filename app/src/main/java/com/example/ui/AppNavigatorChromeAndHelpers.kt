package com.example.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.AdminSettingsEntity
import com.example.data.StoreEntity
import com.example.ui.components.FloatingIconsOverlay
import com.example.ui.dialogs.BackdoorLoginDialog
import com.example.ui.dialogs.RestoreAccountDialog
import com.example.ui.screens.notifications.UserNotificationsDialogView
import com.example.utils.AdminSecurityManager
import com.example.utils.ChatTypeResolver
import com.example.utils.VisualThemePalette

@Composable
internal fun AppNavigationRail(
    currentScreen: String,
    adminRole: String,
    settingsState: AdminSettingsEntity,
    themeColors: VisualThemePalette,
    viewModel: MainViewModel
) {
    val strings = appStrings
    NavigationRail(
        containerColor = themeColors.surface,
        contentColor = themeColors.textPrimary
    ) {
        Spacer(Modifier.height(12.dp))
        NavigationRailItem(
            selected = currentScreen == AppScreens.USER_BROWSE || currentScreen == AppScreens.HOME,
            onClick = { viewModel.navigateToScreen(AppScreens.USER_BROWSE) },
            icon = { Icon(Icons.Default.Home, contentDescription = strings.home) },
            label = { Text(strings.home, fontSize = 11.sp) }
        )
        if (settingsState.isMapFeatureEnabled && (settingsState.isMapsIconVisible || AdminSecurityManager.isStaffRole(adminRole))) {
            NavigationRailItem(
                selected = currentScreen == AppScreens.MAP_VIEW,
                onClick = { viewModel.navigateToScreen(AppScreens.MAP_VIEW) },
                icon = { Icon(Icons.Default.Map, contentDescription = strings.maps) },
                label = { Text(strings.maps, fontSize = 11.sp) }
            )
        }
        if (settingsState.showBookingsIcon && settingsState.isBookingsIconVisible) {
            NavigationRailItem(
                selected = currentScreen == AppScreens.BOOKINGS_VIEW,
                onClick = { viewModel.navigateTo("BOOKINGS_VIEW") },
                icon = { Icon(Icons.Default.DateRange, contentDescription = strings.bookings) },
                label = { Text(strings.bookings, fontSize = 11.sp) }
            )
        }
        if (settingsState.showInfoIcon) {
            NavigationRailItem(
                selected = currentScreen == AppScreens.ABOUT_APP,
                onClick = { viewModel.navigateToScreen(AppScreens.ABOUT_APP) },
                icon = { Icon(Icons.Default.Info, contentDescription = strings.aboutApp) },
                label = { Text(strings.aboutApp, fontSize = 11.sp) }
            )
        }
        if (settingsState.showLangIcon) {
            NavigationRailItem(
                selected = false,
                onClick = { viewModel.switchLanguage() },
                icon = { Icon(Icons.Default.Public, contentDescription = strings.changeLanguage) },
                label = { Text(strings.languageName, fontSize = 11.sp) }
            )
        }
        if (settingsState.showAdminIcon) {
            NavigationRailItem(
                selected = currentScreen == AppScreens.ADMIN_PANEL,
                onClick = { viewModel.navigateTo("ADMIN_PANEL") },
                icon = { Icon(Icons.Default.Lock, contentDescription = strings.adminPanel) },
                label = { Text(strings.adminPanel, fontSize = 11.sp) }
            )
        }
    }
}

@Composable
internal fun BoxScope.AppNavigatorOverlays(
    currentScreen: String,
    settingsState: AdminSettingsEntity,
    themeColors: VisualThemePalette,
    showRestoreAccountDialog: Boolean,
    showNotificationsDialog: Boolean,
    viewModel: MainViewModel
) {
    // ⚠️ SECURITY NOTICE: Backdoor dialog for debugging only.
    // Strictly disabled in production builds via BuildConfig.DEBUG check.
    val showBackdoorDialog by viewModel.showBackdoorDialog.collectAsStateWithLifecycle()
    if (BuildConfig.DEBUG && showBackdoorDialog) {
        BackdoorLoginDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { viewModel.dismissBackdoorDialog() }
        )
    }

    if (currentScreen == AppScreens.USER_BROWSE || currentScreen == AppScreens.HOME || currentScreen == AppScreens.FAVORITES_VIEW) {
        FloatingIconsOverlay(
            settings = settingsState,
            themeColors = themeColors,
            onAssistantClick = { viewModel.navigateToScreen(AppScreens.SMART_ASSISTANT) },
            onRequestServiceClick = { viewModel.navigateToScreen(AppScreens.QUICK_SERVICE_REQUEST) }
        )
    }

    if (showRestoreAccountDialog) {
        RestoreAccountDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { viewModel.toggleRestoreAccountDialog(false) }
        )
    }
    if (showNotificationsDialog) {
        UserNotificationsDialogView(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { viewModel.toggleNotificationsDialog(false) }
        )
    }
}

internal fun resolveHomeChatOpen(viewModel: MainViewModel, targetId: String, isEn: Boolean) {
    val foundProvider = viewModel.providers.value.find { it.id == targetId || it.phone == targetId }
    if (foundProvider != null) {
        viewModel.openDirectChat(
            targetUserId = foundProvider.id.ifBlank { foundProvider.phone },
            targetUserName = foundProvider.name,
            targetUserPhoto = foundProvider.profileImage,
            relatedEntityId = foundProvider.id,
            relatedEntityType = "PROVIDER"
        )
        return
    }
    val foundStore = viewModel.stores.value.find { it.id == targetId }
    if (foundStore != null) {
        val entityType = ChatTypeResolver.forStore(
            sectionId = foundStore.sectionId,
            categoryId = foundStore.categoryId,
            name = foundStore.name
        )
        viewModel.openDirectChat(
            targetUserId = foundStore.id,
            targetUserName = foundStore.name,
            targetUserPhoto = foundStore.logoImage.ifBlank { foundStore.coverImage },
            relatedEntityId = foundStore.id,
            relatedEntityType = entityType
        )
        return
    }
    val foundProp = viewModel.properties.value.find { it.id == targetId }
    if (foundProp != null) {
        viewModel.openDirectChat(
            targetUserId = foundProp.id.ifBlank { foundProp.phone },
            targetUserName = foundProp.title.ifBlank { foundProp.ownerName },
            targetUserPhoto = foundProp.images.firstOrNull() ?: "",
            relatedEntityId = foundProp.id,
            relatedEntityType = "PROPERTY"
        )
        return
    }
    if (targetId == "support_channel_id" || targetId == "admin_support") {
        viewModel.openSupportChat()
    } else {
        viewModel.openDirectChat(
            targetUserId = targetId,
            targetUserName = trText("مقدم الخدمة", "Service Provider", isEn),
            relatedEntityId = targetId,
            relatedEntityType = "PROVIDER"
        )
    }
}

internal fun MainViewModel.openProviderScreen(provider: ProviderEntity, targetScreen: String) {
    selectedProvider = provider
    selectedStore = null
    selectedProperty = null
    selectedJob = null
    navigateToScreen(targetScreen)
}

internal fun MainViewModel.openStoreScreen(store: StoreEntity, targetScreen: String) {
    selectedStore = store
    selectedProvider = null
    selectedProperty = null
    selectedJob = null
    navigateToScreen(targetScreen)
}

internal fun MainViewModel.openPropertyScreen(property: PropertyEntity, targetScreen: String) {
    selectedProperty = property
    selectedProvider = null
    selectedStore = null
    selectedJob = null
    navigateToScreen(targetScreen)
}
