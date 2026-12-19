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
        colors = CardDefaults.cardColors(containerColor = Color(0xFF141A2E)),
        border = BorderStroke(1.dp, if (isFilterActive) Color(0xFF10B981) else Color.White.copy(alpha = 0.08f)),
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
                tint = Color(0xFF00E5FF), // Cyan #00E5FF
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
                        color = Color(0xFFF8FAFC),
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
                                color = Color(0xFF94A3B8),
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
                    Icon(Icons.Default.Clear, contentDescription = tr("مسح", "Clear"), tint = Color.Gray, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
            }

            // Microphone button for speech-to-text voice search
            IconButton(
                onClick = onVoiceClick,
                modifier = Modifier
                    .size(48.dp)
                    .background(Color.White.copy(alpha = 0.05f), CircleShape)
                    .testTag("voice_search_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = tr("بحث صوتي", "Voice Search"),
                    tint = Color(0xFF00E5FF),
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
                            .background(if (isFilterActive) Color(0xFF10B981) else Color.White.copy(alpha = 0.08f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = appStrings.filter,
                            tint = if (isFilterActive) Color.White else Color(0xFFE2E8F0),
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
                            .border(1.dp, Color(0xFF141A2E), CircleShape)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServicesFilterBottomSheet(
    onDismissRequest: () -> Unit,
    phoneOrNameFilter: String,
    onPhoneOrNameFilterChange: (String) -> Unit,
    activeCityId: String?,
    onCityIdFilterChange: (String?) -> Unit,
    citiesList: List<CityEntity>,
    neighborFilter: String,
    onNeighborFilterChange: (String) -> Unit,
    radiusKm: Int,
    onRadiusKmChange: (Int) -> Unit,
    isVipOnly: Boolean,
    onVipOnlyChange: () -> Unit,
    isAvailableOnly: Boolean,
    onAvailableOnlyChange: () -> Unit,
    filterByCurrentCityOnly: Boolean,
    onFilterByCurrentCityOnlyChange: (Boolean) -> Unit,
    currentUserResidence: String,
    maxSearchRadiusKm: Int,
    onResetFilters: () -> Unit,
    themeColors: VisualThemePalette
) {
    var isCityDropdownOpen by remember { mutableStateOf(false) }
    var citySearchQuery by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF0F172A),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(18.dp))
                    Text(tr("معايير التصفية والبحث المتقدم", "Filters & Advanced Search"), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                IconButton(onClick = onDismissRequest, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Clear, contentDescription = tr("إغلاق", "Close"), tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.15f))

            OutlinedTextField(
                value = phoneOrNameFilter,
                onValueChange = onPhoneOrNameFilterChange,
                placeholder = { Text(tr("البحث بالاسم أو رقم الهاتف...", "Search by name or phone..."), fontSize = 11.sp, color = themeColors.textSecondary) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = themeColors.accent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                    focusedContainerColor = Color(0xFF1E293B),
                    unfocusedContainerColor = Color(0xFF1E293B)
                ),
                singleLine = true,
                shape = RoundedCornerShape(10.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val isEn = isEnglish()
                    Text(tr("المدينة اليمنية:", "Yemeni City:"), fontSize = 10.sp, color = themeColors.textSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(modifier = Modifier.fillMaxWidth()) {
                        val rawCity = citiesList.firstOrNull { it.id == activeCityId }?.let {
                            if (isEn && it.nameEn.isNotBlank()) it.nameEn else localizeCityName(it.nameAr, isEn)
                        } ?: if (activeCityId.isNullOrEmpty()) tr("كل المدن", "All Cities") else localizeCityName(activeCityId, isEn)
                        Box(
                            modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF1E293B))
                                    .border(1.dp, themeColors.accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .clickable { isCityDropdownOpen = true }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = rawCity,
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(Icons.Default.ArrowDropDown, null, tint = themeColors.accent, modifier = Modifier.size(18.dp))
                            }
                        }

                        DropdownMenu(
                            expanded = isCityDropdownOpen,
                            onDismissRequest = { isCityDropdownOpen = false },
                            modifier = Modifier
                                    .background(Color(0xFF0F172A))
                                    .border(1.dp, themeColors.accent, RoundedCornerShape(8.dp))
                                    .width(220.dp)
                                    .heightIn(max = 280.dp)
                        ) {
                            OutlinedTextField(
                                value = citySearchQuery,
                                onValueChange = {
                                    citySearchQuery = it
                                    if (it.isNotBlank()) {
                                        onCityIdFilterChange(it)
                                    }
                                },
                                placeholder = { Text(tr("اكتب اسم المدينة...", "Type city name..."), fontSize = 10.sp, color = Color.Gray) },
                                singleLine = true,
                                modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedContainerColor = Color(0xFF1E293B),
                                    unfocusedContainerColor = Color(0xFF1E293B)
                                )
                            )

                            DropdownMenuItem(
                                text = { Text(tr("🌍 كل المدن", "🌍 All Cities"), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                onClick = {
                                    onCityIdFilterChange(null)
                                    citySearchQuery = ""
                                    isCityDropdownOpen = false
                                }
                            )

                            val baseCities = listOf(
                                "صنعاء", "عدن", "تعز", "الحديدة", "إب", "حضرموت", "المكلا", "سيئون",
                                "مأرب", "ذمار", "حجة", "صعدة", "أبين", "لحج", "شبوة", "المهرة",
                                "عمران", "البيضاء", "الضالع", "ريمة", "المحويت", "سقطرى"
                            )
                            val dynamicCityNames = (citiesList.map { it.nameAr } + baseCities).distinct()
                            val filteredCityNames = if (citySearchQuery.isBlank()) dynamicCityNames else dynamicCityNames.filter {
                                it.contains(citySearchQuery, ignoreCase = true) ||
                                    localizeCityName(it, true).contains(citySearchQuery, ignoreCase = true)
                            }

                            filteredCityNames.forEach { cityName ->
                                DropdownMenuItem(
                                    text = { Text("📍 ${localizeCityName(cityName, isEn)}", color = Color.White, fontSize = 11.sp) },
                                    onClick = {
                                        val matchingId = citiesList.firstOrNull { it.nameAr == cityName }?.id ?: cityName
                                        onCityIdFilterChange(matchingId)
                                        citySearchQuery = ""
                                        isCityDropdownOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("المنطقة / الحي:", "Area / District:"), fontSize = 10.sp, color = themeColors.textSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = neighborFilter,
                        onValueChange = { if (it.length <= 50) onNeighborFilterChange(it) },
                        placeholder = { Text(tr("مثال: حدة، الحصبة...", "e.g., Hadda, Hasaba..."), fontSize = 11.sp, color = themeColors.textSecondary) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = themeColors.accent,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            focusedContainerColor = Color(0xFF1E293B),
                            unfocusedContainerColor = Color(0xFF1E293B)
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr("نطاق البحث الجغرافي:", "Search Radius:"), fontSize = 11.sp, color = Color.White)
                    Text("$radiusKm ${appStrings.km}", fontSize = 11.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = radiusKm.toFloat(),
                    onValueChange = { onRadiusKmChange(it.toInt().coerceAtMost(maxSearchRadiusKm)) },
                    valueRange = 5f..50f,
                    steps = 5,
                    colors = SliderDefaults.colors(thumbColor = themeColors.accent, activeTrackColor = themeColors.accent)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isVipOnly,
                        onCheckedChange = { onVipOnlyChange() },
                        colors = CheckboxDefaults.colors(checkedColor = themeColors.accent)
                    )
                    Text(tr("الذهبيون VIP", "VIP Partners"), fontSize = 11.sp, color = Color.White)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isAvailableOnly,
                        onCheckedChange = { onAvailableOnlyChange() },
                        colors = CheckboxDefaults.colors(checkedColor = Color(0xFF10B981))
                    )
                    Text(tr("المتاحون الآن ⚡", "Available Now ⚡"), fontSize = 11.sp, color = Color.White)
                }
            }

            Row(
                modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = filterByCurrentCityOnly,
                    onCheckedChange = onFilterByCurrentCityOnlyChange,
                    colors = CheckboxDefaults.colors(checkedColor = Color(0xFF10B981))
                )
                val isEn = isEnglish()
                Text(
                    text = if (currentUserResidence.isNotBlank()) {
                        tr("تصفية حسب مدينتي ($currentUserResidence)", "Filter by my city (${localizeCityName(currentUserResidence, isEn)})")
                    } else {
                        tr("تصفية عروض مدينتي القريبة", "Show nearby city offers only")
                    },
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF10B981)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onResetFilters,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(tr("إعادة ضبط 🔄", "Reset 🔄"), color = Color.White, fontSize = 11.sp)
                }

                Button(
                    onClick = onDismissRequest,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(tr("تطبيق الفلاتر ✅", "Apply Filters ✅"), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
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
                        .clickable { onCityClick(null) }
                        .testTag("city_tab_all"),
                shape = RoundedCornerShape(20.dp),
                color = if (isAllSelected) themeColors.accent else themeColors.surface,
                border = BorderStroke(1.dp, if (isAllSelected) Color.Transparent else themeColors.accent.copy(alpha = 0.3f))
            ) {
                Text(
                    text = tr("🌍 كل المدن", "🌍 All Cities"),
                    color = if (isAllSelected) Color.Black else Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            citiesList.forEach { city ->
                val isSelected = activeCityId == city.id
                Surface(
                    modifier = Modifier
                            .clickable { onCityClick(city.id) }
                            .testTag("city_tab_${city.id}"),
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) themeColors.accent else themeColors.surface,
                    border = BorderStroke(1.dp, if (isSelected) Color.Transparent else themeColors.accent.copy(alpha = 0.3f))
                ) {
                    Text(
                        text = if (isEn && city.nameEn.isNotBlank()) city.nameEn else localizeCityName(city.nameAr, isEn),
                        color = if (isSelected) Color.Black else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ServicesCategoryChips(
    categories: List<CategoryEntity>,
    selectedCategory: String?,
    onCategorySelect: (String?) -> Unit,
    themeColors: VisualThemePalette,
    onTabChange: (String) -> Unit,
    storesTabName: String,
    propertiesTabName: String
) {
    val mainCats = remember(categories) {
        categories.filter { it.isMainCategory || it.parentId.isNullOrEmpty() }
    }
    val displayCats = if (mainCats.isNotEmpty()) mainCats else categories

    val activeSubCategories = remember(selectedCategory, categories) {
        if (selectedCategory != null) {
            categories.filter { it.parentId == selectedCategory }
        } else {
            emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr("📂 الأقسام والتخصصات الرئيسية:", "📂 Main Categories:"),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            if (selectedCategory != null) {
                Text(
                    text = tr("عرض الكل 🔄", "View All 🔄"),
                    fontSize = 10.sp,
                    color = themeColors.accent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onCategorySelect(null) }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }

        if (selectedCategory == null) {
            val chunkedCats = remember(displayCats) { displayCats.chunked(2) }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                chunkedCats.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { cat ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        if (cat.id == "stores" || cat.parentId == "stores" || cat.id == "restaurants") {
                                            onTabChange(storesTabName)
                                            onCategorySelect(cat.id)
                                        } else if (cat.id == "realestate" || cat.parentId == "realestate" || cat.id == "jobs") {
                                            onTabChange(propertiesTabName)
                                            onCategorySelect(cat.id)
                                        } else {
                                            onTabChange("الرئيسية")
                                            onCategorySelect(cat.id)
                                        }
                                    }
                                    .testTag("category_grid_${cat.id}"),
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF112211), // Elegant deep emerald background
                                border = BorderStroke(
                                    width = 1.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFFFFD700), // Gold
                                            Color(0xFF10B981)  // Emerald
                                        )
                                    )
                                ),
                                shadowElevation = 6.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // 3D-styled Icon Container
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFF1A3322),
                                        border = BorderStroke(1.5.dp, Color(0xFFFFD700)),
                                        shadowElevation = 4.dp,
                                        modifier = Modifier.size(42.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            Text(
                                                text = cat.icon,
                                                fontSize = 20.sp,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }

                                    Column(
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        val isEn = isEnglish()
                                        Text(
                                            text = if (isEn && cat.nameEn.isNotBlank()) cat.nameEn else localizeServiceName(cat.name, isEn),
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val subCount = categories.count { it.parentId == cat.id }
                                        Text(
                                            text = if (subCount > 0) tr("📌 $subCount أقسام", "📌 $subCount items") else tr("💼 دليل الخدمة", "💼 Service Guide"),
                                            color = Color(0xFF10B981), // Emerald Accent
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                        // Handle odd number of items by adding an empty spacer
                        if (rowItems.size < 2) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isAllSelected = selectedCategory == null
                Surface(
                    modifier = Modifier
                            .clickable { onCategorySelect(null) }
                            .testTag("category_chip_all"),
                    shape = RoundedCornerShape(20.dp),
                    color = if (isAllSelected) themeColors.accent else themeColors.surface,
                    border = BorderStroke(1.dp, if (isAllSelected) Color.Transparent else themeColors.accent.copy(alpha = 0.3f))
                ) {
                    Text(
                        text = tr("✨ الكل", "✨ All"),
                        color = if (isAllSelected) Color.Black else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }

                displayCats.forEach { cat ->
                    val isSelected = selectedCategory == cat.id
                    val hasSub = categories.any { it.parentId == cat.id }
                    Surface(
                        modifier = Modifier
                                .clickable {
                                    if (cat.id == "stores" || cat.parentId == "stores" || cat.id == "restaurants") {
                                        onTabChange(storesTabName)
                                        onCategorySelect(cat.id)
                                    } else if (cat.id == "realestate" || cat.parentId == "realestate" || cat.id == "jobs") {
                                        onTabChange(propertiesTabName)
                                        onCategorySelect(cat.id)
                                    } else {
                                        onTabChange("الرئيسية")
                                        if (isSelected) onCategorySelect(null)
                                        else onCategorySelect(cat.id)
                                    }
                                }
                                .testTag("category_chip_${cat.id}"),
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) themeColors.accent else themeColors.surface,
                        border = BorderStroke(1.dp, if (isSelected) Color.Transparent else themeColors.accent.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(cat.icon, fontSize = 12.sp)
                            val isEnChip = isEnglish()
                            Text(
                                text = if (isEnChip && cat.nameEn.isNotBlank()) cat.nameEn else localizeServiceName(cat.name, isEnChip),
                                color = if (isSelected) Color.Black else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (hasSub) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = if (isSelected) Color.Black else Color.Gray,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeSubCategories.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF1E293B).copy(alpha = 0.7f),
                border = BorderStroke(0.6.dp, themeColors.accent.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(
                        text = tr("الخدمات الفرعية والتخصصات الدقيقة:", "Subcategories & Specialties:"),
                        fontSize = 10.sp,
                        color = themeColors.accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    Row(
                        modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        activeSubCategories.forEach { subCat ->
                            Surface(
                                modifier = Modifier.clickable {
                                    onCategorySelect(subCat.id)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selectedCategory == subCat.id) themeColors.accent else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(0.6.dp, if (selectedCategory == subCat.id) Color.Transparent else Color.White.copy(alpha = 0.15f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(subCat.icon, fontSize = 10.sp)
                                    Text(
                                        text = subCat.name,
                                        color = if (selectedCategory == subCat.id) Color.Black else Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
