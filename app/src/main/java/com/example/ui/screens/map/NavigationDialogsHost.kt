package com.example.ui.screens.map

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.utils.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 🗨️ NavigationDialogsHost
 * استضافة جميع الحوارات المنبثقة لشاشة الملاحة:
 * تأكيد الخروج، تأكيد إضافة محطة، البحث عن محطة توقف، إعداد الصوت واللهجة، وتحميل حزمة الأوفلاين
 */
@Composable
internal fun NavigationDialogsHost(
    context: Context,
    scope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    userLat: Double,
    userLng: Double,
    nearbyProviders: List<ProviderEntity>,
    nearbyStores: List<StoreEntity>,
    downloadUrl: String,
    showExitConfirm: Boolean,
    onDismissExitConfirm: () -> Unit,
    onConfirmFinishNavigation: () -> Unit,
    pendingStop: NavWaypoint?,
    onDismissPendingStop: () -> Unit,
    onAddWaypoint: (NavWaypoint) -> Unit,
    showAddStopDialog: Boolean,
    onDismissAddStopDialog: () -> Unit,
    showVoiceSetupDialog: Boolean,
    onDismissVoiceSetupDialog: () -> Unit,
    voiceState: ArabicNavigationVoiceEngine.VoiceEngineState,
    dialectVoice: Boolean,
    onToggleDialect: (Boolean) -> Unit,
    voicePrefs: SharedPreferences,
    voiceEngine: ArabicNavigationVoiceEngine,
    showDownloadDialog: Boolean,
    onDismissDownloadDialog: () -> Unit,
    onTilesDownloaded: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = onDismissExitConfirm,
            containerColor = scheme.surface,
            title = { Text("إنهاء الملاحة؟", color = scheme.onSurface, fontWeight = FontWeight.Bold) },
            text = { Text("سيتوقف التوجيه الصوتي وتُحذف مسارات الملاحة النشطة.", color = scheme.onSurfaceVariant) },
            confirmButton = {
                TextButton(onClick = {
                    onDismissExitConfirm()
                    onConfirmFinishNavigation()
                }) {
                    Text("إنهاء", color = scheme.error, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissExitConfirm) {
                    Text("متابعة", color = scheme.primary, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    pendingStop?.let { stop ->
        AlertDialog(
            onDismissRequest = onDismissPendingStop,
            containerColor = scheme.surface,
            title = { Text("إضافة محطة؟", color = scheme.onSurface, fontWeight = FontWeight.Bold) },
            text = { Text("إضافة «${stop.name}» كمحطة في نهاية الرحلة؟", color = scheme.onSurfaceVariant) },
            confirmButton = {
                TextButton(onClick = {
                    onAddWaypoint(stop)
                    onDismissPendingStop()
                    scope.launch { snackbarHostState.showSnackbar("تمت إضافة المحطة: ${stop.name}") }
                }) {
                    Text("إضافة", color = scheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissPendingStop) {
                    Text("إلغاء", color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    if (showAddStopDialog) {
        var query by remember { mutableStateOf("") }
        var results by remember { mutableStateOf<List<RealValhallaNavigator.SearchAddressResult>>(emptyList()) }
        var searching by remember { mutableStateOf(false) }
        var message by remember { mutableStateOf<String?>(null) }
        val offlineSuggestions = remember(userLat, userLng) {
            OfflineYemenGazetteer.suggestionsNear(userLat, userLng, limit = 8)
        }
        LaunchedEffect(query) {
            val q = query.trim()
            if (q.length < 2) {
                results = emptyList()
                message = null
                searching = false
                return@LaunchedEffect
            }
            delay(400)
            searching = true
            results = RealValhallaNavigator.searchAddressAndPlaces(
                query = q,
                nearbyProviders = nearbyProviders,
                nearbyStores = nearbyStores,
                userLat = userLat,
                userLng = userLng,
                context = context
            )
            message = if (results.isEmpty()) (RealValhallaNavigator.lastSearchError ?: "لا توجد نتائج لـ «$q»") else null
            searching = false
        }
        AlertDialog(
            onDismissRequest = onDismissAddStopDialog,
            containerColor = scheme.surface,
            title = { Text("إضافة محطة توقف جديدة", color = scheme.onSurface, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text("ابحث عن مدينة، شارع، جولة، أو فني (مثال: حدة، الزبيري)", color = scheme.onSurfaceVariant, fontSize = 12.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = scheme.onSurface,
                            unfocusedTextColor = scheme.onSurface,
                            focusedBorderColor = scheme.primary,
                            unfocusedBorderColor = scheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (searching) LinearProgressIndicator(Modifier.fillMaxWidth(), color = scheme.primary)
                    message?.let { Text(it, color = scheme.tertiary, fontSize = 12.sp) }
                    val listToShow = if (query.trim().length < 2) offlineSuggestions else results
                    if (query.trim().length < 2 && listToShow.isNotEmpty()) {
                        Text("وجهات سريعة قريبة (تعمل بدون إنترنت):", color = scheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(
                            items = listToShow,
                            key = { "${it.shortName}_${it.latitude}_${it.longitude}" }
                        ) { res ->
                            Surface(
                                onClick = {
                                    onAddWaypoint(NavWaypoint(name = res.shortName, latitude = res.latitude, longitude = res.longitude))
                                    onDismissAddStopDialog()
                                    scope.launch { snackbarHostState.showSnackbar("تمت إضافة المحطة: ${res.shortName}") }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = scheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(res.icon, fontSize = 16.sp)
                                    Column(Modifier.weight(1f)) {
                                        Text(res.shortName, color = scheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(res.displayName, color = scheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDismissAddStopDialog) { Text("إغلاق", color = scheme.primary) } },
            shape = RoundedCornerShape(18.dp)
        )
    }

    if (showVoiceSetupDialog) {
        AlertDialog(
            onDismissRequest = onDismissVoiceSetupDialog,
            containerColor = scheme.surface,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    "إعداد الصوت العربي واللهجة اليمنية",
                    color = scheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (voiceState.isArabicReady) scheme.primaryContainer else scheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (voiceState.isArabicReady) {
                                "✅ الصوت العربي جاهز (${voiceState.activeEngineLabel})"
                            } else {
                                "🔔 تعمل الآن نغمات التوجيه الذكية (أوفلاين) لتنبيهك عند المنعطفات."
                            },
                            color = if (voiceState.isArabicReady) scheme.onPrimaryContainer else scheme.onTertiaryContainer,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = dialectVoice,
                            onClick = {
                                onToggleDialect(true)
                                voicePrefs.edit().putBoolean("dialect_v2", true).putBoolean("dialect", true).apply()
                            },
                            label = { Text("لهجة يمنية 🇾🇪", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = !dialectVoice,
                            onClick = {
                                onToggleDialect(false)
                                voicePrefs.edit().putBoolean("dialect_v2", false).putBoolean("dialect", false).apply()
                            },
                            label = { Text("عربية فصحى", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "ملاحظة: في إعدادات النظام، اختر «العربية» فقط (لا توجد لغة باسم يمنية في أندرويد)، والتطبيق ينطقها تلقائياً باللهجة اليمنية عند تفعيلها أعلاه. على أجهزة سامسونج يُنصح باختيار محرك Google Speech Services.",
                        color = scheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )

                    Button(
                        onClick = {
                            val sample = if (dialectVoice) "بعد ميتين متر، لف يمين" else "بعد مئتي متر، انعطف يميناً"
                            voiceEngine.speak(sample, ManeuverType.RIGHT, true)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("🔊 تجربة الصوت الآن", fontWeight = FontWeight.Bold)
                    }

                    if (!voiceState.isArabicReady) {
                        if (voiceState.googleTtsInstalled) {
                            OutlinedButton(
                                onClick = { ArabicNavigationVoiceEngine.openGoogleTtsVoiceDownload(context) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("تنزيل حزمة العربية عبر Google", color = scheme.primary)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { ArabicNavigationVoiceEngine.openGoogleTtsPlayStore(context) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("تثبيت محرك Google للنطق", color = scheme.primary)
                            }
                        }
                        OutlinedButton(
                            onClick = { ArabicNavigationVoiceEngine.openSystemTtsSettings(context) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("فتح إعدادات النطق بالنظام", color = scheme.onSurface)
                        }
                    }

                    TextButton(
                        onClick = {
                            voiceEngine.initialize()
                            scope.launch { snackbarHostState.showSnackbar("جاري إعادة فحص محركات النطق...") }
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("🔄 إعادة فحص المحركات بعد التثبيت", color = scheme.primary, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissVoiceSetupDialog) {
                    Text("إغلاق", color = scheme.primary, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    if (showDownloadDialog) {
        var isDownloading by remember { mutableStateOf(false) }
        var downloadProgress by remember { mutableFloatStateOf(0f) }
        var downloadStatusText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { if (!isDownloading) onDismissDownloadDialog() },
            icon = { Icon(Icons.Default.CloudDownload, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(36.dp)) },
            title = { Text("تحميل حزمة الملاحة (أوفلاين)", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface, textAlign = TextAlign.Center) },
            text = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "لتفعيل الملاحة بدون إنترنت يحتاج التطبيق إلى تحميل حزمة خرائط اليمن.\nحجم التنزيل: ~${ValhallaTileDownloader.EXPECTED_DOWNLOAD_MB} ميجابايت مضغوطة (تُفكّ إلى ~${ValhallaTileDownloader.EXPECTED_INSTALLED_MB} ميجابايت على الجهاز).",
                        fontSize = 13.sp,
                        color = scheme.onSurfaceVariant
                    )
                    if (isDownloading) {
                        LinearProgressIndicator(progress = { downloadProgress }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = scheme.primary, trackColor = scheme.surfaceVariant)
                        Text(downloadStatusText, fontSize = 12.sp, color = scheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                if (!isDownloading) {
                    Button(
                        onClick = {
                            isDownloading = true
                            scope.launch {
                                val r = ValhallaTileDownloader.downloadAndExtractTiles(context, downloadUrl) { p, s -> downloadProgress = p; downloadStatusText = s }
                                isDownloading = false
                                if (r.isSuccess) {
                                    onTilesDownloaded()
                                    onDismissDownloadDialog()
                                    snackbarHostState.showSnackbar("تم تثبيت حزمة الملاحة الأوفلاين (~${ValhallaTileDownloader.EXPECTED_INSTALLED_MB} MB) ✓")
                                } else {
                                    snackbarHostState.showSnackbar("فشل التحميل: ${r.exceptionOrNull()?.message ?: "تحقق من الاتصال"}")
                                }
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("nav_download_offline_confirm_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("تحميل الآن (~${ValhallaTileDownloader.EXPECTED_DOWNLOAD_MB} MB)", fontWeight = FontWeight.Bold) }
                }
            },
            dismissButton = { if (!isDownloading) TextButton(onClick = onDismissDownloadDialog) { Text("لاحقاً", color = scheme.onSurfaceVariant) } },
            containerColor = scheme.surface,
            shape = RoundedCornerShape(18.dp)
        )
    }
}
