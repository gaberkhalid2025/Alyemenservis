package com.example.ui.screens.map

import android.content.Context
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.MainViewModel
import com.example.ui.screens.map.engine.MapController
import com.example.ui.screens.map.nav.RouteRepository
import com.example.ui.screens.map.state.NavPhase
import com.example.utils.LandmarkAddress
import com.example.utils.NavTravelMode
import com.example.utils.NavWaypoint
import com.example.utils.PlaceHit
import com.example.utils.PointInfo
import com.example.utils.PointInfoBuilder
import com.example.utils.RealValhallaNavigator
import com.example.utils.ReverseGeocoder
import com.example.utils.VisualThemePalette
import kotlinx.coroutines.CoroutineScope

internal fun resolveSelectedMapWaypoint(
    selectedEntity: Any?,
    searchedPlace: RealValhallaNavigator.SearchAddressResult?,
    pinnedPoint: Pair<Double, Double>?
): NavWaypoint? {
    val entityWp = when (selectedEntity) {
        is ProviderEntity -> NavWaypoint(name = selectedEntity.name, latitude = selectedEntity.latitude, longitude = selectedEntity.longitude)
        is StoreEntity -> NavWaypoint(name = selectedEntity.name, latitude = selectedEntity.latitude, longitude = selectedEntity.longitude)
        is PropertyEntity -> NavWaypoint(name = selectedEntity.title, latitude = selectedEntity.latitude, longitude = selectedEntity.longitude)
        else -> null
    }
    val searchedWp = searchedPlace?.let {
        NavWaypoint(name = it.shortName, latitude = it.latitude, longitude = it.longitude)
    }
    val pinnedWp = pinnedPoint?.let {
        NavWaypoint(name = "نقطة محددة", latitude = it.first, longitude = it.second)
    }
    return entityWp ?: searchedWp ?: pinnedWp
}

internal suspend fun resolveMapPreviewTapPointInfo(
    context: Context,
    tapLat: Double,
    tapLng: Double,
    preview: NavPhase.Preview,
    filteredProviders: List<ProviderEntity>,
    filteredStores: List<StoreEntity>,
    hasRealLocation: Boolean,
    safeUserLat: Double,
    safeUserLng: Double
): PointInfo {
    val coords = preview.activeRoute.coordinates
    val steps = preview.activeRoute.getAllSteps()
    val hits = buildList {
        filteredProviders.filter { LandmarkAddress.isValid(it.latitude, it.longitude) }.forEach {
            add(PlaceHit(it.id, it.name, it.area, it.profession, it.latitude, it.longitude, "provider", null))
        }
        filteredStores.filter { LandmarkAddress.isValid(it.latitude, it.longitude) }.forEach {
            add(PlaceHit(it.id, it.name, it.localNeighborhood, it.categoryId, it.latitude, it.longitude, "store", null))
        }
    }
    val resolved = ReverseGeocoder.resolve(
        context = context,
        lat = tapLat,
        lng = tapLng,
        routeSteps = steps,
        routeCoords = coords,
        knownHits = hits
    )
    val catText = listOfNotNull(resolved.category, resolved.subtitle)
        .filter { it.isNotBlank() }
        .joinToString(" • ")
        .ifBlank { null }
    return PointInfoBuilder.build(
        lat = tapLat,
        lng = tapLng,
        name = resolved.title,
        category = catText,
        route = coords,
        userLat = if (hasRealLocation) safeUserLat else null,
        userLng = if (hasRealLocation) safeUserLng else null,
        steps = steps
    )
}

@Composable
internal fun BoxScope.MapBrowseOrPreviewOverlay(
    navPhase: NavPhase,
    onNavPhaseChange: (NavPhase) -> Unit,
    context: Context,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    viewModel: MainViewModel,
    state: MapScreenState,
    themeColors: VisualThemePalette,
    hasRealLocation: Boolean,
    safeUserLat: Double,
    safeUserLng: Double,
    isTilesDownloaded: Boolean,
    searchedPlace: RealValhallaNavigator.SearchAddressResult?,
    onDismissSearchedPlace: () -> Unit,
    pinnedPoint: Pair<Double, Double>?,
    onDismissPinnedPoint: () -> Unit,
    onAddLandmarkForPin: (Pair<Double, Double>) -> Unit,
    onOpenLandmarkForPin: (Pair<Double, Double>) -> Unit,
    onOpenProviderDetails: (ProviderEntity) -> Unit,
    onOpenStoreDetails: (StoreEntity) -> Unit,
    onOpenPropertyDetails: (PropertyEntity) -> Unit,
    onRequestBooking: (Any) -> Unit,
    onLaunchRoutePreview: (NavWaypoint?, NavTravelMode?) -> Unit,
    onCancelPreview: () -> Unit,
    onOpenDownloadPack: () -> Unit,
    previewTapPointInfo: PointInfo?,
    onDismissTapPoint: () -> Unit,
    mapController: MapController
) {
    if (navPhase is NavPhase.Browse) {
        MapWaypointsAndBottomCards(
            context = context,
            coroutineScope = coroutineScope,
            snackbarHostState = snackbarHostState,
            viewModel = viewModel,
            state = state,
            themeColors = themeColors,
            hasRealLocation = hasRealLocation,
            safeUserLat = safeUserLat,
            safeUserLng = safeUserLng,
            isTilesDownloaded = isTilesDownloaded,
            searchedPlace = searchedPlace,
            onDismissSearchedPlace = onDismissSearchedPlace,
            pinnedPoint = pinnedPoint,
            onDismissPinnedPoint = onDismissPinnedPoint,
            onAddLandmarkForPin = onAddLandmarkForPin,
            onOpenLandmarkForPin = onOpenLandmarkForPin,
            onOpenProviderDetails = onOpenProviderDetails,
            onOpenStoreDetails = onOpenStoreDetails,
            onOpenPropertyDetails = onOpenPropertyDetails,
            onRequestBooking = onRequestBooking,
            onStartRoutePreview = { wp -> onLaunchRoutePreview(wp, null) },
            onViewOnMapOnly = { lat, lng, name ->
                mapController.flyTo(lat, lng, 17)
                mapController.showSearchPin(name, lat, lng)
            }
        )
    } else {
        MapRoutePreviewOverlay(
            phase = navPhase,
            onSelectTravelMode = { mode ->
                val wps = (navPhase as? NavPhase.Preview)?.waypoints ?: (navPhase as? NavPhase.Failed)?.waypoints
                onLaunchRoutePreview(wps?.lastOrNull(), mode)
            },
            onSelectAlternative = { idx ->
                val p = navPhase as? NavPhase.Preview ?: return@MapRoutePreviewOverlay
                val chosen = p.alternatives.getOrNull(idx)?.route ?: return@MapRoutePreviewOverlay
                onNavPhaseChange(p.copy(selectedAltIndex = idx, activeRoute = chosen))
            },
            onScrubPreviewCursor = { coord ->
                if (coord != null) {
                    mapController.setPreviewCursorFollow(coord.first, coord.second, true)
                } else {
                    mapController.clearPreviewCursor()
                }
            },
            onFocusLandmark = { lat, lng, _ ->
                mapController.flyTo(lat, lng, 16)
            },
            onStartTrip = { p, use3D ->
                mapController.clearPreviewCursor()
                onNavPhaseChange(
                    NavPhase.Navigating(
                        waypoints = p.waypoints,
                        initialRoute = p.activeRoute,
                        driving = p.travelMode.isDriving,
                        travelMode = p.travelMode,
                        use3D = use3D
                    )
                )
            },
            onCancel = onCancelPreview,
            onRetry = { failed ->
                onLaunchRoutePreview(failed.waypoints.lastOrNull(), failed.travelMode)
            },
            onUseApproximate = { failed ->
                mapController.clearPreviewCursor()
                val approx = RouteRepository.buildApproximateRoute(
                    originLat = safeUserLat,
                    originLng = safeUserLng,
                    waypoints = failed.waypoints,
                    driving = failed.travelMode.isDriving
                )
                onNavPhaseChange(
                    NavPhase.Navigating(
                        waypoints = failed.waypoints,
                        initialRoute = approx,
                        driving = failed.travelMode.isDriving,
                        travelMode = failed.travelMode
                    )
                )
            },
            onOpenDownloadPack = onOpenDownloadPack,
            tapPointInfo = previewTapPointInfo,
            onDismissTapPoint = {
                onDismissTapPoint()
                mapController.clearPreviewCursor()
            }
        )
    }
}
