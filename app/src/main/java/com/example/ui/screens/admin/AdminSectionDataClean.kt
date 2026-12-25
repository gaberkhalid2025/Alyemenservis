@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.example.ui.screens.admin

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.*
import com.example.utils.PermissionGuard
import com.example.utils.VisualThemePalette

internal fun LazyListScope.adminDataCleanSection(
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = state.context

    item {
        Spacer(modifier = Modifier.height(10.dp))
        Text("⚙️ تخصيص تصفية وتهيئة البيانات الفورية", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
        Text("حدد أنواع البيانات التي تريد مسحها أو نسخها وحفظها احتياطياً:", fontSize = 11.sp, color = themeColors.textSecondary)
        Spacer(modifier = Modifier.height(8.dp))
    }

    item {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("📁 تحديد الكل لإجراء العملية الشاملة", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                    Switch(
                        checked = state.wipeProvidersChecked && state.wipeBookingsChecked && state.wipeChatsChecked &&
                            state.wipeNotifsChecked && state.wipeReportsChecked && state.wipePendingChecked &&
                            state.wipeBannersChecked && state.wipeSupervisorsChecked && state.wipeCitiesChecked && state.wipeThemesChecked,
                        onCheckedChange = { allChecked ->
                            if (!PermissionGuard.hasPermission(state.adminRole, "CLN_SELECT_ALL", state.supervisorPermissions)) {
                                Toast.makeText(context, "🔒 ليس لديك صلاحية تحديد الكل للتنظيف", Toast.LENGTH_SHORT).show()
                                return@Switch
                            }
                            state.wipeProvidersChecked = allChecked
                            state.wipeBookingsChecked = allChecked
                            state.wipeChatsChecked = allChecked
                            state.wipeNotifsChecked = allChecked
                            state.wipeReportsChecked = allChecked
                            state.wipeCategoriesChecked = allChecked
                            state.wipePendingChecked = allChecked
                            state.wipeBannersChecked = allChecked
                            state.wipeSupervisorsChecked = allChecked
                            state.wipeCitiesChecked = allChecked
                            state.wipeThemesChecked = allChecked
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = themeColors.accent)
                    )
                }

                HorizontalDivider(color = themeColors.accent.copy(alpha = 0.2f))

                val itemsList = listOf(
                    Triple("الفنيين ومقدمي الخدمات الحقيقيين 👤", state.wipeProvidersChecked) { v: Boolean -> state.wipeProvidersChecked = v },
                    Triple("الحجوزات والطلبات المجدولة 📅", state.wipeBookingsChecked) { v: Boolean -> state.wipeBookingsChecked = v },
                    Triple("المحادثات وقنوات الشات المتبادلة 💬", state.wipeChatsChecked) { v: Boolean -> state.wipeChatsChecked = v },
                    Triple("الإشعارات الموجهة والمرسلة 🔔", state.wipeNotifsChecked) { v: Boolean -> state.wipeNotifsChecked = v },
                    Triple("بلاغات الشكاوى ومشاكل المستخدمين ⚠️", state.wipeReportsChecked) { v: Boolean -> state.wipeReportsChecked = v },
                    Triple("الأقسام وتصنيفات المهن (حذر) 📂", state.wipeCategoriesChecked) { v: Boolean -> state.wipeCategoriesChecked = v },
                    Triple("طلبات الانضمام والتسجيل المعلقة 📝", state.wipePendingChecked) { v: Boolean -> state.wipePendingChecked = v },
                    Triple("الإعلانات وبنرات واجهة التطبيق 📢", state.wipeBannersChecked) { v: Boolean -> state.wipeBannersChecked = v },
                    Triple("المشرفين والإداريين المساعدين 🔑", state.wipeSupervisorsChecked) { v: Boolean -> state.wipeSupervisorsChecked = v },
                    Triple("المحافظات والمدن المعتمدة 🗺️", state.wipeCitiesChecked) { v: Boolean -> state.wipeCitiesChecked = v },
                    Triple("قوالب الألوان المخصصة 🎨", state.wipeThemesChecked) { v: Boolean -> state.wipeThemesChecked = v }
                )

                itemsList.forEach { (label, isChecked, setChecked) ->
                    val toggleAction: (Boolean) -> Unit = { checked ->
                        if (PermissionGuard.hasPermission(state.adminRole, "CLN_SELECT_TYPES", state.supervisorPermissions)) {
                            setChecked(checked)
                        } else {
                            Toast.makeText(context, "🔒 ليس لديك صلاحية تحديد جداول التنظيف", Toast.LENGTH_SHORT).show()
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { toggleAction(!isChecked) }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, fontSize = 12.sp, color = Color.White, modifier = Modifier.weight(1f))
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = toggleAction,
                            colors = CheckboxDefaults.colors(checkedColor = themeColors.accent)
                        )
                    }
                }
            }
        }
    }

    item {
        Spacer(modifier = Modifier.height(10.dp))
        Text("📥 تصدير ونسخ البيانات المحددة (نسخة احتياطية):", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
        Spacer(modifier = Modifier.height(4.dp))
    }

    item {
        fun buildSelectedCols(): List<String> {
            val selectedCols = mutableListOf<String>()
            if (state.wipeProvidersChecked) selectedCols.add("providers")
            if (state.wipeBookingsChecked) selectedCols.add("bookings")
            if (state.wipeChatsChecked) selectedCols.add("chat_channels")
            if (state.wipeNotifsChecked) selectedCols.add("notifications")
            if (state.wipeReportsChecked) selectedCols.add("reports")
            if (state.wipeCategoriesChecked) selectedCols.add("categories")
            if (state.wipePendingChecked) selectedCols.add("pending_providers")
            if (state.wipeBannersChecked) selectedCols.add("banners")
            if (state.wipeSupervisorsChecked) selectedCols.add("supervisors")
            if (state.wipeCitiesChecked) selectedCols.add("cities")
            if (state.wipeThemesChecked) selectedCols.add("color_themes")
            return selectedCols
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "يمكنك حفظ البيانات المحددة ونقلها فوراً إلى أي هاتف آخر أو نسخها لحساب جوجل درايف الخاص بك لحفظها من الفقدان:",
                    fontSize = 11.sp,
                    color = themeColors.textSecondary
                )

                Button(
                    onClick = {
                        if (!PermissionGuard.hasPermission(state.adminRole, "CLN_EXPORT_BEFORE", state.supervisorPermissions)) {
                            Toast.makeText(context, "🔒 ليس لديك صلاحية نسخ البيانات قبل المسح", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        viewModel.exportSelectedCollectionsAsJson(buildSelectedCols()) { jsonString ->
                            val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val clipData = android.content.ClipData.newPlainText("YemenService_Backup_JSON", jsonString)
                            clipboardManager.setPrimaryClip(clipData)
                            Toast.makeText(context, "📋 تم نسخ البيانات المحددة بصيغة JSON بنجاح إلى ذاكرة الهاتف!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("📋 نسخ البيانات المحددة للحافظة (Clipboard)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                val jsonShareScope = rememberCoroutineScope()
                Button(
                    onClick = {
                        if (!PermissionGuard.hasPermission(state.adminRole, "CLN_SHARE_DATA", state.supervisorPermissions)) {
                            Toast.makeText(context, "🔒 ليس لديك صلاحية مشاركة وتصدير البيانات", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        viewModel.exportSelectedCollectionsAsJson(buildSelectedCols()) { jsonString ->
                            shareExportFile(
                                context = context,
                                scope = jsonShareScope,
                                fileName = "yemen_services_export_${System.currentTimeMillis()}.json",
                                mimeType = "application/json",
                                subject = "نسخة احتياطية - دليل خدمات اليمن",
                                chooserTitle = "تصدير نسخة البيانات الاحتياطية إلى:"
                            ) { jsonString }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.Share, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("☁️ نسخ لجوجل درايف / ذاكرة الهاتف ومشاركتها", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    item {
        Spacer(modifier = Modifier.height(10.dp))
        Text("🚨 منطقة التطهير الكلي والمسح النهائي:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Red)
        Spacer(modifier = Modifier.height(4.dp))
    }

    item {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF451A03)),
            border = BorderStroke(1.dp, Color.Red),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("تنبيه أمني صارم للغاية!", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Red)
                Text(
                    text = "الضغط على الزر أدناه سيقوم بحذف وإعادة تهيئة الأنواع المحددة أعلاه فقط فوراً! لن يتسنى لك مراجعة أو التراجع عن هذه البيانات بمجرد تأكيد المسح بالرمز السري.",
                    fontSize = 11.sp,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (PermissionGuard.hasPermission(state.adminRole, "CLN_REQUIRE_PASSWORD", state.supervisorPermissions)) {
                            state.showWipeConfirmDialog = true
                        } else {
                            Toast.makeText(context, "🔒 ليس لديك صلاحية المسح النهائي للبيانات", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("مسح كامل البيانات وإعادة بناء الدليل العظيم", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}
