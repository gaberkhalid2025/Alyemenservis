package com.example.ui.screens.admin

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.*
import com.example.utils.VisualThemePalette
import com.example.utils.safeStartActivity

internal fun LazyListScope.adminMapControlsSection(
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = state.context
    val settingsState = state.settingsState

    item {
        Text("🗺️ التحكم بشاشة الخرائط والمواقع الجغرافية", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
        Text("إدارة ظهور الخرائط والمنشآت وتحديد مزودي الخرائط ونطاقات التغطية مع المزامنة الفورية:", fontSize = 11.sp, color = themeColors.textSecondary)
        Spacer(modifier = Modifier.height(4.dp))
    }

    item {
        Card(colors = CardDefaults.cardColors(containerColor = themeColors.surface), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("📍 إعدادات مزود ونظام الخرائط:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)

                val mapProviders = listOf(
                    "MAPLIBRE" to "الخريطة\nالمدمجة 🗺️",
                    "MAPBOX" to "شوارع\nاليمن 🌐",
                    "SATELLITE" to "الأقمار\nالصناعية 🛰️"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    mapProviders.forEach { (provKey, provLabel) ->
                        val isSel = settingsState.mapProvider.equals(provKey, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSel) themeColors.accent else themeColors.surface)
                                .clickable {
                                    if (com.example.utils.PermissionGuard.hasPermission(state.adminRole, "MAP_SELECT_ENGINE", state.supervisorPermissions)) {
                                        viewModel.saveCustomSettingsState(settingsState.copy(mapProvider = provKey))
                                        Toast.makeText(context, "تم تعيين مزود الخريطة: ${provLabel.replace("\n", " ")}", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "🔒 ليس لديك صلاحية تغيير مزود الخريطة", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = provLabel,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                                color = if (isSel) themeColors.scheme.onTertiary else themeColors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }
                }

                var isEcoLocal by remember(settingsState.isEcoMapDefault) {
                    mutableStateOf(settingsState.isEcoMapDefault || com.example.utils.MapPowerDataPrefs.isEcoMode(context))
                }

                // ⚡ وضع توفير بيانات الإنترنت للخرائط
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("وضع التوفير الفائق لبيانات الإنترنت ⚡", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("تخفيض استهلاك البيانات بنسبة 60%+ عبر منع تحميل البلاطات الإضافية", fontSize = 10.sp, color = Color(0xFF10B981))
                    }
                    Switch(
                        checked = isEcoLocal,
                        onCheckedChange = { eco ->
                            if (com.example.utils.PermissionGuard.hasPermission(state.adminRole, "MAP_SYSTEM_ALL", state.supervisorPermissions)) {
                                isEcoLocal = eco
                                com.example.utils.MapPowerDataPrefs.setEcoMode(context, eco)
                                viewModel.saveCustomSettingsState(settingsState.copy(isEcoMapDefault = eco))
                                Toast.makeText(context, if (eco) "تم تفعيل توفير البيانات الفائق ⚡ (توفير 60%+)" else "تم إيقاف وضع توفير البيانات", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "🔒 ليس لديك صلاحية تعديل إعدادات الخرائط", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF10B981),
                            checkedTrackColor = Color(0xFF10B981).copy(alpha = 0.4f),
                            uncheckedThumbColor = Color.LightGray,
                            uncheckedTrackColor = Color.White.copy(alpha = 0.2f)
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("تفعيل ميزة الخرائط في المنصة بالكامل", fontSize = 12.sp, color = Color.White, modifier = Modifier.weight(1f).padding(end = 8.dp))
                    Switch(
                        checked = settingsState.isMapFeatureEnabled,
                        onCheckedChange = { enabled ->
                            if (com.example.utils.PermissionGuard.hasPermission(state.adminRole, "MAP_SYSTEM_ALL", state.supervisorPermissions)) {
                                viewModel.saveCustomSettingsState(settingsState.copy(isMapFeatureEnabled = enabled))
                            } else {
                                Toast.makeText(context, "🔒 ليس لديك صلاحية تعديل نظام الخرائط", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = themeColors.accent,
                            checkedTrackColor = themeColors.accent.copy(alpha = 0.4f),
                            uncheckedThumbColor = Color.LightGray,
                            uncheckedTrackColor = Color.White.copy(alpha = 0.2f)
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("إظهار أيقونة الخرائط للجميع (الزوار والعملاء)", fontSize = 12.sp, color = Color.White, modifier = Modifier.weight(1f).padding(end = 8.dp))
                    Switch(
                        checked = settingsState.isMapsIconVisible,
                        onCheckedChange = { visible ->
                            val permKey = if (visible) "MAP_SHOW_ALL" else "MAP_HIDE_ALL"
                            if (com.example.utils.PermissionGuard.hasPermission(state.adminRole, permKey, state.supervisorPermissions)) {
                                viewModel.saveCustomSettingsState(settingsState.copy(isMapsIconVisible = visible))
                            } else {
                                Toast.makeText(context, "🔒 ليس لديك صلاحية إظهار/إخفاء الخرائط", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = themeColors.accent,
                            checkedTrackColor = themeColors.accent.copy(alpha = 0.4f),
                            uncheckedThumbColor = Color.LightGray,
                            uncheckedTrackColor = Color.White.copy(alpha = 0.2f)
                        )
                    )
                }

                Button(
                    onClick = {
                        if (com.example.utils.PermissionGuard.hasPermission(state.adminRole, "MAP_SYSTEM_ALL", state.supervisorPermissions)) {
                            viewModel.saveCustomSettingsState(settingsState.copy(isEcoMapDefault = isEcoLocal))
                            Toast.makeText(context, "🗺️ تم حفظ ومزامنة إعدادات الخرائط في Firestore بنجاح", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "🔒 ليس لديك صلاحية حفظ إعدادات الخرائط", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("حفظ ومزامنة إعدادات الخرائط 💾", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    item {
        Spacer(modifier = Modifier.height(8.dp))
        AdminMapPanel(
            viewModel = viewModel,
            themeColors = themeColors,
            onOpenMap = { viewModel.navigateToScreen(AppScreens.MAP_VIEW) }
        )
    }
}

internal fun LazyListScope.adminFinancialReportsSection(
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = state.context
    val bookings = state.bookings
    item {
        val revStats = remember(bookings.size) {
            viewModel.adminViewModel.getRevenueStats("ALL")
        }
        val bookStats = remember(bookings.size) {
            viewModel.adminViewModel.getBookingStats("ALL")
        }
        Card(colors = CardDefaults.cardColors(containerColor = themeColors.surface), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("📈 تقارير الأرباح والإيرادات الفعلية", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                Text("إجمالي الحجوزات: ${bookStats.total} | مكتملة: ${bookStats.completed} | جارية: ${bookStats.inProgress}", fontSize = 12.sp, color = Color.White)
                Text("إجمالي الإيرادات المسجلة: ${String.format(java.util.Locale.US, "%.0f", revStats.totalRevenue)} ريال يمني", fontSize = 12.sp, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                Text("صافي عمولة المنصة: ${String.format(java.util.Locale.US, "%.0f", revStats.platformCommission)} ريال يمني", fontSize = 12.sp, color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
                Text("مستحقات مقدمي الخدمات: ${String.format(java.util.Locale.US, "%.0f", revStats.providerPayouts)} ريال يمني", fontSize = 11.5.sp, color = Color.LightGray)
                Button(
                    onClick = {
                        if (!com.example.utils.PermissionGuard.hasPermission(state.adminRole, "FIN_EXPORT_CSV", state.supervisorPermissions)) {
                            Toast.makeText(context, "🔒 ليس لديك صلاحية تصدير التقارير المالية", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val csv = buildString {
                            appendLine("Metric,Value,Currency")
                            appendLine("TotalBookings,${bookStats.total},COUNT")
                            appendLine("CompletedBookings,${bookStats.completed},COUNT")
                            appendLine("TotalRevenue,${revStats.totalRevenue},${revStats.currency}")
                            appendLine("PlatformCommission,${revStats.platformCommission},${revStats.currency}")
                            appendLine("ProviderPayouts,${revStats.providerPayouts},${revStats.currency}")
                        }
                        viewModel.adminViewModel.exportReport("FINANCIAL_CSV")
                        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(android.content.Intent.EXTRA_SUBJECT, "تقرير الأرباح والعمولات")
                            putExtra(android.content.Intent.EXTRA_TEXT, csv)
                        }
                        context.safeStartActivity(
                            android.content.Intent.createChooser(shareIntent, "تصدير ومشاركة تقرير الأرباح"),
                            "لا يوجد تطبيق متاح لمشاركة التقرير"
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("📤 تصدير ومشاركة التقرير المالي (CSV)", color = Color.Black, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
