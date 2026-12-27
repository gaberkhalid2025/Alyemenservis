@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.example.ui.screens.map.components

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.VisualThemePalette

/**
 * 🔍 MapFilterBar (Top Search Bar Capsule)
 * Glassmorphism capsule pinned at top center:
 * - Search icon + Voice assistant + Placeholder "ابحث عن شارع، متجر، جولة، أو تقاطع..." + Hidden Filter Icon
 * - Categories & Governorates appear only upon clicking the filter icon as a sleek popup menu that closes upon selection.
 * - Absolutely NOTHING rendered underneath the capsule to maintain 90% clean map view.
 */
@Composable
fun MapFilterBar(
    selectedCategory: String,
    onCategorySelected: (String) -> Unit,
    selectedCity: String,
    onCitySelected: (String) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit = {},
    onVoiceSearchClick: () -> Unit = {},
    onSearchExecute: (String) -> Unit = {},
    isTilesDownloaded: Boolean = false,
    onDownloadMapsClick: () -> Unit = {},
    onDiagnosticsClick: () -> Unit = {},
    focusTick: Int = 0
) {
    var showFilterDialog by remember { mutableStateOf(false) }
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }

    LaunchedEffect(focusTick) {
        if (focusTick > 0) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val categories = remember {
        listOf(
            Triple("ALL", "كل الفئات 🌐", "🌐"),
            Triple("PROVIDERS", "فنيين 👷", "👷"),
            Triple("STORES", "متاجر ومحلات 🏪", "🏪"),
            Triple("MALLS", "مراكز تجارية ومولات 🏬", "🏬"),
            Triple("RESTAURANTS", "مطاعم وكافيهات 🍔", "🍔"),
            Triple("MEDICAL", "مراكز طبية 🏥", "🏥"),
            Triple("PROPERTIES", "عقارات 🏠", "🏠"),
            Triple("DELIVERY", "توصيل سريع 🛵", "🛵")
        )
    }

    val governorates = remember {
        listOf("الكل", "صنعاء", "عدن", "تعز", "الحديدة", "إب", "حضرموت (المكلا)", "مأرب", "ذمار")
    }

    val isFilterActive = selectedCategory != "ALL" || selectedCity != "الكل"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // [نظام خرائط وملاحة عالمي - ملكنا] كبسولة البحث الزجاجية بنظام الأزرق الملكي
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = themeColors.surface.copy(alpha = 0.96f),
            border = BorderStroke(1.1.dp, themeColors.border.copy(alpha = 0.72f)),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Back Button
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("map_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "رجوع",
                        tint = themeColors.textPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                // Search Icon (الحفاظ على الأيقونة كما هي مع تفعيل النقر للبحث الفوري)
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "بحث",
                    tint = themeColors.accent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(19.dp)
                        .clickable {
                            keyboardController?.hide()
                            onSearchExecute(searchQuery)
                        }
                        .testTag("map_search_exec_btn")
                )

                // Search Text Input (BasicTextField بدون هوامش داخلية زائدة لمنع قص النص العربي)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "ابحث عن شارع، متجر، أو معلم...",
                            fontSize = 13.sp,
                            color = themeColors.textSecondary,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                    androidx.compose.foundation.text.BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = themeColors.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(themeColors.accent),
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Search
                        ),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                onSearchExecute(searchQuery)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("map_search_input")
                    )
                }

                // Clear button when query not empty
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "مسح",
                            tint = themeColors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Voice Assistant Button
                IconButton(
                    onClick = onVoiceSearchClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("map_voice_assistant_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "مساعد صوتي",
                        tint = themeColors.accent,
                        modifier = Modifier.size(21.dp)
                    )
                }

                // Filter + Offline Maps Icon Button (Toggles categories, cities & offline maps menu)
                IconButton(
                    onClick = { showFilterDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("map_filter_toggle_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "تصفية الفئات والمحافظات والخرائط الأوفلاين",
                            tint = if (isFilterActive) themeColors.accent else themeColors.textPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                        if (isFilterActive || !isTilesDownloaded) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(
                                        if (isFilterActive) themeColors.primary else themeColors.accent,
                                        CircleShape
                                    )
                                    .align(Alignment.TopEnd)
                            )
                        }
                    }
                }
            }
        }
    }

    // Hidden Filter Dropdown / Dialog (Appears only when tapping the filter icon)
    if (showFilterDialog) {
        AlertDialog(
            onDismissRequest = { showFilterDialog = false },
            containerColor = themeColors.background,
            titleContentColor = themeColors.textPrimary,
            textContentColor = themeColors.textPrimary,
            shape = RoundedCornerShape(20.dp),
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "تصفية الخريطة والخدمات",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.textPrimary
                    )
                    IconButton(
                        onClick = { showFilterDialog = false },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = themeColors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Categories
                    Text(
                        "اختر الفئة:",
                        color = themeColors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { (catKey, catLabel, _) ->
                            val isSelected = selectedCategory == catKey
                            Surface(
                                onClick = {
                                    onCategorySelected(catKey)
                                    showFilterDialog = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) themeColors.primary.copy(alpha = 0.25f) else themeColors.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) themeColors.accent else themeColors.border.copy(alpha = 0.45f)
                                )
                            ) {
                                Text(
                                    text = catLabel,
                                    color = if (isSelected) themeColors.accent else themeColors.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = themeColors.border.copy(alpha = 0.25f))

                    // 2. Governorates
                    Text(
                        "المحافظة أو المدينة:",
                        color = themeColors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        governorates.forEach { gov ->
                            val isSelected = selectedCity == gov
                            Surface(
                                onClick = {
                                    onCitySelected(gov)
                                    showFilterDialog = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) themeColors.primary.copy(alpha = 0.25f) else themeColors.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) themeColors.accent else themeColors.border.copy(alpha = 0.45f)
                                )
                            ) {
                                Text(
                                    text = gov,
                                    color = if (isSelected) themeColors.accent else themeColors.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = themeColors.border.copy(alpha = 0.25f))

                    // 3. خرائط أوفلاين والتشخيص (تم نقلها هنا لتوسيع حقل البحث العلوي)
                    Surface(
                        onClick = {
                            showFilterDialog = false
                            if (!isTilesDownloaded) onDownloadMapsClick() else onDiagnosticsClick()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = themeColors.secondary.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, if (isTilesDownloaded) themeColors.accent else themeColors.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("map_offline_download_circle_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isTilesDownloaded) Icons.Default.CloudDone else Icons.Default.CloudDownload,
                                contentDescription = null,
                                tint = themeColors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = if (isTilesDownloaded) "خرائط الملاحة أوفلاين مفعّلة ✓" else "تحميل خرائط الملاحة أوفلاين",
                                    color = themeColors.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isTilesDownloaded) "اضغط لفحص حالة البلاطات والتشخيص" else "احفظ خرائط اليمن للعمل بدون إنترنت",
                                    color = themeColors.textSecondary,
                                    fontSize = 10.5.sp
                                )
                            }
                        }
                    }

                    if (isFilterActive) {
                        TextButton(
                            onClick = {
                                onCategorySelected("ALL")
                                onCitySelected("الكل")
                                showFilterDialog = false
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("إعادة ضبط الفلاتر", color = Color(0xFFEF4444), fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
}
