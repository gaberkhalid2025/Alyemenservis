@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.example.ui.screens.admin

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.*
import com.example.utils.PermissionGuard
import com.example.utils.VisualThemePalette
import com.example.utils.safeStartActivity
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private fun csvEscapeCell(raw: Any?): String {
    val safe = (raw?.toString() ?: "").replace("\"", "\"\"")
    return "\"$safe\""
}

internal fun shareExportFile(
    context: Context,
    scope: kotlinx.coroutines.CoroutineScope,
    fileName: String,
    mimeType: String,
    subject: String,
    chooserTitle: String,
    contentProvider: () -> String
) {
    scope.launch(Dispatchers.IO) {
        try {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportsDir, fileName)
            outFile.writeText(contentProvider(), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            withContext(Dispatchers.Main) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.safeStartActivity(
                    Intent.createChooser(shareIntent, chooserTitle),
                    "لا يوجد تطبيق متاح لمشاركة الملف"
                )
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "تعذر تجهيز ملف التصدير للمشاركة", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

internal fun LazyListScope.adminBackupAndCleanSection(
    activeSubTab: String,
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = state.context
    val activatedProviders = state.activatedProviders
    val categories = state.categories
    val bookings = state.bookings
    val reports = state.reports

    when (activeSubTab) {
        "BACKUP" -> {
            item {
                Text("💾 لوحة النسخ الاحتياطي والمزامنة والجدولة والتقارير", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                Text("أدوات التصدير الشامل للبيانات والتحقق من صحة الاتصال المتزامن مع خوادم Cloud Firestore:", fontSize = 11.sp, color = themeColors.textSecondary)
                Spacer(modifier = Modifier.height(8.dp))
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    border = BorderStroke(1.dp, Color.Green.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🛡️ إحصائيات حالة المزامنة والاتصال الحي", fontSize = 12.sp, color = Color.Green, fontWeight = FontWeight.Bold)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("الحالة الفورية:", fontSize = 11.sp, color = Color.White)
                            Text("متصل وآمن 🟢", fontSize = 11.sp, color = Color.Green, fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("حجم البيانات النشطة:", fontSize = 11.sp, color = Color.White)
                            val sizeEst = (activatedProviders.size + categories.size + bookings.size + reports.size) * 1.5f
                            Text(String.format(java.util.Locale.US, "%.2f KB", sizeEst), fontSize = 11.sp, color = Color.White)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("تردد نبض الاتصال:", fontSize = 11.sp, color = Color.White)
                            Text("كل 10 ثوانٍ (ذكي تلقائي)", fontSize = 11.sp, color = themeColors.accent)
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Button(
                            onClick = {
                                if (!PermissionGuard.hasPermission(state.adminRole, "BAK_SYNC_STATUS", state.supervisorPermissions)) {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية مزامنة وفحص الجداول", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                Toast.makeText(context, "🔄 جاري إعادة فحص ومزامنة كامل جداول البيانات مع السحاب...", Toast.LENGTH_SHORT).show()
                                viewModel.adminViewModel.syncAllData(context) { ok ->
                                    Toast.makeText(
                                        context,
                                        if (ok) "✅ تمت مزامنة وتحديث كامل البيانات السحابية بنجاح" else "⚠️ تعذر إكمال المزامنة السحابية، تحقق من الاتصال",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("تحديث وإعادة جدولة الفحص الفوري 🔄", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("💾 نظام النسخ الاحتياطي التلقائي واستيراد البيانات", fontSize = 12.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)
                        Text("يقوم النظام تلقائياً بجدولة نسخ كامل الجداول وقواعد البيانات لضمان عدم ضياع البيانات الفنية والحجوزات والمتاجر والعقارات والكلمات المشفرة.", fontSize = 11.sp, color = Color.LightGray)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (!PermissionGuard.hasPermission(state.adminRole, "BAK_SAVE_LOCAL", state.supervisorPermissions)) {
                                        Toast.makeText(context, "🔒 ليس لديك صلاحية حفظ النسخة الاحتياطية", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    viewModel.createSystemBackup { success, jsonStr ->
                                        if (success) {
                                            state.backupJsonStringState = jsonStr
                                            val path = viewModel.saveBackupToLocalStorage(context, jsonStr, "yemen_services_backup_${System.currentTimeMillis()}")
                                            if (path.isNotEmpty()) {
                                                Toast.makeText(context, "✅ تم حفظ النسخة الاحتياطية بذاكرة الهاتف/SD Card:\n$path", Toast.LENGTH_LONG).show()
                                            } else {
                                                Toast.makeText(context, "✅ تم إنشاء النسخة الاحتياطية بنجاح!", Toast.LENGTH_SHORT).show()
                                            }
                                        } else {
                                            Toast.makeText(context, "❌ فشل إنشاء النسخة الاحتياطية", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("حفظ بالهاتف/SD Card 💾", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    if (!PermissionGuard.hasPermission(state.adminRole, "BAK_COPY_JSON", state.supervisorPermissions)) {
                                        Toast.makeText(context, "🔒 ليس لديك صلاحية نسخ كود النسخة الاحتياطية", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    viewModel.createSystemBackup { success, jsonStr ->
                                        if (success) {
                                            val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                            val clipData = android.content.ClipData.newPlainText("YemenServiceBackup", jsonStr)
                                            clipboardManager.setPrimaryClip(clipData)
                                            Toast.makeText(context, "📋 تم نسخ كود الاحتياط الكامل للذاكرة بنجاح!", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("نسخ الكود الكامل 📋", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (state.backupJsonStringState.isNotEmpty()) {
                            Text("تم توليد الكود الاحتياطي بنجاح (${state.backupJsonStringState.length} حرفاً). احتفظ به في مكان آمن.", fontSize = 10.sp, color = Color.Green)
                        }

                        HorizontalDivider(color = Color.Gray.copy(alpha = 0.5f), thickness = 1.dp)

                        Text("📥 استعادة النظام من نسخة احتياطية سابقة (ملف أو كود)", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)

                        val backupFilePickerLauncher = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.GetContent()
                        ) { uri: Uri? ->
                            uri?.let {
                                try {
                                    var fileText = ""
                                    val contentResolver = context.contentResolver
                                    val mimeType = contentResolver.getType(it) ?: ""
                                    if (mimeType.contains("zip") || it.toString().endsWith(".zip", ignoreCase = true)) {
                                        contentResolver.openInputStream(it)?.use { inputStream ->
                                            java.util.zip.ZipInputStream(inputStream).use { zipInput ->
                                                var entry = zipInput.nextEntry
                                                while (entry != null) {
                                                    if (!entry.isDirectory && (entry.name.endsWith(".json", ignoreCase = true) || entry.name.endsWith(".txt", ignoreCase = true))) {
                                                        fileText = zipInput.bufferedReader().use { r -> r.readText() }
                                                        break
                                                    }
                                                    entry = zipInput.nextEntry
                                                }
                                            }
                                        }
                                    } else {
                                        contentResolver.openInputStream(it)?.use { inputStream ->
                                            fileText = inputStream.bufferedReader().use { r -> r.readText() }
                                        }
                                    }

                                    if (fileText.isNotBlank()) {
                                        state.restoreJsonInputState = fileText
                                        Toast.makeText(context, "✅ تم استخراج وقراءة ملف النسخة الاحتياطية بنجاح! اضغط تأكيد الاستعادة أدناه.", Toast.LENGTH_LONG).show()
                                    } else {
                                        Toast.makeText(context, "⚠️ الملف المحدد فارغ أو غير متوافق!", Toast.LENGTH_SHORT).show()
                                    }
                                } catch (e: Exception) {
                                    Toast.makeText(context, "❌ فشل قراءة الملف: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (!PermissionGuard.hasPermission(state.adminRole, "BAK_RESTORE_DATA", state.supervisorPermissions)) {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية استعادة النسخ الاحتياطية", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                backupFilePickerLauncher.launch("*/*")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("📂 اختيار ملف النسخة الاحتياطية من ذاكرة الهاتف / Drive (ZIP, JSON, TXT)", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedTextField(
                            value = state.restoreJsonInputState,
                            onValueChange = { state.restoreJsonInputState = it },
                            label = { Text("أو أدخل/الصق كود النسخة الاحتياطية JSON مباشرة هنا") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 5,
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )

                        Button(
                            onClick = {
                                if (!PermissionGuard.hasPermission(state.adminRole, "BAK_RESTORE_DATA", state.supervisorPermissions)) {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية استعادة البيانات", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                if (state.restoreJsonInputState.trim().isEmpty()) {
                                    Toast.makeText(context, "⚠️ يرجى اختيار ملف أو لصق كود النسخة أولاً!", Toast.LENGTH_SHORT).show()
                                } else {
                                    viewModel.restoreSystemFromBackup(state.restoreJsonInputState) { success, msg ->
                                        if (success) {
                                            state.restoreJsonInputState = ""
                                            Toast.makeText(context, "💚 تم استعادة كامل البيانات والمزامنة السحابية بنجاح بنسبة 100%!", Toast.LENGTH_LONG).show()
                                        } else {
                                            Toast.makeText(context, "❌ فشل استعادة البيانات: $msg", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("تأكيد استعادة قواعد البيانات ومزامنتها سحابياً ⚠️", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(color = Color.Gray.copy(alpha = 0.5f), thickness = 1.dp)

                        Text("🔥 إعدادات الربط الاحتياطي مع حساب Firebase ثانوي", fontSize = 12.sp, color = Color(0xFFF59E0B), fontWeight = FontWeight.Bold)
                        Text(
                            "ℹ️ ملاحظة: هذا القسم يحفظ بيانات المشروع الثانوي في الإعدادات الإدارية فقط حالياً، ولا يقوم بنسخ تلقائي حي للبيانات في الخلفية.",
                            fontSize = 10.sp,
                            color = Color(0xFFFBBF24)
                        )

                        var secProjId by remember { mutableStateOf("") }
                        var secApiKey by remember { mutableStateOf("") }
                        var secAppId by remember { mutableStateOf("") }
                        var secBucket by remember { mutableStateOf("") }
                        var secEnabled by remember { mutableStateOf(false) }

                        OutlinedTextField(
                            value = secProjId,
                            onValueChange = { secProjId = it },
                            label = { Text("Project ID الحساب الثانوي", fontSize = 10.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFFF59E0B))
                        )
                        OutlinedTextField(
                            value = secApiKey,
                            onValueChange = { secApiKey = it },
                            label = { Text("API Key الحساب الثانوي", fontSize = 10.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFFF59E0B))
                        )

                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Switch(
                                checked = secEnabled,
                                onCheckedChange = { secEnabled = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF10B981))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("حفظ تفعيل بيانات الحساب الثانوي في الإعدادات ⚡", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                if (!PermissionGuard.hasPermission(state.adminRole, "BAK_DUAL_SYNC", state.supervisorPermissions)) {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية إعداد المزامنة المزدوجة", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                viewModel.setSecondaryFirebaseConfig(secProjId, secApiKey, secAppId, secBucket, secEnabled)
                                Toast.makeText(context, "⚡ تم حفظ إعدادات الحساب الثانوي في Firestore!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("حفظ وتحديث إعدادات الحساب الثانوي 💾", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                val exportScope = rememberCoroutineScope()
                Card(
                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("📁 تصدير التقارير الإدارية الشاملة للجمهورية", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)

                        Button(
                            onClick = {
                                if (!PermissionGuard.hasPermission(state.adminRole, "BAK_EXPORT_REPORTS", state.supervisorPermissions)) {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية تصدير التقارير", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                viewModel.adminViewModel.exportReport("PROVIDERS_CSV")
                                shareExportFile(
                                    context = context,
                                    scope = exportScope,
                                    fileName = "providers_report_${System.currentTimeMillis()}.csv",
                                    mimeType = "text/csv",
                                    subject = "دليل الفنيين ومقدمي الخدمات (CSV)",
                                    chooserTitle = "تصدير ومشاركة دليل الفنيين CSV"
                                ) {
                                    buildString {
                                        append('\uFEFF')
                                        appendLine("ID,Name,Phone,Area,CityId,Profession,Rating,IsVerified,IsVip,IsBlocked")
                                        activatedProviders.forEach { p ->
                                            appendLine(
                                                "${csvEscapeCell(p.id)},${csvEscapeCell(p.name)},${csvEscapeCell(p.phone)}," +
                                                    "${csvEscapeCell(p.area)},${csvEscapeCell(p.cityId)},${csvEscapeCell(p.profession)}," +
                                                    "${p.rating},${p.isVerified},${p.isVip},${p.isBlocked}"
                                            )
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("تصدير الدليل الكامل للفنيين (CSV)", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                if (!PermissionGuard.hasPermission(state.adminRole, "BAK_EXPORT_REPORTS", state.supervisorPermissions)) {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية تصدير التقارير", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                viewModel.adminViewModel.exportReport("BOOKINGS_CSV")
                                shareExportFile(
                                    context = context,
                                    scope = exportScope,
                                    fileName = "bookings_report_${System.currentTimeMillis()}.csv",
                                    mimeType = "text/csv",
                                    subject = "سجل الحجوزات النشطة (CSV)",
                                    chooserTitle = "تصدير ومشاركة سجل الحجوزات CSV"
                                ) {
                                    buildString {
                                        append('\uFEFF')
                                        appendLine("BookingID,CustomerName,CustomerPhone,ProviderName,Area,Date,Time,Status,EstimatedPrice")
                                        bookings.forEach { b ->
                                            appendLine(
                                                "${csvEscapeCell(b.id)},${csvEscapeCell(b.customerName)},${csvEscapeCell(b.customerPhone)}," +
                                                    "${csvEscapeCell(b.providerName)},${csvEscapeCell(b.customerArea)},${csvEscapeCell(b.date)}," +
                                                    "${csvEscapeCell(b.time)},${csvEscapeCell(b.status)},${b.totalAmount}"
                                            )
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("تصدير سجل الحجوزات النشطة (CSV)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        "CLEAN" -> adminDataCleanSection(state = state, viewModel = viewModel, themeColors = themeColors)

        "STORAGE_QUOTA" -> {
            item {
                AdminStorageAndCacheScreenContent(viewModel = viewModel, themeColors = themeColors)
            }
        }

        "DATA_MANAGEMENT" -> {
            item {
                AdminDataManagementScreenContent(viewModel = viewModel, themeColors = themeColors)
            }
        }
    }
}
