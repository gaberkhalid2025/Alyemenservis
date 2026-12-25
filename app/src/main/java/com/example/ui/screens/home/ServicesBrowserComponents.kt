package com.example.ui.screens.home

import android.content.Intent
import com.example.ui.*
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CategoryEntity
import com.example.data.CityEntity
import com.example.data.ProviderEntity
import com.example.ui.components.ProviderListSkeleton
import com.example.utils.VisualThemePalette

@Composable
fun ServicesSearchBar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isFilterActive: Boolean,
    onFilterClick: () -> Unit,
    isSpeechSearchEnabled: Boolean,
    onVoiceClick: () -> Unit,
    themeColors: VisualThemePalette
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        border = BorderStroke(1.dp, if (isFilterActive) themeColors.accent else themeColors.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = tr("بحث", "Search"),
                tint = themeColors.accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                androidx.compose.foundation.text.BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    maxLines = 1,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = themeColors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_text_input"),
                    decorationBox = { innerTextField ->
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = appStrings.searchPlaceholder,
                                fontSize = 11.5.sp,
                                color = themeColors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                )
            }

            if (searchQuery.isNotEmpty()) {
                IconButton(
                    onClick = { onSearchQueryChange("") },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Clear, contentDescription = tr("مسح", "Clear"), tint = themeColors.textSecondary, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
            }

            // Microphone button for speech-to-text voice search
            IconButton(
                onClick = onVoiceClick,
                modifier = Modifier
                    .size(48.dp)
                    .background(themeColors.secondary.copy(alpha = 0.65f), CircleShape)
                    .testTag("voice_search_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = tr("بحث صوتي", "Voice Search"),
                    tint = themeColors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Integrated Filter Icon with badge indicator opening filter drawer (48dp touch target)
            Box(contentAlignment = Alignment.TopEnd) {
                IconButton(
                    onClick = onFilterClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("search_filter_btn")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isFilterActive) themeColors.accent else themeColors.secondary.copy(alpha = 0.75f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = appStrings.filter,
                            tint = if (isFilterActive) themeColors.scheme.onTertiary else themeColors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (isFilterActive) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp, end = 6.dp)
                            .size(9.dp)
                            .background(Color(0xFFEF4444), CircleShape)
                            .border(1.dp, themeColors.surface, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun ServicesCityTabs(
    activeCityId: String?,
    onCityClick: (String?) -> Unit,
    citiesList: List<CityEntity>,
    themeColors: VisualThemePalette
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        val isEn = isEnglish()
        Text(
            text = tr("🌍 اختر المدينة لعرض الخدمات المحلية:", "🌍 Select a city for local services:"),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = themeColors.textSecondary,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        Row(
            modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isAllSelected = activeCityId == null
            Surface(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable { onCityClick(null) }
                    .testTag("city_tab_all"),
                shape = RoundedCornerShape(20.dp),
                color = if (isAllSelected) themeColors.accent else themeColors.surface,
                border = BorderStroke(1.dp, if (isAllSelected) Color.Transparent else themeColors.border)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(
                        text = tr("🌍 كل المدن", "🌍 All Cities"),
                        color = if (isAllSelected) themeColors.scheme.onTertiary else themeColors.textPrimary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            citiesList.forEach { city ->
                val isSelected = activeCityId == city.id
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { onCityClick(city.id) }
                        .testTag("city_tab_${city.id}"),
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) themeColors.accent else themeColors.surface,
                    border = BorderStroke(1.dp, if (isSelected) Color.Transparent else themeColors.border)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(
                            text = if (isEn && city.nameEn.isNotBlank()) city.nameEn else localizeCityName(city.nameAr, isEn),
                            color = if (isSelected) themeColors.scheme.onTertiary else themeColors.textPrimary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

