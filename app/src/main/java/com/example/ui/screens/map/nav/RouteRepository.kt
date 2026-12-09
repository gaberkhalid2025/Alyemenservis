package com.example.ui.screens.map.nav

import android.content.Context
import com.example.utils.HaversinePrecisionNavigator
import com.example.utils.ManeuverType
import com.example.utils.NavError
import com.example.utils.NavLeg
import com.example.utils.NavRouteAlternative
import com.example.utils.NavRouteResult
import com.example.utils.NavStep
import com.example.utils.NavWaypoint
import com.example.utils.RealValhallaNavigator
import com.example.utils.ValhallaTileDownloader
import com.example.utils.WaypointType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

sealed interface RouteOutcome {
    data class Success(
        val primary: NavRouteResult,
        val alternatives: List<NavRouteAlternative>
    ) : RouteOutcome

    data class Failed(
        val reasonAr: String,
        val canDownloadOfflinePack: Boolean
    ) : RouteOutcome
}

/**
 * Computes navigable routes before launching full-screen NavigationScreen:
 * offline Valhalla -> OSRM online -> explicit failure (never hides failures as fake routes).
 */
object RouteRepository {
    private const val ROUTE_TIMEOUT_MS = 12_000L

    suspend fun computeRoute(
        context: Context,
        originLat: Double,
        originLng: Double,
        waypoints: List<NavWaypoint>,
        driving: Boolean = true,
        travelMode: com.example.utils.NavTravelMode = if (driving) com.example.utils.NavTravelMode.CAR else com.example.utils.NavTravelMode.WALKING
    ): RouteOutcome {
        if (waypoints.isEmpty()) {
            return RouteOutcome.Failed("لا توجد وجهة محددة للمسار", false)
        }
        val origin = NavWaypoint(
            name = "موقعي الحالي",
            latitude = originLat,
            longitude = originLng,
            type = WaypointType.START
        )
        return try {
            val result = withTimeoutOrNull(ROUTE_TIMEOUT_MS) {
                val alts = RealValhallaNavigator.calculateRouteAlternatives(
                    context = context,
                    origin = origin,
                    waypoints = waypoints,
                    driving = driving,
                    travelMode = travelMode
                )
                val primary = alts.firstOrNull()?.route ?: RealValhallaNavigator.calculateRoute(
                    context = context,
                    origin = origin,
                    waypoints = waypoints,
                    driving = driving,
                    travelMode = travelMode
                )
                primary to alts
            }
            if (result == null) {
                val hasPack = ValhallaTileDownloader.isTilesDownloaded(context)
                RouteOutcome.Failed(
                    reasonAr = "انتهت مهلة حساب المسار — تحقق من الاتصال أو استخدم التوجيه الأوفلاين",
                    canDownloadOfflinePack = !hasPack
                )
            } else {
                val (primary, alts) = result
                val isFakeStraightLine = primary.error != null ||
                    primary.coordinates.size < 2 ||
                    primary.engineSource.contains("Haversine", ignoreCase = true) ||
                    primary.engineSource.contains("خط مستقيم", ignoreCase = true)

                if (isFakeStraightLine) {
                    val hasPack = ValhallaTileDownloader.isTilesDownloaded(context)
                    val reasonAr = when (val err = primary.error) {
                        is NavError.NoConnection -> "لا يوجد اتصال بالإنترنت ولم يتم العثور على حزمة خرائط أوفلاين"
                        is NavError.NoTiles -> "حزمة المسارات الأوفلاين غير محملة لهذه المنطقة"
                        is NavError.RouteNotFound -> "تعذر إيجاد طريق مرصود بين موقعك والوجهة"
                        is NavError.Unknown -> err.message.takeIf { it.isNotBlank() } ?: "تعذر حساب المسار"
                        null -> "تعذر إيجاد طريق مرصود بين موقعك والوجهة"
                    }
                    RouteOutcome.Failed(
                        reasonAr = reasonAr,
                        canDownloadOfflinePack = !hasPack
                    )
                } else {
                    val safeAlts = if (alts.isNotEmpty()) alts else listOf(
                        NavRouteAlternative(
                            label = if (primary.isOffline) "🗺️ مسار أوفلاين" else "⚡ المسار الأسرع",
                            route = primary,
                            isFastest = true
                        )
                    )
                    RouteOutcome.Success(primary = primary, alternatives = safeAlts)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            val hasPack = runCatching { ValhallaTileDownloader.isTilesDownloaded(context) }.getOrDefault(false)
            RouteOutcome.Failed(
                reasonAr = t.message?.takeIf { it.isNotBlank() } ?: "تعذر حساب المسار",
                canDownloadOfflinePack = !hasPack
            )
        }
    }

    /** Explicit straight-line fallback built only when the user taps "استخدم المسار التقريبي". */
    fun buildApproximateRoute(
        originLat: Double,
        originLng: Double,
        waypoints: List<NavWaypoint>,
        driving: Boolean = true
    ): NavRouteResult {
        val pts = buildList {
            add(originLat to originLng)
            waypoints.forEach { add(it.latitude to it.longitude) }
        }
        var totalMeters = 0.0
        for (i in 0 until pts.lastIndex) {
            totalMeters += HaversinePrecisionNavigator.calculateDistance(
                pts[i].first, pts[i].second, pts[i + 1].first, pts[i + 1].second
            )
        }
        val speedMps = if (driving) 11.1 else 1.35
        val durationSec = (totalMeters / speedMps).coerceAtLeast(30.0)
        val allWaypoints = listOf(
            NavWaypoint(
                name = "موقعي الحالي",
                latitude = originLat,
                longitude = originLng,
                type = WaypointType.START
            )
        ) + waypoints
        val legs = if (pts.size >= 2) {
            listOf(
                NavLeg(
                    fromWaypointId = allWaypoints.first().id,
                    toWaypointId = allWaypoints.last().id,
                    distanceMeters = totalMeters,
                    durationSeconds = durationSec,
                    steps = listOf(
                        NavStep(
                            instruction = "توجّه نحو ${waypoints.lastOrNull()?.name ?: "الوجهة"}",
                            distanceMeters = totalMeters,
                            durationSeconds = durationSec,
                            maneuverType = ManeuverType.START
                        )
                    )
                )
            )
        } else emptyList()

        return NavRouteResult(
            totalDistanceMeters = totalMeters,
            totalDurationSeconds = durationSec,
            coordinates = pts,
            legs = legs,
            waypoints = allWaypoints,
            isOffline = true,
            engineSource = "تقدير خط مستقيم",
            error = null
        )
    }
}
