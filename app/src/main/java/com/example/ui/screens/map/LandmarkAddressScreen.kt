package com.example.ui.screens.map

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ManualCoordinateDialog
import com.example.ui.isEnglish
import com.example.ui.tr
import com.example.ui.trText
import com.example.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LandmarkAddressScreen(
    centerLat: Double,
    centerLng: Double,
    hasRealLocation: Boolean,
    selectedCity: String = "الكل",
    initialPoint: Pair<Double, Double>? = null,
    onSaved: (LandmarkAddress) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    val scope = rememberCoroutineScope()
    val store = remember { LandmarkAddressStore(context.applicationContext) }
    val snackbar = remember { SnackbarHostState() }

    var step by remember { mutableIntStateOf(0) }                  // 0 معلم، 1 نقطة، 2 تأكيد
    var landmarkName by remember { mutableStateOf("") }
    var landmark by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var point by remember(initialPoint) { mutableStateOf(initialPoint) }
    var description by remember { mutableStateOf("") }
    var label by remember { mutableStateOf(if (isEn) "Home" else "منزلي") }
    var confirmed by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<RealValhallaNavigator.SearchAddressResult>>(emptyList()) }
    var nearby by remember { mutableStateOf<List<LandmarkCandidate>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var tapForLandmark by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var focus by remember(initialPoint) {
        mutableStateOf(initialPoint?.let { Triple(trText("الموقع المختار", "Selected location", isEn), it.first, it.second) })
    }
    var manualName by remember { mutableStateOf("") }
    var manualKind by remember { mutableStateOf("معلم") }
    var showStep0CoordDialog by remember { mutableStateOf(false) }
    var showStep1CoordDialog by remember { mutableStateOf(false) }

    BackHandler { if (step > 0) { step -= 1; confirmed = false } else onClose() }

    fun chooseLandmark(name: String, lat: Double, lng: Double) {
        landmarkName = name; landmark = lat to lng
        if (initialPoint == null) point = null
        focus = Triple(name, lat, lng); results = emptyList(); nearby = emptyList(); message = null; query = ""
        step = 1
    }

    // بحث بالاسم (محلي + كاش + Nominatim أونلاين) مع debounce
    LaunchedEffect(query) {
        val q = query.trim()
        if (step != 0 || q.length < 2) { results = emptyList(); return@LaunchedEffect }
        delay(350)
        busy = true
        results = RealValhallaNavigator.searchAddressAndPlaces(
            query = q,
            nearbyProviders = emptyList(),
            nearbyStores = emptyList(),
            userLat = if (hasRealLocation) centerLat else 0.0,
            userLng = if (hasRealLocation) centerLng else 0.0,
            context = context
        )
        message = if (results.isEmpty()) (RealValhallaNavigator.lastSearchError ?: trText("لا توجد نتائج", "No results found", isEn)) else null
        busy = false
    }

    val onPicked: (Double, Double) -> Unit = { lat, lng ->
        when (step) {
            0 -> tapForLandmark = lat to lng            // معلم يدوي: نطلب اسمه
            1 -> point = lat to lng
        }
    }

    val draft: LandmarkAddress? = remember(landmark, point, landmarkName, description, label, isEn) {
        val l = landmark; val p = point
        if (l != null && p != null) LandmarkAddress(
            label = label.ifBlank { trText("منزلي", "Home", isEn) }, landmarkName = landmarkName,
            landmarkLat = l.first, landmarkLng = l.second, pointLat = p.first, pointLng = p.second,
            description = description.trim()
        ) else null
    }
    val markers = remember(landmark, point, landmarkName, isEn) {
        listOfNotNull(
            landmark?.let { Triple(trText("المعلم: $landmarkName", "Landmark: $landmarkName", isEn), it.first, it.second) },
            point?.let { Triple(trText("موقعي", "My location", isEn), it.first, it.second) }
        )
    }

    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(scheme.background)) {
        MapLibreMapView(
            userCoords = if (hasRealLocation) Pair(centerLat, centerLng) else Pair(0.0, 0.0),
            nearbyProviders = emptyList(), nearbyStores = emptyList(), nearbyProperties = emptyList(),
            dynamicOffsets = emptyMap(),
            currentMapMode = MapMode.OSM,
            selectedCity = selectedCity,
            selectedEntity = null,
            onProviderSelected = {}, onStoreSelected = {}, onPropertySelected = {}, onDeselect = {},
            waypointMarkers = markers,
            focusPoint = focus,
            pickMode = step <= 1,
            ecoMode = MapPowerDataPrefs.isEcoMode(context),
            onMapPicked = onPicked,
            modifier = Modifier.fillMaxSize()
        )

        // الشريط العلوي
        Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = RoundedCornerShape(14.dp), color = scheme.surface.copy(alpha = 0.95f), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("عنواني بالمعلم — الخطوة ${step + 1} من 3", "Landmark Address — Step ${step + 1} of 3"), color = scheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.Close, contentDescription = tr("إغلاق", "Close"), tint = scheme.onSurfaceVariant) }
                }
            }
            if (step == 0) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text(tr("ابحث عن معلم قريب: مسجد، فندق، جولة، شارع، محطة…", "Search nearby landmark: mosque, hotel, roundabout, street…"), color = scheme.onSurfaceVariant, fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = scheme.onSurface,
                        unfocusedTextColor = scheme.onSurface,
                        focusedContainerColor = scheme.surface,
                        unfocusedContainerColor = scheme.surface,
                        focusedBorderColor = scheme.primary,
                        unfocusedBorderColor = scheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = scheme.primary)
                message?.let { Text(it, color = scheme.tertiary, fontSize = 12.sp, modifier = Modifier.background(scheme.surface.copy(alpha = 0.92f), RoundedCornerShape(8.dp)).padding(8.dp)) }
                if (results.isNotEmpty() || nearby.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(14.dp), color = scheme.surface.copy(alpha = 0.97f), modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
                        LazyColumn {
                            items(results, key = { "${it.shortName}_${it.latitude}_${it.longitude}" }) { r ->
                                Text("📍 ${r.shortName}", color = scheme.onSurface, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth().clickable { chooseLandmark(r.shortName, r.latitude, r.longitude) }.padding(12.dp))
                                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))
                            }
                            items(nearby, key = { "${it.name}_${it.lat}_${it.lng}" }) { n ->
                                Text("${n.kind}: ${n.name} (${LandmarkAddress.roundMeters(n.distanceM)})", color = scheme.onSurface, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth().clickable { chooseLandmark(n.name, n.lat, n.lng) }.padding(12.dp))
                                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))
                            }
                        }
                    }
                }
            }
        }

        // اللوحة السفلية
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = scheme.surface.copy(alpha = 0.97f),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (step) {
                    0 -> {
                        val scanLat = initialPoint?.first ?: centerLat
                        val scanLng = initialPoint?.second ?: centerLng
                        val canScan = LandmarkAddress.isValid(scanLat, scanLng) && (initialPoint != null || hasRealLocation)
                        Text(
                            tr(
                                "اختر معلماً قريباً (فندق، جولة، شارع، مسجد، محطة) أو اضغط على الخريطة لإضافته بنفسك.",
                                "Pick a nearby landmark (hotel, roundabout, street, mosque, station) or tap the map to add one."
                            ),
                            color = scheme.onSurfaceVariant, fontSize = 12.5.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        nearby = LandmarkFinder.nearbyWithOfflineFallback(context, scanLat, scanLng)
                                        message = if (nearby.isEmpty()) (LandmarkFinder.lastError ?: trText("لا معالم مسجلة قريباً؛ اضغط على الخريطة لإضافة معلم", "No saved landmarks nearby; tap the map to add one", isEn)) else null
                                        busy = false
                                    }
                                },
                                enabled = canScan,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(tr("🏛️ معالم/شوارع قريبة", "🏛️ Nearby Landmarks"), fontSize = 12.sp) }
                            OutlinedButton(
                                onClick = { showStep0CoordDialog = true },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text(tr("🔢 إحداثيات", "🔢 Coords"), fontSize = 12.sp, color = scheme.primary) }
                        }
                        if (!canScan) Text(
                            tr(
                                "لإظهار المعالم القريبة فعّل GPS، أو ابحث بالاسم، أو اضغط على الخريطة أو أدخل الإحداثيات.",
                                "Enable GPS to see nearby landmarks, search by name, tap the map, or enter coordinates."
                            ),
                            color = scheme.onSurfaceVariant, fontSize = 11.sp
                        )
                    }
                    1 -> {
                        Text(tr("المعلم: $landmarkName", "Landmark: $landmarkName"), color = scheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(tr("اضغط على الخريطة في مكان منزلك/موقعك بالضبط، أو استخدم GPS / الإحداثيات.", "Tap the map at your exact home/location, or use GPS / coordinates."), color = scheme.onSurfaceVariant, fontSize = 12.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (hasRealLocation && LandmarkAddress.isValid(centerLat, centerLng)) {
                                OutlinedButton(
                                    onClick = {
                                        point = centerLat to centerLng
                                        focus = Triple(trText("موقعي الحالي", "My current location", isEn), centerLat, centerLng)
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text(tr("📍 موقعي GPS", "📍 My GPS"), fontSize = 11.5.sp, color = scheme.primary) }
                            }
                            OutlinedButton(
                                onClick = { showStep1CoordDialog = true },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(tr("🔢 إدخال إحداثيات", "🔢 Enter Coords"), fontSize = 11.5.sp, color = scheme.secondary) }
                        }
                        draft?.let { Text(it.copy(description = "").describe(), color = scheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { step = 0; if (initialPoint == null) point = null }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(tr("تغيير المعلم", "Change")) }
                            Button(onClick = { step = 2 }, enabled = point != null, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(tr("التالي", "Next")) }
                        }
                    }
                    else -> {
                        OutlinedTextField(value = label, onValueChange = { label = it }, singleLine = true, label = { Text(tr("اسم العنوان", "Address Label")) }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = description, onValueChange = { description = it }, label = { Text(tr("وصف إلزامي (البوابة الحمراء، الدور الثاني…)", "Required description (red gate, 2nd floor…)")) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        val err = draft?.validate()
                        draft?.let {
                            Text(it.describe(), color = scheme.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            if (it.distanceMeters > 500) Text(
                                tr(
                                    "المسافة عن المعلم كبيرة (${LandmarkAddress.roundMeters(it.distanceMeters)})؛ يفضّل معلم أقرب.",
                                    "Far from the landmark (${LandmarkAddress.roundMeters(it.distanceMeters)}); a closer landmark is recommended."
                                ),
                                color = scheme.tertiary, fontSize = 11.sp
                            )
                        }
                        if (err != null && description.isNotBlank()) Text(err, color = scheme.tertiary, fontSize = 11.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = confirmed, onCheckedChange = { confirmed = it })
                            Text(tr("نعم، هذا هو موقع منزلي", "Yes, this is my home location"), color = scheme.onSurface, fontSize = 13.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { step = 1; confirmed = false }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(tr("رجوع", "Back")) }
                            Button(
                                onClick = {
                                    val d = draft ?: return@Button
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) { store.save(d) }
                                        if (ok) { onSaved(d); onClose() } else snackbar.showSnackbar(trText("تعذر حفظ العنوان على هذا الجهاز", "Could not save address on this device", isEn))
                                    }
                                },
                                enabled = draft != null && err == null && confirmed,
                                colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(tr("حفظ العنوان", "Save Address"), fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 220.dp))
    }

    // تسمية معلم أضافه المستخدم بالنقر على الخريطة وحفظه محلياً للاستخدام الأوفلاين
    tapForLandmark?.let { (lat, lng) ->
        val kinds = remember {
            listOf(
                "معلم" to "Landmark",
                "فندق" to "Hotel",
                "جولة" to "Roundabout",
                "شارع" to "Street",
                "مسجد" to "Mosque",
                "محطة وقود" to "Fuel Station",
                "سوق" to "Market",
                "مستشفى" to "Hospital"
            )
        }
        AlertDialog(
            onDismissRequest = { tapForLandmark = null; manualName = "" },
            containerColor = scheme.surface,
            titleContentColor = scheme.onSurface,
            title = { Text(tr("➕ إضافة معلم جديد على الخريطة", "➕ Add New Map Landmark"), fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tr(
                            "سيُحفظ المعلم محلياً لتجده مستقبلاً في البحث وعناوين التوصيل (${OfflineYemenGazetteer.formatCoordinates(lat, lng)}).",
                            "Saved locally for future search and delivery addresses (${OfflineYemenGazetteer.formatCoordinates(lat, lng)})."
                        ),
                        color = scheme.onSurfaceVariant,
                        fontSize = 11.5.sp
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        lazyItems(kinds) { (kindAr, kindEn) ->
                            FilterChip(
                                selected = manualKind == kindAr,
                                onClick = { manualKind = kindAr },
                                label = { Text(trText(kindAr, kindEn, isEn), fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = manualName,
                        onValueChange = { manualName = it },
                        singleLine = true,
                        label = { Text(tr("اسم المعلم *", "Landmark Name *")) },
                        placeholder = { Text(tr("مثال: فندق السعيد، جولة آية، مسجد النور", "e.g., Al-Saeed Hotel, Aya Roundabout, Al-Noor Mosque")) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = scheme.onSurface,
                            unfocusedTextColor = scheme.onSurface,
                            focusedBorderColor = scheme.primary,
                            unfocusedBorderColor = scheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = manualName.trim().length >= 2, onClick = {
                    val cleanName = manualName.trim()
                    val selectedKind = manualKind
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            CustomLandmarkStore.add(context, cleanName, selectedKind, lat, lng)
                        }
                        chooseLandmark(cleanName, lat, lng)
                        tapForLandmark = null
                        manualName = ""
                    }
                }) { Text(tr("حفظ واعتماد", "Save & Use"), color = scheme.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { tapForLandmark = null; manualName = "" }) { Text(tr("إلغاء", "Cancel"), color = scheme.onSurfaceVariant) } }
        )
    }

    if (showStep0CoordDialog) {
        ManualCoordinateDialog(
            initialLat = initialPoint?.first ?: centerLat,
            initialLng = initialPoint?.second ?: centerLng,
            gpsLat = centerLat,
            gpsLng = centerLng,
            hasGps = hasRealLocation,
            title = tr("🔢 تحديد إحداثيات المعلم", "🔢 Set Landmark Coordinates"),
            onDismiss = { showStep0CoordDialog = false },
            onConfirm = { lat, lng, _ ->
                showStep0CoordDialog = false
                tapForLandmark = lat to lng
                focus = Triple(trText("معلم مقترح", "Suggested landmark", isEn), lat, lng)
            }
        )
    }

    if (showStep1CoordDialog) {
        ManualCoordinateDialog(
            initialLat = point?.first ?: centerLat,
            initialLng = point?.second ?: centerLng,
            gpsLat = centerLat,
            gpsLng = centerLng,
            hasGps = hasRealLocation,
            title = tr("🔢 إدخال إحداثيات موقعك", "🔢 Enter Your Coordinates"),
            onDismiss = { showStep1CoordDialog = false },
            onConfirm = { lat, lng, _ ->
                point = lat to lng
                focus = Triple(trText("موقعي", "My location", isEn), lat, lng)
                showStep1CoordDialog = false
            }
        )
    }
}

/** قائمة «عناويني»: عرض، ذهاب (المعلم أولاً ثم النقطة)، حذف. */
@Composable
fun SavedLandmarkAddressesDialog(
    addresses: List<LandmarkAddress>,
    onNavigate: (LandmarkAddress) -> Unit,
    onDelete: (LandmarkAddress) -> Unit,
    onAddNew: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        title = { Text(tr("عناويني بالمعلم", "My Landmark Addresses"), color = scheme.onSurface) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(addresses, key = { it.id }) { a ->
                    Column(Modifier.fillMaxWidth().background(scheme.surfaceVariant.copy(alpha = 0.7f), RoundedCornerShape(12.dp)).padding(10.dp)) {
                        Text(a.label, fontWeight = FontWeight.Bold, color = scheme.onSurface)
                        Text(a.describe(), fontSize = 12.sp, color = scheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onNavigate(a) }) { Text(tr("اذهب", "Go")) }
                            TextButton(onClick = {
                                com.example.utils.SosDispatcher.safeStart(context, com.example.utils.SosDispatcher.shareIntent(a.shareText()))
                            }) { Text(tr("مشاركة", "Share")) }
                            TextButton(onClick = { onDelete(a) }) { Text(tr("حذف", "Delete"), color = scheme.error) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onAddNew) { Text(tr("إضافة عنوان", "Add Address")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("إغلاق", "Close")) } }
    )
}

/** بطاقة للسائق/الفني: تقرأ حقل landmarkAddress من الحجز وتعرضه مع زر الذهاب. */
@Composable
fun LandmarkAddressCard(address: LandmarkAddress, onNavigate: (LandmarkAddress) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(14.dp), color = scheme.surfaceVariant, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("📍 عنوان العميل بالمعلم", "📍 Customer Landmark Address"), color = scheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(address.describe(), color = scheme.onSurface, fontSize = 14.sp)
            Button(onClick = { onNavigate(address) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("اذهب: المعلم أولاً ثم الموقع", "Go: Landmark first, then pin")) }
        }
    }
}
