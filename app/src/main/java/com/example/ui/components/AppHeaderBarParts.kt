package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.MainViewModel
import com.example.ui.appStrings
import com.example.ui.localizeCityName
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.TajawalFontFamily
import com.example.ui.tr
import com.example.utils.VisualThemePalette

@Composable
internal fun HeaderCityPickerPill(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    isEn: Boolean
) {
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
}

@Composable
internal fun HeaderOrdersPill(
    themeColors: VisualThemePalette,
    isEn: Boolean,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable { onClick() }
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
}

@Composable
internal fun resolveHeaderTitle(
    currentScreen: String,
    customAppName: String,
    isEn: Boolean
): String {
    val strings = appStrings
    return when (currentScreen) {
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
            if (customAppName.isBlank()) {
                tr("دليل خدمات اليمن", "Yemen Services Guide")
            } else if (isEn && customAppName.contains("خدمات اليمن")) {
                "Yemen Services Guide"
            } else {
                customAppName
            }
        }
    }
}
