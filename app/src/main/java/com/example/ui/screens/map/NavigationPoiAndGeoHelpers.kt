package com.example.ui.screens.map

import android.content.Context
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.screens.map.components.RouteStreetItem
import com.example.ui.screens.map.utils.MapDistanceCalculator
import com.example.ui.screens.map.utils.MapFlags
import com.example.utils.ArabicNormalizer
import com.example.utils.LandmarkCandidate
import com.example.utils.NavStep
import com.example.utils.NavWaypoint
import com.example.utils.PlaceHit
import com.example.utils.PointInfo
import com.example.utils.PointInfoBuilder
import com.example.utils.RealValhallaNavigator
import com.example.utils.ReverseGeocoder
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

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

internal fun bearingBetweenCoords(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
    val phi1 = Math.toRadians(lat1)
    val phi2 = Math.toRadians(lat2)
    val dLon = Math.toRadians(lng2 - lng1)
    val y = sin(dLon) * cos(phi2)
    val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLon)
    return ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).toFloat()
}

internal fun buildNavKnownPlaceHits(
    nearbyProviders: List<ProviderEntity>,
    nearbyStores: List<StoreEntity>
): List<PlaceHit> = buildList {
    nearbyProviders.filter { isValidCoordinate(it.latitude, it.longitude) }.forEach {
        add(PlaceHit(it.id, it.name, it.area, it.profession, it.latitude, it.longitude, "provider", null))
    }
    nearbyStores.filter { isValidCoordinate(it.latitude, it.longitude) }.forEach {
        add(PlaceHit(it.id, it.name, it.localNeighborhood, it.categoryId, it.latitude, it.longitude, "store", null))
    }
}

internal suspend fun resolveNavTapPointInfo(
    context: Context,
    tapLat: Double,
    tapLng: Double,
    routeCoords: List<Pair<Double, Double>>,
    routeSteps: List<NavStep>,
    knownHits: List<PlaceHit>,
    activeHasRealLoc: Boolean,
    activeLat: Double,
    activeLng: Double
): PointInfo {
    val resolved = ReverseGeocoder.resolve(
        context = context,
        lat = tapLat,
        lng = tapLng,
        routeSteps = routeSteps,
        routeCoords = routeCoords,
        knownHits = knownHits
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
        route = routeCoords,
        userLat = if (activeHasRealLoc) activeLat else null,
        userLng = if (activeHasRealLoc) activeLng else null,
        steps = routeSteps
    )
}

internal suspend fun resolveNavStopWaypoint(
    context: Context,
    lat: Double,
    lng: Double,
    routeCoords: List<Pair<Double, Double>>,
    routeSteps: List<NavStep>,
    knownHits: List<PlaceHit>
): NavWaypoint {
    val resolved = ReverseGeocoder.resolve(
        context = context,
        lat = lat,
        lng = lng,
        routeSteps = routeSteps,
        routeCoords = routeCoords,
        knownHits = knownHits
    )
    return NavWaypoint(
        name = resolved.title,
        latitude = lat,
        longitude = lng
    )
}

private data class NavPoiEntry(
    val dist: Double,
    val name: String,
    val emoji: String,
    val color: String,
    val kind: String,
    val lat: Double,
    val lng: Double
)

private fun navKindStyle(kind: String, fallback: String): Triple<String, String, String> = when (kind) {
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

internal fun buildNavPoisJson(
    nearbyProviders: List<ProviderEntity>,
    nearbyStores: List<StoreEntity>,
    remoteNavPois: List<LandmarkCandidate>,
    localCachedNavPois: List<Pair<RealValhallaNavigator.SearchAddressResult, Double>>,
    customNavPois: List<LandmarkCandidate>,
    routeStreets: List<RouteStreetItem>,
    activeLat: Double,
    activeLng: Double
): String {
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
        val (emoji, color, kindKey) = navKindStyle(c.kind, "📍")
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
        val (emoji, color, kindKey) = navKindStyle(poi.kind, "📍")
        addEntry(poi.name, emoji, color, kindKey, poi.lat, poi.lng, requireArabic = false)
    }
    localCachedNavPois.forEach { (res, _) ->
        val label = res.shortName.ifBlank { res.displayName.substringBefore(" (").trim() }
        val rawKind = res.displayName.substringAfter("(", "").substringBefore(")")
        val (emoji, color, kindKey) = navKindStyle(rawKind, res.icon.ifBlank { "📍" })
        addEntry(label, emoji, color, kindKey, res.latitude, res.longitude, requireArabic = false)
    }

    val navPoiLimit = if (MapFlags.poiAsSymbolLayer) 80 else 45
    val arr = JSONArray()
    items.sortedBy { it.dist }.take(navPoiLimit).forEach { item ->
        arr.put(
            JSONObject()
                .put("name", item.name)
                .put("emoji", item.emoji)
                .put("icon", item.emoji)
                .put("color", item.color)
                .put("kind", item.kind)
                .put("lat", item.lat)
                .put("lng", item.lng)
        )
    }
    return arr.toString()
}
