package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.screens.map.MapLibreMapView
import com.example.ui.screens.map.MapMode
import com.example.ui.screens.map.engine.rememberMapController
import com.example.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 🎯 منتقي الموقع التفاعلي بالخريطة + الإحداثيات + أقرب معلم:
 * يُستخدم لتحديد موقع توصيل العميل بدقة، أو موقع الفني/المتجر/العقار، أو أي نقطة غير مسماة على الخريطة.
 */
@Composable
fun InteractiveMapLocationPickerDialog(
    initialLat: Double = 15.3694,
    initialLng: Double = 44.1910,
    hasGps: Boolean = false,
    gpsLat: Double = 0.0,
    gpsLng: Double = 0.0,
    title: String = "📍 حدد الموقع بدقة على الخريطة",
    requireNote: Boolean = false,
    onDismiss: () -> Unit,
    onLocationPicked: (PickedLocationResult) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val startLat = remember {
        when {
            LandmarkAddress.isValid(initialLat, initialLng) -> initialLat
            hasGps && LandmarkAddress.isValid(gpsLat, gpsLng) -> gpsLat
            else -> 15.3694
        }
    }
    val startLng = remember {
        when {
            LandmarkAddress.isValid(initialLat, initialLng) -> initialLng
            hasGps && LandmarkAddress.isValid(gpsLat, gpsLng) -> gpsLng
            else -> 44.1910
        }
    }

    var activeLat by remember { mutableDoubleStateOf(startLat) }
    var activeLng by remember { mutableDoubleStateOf(startLng) }
    var mapMode by remember { mutableStateOf(MapMode.SATELLITE) }
    var hybridLabels by remember { mutableStateOf(true) }
    val pickerController = rememberMapController()
    var focusPoint by remember { mutableStateOf<Triple<String, Double, Double>?>(null) }

    LaunchedEffect(startLat, startLng) {
        pickerController.flyTo(startLat, startLng, 16)
    }

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<RealValhallaNavigator.SearchAddressResult>>(emptyList()) }
    var searchBusy by remember { mutableStateOf(false) }

    var noteInput by remember { mutableStateOf("") }
    var nearestSummary by remember { mutableStateOf("") }
    var selectedLandmark by remember { mutableStateOf<LandmarkCandidate?>(null) }

    var showCoordDialog by remember { mutableStateOf(false) }
    var showLandmarkSheet by remember { mutableStateOf(false) }
    var nearbyLandmarks by remember { mutableStateOf<List<LandmarkCandidate>>(emptyList()) }
    var loadingLandmarks by remember { mutableStateOf(false) }
    var showAddCustomLandmark by remember { mutableStateOf(false) }

    LaunchedEffect(activeLat, activeLng, selectedLandmark) {
        delay(220)
        nearestSummary = withContext(Dispatchers.IO) {
            selectedLandmark?.let { lm ->
                LandmarkAddress(
                    label = "",
                    landmarkName = lm.name,
                    landmarkLat = lm.lat,
                    landmarkLng = lm.lng,
                    pointLat = activeLat,
                    pointLng = activeLng,
                    description = ""
                ).describe()
            } ?: OfflineYemenGazetteer.nearestReferenceSummary(context, activeLat, activeLng)
        }
    }

    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.length < 2) {
            searchResults = emptyList()
            searchBusy = false
            return@LaunchedEffect
        }
        delay(280)
        searchBusy = true
        searchResults = RealValhallaNavigator.searchAddressAndPlaces(
            query = q,
            nearbyProviders = emptyList(),
            nearbyStores = emptyList(),
            userLat = activeLat,
            userLng = activeLng,
            context = context
        )
        searchBusy = false
    }

    val scheme = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(scheme.background)) {
            MapLibreMapView(
                userCoords = if (hasGps && LandmarkAddress.isValid(gpsLat, gpsLng)) gpsLat to gpsLng else 0.0 to 0.0,
                nearbyProviders = emptyList(),
                nearbyStores = emptyList(),
                nearbyProperties = emptyList(),
                dynamicOffsets = emptyMap(),
                currentMapMode = mapMode,
                selectedCity = "الكل",
                selectedEntity = null,
                onProviderSelected = {},
                onStoreSelected = {},
                onPropertySelected = {},
                onDeselect = {},
                waypointMarkers = listOfNotNull(
                    selectedLandmark?.let { Triple("🏛️ ${it.name}", it.lat, it.lng) }
                ),
                focusPoint = focusPoint,
                pickMode = true,
                hybridLabels = hybridLabels,
                ecoMode = MapPowerDataPrefs.isEcoMode(context),
                controller = pickerController,
                onMapPicked = { lat, lng ->
                    activeLat = lat
                    activeLng = lng
                    focusPoint = null
                    pickerController.flyTo(lat, lng, 17)
                },
                onMapLongPressed = { lat, lng ->
                    activeLat = lat
                    activeLng = lng
                    focusPoint = null
                    pickerController.flyTo(lat, lng, 17)
                },
                onMapCenterChanged = { lat, lng ->
                    activeLat = lat
                    activeLng = lng
                },
                modifier = Modifier.fillMaxSize()
            )

            // 🎯 مؤشر التثبيت في المنتصف (Crosshair)
            Box(
                modifier = Modifier.align(Alignment.Center),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(scheme.primary.copy(alpha = 0.22f))
                )
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = "مؤشر الموقع المختار",
                    tint = scheme.error,
                    modifier = Modifier.size(38.dp).offset(y = (-14).dp)
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(scheme.primary)
                )
            }

            // الشريط العلوي
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = scheme.surface.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, scheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = scheme.onSurface)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(title, color = scheme.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "حرّك الخريطة أو اضغط على أي مكان حتى بدون اسم",
                                    color = scheme.onSurfaceVariant,
                                    fontSize = 10.5.sp
                                )
                            }
                            TextButton(
                                onClick = {
                                    mapMode = if (mapMode == MapMode.SATELLITE) MapMode.OSM else MapMode.SATELLITE
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    if (mapMode == MapMode.SATELLITE) "🗺️ شوارع" else "🛰️ أقمار",
                                    color = scheme.primary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                placeholder = { Text("ابحث عن منطقة، فندق، جولة أو الصق إحداثيات…", fontSize = 11.5.sp, color = scheme.onSurfaceVariant) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = scheme.onSurface,
                                    unfocusedTextColor = scheme.onSurface,
                                    focusedBorderColor = scheme.primary,
                                    unfocusedBorderColor = scheme.outlineVariant
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = { showCoordDialog = true },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = scheme.surfaceVariant,
                                    contentColor = scheme.primary
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("picker_open_coords_btn")
                            ) {
                                Text("🔢 إحداثيات", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (searchBusy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = scheme.primary)
                    }
                }

                if (searchResults.isNotEmpty()) {
                    LocationPickerSearchResultsCard(
                        searchResults = searchResults,
                        onSelectResult = { res ->
                            activeLat = res.latitude
                            activeLng = res.longitude
                            focusPoint = Triple(res.shortName, res.latitude, res.longitude)
                            pickerController.flyTo(res.latitude, res.longitude, 17)
                            searchResults = emptyList()
                            searchQuery = ""
                        }
                    )
                }
            }

            // اللوحة السفلية لتأكيد الموقع وتفاصيل المعلم
            Surface(
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                color = scheme.surface.copy(alpha = 0.97f),
                border = BorderStroke(1.dp, scheme.outlineVariant),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "🎯 ${OfflineYemenGazetteer.formatCoordinates(activeLat, activeLng)}",
                                color = scheme.secondary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (nearestSummary.isNotBlank()) {
                                Text(
                                    nearestSummary,
                                    color = scheme.primary,
                                    fontSize = 11.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (hasGps && LandmarkAddress.isValid(gpsLat, gpsLng)) {
                            IconButton(
                                onClick = {
                                    activeLat = gpsLat
                                    activeLng = gpsLng
                                    focusPoint = null
                                    pickerController.flyTo(gpsLat, gpsLng, 17)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.MyLocation, contentDescription = "العودة لموقعي GPS", tint = scheme.primary)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                showLandmarkSheet = true
                                scope.launch {
                                    loadingLandmarks = true
                                    nearbyLandmarks = LandmarkFinder.nearbyWithOfflineFallback(context, activeLat, activeLng)
                                    loadingLandmarks = false
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("picker_nearby_landmark_btn")
                        ) {
                            Text(
                                selectedLandmark?.let { "🏛️ ${it.name}" } ?: "🏛️ معلم قريب (فندق/جولة/شارع)",
                                color = scheme.onSurface,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { showAddCustomLandmark = true },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("picker_add_landmark_btn")
                        ) {
                            Text("➕ إضافة معلم", color = scheme.tertiary, fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                    }

                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        singleLine = true,
                        label = {
                            Text(
                                if (requireNote) "وصف علامة مميزة (الباب الأحمر، الدور الثاني…)" else "علامة إضافية للمندوب أو الفني (اختياري)",
                                fontSize = 11.sp
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = scheme.onSurface,
                            unfocusedTextColor = scheme.onSurface,
                            focusedBorderColor = scheme.primary,
                            unfocusedBorderColor = scheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("picker_note_input")
                    )

                    Button(
                        enabled = !requireNote || noteInput.trim().length >= 3,
                        onClick = {
                            val lm = selectedLandmark
                            val formatted = buildFormattedLocationAddress(
                                latitude = activeLat,
                                longitude = activeLng,
                                nearestSummary = nearestSummary,
                                landmarkName = lm?.name.orEmpty(),
                                landmarkLat = lm?.lat ?: 0.0,
                                landmarkLng = lm?.lng ?: 0.0,
                                note = noteInput.trim()
                            )
                            onLocationPicked(
                                PickedLocationResult(
                                    latitude = activeLat,
                                    longitude = activeLng,
                                    label = lm?.name ?: "موقع محدد",
                                    landmarkName = lm?.name.orEmpty(),
                                    landmarkLat = lm?.lat ?: 0.0,
                                    landmarkLng = lm?.lng ?: 0.0,
                                    note = noteInput.trim(),
                                    formattedAddress = formatted
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("confirm_picked_location_btn")
                    ) {
                        Text("اعتماد هذا الموقع ✓", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showCoordDialog) {
        ManualCoordinateDialog(
            initialLat = activeLat,
            initialLng = activeLng,
            gpsLat = gpsLat,
            gpsLng = gpsLng,
            hasGps = hasGps,
            onDismiss = { showCoordDialog = false },
            onConfirm = { lat, lng, _ ->
                activeLat = lat
                activeLng = lng
                focusPoint = null
                pickerController.flyTo(lat, lng, 17)
                showCoordDialog = false
            }
        )
    }

    if (showLandmarkSheet) {
        NearbyLandmarkSelectionDialog(
            loadingLandmarks = loadingLandmarks,
            nearbyLandmarks = nearbyLandmarks,
            onDismiss = { showLandmarkSheet = false },
            onSelectLandmark = { lm ->
                selectedLandmark = lm
                showLandmarkSheet = false
            },
            onOpenAddCustomLandmark = {
                showLandmarkSheet = false
                showAddCustomLandmark = true
            }
        )
    }

    if (showAddCustomLandmark) {
        AddCustomLandmarkDialog(
            latitude = activeLat,
            longitude = activeLng,
            onDismiss = { showAddCustomLandmark = false },
            onAdded = { saved ->
                selectedLandmark = LandmarkCandidate(saved.name, saved.latitude, saved.longitude, saved.kind, 0.0)
                showAddCustomLandmark = false
            }
        )
    }
}
