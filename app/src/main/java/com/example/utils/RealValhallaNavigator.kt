package com.example.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * حالة محرك Valhalla الأصلي
 */
object NativeValhallaStatus {
    @Volatile var lastError: String? = null
    @Volatile var lastSuccessAt: Long = 0L
}

/**
 * 🧭 RealValhallaNavigator
 * [إصلاح ملاحة نهائي] محرك الملاحة الرئيسي لليمن
 * - ترتيب الأولويات: Valhalla أوفلاين (إن توفرت الحزمة) -> OSRM أونلاين -> Fallback مباشر تقريبي
 * - قفل متزامن خاص بالمحرك الأصلي فقط (nativeMutex) لمنع أي Deadlock
 * - بحث عناوين وشوارع ذكي مع تطبيع الحروف العربية وتتبع أخطاء البحث
 */
object RealValhallaNavigator {

    private val nativeMutex = Mutex()
    private const val TAG = "RealValhallaNavigator"

    private var cachedEngine: com.valhalla.valhalla.Valhalla? = null
    private var cachedConfigPath: String? = null

    /** تُستدعى فقط داخل nativeMutex. */
    private fun engineFor(configPath: String): com.valhalla.valhalla.Valhalla {
        val existing = cachedEngine
        if (existing != null && cachedConfigPath == configPath) return existing
        try { existing?.close() } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("RealValhallaNavigator", ignoredErr) }
        return com.valhalla.valhalla.Valhalla(configPath).also {
            cachedEngine = it
            cachedConfigPath = configPath
        }
    }

    /** يجب استدعاؤها قبل استبدال ملفات الخرائط (من المنزِّل) وعند أي خطأ أصلي. */
    suspend fun releaseEngine() = nativeMutex.withLock {
        try { cachedEngine?.close() } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("RealValhallaNavigator", ignoredErr) }
        cachedEngine = null
        cachedConfigPath = null
    }

    var lastSearchError: String?
        get() = ValhallaPlaceSearchHelper.lastSearchError
        set(value) { ValhallaPlaceSearchHelper.lastSearchError = value }

    fun isReady(context: Context): Boolean {
        return ValhallaTileDownloader.isTilesDownloaded(context)
    }

    suspend fun calculateRoute(
        context: Context,
        startLat: Double,
        startLng: Double,
        destLat: Double,
        destLng: Double,
        destName: String,
        driving: Boolean = true,
        travelMode: NavTravelMode = if (driving) NavTravelMode.CAR else NavTravelMode.WALKING
    ): NavRouteResult {
        val origin = NavWaypoint(name = "موقعي الحالي", latitude = startLat, longitude = startLng, type = WaypointType.START)
        val destination = NavWaypoint(name = destName, latitude = destLat, longitude = destLng, type = WaypointType.BREAK)
        return calculateRoute(context, origin, listOf(destination), travelMode.isDriving, travelMode)
    }

    suspend fun calculateRoute(
        context: Context,
        origin: NavWaypoint,
        waypoints: List<NavWaypoint>,
        driving: Boolean = true,
        travelMode: NavTravelMode = if (driving) NavTravelMode.CAR else NavTravelMode.WALKING
    ): NavRouteResult = withContext(Dispatchers.IO) {
        validateRequest(origin, waypoints)?.let { return@withContext it }
        val effectiveDriving = travelMode.isDriving
        try {
            computeRoute(context, origin, waypoints, effectiveDriving, travelMode)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            com.example.utils.SafeLog.error(TAG, "Route calculation failed: ${t.message}", t)
            val fallbackSpeed = when (travelMode) {
                NavTravelMode.CAR -> 10.0
                NavTravelMode.MOTORCYCLE -> 12.0
                NavTravelMode.WALKING -> 1.4
            }
            calculateDirectFallbackRoute(origin, waypoints, fallbackSpeed)
        }
    }

    private fun isValidCoordinate(lat: Double, lng: Double): Boolean =
        !lat.isNaN() && !lng.isNaN() && lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)

    private fun validateRequest(origin: NavWaypoint, waypoints: List<NavWaypoint>): NavRouteResult? {
        val all = listOf(origin) + waypoints
        val problem = when {
            waypoints.isEmpty() -> "لا توجد وجهة"
            all.any { !isValidCoordinate(it.latitude, it.longitude) } -> "إحداثيات غير صالحة"
            else -> null
        } ?: return null
        return NavRouteResult(
            totalDistanceMeters = 0.0, totalDurationSeconds = 0.0,
            coordinates = emptyList(), legs = emptyList(), waypoints = all,
            isOffline = true, engineSource = "تقريبي - $problem",
            error = NavError.Unknown(problem)
        )
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private suspend fun computeRoute(
        context: Context,
        origin: NavWaypoint,
        waypoints: List<NavWaypoint>,
        driving: Boolean,
        travelMode: NavTravelMode = if (driving) NavTravelMode.CAR else NavTravelMode.WALKING
    ): NavRouteResult {
        // 1) أوفلاين أولاً إذا كانت الحزمة سليمة (القفل هنا فقط لأن المحرك الأصلي لا يُستدعى بالتوازي)
        if (isReady(context)) {
            val nativeResult = nativeMutex.withLock { tryRouteWithNativeValhalla(context, origin, waypoints, driving) }
            if (nativeResult != null && nativeResult.error == null && nativeResult.coordinates.size >= 2) {
                return nativeResult
            }
        }
        // 2) أونلاين (OSRM) مع مهلة 20 ثانية (يدعم السيارة والدراجة النارية والمشي)
        if (isNetworkAvailable(context)) {
            val online = try {
                withTimeoutOrNull(20_000L) { OnlineOsrmNavigator.calculateRoute(origin, waypoints, driving, travelMode = travelMode) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                com.example.utils.SafeLog.error(TAG, "OSRM failed: ${t.message}", t)
                null
            }
            if (online != null && online.error == null && online.coordinates.size >= 2) {
                return online
            }
        }
        // 3) تقريبي - مسافة مباشرة بلا تعليمات منعطفات
        val fallbackSpeed = when (travelMode) {
            NavTravelMode.CAR -> 10.0
            NavTravelMode.MOTORCYCLE -> 12.0
            NavTravelMode.WALKING -> 1.4
        }
        return calculateDirectFallbackRoute(origin, waypoints, fallbackSpeed)
    }

    suspend fun calculateRouteAlternatives(
        context: Context,
        origin: NavWaypoint,
        waypoints: List<NavWaypoint>,
        driving: Boolean = true,
        travelMode: NavTravelMode = if (driving) NavTravelMode.CAR else NavTravelMode.WALKING
    ): List<NavRouteAlternative> = withContext(Dispatchers.IO) {
        validateRequest(origin, waypoints)?.let { invalid ->
            return@withContext listOf(NavRouteAlternative("مسار غير صالح", invalid, isFastest = true))
        }
        val effectiveDriving = travelMode.isDriving
        try {
            if (isReady(context)) {
                val nativeList = nativeMutex.withLock {
                    tryRouteAlternativesWithNativeValhalla(context, origin, waypoints, effectiveDriving)
                }
                if (nativeList.isNotEmpty()) {
                    return@withContext nativeList
                }
            }
            if (isNetworkAvailable(context)) {
                val onlineList = try {
                    withTimeoutOrNull(20_000L) {
                        OnlineOsrmNavigator.calculateRouteAlternatives(origin, waypoints, effectiveDriving, requestAlternatives = true, travelMode = travelMode)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    com.example.utils.SafeLog.error(TAG, "OSRM alternatives failed: ${t.message}", t)
                    null
                }
                if (!onlineList.isNullOrEmpty()) {
                    return@withContext onlineList
                }
            }
            val fallbackSpeed = when (travelMode) {
                NavTravelMode.CAR -> 10.0
                NavTravelMode.MOTORCYCLE -> 12.0
                NavTravelMode.WALKING -> 1.4
            }
            val direct = calculateDirectFallbackRoute(origin, waypoints, fallbackSpeed)
            listOf(NavRouteAlternative("📍 مسار تقريبي", direct, isFastest = true))
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            com.example.utils.SafeLog.error(TAG, "Route alternatives calculation failed: ${t.message}", t)
            val fallbackSpeed = when (travelMode) {
                NavTravelMode.CAR -> 10.0
                NavTravelMode.MOTORCYCLE -> 12.0
                NavTravelMode.WALKING -> 1.4
            }
            val direct = calculateDirectFallbackRoute(origin, waypoints, fallbackSpeed)
            listOf(NavRouteAlternative("📍 مسار تقريبي", direct, isFastest = true))
        }
    }

    private fun tryRouteAlternativesWithNativeValhalla(
        context: Context,
        origin: NavWaypoint,
        waypoints: List<NavWaypoint>,
        driving: Boolean
    ): List<NavRouteAlternative> {
        return try {
            val valhallaDir = ValhallaTileDownloader.getValhallaDir(context)
            val tilesFile = ValhallaTileDownloader.resolveTilesFile(valhallaDir)
            val configFile = File(valhallaDir, "valhalla.json")
            val needsRebuild = !configFile.exists() ||
                !tilesFile.exists() ||
                !ValhallaTileDownloader.isValhallaConfigValid(context)
            if (needsRebuild) {
                try { cachedEngine?.close() } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("RealValhallaNavigator", ignoredErr) }
                cachedEngine = null
                cachedConfigPath = null
                ValhallaTileDownloader.createValhallaConfig(context)
            }
            if (!configFile.exists()) return emptyList()

            val altCount = if (waypoints.size <= 1) 2 else 0
            val requestJson = formatValhallaRequest(origin, waypoints, driving, snapRadiusMeters = 50, alternates = altCount)
            val responseJson = try {
                engineFor(configFile.absolutePath).routeRaw(requestJson)
            } catch (t: Throwable) {
                val msg = ((t as? java.lang.reflect.InvocationTargetException)?.targetException ?: t).message ?: ""
                when {
                    msg.contains("No such node", ignoreCase = true) ||
                        msg.contains("Exceeded max radius", ignoreCase = true) -> {
                        try { cachedEngine?.close() } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("RealValhallaNavigator", ignoredErr) }
                        cachedEngine = null
                        cachedConfigPath = null
                        ValhallaTileDownloader.createValhallaConfig(context)
                        engineFor(configFile.absolutePath).routeRaw(requestJson)
                    }
                    msg.contains("No suitable edges", ignoreCase = true) || msg.contains("171") -> {
                        val wideRequest = formatValhallaRequest(origin, waypoints, driving, snapRadiusMeters = 800, alternates = altCount)
                        engineFor(configFile.absolutePath).routeRaw(wideRequest)
                    }
                    else -> {
                        try { cachedEngine?.close() } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("RealValhallaNavigator", ignoredErr) }
                        cachedEngine = null
                        cachedConfigPath = null
                        throw t
                    }
                }
            }
            if (responseJson.isNullOrBlank()) return emptyList()
            val parsed = parseValhallaAlternativesResponse(responseJson, origin, waypoints)
            if (parsed.isNotEmpty()) {
                NativeValhallaStatus.lastError = null
                NativeValhallaStatus.lastSuccessAt = System.currentTimeMillis()
            }
            parsed
        } catch (t: Throwable) {
            val cause = (t as? java.lang.reflect.InvocationTargetException)?.targetException ?: t
            NativeValhallaStatus.lastError = "${cause.javaClass.simpleName}: ${cause.message}"
            com.example.utils.SafeLog.error(TAG, "Native Valhalla alternatives failed: ${NativeValhallaStatus.lastError}", cause)
            emptyList()
        }
    }

    private fun tryRouteWithNativeValhalla(
        context: Context,
        origin: NavWaypoint,
        waypoints: List<NavWaypoint>,
        driving: Boolean
    ): NavRouteResult? {
        return try {
            val valhallaDir = ValhallaTileDownloader.getValhallaDir(context)
            val tilesFile = ValhallaTileDownloader.resolveTilesFile(valhallaDir)
            val configFile = File(valhallaDir, "valhalla.json")
            val needsRebuild = !configFile.exists() ||
                !tilesFile.exists() ||
                !ValhallaTileDownloader.isValhallaConfigValid(context)
            if (needsRebuild) {
                try { cachedEngine?.close() } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("RealValhallaNavigator", ignoredErr) }
                cachedEngine = null
                cachedConfigPath = null
                ValhallaTileDownloader.createValhallaConfig(context)
            }
            if (!configFile.exists()) {
                NativeValhallaStatus.lastError = "valhalla.json غير موجود"
                return null
            }

            val requestJson = formatValhallaRequest(origin, waypoints, driving, snapRadiusMeters = 50)

            // [إصلاح 20] استخدام نسخة محرك Valhalla واحدة محتفظ بها لتسريع الملاحة 10 أضعاف
            val responseJson = try {
                engineFor(configFile.absolutePath).routeRaw(requestJson)
            } catch (t: Throwable) {
                val msg = ((t as? java.lang.reflect.InvocationTargetException)?.targetException ?: t).message ?: ""
                when {
                    msg.contains("No such node", ignoreCase = true) ||
                        msg.contains("Exceeded max radius", ignoreCase = true) -> {
                        // إصلاح فوري لملف الإعدادات وإعادة تهيئة المحرك مرة واحدة
                        try { cachedEngine?.close() } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("RealValhallaNavigator", ignoredErr) }
                        cachedEngine = null
                        cachedConfigPath = null
                        ValhallaTileDownloader.createValhallaConfig(context)
                        engineFor(configFile.absolutePath).routeRaw(requestJson)
                    }
                    msg.contains("No suitable edges", ignoreCase = true) || msg.contains("171") -> {
                        // إعادة المحاولة بنطاق التقاط طريق أوسع للنقاط البعيدة عن الطريق المرسوم
                        val wideRequest = formatValhallaRequest(origin, waypoints, driving, snapRadiusMeters = 800)
                        engineFor(configFile.absolutePath).routeRaw(wideRequest)
                    }
                    else -> {
                        try { cachedEngine?.close() } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("RealValhallaNavigator", ignoredErr) }
                        cachedEngine = null
                        cachedConfigPath = null
                        throw t
                    }
                }
            }

            if (!responseJson.isNullOrBlank()) {
                val parsed = parseValhallaResponse(responseJson, origin, waypoints)
                NativeValhallaStatus.lastError = null
                NativeValhallaStatus.lastSuccessAt = System.currentTimeMillis()
                parsed
            } else {
                NativeValhallaStatus.lastError = "استجابة Valhalla فارغة"
                null
            }
        } catch (t: Throwable) {
            val cause = (t as? java.lang.reflect.InvocationTargetException)?.targetException ?: t
            NativeValhallaStatus.lastError = "${cause.javaClass.simpleName}: ${cause.message}"
            com.example.utils.SafeLog.error(TAG, "Native Valhalla failed: ${NativeValhallaStatus.lastError}", cause)
            AppErrorLogManager.logApiError("Valhalla", "فشل المحرك الأصلي: ${cause.javaClass.simpleName}", cause)
            null
        }
    }

    private fun formatValhallaRequest(
        origin: NavWaypoint,
        waypoints: List<NavWaypoint>,
        driving: Boolean,
        snapRadiusMeters: Int = 50,
        alternates: Int = 0
    ): String {
        val locations = (listOf(origin) + waypoints).map { wp ->
            org.json.JSONObject().apply {
                put("lat", wp.latitude)
                put("lon", wp.longitude)
                put("type", "break")
                put("name", wp.name)
                put("radius", snapRadiusMeters)
            }
        }
        
        return org.json.JSONObject().apply {
            put("locations", org.json.JSONArray(locations))
            put("costing", if (driving) "auto" else "pedestrian")
            put("directions_options", org.json.JSONObject().apply { put("units", "kilometers") })
            if (alternates > 0) put("alternates", alternates)
        }.toString()
    }

    internal fun parseValhallaAlternativesResponse(
        json: String,
        origin: NavWaypoint,
        waypoints: List<NavWaypoint>
    ): List<NavRouteAlternative> {
        val root = org.json.JSONObject(json)
        val out = mutableListOf<NavRouteAlternative>()
        val mainTrip = root.optJSONObject("trip")
        if (mainTrip != null) {
            val r = parseValhallaTrip(mainTrip, origin, waypoints)
            if (r.coordinates.size >= 2) {
                out.add(NavRouteAlternative("⚡ الأسرع", r, isFastest = true))
            }
        }
        val altsArr = root.optJSONArray("alternates")
        if (altsArr != null) {
            for (i in 0 until altsArr.length()) {
                val item = altsArr.optJSONObject(i) ?: continue
                val altTrip = item.optJSONObject("trip") ?: item
                val r = runCatching { parseValhallaTrip(altTrip, origin, waypoints) }.getOrNull() ?: continue
                if (r.coordinates.size >= 2) {
                    out.add(NavRouteAlternative("🔀 بديل ${i + 1}", r, isFastest = false))
                }
            }
        }
        return out.take(3)
    }

    private fun parseValhallaResponse(
        json: String,
        origin: NavWaypoint,
        waypoints: List<NavWaypoint>
    ): NavRouteResult {
        val root = org.json.JSONObject(json)
        val trip = root.getJSONObject("trip")
        return parseValhallaTrip(trip, origin, waypoints)
    }

    private fun parseValhallaTrip(
        trip: org.json.JSONObject,
        origin: NavWaypoint,
        waypoints: List<NavWaypoint>
    ): NavRouteResult {
        val summary = trip.getJSONObject("summary")
        
        val totalDist = summary.getDouble("length") * 1000.0
        val totalDur = summary.getDouble("time")
        
        val allWaypoints = listOf(origin) + waypoints
        val legsList = mutableListOf<NavLeg>()
        val allCoords = mutableListOf<Pair<Double, Double>>()
        
        val legsArr = trip.getJSONArray("legs")
        for (i in 0 until legsArr.length()) {
            val legObj = legsArr.getJSONObject(i)
            val legSummary = legObj.optJSONObject("summary")
            val legDist = (legSummary?.optDouble("length", 0.0) ?: 0.0) * 1000.0
            val legDur = legSummary?.optDouble("time", 0.0) ?: 0.0
            
            val legShapeEncoded = legObj.getString("shape")
            val legCoords = decodePolyline(legShapeEncoded)
            val isLastLeg = i == legsArr.length() - 1
            // تجنّب تكرار نقطة نهاية الساق السابقة (هي نفسها بداية هذه الساق)
            val toAdd = if (i > 0 && legCoords.isNotEmpty()) legCoords.drop(1) else legCoords
            val currentCoordOffset = allCoords.size - (if (i > 0) 1 else 0)
            allCoords.addAll(toAdd)
            
            val legSteps = mutableListOf<NavStep>()
            val maneuversArr = legObj.optJSONArray("maneuvers")
            if (maneuversArr != null) {
                for (j in 0 until maneuversArr.length()) {
                    val manObj = maneuversArr.getJSONObject(j)
                    val manTypeInt = manObj.optInt("type", 0)
                    val manDist = manObj.optDouble("length", 0.0) * 1000.0
                    val manDur = manObj.optDouble("time", 0.0)
                    val streetNames = manObj.optJSONArray("street_names")
                    val streetName = if (streetNames != null && streetNames.length() > 0) streetNames.getString(0) else ""
                    val mType = mapValhallaManeuver(manTypeInt)
                    val roundaboutExit = if (manObj.has("roundabout_exit_count")) manObj.optInt("roundabout_exit_count") else null

                    legSteps.add(NavStep(
                        instruction = ArabicInstructionFormatter.format(
                            mType,
                            streetName,
                            manDist,
                            waypoints.getOrNull(i)?.name ?: "الوجهة",
                            roundaboutExit = roundaboutExit,
                            isIntermediateStop = !isLastLeg
                        ),
                        distanceMeters = manDist,
                        durationSeconds = manDur,
                        maneuverType = mType,
                        streetName = streetName,
                        polylineIndex = currentCoordOffset + manObj.optInt("begin_shape_index", 0)
                    ))
                }
            }
            
            legsList.add(NavLeg(
                fromWaypointId = allWaypoints.getOrNull(i)?.id ?: "start",
                toWaypointId = allWaypoints.getOrNull(i + 1)?.id ?: "end",
                distanceMeters = legDist,
                durationSeconds = legDur,
                steps = legSteps
            ))
        }

        return NavRouteResult(
            totalDistanceMeters = totalDist,
            totalDurationSeconds = totalDur,
            coordinates = allCoords,
            legs = legsList,
            waypoints = allWaypoints,
            isOffline = true,
            engineSource = "Valhalla 🇾🇪 (أوفلاين حقيقي)"
        )
    }

    private fun mapValhallaManeuver(type: Int): ManeuverType = when (type) {
        1, 2, 3 -> ManeuverType.START
        4, 5, 6 -> ManeuverType.DESTINATION
        7, 8, 17, 22, 23, 24 -> ManeuverType.STRAIGHT
        9 -> ManeuverType.SLIGHT_RIGHT
        10 -> ManeuverType.RIGHT
        11 -> ManeuverType.SHARP_RIGHT
        12, 13 -> ManeuverType.UTURN
        14 -> ManeuverType.SHARP_LEFT
        15 -> ManeuverType.LEFT
        16 -> ManeuverType.SLIGHT_LEFT
        18, 19, 20, 21 -> ManeuverType.HIGHWAY_EXIT
        25, 37, 38 -> ManeuverType.MERGE
        26, 27 -> ManeuverType.ROUNDABOUT
        else -> ManeuverType.STRAIGHT
    }

    private fun decodePolyline(encoded: String): List<Pair<Double, Double>> {
        val poly = mutableListOf<Pair<Double, Double>>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0

        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lat += dlat

            shift = 0
            result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlng = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lng += dlng

            poly.add(Pair(lat.toDouble() / 1E6, lng.toDouble() / 1E6))
        }
        return poly
    }

    private fun calculateDirectFallbackRoute(
        origin: NavWaypoint,
        waypoints: List<NavWaypoint>,
        speedMps: Double = 10.0
    ): NavRouteResult {
        val allWaypoints = listOf(origin) + waypoints
        var totalDistance = 0.0
        val coordsList = mutableListOf<Pair<Double, Double>>()
        val legs = mutableListOf<NavLeg>()

        for (i in 0 until allWaypoints.size - 1) {
            val from = allWaypoints[i]
            val to = allWaypoints[i + 1]
            val directDist = HaversinePrecisionNavigator.calculateDistance(from.latitude, from.longitude, to.latitude, to.longitude)
            totalDistance += directDist

            coordsList.add(Pair(from.latitude, from.longitude))
            val stepsCount = 10
            for (step in 1 until stepsCount) {
                val fraction = step.toDouble() / stepsCount
                val interpLat = from.latitude + fraction * (to.latitude - from.latitude)
                val interpLng = from.longitude + fraction * (to.longitude - from.longitude)
                coordsList.add(Pair(interpLat, interpLng))
            }
            coordsList.add(Pair(to.latitude, to.longitude))

            val legSteps = listOf(
                NavStep(
                    instruction = "تقريبي - مسافة مباشرة إلى ${to.name}",
                    distanceMeters = directDist,
                    durationSeconds = (directDist / speedMps).coerceAtLeast(30.0),
                    maneuverType = if (i == allWaypoints.size - 2) ManeuverType.DESTINATION else ManeuverType.STRAIGHT
                )
            )

            legs.add(NavLeg(
                fromWaypointId = from.id,
                toWaypointId = to.id,
                distanceMeters = directDist,
                durationSeconds = (directDist / speedMps).coerceAtLeast(30.0),
                steps = legSteps
            ))
        }

        return NavRouteResult(
            totalDistanceMeters = totalDistance,
            totalDurationSeconds = (totalDistance / speedMps).coerceAtLeast(60.0),
            coordinates = coordsList,
            legs = legs,
            waypoints = allWaypoints,
            isOffline = true,
            engineSource = "تقريبي - مسافة مباشرة",
            error = NavError.RouteNotFound
        )
    }

    /**
     * [إصلاح ملاحة نهائي] البحث الشامل عن الأماكن والشوارع والمتاجر (أونلاين وأوفلاين)
     */
    suspend fun searchAddressAndPlaces(
        query: String,
        nearbyProviders: List<com.example.data.ProviderEntity> = emptyList(),
        nearbyStores: List<com.example.data.StoreEntity> = emptyList(),
        userLat: Double = 0.0,
        userLng: Double = 0.0,
        context: Context? = null,
        nearbyProperties: List<com.example.data.PropertyEntity> = emptyList(),
        biasCenter: Pair<Double, Double>? = null
    ): List<SearchAddressResult> = ValhallaPlaceSearchHelper.searchAddressAndPlaces(
        query = query,
        nearbyProviders = nearbyProviders,
        nearbyStores = nearbyStores,
        userLat = userLat,
        userLng = userLng,
        context = context,
        nearbyProperties = nearbyProperties,
        biasCenter = biasCenter,
        isNetworkAvailable = ::isNetworkAvailable
    )

    data class SearchAddressResult(
        val displayName: String,
        val shortName: String,
        val latitude: Double,
        val longitude: Double,
        val type: String,
        val icon: String
    )
}
