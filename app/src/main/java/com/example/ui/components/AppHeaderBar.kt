package com.example.ui.components

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.BorderStroke
import com.example.domain.canManageContent
import com.example.ui.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.MainViewModel
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.TajawalFontFamily
import com.example.utils.VisualThemePalette
import com.example.ui.dialogs.ThemeSelectionDialog

@Composable
fun AppHeaderBar(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onNotificationsClick: () -> Unit,
    onChatsClick: () -> Unit,
    chatReadTrigger: Int = 0,
    onMenuClick: () -> Unit
) {
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val allNotifications by viewModel.notifications.collectAsStateWithLifecycle()
    val userPhoneState by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val adminRoleState by viewModel.adminRole.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val chatChannels by viewModel.chatChannels.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val isEn = currentLang == "en"
    var showThemeDialog by remember { mutableStateOf(false) }

    val myProvider = providers.find { it.phone == currentUserPhone }

    val cleanUserId = currentUserId.trim()
    val cleanUserPhone = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(currentUserPhone)
    val isStaffRole = com.example.utils.AdminSecurityManager.isStaffRole(adminRoleState)
    val isAdminUser = cleanUserId == "admin" || isStaffRole

    val myChannels = remember(chatChannels, cleanUserId, cleanUserPhone, myProvider, isAdminUser) {
        if (isAdminUser) {
            chatChannels
        } else if (cleanUserId.isEmpty() && cleanUserPhone.isEmpty()) {
            emptyList()
        } else {
            chatChannels.filter { ch ->
                val isMyUser = cleanUserId.isNotEmpty() &&
                    (ch.participants.contains(cleanUserId) || ch.participantUids.contains(cleanUserId))
                val isMyPhone = cleanUserPhone.isNotEmpty() && (
                    com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(ch.targetPhone) == cleanUserPhone ||
                    ch.participants.any { com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(it) == cleanUserPhone }
                )
                val isMyProvider = myProvider != null && ch.participants.contains(myProvider.id)
                val isMySupport = ch.id.startsWith("support_") && (
                    isMyUser ||
                    isMyPhone ||
                    (cleanUserId.isNotEmpty() && ch.id == "support_$cleanUserId") ||
                    (cleanUserPhone.isNotEmpty() && ch.id == "support_$cleanUserPhone")
                )

                isMySupport || isMyUser || isMyPhone || isMyProvider
            }
        }
    }

    val headerContext = LocalContext.current
    val headerSp = remember(headerContext) { headerContext.getSharedPreferences("yemen_service_prefs", android.content.Context.MODE_PRIVATE) }
    val readNotificationIds by viewModel.readNotificationIds.collectAsStateWithLifecycle()
    
    // Calculate unread notifications count
    val filteredNotifs = remember(allNotifications, userPhoneState, adminRoleState, currentUserId) {
        val cleanPhone = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(userPhoneState)
        val uidClean = currentUserId.trim()
        allNotifications.filter { notif ->
            val targets = notif.targetValue
                .split(",", "،", ";", "|")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val isMyTarget = (cleanPhone.isNotEmpty() && (
                targets.any { com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(it) == cleanPhone || it == cleanPhone } ||
                notif.targetUserIds.any { com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(it) == cleanPhone || it.trim() == cleanPhone }
            )) || (uidClean.isNotEmpty() && (uidClean in targets || uidClean in notif.targetUserIds))

            // Filter sensitive notifications (password recovery, private orders)
            val isSensitive = notif.title.contains("كلمة مرور") || notif.message.contains("كلمة المرور") || notif.title.contains("استعادة") || notif.title.contains("طلب عاجل")
            if (isSensitive) {
                if (!isStaffRole && !isMyTarget) return@filter false
            }

            when (notif.targetType) {
                "ALL" -> notif.targetAudience != "ADMIN_ONLY"
                "USER", "PROVIDER" -> notif.targetValue.isEmpty() || isMyTarget
                "SUPERVISOR", "ADMIN_ONLY" -> isStaffRole
                else -> false
            }
        }
    }
    val unreadNotifCount = remember(filteredNotifs, readNotificationIds) {
        if (filteredNotifs.isEmpty()) 0 else filteredNotifs.count { it.id !in readNotificationIds }
    }

    // Calculate unread chats count (تفضيل unreadCount من ChatChannel أولاً ثم fallback لـ SharedPreferences)
    val unreadChatsCount = remember(myChannels, chatChannels, headerSp, chatReadTrigger, currentUserId, myProvider) {
        if (myChannels.isEmpty()) 0 else myChannels.count { ch ->
            val channelUnread = ch.unreadCount[currentUserId] ?: 0
            if (channelUnread > 0) {
                true
            } else {
                val lastMsg = ch.messages.lastOrNull()
                if (lastMsg == null) {
                    false
                } else {
                    val isMe = lastMsg.senderId == currentUserId || (myProvider != null && lastMsg.senderId == myProvider.id)
                    val readTime = headerSp.getLong("chat_read_${ch.id}", 0L)
                    !isMe && lastMsg.timestamp > readTime
                }
            }
        }
    }

    val showBackButton = currentScreen != AppScreens.USER_BROWSE && currentScreen != AppScreens.HOME

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(themeColors.background.copy(alpha = 0.96f))
            .statusBarsPadding()
            .testTag("app_header_bar")
    ) {
        // Row 1: Top Bar with Location, Back, Title, and "طلباتي" Far End Action Button
        if (!settingsState.hideTopHeaderBar) {
            Surface(
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = { viewModel.goBack() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("header_back_btn")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(themeColors.surface, CircleShape)
                                    .border(1.dp, themeColors.border, CircleShape)
                                    .shadow(2.dp, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = appStrings.back,
                                    tint = themeColors.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    } else {
                        // Location Pill (صنعاء ▾) with active Yemeni Cities DropdownMenu
                        val citiesList by viewModel.cities.collectAsStateWithLifecycle()
                        val selectedCityName by viewModel.homeViewModel.selectedCityName.collectAsStateWithLifecycle()
                        val activeCityId by viewModel.filterCityId.collectAsStateWithLifecycle()
                        var showCityMenu by remember { mutableStateOf(false) }
                        val displayCityLabel = remember(selectedCityName, activeCityId, citiesList, isEn) {
                            when {
                                activeCityId.isNullOrBlank() || activeCityId == "ALL" -> {
                                    if (selectedCityName.isBlank()) {
                                        if (isEn) "All" else "الكل"
                                    } else {
                                        localizeCityName(selectedCityName, isEn)
                                    }
                                }
                                else -> {
                                    val cityObj = citiesList.firstOrNull { it.id == activeCityId }
                                    if (cityObj != null) {
                                        if (isEn && cityObj.nameEn.isNotBlank()) cityObj.nameEn else localizeCityName(cityObj.nameAr, isEn)
                                    } else {
                                        localizeCityName(selectedCityName.ifBlank { activeCityId.orEmpty() }, isEn)
                                    }
                                }
                            }
                        }

                        Box {
                            Surface(
                                onClick = { showCityMenu = true },
                                shape = RoundedCornerShape(999.dp),
                                color = themeColors.surface,
                                border = BorderStroke(1.dp, themeColors.border),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("header_city_picker_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.LocationOn, null, tint = themeColors.accent, modifier = Modifier.size(13.dp))
                                    Text(
                                        displayCityLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = TajawalFontFamily,
                                        color = themeColors.textPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 86.dp)
                                    )
                                    Icon(Icons.Default.KeyboardArrowDown, null, tint = themeColors.textSecondary, modifier = Modifier.size(13.dp))
                                }
                            }

                            DropdownMenu(
                                expanded = showCityMenu,
                                onDismissRequest = { showCityMenu = false },
                                containerColor = themeColors.surface
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            tr("🇾🇪 كل المدن والمحافظات", "🇾🇪 All Cities & Governorates"),
                                            color = themeColors.accent,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    },
                                    onClick = {
                                        viewModel.homeViewModel.setCityFilter(null)
                                        viewModel.homeViewModel.selectYemeniCity("صنعاء")
                                        showCityMenu = false
                                    }
                                )
                                com.example.domain.YemenCities.list.forEach { gov ->
                                    DropdownMenuItem(
                                        text = { Text(localizeCityName(gov, isEn), color = themeColors.textPrimary, fontSize = 12.sp) },
                                        onClick = {
                                            val matchedCity = citiesList.firstOrNull {
                                                it.nameAr.contains(gov, ignoreCase = true) || gov.contains(it.nameAr, ignoreCase = true)
                                            }
                                            viewModel.homeViewModel.setCityFilter(matchedCity?.id ?: gov)
                                            viewModel.homeViewModel.selectYemeniCity(gov)
                                            showCityMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                    }

                    val strings = appStrings
                    val titleText = when (currentScreen) {
                        "REGISTER_FORM" -> strings.join
                        "ADMIN_PANEL" -> strings.adminPanel
                        "ABOUT_APP" -> strings.aboutApp
                        "BOOKINGS_VIEW" -> strings.bookings
                        "MAP_VIEW" -> strings.maps
                        "ORDERS_VIEW" -> if (isEn) "My Orders" else "طلباتي"
                        "NOTIFICATIONS_VIEW" -> strings.alerts
                        "CHAT_LIST", "CHAT_DIRECT" -> strings.chats
                        "UNIFIED_SEARCH" -> if (isEn) "Search" else "البحث"
                        else -> {
                            val rawTitle = settingsState.customAppName
                            if (rawTitle.isBlank()) {
                                tr("دليل خدمات اليمن", "Yemen Services Guide")
                            } else if (isEn && rawTitle.contains("خدمات اليمن")) {
                                "Yemen Services Guide"
                            } else {
                                rawTitle
                            }
                        }
                    }

                    Text(
                        text = titleText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = CairoFontFamily,
                        color = themeColors.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    // 3D Theme Palette Button (Matching Screenshot 2 & 3)
                    IconButton(
                        onClick = { showThemeDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("header_theme_btn")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .shadow(elevation = 4.dp, shape = CircleShape)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(themeColors.secondary, themeColors.surface))
                                )
                                .border(1.dp, themeColors.border, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = tr("مظهر التطبيق والثيمات 3D", "App Themes 3D"),
                                tint = themeColors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Far End Action Button: "طلباتي" (My Orders) metallic pill button (36dp visual inside 48dp touch target)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { viewModel.navigateTo("ORDERS_VIEW") }
                            .testTag("header_orders_btn")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.85f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier.height(36.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(Brush.horizontalGradient(listOf(themeColors.primary, themeColors.accent)))
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.Assignment, contentDescription = tr("طلباتي", "My Orders"), tint = themeColors.scheme.onPrimary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (isEn) "Orders" else "طلباتي",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = CairoFontFamily,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    color = themeColors.scheme.onPrimary
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.width(2.dp))

                    // Refresh Button
                    val isRefreshingHeader by viewModel.isRefreshing.collectAsStateWithLifecycle()
                    IconButton(
                        onClick = { viewModel.refreshData(showNotification = true) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("header_refresh_btn")
                    ) {
                        if (isRefreshingHeader) {
                            CircularProgressIndicator(color = themeColors.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = strings.refresh, tint = themeColors.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // Row 2: Navigation Items (Exact 5 Navigation Icons in Theme-Reactive Container)
        Surface(
            color = themeColors.surface.copy(alpha = 0.94f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 3.dp),
            shape = RoundedCornerShape(20.dp),
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, themeColors.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // 1. الرئيسية
                val isBrowse = currentScreen == AppScreens.USER_BROWSE || currentScreen == "HOME"
                Luxury3DNavIcon(
                    emojiIcon = "🏠",
                    vectorIcon = Icons.Default.Home,
                    label = if (isEn) "Home" else "الرئيسية",
                    isSelected = isBrowse,
                    iconSizeDp = settingsState.navIconSizeDp,
                    iconStyle = settingsState.topNavIconStyle,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.navigateToScreen(AppScreens.USER_BROWSE) }
                )

                // 2. الخرائط (خاضع لإعدادات المالك والإدارة)
                val showMapsNav = settingsState.isMapFeatureEnabled &&
                    (settingsState.isMapsIconVisible || isStaffRole)
                if (showMapsNav) {
                    val isMap = currentScreen == AppScreens.MAP_VIEW
                    Luxury3DNavIcon(
                        emojiIcon = settingsState.topMapsIcon.ifEmpty { "🗺️" },
                        vectorIcon = Icons.Default.Map,
                        label = if (isEn) "Maps" else "الخرائط",
                        isSelected = isMap,
                        iconSizeDp = settingsState.navIconSizeDp,
                        iconStyle = settingsState.topNavIconStyle,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.navigateToScreen(AppScreens.MAP_VIEW) }
                    )
                }

                // 3. الانضمام
                val isJoin = currentScreen == AppScreens.REGISTER_FORM || currentScreen == AppScreens.JOIN_REQUEST_STATUS
                Luxury3DNavIcon(
                    emojiIcon = "👤",
                    vectorIcon = Icons.Default.Person,
                    label = if (isEn) "Join" else "الانضمام",
                    isSelected = isJoin,
                    iconSizeDp = settingsState.navIconSizeDp,
                    iconStyle = settingsState.topNavIconStyle,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.setTargetRegistrationType(null)
                        viewModel.navigateToScreen(AppScreens.REGISTER_FORM)
                    }
                )

                // 4. الإشعارات
                val isNotifScreen = currentScreen == AppScreens.NOTIFICATIONS_VIEW
                Luxury3DNavIcon(
                    emojiIcon = "🔔",
                    vectorIcon = Icons.Default.Notifications,
                    label = if (isEn) "Alerts" else "الإشعارات",
                    isSelected = isNotifScreen,
                    badgeCount = unreadNotifCount,
                    iconSizeDp = settingsState.navIconSizeDp,
                    iconStyle = settingsState.topNavIconStyle,
                    modifier = Modifier.weight(1f),
                    onClick = { onNotificationsClick() }
                )

                // 5. المحادثات
                val isChatsScreen = currentScreen == AppScreens.CHAT_LIST || currentScreen == AppScreens.CHAT_DIRECT
                Luxury3DNavIcon(
                    emojiIcon = "✉️",
                    vectorIcon = Icons.Default.Email,
                    label = if (isEn) "Chats" else "المحادثات",
                    isSelected = isChatsScreen,
                    badgeCount = unreadChatsCount,
                    iconSizeDp = settingsState.navIconSizeDp,
                    iconStyle = settingsState.topNavIconStyle,
                    modifier = Modifier.weight(1f),
                    onClick = { onChatsClick() }
                )
            }
        }

        if (showThemeDialog) {
            ThemeSelectionDialog(
                currentThemeId = settingsState.activeThemeId,
                themeColors = themeColors,
                onDismiss = { showThemeDialog = false },
                onSelectTheme = { selectedThemeId ->
                    viewModel.settingsViewModel.updateTheme(selectedThemeId)
                    showThemeDialog = false
                }
            )
        }
    }
}
