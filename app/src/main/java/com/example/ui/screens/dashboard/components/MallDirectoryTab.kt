package com.example.ui.screens.dashboard.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MallEntity
import com.example.data.repositories.MallRepository
import com.example.data.repositories.MallTenantItem
import com.example.utils.VisualThemePalette

@Composable
internal fun MallDirectoryTab(
    mall: MallEntity,
    floorsCount: Int,
    tenants: List<MallTenantItem>,
    selectedFloorFilter: Int,
    isSaving: Boolean,
    themeColors: VisualThemePalette,
    onSelectFloor: (Int) -> Unit,
    onFloorsCountChange: (Int) -> Unit,
    onOpenAddTenant: () -> Unit,
    onDeleteTenant: (String) -> Unit
) {
    val visibleTenants = remember(tenants, selectedFloorFilter) {
        if (selectedFloorFilter < 0) tenants else tenants.filter { it.floorNumber == selectedFloorFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, themeColors.border)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "هيكل الطوابق (${mall.floorsCount.coerceAtLeast(floorsCount)} طوابق)",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.textPrimary
                            )
                            Text(
                                text = "حدّد عدد الطوابق لتنظيم المحلات للزوار",
                                fontSize = 11.sp,
                                color = themeColors.textSecondary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { if (floorsCount > 1) onFloorsCountChange(floorsCount - 1) },
                                enabled = !isSaving && floorsCount > 1,
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("−", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                            }
                            Text(
                                text = "$floorsCount",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.accent
                            )
                            OutlinedButton(
                                onClick = { if (floorsCount < 20) onFloorsCountChange(floorsCount + 1) },
                                enabled = !isSaving && floorsCount < 20,
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("+", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                            }
                        }
                    }

                    Button(
                        onClick = onOpenAddTenant,
                        enabled = !isSaving,
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("mall_add_tenant_btn")
                    ) {
                        Text(
                            "إضافة محل مستأجر جديد 🏪",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedFloorFilter == -1,
                        onClick = { onSelectFloor(-1) },
                        label = { Text("الكل (${tenants.size})", fontSize = 11.5.sp) }
                    )
                }
                items((1..floorsCount).toList(), key = { it }) { floor ->
                    val count = tenants.count { it.floorNumber == floor }
                    FilterChip(
                        selected = selectedFloorFilter == floor,
                        onClick = { onSelectFloor(floor) },
                        label = { Text("${MallRepository.defaultFloorLabel(floor)} ($count)", fontSize = 11.5.sp) }
                    )
                }
            }
        }

        if (visibleTenants.isEmpty()) {
            item {
                UnifiedEmptyState(
                    title = "دليل المحلات فارغ حالياً",
                    description = "أضف المحلات والمطاعم والماركات الموجودة داخل المول مع رقم الدور والوحدة ليسهل على الزوار الوصول إليها.",
                    iconText = "🏬",
                    actionLabel = "إضافة محل الآن",
                    onActionClick = onOpenAddTenant,
                    themeColors = themeColors
                )
            }
        } else {
            items(visibleTenants, key = { it.id }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, themeColors.border)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = item.shopName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.textPrimary
                            )
                            Text(
                                text = "${item.floorLabel.ifBlank { MallRepository.defaultFloorLabel(item.floorNumber) }}${if (item.unitCode.isNotBlank()) " • وحدة ${item.unitCode}" else ""}",
                                fontSize = 11.5.sp,
                                color = themeColors.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (item.category.isNotBlank()) {
                                Text(text = "النشاط: ${item.category}", fontSize = 11.sp, color = themeColors.textSecondary)
                            }
                            if (item.phone.isNotBlank()) {
                                Text(text = "الهاتف: ${item.phone}", fontSize = 11.sp, color = themeColors.textSecondary)
                            }
                        }
                        IconButton(onClick = { onDeleteTenant(item.id) }) {
                            Text("🗑️", fontSize = 16.sp)
                        }
                    }
                }
            }
        }
    }
}
