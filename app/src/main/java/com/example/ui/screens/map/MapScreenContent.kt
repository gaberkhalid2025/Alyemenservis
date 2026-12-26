@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class
)

package com.example.ui.screens.map

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.MainViewModel
import com.example.ui.screens.map.components.RoadReportDialog
import com.example.ui.screens.map.engine.rememberMapController
import com.example.ui.screens.map.nav.RouteOutcome
import com.example.ui.screens.map.nav.RouteRepository
import com.example.ui.screens.map.state.NavPhase
import com.example.ui.screens.map.utils.OfflineMapManager
import com.example.ui.theme.*
import com.example.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 🗺️ MapScreenContent (المنسّق الرئيسي لشاشة الخريطة)
 * يدير الحالة العامة، الأذونات، حساسات الموقع والبوصلة، البحث الصوتي والنصي،
 * ويوجه العرض بين شاشة الخريطة، الملاحة المباشرة، عنوان المعلم، الطبقات، والحوارات.
 */
@Composable
fun MapScreenContent(
    viewModel: MainViewModel,
    state: MapScreenState = rememberMapScreenState(),
    onBackClick: () -> Unit = {},
    onOpenProviderDetails: (ProviderEntity) -> Unit = {},
    onOpenStoreDetails: (StoreEntity) -> Unit = {},
    onOpenPropertyDetails: (PropertyEntity) -> Unit = {},
    onRequestBooking: (Any) -> Unit = {},
    themeColors: VisualThemePalette = resolveThemePalette(viewModel.settings.collectAsStateWithLifecycle().value)
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    CrashReportDialog()

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            }
        }
    }

    val keyboardController = LocalSoftwareKeyboardController.current
    var areTilesFailing by remember { mutableStateOf(false) }

    var isDrivingMode by remember { mutableStateOf(true) }
    var companionFilter by remember { mutableStateOf<String?>(null) }
    var showSosDialog by remember { mutableStateOf(false) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    var showGnss by remember { mutableStateOf(false) }
    var showZones by remember { mutableStateOf(false) }
    var showServicesSheet by remember { mutableStateOf(false) }
    var showDestinationPicker by remember { mutableStateOf(false) }
    var showMoreLayersSheet by remember { mutableStateOf(false) }
    var showGroupTracking by remember { mutableStateOf(false) }
    var showRoadReportDialog by remember { mutableStateOf(false) }
    var roadReports by remember { mutableStateOf<List<RoadReportEntity>>(emptyList()) }
    var coverageRefreshTick by remember { mutableIntStateOf(0) }
    var quakesJson by remember { mutableStateOf<String?>(null) }
    var rainUrl by remember { mutableStateOf<String?>(null) }
    val groupStore = remember { GroupStore(context) }
    var groupMembers by remember { mutableStateOf(groupStore.all()) }

    val settingsState by viewModel.settings.collectAsStateWithLifecycle()
    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val isAdminOrStaff = adminRole.trim().uppercase() in setOf("OWNER", "ADMIN", "SUPERVISOR", "SUPER_ADMIN", "MAIN_ADMIN")

    if (!settingsState.isMapFeatureEnabled && !isAdminOrStaff) {
        val scheme = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = scheme.surface,
                border = BorderStroke(1.dp, scheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("🗺️", fontSize = 42.sp)
                    Text("خدمة الخرائط متوقفة مؤقتاً", color = scheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "أوقفت الإدارة ميزة الخرائط والملاحة مؤقتاً للصيانة أو التحديث.",
                        color = scheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Button(
                        onClick = onBackClick,
                        colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.EmeraldGreen, contentColor = Color.White)
                    ) {
                        Text("رجوع", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        return
    }

    LaunchedEffect(Unit) {
        MapPowerDataPrefs.init(context)
        if (settingsState.isEcoMapDefault) {
            MapPowerDataPrefs.setEcoMode(context, true)
        }
    }
    val isEcoMode by MapPowerDataPrefs.ecoMode.collectAsStateWithLifecycle()
    val isManualLoc by viewModel.isManualLocationSet.collectAsStateWithLifecycle()
    var isPinPickMode by remember { mutableStateOf(false) }
    var centerCoords by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var pinnedPoint by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var pinnedLandmarkTarget by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var showCoordinateDialog by remember { mutableStateOf(false) }
    var showAddLandmarkForPin by remember { mutableStateOf<Pair<Double, Double>?>(null) }

    LaunchedEffect(state.quakesEnabled) {
        if (!state.quakesEnabled) {
            quakesJson = null
            return@LaunchedEffect
        }
        OverlayFeeds.quakes().onSuccess { list ->
            quakesJson = OverlayFeeds.quakesToJson(list)
            snackbarHostState.showSnackbar("🌋 تم تحميل ${list.size} هزة أرضية من USGS")
        }.onFailure {
            quakesJson = null
            state.quakesEnabled = false
            snackbarHostState.showSnackbar("تعذر جلب بيانات الزلازل من USGS — تحقق من الإنترنت")
        }
    }

    LaunchedEffect(state.rainEnabled) {
        if (!state.rainEnabled) {
            rainUrl = null
            return@LaunchedEffect
        }
        OverlayFeeds.rainTemplate().onSuccess { url ->
            rainUrl = url
        }.onFailure { err ->
            rainUrl = null
            state.rainEnabled = false
            snackbarHostState.showSnackbar(err.message ?: "طبقة رادار الأمطار غير متاحة حالياً")
        }
    }

    val mapController = rememberMapController()
    var navPhase by remember { mutableStateOf<NavPhase>(NavPhase.Browse) }
    var previewTapPointInfo by remember { mutableStateOf<PointInfo?>(null) }
    LaunchedEffect(navPhase) {
        if (navPhase !is NavPhase.Preview) {
            previewTapPointInfo = null
        }
    }
    var previewRouteJob by remember { mutableStateOf<Job?>(null) }
    var autoFlyTopSearchResult by remember { mutableStateOf(false) }

    var stableMapMode by remember { mutableStateOf(state.currentMapMode) }
    var prevBeforeSwitch by remember { mutableStateOf(state.currentMapMode) }
    LaunchedEffect(state.currentMapMode) {
        if (state.currentMapMode != stableMapMode) {
            prevBeforeSwitch = stableMapMode
            stableMapMode = state.currentMapMode
        }
    }

    BackHandler(enabled = true) {
        when {
            navPhase !is NavPhase.Browse && navPhase !is NavPhase.Navigating -> {
                previewRouteJob?.cancel()
                previewRouteJob = null
                navPhase = NavPhase.Browse
                mapController.clearRoute()
            }
            isPinPickMode -> isPinPickMode = false
            pinnedPoint != null -> pinnedPoint = null
            state.isNavigating || navPhase is NavPhase.Navigating -> {
                navPhase = NavPhase.Browse
                state.stopNavigation()
            }
            state.selectedEntity != null -> state.resetSelection()
            else -> onBackClick()
        }
    }

    // Data streams from ViewModel
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val properties by viewModel.properties.collectAsStateWithLifecycle()
    val bookings by viewModel.bookings.collectAsStateWithLifecycle()

    val userLatState by viewModel.userLatitude.collectAsStateWithLifecycle()
    val userLngState by viewModel.userLongitude.collectAsStateWithLifecycle()

    val fallbackCityCoords = remember(state.selectedCity) {
        OfflineMapManager.getCityCoordinates(state.selectedCity)
    }
    val rawUserLat = if (userLatState != 0.0 && !userLatState.isNaN()) userLatState else fallbackCityCoords.latitude
    val rawUserLng = if (userLngState != 0.0 && !userLngState.isNaN()) userLngState else fallbackCityCoords.longitude

    val isUserLocationReal by viewModel.isUserLocationReal.collectAsStateWithLifecycle()
    val hasRealLocation = isUserLocationReal &&
        userLatState != 0.0 && userLngState != 0.0 && !userLatState.isNaN() && !userLngState.isNaN()
    val safeUserLat = rawUserLat
    val safeUserLng = rawUserLng

    val heading = rememberHeadingDegrees(
        enabled = !state.isNavigating && !isEcoMode,
        lat = safeUserLat,
        lng = safeUserLng
    )

    var isTilesDownloaded by remember { mutableStateOf(ValhallaTileDownloader.isTilesDownloaded(context)) }
    var searchResults by remember { mutableStateOf<List<RealValhallaNavigator.SearchAddressResult>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchMessage by remember { mutableStateOf<String?>(null) }
    var searchPanelOpen by remember { mutableStateOf(false) }
    var searchRetryNonce by remember { mutableIntStateOf(0) }
    var searchedPlace by remember { mutableStateOf<RealValhallaNavigator.SearchAddressResult?>(null) }
    var showDiagnostics by remember { mutableStateOf(false) }
    val accuracyM by viewModel.userLocationAccuracyM.collectAsStateWithLifecycle()
    val queuedRequests by viewModel.offlineQueueManager.pendingRequests.collectAsStateWithLifecycle()
    val sosPending = queuedRequests.any { it.type == "SOS" }
    var wasSosPending by remember { mutableStateOf(false) }
    LaunchedEffect(sosPending) {
        if (wasSosPending && !sosPending) {
            snackbarHostState.showSnackbar("✅ وصل نداء الفزعة إلى الخادم بنجاح")
        }
        wasSosPending = sosPending
    }

    var voiceState by remember { mutableStateOf(VoiceState()) }
    var searchFocusTick by remember { mutableIntStateOf(0) }
    val voiceHelper = remember(context) {
        VoiceSearchHelper(
            context = context,
            onFinal = { text ->
                state.searchQuery = text.trim()
                searchPanelOpen = true
            },
            onState = { s -> voiceState = s }
        )
    }
    DisposableEffect(Unit) {
        onDispose { voiceHelper.destroy() }
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) voiceHelper.start()
        else coroutineScope.launch { snackbarHostState.showSnackbar("مطلوب إذن الميكروفون للبحث الصوتي") }
    }

    LaunchedEffect(state.searchQuery, searchRetryNonce) {
        val q = state.searchQuery.trim()
        if (q.length < 2) {
            searchResults = emptyList()
            searchMessage = null
            isSearching = false
            searchPanelOpen = false
            autoFlyTopSearchResult = false
            return@LaunchedEffect
        }
        delay(240)
        isSearching = true
        searchPanelOpen = true
        var latestResults: List<RealValhallaNavigator.SearchAddressResult> = emptyList()
        PlaceSearchV2.search(
            query = q,
            userLat = if (hasRealLocation) safeUserLat else null,
            userLng = if (hasRealLocation) safeUserLng else null,
            providers = providers,
            stores = stores,
            properties = properties,
            context = context,
            selectedCity = state.selectedCity
        ).collect { hits ->
            latestResults = hits.map { it.toSearchAddressResult() }
            searchResults = latestResults
            if (latestResults.isNotEmpty()) searchMessage = null
        }
        if (autoFlyTopSearchResult) {
            autoFlyTopSearchResult = false
            val target = latestResults.firstOrNull() ?: OfflineMapManager.findCity(q)?.let { c ->
                RealValhallaNavigator.SearchAddressResult(
                    displayName = c.nameAr,
                    shortName = c.nameAr,
                    latitude = c.latitude,
                    longitude = c.longitude,
                    type = "city",
                    icon = "🏙️"
                )
            }
            if (target != null) {
                searchedPlace = target
                state.selectedEntity = null
                mapController.showSearchPin(target.shortName, target.latitude, target.longitude)
                mapController.flyTo(target.latitude, target.longitude, 16)
            }
        }
        searchMessage = if (latestResults.isEmpty()) "لا توجد نتائج لـ «$q» — تأكد من الاسم أو اختر من الخريطة" else null
        isSearching = false
    }

    var showLocationDisclosure by remember { mutableStateOf(false) }
    val addressStore = remember { LandmarkAddressStore(context.applicationContext) }
    var savedAddresses by remember { mutableStateOf<List<LandmarkAddress>>(emptyList()) }
    var showSavedAddresses by remember { mutableStateOf(false) }
    var showLandmarkAddress by remember { mutableStateOf(false) }
    LaunchedEffect(showLandmarkAddress, showSavedAddresses) {
        savedAddresses = withContext(Dispatchers.IO) { addressStore.getAll() }
    }
    val accuracyForBanner by viewModel.userLocationAccuracyM.collectAsStateWithLifecycle()
    var lastFixAtMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(safeUserLat, safeUserLng, hasRealLocation) {
        if (hasRealLocation) lastFixAtMs = System.currentTimeMillis()
    }
    val locationStatus = LocationHealth.evaluateFromState(
        context = context,
        hasRealLocation = hasRealLocation,
        accuracyM = accuracyForBanner,
        lastFixAtMs = lastFixAtMs
    )
    val gpsWeak = locationStatus is LocationStatus.Weak

    LaunchedEffect(Unit) {
        val mapHintPrefs = context.getSharedPreferences("map_prefs", android.content.Context.MODE_PRIVATE)
        if (!mapHintPrefs.getBoolean("pin_hint_shown", false)) {
            mapHintPrefs.edit().putBoolean("pin_hint_shown", true).apply()
            delay(1500)
            snackbarHostState.showSnackbar("اضغط مطولاً على الخريطة لتحديد نقطة")
        }
    }

    var hybridLabels by remember { mutableStateOf(true) }
    val is3DAvailable = remember { Map3D.isAvailable(context) }
    var map3dMessage by remember { mutableStateOf<String?>(null) }
    var use3DCssFallback by remember { mutableStateOf(false) }
    val valhallaSizeMb = remember(isTilesDownloaded) {
        if (isTilesDownloaded) ValhallaTileDownloader.getInstalledSizeMb(context) else 0
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.startLocationUpdates()
            coroutineScope.launch {
                snackbarHostState.showSnackbar("تم تفعيل نظام تحديد المواقع بدقة ✓")
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            OfflineMapManager.purgeCacheIfNeeded(context)
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("MapScreenContent", ignoredErr) }
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            viewModel.startLocationUpdates()
        } else {
            showLocationDisclosure = true
        }
    }

    LaunchedEffect(viewModel.selectedProvider, viewModel.selectedStore, viewModel.selectedProperty) {
        val targetEntity = viewModel.selectedProvider ?: viewModel.selectedStore ?: viewModel.selectedProperty
        if (targetEntity != null) {
            state.selectedEntity = targetEntity
            state.isRadarMode = false
            val (tLat, tLng) = when (targetEntity) {
                is ProviderEntity -> targetEntity.latitude to targetEntity.longitude
                is StoreEntity -> targetEntity.latitude to targetEntity.longitude
                is PropertyEntity -> targetEntity.latitude to targetEntity.longitude
                else -> 0.0 to 0.0
            }
            if (LandmarkAddress.isValid(tLat, tLng)) {
                mapController.flyTo(tLat, tLng, 16)
            }
        }
    }

    LaunchedEffect(viewModel.pendingMapFocusPoint, viewModel.pendingMapAutoNavigate) {
        val wp = viewModel.pendingMapFocusPoint ?: return@LaunchedEffect
        val autoNav = viewModel.pendingMapAutoNavigate
        viewModel.pendingMapFocusPoint = null
        viewModel.pendingMapAutoNavigate = false
        state.isRadarMode = false
        state.selectedEntity = null
        pinnedPoint = wp.latitude to wp.longitude
        searchedPlace = RealValhallaNavigator.SearchAddressResult(
            displayName = wp.name,
            shortName = wp.name,
            latitude = wp.latitude,
            longitude = wp.longitude,
            type = "chat_shared",
            icon = "📍"
        )
        if (autoNav) {
            state.startNavigation(wp)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            state.clearOffsets()
            viewModel.stopLocationUpdates()
        }
    }

    val isRegisteredUser = (currentUserId.isNotBlank() && currentUserId != "guest") || currentUserPhone.isNotBlank()
    val isProviderUser = remember(isRegisteredUser, currentUserId, currentUserPhone, providers, stores, properties) {
        isRegisteredUser && (
            providers.any { it.id == currentUserId || (currentUserPhone.isNotBlank() && it.phone == currentUserPhone) } ||
                stores.any { it.id == currentUserId || (currentUserPhone.isNotBlank() && it.phone == currentUserPhone) } ||
                properties.any { it.ownerId == currentUserId || (currentUserPhone.isNotBlank() && it.phone == currentUserPhone) }
            )
    }
    val selectedFilterLabel = ""

    val filteredProviders = remember(providers, state.selectedCategory, state.selectedCity, state.searchQuery, companionFilter, selectedFilterLabel) {
        var list = MapScreenFilters.filterProviders(providers, state.selectedCategory, state.selectedCity, state.searchQuery, selectedFilterLabel)
        val filter = companionFilter
        if (!filter.isNullOrBlank()) {
            list = list.filter { it.specialization.contains(filter) || it.profession.contains(filter) }
        }
        list
    }

    val filteredStores = remember(stores, state.selectedCategory, state.selectedCity, state.searchQuery, companionFilter, selectedFilterLabel) {
        var list = MapScreenFilters.filterStores(stores, state.selectedCategory, state.selectedCity, state.searchQuery, selectedFilterLabel)
        val filter = companionFilter
        if (!filter.isNullOrBlank()) {
            list = list.filter { it.name.contains(filter) || it.description.contains(filter) }
        }
        list
    }

    val filteredProperties = remember(properties, state.selectedCategory, state.selectedCity, state.searchQuery, companionFilter, selectedFilterLabel) {
        if (companionFilter != null) emptyList()
        else MapScreenFilters.filterProperties(properties, state.selectedCategory, state.selectedCity, state.searchQuery, selectedFilterLabel)
    }

    // 🏠 معالج «عنواني بالمعلم»
    if (showLandmarkAddress) {
        LandmarkAddressScreen(
            centerLat = safeUserLat,
            centerLng = safeUserLng,
            hasRealLocation = hasRealLocation,
            selectedCity = state.selectedCity,
            initialPoint = pinnedLandmarkTarget,
            onSaved = { addr ->
                pinnedLandmarkTarget = null
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("تم حفظ عنوانك: ${addr.describe()}")
                }
            },
            onClose = {
                pinnedLandmarkTarget = null
                showLandmarkAddress = false
            }
        )
        return
    }

    var currentTravelMode by remember { mutableStateOf(if (isDrivingMode) com.example.utils.NavTravelMode.CAR else com.example.utils.NavTravelMode.WALKING) }

    fun launchRoutePreview(destWp: NavWaypoint?, modeOverride: com.example.utils.NavTravelMode? = null) {
        val mode = modeOverride ?: currentTravelMode
        currentTravelMode = mode
        val rawWps = buildList {
            addAll(state.selectedWaypoints)
            if (destWp != null && LandmarkAddress.isValid(destWp.latitude, destWp.longitude)) {
                val duplicate = any {
                    kotlin.math.abs(it.latitude - destWp.latitude) < 0.0001 &&
                        kotlin.math.abs(it.longitude - destWp.longitude) < 0.0001
                }
                if (!duplicate) add(destWp)
            }
        }
        when {
            !hasRealLocation -> {
                viewModel.startLocationUpdates()
                coroutineScope.launch { snackbarHostState.showSnackbar("فعّل GPS وانتظر تحديد موقعك ثم أعد المحاولة") }
            }
            rawWps.isEmpty() -> {
                showDestinationPicker = true
            }
            else -> {
                previewRouteJob?.cancel()
                state.selectedEntity = null
                pinnedPoint = null
                searchedPlace = null
                navPhase = NavPhase.Computing(rawWps, driving = mode.isDriving, travelMode = mode)
                previewRouteJob = coroutineScope.launch {
                    val outcome = RouteRepository.computeRoute(
                        context = context,
                        originLat = safeUserLat,
                        originLng = safeUserLng,
                        waypoints = rawWps,
                        driving = mode.isDriving,
                        travelMode = mode
                    )
                    navPhase = when (outcome) {
                        is RouteOutcome.Success -> NavPhase.Preview(
                            waypoints = rawWps,
                            alternatives = outcome.alternatives,
                            selectedAltIndex = 0,
                            activeRoute = outcome.primary,
                            driving = mode.isDriving,
                            travelMode = mode
                        )
                        is RouteOutcome.Failed -> NavPhase.Failed(
                            waypoints = rawWps,
                            reasonAr = outcome.reasonAr,
                            canDownloadOfflinePack = outcome.canDownloadOfflinePack,
                            driving = mode.isDriving,
                            travelMode = mode
                        )
                    }
                }
            }
        }
    }

    // 🧭 شاشة الملاحة الكاملة (تعمل بعد حساب المسار ومعاينته لتجنب الشاشة السوداء)
    if (state.isNavigating || navPhase is NavPhase.Navigating) {
        val navPhaseData = navPhase as? NavPhase.Navigating
        val effectiveWaypoints = navPhaseData?.waypoints ?: state.navWaypoints
        val effectiveRoute = navPhaseData?.initialRoute ?: state.pendingSavedOfflineRoute?.routeResult
        DisposableEffect(Unit) {
            viewModel.startNavigationTracking()
            onDispose { viewModel.stopNavigationTracking() }
        }
        val hazardZones = remember(filteredProviders, roadReports) {
            HazardAlerts.roadDifficultyZones(filteredProviders) + roadReports.map { it.toMapZone() }
        }
        NavigationScreen(
            targetEntity = null,
            userLat = safeUserLat,
            userLng = safeUserLng,
            hasRealLocation = hasRealLocation,
            isDrivingMode = navPhaseData?.driving ?: isDrivingMode,
            initialWaypoints = effectiveWaypoints,
            initialSavedRoute = effectiveRoute,
            onFinishNavigation = {
                navPhase = NavPhase.Browse
                state.stopNavigation()
            },
            nearbyProviders = filteredProviders,
            nearbyStores = filteredStores,
            hazardZones = hazardZones,
            initialMapMode = state.currentMapMode,
            initialUse3D = navPhaseData?.use3D,
            initialOfflineOnly = state.mapLayer == MapLayer.VALHALLA_OFFLINE
        )
        return
    }

    val roadReportCellKey = remember(safeUserLat, safeUserLng, hasRealLocation) {
        if (hasRealLocation && LandmarkAddress.isValid(safeUserLat, safeUserLng)) {
            RoadReportRepository.computeCellId(safeUserLat, safeUserLng)
        } else ""
    }
    LaunchedEffect(roadReportCellKey, settingsState.enableMapLiveTrafficReports) {
        if (settingsState.enableMapLiveTrafficReports && roadReportCellKey.isNotBlank()) {
            RoadReportRepository.fetchNearbyReports(safeUserLat, safeUserLng)
                .onSuccess { roadReports = it }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = com.example.ui.theme.MapUi.Bg,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = com.example.ui.theme.MapUi.SurfaceSolid,
                    contentColor = com.example.ui.theme.MapUi.TextPrimary,
                    actionColor = com.example.ui.theme.EmeraldGreen,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(com.example.ui.theme.MapUi.Bg)
                .padding(paddingValues)
        ) {
            val activePreview = navPhase as? NavPhase.Preview
            MapScreenViewport(
                context = context,
                coroutineScope = coroutineScope,
                snackbarHostState = snackbarHostState,
                viewModel = viewModel,
                state = state,
                filteredProviders = filteredProviders,
                filteredStores = filteredStores,
                filteredProperties = filteredProperties,
                bookings = bookings,
                safeUserLat = safeUserLat,
                safeUserLng = safeUserLng,
                hasRealLocation = hasRealLocation,
                is3DAvailable = is3DAvailable,
                use3DCssFallback = use3DCssFallback,
                onFallback3DCss = { reason, isUnavailable ->
                    map3dMessage = reason
                    use3DCssFallback = true
                    if (isUnavailable) {
                        coroutineScope.launch { snackbarHostState.showSnackbar(reason) }
                    }
                },
                hybridLabels = hybridLabels,
                onToggleHybridLabels = { hybridLabels = !hybridLabels },
                isPinPickMode = isPinPickMode,
                onMapPicked = { lat, lng ->
                    isPinPickMode = false
                    pinnedPoint = lat to lng
                    state.selectedEntity = null
                    searchedPlace = null
                },
                onCancelPinPick = { isPinPickMode = false },
                centerCoords = centerCoords,
                onCenterChanged = { lat, lng -> centerCoords = lat to lng },
                searchedPlace = searchedPlace,
                pinnedPoint = pinnedPoint,
                areTilesFailing = areTilesFailing,
                onTilesStatus = { areTilesFailing = it },
                gpsWeak = gpsWeak,
                accuracyForBanner = accuracyForBanner,
                isEcoMode = isEcoMode,
                isManualLoc = isManualLoc,
                isTilesDownloaded = isTilesDownloaded,
                valhallaSizeMb = valhallaSizeMb,
                groupMembers = groupMembers,
                showZones = showZones,
                coverageRefreshTick = coverageRefreshTick,
                quakesJson = quakesJson,
                rainUrl = rainUrl,
                savedAddresses = savedAddresses,
                sosPending = sosPending,
                roadReports = roadReports,
                onSelectOsmPoi = { res ->
                    searchedPlace = res
                    state.selectedEntity = null
                    mapController.showSearchPin(res.shortName, res.latitude, res.longitude)
                    mapController.flyTo(res.latitude, res.longitude, 16)
                },
                onMapTap = { tapLat, tapLng ->
                    pinnedPoint = null
                    searchPanelOpen = false
                    state.selectedEntity = null
                    val preview = navPhase as? NavPhase.Preview
                    if (preview != null && preview.activeRoute.coordinates.size >= 2) {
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
                        coroutineScope.launch {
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
                            val built = PointInfoBuilder.build(
                                lat = tapLat,
                                lng = tapLng,
                                name = resolved.title,
                                category = catText,
                                route = coords,
                                userLat = if (hasRealLocation) safeUserLat else null,
                                userLng = if (hasRealLocation) safeUserLng else null,
                                steps = steps
                            )
                            previewTapPointInfo = built
                            if (built.onRoute) {
                                mapController.setPreviewCursor(tapLat, tapLng)
                            }
                        }
                    } else {
                        previewTapPointInfo = null
                    }
                },
                onOpenLandmarkAddress = { showLandmarkAddress = true },
                onOpenSavedAddresses = { showSavedAddresses = true },
                mapController = mapController,
                userAccuracyM = accuracyForBanner,
                routeCoordinates = activePreview?.activeRoute?.coordinates ?: emptyList(),
                altRouteCoordinatesList = activePreview?.alternatives?.map { it.route.coordinates }?.filter { it != activePreview.activeRoute.coordinates } ?: emptyList(),
                routeKey = activePreview?.let { "preview_${it.selectedAltIndex}_${it.activeRoute.coordinates.size}_${it.travelMode.name}" } ?: "",
                fitOnRouteUpdate = activePreview != null,
                onLayerUnavailable = {
                    val revertTo = prevBeforeSwitch
                    if (revertTo != state.currentMapMode) {
                        state.currentMapMode = revertTo
                    }
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("هذه الطبقة غير متوفرة بدون إنترنت — تم الرجوع للطبقة السابقة")
                    }
                }
            )

            MapScreenTopSearchAndResults(
                coroutineScope = coroutineScope,
                snackbarHostState = snackbarHostState,
                keyboardController = keyboardController,
                state = state,
                themeColors = themeColors,
                onBackClick = onBackClick,
                onVoiceSearchClick = {
                    if (voiceHelper.hasMicPermission()) {
                        voiceHelper.start()
                    } else {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                isTilesDownloaded = isTilesDownloaded,
                onOpenDownloadDialog = { showDownloadDialog = true },
                onOpenDiagnostics = { showDiagnostics = true },
                searchPanelOpen = searchPanelOpen,
                onOpenSearchPanel = { searchPanelOpen = true },
                onCloseSearchPanel = { searchPanelOpen = false },
                onRetrySearch = {
                    autoFlyTopSearchResult = true
                    searchRetryNonce++
                },
                onPickOnMapClick = {
                    isPinPickMode = true
                    searchPanelOpen = false
                    keyboardController?.hide()
                },
                isSearching = isSearching,
                searchResults = searchResults,
                searchMessage = searchMessage,
                onSelectSearchResult = { res ->
                    searchedPlace = res
                    state.selectedEntity = null
                    mapController.showSearchPin(res.shortName, res.latitude, res.longitude)
                    mapController.flyTo(res.latitude, res.longitude, 16)
                },
                focusTick = searchFocusTick,
                safeUserLat = safeUserLat,
                safeUserLng = safeUserLng,
                hasRealLocation = hasRealLocation
            )

            var showToolsMenu by remember { mutableStateOf(false) }

            MapFabCluster(
                isNavigating = state.isNavigating,
                locateActive = hasRealLocation,
                onNavigate = {
                    val entityWp = when (val ent = state.selectedEntity) {
                        is ProviderEntity -> NavWaypoint(name = ent.name, latitude = ent.latitude, longitude = ent.longitude)
                        is StoreEntity -> NavWaypoint(name = ent.name, latitude = ent.latitude, longitude = ent.longitude)
                        is PropertyEntity -> NavWaypoint(name = ent.title, latitude = ent.latitude, longitude = ent.longitude)
                        else -> null
                    }
                    val searchedWp = searchedPlace?.let {
                        NavWaypoint(name = it.shortName, latitude = it.latitude, longitude = it.longitude)
                    }
                    val pinnedWp = pinnedPoint?.let {
                        NavWaypoint(name = "نقطة محددة", latitude = it.first, longitude = it.second)
                    }
                    launchRoutePreview(entityWp ?: searchedWp ?: pinnedWp)
                },
                onLayers = { state.showLayerDialog = true },
                onZoomIn = {
                    val use3D = state.is3DTerrainEnabled && is3DAvailable && !use3DCssFallback
                    if (!use3D) mapController.zoomIn()
                    state.zoomInTick++
                },
                onZoomOut = {
                    val use3D = state.is3DTerrainEnabled && is3DAvailable && !use3DCssFallback
                    if (!use3D) mapController.zoomOut()
                    state.zoomOutTick++
                },
                onLocate = {
                    val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (!hasFine && !hasCoarse) {
                        locationPermissionLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        )
                        coroutineScope.launch { snackbarHostState.showSnackbar("اسمح بإذن الموقع لعرض موقعك على الخريطة 📍") }
                    } else {
                        viewModel.startLocationUpdates()
                        val use3D = state.is3DTerrainEnabled && is3DAvailable && !use3DCssFallback
                        if (!use3D && LandmarkAddress.isValid(safeUserLat, safeUserLng)) {
                            if (hasRealLocation) {
                                mapController.setUser(safeUserLat, safeUserLng, accuracyForBanner, pan = false)
                            }
                            mapController.recenter(safeUserLat, safeUserLng, 16)
                        }
                        state.recenterTick++
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                if (hasRealLocation) "تمت إعادة التمركز إلى موقعك 📍"
                                else "جارٍ تحديد موقعك… تأكد من تفعيل GPS"
                            )
                        }
                    }
                },
                onMore = { showToolsMenu = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 12.dp, bottom = 90.dp)
            )

            if (showToolsMenu) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 72.dp, bottom = 140.dp)
                ) {
                    // [نظام خرائط وملاحة عالمي - ملكنا]
                    DropdownMenu(
                        expanded = showToolsMenu,
                        onDismissRequest = { showToolsMenu = false },
                        containerColor = MapUi.SurfaceSolid,
                        modifier = Modifier.border(1.dp, MapUi.Border, RoundedCornerShape(MapUi.RadiusS))
                    ) {
                        DropdownMenuItem(
                            text = { Text("فزعة طوارئ", color = MapUi.Danger, fontWeight = FontWeight.Bold) },
                            leadingIcon = { Icon(Icons.Default.Emergency, null, tint = MapUi.Danger) },
                            onClick = { showToolsMenu = false; showSosDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("خدمات الطريق", color = MapUi.Ok) },
                            leadingIcon = { Icon(Icons.Default.LocalShipping, null, tint = MapUi.Ok) },
                            onClick = { showToolsMenu = false; showServicesSheet = true }
                        )
                        DropdownMenuItem(
                            text = { Text("بلاغات الطرق", color = MapUi.Warn) },
                            leadingIcon = { Icon(Icons.Default.Warning, null, tint = MapUi.Warn) },
                            onClick = { showToolsMenu = false; showRoadReportDialog = true }
                        )
                        HorizontalDivider(color = MapUi.Border)
                        DropdownMenuItem(
                            text = { Text(if (state.nightMode) "وضع النهار" else "الوضع الليلي", color = MapUi.TextPrimary) },
                            leadingIcon = { Icon(if (state.nightMode) Icons.Default.LightMode else Icons.Default.Bedtime, null, tint = MapUi.RoyalTop) },
                            onClick = { showToolsMenu = false; state.nightMode = !state.nightMode }
                        )
                        DropdownMenuItem(
                            text = { Text("إدخال إحداثيات", color = MapUi.TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.EditLocationAlt, null, tint = MapUi.RoyalTop) },
                            onClick = { showToolsMenu = false; showCoordinateDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("تشخيص GPS", color = MapUi.TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.SatelliteAlt, null, tint = MapUi.Accent) },
                            onClick = { showToolsMenu = false; showGnss = true }
                        )
                        DropdownMenuItem(
                            text = { Text("تتبع المجموعة", color = MapUi.TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Group, null, tint = MapUi.Ok) },
                            onClick = { showToolsMenu = false; showGroupTracking = true }
                        )
                        HorizontalDivider(color = MapUi.Border)
                        DropdownMenuItem(
                            text = { Text("كاميرا الواقع المعزز (AR)", color = MapUi.TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.CameraAlt, null, tint = Color(0xFF38BDF8)) },
                            onClick = {
                                showToolsMenu = false
                                state.isRadarMode = false
                                state.isHeatmapActive = false
                                state.currentMapMode = MapMode.AR_VPS
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (state.isRadarMode) "إغلاق الرادار المباشر" else "رادار الخدمات المباشر", color = MapUi.TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.TrackChanges, null, tint = Color(0xFF00E5FF)) },
                            onClick = {
                                showToolsMenu = false
                                val nextRadar = !state.isRadarMode
                                state.isRadarMode = nextRadar
                                if (!nextRadar) state.isHeatmapActive = false
                                else if (state.currentMapMode == MapMode.AR_VPS) state.currentMapMode = MapMode.SATELLITE
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("خريطة الحرارة بالرادار", color = MapUi.TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Whatshot, null, tint = Color(0xFFF59E0B)) },
                            onClick = {
                                showToolsMenu = false
                                if (state.currentMapMode == MapMode.AR_VPS) state.currentMapMode = MapMode.SATELLITE
                                state.isRadarMode = true
                                state.isHeatmapActive = !state.isHeatmapActive
                            }
                        )
                    }
                }
            }

            MapContextBanner(
                text = when {
                    areTilesFailing -> "الخريطة تحتاج إنترنت أو حزمة عرض"
                    locationStatus is LocationStatus.NoPermission -> "اسمح بإذن الموقع لعرض مكانك"
                    locationStatus is LocationStatus.ProviderOff -> "الموقع متوقف — يرجى تفعيل GPS"
                    locationStatus is LocationStatus.Searching -> "جارٍ البحث عن الأقمار الصناعية (GPS)…"
                    locationStatus is LocationStatus.Weak -> "إشارة ضعيفة (±${locationStatus.accuracyM} م) — اضغط «عنواني بالمعلم»"
                    else -> null
                },
                color = when {
                    areTilesFailing -> MapUi.Warn
                    locationStatus is LocationStatus.NoPermission || locationStatus is LocationStatus.ProviderOff -> MapUi.Danger
                    locationStatus is LocationStatus.Searching -> MapUi.Warn
                    locationStatus is LocationStatus.Weak -> MapUi.RoyalTop
                    else -> MapUi.RoyalTop
                },
                icon = when {
                    areTilesFailing -> Icons.Default.CloudOff
                    locationStatus is LocationStatus.NoPermission || locationStatus is LocationStatus.ProviderOff -> Icons.Default.LocationDisabled
                    locationStatus is LocationStatus.Searching -> Icons.Default.GpsNotFixed
                    else -> Icons.Default.LocationSearching
                },
                onClick = {
                    when {
                        areTilesFailing -> showDownloadDialog = true
                        locationStatus is LocationStatus.NoPermission -> locationPermissionLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        )
                        locationStatus is LocationStatus.ProviderOff -> {
                            try {
                                val settingsIntent = android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(settingsIntent)
                            } catch (_: Exception) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("تعذر فتح إعدادات الموقع — افتح إعدادات GPS يدوياً")
                                }
                            }
                        }
                        locationStatus is LocationStatus.Weak -> showLandmarkAddress = true
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 78.dp, start = 14.dp, end = 70.dp)
            )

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
                    onDismissSearchedPlace = { searchedPlace = null },
                    pinnedPoint = pinnedPoint,
                    onDismissPinnedPoint = { pinnedPoint = null },
                    onAddLandmarkForPin = { showAddLandmarkForPin = it },
                    onOpenLandmarkForPin = {
                        pinnedLandmarkTarget = it
                        showLandmarkAddress = true
                    },
                    onOpenProviderDetails = onOpenProviderDetails,
                    onOpenStoreDetails = onOpenStoreDetails,
                    onOpenPropertyDetails = onOpenPropertyDetails,
                    onRequestBooking = onRequestBooking,
                    onStartRoutePreview = { wp -> launchRoutePreview(wp, null) },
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
                        launchRoutePreview(wps?.lastOrNull(), mode)
                    },
                    onSelectAlternative = { idx ->
                        val p = navPhase as? NavPhase.Preview ?: return@MapRoutePreviewOverlay
                        val chosen = p.alternatives.getOrNull(idx)?.route ?: return@MapRoutePreviewOverlay
                        navPhase = p.copy(selectedAltIndex = idx, activeRoute = chosen)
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
                        navPhase = NavPhase.Navigating(
                            waypoints = p.waypoints,
                            initialRoute = p.activeRoute,
                            driving = p.travelMode.isDriving,
                            travelMode = p.travelMode,
                            use3D = use3D
                        )
                    },
                    onCancel = {
                        previewRouteJob?.cancel()
                        previewRouteJob = null
                        navPhase = NavPhase.Browse
                        mapController.clearRoute()
                        mapController.clearPreviewCursor()
                    },
                    onRetry = { failed ->
                        launchRoutePreview(failed.waypoints.lastOrNull(), failed.travelMode)
                    },
                    onUseApproximate = { failed ->
                        mapController.clearPreviewCursor()
                        val approx = RouteRepository.buildApproximateRoute(
                            originLat = safeUserLat,
                            originLng = safeUserLng,
                            waypoints = failed.waypoints,
                            driving = failed.travelMode.isDriving
                        )
                        navPhase = NavPhase.Navigating(
                            waypoints = failed.waypoints,
                            initialRoute = approx,
                            driving = failed.travelMode.isDriving,
                            travelMode = failed.travelMode
                        )
                    },
                    onOpenDownloadPack = { showDownloadDialog = true },
                    tapPointInfo = previewTapPointInfo,
                    onDismissTapPoint = {
                        previewTapPointInfo = null
                        mapController.clearPreviewCursor()
                    }
                )
            }

            MapLayersAndServicesSheetsHost(
                coroutineScope = coroutineScope,
                snackbarHostState = snackbarHostState,
                state = state,
                showServicesSheet = showServicesSheet,
                onDismissServicesSheet = { showServicesSheet = false },
                companionFilter = companionFilter,
                onSelectCompanionFilter = { companionFilter = it },
                isTilesDownloaded = isTilesDownloaded,
                valhallaSizeMb = valhallaSizeMb,
                onClearTilesFailing = { areTilesFailing = false },
                onOpenDownloadDialog = { showDownloadDialog = true },
                is3DAvailable = is3DAvailable,
                onPrepare3DToggle = { enabled ->
                    map3dMessage = null
                    if (enabled) use3DCssFallback = false
                },
                showMoreLayersSheet = showMoreLayersSheet,
                onDismissMoreLayersSheet = { showMoreLayersSheet = false },
                showZones = showZones,
                onSetShowZones = { showZones = it },
                onCoverageCleared = { coverageRefreshTick++ },
                adminRole = adminRole,
                isRegisteredUser = isRegisteredUser,
                isProvider = isProviderUser,
                enableLiveTrafficByAdmin = settingsState.enableMapLiveTrafficReports
            )
        }
    }

    if (state.showLandmarkFilterSheet) {
        com.example.ui.screens.map.components.MapLandmarkFilterSheet(
            showLabelsOnMap = state.showLabelsOnMap,
            onToggleLabelsOnMap = { enabled ->
                state.showLabelsOnMap = enabled
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        if (enabled) "👁️ تم إظهار أسماء الشوارع والمعالم"
                        else "🙈 تم إخفاء أسماء الشوارع والمعالم لتخفيف الازدحام"
                    )
                }
            },
            visibleFilters = state.visibleLandmarkFilters,
            onToggleFilter = { filter ->
                val current = state.visibleLandmarkFilters.toMutableSet()
                if (current.contains(filter)) current.remove(filter) else current.add(filter)
                state.visibleLandmarkFilters = current
            },
            onSelectAll = {
                state.visibleLandmarkFilters = com.example.ui.screens.map.components.MapLandmarkFilter.entries.toSet()
            },
            onClearAll = {
                state.visibleLandmarkFilters = emptySet()
            },
            onDismiss = { state.showLandmarkFilterSheet = false }
        )
    }

    MapScreenDialogsHost(
        context = context,
        coroutineScope = coroutineScope,
        snackbarHostState = snackbarHostState,
        viewModel = viewModel,
        state = state,
        themeColors = themeColors,
        providers = providers,
        stores = stores,
        hasRealLocation = hasRealLocation,
        safeUserLat = safeUserLat,
        safeUserLng = safeUserLng,
        accuracyM = accuracyM,
        showLocationDisclosure = showLocationDisclosure,
        onDismissLocationDisclosure = { showLocationDisclosure = false },
        locationPermissionLauncher = locationPermissionLauncher,
        showGnss = showGnss,
        onDismissGnss = { showGnss = false },
        onOpenLandmarkAddress = { showLandmarkAddress = true },
        showGroupTracking = showGroupTracking,
        onDismissGroupTracking = { showGroupTracking = false },
        onGroupMembersUpdated = { groupMembers = it },
        onFocusGroupMember = { res ->
            searchedPlace = res
            state.selectedEntity = null
        },
        showDownloadDialog = showDownloadDialog,
        onDismissDownloadDialog = { showDownloadDialog = false },
        onTilesDownloaded = { isTilesDownloaded = true },
        showSosDialog = showSosDialog,
        onDismissSosDialog = { showSosDialog = false },
        showDiagnostics = showDiagnostics,
        onDismissDiagnostics = { showDiagnostics = false },
        onDiagnosticsTilesUpdated = { isTilesDownloaded = ValhallaTileDownloader.isTilesDownloaded(context) },
        showSavedAddresses = showSavedAddresses,
        savedAddresses = savedAddresses,
        onSavedAddressesUpdated = { savedAddresses = it },
        addressStore = addressStore,
        onDismissSavedAddresses = { showSavedAddresses = false },
        showDestinationPicker = showDestinationPicker,
        onDismissDestinationPicker = { showDestinationPicker = false },
        onEnablePinPickMode = {
            isPinPickMode = true
            pinnedPoint = null
            state.selectedEntity = null
            searchedPlace = null
        },
        onOpenCoordinateDialog = { showCoordinateDialog = true },
        showCoordinateDialog = showCoordinateDialog,
        onDismissCoordinateDialog = { showCoordinateDialog = false },
        pinnedPoint = pinnedPoint,
        onPinConfirmedFromCoords = { lat, lng ->
            pinnedPoint = lat to lng
            searchedPlace = null
            state.selectedEntity = null
        },
        showAddLandmarkForPin = showAddLandmarkForPin,
        onDismissAddLandmarkForPin = { showAddLandmarkForPin = null }
    )

    LaunchedEffect(map3dMessage) {
        map3dMessage?.let {
            snackbarHostState.showSnackbar(it)
            map3dMessage = null
        }
    }

    if (voiceState.status != VoiceStatus.IDLE) {
        VoiceSearchDialog(
            state = voiceState,
            onCancel = { voiceHelper.cancel() },
            onRetry = { voiceHelper.start() },
            onUseKeyboard = {
                voiceHelper.cancel()
                searchFocusTick++
            },
            onOpenSettings = {
                VoiceSearchHelper.openVoiceSettings(context)
            }
        )
    }

    if (showRoadReportDialog) {
        val reportLat = pinnedPoint?.first ?: centerCoords?.first ?: safeUserLat
        val reportLng = pinnedPoint?.second ?: centerCoords?.second ?: safeUserLng
        RoadReportDialog(
            targetLat = reportLat,
            targetLng = reportLng,
            hasValidLocation = LandmarkAddress.isValid(reportLat, reportLng),
            reports = roadReports,
            onReportsUpdated = { roadReports = it },
            onFeedback = { msg -> coroutineScope.launch { snackbarHostState.showSnackbar(msg) } },
            onDismiss = { showRoadReportDialog = false }
        )
    }
}
