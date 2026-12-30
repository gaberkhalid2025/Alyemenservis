package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AdminSettingsEntity
import com.example.data.models.RequestOfferEntity
import com.example.ui.dialogs.QuickServiceRequestDialog
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.TermsOfServiceScreen
import com.example.ui.screens.about.AboutAppScreenContent
import com.example.ui.screens.assistant.SmartAssistantDialogView
import com.example.ui.screens.home.ComingSoonServiceScreen
import com.example.ui.screens.home.UnifiedGlobalSearchScreen
import com.example.ui.screens.notifications.UserNotificationsScreen
import com.example.ui.screens.register.PasswordResetWaitingScreen
import com.example.ui.screens.urgent.UrgentOffersList
import com.example.ui.screens.urgent.UrgentRequestDetailsScreen
import com.example.utils.AdminSecurityManager
import com.example.utils.VisualThemePalette

@Composable
internal fun AppNavigatorSecondaryRoutesHost(
    activeScreen: String,
    viewModel: MainViewModel,
    settingsState: AdminSettingsEntity,
    adminRole: String,
    currentUserId: String,
    requestOffers: List<RequestOfferEntity>,
    isEn: Boolean,
    themeColors: VisualThemePalette
) {
    when (activeScreen) {
        AppScreens.CREATE_BOOKING -> {
            BackHandler { viewModel.goBack() }
            if (settingsState.emergencyFreezeOrders && adminRole !in listOf("OWNER", "ADMIN", "SUPERVISOR")) {
                PausedOrdersPlaceholder(
                    title = tr("⛔ تم تجميد استقبال الحجوزات الجديدة مؤقتاً", "⛔ New bookings are temporarily paused"),
                    subtitle = settingsState.chatDisabledAnnouncement,
                    themeColors = themeColors,
                    onBack = { viewModel.goBack() }
                )
            } else {
                val pId = viewModel.selectedProvider?.id
                    ?: viewModel.selectedStore?.id
                    ?: viewModel.selectedProperty?.id
                    ?: ""
                val pName = viewModel.selectedProvider?.name
                    ?: viewModel.selectedStore?.name
                    ?: viewModel.selectedProperty?.title
                    ?: ""
                val pService = viewModel.selectedProvider?.specialization?.ifBlank { viewModel.selectedProvider?.profession }
                    ?: viewModel.selectedStore?.categoryId
                    ?: viewModel.selectedProperty?.title
                    ?: ""
                CreateBookingScreen(
                    providerId = pId,
                    providerName = pName,
                    preselectedService = pService,
                    onBack = { viewModel.goBack() },
                    onBookingCreated = { booking ->
                        viewModel.createBooking(booking)
                        viewModel.navigateToScreen(AppScreens.BOOKINGS_VIEW)
                    }
                )
            }
        }
        AppScreens.URGENT_REQUEST_DETAILS -> UrgentRequestDetailsScreen(
            requestId = viewModel.selectedRequestId,
            viewModel = viewModel,
            themeColors = themeColors,
            onNavigateBack = { viewModel.goBack() },
            onNavigateToChat = { phoneOrId, name ->
                viewModel.openDirectChat(
                    targetUserId = phoneOrId,
                    targetUserName = name,
                    relatedEntityId = viewModel.selectedRequestId,
                    relatedEntityType = "URGENT_PROVIDER"
                )
            }
        )
        AppScreens.OFFERS_LIST -> {
            val instantRequestsList by viewModel.instantRequests.collectAsStateWithLifecycle()
            val targetRequestId = requestOffers.firstOrNull()?.requestId ?: viewModel.selectedRequestId
            val targetRequest = instantRequestsList.find { it.id == targetRequestId }
            val isRequestOwner = targetRequest != null && currentUserId.isNotBlank() && targetRequest.userId == currentUserId

            UrgentOffersList(
                offers = requestOffers,
                isOwner = isRequestOwner,
                themeColors = themeColors,
                modifier = Modifier.padding(14.dp),
                onAcceptOffer = { offer ->
                    val matchingReq = instantRequestsList.find { it.id == offer.requestId }
                    if (matchingReq != null) {
                        viewModel.instantRequestViewModel.acceptRequestOffer(matchingReq, offer)
                    } else {
                        viewModel.instantRequestViewModel.acceptOffer(
                            requestId = offer.requestId,
                            offerId = offer.id,
                            providerPhone = offer.technicianPhone
                        ) { success, msg ->
                            if (!msg.isNullOrBlank()) {
                                viewModel.triggerNotification(msg)
                            } else if (success) {
                                viewModel.triggerNotification(trText("✅ تم قبول العرض بنجاح", "✅ Offer accepted successfully", isEn))
                            }
                        }
                    }
                },
                onContactProvider = { offer ->
                    viewModel.openOrCreateChatChannel(
                        targetId = offer.technicianId.ifBlank { offer.technicianPhone },
                        targetType = "URGENT_PROVIDER",
                        targetName = offer.technicianName,
                        targetPhone = offer.technicianPhone,
                        relatedEntityId = offer.requestId,
                        relatedEntityType = "URGENT_PROVIDER"
                    ) {
                        viewModel.navigateToScreen(AppScreens.CHAT_DIRECT)
                    }
                }
            )
        }
        AppScreens.PASSWORD_RESET_WAITING -> {
            PasswordResetWaitingScreen(
                viewModel = viewModel,
                themeColors = themeColors,
                onBackClick = { viewModel.navigateToScreen(AppScreens.USER_BROWSE) }
            )
        }
        AppScreens.ABOUT_APP -> {
            AboutAppScreenContent(
                viewModel = viewModel,
                themeColors = themeColors,
                onBackClick = { viewModel.goBack() }
            )
        }
        AppScreens.PRIVACY_POLICY -> {
            PrivacyPolicyScreen(
                onBack = { viewModel.goBack() },
                themeColors = themeColors
            )
        }
        AppScreens.TERMS_OF_SERVICE -> {
            TermsOfServiceScreen(
                onBack = { viewModel.goBack() },
                themeColors = themeColors
            )
        }
        AppScreens.NOTIFICATIONS_VIEW -> {
            UserNotificationsScreen(
                viewModel = viewModel,
                themeColors = themeColors,
                onBack = { viewModel.goBack() }
            )
        }
        AppScreens.SMART_ASSISTANT -> {
            SmartAssistantDialogView(
                viewModel = viewModel,
                settings = settingsState,
                themeColors = themeColors,
                onDismiss = { viewModel.goBack() },
                onChatOpen = { viewModel.openSupportChat() },
                onRequestQuickService = {
                    viewModel.navigateToScreen(AppScreens.QUICK_SERVICE_REQUEST)
                },
                onNavigateToMap = {
                    viewModel.navigateToScreen(AppScreens.MAP_VIEW)
                }
            )
        }
        AppScreens.QUICK_SERVICE_REQUEST -> {
            if (settingsState.emergencyFreezeOrders && !AdminSecurityManager.isStaffRole(adminRole)) {
                PausedOrdersPlaceholder(
                    title = tr("⛔ تم تجميد استقبال الطلبات الجديدة مؤقتاً", "⛔ New requests are temporarily paused"),
                    subtitle = settingsState.chatDisabledAnnouncement,
                    themeColors = themeColors,
                    onBack = { viewModel.goBack() }
                )
            } else {
                QuickServiceRequestDialog(
                    viewModel = viewModel,
                    themeColors = themeColors,
                    onDismiss = { viewModel.goBack() },
                    onRequestCreated = { viewModel.navigateToScreen(AppScreens.ORDERS_VIEW) }
                )
            }
        }
        AppScreens.UNIFIED_SEARCH -> {
            UnifiedGlobalSearchScreen(
                viewModel = viewModel,
                themeColors = themeColors,
                onBackClick = { viewModel.goBack() }
            )
        }
        AppScreens.COMING_SOON_SERVICES -> {
            ComingSoonServiceScreen(
                serviceName = viewModel.comingSoonServiceName,
                viewModel = viewModel,
                themeColors = themeColors,
                onBackClick = { viewModel.goBack() }
            )
        }
        else -> {
            LaunchedEffect(activeScreen) {
                com.example.utils.SafeLog.warn("AppNavigator", "Unhandled screen route: $activeScreen")
            }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("الشاشة المعروضة: $activeScreen", color = Color.White, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun PausedOrdersPlaceholder(
    title: String,
    subtitle: String,
    themeColors: VisualThemePalette,
    onBack: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Text(title, color = Color(0xFFF59E0B), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))
            Text(subtitle, color = themeColors.textSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(14.dp))
            Button(onClick = onBack) { Text(appStrings.back) }
        }
    }
}
