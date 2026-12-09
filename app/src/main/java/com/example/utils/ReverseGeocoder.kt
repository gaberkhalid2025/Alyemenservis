package com.example.utils

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class ReverseGeocodeResult(
    val title: String,
    val subtitle: String? = null,
    val category: String? = null,
    val isVerified: Boolean = true
)

/**
 * 🧭 ReverseGeocoder
 * يترجم أي نقرة على الخريطة (lat, lng) إلى اسم شارع أو جولة أو حي أو معلم حقيقي موثّق،
 * مع إعطاء الأولوية للمعالم المحلية الحقيقية، معالم المسار، قاعدة Nominatim الرسمية، و Overpass OSM.
 */
object ReverseGeocoder {

    private val cache = ConcurrentHashMap<String, ReverseGeocodeResult>()

    suspend fun resolve(
        context: Context?,
        lat: Double,
        lng: Double,
        routeSteps: List<NavStep> = emptyList(),
        routeCoords: List<Pair<Double, Double>> = emptyList(),
        knownHits: List<PlaceHit> = emptyList()
    ): ReverseGeocodeResult = withContext(Dispatchers.IO) {
        if (!LandmarkAddress.isValid(lat, lng)) {
            return@withContext ReverseGeocodeResult("موقع غير صالح", isVerified = false)
        }
        val key = String.format(Locale.US, "%.4f_%.4f", lat, lng)
        cache[key]?.let { return@withContext it }

        // 1) مطابقة قريبة جداً من المزودين/المتاجر/المعالم المعروفة (ضمن 140م)
        val (hitName, hitCat) = ReverseName.of(lat, lng, knownHits)
        if (!hitName.isNullOrBlank()) {
            val res = ReverseGeocodeResult(title = hitName, category = hitCat ?: "معلم")
            cache[key] = res
            return@withContext res
        }

        // 2) المعالم المخصصة والمحفوظة محلياً من المستخدم والمجتمع (ضمن 160م)
        if (context != null) {
            val custom = CustomLandmarkStore.nearby(context, lat, lng, maxDistanceM = 160.0).firstOrNull()
            if (custom != null) {
                val res = ReverseGeocodeResult(title = custom.name, category = custom.kind)
                cache[key] = res
                return@withContext res
            }
        }

        // 3) مطابقة خطوات المسار المحسوبة (أسماء الشوارع من OSRM/Valhalla)
        val stepMatch = matchNearestRouteStreet(lat, lng, routeSteps, routeCoords)
        if (stepMatch != null) {
            cache[key] = stepMatch
            return@withContext stepMatch
        }

        // 4) البحث العكسي الحي via Nominatim و Overpass OSM عند توفر الإنترنت
        val onlineOk = context == null || com.example.NetworkUtils.hasInternetTransport(context)
        if (onlineOk) {
            val nominatimRes = withTimeoutOrNull(3_500L) { fetchNominatimReverse(lat, lng) }
            if (nominatimRes != null) {
                cache[key] = nominatimRes
                return@withContext nominatimRes
            }
            val osmNear = withTimeoutOrNull(3_500L) {
                LandmarkFinder.nearby(lat, lng, radiusM = 200).firstOrNull()
            }
            if (osmNear != null && osmNear.name.isNotBlank()) {
                val res = ReverseGeocodeResult(
                    title = osmNear.name,
                    subtitle = "على بعد ${osmNear.distanceM.toInt()} م",
                    category = osmNear.kind
                )
                cache[key] = res
                return@withContext res
            }
        }

        // 5) بديل هادئ عند انقطاع الشبكة: أقرب شارع بالمسار أو حي محفوظ أو وصف نظيف بدون عرض إحداثيات جافة كعنوان
        val widerStep = matchNearestRouteStreet(lat, lng, routeSteps, routeCoords, maxDistM = 350.0)
        if (widerStep != null) {
            return@withContext widerStep
        }

        val verifiedHub = OfflineYemenGazetteer.VERIFIED_HUBS
            .map { it to HaversinePrecisionNavigator.calculateDistance(lat, lng, it.latitude, it.longitude) }
            .minByOrNull { it.second }
        val areaSubtitle = if (verifiedHub != null && verifiedHub.second <= 45_000.0) {
            "نطاق ${verifiedHub.first.name} · %.5f, %.5f".format(Locale.US, lat, lng)
        } else {
            "%.5f, %.5f".format(Locale.US, lat, lng)
        }

        val snap = if (routeCoords.size >= 2) RouteGeometry.analyzePoint(lat, lng, routeCoords) else null
        val fallbackTitle = if (snap?.onRoute == true) "نقطة على مسار الرحلة" else "موقع محدد على الخريطة"
        ReverseGeocodeResult(
            title = fallbackTitle,
            subtitle = areaSubtitle,
            category = if (snap?.onRoute == true) "مسار" else "موقع",
            isVerified = false
        )
    }

    internal fun matchNearestRouteStreet(
        lat: Double,
        lng: Double,
        steps: List<NavStep>,
        coords: List<Pair<Double, Double>>,
        maxDistM: Double = 140.0
    ): ReverseGeocodeResult? {
        if (steps.isEmpty() || coords.isEmpty()) return null
        val cosLat = kotlin.math.cos(Math.toRadians(lat)).coerceAtLeast(0.1)
        val mPerLat = 111_320.0
        val mPerLng = 111_320.0 * cosLat

        var bestStep: NavStep? = null
        var bestD = maxDistM
        for (idx in steps.indices) {
            val st = steps[idx]
            if (st.streetName.isBlank()) continue
            val startIdx = st.polylineIndex.coerceIn(0, coords.lastIndex)
            val endIdx = (steps.getOrNull(idx + 1)?.polylineIndex ?: coords.lastIndex)
                .coerceIn(startIdx, coords.lastIndex)

            var minStepD = Double.MAX_VALUE
            if (startIdx == endIdx) {
                val pt = coords[startIdx]
                minStepD = HaversinePrecisionNavigator.calculateDistance(lat, lng, pt.first, pt.second)
            } else {
                for (i in startIdx until endIdx) {
                    val a = coords[i]
                    val b = coords[i + 1]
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
                    val segD = kotlin.math.sqrt(px * px + py * py)
                    if (segD < minStepD) minStepD = segD
                }
            }
            if (minStepD < bestD) {
                bestD = minStepD
                bestStep = st
            }
        }
        return bestStep?.let {
            ReverseGeocodeResult(
                title = it.streetName,
                subtitle = if (bestD <= 45.0) "على خط المسار" else "على بعد ${bestD.toInt()} م",
                category = "شارع"
            )
        }
    }

    internal fun parseNominatimReverseJson(jsonText: String): ReverseGeocodeResult? {
        val root = JSONObject(jsonText)
        val addr = root.optJSONObject("address")
        val poiName = root.optString("name").trim()
        val road = addr?.optString("road")?.trim().orEmpty()
            .ifBlank { addr?.optString("pedestrian")?.trim().orEmpty() }
            .ifBlank { addr?.optString("residential")?.trim().orEmpty() }
        val neighbourhood = addr?.optString("neighbourhood")?.trim().orEmpty()
            .ifBlank { addr?.optString("suburb")?.trim().orEmpty() }
            .ifBlank { addr?.optString("quarter")?.trim().orEmpty() }
        val city = addr?.optString("city")?.trim().orEmpty()
            .ifBlank { addr?.optString("town")?.trim().orEmpty() }
            .ifBlank { addr?.optString("state")?.trim().orEmpty() }

        val title = when {
            poiName.isNotBlank() && road.isNotBlank() -> "$poiName — $road"
            poiName.isNotBlank() -> poiName
            road.isNotBlank() && neighbourhood.isNotBlank() -> "$road — $neighbourhood"
            road.isNotBlank() -> road
            neighbourhood.isNotBlank() -> neighbourhood
            else -> root.optString("display_name").substringBefore(",").trim()
        }
        if (title.isBlank()) return null
        val sub = listOf(neighbourhood, city)
            .filter { it.isNotBlank() && !title.contains(it) }
            .distinct()
            .joinToString("، ")
            .takeIf { it.isNotBlank() }
        val cat = when {
            poiName.isNotBlank() -> root.optString("type").ifBlank { "معلم" }
            road.isNotBlank() -> "شارع"
            else -> "منطقة"
        }
        return ReverseGeocodeResult(title = title, subtitle = sub, category = cat, isVerified = true)
    }

    private fun fetchNominatimReverse(lat: Double, lng: Double): ReverseGeocodeResult? {
        return try {
            val url = String.format(
                Locale.US,
                "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=18&addressdetails=1&accept-language=ar",
                lat,
                lng
            )
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "AlYemenServicesApp/1.0")
                .build()
            TileHttp.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                parseNominatimReverseJson(body)
            }
        } catch (_: Throwable) {
            null
        }
    }
}
