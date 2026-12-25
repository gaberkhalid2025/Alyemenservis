@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.example.ui.screens.admin

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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

internal fun LazyListScope.adminModerationAndControlSection(
    activeSubTab: String,
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = state.context
    val activatedProviders = state.activatedProviders
    val bookings = state.bookings
    val settingsState = state.settingsState
    val deletedList = state.deletedList

    when (activeSubTab) {
        "BACKDOOR" -> {
            if (isFullOwnerRole(state.adminRole)) {
                item {
                    OwnerBackdoorPanelLayout(viewModel = viewModel, themeColors = themeColors)
                }
            }
        }

        "STORES" -> {
            item {
                AdminStoresPropertiesPanel(viewModel = viewModel, themeColors = themeColors, initialSector = "STORES")
            }
        }

        "PROPERTIES" -> {
            item {
                AdminStoresPropertiesPanel(viewModel = viewModel, themeColors = themeColors, initialSector = "PROPERTIES")
            }
        }

        "RESTAURANTS" -> {
            item {
                AdminRestaurantsPanel(viewModel = viewModel, themeColors = themeColors)
            }
        }

        "QUICK_SERVICE" -> {
            item {
                AdminQuickServicePanel(viewModel = viewModel, themeColors = themeColors)
            }
        }

        "MEDICAL" -> {
            item {
                AdminMedicalPanel(viewModel = viewModel, themeColors = themeColors)
            }
        }

        "JOBS", "APPLICANTS" -> {
            item {
                AdminJobsPanel(viewModel = viewModel, themeColors = themeColors, initialTab = activeSubTab)
            }
        }

        "STATS" -> {
            item {
                AdminDashboardPanel(viewModel = viewModel, themeColors = themeColors)
            }
        }

        "REG_REQ" -> {
            item {
                AdminRequestsPanel(viewModel = viewModel, themeColors = themeColors)
            }
        }

        "COMPLAINTS" -> {
            item {
                AdminReportsPanel(viewModel = viewModel, themeColors = themeColors)
            }
        }

        "BLOCKED" -> {
            val blockedProviders = activatedProviders.filter { it.isBlocked }

            item {
                Spacer(modifier = Modifier.height(10.dp))
                Text("🚫 إدارة ومراقبة الفنيين المحظورين", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                Text("استعراض وإلغاء حظر مقدمي الخدمات الموقوفين لأسباب إدارية أو بلاغات:", fontSize = 11.sp, color = themeColors.textSecondary)
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (blockedProviders.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🎉 لا يوجد أي فني محظور حالياً بالمنصة.", fontSize = 12.sp, color = Color.Gray)
                    }
                }
            } else {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                        border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            blockedProviders.forEach { provider ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("👤 الفني: ${provider.name}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                                        Text("📞 هاتف: ${provider.phone} | المهنة: ${provider.profession}", fontSize = 11.sp, color = themeColors.textSecondary)
                                        Text("📍 المنطقة: ${provider.area}", fontSize = 10.sp, color = themeColors.textSecondary)
                                    }

                                    Button(
                                        onClick = {
                                            if (com.example.utils.PermissionGuard.hasPermission(state.adminRole, "BLK_UNBLOCK", state.supervisorPermissions)) {
                                                viewModel.toggleProviderBlock(provider.id)
                                            } else {
                                                Toast.makeText(context, "🔒 ليس لديك صلاحية إلغاء الحظر", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("إلغاء الحظر ✅", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                            }
                        }
                    }
                }
            }
        }

        "DELETED" -> {
            item {
                Spacer(modifier = Modifier.height(10.dp))
                Text("🗑️ إدارة ومراقبة الفنيين المحذوفين", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                Text("استعراض واستعادة مقدمي الخدمات الذين تم حذفهم منطقياً من الدليل:", fontSize = 11.sp, color = themeColors.textSecondary)
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (deletedList.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🎉 لا يوجد أي فني محذوف منطقياً حالياً.", fontSize = 12.sp, color = Color.Gray)
                    }
                }
            } else {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                        border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            deletedList.forEach { provider ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("👤 الفني: ${provider.name}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                                        Text("📞 هاتف: ${provider.phone} | المهنة: ${provider.profession}", fontSize = 11.sp, color = themeColors.textSecondary)
                                        Text("📍 المنطقة: ${provider.area}", fontSize = 10.sp, color = themeColors.textSecondary)
                                    }

                                    Button(
                                        onClick = {
                                            if (com.example.utils.PermissionGuard.hasPermission(state.adminRole, "DEL_RESTORE", state.supervisorPermissions)) {
                                                viewModel.restoreProvider(provider.id)
                                            } else {
                                                Toast.makeText(context, "🔒 ليس لديك صلاحية استعادة المحذوفات", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                        modifier = Modifier.padding(start = 8.dp).heightIn(min = 48.dp)
                                    ) {
                                        Text("استعادة حساب الفني 🟢", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                            }
                        }
                    }
                }
            }
        }

        "MAP_CONTROLS" -> adminMapControlsSection(state, viewModel, themeColors)

        "FINANCIAL_REPORTS" -> adminFinancialReportsSection(state, viewModel, themeColors)

        "SYSTEM_SETTINGS" -> {
            item {
                AdminSystemSettingsScreenContent(viewModel = viewModel, themeColors = themeColors)
            }
        }

        "AUTO_DISPATCH" -> {
            item {
                AdminAutoRoutingScreenContent(viewModel = viewModel, themeColors = themeColors)
            }
        }

        "API_MANAGEMENT" -> {
            item {
                AdminApiKeysScreenContent(viewModel = viewModel, themeColors = themeColors)
            }
        }

        "AI_ASSISTANT_PANEL" -> {
            item {
                AdminAssistantPanel(viewModel = viewModel, themeColors = themeColors)
            }
        }

        "ADMIN_PAYMENT_PANEL" -> {
            item {
                AdminPaymentPanel(
                    viewModel = viewModel,
                    themeColors = themeColors,
                    onToggleSystem = { enabled ->
                        if (com.example.utils.PermissionGuard.hasPermission(state.adminRole, "ADMPAY_GATEWAYS_CONFIG", state.supervisorPermissions)) {
                            viewModel.saveCustomSettingsState(settingsState.copy(isPaymentEnabled = enabled))
                        } else {
                            Toast.makeText(context, "🔒 ليس لديك صلاحية تعطيل/تفعيل نظام الدفع", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onUnlinkAll = {
                        if (com.example.utils.PermissionGuard.hasPermission(state.adminRole, "ADMPAY_GATEWAYS_CONFIG", state.supervisorPermissions)) {
                            viewModel.saveCustomSettingsState(
                                settingsState.copy(
                                    isBookingPaymentRequired = false,
                                    requireAdvancePayment = false
                                )
                            )
                        } else {
                            Toast.makeText(context, "🔒 ليس لديك صلاحية فصل بوابات الدفع", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onAdminOverride = { targetId, amount ->
                        if (!com.example.utils.PermissionGuard.hasPermission(state.adminRole, "ADMPAY_WALLET_FREEZE", state.supervisorPermissions) &&
                            !com.example.utils.PermissionGuard.hasPermission(state.adminRole, "ADMPAY_TOPUPS_APPROVE", state.supervisorPermissions)) {
                            Toast.makeText(context, "🔒 ليس لديك صلاحية التعديل المالي الإداري", Toast.LENGTH_SHORT).show()
                        } else {
                            val cleanTarget = targetId.trim()
                            if (cleanTarget.isNotBlank() && amount.isFinite() && amount != 0.0) {
                                viewModel.performWalletTransaction(
                                    walletId = cleanTarget,
                                    ownerName = cleanTarget,
                                    ownerPhone = cleanTarget,
                                    ownerType = "OVERRIDE",
                                    type = if (amount >= 0.0) "DEPOSIT" else "WITHDRAWAL",
                                    amount = kotlin.math.abs(amount),
                                    note = "تعديل إداري عبر لوحة المدفوعات"
                                )
                            }
                        }
                    }
                )
            }
        }

        "VOICE_CALLS_PANEL" -> {
            item {
                AdminVoiceCallPanel(viewModel = viewModel, themeColors = themeColors)
            }
        }

        "MAINTENANCE_MODE" -> {
            item {
                AdminMaintenanceScreenContent(viewModel = viewModel, themeColors = themeColors)
            }
        }
    }
}
