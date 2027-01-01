package com.example.ui.screens.map

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FolderOpen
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
import com.example.ui.isEnglish
import com.example.ui.tr
import com.example.ui.trText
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
    val isEn = isEnglish()

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = onDismissExitConfirm,
            containerColor = scheme.surface,
            title = { Text(tr("إنهاء الملاحة؟", "End navigation?"), color = scheme.onSurface, fontWeight = FontWeight.Bold) },
            text = { Text(tr("سيتوقف التوجيه الصوتي وتُحذف مسارات الملاحة النشطة.", "Voice guidance will stop and active routes will be cleared."), color = scheme.onSurfaceVariant) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDismissExitConfirm()
                        onConfirmFinishNavigation()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("إنهاء", "End"), color = scheme.error, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissExitConfirm, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("متابعة", "Continue"), color = scheme.primary, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    pendingStop?.let { stop ->
        AlertDialog(
            onDismissRequest = onDismissPendingStop,
            containerColor = scheme.surface,
            title = { Text(tr("إضافة محطة؟", "Add stop?"), color = scheme.onSurface, fontWeight = FontWeight.Bold) },
            text = { Text(tr("إضافة «${stop.name}» كمحطة في نهاية الرحلة؟", "Add \"${stop.name}\" as a stop at the end of the route?"), color = scheme.onSurfaceVariant) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddWaypoint(stop)
                        onDismissPendingStop()
                        scope.launch { snackbarHostState.showSnackbar(trText("تمت إضافة المحطة: ${stop.name}", "Stop added: ${stop.name}", isEn)) }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("إضافة", "Add"), color = scheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissPendingStop, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("إلغاء", "Cancel"), color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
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
            message = if (results.isEmpty()) (RealValhallaNavigator.lastSearchError ?: trText("لا توجد نتائج لـ «$q»", "No results for \"$q\"", isEn)) else null
            searching = false
        }
        AlertDialog(
            onDismissRequest = onDismissAddStopDialog,
            containerColor = scheme.surface,
            title = { Text(tr("إضافة محطة توقف جديدة", "Add a new stop"), color = scheme.onSurface, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text(tr("ابحث عن مدينة، شارع، جولة، أو فني (مثال: حدة، الزبيري)", "Search city, street, landmark, or technician"), color = scheme.onSurfaceVariant, fontSize = 12.sp) },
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
                        Text(tr("وجهات سريعة قريبة (تعمل بدون إنترنت):", "Nearby quick stops (offline):"), color = scheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                                    scope.launch { snackbarHostState.showSnackbar(trText("تمت إضافة المحطة: ${res.shortName}", "Stop added: ${res.shortName}", isEn)) }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = scheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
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
            confirmButton = {
                TextButton(onClick = onDismissAddStopDialog, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("إغلاق", "Close"), color = scheme.primary)
                }
            },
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
                    tr("إعداد الصوت العربي واللهجة اليمنية", "Arabic & Yemeni Voice Setup"),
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
                                tr("✅ الصوت العربي جاهز (${voiceState.activeEngineLabel})", "✅ Arabic voice ready (${voiceState.activeEngineLabel})")
                            } else {
                                tr(
                                    "🔔 تعمل الآن نغمات التوجيه الذكية (أوفلاين) لتنبيهك عند المنعطفات.",
                                    "🔔 Offline smart guidance tones are active for turn alerts."
                                )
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
                            label = { Text(tr("لهجة يمنية 🇾🇪", "Yemeni dialect 🇾🇪"), fontSize = 12.sp) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = !dialectVoice,
                            onClick = {
                                onToggleDialect(false)
                                voicePrefs.edit().putBoolean("dialect_v2", false).putBoolean("dialect", false).apply()
                            },
                            label = { Text(tr("عربية فصحى", "Standard Arabic"), fontSize = 12.sp) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        )
                    }

                    Text(
                        text = tr(
                            "ملاحظة: في إعدادات النظام، اختر «العربية» فقط (لا توجد لغة باسم يمنية في أندرويد)، والتطبيق ينطقها تلقائياً باللهجة اليمنية عند تفعيلها أعلاه. على أجهزة سامسونج يُنصح باختيار محرك Google Speech Services.",
                            "Note: In system TTS settings, select Arabic; when enabled above, the app automatically speaks in Yemeni dialect. Google Speech Services is recommended on Samsung devices."
                        ),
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
                        Text(tr("🔊 تجربة الصوت الآن", "🔊 Test voice"), fontWeight = FontWeight.Bold)
                    }

                    if (!voiceState.isArabicReady) {
                        if (voiceState.googleTtsInstalled) {
                            OutlinedButton(
                                onClick = { ArabicNavigationVoiceEngine.openGoogleTtsVoiceDownload(context) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text(tr("تنزيل حزمة العربية عبر Google", "Download Arabic voice via Google"), color = scheme.primary)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { ArabicNavigationVoiceEngine.openGoogleTtsPlayStore(context) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text(tr("تثبيت محرك Google للنطق", "Install Google Speech Services"), color = scheme.primary)
                            }
                        }
                        OutlinedButton(
                            onClick = { ArabicNavigationVoiceEngine.openSystemTtsSettings(context) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(tr("فتح إعدادات النطق بالنظام", "Open system TTS settings"), color = scheme.onSurface)
                        }
                    }

                    TextButton(
                        onClick = {
                            voiceEngine.initialize()
                            scope.launch { snackbarHostState.showSnackbar(trText("جاري إعادة فحص محركات النطق...", "Rechecking TTS engines...", isEn)) }
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)
                    ) {
                        Text(tr("🔄 إعادة فحص المحركات بعد التثبيت", "🔄 Recheck engines after install"), color = scheme.primary, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissVoiceSetupDialog, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("إغلاق", "Close"), color = scheme.primary, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    if (showDownloadDialog) {
        var isBusy by remember { mutableStateOf(false) }
        var downloadProgress by remember { mutableFloatStateOf(0f) }
        var downloadStatusText by remember { mutableStateOf("") }
        val localZipLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->
            if (uri == null || isBusy) return@rememberLauncherForActivityResult
            isBusy = true
            downloadProgress = 0.02f
            downloadStatusText = trText("جاري قراءة ملف الخرائط من ذاكرة الهاتف...", "Reading map pack from phone storage...", isEn)
            scope.launch {
                val r = ValhallaTileDownloader.importFromUri(context, uri) { p, s -> downloadProgress = p; downloadStatusText = s }
                isBusy = false
                if (r.isSuccess) {
                    onTilesDownloaded()
                    onDismissDownloadDialog()
                    snackbarHostState.showSnackbar(trText("تم استيراد وتثبيت حزمة الملاحة من ذاكرة الهاتف ✓", "Offline navigation pack imported from storage ✓", isEn))
                } else {
                    snackbarHostState.showSnackbar(trText("فشل الاستيراد: ${r.exceptionOrNull()?.message ?: "اختر ملف ZIP صالح"}", "Import failed: ${r.exceptionOrNull()?.message ?: "Choose a valid ZIP file"}", isEn))
                }
            }
        }
        AlertDialog(
            onDismissRequest = { if (!isBusy) onDismissDownloadDialog() },
            icon = { Icon(Icons.Default.CloudDownload, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(36.dp)) },
            title = { Text(tr("تحميل حزمة الملاحة (أوفلاين)", "Download offline navigation pack"), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface, textAlign = TextAlign.Center) },
            text = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tr(
                            "لتفعيل الملاحة بدون إنترنت، يمكنك تحميل حزمة خرائط اليمن من المستودع أو استيرادها من ذاكرة الهاتف.\nحجم الحزمة: ~${ValhallaTileDownloader.EXPECTED_DOWNLOAD_MB} ميجابايت مضغوطة (تُفكّ إلى ~${ValhallaTileDownloader.EXPECTED_INSTALLED_MB} ميجابايت).",
                            "To enable offline navigation, download the Yemen map pack from the repository or import it from phone storage.\nPack size: ~${ValhallaTileDownloader.EXPECTED_DOWNLOAD_MB} MB compressed (~${ValhallaTileDownloader.EXPECTED_INSTALLED_MB} MB installed)."
                        ),
                        fontSize = 13.sp,
                        color = scheme.onSurfaceVariant
                    )
                    if (isBusy) {
                        LinearProgressIndicator(progress = { downloadProgress }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)), color = scheme.primary, trackColor = scheme.surfaceVariant)
                        Text(downloadStatusText, fontSize = 12.sp, color = scheme.primary, fontWeight = FontWeight.SemiBold)
                    } else {
                        Button(
                            onClick = {
                                isBusy = true
                                downloadProgress = 0.02f
                                downloadStatusText = trText("جاري الاتصال بالمستودع...", "Connecting to repository...", isEn)
                                scope.launch {
                                    val r = ValhallaTileDownloader.downloadAndExtractTiles(context, downloadUrl) { p, s -> downloadProgress = p; downloadStatusText = s }
                                    isBusy = false
                                    if (r.isSuccess) {
                                        onTilesDownloaded()
                                        onDismissDownloadDialog()
                                        snackbarHostState.showSnackbar(trText("تم تثبيت حزمة الملاحة الأوفلاين (~${ValhallaTileDownloader.EXPECTED_INSTALLED_MB} MB) ✓", "Offline navigation pack installed (~${ValhallaTileDownloader.EXPECTED_INSTALLED_MB} MB) ✓", isEn))
                                    } else {
                                        snackbarHostState.showSnackbar(trText("فشل التحميل: ${r.exceptionOrNull()?.message ?: "تحقق من الاتصال"}", "Download failed: ${r.exceptionOrNull()?.message ?: "Check connection"}", isEn))
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("nav_download_offline_confirm_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tr("تحميل من المستودع (~${ValhallaTileDownloader.EXPECTED_DOWNLOAD_MB} MB)", "Download from repository (~${ValhallaTileDownloader.EXPECTED_DOWNLOAD_MB} MB)"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                localZipLauncher.launch(
                                    arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*")
                                )
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("nav_import_offline_local_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp), tint = scheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("استيراد من ذاكرة الهاتف (ZIP)", "Import from phone storage (ZIP)"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = scheme.primary)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                if (!isBusy) {
                    TextButton(onClick = onDismissDownloadDialog, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(tr("لاحقاً", "Later"), color = scheme.onSurfaceVariant)
                    }
                }
            },
            containerColor = scheme.surface,
            shape = RoundedCornerShape(18.dp)
        )
    }
}
