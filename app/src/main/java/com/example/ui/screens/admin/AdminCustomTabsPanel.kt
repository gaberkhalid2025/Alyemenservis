@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.ui.screens.admin

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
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
import com.example.data.CustomProfileTabEntity

fun LazyListScope.adminCustomTabsPanel(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    customTabsListState: List<CustomProfileTabEntity>
) {
    item {
        val adminRoleStr by viewModel.adminRole.collectAsStateWithLifecycle()
        val supervisorPermissions by viewModel.authViewModel.currentSupervisorPermissions.collectAsStateWithLifecycle()
        val hasAccess = PermissionGuard.hasPermission(
            role = RoleManager.fromRoleString(adminRoleStr),
            permission = PermissionGuard.PERMISSION_CUSTOM_TABS,
            supervisorGrantedPermissions = supervisorPermissions
        )
        if (!hasAccess) {
            PermissionGuard.UnauthorizedView()
            return@item
        }
        Text("📑 تخصيص وتبويبات ملفات المشتركين والمحلات والعقارات", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
        Text("يمكن للأدمن إنشاء وتخصيص تبويبات ديناميكية جديدة تظهر في ملفات مقدمي الخدمة والمحلات والعقارات:", fontSize = 11.sp, color = themeColors.textSecondary)
        Spacer(modifier = Modifier.height(8.dp))
    }

    item {
        val adminRoleStr by viewModel.adminRole.collectAsStateWithLifecycle()
        val supervisorPermissions by viewModel.authViewModel.currentSupervisorPermissions.collectAsStateWithLifecycle()
        val hasAccess = PermissionGuard.hasPermission(
            role = RoleManager.fromRoleString(adminRoleStr),
            permission = PermissionGuard.PERMISSION_CUSTOM_TABS,
            supervisorGrantedPermissions = supervisorPermissions
        )
        if (!hasAccess) return@item

        val canCreateTab = PermissionGuard.canPerformAction(adminRoleStr, "TAB", "CREATE_NEW", supervisorPermissions)
        val context = LocalContext.current
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("إنشاء تبويب مخصص جديد ➕", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)

                var newTabTitle by remember { mutableStateOf("") }
                var newTabIcon by remember { mutableStateOf("📑") }
                var newTabTarget by remember { mutableStateOf("ALL") } // "ALL", "PROVIDERS", "STORES", "PROPERTIES"
                var newTabContent by remember { mutableStateOf("") }

                OutlinedTextField(
                    value = newTabTitle,
                    onValueChange = { newTabTitle = it },
                    label = { Text("عنوان التبويب (مثال: 📜 الآراء والشهادات، 💬 التقييمات، 💼 الأعمال)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                OutlinedTextField(
                    value = newTabIcon,
                    onValueChange = { newTabIcon = it },
                    label = { Text("رمز / أيقونة التبويب (إيموجي)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                Text("النطاق المستهدف للتبويب:", fontSize = 11.sp, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "ALL" to "الكل 🌐",
                        "PROVIDERS" to "الفنيين 👷",
                        "STORES" to "المحلات 🏪",
                        "PROPERTIES" to "العقارات 🏠"
                    ).forEach { (targetVal, label) ->
                        FilterChip(
                            selected = newTabTarget == targetVal,
                            onClick = { newTabTarget = targetVal },
                            label = { Text(label, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = themeColors.accent,
                                selectedLabelColor = Color.Black
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = newTabContent,
                    onValueChange = { newTabContent = it },
                    label = { Text("وصف أو نص التبويب الافتراضي (اختياري)") },
                    modifier = Modifier.fillMaxWidth().height(80.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                Button(
                    onClick = {
                        if (!canCreateTab) {
                            Toast.makeText(context, "ليس لديك صلاحية إنشاء تبويب مخصص", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (newTabTitle.trim().isEmpty()) {
                            Toast.makeText(context, "الرجاء كتابة عنوان التبويب", Toast.LENGTH_SHORT).show()
                        } else {
                            viewModel.saveCustomProfileTab(
                                CustomProfileTabEntity(
                                    title = newTabTitle.trim(),
                                    icon = newTabIcon.trim(),
                                    targetType = newTabTarget,
                                    contentHtmlOrText = newTabContent.trim(),
                                    isEnabled = true
                                )
                            )
                            newTabTitle = ""
                            newTabContent = ""
                            Toast.makeText(context, "تم حفظ التبويب بنجاح 📑", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = canCreateTab,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("إضافة التبويب فوراً", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    items(customTabsListState, key = { it.id }) { tab ->
        val adminRoleStr by viewModel.adminRole.collectAsStateWithLifecycle()
        val supervisorPermissions by viewModel.authViewModel.currentSupervisorPermissions.collectAsStateWithLifecycle()
        if (!PermissionGuard.hasPermission(
                role = RoleManager.fromRoleString(adminRoleStr),
                permission = PermissionGuard.PERMISSION_CUSTOM_TABS,
                supervisorGrantedPermissions = supervisorPermissions
            )
        ) {
            return@items
        }
        val canToggleTab = PermissionGuard.canPerformAction(adminRoleStr, "TAB", "TOGGLE_ACTIVE", supervisorPermissions)
        val canDeleteTab = PermissionGuard.canPerformAction(adminRoleStr, "TAB", "DELETE", supervisorPermissions)
        val context = LocalContext.current

        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${tab.icon} ${tab.title}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                    Text("المستهدف: ${when(tab.targetType) { "PROVIDERS" -> "الفنيين 👷"; "STORES" -> "المحلات 🏪"; "PROPERTIES" -> "العقارات 🏠"; else -> "الكل 🌐" }}", fontSize = 10.sp, color = themeColors.textSecondary)
                    if (tab.contentHtmlOrText.isNotEmpty()) {
                        Text(tab.contentHtmlOrText, fontSize = 9.sp, color = Color.Gray)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Switch(
                        checked = tab.isEnabled,
                        enabled = canToggleTab,
                        onCheckedChange = {
                            if (canToggleTab) {
                                viewModel.toggleCustomProfileTab(tab.id)
                            } else {
                                Toast.makeText(context, "ليس لديك صلاحية تفعيل أو تعطيل التبويب", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    IconButton(
                        onClick = {
                            if (canDeleteTab) {
                                viewModel.deleteCustomProfileTab(tab.id)
                            } else {
                                Toast.makeText(context, "ليس لديك صلاحية حذف التبويب", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = canDeleteTab,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف التبويب", tint = if (canDeleteTab) Color.Red else Color.Gray)
                    }
                }
            }
        }
    }
}
