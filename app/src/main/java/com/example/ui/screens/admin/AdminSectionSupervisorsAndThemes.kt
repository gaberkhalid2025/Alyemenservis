@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.example.ui.screens.admin

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.AdminPermissionsRegistry
import com.example.data.models.PermissionCategory
import com.example.ui.*
import com.example.utils.PermissionGuard
import com.example.utils.VisualThemePalette

internal fun LazyListScope.adminSupervisorsAndThemesSection(
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = state.context
    val settingsState = state.settingsState
    val supervisorsList = state.supervisorsList
    val colorPalettesList = state.colorPalettesList

    item {
        Text("👥 إدارة حسابات المشرفين وصلاحيات التطبيق (مزامنة فورية)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
        Spacer(modifier = Modifier.height(4.dp))
    }

    item {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("أضف مشرفاً جديداً بكلمة مرور وصلاحية محددة:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)

                OutlinedTextField(
                    value = state.supervisorInputName,
                    onValueChange = { state.supervisorInputName = it },
                    label = { Text("اسم المشرف الكامل") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                OutlinedTextField(
                    value = state.supervisorInputEmail,
                    onValueChange = { state.supervisorInputEmail = it },
                    label = { Text("البريد الإلكتروني لتسجيل دخول المشرف") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                OutlinedTextField(
                    value = state.supervisorInputPasscode,
                    onValueChange = { state.supervisorInputPasscode = it },
                    label = { Text("كلمة مرور الدخول (6 أحرف على الأقل)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                Text("اختر الأدوار والصلاحيات الأمنية للمشرف المضاف (يمكنك اختيار صلاحية واحدة أو أكثر):", color = themeColors.textSecondary, fontSize = 10.sp)
                val roles = listOf("SUPPORT" to "دعم فني", "AUDITOR" to "مدقق ومراقب", "ADMIN" to "مدير رئيسي", "OPERATIONS" to "عمليات")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    roles.forEach { (roleKey, roleName) ->
                        val isSel = state.supervisorInputRole.split(",").contains(roleKey)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSel) themeColors.accent else themeColors.surface)
                                .clickable {
                                    val currentSelected = state.supervisorInputRole.split(",").filter { it.isNotEmpty() }.toMutableList()
                                    if (currentSelected.contains(roleKey)) {
                                        currentSelected.remove(roleKey)
                                    } else {
                                        currentSelected.add(roleKey)
                                    }
                                    if (currentSelected.isEmpty()) {
                                        currentSelected.add("SUPPORT")
                                    }
                                    state.supervisorInputRole = currentSelected.joinToString(",")
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(roleName, fontSize = 9.sp, color = if (isSel) themeColors.scheme.onTertiary else themeColors.textPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                AdminPermissionsSelectorView(
                    themeColors = themeColors,
                    selectedPermissions = state.supervisorInputPermissions,
                    onPermissionsChanged = { state.supervisorInputPermissions = it }
                )

                Button(
                    onClick = {
                        if (!PermissionGuard.hasPermission(state.adminRole, "SUP_ADD_NEW", state.supervisorPermissions)) {
                            Toast.makeText(context, "🔒 ليس لديك صلاحية إضافة المشرفين", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val supName = state.supervisorInputName.trim()
                        val supEmail = state.supervisorInputEmail.trim()
                        val supPass = state.supervisorInputPasscode.trim()
                        if (supName.isNotEmpty() && supEmail.contains("@") && supPass.length >= 6) {
                            viewModel.addSupervisor(
                                name = supName,
                                role = state.supervisorInputRole,
                                passcode = supPass,
                                permissions = state.supervisorInputPermissions,
                                email = supEmail
                            )
                            state.supervisorInputName = ""
                            state.supervisorInputEmail = ""
                            state.supervisorInputPasscode = ""
                            state.supervisorInputPermissions = emptyList()
                        } else if (supName.isEmpty() || supEmail.isEmpty() || supPass.isEmpty()) {
                            Toast.makeText(context, "الرجاء تعبئة الاسم والبريد الإلكتروني وكلمة المرور أولاً!", Toast.LENGTH_SHORT).show()
                        } else if (!supEmail.contains("@")) {
                            Toast.makeText(context, "يرجى إدخال بريد إلكتروني صحيح للمشرف", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "كلمة مرور المشرف يجب أن تكون 6 أحرف على الأقل", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("إضافة المشرف وتثبيت الصلاحيات 🛡️", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }
    }

    if (supervisorsList.isNotEmpty()) {
        item {
            Text("📋 قائمة المشرفين المسجلين في النظام الآن:", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
        }

        items(supervisorsList, key = { it.id }) { sup ->
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sup.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                            if (sup.email.isNotBlank()) {
                                Text("📧 ${sup.email}", fontSize = 10.sp, color = themeColors.textSecondary)
                            }
                            val displayRoles = sup.role.split(",").map { r ->
                                when (r.trim()) {
                                    "ADMIN" -> "مدير رئيسي 👑"
                                    "AUDITOR" -> "مدقق ومراقب 🔍"
                                    "OPERATIONS" -> "عمليات ميدانية 🚗"
                                    "SUPPORT" -> "دعم فني 📞"
                                    else -> r.trim()
                                }
                            }.joinToString(" + ")
                            val totalRegistryCount = AdminPermissionsRegistry.allPermissions.size
                            Text(
                                "الصلاحيات الممنوحة: $displayRoles (${if (sup.permissions.isEmpty()) "كاملة/افتراضية" else "${sup.permissions.size}/$totalRegistryCount مخصصة"})",
                                fontSize = 10.sp,
                                color = themeColors.accent
                            )
                            Text(
                                "رمز الدخول: مشفر وآمن 🔒 (يمكن تعيين رمز جديد من التعديل)",
                                fontSize = 10.5.sp,
                                color = themeColors.textSecondary
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (PermissionGuard.hasPermission(state.adminRole, "SUP_EDIT", state.supervisorPermissions)) {
                                        state.editingSupervisorObj = sup
                                    } else {
                                        Toast.makeText(context, "🔒 ليس لديك صلاحية تعديل المشرفين", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Edit, contentDescription = "تعديل المشرف", tint = Color.Green, modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = {
                                    if (PermissionGuard.hasPermission(state.adminRole, "SUP_DELETE", state.supervisorPermissions)) {
                                        viewModel.removeSupervisor(sup.id)
                                    } else {
                                        Toast.makeText(context, "🔒 ليس لديك صلاحية حذف المشرفين", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = "حذف المشرف", tint = Color.Red, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    item {
        val totalPermissionsCount = AdminPermissionsRegistry.allPermissions.size
        val totalCategoriesCount = PermissionCategory.entries.size
        Spacer(modifier = Modifier.height(10.dp))
        Text("🛡️ مصفوفة الصلاحيات الشاملة للنظام ($totalPermissionsCount صلاحية موزعة على $totalCategoriesCount مجالاً)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
        Spacer(modifier = Modifier.height(4.dp))
    }

    item {
        val totalPermissionsCount = AdminPermissionsRegistry.allPermissions.size
        val totalCategoriesCount = PermissionCategory.entries.size
        var showAll538Matrix by rememberSaveable { mutableStateOf(false) }
        var matrixSearchQuery by rememberSaveable { mutableStateOf("") }

        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = themeColors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "$totalPermissionsCount صلاحية أمنية معتمدة ومتزامنة",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    Button(
                        onClick = { showAll538Matrix = !showAll538Matrix },
                        colors = ButtonDefaults.buttonColors(containerColor = if (showAll538Matrix) themeColors.surface else themeColors.accent),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (showAll538Matrix) "إخفاء المصفوفة ▲" else "عرض الكل ($totalPermissionsCount) ▼",
                            color = if (showAll538Matrix) themeColors.textPrimary else themeColors.scheme.onTertiary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = "تغطي المنظومة $totalCategoriesCount مجالاً وقطاعاً إدارياً شاملاً يضم $totalPermissionsCount صلاحية دقيقة ومفصلة: البوابة الخلفية، طلبات الانضمام، الإضافة اليدوية، المحلات والمراكز التجارية، المطاعم، المراكز الطبية، العقارات، الوظائف، المتقدمين، الإحصائيات، الحجوزات، المحادثات، أعضاء الدليل، كلمات المرور، البنرات، الأقسام، المدن، الشكاوى، ترقيات VIP، المشرفين، الألوان، الإشعارات، النسخ الاحتياطي، تنظيف البيانات، التقييمات، المكالمات، الكوبونات، المحظورين، المحذوفات، المدفوعات، المساعد الذكي، التبويبات المخصصة، الأيقونات الذهبية، الدردشات المتقدمة، تخصيص البطاقات، منشئ الأقسام، استمارات التسجيل، الصلاحيات والأدوار، الأمان والتدقيق، التوجيه التلقائي، الصيانة، وتحكم الخرائط.",
                    color = themeColors.textSecondary,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )

                if (showAll538Matrix) {
                    OutlinedTextField(
                        value = matrixSearchQuery,
                        onValueChange = { matrixSearchQuery = it },
                        label = { Text("بحث في مصفوفة الصلاحيات (الاسم أو الرمز)...", fontSize = 10.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary
                        )
                    )

                    val filteredCategories = remember(matrixSearchQuery) {
                        val q = matrixSearchQuery.trim().lowercase()
                        PermissionCategory.entries.mapNotNull { cat ->
                            val baseItems = AdminPermissionsRegistry.getByCategory(cat)
                            val matched = if (q.isEmpty()) baseItems else {
                                baseItems.filter {
                                    it.name.lowercase().contains(q) ||
                                        it.key.lowercase().contains(q) ||
                                        it.description.lowercase().contains(q)
                                }
                            }
                            if (matched.isNotEmpty()) cat to matched else null
                        }
                    }

                    filteredCategories.forEach { (cat, catItems) ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${cat.iconEmoji} ${cat.arabicTitle}",
                                            color = themeColors.accent,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                        Text(
                                            text = "${catItems.size} صلاحية",
                                            color = Color.Gray,
                                            fontSize = 10.sp
                                        )
                                    }

                                    catItems.forEach { perm ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${perm.id}. ${perm.name}",
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = perm.description,
                                                    color = Color.Gray,
                                                    fontSize = 8.sp,
                                                    maxLines = 1
                                                )
                                            }
                                            Text(
                                                text = perm.key,
                                                color = themeColors.accent.copy(alpha = 0.8f),
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold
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

    adminColorPalettesSection(state, viewModel, themeColors)
}
