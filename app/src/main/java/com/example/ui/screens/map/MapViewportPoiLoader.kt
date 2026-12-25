package com.example.ui.screens.map

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.*
import com.example.ui.screens.map.components.MapLandmarkFilter
import com.example.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

@Composable
internal fun rememberViewportOsmPoisJson(
    context: Context,
    poiLat: Double,
    poiLng: Double,
    hybridLabels: Boolean,
    state: MapScreenState
): String? {
    var osmPoisJson by remember { mutableStateOf<String?>(null) }
    val poiGridKey = remember(poiLat, poiLng) {
        if (LandmarkAddress.isValid(poiLat, poiLng)) {
            String.format(Locale.US, "%.3f_%.3f", poiLat, poiLng)
        } else ""
    }

    LaunchedEffect(
        poiGridKey,
        hybridLabels,
        state.showLabelsOnMap,
        state.mapLayer,
        state.isRadarMode,
        state.currentMapMode,
        state.visibleLandmarkFilters
    ) {
        val showPois = state.showLabelsOnMap &&
            !state.isRadarMode &&
            state.currentMapMode != MapMode.AR_VPS &&
            state.mapLayer != MapLayer.VALHALLA_OFFLINE
        if (!showPois || poiGridKey.isBlank()) {
            osmPoisJson = "[]"
            return@LaunchedEffect
        }

        fun isCategoryAllowed(kind: String): Boolean {
            val filters = state.visibleLandmarkFilters
            return when {
                kind == "شارع" -> filters.contains(MapLandmarkFilter.STREETS)
                kind in listOf("جامع", "مسجد", "دار عبادة") -> filters.contains(MapLandmarkFilter.MOSQUES)
                kind in listOf("مدرسة", "جامعة", "معهد", "كلية") -> filters.contains(MapLandmarkFilter.SCHOOLS)
                kind in listOf("صالة أفراح", "قاعة") -> filters.contains(MapLandmarkFilter.HALLS)
                kind in listOf("مطعم", "كافيه", "بوفيه") -> filters.contains(MapLandmarkFilter.RESTAURANTS)
                kind in listOf("سوق", "مول") -> filters.contains(MapLandmarkFilter.STORES)
                kind in listOf("مستشفى", "عيادة", "صيدلية") -> filters.contains(MapLandmarkFilter.MEDICAL)
                else -> filters.contains(MapLandmarkFilter.PROVIDERS)
            }
        }

        fun styleForKind(kind: String, fallbackIcon: String = "📍"): Pair<String, String> = when (kind) {
            "جامع", "مسجد" -> "🕌" to "#10B981"
            "صالة أفراح", "قاعة" -> "💒" to "#EC4899"
            "مدرسة" -> "🏫" to "#3B82F6"
            "جامعة", "معهد", "كلية" -> "🎓" to "#2563EB"
            "مستشفى", "عيادة" -> "🏥" to "#EF4444"
            "صيدلية" -> "💊" to "#DC2626"
            "مطعم", "بوفيه" -> "🍴" to "#F97316"
            "كافيه" -> "☕" to "#D97706"
            "سوق", "مول" -> "🛒" to "#0EA5E9"
            "صرافة", "بنك" -> "🏦" to "#6366F1"
            "محطة وقود" -> "⛽" to "#EAB308"
            "فندق" -> "🏨" to "#8B5CF6"
            "مكتب بريد" -> "📮" to "#F97316"
            "قسم شرطة" -> "🚓" to "#2563EB"
            "حديقة" -> "🌳" to "#10B981"
            "حي" -> "🏘️" to "#14B8A6"
            "شارع" -> "🛣️" to "#38BDF8"
            "جولة" -> "🔄" to "#F59E0B"
            else -> fallbackIcon to "#64748B"
        }

        data class PoiCandidate(
            val name: String,
            val kind: String,
            val icon: String,
            val color: String,
            val lat: Double,
            val lng: Double,
            val distM: Double
        )

        // 1) تحميل المعالم المحلية القريبة فقط (نطاق 4 كم، مرتبة حسب القرب، وبحد أقصى 30 معلماً محلياً)
        withContext(Dispatchers.IO) {
            val seenNames = mutableSetOf<String>()
            val candidates = mutableListOf<PoiCandidate>()

            if (NavConfig.USE_HANDWRITTEN_GAZETTEER) {
                OfflineYemenGazetteer.PLACES
                    .asSequence()
                    .filter { isCategoryAllowed(it.category) }
                    .map { p ->
                        p to HaversinePrecisionNavigator.calculateDistance(poiLat, poiLng, p.latitude, p.longitude)
                    }
                    .filter { (_, dist) -> dist <= 4_000.0 }
                    .sortedBy { (_, dist) -> dist }
                    .forEach { (p, dist) ->
                        val normKey = ArabicNormalizer.normalize(p.name)
                        if (normKey.isNotBlank() && seenNames.add(normKey)) {
                            val (ic, col) = styleForKind(p.category, p.icon)
                            candidates.add(PoiCandidate(p.name, p.category, ic, col, p.latitude, p.longitude, dist))
                        }
                    }
            }

            val custom = CustomLandmarkStore.nearby(context, poiLat, poiLng, maxDistanceM = 4_000.0)
                .filter { isCategoryAllowed(it.kind) }
                .map { c ->
                    c to HaversinePrecisionNavigator.calculateDistance(poiLat, poiLng, c.lat, c.lng)
                }
                .sortedBy { it.second }
            custom.forEach { (c, dist) ->
                val normKey = ArabicNormalizer.normalize(c.name)
                if (normKey.isNotBlank() && seenNames.add(normKey)) {
                    candidates.add(PoiCandidate(c.name, c.kind, "📍", "#06B6D4", c.lat, c.lng, dist))
                }
            }

            val localCap = if (com.example.ui.screens.map.utils.MapFlags.poiAsSymbolLayer) 100 else 60
            val totalCap = if (com.example.ui.screens.map.utils.MapFlags.poiAsSymbolLayer) 140 else 85

            OfflineYemenGazetteer.nearbyCachedResults(context, poiLat, poiLng, radiusM = 3_500.0, limit = localCap)
                .forEach { (cached, dist) ->
                    val name = cached.shortName.ifBlank { cached.displayName.substringBefore(" (").trim() }
                    val kind = cached.displayName.substringAfter("(", "").substringBefore(")").ifBlank { "معلم" }
                    if (!isCategoryAllowed(kind)) return@forEach
                    val normKey = ArabicNormalizer.normalize(name)
                    if (normKey.isNotBlank() && seenNames.add(normKey)) {
                        val (ic, col) = styleForKind(kind, cached.icon)
                        candidates.add(PoiCandidate(name, kind, ic, col, cached.latitude, cached.longitude, dist))
                    }
                }

            val localCapped = candidates.sortedBy { it.distM }.take(localCap)
            fun toJsonArray(list: List<PoiCandidate>): String {
                val arr = JSONArray()
                list.forEach { item ->
                    arr.put(JSONObject().apply {
                        put("name", item.name)
                        put("kind", item.kind)
                        put("icon", item.icon)
                        put("color", item.color)
                        put("lat", item.lat)
                        put("lng", item.lng)
                        put("dist", item.distM.toInt())
                    })
                }
                return arr.toString()
            }

            withContext(Dispatchers.Main) {
                osmPoisJson = toJsonArray(localCapped)
            }

            // 2) إذا توفر الإنترنت، جلب معالم Overpass القريبة (2.5 كم) ودمجها بحد إجمالي 85 معلماً
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            val hasNet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            if (hasNet) {
                try {
                    val remotePois = LandmarkFinder.fetchViewportPois(poiLat, poiLng, radiusM = 2500)
                        .filter { isCategoryAllowed(it.kind) }
                    if (remotePois.isNotEmpty()) {
                        val merged = localCapped.toMutableList()
                        val mergedNames = localCapped.mapTo(mutableSetOf()) { ArabicNormalizer.normalize(it.name) }
                        val toCache = mutableListOf<RealValhallaNavigator.SearchAddressResult>()
                        remotePois
                            .map { p -> p to HaversinePrecisionNavigator.calculateDistance(poiLat, poiLng, p.lat, p.lng) }
                            .sortedBy { it.second }
                            .forEach { (p, dist) ->
                                val normKey = ArabicNormalizer.normalize(p.name)
                                if (normKey.isNotBlank() && mergedNames.add(normKey)) {
                                    val (ic, col) = styleForKind(p.kind)
                                    merged.add(PoiCandidate(p.name, p.kind, ic, col, p.lat, p.lng, dist))
                                    toCache.add(
                                        RealValhallaNavigator.SearchAddressResult(
                                            displayName = "${p.name} (${p.kind})",
                                            shortName = p.name,
                                            latitude = p.lat,
                                            longitude = p.lng,
                                            type = "osm_poi",
                                            icon = ic
                                        )
                                    )
                                }
                            }
                        if (toCache.isNotEmpty()) {
                            OfflineYemenGazetteer.cacheOnlineResults(context.applicationContext, toCache)
                        }
                        val finalCapped = merged.sortedBy { it.distM }.take(totalCap)
                        withContext(Dispatchers.Main) {
                            osmPoisJson = toJsonArray(finalCapped)
                        }
                    }
                } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("MapViewportPoiLoader", ignoredErr) }
            }
        }
    }

    return osmPoisJson
}
