package com.example.utils

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class SnapResult(
    val onRoute: Boolean,
    val fromStartM: Double,
    val toEndM: Double,
    val perpM: Double,
    val snapLat: Double,
    val snapLng: Double
)

object RouteGeometry {
    private const val SNAP_MAX_M = 80.0

    fun totalLength(route: List<Pair<Double, Double>>): Double {
        var sum = 0.0
        for (i in 0 until route.size - 1) {
            sum += HaversinePrecisionNavigator.calculateDistance(
                route[i].first, route[i].second,
                route[i + 1].first, route[i + 1].second
            )
        }
        return sum
    }

    internal fun buildCumulativeDistances(route: List<Pair<Double, Double>>): DoubleArray {
        val cum = DoubleArray(route.size)
        for (i in 1 until route.size) {
            cum[i] = cum[i - 1] + HaversinePrecisionNavigator.calculateDistance(
                route[i - 1].first, route[i - 1].second,
                route[i].first, route[i].second
            )
        }
        return cum
    }

    fun analyzePoint(lat: Double, lng: Double, route: List<Pair<Double, Double>>): SnapResult =
        analyzePointWithDistances(lat, lng, route).first

    internal fun analyzePointWithDistances(
        lat: Double,
        lng: Double,
        route: List<Pair<Double, Double>>
    ): Pair<SnapResult, DoubleArray> {
        if (route.size < 2) {
            return SnapResult(false, 0.0, 0.0, Double.MAX_VALUE, lat, lng) to DoubleArray(route.size)
        }
        val cum = buildCumulativeDistances(route)
        val total = cum.last()

        val cosLat = cos(Math.toRadians(lat)).coerceAtLeast(0.1)
        val mPerLat = 111_320.0
        val mPerLng = 111_320.0 * cosLat

        var bestD = Double.MAX_VALUE
        var bestAlong = 0.0
        var bestLat = lat
        var bestLng = lng

        for (i in 0 until route.size - 1) {
            val a = route[i]
            val b = route[i + 1]
            val ax = (a.second - lng) * mPerLng
            val ay = (a.first - lat) * mPerLat
            val bx = (b.second - lng) * mPerLng
            val by = (b.first - lat) * mPerLat
            val dx = bx - ax
            val dy = by - ay
            val len2 = dx * dx + dy * dy
            val t = if (len2 < 1e-6) 0.0 else ((-(ax * dx + ay * dy)) / len2).coerceIn(0.0, 1.0)
            val px = ax + t * dx
            val py = ay + t * dy
            val d = sqrt(px * px + py * py)
            if (d < bestD) {
                bestD = d
                bestAlong = cum[i] + t * (cum[i + 1] - cum[i])
                bestLat = a.first + t * (b.first - a.first)
                bestLng = a.second + t * (b.second - a.second)
            }
        }
        return SnapResult(
            onRoute = bestD <= SNAP_MAX_M,
            fromStartM = bestAlong,
            toEndM = max(0.0, total - bestAlong),
            perpM = bestD,
            snapLat = bestLat,
            snapLng = bestLng
        ) to cum
    }
}

data class PointInfo(
    val name: String,
    val category: String?,
    val lat: Double,
    val lng: Double,
    val onRoute: Boolean,
    val fromStartM: Double?,
    val toEndM: Double?,
    val fromUserM: Double?,
    val nextGuidance: String? = null
)

object PointInfoBuilder {
    fun build(
        lat: Double,
        lng: Double,
        name: String?,
        category: String?,
        route: List<Pair<Double, Double>>,
        userLat: Double?,
        userLng: Double?,
        steps: List<NavStep> = emptyList()
    ): PointInfo {
        val analysis = if (route.size >= 2) RouteGeometry.analyzePointWithDistances(lat, lng, route) else null
        val snap = analysis?.first
        val fromUser = if (userLat != null && userLng != null && LandmarkAddress.isValid(userLat, userLng)) {
            HaversinePrecisionNavigator.calculateDistance(userLat, userLng, lat, lng)
        } else null
        val on = snap?.onRoute == true
        val guidance = if (analysis != null && snap != null && snap.onRoute && steps.isNotEmpty() && route.size >= 2) {
            findNextGuidance(snap.fromStartM, analysis.second, steps)
        } else null
        return PointInfo(
            name = name?.takeIf { it.isNotBlank() } ?: "%.5f, %.5f".format(java.util.Locale.US, lat, lng),
            category = category,
            lat = lat,
            lng = lng,
            onRoute = on,
            fromStartM = if (on) snap?.fromStartM else null,
            toEndM = if (on) snap?.toEndM else null,
            fromUserM = fromUser,
            nextGuidance = guidance
        )
    }

    private fun findNextGuidance(
        fromStartM: Double,
        cum: DoubleArray,
        steps: List<NavStep>
    ): String? {
        if (cum.isEmpty()) return null
        val nextStep = steps.firstOrNull { st ->
            val idx = st.polylineIndex.coerceIn(0, cum.lastIndex)
            cum[idx] > fromStartM + 15.0 && st.maneuverType != ManeuverType.START
        } ?: return null
        val distAhead = max(0.0, cum[nextStep.polylineIndex.coerceIn(0, cum.lastIndex)] - fromStartM)
        val distStr = if (distAhead >= 1000.0) {
            String.format(java.util.Locale.US, "%.1f كم", distAhead / 1000.0)
        } else {
            "${((distAhead / 10.0).toInt() * 10).coerceAtLeast(10)} م"
        }
        return "التالي بعد $distStr: ${nextStep.instruction}"
    }
}

object ReverseName {
    fun of(lat: Double, lng: Double, pois: List<PlaceHit>): Pair<String?, String?> {
        var best: PlaceHit? = null
        var bestD = 120.0
        for (p in pois) {
            val d = HaversinePrecisionNavigator.calculateDistance(lat, lng, p.lat, p.lng)
            if (d < bestD) {
                bestD = d
                best = p
            }
        }
        return best?.name to best?.category
    }
}
