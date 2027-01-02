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

        val context = LocalContext.current

        var newSecName by remember { mutableStateOf("") }
        var newSecType by remember { mutableStateOf("DELIVERY") } // DELIVERY, WALLET, CUSTOM
        var newSecIcon by remember { mutableStateOf("🚀") }

        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("➕ إضافة قسم رئيسي جديد إلى الدليل", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                Text("أضف قسماً رئيسياً جديداً ليظهر مباشرة ضمن تصنيفات الدليل:", fontSize = 11.sp, color = themeColors.textSecondary)

                OutlinedTextField(
                    value = newSecName,
                    onValueChange = { newSecName = it },
                    enabled = canCreateSec,
                    label = { Text("اسم القسم الجديد (مثال: خدمة التوصيل السريع)") },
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
                            newSecName = ""
                            Toast.makeText(context, "🚀 تمت إضافة القسم ($cleanName) إلى تصنيفات الدليل!", Toast.LENGTH_SHORT).show()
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
