@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.ui.screens.admin

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.MainViewModel
import com.example.utils.PermissionGuard
import com.example.utils.RoleManager
import com.example.utils.VisualThemePalette
import com.google.firebase.firestore.SetOptions

fun LazyListScope.adminSectionCreatorPanel(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    item {
        val adminRoleStr by viewModel.adminRole.collectAsStateWithLifecycle()
        val supervisorPermissions by viewModel.authViewModel.currentSupervisorPermissions.collectAsStateWithLifecycle()
        if (!PermissionGuard.hasPermission(
                role = RoleManager.fromRoleString(adminRoleStr),
                permission = PermissionGuard.PERMISSION_SECTIONS,
                supervisorGrantedPermissions = supervisorPermissions
            )
        ) {
            PermissionGuard.UnauthorizedView()
            return@item
        }

        val canCreateSec = PermissionGuard.canPerformAction(adminRoleStr, "SEC", "CREATE_NEW", supervisorPermissions) ||
            PermissionGuard.canPerformAction(adminRoleStr, "SEC", "LAUNCH_SYNC", supervisorPermissions)
        val canSetType = PermissionGuard.canPerformAction(adminRoleStr, "SEC", "SET_TYPE", supervisorPermissions)
        val canLinkMap = PermissionGuard.canPerformAction(adminRoleStr, "SEC", "LINK_MAP", supervisorPermissions)
        val canLinkOrders = PermissionGuard.canPerformAction(adminRoleStr, "SEC", "LINK_ORDERS", supervisorPermissions)
        val canLinkPayment = PermissionGuard.canPerformAction(adminRoleStr, "SEC", "LINK_PAYMENT", supervisorPermissions)
        val canEnableNotif = PermissionGuard.canPerformAction(adminRoleStr, "SEC", "ENABLE_NOTIF", supervisorPermissions)
        val canEnableBookings = PermissionGuard.canPerformAction(adminRoleStr, "SEC", "ENABLE_BOOKINGS", supervisorPermissions)

        val context = LocalContext.current

        var newSecName by remember { mutableStateOf("") }
        var newSecType by remember { mutableStateOf("DELIVERY") } // DELIVERY, WALLET, CUSTOM
        var newSecIcon by remember { mutableStateOf("🚀") }
        var linkToMap by remember { mutableStateOf(true) }
        var linkToOrders by remember { mutableStateOf(true) }
        var linkToPayment by remember { mutableStateOf(true) }
        var secNotifications by remember { mutableStateOf(true) }
        var secBookings by remember { mutableStateOf(true) }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF78350F).copy(alpha = 0.25f)),
            border = BorderStroke(1.dp, Color(0xFFF59E0B)),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Text(
                text = "⚠️ ملاحظة: الأقسام المخصصة تُحفظ حالياً في قاعدة البيانات فقط ولا تُعرض تلقائياً بعد في الشاشة الرئيسية.",
                fontSize = 11.5.sp,
                color = Color(0xFFFCD34D),
                modifier = Modifier.padding(10.dp)
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("➕ إضافة قسم جديد ومحافظ رقمية وتوصيل شامل", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                Text("إنشاء قسم جديد بالكامل (مثل التوصيل، المحافظ الرقمية الداخلية، أو أي قسم خدمي) مع ربطه بالشاشات والطلبات والمحافظ:", fontSize = 11.sp, color = themeColors.textSecondary)

                OutlinedTextField(
                    value = newSecName,
                    onValueChange = { newSecName = it },
                    enabled = canCreateSec,
                    label = { Text("اسم القسم الجديد (مثال: خدمة التوصيل السريع، المحفظة الرقمية)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                Text("تصنيف وطبيعة القسم:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("DELIVERY" to "قسم التوصيل 🚚", "WALLET" to "محفظة رقمية 💳", "CUSTOM" to "قسم خدمي عام 🌟").forEach { (t, lbl) ->
                        FilterChip(
                            selected = newSecType == t,
                            enabled = canSetType,
                            onClick = { if (canSetType) newSecType = t },
                            label = { Text(lbl, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = themeColors.accent, selectedLabelColor = Color.Black)
                        )
                    }
                }

                OutlinedTextField(
                    value = newSecIcon,
                    onValueChange = { newSecIcon = it },
                    enabled = canCreateSec,
                    label = { Text("أيقونة أو إيموجي القسم الجديد") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                Text("الربط والتحكم بالخدمات المرتبطة:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = linkToMap, enabled = canLinkMap, onCheckedChange = { linkToMap = it }); Spacer(modifier = Modifier.width(8.dp)); Text("ربط القسم بشاشة الخرائط والمواقع 🗺️", color = Color.White, fontSize = 11.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = linkToOrders, enabled = canLinkOrders, onCheckedChange = { linkToOrders = it }); Spacer(modifier = Modifier.width(8.dp)); Text("ربط القسم بشاشة الطلبات (طلباتي) 📦", color = Color.White, fontSize = 11.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = linkToPayment, enabled = canLinkPayment, onCheckedChange = { linkToPayment = it }); Spacer(modifier = Modifier.width(8.dp)); Text("ربط القسم بشاشة الدفع والمحافظ والتحقق 💳", color = Color.White, fontSize = 11.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = secNotifications, enabled = canEnableNotif, onCheckedChange = { secNotifications = it }); Spacer(modifier = Modifier.width(8.dp)); Text("تمكين إشعارات التنبيه المباشرة للقسم 🔔", color = Color.White, fontSize = 11.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = secBookings, enabled = canEnableBookings, onCheckedChange = { secBookings = it }); Spacer(modifier = Modifier.width(8.dp)); Text("تمكين نظام الحجوزات وإدارة الطلبات للقسم 📅", color = Color.White, fontSize = 11.sp) }
                }

                Button(
                    onClick = {
                        if (!canCreateSec) {
                            Toast.makeText(context, "ليس لديك صلاحية إنشاء قسم جديد", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val cleanName = newSecName.trim()
                        if (cleanName.isNotBlank()) {
                            val cleanIcon = newSecIcon.trim().ifBlank { "🚀" }
                            viewModel.addNewCategory(
                                nameAr = cleanName,
                                nameEn = cleanName,
                                icon = cleanIcon,
                                description = newSecType,
                                parentId = "",
                                isMainCategory = true
                            )
                            val secKey = cleanName.replace(Regex("[^a-zA-Z0-9\u0600-\u06FF]"), "_").ifBlank { "sec_${System.currentTimeMillis()}" }
                            val secConfig = mapOf<String, Any>(
                                "name" to cleanName,
                                "type" to newSecType,
                                "icon" to cleanIcon,
                                "linkToMap" to linkToMap,
                                "linkToOrders" to linkToOrders,
                                "linkToPayment" to linkToPayment,
                                "notifications" to secNotifications,
                                "bookings" to secBookings,
                                "createdAt" to System.currentTimeMillis()
                            )
                            viewModel.db.collection("settings").document("custom_sections")
                                .set(mapOf("sections" to mapOf(secKey to secConfig), "updatedAt" to System.currentTimeMillis()), SetOptions.merge())
                                .addOnSuccessListener {
                                    Toast.makeText(context, "🚀 تمت إضافة القسم وحفظ إعداداته سحابياً بنجاح تام!", Toast.LENGTH_LONG).show()
                                }
                                .addOnFailureListener { err ->
                                    Toast.makeText(context, "تم إنشاء القسم ولكن تعذر حفظ خصائص الربط: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                                }
                            newSecName = ""
                        } else {
                            Toast.makeText(context, "⚠️ الرجاء إدخال اسم القسم الجديد", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = canCreateSec,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("إنشاء وتفعيل القسم الجديد فورياً 🚀", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
