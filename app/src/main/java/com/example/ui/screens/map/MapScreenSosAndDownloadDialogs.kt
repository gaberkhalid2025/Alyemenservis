package com.example.ui.screens.map

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProviderEntity
import com.example.ui.MainViewModel
import com.example.ui.screens.map.utils.MapDistanceCalculator
import com.example.utils.NavConfig
import com.example.utils.SosDispatcher
import com.example.utils.ValhallaTileDownloader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun MapOfflineDownloadDialog(
    context: Context,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    onTilesDownloaded: () -> Unit,
    onDismiss: () -> Unit
) {
    var isBusy by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("") }

    val localZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null || isBusy) return@rememberLauncherForActivityResult
        isBusy = true
        progress = 0.02f
        statusText = "جاري قراءة ملف الخرائط من ذاكرة الهاتف..."
        coroutineScope.launch {
            val result = ValhallaTileDownloader.importFromUri(context, uri) { p, status ->
                progress = p
                statusText = status
            }
            if (result.isSuccess) {
                onTilesDownloaded()
                onDismiss()
                snackbarHostState.showSnackbar("✅ تم استيراد وتثبيت خرائط اليمن من ذاكرة الهاتف بنجاح!")
            } else {
                isBusy = false
                snackbarHostState.showSnackbar("❌ فشل الاستيراد: ${result.exceptionOrNull()?.message ?: "يرجى اختيار ملف yemen_valhalla_tiles.zip صالح."}")
            }
        }
    }

    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = scheme.surface,
        titleContentColor = scheme.onSurface,
        textContentColor = scheme.onSurface,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CloudDownload, contentDescription = null, tint = scheme.primary)
                Text("تحميل خرائط الملاحة أوفلاين", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "للحصول على أدق النتائج والملاحة في اليمن بدون إنترنت، يمكنك تحميل حزمة الخرائط مباشرة من المستودع أو استيرادها من ذاكرة الهاتف.\nحجم الحزمة: ~${ValhallaTileDownloader.EXPECTED_DOWNLOAD_MB} ميجابايت مضغوطة (تُفكّ إلى ~${ValhallaTileDownloader.EXPECTED_INSTALLED_MB} ميجابايت).",
                    color = scheme.onSurface,
                    fontSize = 13.sp
                )
                if (isBusy) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = scheme.primary,
                        trackColor = scheme.surfaceVariant
                    )
                    Text(statusText, color = scheme.primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                } else {
                    Button(
                        onClick = {
                            isBusy = true
                            progress = 0.02f
                            statusText = "جاري الاتصال بالمستودع..."
                            coroutineScope.launch {
                                val result = ValhallaTileDownloader.downloadAndExtractTiles(context) { p, status ->
                                    progress = p
                                    statusText = status
                                }
                                if (result.isSuccess) {
                                    onTilesDownloaded()
                                    onDismiss()
                                    snackbarHostState.showSnackbar("✅ تم تثبيت خرائط اليمن (~${ValhallaTileDownloader.EXPECTED_INSTALLED_MB} ميجابايت) بنجاح! استمتع بالملاحة أوفلاين.")
                                } else {
                                    isBusy = false
                                    snackbarHostState.showSnackbar("❌ فشل التحميل: ${result.exceptionOrNull()?.message ?: "يرجى التحقق من الاتصال."}")
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("map_download_offline_confirm_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("تحميل من المستودع (~${ValhallaTileDownloader.EXPECTED_DOWNLOAD_MB} ميجابايت)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            localZipLauncher.launch(
                                arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*")
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("map_import_offline_local_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp), tint = scheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("استيراد من ذاكرة الهاتف (ZIP)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = scheme.primary)
                    }
                    Text(
                        "إذا قمت بتحميل ملف yemen_valhalla_tiles.zip مسبقاً أو نقله من جهاز آخر، اختر «استيراد من ذاكرة الهاتف».",
                        color = scheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            if (!isBusy) {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("لاحقاً", color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
            }
        }
    )
}

@Composable
internal fun MapSosEmergencyDialog(
    context: Context,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    viewModel: MainViewModel,
    providers: List<ProviderEntity>,
    hasRealLocation: Boolean,
    safeUserLat: Double,
    safeUserLng: Double,
    accuracyM: Float,
    onDismiss: () -> Unit
) {
    val nearest = remember(providers, hasRealLocation, safeUserLat, safeUserLng) {
        if (!hasRealLocation) null
        else providers
            .filter { it.phone.isNotBlank() && it.latitude != 0.0 && it.longitude != 0.0 }
            .minByOrNull { MapDistanceCalculator.calculateDistanceMeters(safeUserLat, safeUserLng, it.latitude, it.longitude) }
    }
    val sosText = SosDispatcher.buildMessage(safeUserLat, safeUserLng, null)
    val scheme = MaterialTheme.colorScheme
    val emergencyRed = Color(0xFFDC2626)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Emergency, contentDescription = null, tint = emergencyRed)
                Text("🚨 نداء فزعة طوارئ", color = scheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!hasRealLocation) {
                    Text("لم يتم تحديد موقعك الحقيقي بعد، فلن يُرسَل موقع. يمكنك الاتصال مباشرة.", color = scheme.tertiary, fontSize = 13.sp)
                } else {
                    Text("سيتم استخدام موقعك الحالي. لا يُعتبر النداء مرسلاً إلا بعد تأكيد الإرسال أدناه.", color = scheme.onSurfaceVariant, fontSize = 13.sp)
                }
                if (NavConfig.EMERGENCY_NUMBER.isNotBlank()) {
                    Button(
                        onClick = { SosDispatcher.safeStart(context, SosDispatcher.dialIntent(NavConfig.EMERGENCY_NUMBER)) },
                        colors = ButtonDefaults.buttonColors(containerColor = emergencyRed, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("📞 اتصال بالطوارئ ${NavConfig.EMERGENCY_NUMBER}", fontWeight = FontWeight.Bold) }
                }
                nearest?.let { p ->
                    Text("أقرب فني: ${p.name}", color = scheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Button(
                        onClick = { SosDispatcher.safeStart(context, SosDispatcher.dialIntent(p.phone)) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("📞 اتصل بـ ${p.name}")
                    }
                    if (hasRealLocation) {
                        OutlinedButton(
                            onClick = {
                                if (!SosDispatcher.safeStart(context, SosDispatcher.smsIntent(p.phone, sosText))) {
                                    coroutineScope.launch { snackbarHostState.showSnackbar("تعذر فتح تطبيق الرسائل") }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("✉️ أرسل رسالة SMS بموقعي (تعمل بلا إنترنت)")
                        }
                    }
                }
                if (hasRealLocation) {
                    OutlinedButton(
                        onClick = { SosDispatcher.safeStart(context, SosDispatcher.shareIntent(sosText)) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("📤 مشاركة موقعي (واتساب وغيره)")
                    }
                    Button(
                        onClick = {
                            val ok = viewModel.enqueueSos(
                                safeUserLat,
                                safeUserLng,
                                accuracyM.takeIf { it < Float.MAX_VALUE },
                                sosText
                            )
                            onDismiss()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    if (ok) "تم حفظ النداء وسيُرسل للخادم فور توفر الإنترنت. للأمان اتصل أيضاً بأقرب فني."
                                    else "تعذر حفظ النداء! اتصل بأقرب فني أو أرسل رسالة SMS الآن."
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = emergencyRed, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("🚨 إرسال نداء عبر التطبيق", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            if (NavConfig.EMERGENCY_NUMBER.isNotBlank()) {
                TextButton(
                    onClick = { SosDispatcher.safeStart(context, SosDispatcher.dialIntent(NavConfig.EMERGENCY_NUMBER)) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("📞 اتصال بالطوارئ ${NavConfig.EMERGENCY_NUMBER}", color = emergencyRed, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("إغلاق", color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
        }
    )
}
