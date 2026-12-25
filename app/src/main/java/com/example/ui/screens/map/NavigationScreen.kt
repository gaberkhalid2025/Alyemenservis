package com.example.ui.screens.map

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.isEnglish
import com.example.ui.tr
import com.example.ui.trText
import com.example.ui.screens.map.components.HudMirrorOverlay
import com.example.ui.screens.map.components.PrimaryLayersBottomSheet
import com.example.ui.screens.map.components.RouteStreetsBottomSheet
import com.example.ui.screens.map.components.RouteStreetsHelper
import com.example.ui.screens.map.utils.MapDistanceCalculator
import com.example.ui.screens.map.utils.OfflineTileInterceptor
import com.example.ui.theme.*
import com.example.utils.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private const val NAV_TAG = "NavigationScreen"

private fun bearingBetweenCoords(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
    val phi1 = Math.toRadians(lat1)
    val phi2 = Math.toRadians(lat2)
    val dLon = Math.toRadians(lng2 - lng1)
    val y = sin(dLon) * cos(phi2)
    val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLon)
    return ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).toFloat()
}

enum class NavVehicleProfile(
    val labelAr: String,
    val emoji: String,
    val hazardThresholdM: Double,
    val speedFactor: Double
) {
    SEDAN("صالون", "🚗", 350.0, 1.0),
    FOUR_BY_FOUR("دفع رباعي", "🚙", 220.0, 1.08),
    MOTORCYCLE("دراجة", "🏍️", 300.0, 1.15);

    fun next(): NavVehicleProfile = when (this) {
        SEDAN -> FOUR_BY_FOUR
        FOUR_BY_FOUR -> MOTORCYCLE
        MOTORCYCLE -> SEDAN
    }
}

/**
 * 🧭 NavigationScreen
 * المنسّق الرئيسي للملاحة خطوة بخطوة:
 * يدير محرك الصوت والتنبيهات، المسار وإعادة التوجيه، التقدير المؤقت (Dead Reckoning)، الخريطة،
 * ويفوّض واجهة القيادة المبسطة إلى [NavigationCompactWidgets]
 * والحوارات إلى [NavigationDialogsHost].
 */
@Composable
fun NavigationScreen(
    targetEntity: Any? = null,
    userLat: Double,
    userLng: Double,
    onFinishNavigation: () -> Unit,
    downloadUrl: String = ValhallaTileDownloader.DEFAULT_DOWNLOAD_URL,
    nearbyProviders: List<ProviderEntity> = emptyList(),
    nearbyStores: List<StoreEntity> = emptyList(),
    initialWaypoints: List<NavWaypoint> = emptyList(),
    initialSavedRoute: NavRouteResult? = null,
    hasRealLocation: Boolean = true,
    isDrivingMode: Boolean = true,
    bookingId: String? = null,
    chatBridge: BookingChatBridge? = null,
    hazardZones: List<MapZone> = emptyList(),
    initialMapMode: MapMode = MapMode.NAV_TACTICAL,
    initialUse3D: Boolean? = null,
    initialOfflineOnly: Boolean = false,
    onArrivedAtWaypoint: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val latestLat by rememberUpdatedState(userLat)
    val latestLng by rememberUpdatedState(userLng)

    // ───────── الصوت (محرك متعدد + نغمات أوفلاين احتياطية + إعداد ذكي) ─────────
    var voiceEnabled by remember { mutableStateOf(true) }
    var voiceState by remember {
        mutableStateOf(
            ArabicNavigationVoiceEngine.VoiceEngineState(
                googleTtsInstalled = ArabicNavigationVoiceEngine.isPackageInstalled(
                    context,
                    ArabicNavigationVoiceEngine.GOOGLE_TTS_PACKAGE
                )
            )
        )
    }
    var showVoiceSetupDialog by remember { mutableStateOf(false) }
    var voiceHintShown by remember { mutableStateOf(false) }

    val voiceEngine = remember(context) {
        ArabicNavigationVoiceEngine(context) { newState ->
            voiceState = newState
        }
    }
    DisposableEffect(voiceEngine) {
        voiceEngine.initialize()
        onDispose { voiceEngine.shutdown() }
    }

    LaunchedEffect(voiceState.isInitializing, voiceState.usingAudioCueFallback) {
        if (!voiceState.isInitializing && voiceState.usingAudioCueFallback && !voiceHintShown) {
            voiceHintShown = true
            val res = snackbarHostState.showSnackbar(
                message = trText("تعمل نغمات التوجيه المدمجة — لتفعيل النطق العربي اضغط إعداد", "Built-in guidance chimes active — tap setup to enable Arabic voice", isEn),
                actionLabel = trText("إعداد الصوت", "Voice Setup", isEn),
                duration = SnackbarDuration.Long
            )
            if (res == SnackbarResult.ActionPerformed) {
                showVoiceSetupDialog = true
            }
        }
    }

    val speak: (String, ManeuverType?, Boolean) -> Unit = { text, maneuver, urgent ->
        if (voiceEnabled) {
            voiceEngine.speak(text, maneuver, urgent)
        }
    }

    // ───────── المحطات ─────────
    val waypoints = remember {
        mutableStateListOf<NavWaypoint>().apply {
            val fromParams = initialWaypoints.filter { isValidCoordinate(it.latitude, it.longitude) }
            if (fromParams.isNotEmpty()) addAll(fromParams) else legacyTargetWaypoint(targetEntity)?.let { add(it) }
        }
    }
    if (waypoints.isEmpty()) {
        LaunchedEffect(Unit) { onFinishNavigation() }
        return
    }

    // [إصلاح 19] إبقاء الشاشة مضاءة طوال فترة الملاحة
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // [إصلاح 19] تأكيد الخروج بزر الرجوع لمنع الإنهاء العرضي
    var showExitConfirm by remember { mutableStateOf(false) }
    BackHandler(enabled = true) { showExitConfirm = true }

    var currentWaypointIndex by remember { mutableIntStateOf(0) }
    var routeForIndex by remember { mutableIntStateOf(0) }
    var lastArrivalAt by remember { mutableLongStateOf(0L) }
    var routeVersion by remember { mutableIntStateOf(0) }
    var routeResult by remember { mutableStateOf(initialSavedRoute) }
    var isLoadingRoute by remember { mutableStateOf(initialSavedRoute == null) }
    var tracker by remember { mutableStateOf(initialSavedRoute?.let { RouteTracker(it.coordinates) }) }
    var trackerState by remember { mutableStateOf<TrackerResult?>(null) }
    var routeAlternatives by remember {
        mutableStateOf(
            initialSavedRoute?.let {
                listOf(NavRouteAlternative(trText("💾 مسار محفوظ", "💾 Saved Route", isEn), it, isFastest = true))
            } ?: emptyList()
        )
    }
    var selectedAltIndex by remember { mutableIntStateOf(0) }
    val initialWaypointCount = remember { waypoints.size }
    var isTilesDownloaded by remember { mutableStateOf(ValhallaTileDownloader.isTilesDownloaded(context)) }
    var navOfflineOnly by remember { mutableStateOf(initialOfflineOnly && isTilesDownloaded) }
    var navigationFinished by remember { mutableStateOf(false) }
    var followUser by remember { mutableStateOf(true) }
    var mapMode by remember {
        mutableStateOf(
            if (initialMapMode == MapMode.CUSTOM_SERVER) MapMode.CUSTOM_SERVER
            else MapMode.NAV_TACTICAL
        )
    }
    var pendingStop by remember { mutableStateOf<NavWaypoint?>(null) }
    var showAddStopDialog by remember { mutableStateOf(false) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    var showStreetsSheet by remember { mutableStateOf(false) }
    var showNavLayersSheet by remember { mutableStateOf(false) }
    var focusRoutePoint by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var focusRouteTick by remember { mutableIntStateOf(0) }
    var navRecenterTick by remember { mutableIntStateOf(0) }
    var navZoomInTick by remember { mutableIntStateOf(0) }
    var navZoomOutTick by remember { mutableIntStateOf(0) }
    var fitRouteBoundsTick by remember { mutableIntStateOf(0) }
    var showLabelsOnMap by remember { mutableStateOf(true) }
    var showNavMenu by remember { mutableStateOf(false) }
    var isSavingOffline by remember { mutableStateOf(false) }
    var isSimulating by remember { mutableStateOf(false) }
    var isSimPaused by remember { mutableStateOf(false) }
    var simSpeedMultiplier by remember { mutableIntStateOf(1) }
    var simCoordIndex by remember { mutableIntStateOf(0) }
    var simBearing by remember { mutableFloatStateOf(0f) }

    val speedEstimator = remember { SpeedEstimator() }
    val offRoute = remember { OffRouteDetector(NavConfig.OFF_ROUTE_THRESHOLD_METERS) }
    val arrival = remember { ArrivalDetector(NavConfig.ARRIVAL_THRESHOLD_METERS) }
    var currentSpeedKmh by remember { mutableIntStateOf(0) }
    var lastRerouteAt by remember { mutableLongStateOf(0L) }
    val announced = remember { mutableSetOf<String>() }
    var routeFailures by remember { mutableIntStateOf(0) }

    val voicePrefs = remember { context.getSharedPreferences("voice_prefs", Context.MODE_PRIVATE) }
    var dialectVoice by remember { mutableStateOf(voicePrefs.getBoolean("dialect_v2", true)) }

    val navPrefs = remember { context.getSharedPreferences("nav_prefs", Context.MODE_PRIVATE) }
    var simpleMode by remember { mutableStateOf(navPrefs.getBoolean("simple_mode", true)) }
    val canUse3D = remember { Nav3D.isAvailable(context) }
    var use3DNav by remember {
        mutableStateOf(canUse3D && (initialUse3D ?: navPrefs.getBoolean("use_3d_nav", true)))
    }
    LaunchedEffect(initialUse3D) {
        if (initialUse3D != null && canUse3D) {
            use3DNav = initialUse3D
            navPrefs.edit().putBoolean("use_3d_nav", initialUse3D).apply()
        }
    }
    var is3DTiltEnabled by remember { mutableStateOf(navPrefs.getBoolean("nav_3d_tilt", true)) }
    val bearingTracker = remember { BearingTracker() }
    var navBearing by remember { mutableFloatStateOf(0f) }
    var tapPointInfo by remember { mutableStateOf<PointInfo?>(null) }
    LaunchedEffect(tapPointInfo) {
        if (tapPointInfo != null) {
            delay(5_000L)
            tapPointInfo = null
        }
    }

    var isTopCardCollapsed by remember { mutableStateOf(false) }
    var isBottomCardCollapsed by remember { mutableStateOf(true) }
    var showHud by remember { mutableStateOf(false) }
    var isHudMirrored by remember { mutableStateOf(true) }
    var vehicleProfile by remember { mutableStateOf(NavVehicleProfile.SEDAN) }

    val tripRecorder = remember { TripRecorder() }
    var isRecordingTrip by remember { mutableStateOf(false) }
    var recordedPointCount by remember { mutableIntStateOf(0) }
    val warnedHazards = remember { mutableSetOf<String>() }
    var activeHazardBanner by remember { mutableStateOf<String?>(null) }

    var drActive by remember { mutableStateOf(false) }
    var lastAlong by remember { mutableDoubleStateOf(0.0) }
    var lastSpeedMps by remember { mutableDoubleStateOf(0.0) }

    // تنبيه صوتي ومرئي مسبق قبل الدخول لمناطق وعورة الطريق وفق نوع المركبة
    LaunchedEffect(userLat, userLng, hazardZones, hasRealLocation, vehicleProfile) {
        if (!hasRealLocation || hazardZones.isEmpty()) {
            activeHazardBanner = null
            return@LaunchedEffect
        }
        val z = HazardAlerts.nearest(userLat, userLng, hazardZones, thresholdMeters = vehicleProfile.hazardThresholdM)
        if (z != null) {
            val msg = HazardAlerts.describeZone(z)
            activeHazardBanner = msg
            val key = "${String.format(Locale.US, "%.4f", z.lat)},${String.format(Locale.US, "%.4f", z.lng)}"
            if (warnedHazards.add(key)) {
                speak(msg, ManeuverType.STRAIGHT, true)
            }
        } else {
            activeHazardBanner = null
        }
    }

    // تسجيل مسار الرحلة عند التفعيل
    LaunchedEffect(userLat, userLng, isRecordingTrip, hasRealLocation) {
        if (isRecordingTrip && hasRealLocation) {
            tripRecorder.record(userLat, userLng)
            recordedPointCount = tripRecorder.size
        }
    }

    // تذكّر آخر وضع موثوق للـ Dead Reckoning
    LaunchedEffect(trackerState, hasRealLocation) {
        val ts = trackerState
        if (hasRealLocation && ts != null) {
            lastAlong = ts.alongMeters
            lastSpeedMps = currentSpeedKmh / 3.6
        }
    }

    // تقدير محدود عند ضياع الإشارة (Dead Reckoning ≤ 10 ثوانٍ)
    LaunchedEffect(hasRealLocation, tracker) {
        drActive = false
        if (hasRealLocation) return@LaunchedEffect
        val t = tracker ?: return@LaunchedEffect
        val v = lastSpeedMps.coerceIn(0.0, 25.0)
        if (v < NavConfig.DEAD_RECKONING_MIN_SPEED_MPS || routeResult == null || routeResult?.error != null) return@LaunchedEffect
        val startAlong = lastAlong
        val begin = SystemClock.elapsedRealtime()
        drActive = true
        while (true) {
            delay(1000L)
            val dt = (SystemClock.elapsedRealtime() - begin) / 1000.0
            if (dt > NavConfig.DEAD_RECKONING_MAX_SECONDS) break
            val alongM = (startAlong + v * dt).coerceAtMost(t.totalMeters)
            trackerState = TrackerResult(
                alongMeters = alongM,
                remainingMeters = (t.totalMeters - alongM).coerceAtLeast(0.0),
                offRouteMeters = 0.0,
                segmentIndex = trackerState?.segmentIndex ?: 0,
                progress = (alongM / t.totalMeters).toFloat().coerceIn(0f, 1f)
            )
        }
        drActive = false
    }

    // ───────── حساب المسار والبدائل (من الموقع الحالي عبر المحطات المتبقية) ─────────
    val hasUsableLocation = hasRealLocation || (latestLat != 0.0 && latestLng != 0.0 && !latestLat.isNaN() && !latestLng.isNaN())
    val needsFirstRoute = hasUsableLocation && routeResult == null
    LaunchedEffect(routeVersion, waypoints.size, isTilesDownloaded, needsFirstRoute, isDrivingMode) {
        if (initialSavedRoute != null && routeVersion == 0 && waypoints.size == initialWaypointCount && routeResult != null) {
            isLoadingRoute = false
            return@LaunchedEffect
        }
        val remaining = waypoints.drop(currentWaypointIndex)
        if (remaining.isEmpty()) return@LaunchedEffect
        if (!hasUsableLocation) {
            isLoadingRoute = false
            return@LaunchedEffect
        }
        if (routeResult == null) isLoadingRoute = true
        try {
            val origin = NavWaypoint(name = trText("موقعي الحالي", "My Current Location", isEn), latitude = latestLat, longitude = latestLng, type = WaypointType.START)
            val alts = RealValhallaNavigator.calculateRouteAlternatives(context, origin, remaining, driving = isDrivingMode)
            val chosen = alts.firstOrNull()?.route ?: RealValhallaNavigator.calculateRoute(context, origin, remaining, driving = isDrivingMode)
            routeAlternatives = if (alts.isNotEmpty()) alts else listOf(NavRouteAlternative(trText("⚡ المسار", "⚡ Route", isEn), chosen, isFastest = true))
            selectedAltIndex = 0
            routeResult = chosen
            routeFailures = 0
            routeForIndex = currentWaypointIndex
            tracker = RouteTracker(chosen.coordinates)
            trackerState = null
            offRoute.reset()
            announced.clear()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(NAV_TAG, "Route calculation failed: ${t.message}", t)
            routeFailures += 1
            if (routeFailures <= 3) {
                scope.launch {
                    delay(5_000L * routeFailures)
                    routeVersion += 1
                }
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar(trText("تعذر حساب المسار. تحقق من الاتصال أو حمّل الخرائط الأوفلاين", "Could not calculate route. Check connection or download offline maps", isEn))
                }
            }
        } finally {
            isLoadingRoute = false
        }
    }

    val result = routeResult
    val isApproximate = result == null || result.error != null
    val target = waypoints.getOrNull(currentWaypointIndex)

    LaunchedEffect(isApproximate, hasUsableLocation) {
        if (!isApproximate || !hasUsableLocation) return@LaunchedEffect
        repeat(6) {
            delay(15_000L)
            routeVersion += 1
        }
    }

    // ───────── الوصول إلى محطة ─────────
    val handleArrival: () -> Unit = {
        val now = System.currentTimeMillis()
        lastArrivalAt = now
        tracker = null
        trackerState = null
        val arrived = waypoints.getOrNull(currentWaypointIndex)
        val next = waypoints.getOrNull(currentWaypointIndex + 1)
        if (arrived != null) {
            val arrivedIndex = currentWaypointIndex
            if (next == null) {
                speak("لقد وصلت إلى ${arrived.name}. اكتملت الرحلة", ManeuverType.DESTINATION, false)
                navigationFinished = true
            } else {
                val legMeters = routeResult?.legs?.getOrNull(1)?.distanceMeters
                    ?: HaversinePrecisionNavigator.calculateDistance(arrived.latitude, arrived.longitude, next.latitude, next.longitude)
                val km = String.format(Locale.US, "%.1f", legMeters / 1000.0)
                speak("لقد وصلت إلى ${arrived.name}. الوجهة التالية هي ${next.name}، وتبعد $km كم", ManeuverType.DESTINATION, false)
                currentWaypointIndex += 1
                routeVersion += 1
            }
            onArrivedAtWaypoint?.invoke(arrivedIndex)
        }
    }

    // ───────── تتبع الموقع الحقيقي ─────────
    LaunchedEffect(userLat, userLng, tracker, isSimulating) {
        if (isSimulating) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (!hasUsableLocation) return@LaunchedEffect
        currentSpeedKmh = speedEstimator.update(userLat, userLng, now)
        navBearing = bearingTracker.update(userLat, userLng, speedMps = currentSpeedKmh / 3.6f)
        val t = tracker
        if (t != null) trackerState = t.update(userLat, userLng)
        val tgt = waypoints.getOrNull(currentWaypointIndex) ?: return@LaunchedEffect
        val d = HaversinePrecisionNavigator.calculateDistance(userLat, userLng, tgt.latitude, tgt.longitude)

        val ts = trackerState
        val legEnd = routeResult?.legs?.firstOrNull()?.distanceMeters ?: 0.0
        val isCurrentLegRoute = (routeForIndex == currentWaypointIndex)
        val reachedByRoute = !isApproximate && isCurrentLegRoute && ts != null && legEnd > 0.0 &&
            (legEnd - ts.alongMeters) < 20.0 && ts.offRouteMeters < 40.0

        val canCheckArrival = (now - lastArrivalAt > 4000L)
        if (canCheckArrival && isCurrentLegRoute && arrival.check(currentWaypointIndex, if (reachedByRoute) 0.0 else d)) {
            handleArrival()
        } else if (!isApproximate && isCurrentLegRoute && ts != null && !isLoadingRoute &&
            offRoute.update(ts.offRouteMeters, now) && now - lastRerouteAt > 10_000L
        ) {
            lastRerouteAt = now
            offRoute.reset()
            speak(if (dialectVoice) YemeniPhrases.rerouting() else "جارٍ إعادة حساب المسار", ManeuverType.STRAIGHT, true)
            routeVersion += 1
        }
    }

    // ───────── محاكاة وتجربة المسار قبل الانطلاق ─────────
    LaunchedEffect(isSimulating, isSimPaused, simSpeedMultiplier, result) {
        if (!isSimulating) return@LaunchedEffect
        val coords = result?.coordinates.orEmpty()
        if (coords.size < 2) {
            isSimulating = false
            return@LaunchedEffect
        }
        val stepStride = maxOf(1, coords.size / 180)
        while (isSimulating) {
            if (isSimPaused) {
                delay(150L)
                continue
            }
            val curIdx = simCoordIndex.coerceIn(0, coords.lastIndex)
            val curPt = coords[curIdx]
            val nextIdx = (curIdx + stepStride).coerceAtMost(coords.lastIndex)
            val nextPt = coords[nextIdx]
            if (nextIdx > curIdx) {
                simBearing = bearingBetweenCoords(curPt.first, curPt.second, nextPt.first, nextPt.second)
            }
            tracker?.let { trackerState = it.update(curPt.first, curPt.second) }
            currentSpeedKmh = 35 * simSpeedMultiplier
            if (curIdx >= coords.lastIndex) {
                isSimulating = false
                isSimPaused = false
                simCoordIndex = 0
                currentSpeedKmh = 0
                snackbarHostState.showSnackbar(trText("✓ اكتملت معاينة المسار", "✓ Route preview finished", isEn))
                break
            }
            simCoordIndex = nextIdx
            delay((440L / simSpeedMultiplier).coerceAtLeast(95L))
        }
    }

    val currentRouteBearing = remember(result, trackerState?.segmentIndex) {
        val pts = result?.coordinates.orEmpty()
        if (pts.size < 2) null
        else {
            val startIdx = (trackerState?.segmentIndex ?: 0).coerceIn(0, pts.lastIndex - 1)
            val start = pts[startIdx]
            val ahead = pts.drop(startIdx + 1).firstOrNull { pt ->
                HaversinePrecisionNavigator.calculateDistance(start.first, start.second, pt.first, pt.second) >= 10.0
            } ?: pts[startIdx + 1]
            bearingBetweenCoords(start.first, start.second, ahead.first, ahead.second)
        }
    }

    val simPoint = if (isSimulating) result?.coordinates?.getOrNull(simCoordIndex) else null
    val activeLat = simPoint?.first ?: userLat
    val activeLng = simPoint?.second ?: userLng
    val activeBearing = when {
        simPoint != null -> simBearing
        currentSpeedKmh >= 3 && bearingTracker.hasBearing -> navBearing
        currentRouteBearing != null -> currentRouteBearing
        bearingTracker.hasBearing -> navBearing
        target != null && hasUsableLocation ->
            bearingBetweenCoords(activeLat, activeLng, target.latitude, target.longitude)
        else -> 0f
    }
    val activeHasRealLoc = hasRealLocation || simPoint != null

    LaunchedEffect(navigationFinished) {
        if (navigationFinished) {
            delay(5_000L)
            onFinishNavigation()
        }
    }

    // ───────── مشتقات العرض ─────────
    val steps = remember(result) { result?.getAllSteps() ?: emptyList() }
    val routeStreets = remember(result) { RouteStreetsHelper.extractRouteStreets(result, context) }
    val routeStreetsJson = remember(routeStreets) { RouteStreetsHelper.routeStreetsToJson(routeStreets) }
    val stepStarts = remember(steps) {
        DoubleArray(steps.size).also { arr -> var acc = 0.0; steps.forEachIndexed { i, s -> arr[i] = acc; acc += s.distanceMeters } }
    }
    val along = trackerState?.alongMeters ?: 0.0
    val totalMeters = tracker?.totalMeters ?: result?.totalDistanceMeters ?: 0.0
    val remainingMeters = trackerState?.remainingMeters ?: totalMeters
    val progress = trackerState?.progress ?: 0f
    val totalDurationSec = result?.totalDurationSeconds ?: 0.0
    val baseSeconds = if (totalMeters > 1.0) totalDurationSec * (remainingMeters / totalMeters) else 0.0
    val expectedKmh = if (totalDurationSec > 0) totalMeters / totalDurationSec * 3.6 else 0.0
    val speedFactor = if (!isApproximate && currentSpeedKmh >= 15 && expectedKmh > 0) (expectedKmh / currentSpeedKmh).coerceIn(0.7, 1.5) else 1.0
    val remainingSeconds = (baseSeconds * speedFactor) / vehicleProfile.speedFactor
    val currentStepIndex = run {
        var idx = 0
        for (i in steps.indices) {
            if (stepStarts[i] <= along + 1.0) idx = i else break
        }
        idx
    }
    val upcoming = steps.getOrNull(currentStepIndex + 1)
    val distToManeuver = if (upcoming != null) max(0.0, stepStarts[currentStepIndex + 1] - along) else remainingMeters
    val distToTarget = if (target != null)
        HaversinePrecisionNavigator.calculateDistance(userLat, userLng, target.latitude, target.longitude) else 0.0

    // ───────── النطق حسب المسافة والسرعة ─────────
    LaunchedEffect(currentStepIndex, along, routeVersion, drActive) {
        if (isApproximate || upcoming == null || !(hasRealLocation || drActive)) return@LaunchedEffect
        val v = max(currentSpeedKmh / 3.6, 5.0)
        val far = max(250.0, v * 20)
        val mid = max(100.0, v * 8)
        val near = 30.0
        val level = when {
            distToManeuver <= near -> "N"
            distToManeuver <= mid -> "M"
            distToManeuver <= far -> "F"
            else -> return@LaunchedEffect
        }
        val key = "$routeVersion:${currentStepIndex + 1}:$level"
        if (announced.add(key)) {
            val isDest = upcoming.maneuverType == ManeuverType.DESTINATION
            if (!(isDest && level == "N")) {
                val text = if (dialectVoice) {
                    if (level == "N") YemeniPhrases.maneuver(upcoming.maneuverType, upcoming.streetName)
                    else YemeniPhrases.upcoming(upcoming.maneuverType, upcoming.streetName, distToManeuver)
                } else if (level == "N") upcoming.instruction
                else ArabicInstructionFormatter.upcomingText(upcoming.instruction, upcoming.maneuverType, distToManeuver)
                speak(text, upcoming.maneuverType, false)
            }
        }
    }

    var tripStartAnnounced by remember { mutableStateOf(false) }
    LaunchedEffect(result?.coordinates?.size, voiceState.isInitializing) {
        val r = result ?: return@LaunchedEffect
        if (!tripStartAnnounced && !voiceState.isInitializing && r.coordinates.size >= 2) {
            tripStartAnnounced = true
            val intro = if (dialectVoice) YemeniPhrases.startTrip(target?.name) else "بدأت الملاحة نحو ${target?.name ?: "الوجهة"}"
            speak(intro, ManeuverType.STRAIGHT, false)
        }
    }

    val engineLabel = when {
        result == null -> trText("جارٍ حساب المسار...", "Calculating route...", isEn)
        isApproximate -> trText("تقريبي - مسافة مباشرة", "Approximate - direct line", isEn)
        result.isOffline -> trText("🗺️ وضع غير متصل · ${result.engineSource}", "🗺️ Offline · ${result.engineSource}", isEn)
        else -> trText("🛰️ وضع متصل · ${result.engineSource}", "🛰️ Online · ${result.engineSource}", isEn)
    }
    val nativeError = if (isTilesDownloaded && result != null && !result.isOffline) NativeValhallaStatus.lastError else null
    val instructionText = when {
        drActive -> if (isEn) "Weak GPS signal — estimating position" else if (dialectVoice) YemeniPhrases.weakGps() else "إشارة GPS ضعيفة — تقدير مؤقت للموقع"
        !hasRealLocation -> if (result != null) trText("إشارة GPS ضعيفة — سنواصل التوجيه عند عودتها", "Weak GPS — guidance resumes when signal returns", isEn) else trText("لم يتم تحديد موقعك بعد — فعّل GPS", "Location not set yet — enable GPS", isEn)
        result == null -> trText("جارٍ حساب المسار...", "Calculating route...", isEn)
        isApproximate -> trText(
            "تقريبي: ${MapDistanceCalculator.formatDistance(distToTarget)} مباشرة إلى ${target?.name ?: ""} (بدون تعليمات منعطفات)",
            "Approx: ${MapDistanceCalculator.formatDistance(distToTarget)} direct to ${target?.name ?: ""} (no turn-by-turn)",
            isEn
        )
        upcoming != null -> if (isEn) {
            "In ${MapDistanceCalculator.formatDistance(distToManeuver)}: ${upcoming.streetName.ifBlank { upcoming.instruction }}"
        } else if (dialectVoice) {
            YemeniPhrases.upcoming(upcoming.maneuverType, upcoming.streetName, distToManeuver)
        } else {
            ArabicInstructionFormatter.upcomingText(upcoming.instruction, upcoming.maneuverType, distToManeuver)
        }
        else -> trText("واصل حتى الوصول إلى ${target?.name ?: "الوجهة"}", "Continue to ${target?.name ?: "destination"}", isEn)
    }
    val etaClock = remember(remainingSeconds) {
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(System.currentTimeMillis() + (remainingSeconds * 1000).toLong()))
    }

    val smartZoom: Int? = when {
        isApproximate || upcoming == null || !activeHasRealLoc -> null
        distToManeuver < NavConfig.SMART_ZOOM_NEAR_METERS -> NavConfig.SMART_ZOOM_NEAR_LEVEL
        else -> NavConfig.SMART_ZOOM_CRUISE_LEVEL
    }

    val saveCurrentRouteOffline: () -> Unit = {
        val currentRes = result
        if (currentRes != null && currentRes.coordinates.size >= 2 && !isSavingOffline) {
            isSavingOffline = true
            scope.launch {
                val routeTitle = target?.name?.ifBlank { trText("مسار محفوظ", "Saved Route", isEn) } ?: trText("مسار محفوظ", "Saved Route", isEn)
                val saved = OfflineSavedRouteStore.save(
                    context = context,
                    title = routeTitle,
                    routeResult = currentRes,
                    hasOfflineTiles = isTilesDownloaded
                )
                val cachedTiles = runCatching {
                    OfflineTileInterceptor.prefetchCorridorTiles(
                        context = context,
                        coords = currentRes.coordinates,
                        baseMode = mapMode.name
                    )
                }.getOrDefault(0)
                isSavingOffline = false
                if (saved != null) {
                    snackbarHostState.showSnackbar(trText("✓ تم حفظ «${saved.title}» وتجهيز $cachedTiles بلاطة للعمل أوفلاين", "✓ Saved \"${saved.title}\" with $cachedTiles tiles cached offline", isEn))
                } else {
                    snackbarHostState.showSnackbar(trText("تعذر حفظ المسار", "Could not save route", isEn))
                }
            }
        }
    }

    val navBgColor = when (mapMode) {
        MapMode.NAV_TACTICAL -> Color(0xFFF1F3F4)
        MapMode.SATELLITE, MapMode.SATELLITE_CLARITY -> Color(0xFF0F1A2A)
        else -> Color(0xFFECE9E1)
    }
    Box(modifier = modifier.fillMaxSize().background(navBgColor)) {

        val knownPlaceHits = remember(nearbyProviders, nearbyStores) {
            buildList {
                nearbyProviders.filter { isValidCoordinate(it.latitude, it.longitude) }.forEach {
                    add(PlaceHit(it.id, it.name, it.area, it.profession, it.latitude, it.longitude, "provider", null))
                }
                nearbyStores.filter { isValidCoordinate(it.latitude, it.longitude) }.forEach {
                    add(PlaceHit(it.id, it.name, it.localNeighborhood, it.categoryId, it.latitude, it.longitude, "store", null))
                }
            }
        }

        val handleRouteTap: (Double, Double) -> Unit = { tapLat, tapLng ->
            val routeCoords = result?.coordinates.orEmpty()
            val routeStepsList = steps
            scope.launch {
                val resolved = ReverseGeocoder.resolve(
                    context = context,
                    lat = tapLat,
                    lng = tapLng,
                    routeSteps = routeStepsList,
                    routeCoords = routeCoords,
                    knownHits = knownPlaceHits
                )
                val catText = listOfNotNull(resolved.category, resolved.subtitle)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                    .ifBlank { null }
                tapPointInfo = PointInfoBuilder.build(
                    lat = tapLat,
                    lng = tapLng,
                    name = resolved.title,
                    category = catText,
                    route = routeCoords,
                    userLat = if (activeHasRealLoc) activeLat else null,
                    userLng = if (activeHasRealLoc) activeLng else null,
                    steps = routeStepsList
                )
            }
        }

        val handleRouteLongPress: (Double, Double) -> Unit = { lpLat, lpLng ->
            val routeCoords = result?.coordinates.orEmpty()
            val routeStepsList = steps
            scope.launch {
                val resolved = ReverseGeocoder.resolve(
                    context = context,
                    lat = lpLat,
                    lng = lpLng,
                    routeSteps = routeStepsList,
                    routeCoords = routeCoords,
                    knownHits = knownPlaceHits
                )
                tapPointInfo = null
                pendingStop = NavWaypoint(
                    name = resolved.title,
                    latitude = lpLat,
                    longitude = lpLng
                )
            }
        }

        var remoteNavPois by remember { mutableStateOf<List<LandmarkCandidate>>(emptyList()) }
        var localCachedNavPois by remember { mutableStateOf<List<Pair<RealValhallaNavigator.SearchAddressResult, Double>>>(emptyList()) }
        var customNavPois by remember { mutableStateOf<List<LandmarkCandidate>>(emptyList()) }
        val poiAnchorKey = remember(activeLat, activeLng) {
            if (isValidCoordinate(activeLat, activeLng)) {
                String.format(Locale.US, "%.2f_%.2f", activeLat, activeLng)
            } else ""
        }
        LaunchedEffect(poiAnchorKey) {
            if (poiAnchorKey.isBlank()) return@LaunchedEffect
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                localCachedNavPois = runCatching {
                    OfflineYemenGazetteer.nearbyCachedResults(context, activeLat, activeLng, radiusM = 3_500.0, limit = 30)
                }.getOrDefault(emptyList())
                customNavPois = runCatching {
                    CustomLandmarkStore.nearby(context, activeLat, activeLng, maxDistanceM = 3_500.0)
                }.getOrDefault(emptyList())
                val fetched = runCatching {
                    LandmarkFinder.fetchViewportPois(activeLat, activeLng, radiusM = 2_500)
                }.getOrDefault(emptyList())
                if (fetched.isNotEmpty()) {
                    remoteNavPois = fetched
                }
            }
        }

        val navPoisJson = remember(
            nearbyProviders,
            nearbyStores,
            remoteNavPois,
            localCachedNavPois,
            customNavPois,
            routeStreets,
            activeLat,
            activeLng
        ) {
            data class NavPoiEntry(
                val dist: Double,
                val name: String,
                val emoji: String,
                val color: String,
                val kind: String,
                val lat: Double,
                val lng: Double
            )
            fun kindStyle(kind: String, fallback: String): Triple<String, String, String> = when (kind) {
                "جامع", "مسجد" -> Triple("🕌", "#10B981", "mosque")
                "مستشفى", "عيادة" -> Triple("🏥", "#EF4444", "hospital")
                "صيدلية" -> Triple("💊", "#DC2626", "hospital")
                "مدرسة", "جامعة", "معهد", "كلية" -> Triple("🏫", "#3B82F6", "school")
                "جولة" -> Triple("🔄", "#F59E0B", "roundabout")
                "شارع" -> Triple("🛣️", "#38BDF8", "street")
                "محطة وقود" -> Triple("⛽", "#EAB308", "fuel")
                "صرافة", "بنك" -> Triple("🏦", "#6366F1", "landmark")
                "مكتب بريد" -> Triple("📮", "#F97316", "post")
                "قسم شرطة" -> Triple("🚓", "#2563EB", "police")
                "حديقة" -> Triple("🌳", "#10B981", "park")
                "فندق" -> Triple("🏨", "#8B5CF6", "landmark")
                "مطعم", "كافيه", "بوفيه" -> Triple("🍽️", "#F97316", "store")
                "سوق", "مول" -> Triple("🛒", "#0EA5E9", "store")
                else -> Triple(fallback, "#0EA5E9", "landmark")
            }

            val seen = HashSet<String>()
            val items = mutableListOf<NavPoiEntry>()
            val hasArabicRegex = Regex("[\\u0600-\\u06FF]")
            fun addEntry(name: String, emoji: String, color: String, kind: String, lat: Double, lng: Double, requireArabic: Boolean = false) {
                val trimmed = name.trim()
                if (trimmed.length < 2) return
                if (requireArabic && !hasArabicRegex.containsMatchIn(trimmed)) return
                val key = ArabicNormalizer.normalize(trimmed)
                if (key.isBlank() || !seen.add(key)) return
                val dist = MapDistanceCalculator.calculateDistanceMeters(activeLat, activeLng, lat, lng)
                items.add(NavPoiEntry(dist, trimmed, emoji, color, kind, lat, lng))
            }

            customNavPois.forEach { c ->
                val (emoji, color, kindKey) = kindStyle(c.kind, "📍")
                addEntry(c.name, emoji, color, kindKey, c.lat, c.lng, requireArabic = false)
            }
            nearbyProviders.filter { isValidCoordinate(it.latitude, it.longitude) }.forEach { p ->
                addEntry(p.name, "🔧", "#0EA5E9", "provider", p.latitude, p.longitude)
            }
            nearbyStores.filter { isValidCoordinate(it.latitude, it.longitude) }.forEach { s ->
                val (emoji, color) = when {
                    s.sectionId.contains("medical", true) || s.name.contains("مستشفى") || s.name.contains("عيادة") -> "🏥" to "#EF4444"
                    s.sectionId.contains("restaurant", true) || s.name.contains("مطعم") -> "🍽️" to "#F97316"
                    else -> "🏪" to "#0EA5E9"
                }
                addEntry(s.name, emoji, color, "store", s.latitude, s.longitude)
            }
            routeStreets.take(16).forEach { st ->
                addEntry(st.name, st.icon.ifBlank { "🛣️" }, "#38BDF8", "street", st.lat, st.lng, requireArabic = false)
            }
            remoteNavPois.forEach { poi ->
                val (emoji, color, kindKey) = kindStyle(poi.kind, "📍")
                addEntry(poi.name, emoji, color, kindKey, poi.lat, poi.lng, requireArabic = false)
            }
            localCachedNavPois.forEach { (res, _) ->
                val label = res.shortName.ifBlank { res.displayName.substringBefore(" (").trim() }
                val rawKind = res.displayName.substringAfter("(", "").substringBefore(")")
                val (emoji, color, kindKey) = kindStyle(rawKind, res.icon.ifBlank { "📍" })
                addEntry(label, emoji, color, kindKey, res.latitude, res.longitude, requireArabic = false)
            }

            val navPoiLimit = if (com.example.ui.screens.map.utils.MapFlags.poiAsSymbolLayer) 80 else 45
            val arr = org.json.JSONArray()
            items.sortedBy { it.dist }.take(navPoiLimit).forEach { item ->
                arr.put(
                    org.json.JSONObject()
                        .put("name", item.name)
                        .put("emoji", item.emoji)
                        .put("icon", item.emoji)
                        .put("color", item.color)
                        .put("kind", item.kind)
                        .put("lat", item.lat)
                        .put("lng", item.lng)
                )
            }
            arr.toString()
        }

        val altCoordsList = remember(routeAlternatives, selectedAltIndex) {
            routeAlternatives.mapIndexedNotNull { idx, alt ->
                if (idx == selectedAltIndex) null else alt.route.coordinates
            }
        }

        // ───────── الخريطة (MapLibre 3D مع رجوع/تبديل سلس لـ MapLibre 2D) ─────────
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
                traveledSplitIndex = trackerState?.segmentIndex ?: 0,
                waypoints = waypoints,
                tapPin = null,
                recenterTick = navRecenterTick,
                fitRouteBoundsTick = fitRouteBoundsTick,
                zoomInTick = navZoomInTick,
                zoomOutTick = navZoomOutTick,
                focusRoutePoint = focusRoutePoint,
                focusRouteTick = focusRouteTick,
                onUserPanned = { followUser = false },
                onMapTap = handleRouteTap,
                onMapLongPressed = handleRouteLongPress,
                onUnavailable = { use3DNav = false },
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
                    if (isValidCoordinate(p.latitude, p.longitude)) pendingStop = NavWaypoint(name = p.name, latitude = p.latitude, longitude = p.longitude)
                },
                onStoreSelected = { s ->
                    if (isValidCoordinate(s.latitude, s.longitude)) pendingStop = NavWaypoint(name = s.name, latitude = s.latitude, longitude = s.longitude)
                },
                onPropertySelected = {},
                onDeselect = {},
                onMapTap = handleRouteTap,
                onMapLongPressed = handleRouteLongPress,
                hybridLabels = (mapMode == MapMode.SATELLITE_CLARITY),
                osmPoisJson = navPoisJson,
                routeCoordinates = result?.coordinates ?: emptyList(),
                altRouteCoordinatesList = altCoordsList,
                routeKey = "${routeVersion}_$selectedAltIndex",
                waypointMarkers = waypoints.mapIndexed { i, w -> Triple("${i + 1}. ${w.name}", w.latitude, w.longitude) },
                followUser = followUser,
                onUserPanned = { followUser = false },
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

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val activeManeuver = if (isApproximate) ManeuverType.STRAIGHT else (upcoming?.maneuverType ?: ManeuverType.STRAIGHT)
            val activeStatus = when {
                !hasRealLocation && !drActive -> trText("إشارة GPS ضعيفة — نتابع التوجيه", "Weak GPS — continuing guidance", isEn)
                isApproximate -> trText("مسار تقريبي (خط مستقيم)", "Approximate route (direct line)", isEn)
                nativeError != null -> trText("تعذر تحميل خرائط الأوفلاين", "Could not load offline maps", isEn)
                else -> null
            }
            if (simpleMode) {
                SimpleNavTopCard(
                    maneuver = activeManeuver,
                    distanceMeters = distToManeuver,
                    instruction = instructionText,
                    statusText = activeStatus,
                    onExpandSteps = { showStreetsSheet = true },
                    isCollapsed = isTopCardCollapsed,
                    onToggleCollapse = { isTopCardCollapsed = !isTopCardCollapsed }
                )
            } else {
                NavTopCard(
                    maneuver = activeManeuver,
                    distanceMeters = distToManeuver,
                    instruction = instructionText,
                    thenText = steps.getOrNull(currentStepIndex + 2)?.instruction,
                    statusText = activeStatus,
                    speedKmh = currentSpeedKmh,
                    onExpand = { showStreetsSheet = true },
                    isCollapsed = isTopCardCollapsed,
                    onToggleCollapse = { isTopCardCollapsed = !isTopCardCollapsed }
                )
            }
            if (isSimulating) {
                NavigationSimulationBanner(
                    isPaused = isSimPaused,
                    speedMultiplier = simSpeedMultiplier,
                    progressPercent = (progress * 100f).toInt().coerceIn(0, 100),
                    onTogglePause = { isSimPaused = !isSimPaused },
                    onCycleSpeed = {
                        simSpeedMultiplier = when (simSpeedMultiplier) {
                            1 -> 2
                            2 -> 4
                            else -> 1
                        }
                    },
                    onStop = {
                        isSimulating = false
                        isSimPaused = false
                        simCoordIndex = 0
                        currentSpeedKmh = 0
                    }
                )
            }
        }

        NavZoomAndRecenterCluster(
            followUser = followUser,
            onZoomIn = { navZoomInTick++ },
            onZoomOut = { navZoomOutTick++ },
            onRecenter = {
                followUser = true
                navRecenterTick++
            },
            canUse3D = canUse3D,
            use3DNav = use3DNav,
            onToggle3D = {
                val next = !use3DNav
                use3DNav = next
                navPrefs.edit().putBoolean("use_3d_nav", next).apply()
            },
            isSatellite = (mapMode == MapMode.SATELLITE || mapMode == MapMode.SATELLITE_CLARITY),
            onToggleSatellite = {
                val isSat = (mapMode == MapMode.SATELLITE || mapMode == MapMode.SATELLITE_CLARITY)
                mapMode = if (isSat) MapMode.NAV_TACTICAL else MapMode.SATELLITE
            },
            isLightTheme = (mapMode == MapMode.NAV_TACTICAL),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp, bottom = 52.dp)
        )

        SnackbarHost(
            snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 124.dp)
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tapPointInfo?.let { info ->
                NavigationTapPointCard(
                    info = info,
                    onDismiss = { tapPointInfo = null }
                )
            }
            NavigationPreTripBar(
                hasRoute = (result?.coordinates?.size ?: 0) >= 2,
                alternatives = routeAlternatives,
                selectedAltIndex = selectedAltIndex,
                onSelectAlternative = { idx ->
                    val chosen = routeAlternatives.getOrNull(idx)?.route ?: return@NavigationPreTripBar
                    selectedAltIndex = idx
                    routeResult = chosen
                    tracker = RouteTracker(chosen.coordinates)
                    trackerState = null
                    simCoordIndex = 0
                    announced.clear()
                },
                onOverviewClick = {
                    followUser = false
                    fitRouteBoundsTick++
                },
                isSimulating = isSimulating,
                onToggleSimulation = {
                    if (isSimulating) {
                        isSimulating = false
                        isSimPaused = false
                        simCoordIndex = 0
                        currentSpeedKmh = 0
                    } else if ((result?.coordinates?.size ?: 0) >= 2) {
                        simCoordIndex = 0
                        isSimPaused = false
                        followUser = true
                        isSimulating = true
                    }
                },
                isSavingOffline = isSavingOffline,
                onSaveOffline = saveCurrentRouteOffline
            )

            if (simpleMode) {
                SimpleNavBottomBar(
                    durationSeconds = remainingSeconds,
                    remainingMeters = remainingMeters,
                    speedKmh = currentSpeedKmh,
                    voiceEnabled = voiceEnabled,
                    onToggleVoice = { voiceEnabled = !voiceEnabled },
                    onEnd = { showExitConfirm = true },
                    onMore = { showNavMenu = true },
                    isCollapsed = isBottomCardCollapsed,
                    onToggleCollapse = { isBottomCardCollapsed = !isBottomCardCollapsed }
                )
            } else {
                NavBottomPanel(
                    arrivalClock = etaClock,
                    durationText = MapDistanceCalculator.formatDuration(remainingSeconds),
                    distanceText = MapDistanceCalculator.formatDistance(remainingMeters),
                    destinationName = target?.name ?: tr("الوجهة", "Destination"),
                    progress = progress,
                    isApproximate = isApproximate,
                    onEnd = { showExitConfirm = true },
                    onMore = { showNavMenu = true },
                    isCollapsed = isBottomCardCollapsed,
                    onToggleCollapse = { isBottomCardCollapsed = !isBottomCardCollapsed }
                )
            }
        }

        if (showNavMenu) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 120.dp)
            ) {
                DropdownMenu(
                    expanded = showNavMenu,
                    onDismissRequest = { showNavMenu = false },
                    containerColor = MapUi.SurfaceSolid,
                    modifier = Modifier.border(1.dp, MapUi.Border, RoundedCornerShape(MapUi.RadiusS))
                ) {
                    DropdownMenuItem(
                        text = { Text(if (simpleMode) tr("الوضع المتقدم", "Advanced Mode") else tr("الوضع المبسّط", "Simple Mode"), color = MapUi.TextPrimary) },
                        leadingIcon = { Icon(Icons.Default.DirectionsCar, null, tint = MapUi.Accent) },
                        onClick = {
                            showNavMenu = false
                            simpleMode = !simpleMode
                            navPrefs.edit().putBoolean("simple_mode", simpleMode).apply()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (voiceEnabled) tr("كتم الصوت", "Mute Voice") else tr("تشغيل الصوت", "Unmute Voice"), color = MapUi.TextPrimary) },
                        leadingIcon = { Icon(if (voiceEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff, null, tint = MapUi.RoyalTop) },
                        onClick = { showNavMenu = false; voiceEnabled = !voiceEnabled }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("وضع HUD للزجاج", "HUD Mirror Mode"), color = MapUi.TextPrimary) },
                        leadingIcon = { Icon(Icons.Default.Speed, null, tint = MapUi.Ok) },
                        onClick = { showNavMenu = false; showHud = true }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isRecordingTrip) tr("إيقاف وتصدير الرحلة ($recordedPointCount)", "Stop & Export Trip ($recordedPointCount)") else tr("تسجيل الرحلة (GPX)", "Record Trip (GPX)"), color = MapUi.TextPrimary) },
                        leadingIcon = { Icon(Icons.Default.FiberManualRecord, null, tint = MapUi.Danger) },
                        onClick = {
                            showNavMenu = false
                            if (isRecordingTrip) {
                                isRecordingTrip = false
                                val snap = tripRecorder.snapshot()
                                if (snap.size >= 2 || (result?.coordinates?.size ?: 0) >= 2) {
                                    shareNavigationGpx(
                                        context = context,
                                        scope = scope,
                                        snackbarHostState = snackbarHostState,
                                        title = target?.name?.ifBlank { trText("رحلة", "Trip", isEn) } ?: trText("رحلة", "Trip", isEn),
                                        recordedPoints = snap,
                                        routeCoordinates = result?.coordinates.orEmpty()
                                    )
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar(trText("تم إيقاف التسجيل — لا توجد نقاط كافية لتصدير GPX", "Recording stopped — not enough points for GPX export", isEn))
                                    }
                                }
                            } else {
                                tripRecorder.clear()
                                recordedPointCount = 0
                                isRecordingTrip = true
                                if (hasRealLocation) {
                                    tripRecorder.record(userLat, userLng)
                                    recordedPointCount = tripRecorder.size
                                }
                                scope.launch {
                                    snackbarHostState.showSnackbar(trText("⏺️ بدأ تسجيل مسار الرحلة (GPX)", "⏺️ Trip recording started (GPX)", isEn))
                                }
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("تصدير تقرير PDF", "Export PDF Report"), color = MapUi.TextPrimary) },
                        leadingIcon = { Icon(Icons.Default.PictureAsPdf, null, tint = MapUi.Warn) },
                        onClick = {
                            showNavMenu = false
                            shareNavigationPdf(
                                context = context,
                                scope = scope,
                                snackbarHostState = snackbarHostState,
                                targetName = target?.name ?: trText("الوجهة", "Destination", isEn),
                                coords = result?.coordinates.orEmpty(),
                                waypoints = waypoints.toList(),
                                steps = steps,
                                totalDistanceMeters = totalMeters,
                                totalDurationSeconds = result?.totalDurationSeconds ?: 0.0
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("عرض المسار كاملاً", "Show Full Route"), color = MapUi.TextPrimary) },
                        leadingIcon = { Icon(Icons.Default.ZoomOutMap, null, tint = MapUi.Accent) },
                        onClick = { showNavMenu = false; followUser = false; fitRouteBoundsTick++ }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("حفظ المسار للعمل أوفلاين", "Save Route Offline"), color = MapUi.TextPrimary) },
                        leadingIcon = { Icon(Icons.Default.CloudDownload, null, tint = MapUi.Ok) },
                        onClick = { showNavMenu = false; saveCurrentRouteOffline() }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("إضافة محطة وسيطة", "Add Waypoint Stop"), color = MapUi.TextPrimary) },
                        leadingIcon = { Icon(Icons.Default.AddLocationAlt, null, tint = MapUi.Accent) },
                        onClick = { showNavMenu = false; showAddStopDialog = true }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("طبقات الخريطة", "Map Layers"), color = MapUi.TextPrimary) },
                        leadingIcon = { Icon(Icons.Default.Layers, null, tint = MapUi.Ok) },
                        onClick = { showNavMenu = false; showNavLayersSheet = true }
                    )
                }
            }
        }

        if (showHud) {
            BackHandler(enabled = true) { showHud = false }
            HudMirrorOverlay(
                speedKmh = currentSpeedKmh,
                distToManeuverText = MapDistanceCalculator.formatDistance(distToManeuver),
                instruction = instructionText,
                maneuverType = if (isApproximate) null else upcoming?.maneuverType,
                mirrored = isHudMirrored,
                onToggleMirror = { isHudMirrored = !isHudMirrored },
                onClose = { showHud = false }
            )
        }

        NavigationDialogsHost(
            context = context,
            scope = scope,
            snackbarHostState = snackbarHostState,
            userLat = userLat,
            userLng = userLng,
            nearbyProviders = nearbyProviders,
            nearbyStores = nearbyStores,
            downloadUrl = downloadUrl,
            showExitConfirm = showExitConfirm,
            onDismissExitConfirm = { showExitConfirm = false },
            onConfirmFinishNavigation = onFinishNavigation,
            pendingStop = pendingStop,
            onDismissPendingStop = { pendingStop = null },
            onAddWaypoint = { waypoints.add(it) },
            showAddStopDialog = showAddStopDialog,
            onDismissAddStopDialog = { showAddStopDialog = false },
            showVoiceSetupDialog = showVoiceSetupDialog,
            onDismissVoiceSetupDialog = { showVoiceSetupDialog = false },
            voiceState = voiceState,
            dialectVoice = dialectVoice,
            onToggleDialect = { dialectVoice = it },
            voicePrefs = voicePrefs,
            voiceEngine = voiceEngine,
            showDownloadDialog = showDownloadDialog,
            onDismissDownloadDialog = { showDownloadDialog = false },
            onTilesDownloaded = {
                isTilesDownloaded = true
                routeVersion++
            }
        )

        if (showStreetsSheet) {
            RouteStreetsBottomSheet(
                streets = routeStreets,
                currentStreetIndex = currentStepIndex,
                onSelectStreet = { lat, lng, name ->
                    showStreetsSheet = false
                    followUser = false
                    focusRoutePoint = Pair(lat, lng)
                    focusRouteTick++
                },
                onDismiss = { showStreetsSheet = false }
            )
        }

        if (showNavLayersSheet) {
            PrimaryLayersBottomSheet(
                mapLayer = if (navOfflineOnly && isTilesDownloaded) MapLayer.VALHALLA_OFFLINE else MapLayer.STANDARD,
                onToggleMapLayer = { layer ->
                    if (layer == MapLayer.VALHALLA_OFFLINE) {
                        if (!isTilesDownloaded) {
                            showNavLayersSheet = false
                            showDownloadDialog = true
                        } else {
                            navOfflineOnly = true
                            showNavLayersSheet = false
                        }
                    } else {
                        navOfflineOnly = false
                        showNavLayersSheet = false
                    }
                },
                isValhallaDownloaded = isTilesDownloaded,
                valhallaSizeMb = ValhallaTileDownloader.EXPECTED_INSTALLED_MB,
                onOpenValhallaDownload = {
                    showNavLayersSheet = false
                    showDownloadDialog = true
                },
                currentMapMode = mapMode,
                onSelectMapMode = { mode ->
                    mapMode = mode
                    showNavLayersSheet = false
                },
                is3DAvailable = canUse3D,
                is3DTerrainEnabled = use3DNav && is3DTiltEnabled,
                onToggle3DTerrain = { enabled ->
                    is3DTiltEnabled = enabled
                    if (enabled && canUse3D && !use3DNav) {
                        use3DNav = true
                        navPrefs.edit().putBoolean("use_3d_nav", true).apply()
                    }
                    navPrefs.edit().putBoolean("nav_3d_tilt", enabled).apply()
                },
                includeTacticalMode = true,
                onDismiss = { showNavLayersSheet = false }
            )
        }
    }
}
