package com.example.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CategoryEntity
import com.example.ui.*
import com.example.utils.VisualThemePalette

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
                color = themeColors.textPrimary
            )
            if (selectedCategory != null) {
                Text(
                    text = tr("عرض الكل 🔄", "View All 🔄"),
                    fontSize = 10.sp,
                    color = themeColors.accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onCategorySelect(null) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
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
                                color = themeColors.surface,
                                border = BorderStroke(
                                    width = 1.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            themeColors.accent,
                                            themeColors.primary
                                        )
                                    )
                                ),
                                shadowElevation = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = themeColors.secondary,
                                        border = BorderStroke(1.2.dp, themeColors.accent),
                                        shadowElevation = 2.dp,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            Text(
                                                text = cat.icon,
                                                fontSize = 18.sp,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        val isEn = isEnglish()
                                        Text(
                                            text = if (isEn && cat.nameEn.isNotBlank()) cat.nameEn else localizeServiceName(cat.name, isEn),
                                            color = themeColors.textPrimary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                        val subCount = categories.count { it.parentId == cat.id }
                                        Text(
                                            text = if (subCount > 0) tr("📌 $subCount أقسام", "📌 $subCount items") else tr("💼 دليل الخدمة", "💼 Service Guide"),
                                            color = themeColors.accent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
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
                        .heightIn(min = 48.dp)
                        .clickable { onCategorySelect(null) }
                        .testTag("category_chip_all"),
                    shape = RoundedCornerShape(20.dp),
                    color = if (isAllSelected) themeColors.accent else themeColors.surface,
                    border = BorderStroke(1.dp, if (isAllSelected) Color.Transparent else themeColors.border)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(
                            text = tr("✨ الكل", "✨ All"),
                            color = if (isAllSelected) themeColors.scheme.onTertiary else themeColors.textPrimary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                displayCats.forEach { cat ->
                    val isSelected = selectedCategory == cat.id
                    val hasSub = categories.any { it.parentId == cat.id }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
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
                        border = BorderStroke(1.dp, if (isSelected) Color.Transparent else themeColors.border)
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
                                color = if (isSelected) themeColors.scheme.onTertiary else themeColors.textPrimary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold
                            )
                            if (hasSub) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = if (isSelected) themeColors.scheme.onTertiary else themeColors.textSecondary,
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
                color = themeColors.surface.copy(alpha = 0.92f),
                border = BorderStroke(0.8.dp, themeColors.border),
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
                            val isSubSelected = selectedCategory == subCat.id
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onCategorySelect(subCat.id) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSubSelected) themeColors.accent else themeColors.secondary.copy(alpha = 0.7f),
                                border = BorderStroke(0.6.dp, if (isSubSelected) Color.Transparent else themeColors.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(subCat.icon, fontSize = 10.sp)
                                    Text(
                                        text = subCat.name,
                                        color = if (isSubSelected) themeColors.scheme.onTertiary else themeColors.textPrimary,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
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
