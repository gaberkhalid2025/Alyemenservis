package com.example.ui.components

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.BorderStroke
import com.example.ui.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.MainViewModel
import com.example.utils.VisualThemePalette

@Composable
fun AppFooterBar(viewModel: MainViewModel, themeColors: VisualThemePalette, onInfoClick: () -> Unit) {
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val isEn = currentLang == "en"

    val footerBg = remember(settingsState.footerBgColorHex, themeColors.background) {
        val hex = settingsState.footerBgColorHex.trim()
        val isLegacyDefault = hex.isBlank() ||
            hex.equals("#115E59", ignoreCase = true) ||
            hex.equals("#0B1120", ignoreCase = true) ||
            hex.equals("#111810", ignoreCase = true)
        if (isLegacyDefault) {
            themeColors.background
        } else {
            try {
                Color(android.graphics.Color.parseColor(hex))
            } catch (_: Exception) {
                themeColors.background
            }
        }
    }

    val isBrightFooter = remember(footerBg) {
        val bgArgb = android.graphics.Color.argb(
            (footerBg.alpha * 255).toInt(),
            (footerBg.red * 255).toInt(),
            (footerBg.green * 255).toInt(),
            (footerBg.blue * 255).toInt()
        )
        val darkContrast = androidx.core.graphics.ColorUtils.calculateContrast(0xFF0F172A.toInt(), bgArgb)
        val lightContrast = androidx.core.graphics.ColorUtils.calculateContrast(0xFFFFFFFF.toInt(), bgArgb)
        darkContrast >= lightContrast
    }
    val hasCustomFooterBg = remember(settingsState.footerBgColorHex) {
        val hex = settingsState.footerBgColorHex.trim()
        hex.isNotBlank() &&
            !hex.equals("#115E59", ignoreCase = true) &&
            !hex.equals("#0B1120", ignoreCase = true) &&
            !hex.equals("#111810", ignoreCase = true)
    }
    val footerUnselectedLabel = when {
        isBrightFooter -> Color(0xFF0F172A)
        hasCustomFooterBg -> Color.White
        else -> themeColors.textPrimary
    }
    val footerSelectedLabel = when {
        isBrightFooter -> Color(0xFF0F172A)
        hasCustomFooterBg -> Color.White
        else -> themeColors.accent
    }
    val footerCenterTextColor = when {
        isBrightFooter -> Color(0xFF0F172A)
        hasCustomFooterBg -> Color.White
        else -> themeColors.accent
    }

    val orderedItems = remember(settingsState.footerItemsOrder) {
        settingsState.footerItemsOrder
            .split(",")
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf("INFO", "BOOKINGS", "TEXT", "LANG", "ADMIN") }
    }

    Surface(
        color = footerBg,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(themeColors.border.copy(alpha = 0.35f), themeColors.accent, themeColors.border.copy(alpha = 0.35f)))),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .testTag("app_footer_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            val bookings by viewModel.bookings.collectAsStateWithLifecycle()
            val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
            val providers by viewModel.providers.collectAsStateWithLifecycle()

            val activeStatuses = remember { setOf("PENDING", "UNDER_REVIEW", "ACCEPTED", "APPROVED", "IN_PROGRESS", "STARTED") }
            val cleanUserPhone = remember(currentUserPhone) { com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(currentUserPhone) }

            val matchingProvider = remember(providers, cleanUserPhone) {
                providers.find { com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanUserPhone && cleanUserPhone.isNotEmpty() }
            }

            val unreadCount = remember(bookings, cleanUserPhone, matchingProvider) {
                val custCount = bookings.count { b ->
                    com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(b.effectiveCustomerPhone) == cleanUserPhone && cleanUserPhone.isNotEmpty() && b.status.uppercase() in activeStatuses
                }
                val provCount = if (matchingProvider != null) {
                    bookings.count { b ->
                        b.providerId == matchingProvider.id && b.status.uppercase() in activeStatuses
                    }
                } else 0
                custCount + provCount
            }

            val bookingsVector = when (settingsState.bookingsIconType.uppercase()) {
                "STAR" -> Icons.Default.Star
                "FAVORITE" -> Icons.Default.Favorite
                "HOME" -> Icons.Default.Home
                else -> Icons.Default.DateRange
            }

            val adminVector = when (settingsState.adminIconType.uppercase()) {
                "SETTINGS", "GEAR" -> Icons.Default.Settings
                "KEY" -> Icons.Default.VpnKey
                "SHIELD" -> Icons.Default.Security
                else -> Icons.Default.Lock
            }
            val adminEmoji = when (settingsState.adminIconType.uppercase()) {
                "SETTINGS", "GEAR" -> "⚙️"
                "KEY" -> "🔑"
                "SHIELD" -> "🛡️"
                else -> settingsState.bottomAdminIcon.ifEmpty { "🔒" }
            }

            val (langEmoji, langVector) = when (settingsState.langIconType.uppercase()) {
                "TRANSLATE" -> "🔤" to Icons.Default.Translate
                "TEXT" -> (if (isEn) "AR" else "EN") to null
                else -> (settingsState.bottomLangIcon.ifEmpty { if (isEn) "🌐" else "EN" }) to Icons.Default.Public
            }

            val strings = appStrings
            orderedItems.forEach { slot ->
                when (slot) {
                    "INFO" -> if (settingsState.showInfoIcon) {
                        val isAbout = currentScreen == AppScreens.ABOUT_APP
                        Luxury3DNavIcon(
                            emojiIcon = settingsState.bottomInfoIcon.ifEmpty { "ℹ️" },
                            vectorIcon = Icons.Default.Info,
                            label = strings.aboutApp,
                            isSelected = isAbout,
                            iconSizeDp = settingsState.navIconSizeDp,
                            iconStyle = settingsState.topNavIconStyle,
                            unselectedLabelColor = footerUnselectedLabel,
                            selectedLabelColor = footerSelectedLabel,
                            modifier = Modifier.weight(1f),
                            onClick = { onInfoClick() }
                        )
                    }

                    "BOOKINGS" -> if (settingsState.showBookingsIcon && settingsState.isBookingsIconVisible) {
                        val isBookings = currentScreen == AppScreens.BOOKINGS_VIEW
                        Luxury3DNavIcon(
                            emojiIcon = settingsState.bottomBookingsIcon.ifEmpty { "📅" },
                            vectorIcon = bookingsVector,
                            label = strings.bookings,
                            isSelected = isBookings,
                            badgeCount = unreadCount,
                            iconSizeDp = settingsState.navIconSizeDp,
                            iconStyle = settingsState.topNavIconStyle,
                            unselectedLabelColor = footerUnselectedLabel,
                            selectedLabelColor = footerSelectedLabel,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.navigateTo("BOOKINGS_VIEW") }
                        )
                    }

                    "TEXT" -> if (settingsState.showFooterText) {
                        Box(
                            modifier = Modifier
                                .weight(1.1f)
                                .padding(horizontal = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (settingsState.footerMessage.startsWith("card_custom_") || settingsState.footerMessage.isBlank() || settingsState.footerMessage == "WAM2026") {
                                    val fallback = settingsState.customAppName.ifBlank { settingsState.appName.ifBlank { "دليل خدمات اليمن" } }
                                    if (isEn && (fallback.contains("خدمات اليمن") || fallback == "دليل خدمات اليمن")) "Yemen Services" else fallback
                                } else {
                                    settingsState.footerMessage
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = footerCenterTextColor,
                                letterSpacing = 0.5.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 96.dp)
                            )
                        }
                    }

                    "LANG" -> if (settingsState.showLangIcon) {
                        Luxury3DNavIcon(
                            emojiIcon = langEmoji,
                            vectorIcon = langVector,
                            label = if (isEn) "العربية" else "English",
                            isSelected = false,
                            iconSizeDp = settingsState.navIconSizeDp,
                            iconStyle = settingsState.topNavIconStyle,
                            unselectedLabelColor = footerUnselectedLabel,
                            selectedLabelColor = footerSelectedLabel,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                viewModel.switchLanguage()
                                viewModel.triggerNotification(
                                    if (isEn) "تم التحويل إلى اللغة العربية 🇾🇪" else "Language switched to English 🌐"
                                )
                            }
                        )
                    }

                    "ADMIN" -> if (settingsState.showAdminIcon) {
                        val isAdmin = currentScreen == AppScreens.ADMIN_PANEL
                        Luxury3DNavIcon(
                            emojiIcon = adminEmoji,
                            vectorIcon = adminVector,
                            label = strings.adminPanel,
                            isSelected = isAdmin,
                            iconSizeDp = settingsState.navIconSizeDp,
                            iconStyle = settingsState.topNavIconStyle,
                            unselectedLabelColor = footerUnselectedLabel,
                            selectedLabelColor = footerSelectedLabel,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.navigateTo("ADMIN_PANEL") }
                        )
                    }
                }
            }
        }
    }
}
