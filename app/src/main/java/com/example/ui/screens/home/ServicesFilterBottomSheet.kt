package com.example.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CityEntity
import com.example.ui.*
import com.example.utils.VisualThemePalette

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
        containerColor = themeColors.background,
        contentColor = themeColors.textPrimary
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
                    Text(tr("معايير التصفية والبحث المتقدم", "Filters & Advanced Search"), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                }
                IconButton(onClick = onDismissRequest, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Clear, contentDescription = tr("إغلاق", "Close"), tint = themeColors.textPrimary, modifier = Modifier.size(18.dp))
                }
            }

            HorizontalDivider(color = themeColors.border.copy(alpha = 0.25f))

            OutlinedTextField(
                value = phoneOrNameFilter,
                onValueChange = onPhoneOrNameFilterChange,
                placeholder = { Text(tr("البحث بالاسم أو رقم الهاتف...", "Search by name or phone..."), fontSize = 11.sp, color = themeColors.textSecondary) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = themeColors.textPrimary,
                    unfocusedTextColor = themeColors.textPrimary,
                    focusedBorderColor = themeColors.accent,
                    unfocusedBorderColor = themeColors.border.copy(alpha = 0.4f),
                    focusedContainerColor = themeColors.surface,
                    unfocusedContainerColor = themeColors.surface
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
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(themeColors.surface)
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
                                    color = themeColors.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(Icons.Default.ArrowDropDown, null, tint = themeColors.accent, modifier = Modifier.size(18.dp))
                            }
                        }

                        DropdownMenu(
                            expanded = isCityDropdownOpen,
                            onDismissRequest = { isCityDropdownOpen = false },
                            modifier = Modifier
                                    .background(themeColors.surface)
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
                                placeholder = { Text(tr("اكتب اسم المدينة...", "Type city name..."), fontSize = 10.sp, color = themeColors.textSecondary) },
                                singleLine = true,
                                modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = themeColors.textPrimary,
                                    unfocusedTextColor = themeColors.textPrimary,
                                    focusedContainerColor = themeColors.background,
                                    unfocusedContainerColor = themeColors.background
                                )
                            )

                            DropdownMenuItem(
                                text = { Text(tr("🌍 كل المدن", "🌍 All Cities"), color = themeColors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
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
                                    text = { Text("📍 ${localizeCityName(cityName, isEn)}", color = themeColors.textPrimary, fontSize = 11.sp) },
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
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedBorderColor = themeColors.accent,
                            unfocusedBorderColor = themeColors.border.copy(alpha = 0.4f),
                            focusedContainerColor = themeColors.surface,
                            unfocusedContainerColor = themeColors.surface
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
                    Text(tr("نطاق البحث الجغرافي:", "Search Radius:"), fontSize = 11.sp, color = themeColors.textPrimary)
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
                        colors = CheckboxDefaults.colors(checkedColor = themeColors.accent, checkmarkColor = themeColors.scheme.onTertiary)
                    )
                    Text(tr("الذهبيون VIP", "VIP Partners"), fontSize = 11.sp, color = themeColors.textPrimary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isAvailableOnly,
                        onCheckedChange = { onAvailableOnlyChange() },
                        colors = CheckboxDefaults.colors(checkedColor = themeColors.primary, checkmarkColor = themeColors.scheme.onPrimary)
                    )
                    Text(tr("المتاحون الآن ⚡", "Available Now ⚡"), fontSize = 11.sp, color = themeColors.textPrimary)
                }
            }

            Row(
                modifier = Modifier
                        .fillMaxWidth()
                        .background(themeColors.surface.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = filterByCurrentCityOnly,
                    onCheckedChange = onFilterByCurrentCityOnlyChange,
                    colors = CheckboxDefaults.colors(checkedColor = themeColors.primary, checkmarkColor = themeColors.scheme.onPrimary)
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
                    color = themeColors.accent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onResetFilters,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.secondary, contentColor = themeColors.textPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text(tr("إعادة ضبط 🔄", "Reset 🔄"), fontSize = 11.sp)
                }

                Button(
                    onClick = onDismissRequest,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent, contentColor = themeColors.scheme.onTertiary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text(tr("تطبيق الفلاتر ✅", "Apply Filters ✅"), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }
    }
}
