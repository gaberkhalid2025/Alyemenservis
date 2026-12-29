package com.example.ui.screens.map

import android.content.SharedPreferences
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.screens.map.components.PrimaryLayersBottomSheet
import com.example.ui.screens.map.components.RouteStreetItem
import com.example.ui.screens.map.components.RouteStreetsBottomSheet
import com.example.utils.NavRouteResult
import com.example.utils.NavWaypoint
import com.example.utils.ValhallaTileDownloader

@Composable
internal fun NavigationMapViewport(
    use3DNav: Boolean,
    activeLat: Double,
    activeLng: Double,
    activeBearing: Float,
    followUser: Boolean,
    mapMode: MapMode,
    navOfflineOnly: Boolean,
    is3DTiltEnabled: Boolean,
    showLabelsOnMap: Boolean,
    navPoisJson: String,
    result: NavRouteResult?,
    altCoordsList: List<List<Pair<Double, Double>>>,
    traveledSplitIndex: Int,
    waypoints: List<NavWaypoint>,
    navRecenterTick: Int,
    fitRouteBoundsTick: Int,
    navZoomInTick: Int,
    navZoomOutTick: Int,
    focusRoutePoint: Pair<Double, Double>?,
    focusRouteTick: Int,
    nearbyProviders: List<ProviderEntity>,
    nearbyStores: List<StoreEntity>,
    routeKey: String,
    smartZoom: Int?,
    routeStreetsJson: String,
    activeHasRealLoc: Boolean,
    isSimulating: Boolean,
    onStopFollow: () -> Unit,
    onMapTap: (Double, Double) -> Unit,
    onMapLongPressed: (Double, Double) -> Unit,
    onSelectPendingStop: (NavWaypoint) -> Unit,
    onDisable3D: () -> Unit
) {
    if (use3DNav) {
        Nav3DView(
            userLat = activeLat,
            userLng = activeLng,
            bearing = activeBearing,
            followUser = followUser,
            mapMode = mapMode,
            offlineOnly = navOfflineOnly,
            is3DTiltEnabled = is3DTiltEnabled,
            showLabelsOnMap = showLabelsOnMap,
            nearbyPoisJson = navPoisJson,
            routeCoordinates = result?.coordinates ?: emptyList(),
            altRouteCoordinatesList = altCoordsList,
            traveledSplitIndex = traveledSplitIndex,
            waypoints = waypoints,
            tapPin = null,
            recenterTick = navRecenterTick,
            fitRouteBoundsTick = fitRouteBoundsTick,
            zoomInTick = navZoomInTick,
            zoomOutTick = navZoomOutTick,
            focusRoutePoint = focusRoutePoint,
            focusRouteTick = focusRouteTick,
            onUserPanned = onStopFollow,
            onMapTap = onMapTap,
            onMapLongPressed = onMapLongPressed,
            onUnavailable = { _ -> onDisable3D() },
            modifier = Modifier.fillMaxSize()
        )
    } else {
        MapLibreMapView(
            userCoords = Pair(activeLat, activeLng),
            hasUserLocation = activeHasRealLoc,
            nearbyProviders = nearbyProviders,
            nearbyStores = nearbyStores,
            nearbyProperties = emptyList(),
            dynamicOffsets = emptyMap(),
            currentMapMode = mapMode,
            selectedCity = "الكل",
            selectedEntity = null,
            onProviderSelected = { p ->
                if (isValidCoordinate(p.latitude, p.longitude)) {
                    onSelectPendingStop(NavWaypoint(name = p.name, latitude = p.latitude, longitude = p.longitude))
                }
            },
            onStoreSelected = { s ->
                if (isValidCoordinate(s.latitude, s.longitude)) {
                    onSelectPendingStop(NavWaypoint(name = s.name, latitude = s.latitude, longitude = s.longitude))
                }
            },
            onPropertySelected = {},
            onDeselect = {},
            onMapTap = onMapTap,
            onMapLongPressed = onMapLongPressed,
            hybridLabels = (mapMode == MapMode.SATELLITE_CLARITY),
            osmPoisJson = navPoisJson,
            routeCoordinates = result?.coordinates ?: emptyList(),
            altRouteCoordinatesList = altCoordsList,
            routeKey = routeKey,
            waypointMarkers = waypoints.mapIndexed { i, w -> Triple("${i + 1}. ${w.name}", w.latitude, w.longitude) },
            followUser = followUser,
            onUserPanned = onStopFollow,
            navZoom = smartZoom,
            routeStreetsJson = routeStreetsJson,
            focusRoutePoint = focusRoutePoint,
            focusRouteTick = focusRouteTick,
            showLabelsOnMap = showLabelsOnMap,
            recenterTick = navRecenterTick,
            fitRouteBoundsTick = fitRouteBoundsTick,
            zoomInTick = navZoomInTick,
            zoomOutTick = navZoomOutTick,
            useZoomTicks = true,
            tilt = 0f,
            navRoute = result,
            navBearing = if (activeHasRealLoc || isSimulating) activeBearing else null,
            offlineOnly = navOfflineOnly,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
internal fun NavigationSheetsHost(
    showStreetsSheet: Boolean,
    routeStreets: List<RouteStreetItem>,
    currentStepIndex: Int,
    onSelectStreet: (Double, Double) -> Unit,
    onDismissStreets: () -> Unit,
    showNavLayersSheet: Boolean,
    navOfflineOnly: Boolean,
    isTilesDownloaded: Boolean,
    onSetOfflineOnly: (Boolean) -> Unit,
    onOpenDownloadDialog: () -> Unit,
    mapMode: MapMode,
    onSelectMapMode: (MapMode) -> Unit,
    canUse3D: Boolean,
    use3DNav: Boolean,
    is3DTiltEnabled: Boolean,
    onUpdate3DAndTilt: (enable3D: Boolean?, tiltEnabled: Boolean) -> Unit,
    navPrefs: SharedPreferences,
    onDismissLayers: () -> Unit
) {
    if (showStreetsSheet) {
        RouteStreetsBottomSheet(
            streets = routeStreets,
            currentStreetIndex = currentStepIndex,
            onSelectStreet = { lat, lng, _ -> onSelectStreet(lat, lng) },
            onDismiss = onDismissStreets
        )
    }

    if (showNavLayersSheet) {
        PrimaryLayersBottomSheet(
            mapLayer = if (navOfflineOnly && isTilesDownloaded) MapLayer.VALHALLA_OFFLINE else MapLayer.STANDARD,
            onToggleMapLayer = { layer ->
                if (layer == MapLayer.VALHALLA_OFFLINE) {
                    if (!isTilesDownloaded) {
                        onDismissLayers()
                        onOpenDownloadDialog()
                    } else {
                        onSetOfflineOnly(true)
                        onDismissLayers()
                    }
                } else {
                    onSetOfflineOnly(false)
                    onDismissLayers()
                }
            },
            isValhallaDownloaded = isTilesDownloaded,
            valhallaSizeMb = ValhallaTileDownloader.EXPECTED_INSTALLED_MB,
            onOpenValhallaDownload = {
                onDismissLayers()
                onOpenDownloadDialog()
            },
            currentMapMode = mapMode,
            onSelectMapMode = { mode ->
                onSelectMapMode(mode)
                onDismissLayers()
            },
            is3DAvailable = canUse3D,
            is3DTerrainEnabled = use3DNav && is3DTiltEnabled,
            onToggle3DTerrain = { enabled ->
                onUpdate3DAndTilt(if (enabled && canUse3D && !use3DNav) true else null, enabled)
                if (enabled && canUse3D && !use3DNav) {
                    navPrefs.edit().putBoolean("use_3d_nav", true).apply()
                }
                navPrefs.edit().putBoolean("nav_3d_tilt", enabled).apply()
            },
            includeTacticalMode = true,
            onDismiss = onDismissLayers
        )
    }
}
