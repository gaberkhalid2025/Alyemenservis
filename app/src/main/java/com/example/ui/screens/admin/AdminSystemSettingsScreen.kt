package com.example.ui.screens.admin

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import com.example.ui.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.*
import com.example.data.models.*
import com.example.ui.MainViewModel
import com.example.utils.VisualThemePalette
import com.example.ui.screens.admin.components.*

@Composable
fun AdminSystemSettingsScreenContent(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()

    var systemVersion by remember(settingsState.appVersion) {
        mutableStateOf(if (settingsState.appVersion.isNotBlank()) settingsState.appVersion else "2.6.0")
    }
    var minRequiredVersion by remember { mutableStateOf("2.5.0") }
    var forceUpdateEnabled by remember { mutableStateOf(false) }
    var updateDownloadUrl by remember(settingsState.appDownloadUrl) {
        mutableStateOf(if (settingsState.appDownloadUrl.isNotBlank()) settingsState.appDownloadUrl else "https://yemen-services.app/download")
    }
    var valhallaTilesUrl by remember {
        mutableStateOf(viewModel.preferenceHelper.getValhallaTilesUrl(context))
    }

    var defaultLanguage by remember(settingsState.appLanguage) {
        mutableStateOf(if (settingsState.appLanguage.equals("en", ignoreCase = true)) "English" else "العربية")
    }
    var showLanguageToggle by remember(settingsState.showLangIcon) { mutableStateOf(settingsState.showLangIcon) }
    var autoDetectLanguage by remember { mutableStateOf(true) }
    var forceRtlDirection by remember { mutableStateOf(true) }

    var defaultCurrency by remember { mutableStateOf("ريال يمني (YER)") }
    var appDisplayName by remember(settingsState.appName) { mutableStateOf(settingsState.appName) }
    var welcomeMessage by remember(settingsState.welcomeMessage) { mutableStateOf(settingsState.welcomeMessage) }
    var defaultThemeMode by remember { mutableStateOf("الوضع الداكن (Dark)") }

    LaunchedEffect(Unit) {
        viewModel.db.collection("settings").document("main_settings").get()
            .addOnSuccessListener { doc ->
                if (doc != null && doc.exists()) {
                    doc.getString("minRequiredVersion")?.let { if (it.isNotBlank()) minRequiredVersion = it }
                    doc.getBoolean("forceUpdateEnabled")?.let { forceUpdateEnabled = it }
                    doc.getString("defaultLanguage")?.let { if (it.isNotBlank()) defaultLanguage = it }
                    doc.getBoolean("autoDetectLanguage")?.let { autoDetectLanguage = it }
                    doc.getBoolean("forceRtlDirection")?.let { forceRtlDirection = it }
                    doc.getString("defaultCurrency")?.let { if (it.isNotBlank()) defaultCurrency = it }
                    doc.getString("defaultThemeMode")?.let { if (it.isNotBlank()) defaultThemeMode = it }
                }
            }
    }

    val languages = listOf("العربية", "English")
    val currencies = listOf("ريال يمني (YER)", "ريال سعودي (SAR)", "دولار أمريكي (USD)")
    val themes = listOf("الوضع الداكن (Dark)", "الوضع الفاتح (Light)", "تلقائي النظام")

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. بطاقة إصدار النظام والتحديثات
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Build, contentDescription = null, tint = themeColors.accent)
                    Text("🚀 إصدار النظام والتحديثات البرمجية", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                OutlinedTextField(
                    value = systemVersion,
                    onValueChange = { systemVersion = it },
                    label = { Text("إصدار النظام الحالي (System Version)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                OutlinedTextField(
                    value = minRequiredVersion,
                    onValueChange = { minRequiredVersion = it },
                    label = { Text("الحد الأدنى المطلوب للإصدار (Min Version)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("إلزام المستخدمين بالتحديث الفوري", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("منع العملاء من استخدام الإصدارات الأقدم وإلزامهم بالترقية", fontSize = 10.sp, color = Color.Gray)
                    }
                    Switch(checked = forceUpdateEnabled, onCheckedChange = { forceUpdateEnabled = it })
                }

                OutlinedTextField(
                    value = updateDownloadUrl,
                    onValueChange = { updateDownloadUrl = it },
                    label = { Text("رابط المتجر الرسمي للتحديث (Google Play URL)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                OutlinedTextField(
                    value = valhallaTilesUrl,
                    onValueChange = { valhallaTilesUrl = it },
                    label = { Text("🗺️ رابط حزمة خرائط الملاحة الأوفلاين (Valhalla Tiles ZIP)") },
                    placeholder = { Text("https://github.com/.../yemen_valhalla_tiles.zip") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )
            }
        }

        // 2. بطاقة تفضيلات اللغات
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = Color(0xFF60A5FA))
                    Text("🌐 تفضيلات اللغات والترجمة", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                }

                Text("اللغة الافتراضية للنظام:", fontSize = 11.5.sp, color = themeColors.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(languages) { lang ->
                        val isSelected = lang == defaultLanguage
                        Surface(
                            color = if (isSelected) themeColors.accent else themeColors.secondary,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, if (isSelected) themeColors.accent else themeColors.border),
                            modifier = Modifier.heightIn(min = 48.dp).clickable { defaultLanguage = lang }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                Text(lang, color = if (isSelected) themeColors.scheme.onTertiary else themeColors.textPrimary, fontSize = 11.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("إظهار زر تبديل اللغة في القائمة السفلية", fontSize = 12.sp, color = themeColors.textPrimary)
                    Switch(checked = showLanguageToggle, onCheckedChange = { showLanguageToggle = it })
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("اكتشاف لغة الجهاز تلقائياً", fontSize = 12.sp, color = themeColors.textPrimary)
                    Switch(checked = autoDetectLanguage, onCheckedChange = { autoDetectLanguage = it })
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("فرض الاتجاه من اليمين لليسار (RTL Support)", fontSize = 12.sp, color = themeColors.textPrimary)
                    Switch(checked = forceRtlDirection, onCheckedChange = { forceRtlDirection = it })
                }
            }
        }

        // 3. تفضيلات النظام العامة والعملات
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, themeColors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = themeColors.accent)
                    Text("🎛️ تفضيلات النظام العامة والعملات", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                }

                OutlinedTextField(
                    value = appDisplayName,
                    onValueChange = { appDisplayName = it },
                    label = { Text("اسم التطبيق الرسمي") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary,
                        focusedBorderColor = themeColors.accent,
                        unfocusedBorderColor = themeColors.border
                    )
                )

                OutlinedTextField(
                    value = welcomeMessage,
                    onValueChange = { welcomeMessage = it },
                    label = { Text("رسالة الترحيب في الواجهة الرئيسية") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary,
                        focusedBorderColor = themeColors.accent,
                        unfocusedBorderColor = themeColors.border
                    )
                )

                Text("العملة الرسمية المعتمدة:", fontSize = 11.5.sp, color = themeColors.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(currencies) { curr ->
                        val isSelected = curr == defaultCurrency
                        Surface(
                            color = if (isSelected) themeColors.accent else themeColors.secondary,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, if (isSelected) themeColors.accent else themeColors.border),
                            modifier = Modifier.heightIn(min = 48.dp).clickable { defaultCurrency = curr }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                Text(curr, color = if (isSelected) themeColors.scheme.onTertiary else themeColors.textPrimary, fontSize = 11.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Text("مظهر النظام الافتراضي:", fontSize = 11.5.sp, color = themeColors.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(themes) { thm ->
                        val isSelected = thm == defaultThemeMode
                        Surface(
                            color = if (isSelected) themeColors.accent else themeColors.secondary,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, if (isSelected) themeColors.accent else themeColors.border),
                            modifier = Modifier.heightIn(min = 48.dp).clickable { defaultThemeMode = thm }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                Text(thm, color = if (isSelected) themeColors.scheme.onTertiary else themeColors.textPrimary, fontSize = 11.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        var isSavingSettings by remember { mutableStateOf(false) }

        Button(
            onClick = {
                if (isSavingSettings) return@Button
                isSavingSettings = true
                val langCode = if (defaultLanguage == "English") "en" else "ar"
                val now = System.currentTimeMillis()
                val updated = settingsState.copy(
                    appName = appDisplayName,
                    welcomeMessage = welcomeMessage,
                    appVersion = systemVersion,
                    appDownloadUrl = updateDownloadUrl,
                    showLangIcon = showLanguageToggle,
                    appLanguage = langCode,
                    ownerPassword = ""
                )
                viewModel.preferenceHelper.setValhallaTilesUrl(context, valhallaTilesUrl)
                viewModel.db.collection("settings").document("navigation_settings").set(
                    mapOf("valhallaTilesDownloadUrl" to valhallaTilesUrl, "updatedAt" to now),
                    com.google.firebase.firestore.SetOptions.merge()
                ).addOnSuccessListener {
                    context.getSharedPreferences("yemen_service_prefs", android.content.Context.MODE_PRIVATE)
                        .edit().putLong("nav_settings_last_sync_ms", now).apply()
                }.addOnFailureListener { err ->
                    com.example.utils.SafeLog.warn("AdminSettings", "Failed to update navigation settings: ${err.message}")
                }
                viewModel.db.collection("settings").document("main_settings").set(
                    mapOf(
                        "appName" to appDisplayName,
                        "welcomeMessage" to welcomeMessage,
                        "appVersion" to systemVersion,
                        "minRequiredVersion" to minRequiredVersion,
                        "forceUpdateEnabled" to forceUpdateEnabled,
                        "appDownloadUrl" to updateDownloadUrl,
                        "defaultLanguage" to defaultLanguage,
                        "appLanguage" to langCode,
                        "autoDetectLanguage" to autoDetectLanguage,
                        "forceRtlDirection" to forceRtlDirection,
                        "showLangIcon" to showLanguageToggle,
                        "defaultCurrency" to defaultCurrency,
                        "defaultThemeMode" to defaultThemeMode,
                        "updatedAt" to now
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                ).addOnSuccessListener {
                    isSavingSettings = false
                    viewModel.settingsViewModel._settings.value = updated
                    Toast.makeText(context, "✅ تم حفظ ومزامنة إعدادات وتفضيلات النظام سحابياً!", Toast.LENGTH_SHORT).show()
                }.addOnFailureListener { err ->
                    isSavingSettings = false
                    com.example.utils.SafeLog.warn("AdminSettings", "Failed saving main_settings", err)
                    Toast.makeText(context, "❌ تعذر حفظ الإعدادات: ${err.localizedMessage ?: "تحقق من الاتصال وحاول مجدداً"}", Toast.LENGTH_LONG).show()
                }
            },
            enabled = !isSavingSettings,
            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            if (isSavingSettings) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("جاري الحفظ والمزامنة...", color = Color.Black, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.width(8.dp))
                Text("💾 حفظ ومزامنة إعدادات النظام سحابياً", color = Color.Black, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

