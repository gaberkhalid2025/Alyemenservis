package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class PickedLocationResult(
    val latitude: Double,
    val longitude: Double,
    val label: String,
    val landmarkName: String = "",
    val landmarkLat: Double = 0.0,
    val landmarkLng: Double = 0.0,
    val note: String = "",
    val formattedAddress: String = ""
)

fun buildFormattedLocationAddress(
    latitude: Double,
    longitude: Double,
    nearestSummary: String = "",
    landmarkName: String = "",
    landmarkLat: Double = 0.0,
    landmarkLng: Double = 0.0,
    note: String = ""
): String {
    val coords = OfflineYemenGazetteer.formatCoordinates(latitude, longitude)
    val base = when {
        landmarkName.isNotBlank() && LandmarkAddress.isValid(landmarkLat, landmarkLng) -> {
            LandmarkAddress(
                label = "",
                landmarkName = landmarkName,
                landmarkLat = landmarkLat,
                landmarkLng = landmarkLng,
                pointLat = latitude,
                pointLng = longitude,
                description = note.trim()
            ).describe()
        }
        nearestSummary.isNotBlank() && note.isNotBlank() -> "$nearestSummary، ${note.trim()}"
        nearestSummary.isNotBlank() -> nearestSummary
        note.isNotBlank() -> note.trim()
        else -> "موقع محدد"
    }
    return "$base ($coords)"
}

@Composable
internal fun LocationPickerSearchResultsCard(
    searchResults: List<RealValhallaNavigator.SearchAddressResult>,
    onSelectResult: (RealValhallaNavigator.SearchAddressResult) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = scheme.surface.copy(alpha = 0.97f),
        modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)
    ) {
        LazyColumn {
            items(searchResults, key = { "${it.shortName}_${it.latitude}_${it.longitude}" }) { res ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onSelectResult(res) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(res.icon, fontSize = 16.sp)
                    Column(Modifier.weight(1f)) {
                        Text(res.shortName, color = scheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(res.displayName, color = scheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))
            }
        }
    }
}

/**
 * 🔢 نافذة إدخال أو لصق الإحداثيات يدوياً:
 * تدعم الأرقام العشرية، الأرقام العربية، روابط خرائط جوجل/واتساب/OSM، وصيغة الدرجات والدقائق.
 */
@Composable
fun ManualCoordinateDialog(
    initialLat: Double = 0.0,
    initialLng: Double = 0.0,
    gpsLat: Double = 0.0,
    gpsLng: Double = 0.0,
    hasGps: Boolean = false,
    title: String = "🔢 إدخال الإحداثيات يدوياً",
    subtitle: String = "أدخل خط العرض والطول أو الصق رابط موقع من واتساب / خرائط جوجل",
    confirmLabel: String = "اعتماد الموقع",
    onDismiss: () -> Unit,
    onConfirm: (lat: Double, lng: Double, summary: String) -> Unit,
    onNavigate: ((lat: Double, lng: Double, summary: String) -> Unit)? = null,
    onSetAsMyLocation: ((lat: Double, lng: Double) -> Unit)? = null
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var pasteInput by remember { mutableStateOf("") }
    var latInput by remember {
        mutableStateOf(
            if (LandmarkAddress.isValid(initialLat, initialLng))
                String.format(Locale.US, "%.6f", initialLat)
            else ""
        )
    }
    var lngInput by remember {
        mutableStateOf(
            if (LandmarkAddress.isValid(initialLat, initialLng))
                String.format(Locale.US, "%.6f", initialLng)
            else ""
        )
    }
    var parseStatus by remember { mutableStateOf<String?>(null) }

    val parsedLat = remember(latInput) {
        OfflineYemenGazetteer.parseCoordinates("${latInput.trim()}, 44.0")?.first
            ?: latInput.trim().replace("،", ".").replace(",", ".").toDoubleOrNull()
    }
    val parsedLng = remember(lngInput) {
        OfflineYemenGazetteer.parseCoordinates("15.0, ${lngInput.trim()}")?.second
            ?: lngInput.trim().replace("،", ".").replace(",", ".").toDoubleOrNull()
    }
    val isValid = parsedLat != null && parsedLng != null && LandmarkAddress.isValid(parsedLat, parsedLng)

    var nearestSummary by remember { mutableStateOf("") }
    LaunchedEffect(parsedLat, parsedLng, isValid) {
        nearestSummary = if (isValid && parsedLat != null && parsedLng != null) {
            withContext(Dispatchers.IO) {
                OfflineYemenGazetteer.nearestReferenceSummary(context, parsedLat, parsedLng)
            }
        } else ""
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        titleContentColor = scheme.onSurface,
        textContentColor = scheme.onSurface,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text(subtitle, fontSize = 11.5.sp, color = scheme.onSurfaceVariant)

                OutlinedTextField(
                    value = pasteInput,
                    onValueChange = { raw ->
                        pasteInput = raw
                        val parsed = OfflineYemenGazetteer.parseCoordinates(raw)
                        if (parsed != null) {
                            latInput = String.format(Locale.US, "%.6f", parsed.first)
                            lngInput = String.format(Locale.US, "%.6f", parsed.second)
                            parseStatus = "✓ تم استخراج الإحداثيات تلقائياً"
                        } else if (raw.trim().length >= 5) {
                            parseStatus = "لم يُتعرف على صيغة الرابط بعد — أدخل الأرقام أدناه"
                        } else {
                            parseStatus = null
                        }
                    },
                    label = { Text("لصق رابط موقع أو إحداثيات (اختياري)", fontSize = 11.sp) },
                    placeholder = { Text("مثال: 15.3694, 44.1910 أو رابط خرائط", fontSize = 11.sp, color = scheme.onSurfaceVariant.copy(alpha = 0.7f)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = scheme.onSurface,
                        unfocusedTextColor = scheme.onSurface,
                        focusedBorderColor = scheme.primary,
                        unfocusedBorderColor = scheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("coord_smart_paste_input")
                )

                parseStatus?.let { msg ->
                    Text(
                        msg,
                        fontSize = 11.sp,
                        color = if (msg.startsWith("✓")) scheme.primary else scheme.tertiary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = latInput,
                        onValueChange = { latInput = it },
                        label = { Text("خط العرض (Lat)", fontSize = 10.5.sp) },
                        placeholder = { Text("15.3694", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = scheme.onSurface,
                            unfocusedTextColor = scheme.onSurface,
                            focusedBorderColor = scheme.primary,
                            unfocusedBorderColor = scheme.outlineVariant
                        ),
                        modifier = Modifier.weight(1f).testTag("coord_lat_input")
                    )
                    OutlinedTextField(
                        value = lngInput,
                        onValueChange = { lngInput = it },
                        label = { Text("خط الطول (Lng)", fontSize = 10.5.sp) },
                        placeholder = { Text("44.1910", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = scheme.onSurface,
                            unfocusedTextColor = scheme.onSurface,
                            focusedBorderColor = scheme.primary,
                            unfocusedBorderColor = scheme.outlineVariant
                        ),
                        modifier = Modifier.weight(1f).testTag("coord_lng_input")
                    )
                }

                if (hasGps && LandmarkAddress.isValid(gpsLat, gpsLng)) {
                    OutlinedButton(
                        onClick = {
                            latInput = String.format(Locale.US, "%.6f", gpsLat)
                            lngInput = String.format(Locale.US, "%.6f", gpsLng)
                            parseStatus = "✓ تم تعبئة إحداثيات GPS الحالية"
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تعبئة بموقع GPS الحالي", color = scheme.primary, fontSize = 12.sp)
                    }
                }

                if (isValid && parsedLat != null && parsedLng != null) {
                    Surface(
                        color = scheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.45f))
                    ) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                "🎯 ${OfflineYemenGazetteer.formatCoordinates(parsedLat, parsedLng)}",
                                color = scheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (nearestSummary.isNotBlank()) {
                                Text("أقرب مرجع: $nearestSummary", color = scheme.onSurfaceVariant, fontSize = 11.sp)
                            }
                        }
                    }
                } else if (latInput.isNotBlank() || lngInput.isNotBlank()) {
                    Text("⚠️ الإحداثيات غير مكتملة أو خارج النطاق الصحيح", color = scheme.tertiary, fontSize = 11.sp)
                }

                if (onNavigate != null || onSetAsMyLocation != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        onNavigate?.let { nav ->
                            Button(
                                enabled = isValid,
                                onClick = {
                                    val la = parsedLat ?: return@Button
                                    val lo = parsedLng ?: return@Button
                                    nav(la, lo, nearestSummary)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("coord_navigate_btn")
                            ) {
                                Text("🧭 ملاحة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        onSetAsMyLocation?.let { setLoc ->
                            OutlinedButton(
                                enabled = isValid,
                                onClick = {
                                    val la = parsedLat ?: return@OutlinedButton
                                    val lo = parsedLng ?: return@OutlinedButton
                                    setLoc(la, lo)
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("coord_set_my_loc_btn")
                            ) {
                                Text("📍 كموقعي", fontSize = 12.sp, color = scheme.secondary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = isValid,
                onClick = {
                    val la = parsedLat ?: return@Button
                    val lo = parsedLng ?: return@Button
                    onConfirm(la, lo, nearestSummary)
                },
                colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                modifier = Modifier.heightIn(min = 48.dp).testTag("coord_confirm_btn")
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("إغلاق", color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
internal fun NearbyLandmarkSelectionDialog(
    loadingLandmarks: Boolean,
    nearbyLandmarks: List<LandmarkCandidate>,
    onDismiss: () -> Unit,
    onSelectLandmark: (LandmarkCandidate) -> Unit,
    onOpenAddCustomLandmark: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        titleContentColor = scheme.onSurface,
        title = { Text("🏛️ اختر أقرب معلم معروف", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (loadingLandmarks) {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = scheme.primary)
                } else if (nearbyLandmarks.isEmpty()) {
                    Text("لا توجد معالم مسجلة قريبة من هذه النقطة. يمكنك إضافة معلم جديد باسم الفندق أو الشارع أو الجولة.", color = scheme.onSurfaceVariant, fontSize = 12.sp)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(nearbyLandmarks, key = { "${it.kind}_${it.name}" }) { lm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { onSelectLandmark(lm) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("${lm.kind}: ${lm.name}", color = scheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text("المسافة: ${LandmarkAddress.roundMeters(lm.distanceM)}", color = scheme.primary, fontSize = 11.sp)
                                }
                                Icon(Icons.Default.CheckCircleOutline, contentDescription = null, tint = scheme.secondary, modifier = Modifier.size(18.dp))
                            }
                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenAddCustomLandmark, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("➕ إضافة معلم جديد", color = scheme.primary, maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("إغلاق", color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
fun AddCustomLandmarkDialog(
    latitude: Double,
    longitude: Double,
    onDismiss: () -> Unit,
    onAdded: (CustomLandmark) -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    val kinds = listOf(
        "بيت/منزل", "شخص/عنوان", "محل/سوق", "مدرسة", "مسجد",
        "مقر حكومي", "جولة", "شارع", "فندق", "محطة وقود", "مستشفى", "معلم"
    )
    var selectedKind by remember { mutableStateOf("بيت/منزل") }
    var sharePublic by remember { mutableStateOf(true) }
    val plusCode = remember(latitude, longitude) { OpenLocationCodeUtil.encode(latitude, longitude) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        titleContentColor = scheme.onSurface,
        title = { Text("➕ إضافة معلم أو عنوان بيت/شخص", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "الموقع: ${OfflineYemenGazetteer.formatCoordinates(latitude, longitude)}" +
                        if (plusCode.isNotBlank()) "\nالرمز الرقمي (Plus Code): $plusCode" else "",
                    color = scheme.onSurfaceVariant,
                    fontSize = 11.5.sp
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(kinds, key = { it }) { kind ->
                        FilterChip(
                            selected = selectedKind == kind,
                            onClick = { selectedKind = kind },
                            modifier = Modifier.heightIn(min = 48.dp),
                            label = { Text(kind, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("الاسم أو العنوان *") },
                    placeholder = { Text("مثال: بيت أحمد محمد، مدرسة الفلاح، بقالة الأمل") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = scheme.onSurface,
                        unfocusedTextColor = scheme.onSurface,
                        focusedBorderColor = scheme.primary,
                        unfocusedBorderColor = scheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "مشاركة العنوان في البحث العام للجميع",
                        color = scheme.onSurface,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = sharePublic, onCheckedChange = { sharePublic = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().length >= 2,
                onClick = {
                    scope.launch {
                        val saved = withContext(Dispatchers.IO) {
                            CustomLandmarkStore.add(
                                context = context,
                                name = name.trim(),
                                kind = selectedKind,
                                latitude = latitude,
                                longitude = longitude,
                                sharePublic = sharePublic
                            )
                        }
                        if (saved != null) onAdded(saved) else onDismiss()
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary)
            ) {
                Text("حفظ واعتماد", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("إلغاء", color = scheme.onSurfaceVariant) }
        }
    )
}
