package com.example.ui.screens.map

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Emergency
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
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadStatusText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        containerColor = Color(0xFF0B0F19),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CloudDownload, contentDescription = null, tint = Color(0xFF38BDF8))
                Text("تحميل خرائط الملاحة أوفلاين", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "للحصول على أدق النتائج والملاحة في اليمن بدون إنترنت، يرجى تحميل حزمة خرائط اليمن.\nحجم التنزيل: ~${ValhallaTileDownloader.EXPECTED_DOWNLOAD_MB} ميجابايت مضغوطة (تُفكّ إلى ~${ValhallaTileDownloader.EXPECTED_INSTALLED_MB} ميجابايت على الجهاز).",
                    color = Color.White,
                    fontSize = 13.sp
                )
                if (isDownloading) {
                    LinearProgressIndicator(
                        progress = { downloadProgress },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = Color(0xFF10B981),
                        trackColor = Color(0xFF1E293B)
                    )
                    Text(downloadStatusText, color = Color(0xFF10B981), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            if (!isDownloading) {
                Button(
                    onClick = {
                        isDownloading = true
                        coroutineScope.launch {
                            val result = ValhallaTileDownloader.downloadAndExtractTiles(context) { p, status ->
                                downloadProgress = p
                                downloadStatusText = status
                            }
                            if (result.isSuccess) {
                                onTilesDownloaded()
                                onDismiss()
                                snackbarHostState.showSnackbar("✅ تم تثبيت خرائط اليمن (~${ValhallaTileDownloader.EXPECTED_INSTALLED_MB} ميجابايت) بنجاح! استمتع بالملاحة أوفلاين.")
                            } else {
                                isDownloading = false
                                snackbarHostState.showSnackbar("❌ فشل التحميل: ${result.exceptionOrNull()?.message ?: "يرجى التحقق من الاتصال."}")
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("map_download_offline_confirm_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) {
                    Text("تحميل الآن (~${ValhallaTileDownloader.EXPECTED_DOWNLOAD_MB} ميجابايت)", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (!isDownloading) {
                TextButton(onClick = onDismiss) {
                    Text("لاحقاً", color = Color(0xFF94A3B8))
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F172A),
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Emergency, contentDescription = null, tint = Color(0xFFEF4444))
                Text("🚨 نداء فزعة طوارئ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!hasRealLocation) {
                    Text("لم يتم تحديد موقعك الحقيقي بعد، فلن يُرسَل موقع. يمكنك الاتصال مباشرة.", color = Color(0xFFF59E0B), fontSize = 13.sp)
                } else {
                    Text("سيتم استخدام موقعك الحالي. لا يُعتبر النداء مرسلاً إلا بعد تأكيد الإرسال أدناه.", color = Color(0xFFCBD5E1), fontSize = 13.sp)
                }
                if (NavConfig.EMERGENCY_NUMBER.isNotBlank()) {
                    Button(
                        onClick = { SosDispatcher.safeStart(context, SosDispatcher.dialIntent(NavConfig.EMERGENCY_NUMBER)) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("📞 اتصال بالطوارئ ${NavConfig.EMERGENCY_NUMBER}", fontWeight = FontWeight.Bold) }
                }
                nearest?.let { p ->
                    Text("أقرب فني: ${p.name}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Button(
                        onClick = { SosDispatcher.safeStart(context, SosDispatcher.dialIntent(p.phone)) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                        modifier = Modifier.fillMaxWidth()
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
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("✉️ أرسل رسالة SMS بموقعي (تعمل بلا إنترنت)")
                        }
                    }
                }
                if (hasRealLocation) {
                    OutlinedButton(
                        onClick = { SosDispatcher.safeStart(context, SosDispatcher.shareIntent(sosText)) },
                        modifier = Modifier.fillMaxWidth()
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
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🚨 إرسال نداء عبر التطبيق", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            if (NavConfig.EMERGENCY_NUMBER.isNotBlank()) {
                TextButton(
                    onClick = { SosDispatcher.safeStart(context, SosDispatcher.dialIntent(NavConfig.EMERGENCY_NUMBER)) }
                ) {
                    Text("📞 اتصال بالطوارئ ${NavConfig.EMERGENCY_NUMBER}", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق", color = Color(0xFF94A3B8))
            }
        }
    )
}
