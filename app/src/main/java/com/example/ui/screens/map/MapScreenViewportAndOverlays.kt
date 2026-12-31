package com.example.ui.screens.map

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BookingEntity
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.MainViewModel
import com.example.ui.screens.map.components.ArVpsCameraOverlay
import com.example.ui.screens.map.components.RadarRenderer
import com.example.ui.screens.map.engine.MapLibreMapController
import com.example.ui.screens.map.utils.MapJsonBuilder
import com.example.utils.*
import kotlinx.coroutines.CoroutineScope

/**
 * 🗺️ MapScreenViewportAndOverlays
 * عرض الخريطة الرئيسي (AR VPS / Radar / MapLibreMapView)، وتفويض عناصر التحكم العائمة
 * والشريط العلوي وبطاقات المحطات إلى MapViewportFloatingControls وMapScreenHudAndSearchOverlays وMapWaypointsAndBottomCards
 */
@Composable
internal fun BoxScope.MapScreenViewport(
    context: Context,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    viewModel: MainViewModel,
    state: MapScreenState,
    filteredProviders: List<ProviderEntity>,
    filteredStores: List<StoreEntity>,
    filteredProperties: List<PropertyEntity>,
    bookings: List<BookingEntity>,
    safeUserLat: Double,
    safeUserLng: Double,
    hasRealLocation: Boolean,
    is3DAvailable: Boolean,
    use3DCssFallback: Boolean,
    onFallback3DCss: (String, Boolean) -> Unit,
    hybridLabels: Boolean,
    onToggleHybridLabels: () -> Unit,
    isPinPickMode: Boolean,
    onMapPicked: (Double, Double) -> Unit,
    onCancelPinPick: () -> Unit,
    centerCoords: Pair<Double, Double>?,
    onCenterChanged: (Double, Double) -> Unit,
    searchedPlace: RealValhallaNavigator.SearchAddressResult?,
    pinnedPoint: Pair<Double, Double>?,
    areTilesFailing: Boolean,
    onTilesStatus: (Boolean) -> Unit,
    gpsWeak: Boolean,
    accuracyForBanner: Float,
    isEcoMode: Boolean,
    isManualLoc: Boolean,
    isTilesDownloaded: Boolean,
    valhallaSizeMb: Int,
    groupMembers: List<GroupMember>,
    showZones: Boolean,
    coverageRefreshTick: Int,
    quakesJson: String?,
    rainUrl: String?,
    savedAddresses: List<LandmarkAddress>,
    sosPending: Boolean = false,
    roadReports: List<RoadReportEntity> = emptyList(),
    onSelectOsmPoi: (RealValhallaNavigator.SearchAddressResult) -> Unit = {},
    onMapTap: (Double, Double) -> Unit = { _, _ -> },
    onOpenLandmarkAddress: () -> Unit,
    onOpenSavedAddresses: () -> Unit,
    mapController: MapLibreMapController? = null,
    userAccuracyM: Float = 25f,
    routeCoordinates: List<Pair<Double, Double>> = emptyList(),
    altRouteCoordinatesList: List<List<Pair<Double, Double>>> = emptyList(),
    routeKey: String = "",
    fitOnRouteUpdate: Boolean = true,
    onLayerUnavailable: ((String) -> Unit)? = null
) {
    val osmPoisJson = rememberViewportOsmPoisJson(
        context = context,
        poiLat = centerCoords?.first ?: safeUserLat,
        poiLng = centerCoords?.second ?: safeUserLng,
        hybridLabels = hybridLabels,
        state = state
    )

    if (state.currentMapMode == MapMode.AR_VPS) {
        ArVpsCameraOverlay(
            nearbyProviders = filteredProviders,
            userLat = safeUserLat,
            userLng = safeUserLng,
            hasUserLocation = hasRealLocation,
            onProviderSelected = { state.selectedEntity = it },
            onClose = { state.currentMapMode = MapMode.SATELLITE },
            modifier = Modifier.fillMaxSize()
        )
    } else if (state.isRadarMode) {
        RadarRenderer(
            items = remember(filteredProviders, filteredStores, filteredProperties, safeUserLat, safeUserLng, state.maxRangeKm, hasRealLocation) {
                MapScreenFilters.buildRadarPoints(
                    filteredProviders = filteredProviders,
                    filteredStores = filteredStores,
                    filteredProperties = filteredProperties,
                    safeUserLat = safeUserLat,
                    safeUserLng = safeUserLng,
                    maxRangeKm = state.maxRangeKm,
                    hasUser = hasRealLocation
                )
            },
            selectedItemId = when (val ent = state.selectedEntity) {
                is ProviderEntity -> ent.id
                is StoreEntity -> ent.id
                is PropertyEntity -> ent.id
                else -> null
            },
            onItemSelected = { item ->
                state.selectedEntity = item.originalItem
            },
            isHeatmapActive = state.isHeatmapActive,
            maxRangeKm = state.maxRangeKm,
            modifier = Modifier.fillMaxSize()
        )
        if (!hasRealLocation) {
            Text(
                "الرادار يحتاج موقعك الحقيقي — فعّل GPS",
                color = Color(0xFFF59E0B),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xCC0F172A), RoundedCornerShape(12.dp))
                    .padding(16.dp)
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 86.dp, start = 14.dp, end = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { state.isHeatmapActive = !state.isHeatmapActive },
                shape = RoundedCornerShape(14.dp),
                color = if (state.isHeatmapActive) Color(0xFFE11D48) else Color(0xE60F172A),
                border = BorderStroke(1.dp, if (state.isHeatmapActive) Color(0xFFFDA4AF) else Color(0xFF334155)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("radar_heatmap_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Whatshot, contentDescription = "خريطة حرارية", tint = Color(0xFFFBBF24), modifier = Modifier.size(18.dp))
                    Text(
                        if (state.isHeatmapActive) "الحرارية: نشطة" else "خريطة حرارية",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Surface(
                onClick = {
                    state.isRadarMode = false
                    state.isHeatmapActive = false
                },
                shape = RoundedCornerShape(14.dp),
                color = Color(0xE60F172A),
                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("radar_close_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق الرادار", tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
                    Text("إغلاق الرادار", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    } else {
        val waypointTriples = remember(state.selectedWaypoints.toList(), groupMembers) {
            buildList {
                state.selectedWaypoints.forEachIndexed { idx, wp ->
                    add(Triple("${idx + 1}. ${wp.name}", wp.latitude, wp.longitude))
                }
                groupMembers.forEach { member ->
                    val lat = member.lastLat
                    val lng = member.lastLng
                    if (lat != null && lng != null && LandmarkAddress.isValid(lat, lng)) {
                        add(Triple("👥 ${member.label.ifBlank { "عضو" }}", lat, lng))
                    }
                }
            }
        }

        val focusTarget = remember(searchedPlace, pinnedPoint) {
            searchedPlace?.let { Triple(it.shortName, it.latitude, it.longitude) }
                ?: pinnedPoint?.let { Triple("📌 نقطة محددة", it.first, it.second) }
        }

        val activeZones = remember(
            showZones,
            state.reliabilityEnabled,
            state.peakEnabled,
            state.coverageEnabled,
            coverageRefreshTick,
            filteredProviders,
            filteredStores,
            bookings
        ) {
            buildList {
                if (showZones || state.reliabilityEnabled) {
                    addAll(ReliabilityZones.build(filteredProviders, filteredStores))
                }
                if (state.peakEnabled) {
                    val providerLocs = filteredProviders.associate { it.id to (it.latitude to it.longitude) }
                    val stamps = bookings.mapNotNull { b ->
                        val coords = providerLocs[b.providerId] ?: return@mapNotNull null
                        val ts = if (b.scheduledAt > 0L) b.scheduledAt else b.createdAt
                        if (ts <= 0L || !LandmarkAddress.isValid(coords.first, coords.second)) return@mapNotNull null
                        BookingStamp(coords.first, coords.second, ts)
                    }
                    if (stamps.isNotEmpty()) {
                        addAll(PeakPredictor.toMapZones(PeakPredictor.predict(stamps, System.currentTimeMillis())))
                    }
                }
                if (state.coverageEnabled) {
                    addAll(CoverageLog.deadZones(context))
                }
            }
        }

        val activeHazards = remember(state.hazardEnabled, state.liveTrafficEnabled, filteredProviders, roadReports) {
            buildList {
                if (state.hazardEnabled) {
                    addAll(HazardAlerts.roadDifficultyZones(filteredProviders))
                    addAll(roadReports.map { it.toMapZone() })
                } else if (state.liveTrafficEnabled && roadReports.isNotEmpty()) {
                    addAll(roadReports.map { it.toMapZone() })
                }
            }
        }

        val useTrue3DBrowse = state.is3DTerrainEnabled && is3DAvailable && !use3DCssFallback
        if (useTrue3DBrowse) {
            val markers3dJson = remember(filteredProviders, filteredStores, filteredProperties, state.dynamicOffsets.toMap(), safeUserLat, safeUserLng) {
                MapJsonBuilder.buildMarkersJson(
                    nearbyProviders = filteredProviders.take(MapJsonBuilder.MAX_PER_TYPE),
                    nearbyStores = filteredStores.take(MapJsonBuilder.MAX_PER_TYPE),
                    nearbyProperties = filteredProperties.take(MapJsonBuilder.MAX_PER_TYPE),
                    dynamicOffsets = state.dynamicOffsets.toMap(),
                    safeUserLat = safeUserLat,
                    safeUserLng = safeUserLng
                )
            }
            Map3DView(
                centerLat = centerCoords?.first ?: safeUserLat,
                centerLng = centerCoords?.second ?: safeUserLng,
                userCoords = if (hasRealLocation) Pair(safeUserLat, safeUserLng) else null,
                markersJson = markers3dJson,
                currentMapMode = state.currentMapMode,
                selectedCity = state.selectedCity,
                hybridLabels = hybridLabels,
                gibsEnabled = state.gibsEnabled,
                gibsProduct = state.gibsProduct,
                eoxEnabled = state.eoxEnabled,
                realTimeSatEnabled = state.realTimeSatEnabled,
                realTimeSatFeed = state.realTimeSatFeed,
                offlineOnly = state.mapLayer == MapLayer.VALHALLA_OFFLINE,
                pickMode = isPinPickMode,
                focusPoint = focusTarget,
                zoomInTick = state.zoomInTick,
                zoomOutTick = state.zoomOutTick,
                recenterTick = state.recenterTick,
                routeCoordinates = routeCoordinates,
                navigating = false,
                onMarkerClicked = { id, type ->
                    when (type) {
                        "PROVIDER" -> filteredProviders.find { it.id == id }?.let { state.selectedEntity = it }
                        "STORE", "RESTAURANT", "MEDICAL" -> filteredStores.find { it.id == id }?.let { state.selectedEntity = it }
                        "PROPERTY" -> filteredProperties.find { it.id == id }?.let { state.selectedEntity = it }
                        else -> {
                            state.selectedEntity = filteredProviders.find { it.id == id }
                                ?: filteredStores.find { it.id == id }
                                ?: filteredProperties.find { it.id == id }
                        }
                    }
                },
                onDeselect = { state.selectedEntity = null },
                onMapPicked = onMapPicked,
                onMapLongPressed = onMapPicked,
                onMapTap = onMapTap,
                onMapCenterChanged = onCenterChanged,
                onFallbackCss3D = { msg -> onFallback3DCss(msg, false) },
                onUnavailable = { msg -> onFallback3DCss(msg, true) },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            MapLibreMapView(
                userCoords = Pair(safeUserLat, safeUserLng),
                hasUserLocation = hasRealLocation,
                nearbyProviders = filteredProviders,
                nearbyStores = filteredStores,
                nearbyProperties = filteredProperties,
                selectedCity = state.selectedCity,
                dynamicOffsets = state.dynamicOffsets.toMap(),
                currentMapMode = state.currentMapMode,
                selectedEntity = state.selectedEntity,
                onProviderSelected = { state.selectedEntity = it },
                onStoreSelected = { state.selectedEntity = it },
                onPropertySelected = { state.selectedEntity = it },
                onDeselect = { state.selectedEntity = null },
                waypointMarkers = waypointTriples,
                focusPoint = focusTarget,
                pickMode = isPinPickMode,
                hybridLabels = hybridLabels,
                ecoMode = isEcoMode,
                onMapPicked = onMapPicked,
                onMapLongPressed = onMapPicked,
                onMapTap = onMapTap,
                onMapCenterChanged = onCenterChanged,
                onTilesStatus = onTilesStatus,
                osmPoisJson = osmPoisJson,
                onOsmPoiSelected = { name, kind, lat, lng ->
                    onSelectOsmPoi(
                        RealValhallaNavigator.SearchAddressResult(
                            displayName = if (kind.isNotBlank()) "$name ($kind)" else name,
                            shortName = name,
                            latitude = lat,
                            longitude = lng,
                            type = "osm_poi",
                            icon = "📍"
                        )
                    )
                },
                nightMode = state.nightMode,
                gibsEnabled = state.gibsEnabled,
                gibsProduct = state.gibsProduct,
                eoxEnabled = state.eoxEnabled,
                eumetEnabled = state.eumetEnabled,
                eumetLayer = state.eumetLayerName,
                realTimeSatEnabled = state.realTimeSatEnabled,
                realTimeSatFeed = state.realTimeSatFeed,
                zoomInTick = state.zoomInTick,
                zoomOutTick = state.zoomOutTick,
                useZoomTicks = true,
                tilt = if (state.is3DTerrainEnabled) 55f else 0f,
                zones = activeZones,
                hazardZones = activeHazards,
                quakesJson = quakesJson,
                rainUrl = rainUrl,
                offlineOnly = state.mapLayer == MapLayer.VALHALLA_OFFLINE,
                isValhallaDownloaded = isTilesDownloaded,
                valhallaSizeMb = valhallaSizeMb,
                showLabelsOnMap = state.showLabelsOnMap,
                recenterTick = state.recenterTick,
                routeCoordinates = routeCoordinates,
                altRouteCoordinatesList = altRouteCoordinatesList,
                routeKey = routeKey,
                followUser = false,
                controller = mapController,
                userAccuracyM = userAccuracyM,
                fitOnRouteUpdate = fitOnRouteUpdate,
                onLayerUnavailable = onLayerUnavailable,
                modifier = Modifier.fillMaxSize()
            )
        }

        MapViewportFloatingControls(
            state = state,
            safeUserLat = safeUserLat,
            safeUserLng = safeUserLng,
            isPinPickMode = isPinPickMode,
            centerCoords = centerCoords,
            areTilesFailing = areTilesFailing,
            onTilesStatus = onTilesStatus,
            gpsWeak = gpsWeak,
            accuracyForBanner = accuracyForBanner,
            sosPending = sosPending,
            savedAddresses = savedAddresses,
            onMapPicked = onMapPicked,
            onCancelPinPick = onCancelPinPick,
            onOpenLandmarkAddress = onOpenLandmarkAddress,
            onOpenSavedAddresses = onOpenSavedAddresses,
            hideBottomOrb = searchedPlace != null || pinnedPoint != null || state.selectedEntity != null || isPinPickMode
        )
    }
}
