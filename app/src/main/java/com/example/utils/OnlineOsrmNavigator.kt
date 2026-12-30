package com.example.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * 🌐 OnlineOsrmNavigator
 * [إصلاح ملاحة نهائي] محرك الملاحة عبر الإنترنت باستخدام OSRM
 * - معالجة كاملة للاستثناءات والمهل الزمنية
 * - إغلاق الاتصالات تلقائياً في finally
 * - دعم نقاط توقف متعددة وإرشادات عربية دقيقة
 */
object OnlineOsrmNavigator {

    private const val TAG = "OnlineOsrmNavigator"

    suspend fun calculateRoute(
        origin: Pair<Double, Double>,
        waypoints: List<Pair<Double, Double>>,
        driving: Boolean = true,
        travelMode: NavTravelMode = if (driving) NavTravelMode.CAR else NavTravelMode.WALKING
    ): NavRouteResult {
        val originWp = NavWaypoint(name = "موقعي", latitude = origin.first, longitude = origin.second, type = WaypointType.START)
        val listWps = waypoints.mapIndexed { idx, pt ->
            NavWaypoint(name = "نقطة ${idx + 1}", latitude = pt.first, longitude = pt.second, type = WaypointType.BREAK)
        }
        return calculateRoute(originWp, listWps, driving, travelMode)
    }

    suspend fun calculateRoute(
        origin: NavWaypoint,
        waypoints: List<NavWaypoint>,
        driving: Boolean = true,
        travelMode: NavTravelMode = if (driving) NavTravelMode.CAR else NavTravelMode.WALKING
    ): NavRouteResult {
        val alts = calculateRouteAlternatives(origin, waypoints, driving, requestAlternatives = false, travelMode = travelMode)
        return alts.firstOrNull()?.route ?: NavRouteResult(
            totalDistanceMeters = 0.0,
            totalDurationSeconds = 0.0,
            coordinates = emptyList(),
            legs = emptyList(),
            waypoints = listOf(origin) + waypoints.filter { !it.latitude.isNaN() && !it.longitude.isNaN() && it.latitude != 0.0 && it.longitude != 0.0 },
            isOffline = false,
            engineSource = "OSRM 🌐",
            error = if (waypoints.isEmpty()) NavError.Unknown("Waypoints size < 2") else NavError.NoConnection
        )
    }

    suspend fun calculateRouteAlternatives(
        origin: NavWaypoint,
        waypoints: List<NavWaypoint>,
        driving: Boolean = true,
        requestAlternatives: Boolean = true,
        travelMode: NavTravelMode = if (driving) NavTravelMode.CAR else NavTravelMode.WALKING
    ): List<NavRouteAlternative> = withContext(Dispatchers.IO) {
        val validWaypoints = waypoints.filter { !it.latitude.isNaN() && !it.longitude.isNaN() && it.latitude != 0.0 && it.longitude != 0.0 }
        val allWaypoints = listOf(origin) + validWaypoints

        if (allWaypoints.size < 2) {
            return@withContext emptyList()
        }

        val coordsParam = allWaypoints.joinToString(";") { "${it.longitude},${it.latitude}" }
        val isFoot = travelMode == NavTravelMode.WALKING || !driving
        val endpoints = if (isFoot) {
            listOf(
                "https://routing.openstreetmap.de/routed-foot/route/v1/foot/",
                "https://routing.openstreetmap.de/routed-car/route/v1/driving/",
                NavConfig.OSRM_BASE_URL
            )
        } else {
            listOf(
                "https://routing.openstreetmap.de/routed-car/route/v1/driving/",
                NavConfig.OSRM_BASE_URL
            )
        }.distinct()

        val altFlag = if (requestAlternatives && allWaypoints.size == 2) "true" else "false"
        for (baseEndpoint in endpoints) {
            var connection: HttpURLConnection? = null
            try {
                val urlString = "$baseEndpoint$coordsParam?overview=full&geometries=geojson&steps=true&alternatives=$altFlag"
                val url = URL(urlString)

                connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 7000
                    readTimeout = 10000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "AlYemenServicesApp/1.0 (Android; OpenStreetMap)")
                    instanceFollowRedirects = true
                }

                val responseCode = connection.responseCode
                if (responseCode == 200) {
                    val response = connection.inputStream.bufferedReader().use { it.readText() }
                    var parsed = parseOsrmRoutesJson(response, allWaypoints)
                    if (travelMode == NavTravelMode.MOTORCYCLE && parsed.isNotEmpty()) {
                        parsed = parsed.map { r ->
                            r.copy(totalDurationSeconds = (r.totalDurationSeconds / 1.18).coerceAtLeast(30.0))
                        }
                    }
                    if (parsed.isNotEmpty()) {
                        val routes = parsed.take(3)
                        val fastest = routes.minByOrNull { it.totalDurationSeconds }
                        val shortest = routes.minByOrNull { it.totalDistanceMeters }
                        val easiest = routes.minByOrNull { it.getAllSteps().size }

                        val assigned = mutableSetOf<String>()
                        return@withContext routes.mapIndexed { index, r ->
                            val isFast = r == fastest
                            val isShort = r == shortest && r != fastest && fastest != null && (fastest.totalDistanceMeters - r.totalDistanceMeters) > 80
                            val isEasy = r == easiest && r != fastest && !isShort && fastest != null && (fastest.getAllSteps().size - r.getAllSteps().size) >= 2

                            val (label, rType) = when {
                                isFast && "FASTEST" !in assigned -> {
                                    assigned.add("FASTEST")
                                    "⚡ الأسرع" to "FASTEST"
                                }
                                isShort && "SHORTEST" !in assigned -> {
                                    assigned.add("SHORTEST")
                                    "📏 الأقصر" to "SHORTEST"
                                }
                                isEasy && "EASIEST" !in assigned -> {
                                    assigned.add("EASIEST")
                                    "🛣️ الأسهل" to "EASIEST"
                                }
                                else -> {
                                    "🔀 طريق بديل ${index + 1}" to "ALTERNATIVE"
                                }
                            }
                            NavRouteAlternative(
                                label = label,
                                route = r,
                                isFastest = isFast,
                                routeType = rType
                            )
                        }
                    }
                } else {
                    com.example.utils.SafeLog.warn(TAG, "OSRM endpoint $baseEndpoint returned HTTP $responseCode")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                com.example.utils.SafeLog.warn(TAG, "OSRM endpoint $baseEndpoint failed: ${e.message}")
            } finally {
                try {
                    connection?.disconnect()
                } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("OnlineOsrmNavigator", ignoredErr) }
            }
        }

        emptyList()
    }

    internal fun parseOsrmRoutesJson(
        jsonText: String,
        allWaypoints: List<NavWaypoint>
    ): List<NavRouteResult> {
        val json = JSONObject(jsonText)
        if (json.optString("code") != "Ok") return emptyList()
        val routes = json.optJSONArray("routes") ?: return emptyList()
        val results = mutableListOf<NavRouteResult>()

        for (rIdx in 0 until routes.length()) {
            val route = routes.optJSONObject(rIdx) ?: continue
            val totalDistance = route.optDouble("distance", 0.0)
            val totalDuration = route.optDouble("duration", 0.0)

            val coordsList = mutableListOf<Pair<Double, Double>>()
            val geometry = route.optJSONObject("geometry")
            if (geometry != null) {
                val coordsArr = geometry.optJSONArray("coordinates")
                if (coordsArr != null) {
                    for (i in 0 until coordsArr.length()) {
                        val pt = coordsArr.optJSONArray(i)
                        if (pt != null && pt.length() >= 2) {
                            coordsList.add(Pair(pt.getDouble(1), pt.getDouble(0)))
                        }
                    }
                }
            }
            if (coordsList.size < 2) continue

            val legsList = mutableListOf<NavLeg>()
            val legs = route.optJSONArray("legs")
            if (legs != null) {
                for (legIdx in 0 until legs.length()) {
                    val leg = legs.optJSONObject(legIdx) ?: continue
                    val fromWp = allWaypoints.getOrNull(legIdx) ?: allWaypoints.first()
                    val toWp = allWaypoints.getOrNull(legIdx + 1) ?: allWaypoints.last()
                    val legDist = leg.optDouble("distance", 0.0)
                    val legDur = leg.optDouble("duration", 0.0)

                    val legSteps = mutableListOf<NavStep>()
                    val steps = leg.optJSONArray("steps")
                    var searchStartIdx = 0
                    if (steps != null) {
                        for (stepIdx in 0 until steps.length()) {
                            val stepObj = steps.optJSONObject(stepIdx) ?: continue
                            val stepDist = stepObj.optDouble("distance", 0.0)
                            val stepDur = stepObj.optDouble("duration", 0.0)
                            val rawName = stepObj.optString("name", "").trim()
                            val rawRef = stepObj.optString("ref", "").trim()
                            val streetName = rawName.ifBlank { rawRef }
                            val maneuver = stepObj.optJSONObject("maneuver")
                            val type = maneuver?.optString("type", "") ?: ""
                            val modifier = maneuver?.optString("modifier", "") ?: ""

                            var matchedPolyIdx = searchStartIdx
                            val locArr = maneuver?.optJSONArray("location")
                            if (locArr != null && locArr.length() >= 2 && coordsList.isNotEmpty()) {
                                val mLng = locArr.optDouble(0, Double.NaN)
                                val mLat = locArr.optDouble(1, Double.NaN)
                                if (!mLat.isNaN() && !mLng.isNaN()) {
                                    var bestDist = Double.MAX_VALUE
                                    for (cIdx in searchStartIdx until coordsList.size) {
                                        val c = coordsList[cIdx]
                                        val dLat = c.first - mLat
                                        val dLng = c.second - mLng
                                        val dSq = dLat * dLat + dLng * dLng
                                        if (dSq < bestDist) {
                                            bestDist = dSq
                                            matchedPolyIdx = cIdx
                                            if (dSq < 1e-10) break
                                        }
                                    }
                                    searchStartIdx = matchedPolyIdx
                                }
                            }

                            val exitNum = maneuver?.optInt("exit", 0)?.takeIf { it > 0 }
                            val mType = mapManeuver(type, modifier)
                            val instruction = ArabicInstructionFormatter.format(
                                mType, streetName, stepDist, toWp.name,
                                roundaboutExit = exitNum,
                                isIntermediateStop = legIdx < (legs.length() - 1)
                            )

                            legSteps.add(
                                NavStep(
                                    instruction = instruction,
                                    distanceMeters = stepDist,
                                    durationSeconds = stepDur,
                                    maneuverType = mType,
                                    streetName = streetName,
                                    polylineIndex = matchedPolyIdx
                                )
                            )
                        }
                    }

                    legsList.add(
                        NavLeg(
                            fromWaypointId = fromWp.id,
                            toWaypointId = toWp.id,
                            distanceMeters = legDist,
                            durationSeconds = legDur,
                            steps = legSteps
                        )
                    )
                }
            }

            results.add(
                NavRouteResult(
                    totalDistanceMeters = totalDistance,
                    totalDurationSeconds = totalDuration,
                    coordinates = coordsList,
                    legs = legsList,
                    waypoints = allWaypoints,
                    isOffline = false,
                    engineSource = "OSRM 🌐 (أونلاين حي)"
                )
            )
        }
        return results
    }

    private fun mapManeuver(type: String, modifier: String): ManeuverType {
        fun byModifier(): ManeuverType = when (modifier) {
            "left" -> ManeuverType.LEFT
            "right" -> ManeuverType.RIGHT
            "sharp left" -> ManeuverType.SHARP_LEFT
            "sharp right" -> ManeuverType.SHARP_RIGHT
            "slight left" -> ManeuverType.SLIGHT_LEFT
            "slight right" -> ManeuverType.SLIGHT_RIGHT
            "uturn" -> ManeuverType.UTURN
            else -> ManeuverType.STRAIGHT
        }
        return when (type) {
            "depart" -> ManeuverType.START
            "arrive" -> ManeuverType.DESTINATION
            "turn", "end of road", "fork", "continue" -> byModifier()
            "new name" -> ManeuverType.STRAIGHT
            "roundabout", "rotary", "roundabout turn", "exit roundabout", "exit rotary" -> ManeuverType.ROUNDABOUT
            "on ramp", "merge" -> ManeuverType.HIGHWAY_ENTER
            "off ramp" -> ManeuverType.HIGHWAY_EXIT
            else -> byModifier()
        }
    }
}
