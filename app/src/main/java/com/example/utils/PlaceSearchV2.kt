package com.example.utils

import android.content.Context
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.cos

data class PlaceHit(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: String,
    val lat: Double,
    val lng: Double,
    val source: String,
    val distanceM: Double?,
    val score: Double = 0.0,
    val icon: String = "📍"
) {
    fun toSearchAddressResult(): RealValhallaNavigator.SearchAddressResult =
        RealValhallaNavigator.SearchAddressResult(
            displayName = if (subtitle.isNotBlank()) "$name — $subtitle" else name,
            shortName = name,
            latitude = lat,
            longitude = lng,
            type = source,
            icon = icon
        )
}

object QueryRewriter {
    fun expand(raw: String): List<String> {
        val q = raw.trim()
        if (q.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()
        out += q
        val nq = ArabicNormalizer.normalize(q)
        if (nq.isNotBlank()) out += nq
        DialectSynonyms.expand(q).forEach { if (it.isNotBlank()) out += it }
        return out.toList().take(8)
    }
}

object CategoryIntent {
    data class Tag(val osmKey: String, val osmVal: String, val label: String)

    private val MAP = listOf(
        listOf("جولة", "جوله", "دوار", "ميدان", "تقاطع") to Tag("junction", "roundabout", "جولة"),
        listOf("صالة", "صاله", "قاعة", "أفراح", "افراح", "أعراس", "اعراس") to Tag("amenity", "events_venue", "صالة أفراح"),
        listOf("مسجد", "جامع", "مصلى") to Tag("amenity", "place_of_worship", "مسجد"),
        listOf("مدرسة", "مدرسه", "مدارس", "ثانوية") to Tag("amenity", "school", "مدرسة"),
        listOf("جامعة", "جامعه", "كلية") to Tag("amenity", "university", "جامعة"),
        listOf("مستشفى", "مشفى", "عيادة", "عياده", "مستوصف", "طبي") to Tag("amenity", "hospital", "مستشفى"),
        listOf("صيدلية", "صيدليه", "دواء") to Tag("amenity", "pharmacy", "صيدلية"),
        listOf("محطة", "بنزين", "بترول", "ديزل", "غاز") to Tag("amenity", "fuel", "محطة وقود"),
        listOf("مطعم", "مندي", "مظبي", "كافتيريا", "بوفيه") to Tag("amenity", "restaurant", "مطعم"),
        listOf("صرافة", "صرافه", "بنك", "كريمي", "نجم", "حوالات") to Tag("amenity", "bank", "صرافة وبنك"),
        listOf("سوق", "مول", "مركز تجاري") to Tag("shop", "mall", "سوق ومول"),
        listOf("فندق", "لوقندة") to Tag("tourism", "hotel", "فندق"),
        listOf("شارع", "خط", "طريق", "جادة", "الدائري") to Tag("highway", "primary|secondary|tertiary|trunk|residential", "شارع")
    )

    fun detect(raw: String): Tag? {
        val n = ArabicNormalizer.normalize(raw)
        return MAP.firstOrNull { (keys, _) ->
            keys.any { k -> n.contains(ArabicNormalizer.normalize(k)) }
        }?.second
    }
}

object OverpassClient {
    private val URLS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter"
    )

    suspend fun search(query: String, lat: Double, lng: Double, radiusM: Int = 12_000): List<PlaceHit> {
        if (!LandmarkAddress.isValid(lat, lng)) return emptyList()
        val intent = CategoryIntent.detect(query)
        val ql = buildString {
            append("[out:json][timeout:8];(")
            if (intent != null) {
                if (intent.osmKey == "highway") {
                    append("""way["highway"~"${intent.osmVal}"]["name"](around:$radiusM,$lat,$lng);""")
                } else {
                    append("""nwr["${intent.osmKey}"="${intent.osmVal}"]["name"](around:$radiusM,$lat,$lng);""")
                }
            }
            val safe = query.replace("\"", "").replace("\\", "").trim()
            if (safe.length >= 2) {
                append("""nwr["name"~"$safe",i](around:$radiusM,$lat,$lng);""")
            }
            append(");out center 40;")
        }
        for (ep in URLS) {
            try {
                val url = "$ep?data=" + URLEncoder.encode(ql, "UTF-8")
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "AlYemenServicesApp/1.0 (Android)")
                    .build()
                TileHttp.client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) continue
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) continue
                    val elements = JSONObject(body).optJSONArray("elements") ?: continue
                    val out = ArrayList<PlaceHit>(elements.length())
                    for (i in 0 until elements.length()) {
                        val el = elements.optJSONObject(i) ?: continue
                        val tags = el.optJSONObject("tags") ?: continue
                        val name = tags.optString("name:ar").ifBlank { tags.optString("name") }
                        if (name.isBlank()) continue
                        val center = el.optJSONObject("center")
                        val pLat = center?.optDouble("lat") ?: el.optDouble("lat", Double.NaN)
                        val pLng = center?.optDouble("lon") ?: el.optDouble("lon", Double.NaN)
                        if (!LandmarkAddress.isValid(pLat, pLng)) continue
                        val cat = intent?.label ?: tags.optString("amenity")
                            .ifBlank { tags.optString("highway") }
                            .ifBlank { tags.optString("shop") }
                            .ifBlank { "معلم" }
                        val dist = HaversinePrecisionNavigator.calculateDistance(lat, lng, pLat, pLng)
                        out.add(
                            PlaceHit(
                                id = "ov_${el.optLong("id")}",
                                name = name,
                                subtitle = tags.optString("addr:street").ifBlank { cat },
                                category = cat,
                                lat = pLat,
                                lng = pLng,
                                source = "osm",
                                distanceM = dist,
                                icon = iconForCategory(cat)
                            )
                        )
                    }
                    return out
                }
            } catch (_: Throwable) {
                continue
            }
        }
        return emptyList()
    }
}

object Photon {
    fun search(query: String, lat: Double?, lng: Double?): List<PlaceHit> {
        return try {
            val q = URLEncoder.encode(query, "UTF-8")
            val bias = if (lat != null && lng != null && LandmarkAddress.isValid(lat, lng)) "&lat=$lat&lon=$lng" else ""
            val req = Request.Builder()
                .url("https://photon.komoot.io/api/?q=$q&limit=15&bbox=41.5,12.0,54.6,19.0$bias")
                .header("User-Agent", "AlYemenServicesApp/1.0 (Android)")
                .build()
            TileHttp.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val features = JSONObject(resp.body?.string().orEmpty()).optJSONArray("features") ?: return emptyList()
                val out = ArrayList<PlaceHit>(features.length())
                for (i in 0 until features.length()) {
                    val f = features.optJSONObject(i) ?: continue
                    val coords = f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                    if (coords.length() < 2) continue
                    val pLng = coords.optDouble(0, Double.NaN)
                    val pLat = coords.optDouble(1, Double.NaN)
                    if (!LandmarkAddress.isValid(pLat, pLng)) continue
                    val props = f.optJSONObject("properties") ?: continue
                    val name = props.optString("name").ifBlank { props.optString("street") }
                    if (name.isBlank()) continue
                    val sub = listOfNotNull(
                        props.optString("street").takeIf { it.isNotBlank() && it != name },
                        props.optString("district").takeIf { it.isNotBlank() },
                        props.optString("city").takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    val cat = props.optString("osm_value").ifBlank { "مكان" }
                    val dist = if (lat != null && lng != null && LandmarkAddress.isValid(lat, lng)) {
                        HaversinePrecisionNavigator.calculateDistance(lat, lng, pLat, pLng)
                    } else null
                    out.add(
                        PlaceHit(
                            id = "ph_$i",
                            name = name,
                            subtitle = sub,
                            category = cat,
                            lat = pLat,
                            lng = pLng,
                            source = "photon",
                            distanceM = dist,
                            icon = "📍"
                        )
                    )
                }
                out
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }
}

object NominatimV2 {
    fun search(query: String, lat: Double?, lng: Double?): List<PlaceHit> {
        return try {
            val q = URLEncoder.encode(query, "UTF-8")
            val viewbox = if (lat != null && lng != null && LandmarkAddress.isValid(lat, lng)) {
                val dLng = 0.4 / cos(Math.toRadians(lat)).coerceAtLeast(0.1)
                val dLat = 0.4
                "&viewbox=" + String.format(Locale.US, "%.4f,%.4f,%.4f,%.4f", lng - dLng, lat + dLat, lng + dLng, lat - dLat)
            } else ""
            val req = Request.Builder()
                .url("https://nominatim.openstreetmap.org/search?q=$q&format=jsonv2&countrycodes=ye&limit=15&accept-language=ar&addressdetails=1$viewbox")
                .header("User-Agent", "AlYemenServicesApp/1.0 (Android)")
                .build()
            TileHttp.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val arr = org.json.JSONArray(resp.body?.string().orEmpty())
                val out = ArrayList<PlaceHit>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val pLat = o.optString("lat").toDoubleOrNull() ?: continue
                    val pLng = o.optString("lon").toDoubleOrNull() ?: continue
                    if (!LandmarkAddress.isValid(pLat, pLng)) continue
                    val display = o.optString("display_name")
                    val shortName = o.optString("name").ifBlank { display.substringBefore(",").trim() }
                    if (shortName.isBlank()) continue
                    val dist = if (lat != null && lng != null && LandmarkAddress.isValid(lat, lng)) {
                        HaversinePrecisionNavigator.calculateDistance(lat, lng, pLat, pLng)
                    } else null
                    out.add(
                        PlaceHit(
                            id = "nom_${o.optLong("osm_id", i.toLong())}",
                            name = shortName,
                            subtitle = display.substringAfter(",", "").trim(),
                            category = o.optString("type").ifBlank { "عنوان" },
                            lat = pLat,
                            lng = pLng,
                            source = "nominatim",
                            distanceM = dist,
                            icon = "🗺️"
                        )
                    )
                }
                out
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }
}

private fun iconForCategory(cat: String): String = when {
    cat.contains("مسجد") || cat.contains("جامع") -> "🕌"
    cat.contains("صالة") || cat.contains("قاعة") -> "💒"
    cat.contains("مدرسة") || cat.contains("جامعة") -> "🏫"
    cat.contains("مستشفى") || cat.contains("عيادة") -> "🏥"
    cat.contains("صيدلية") -> "💊"
    cat.contains("مطعم") -> "🍴"
    cat.contains("صراف") || cat.contains("بنك") -> "🏦"
    cat.contains("سوق") || cat.contains("مول") -> "🛒"
    cat.contains("جولة") || cat.contains("دوار") -> "🔄"
    cat.contains("فندق") -> "🏨"
    cat.contains("وقود") -> "⛽"
    else -> "📍"
}

object PlaceSearchV2 {
    fun search(
        query: String,
        userLat: Double?,
        userLng: Double?,
        providers: List<ProviderEntity>,
        stores: List<StoreEntity>,
        properties: List<PropertyEntity> = emptyList(),
        context: Context? = null
    ): Flow<List<PlaceHit>> = channelFlow {
        val refLat = if (userLat != null && userLng != null && LandmarkAddress.isValid(userLat, userLng)) userLat else NavConfig.DEFAULT_YEMEN_LAT
        val refLng = if (userLat != null && userLng != null && LandmarkAddress.isValid(userLat, userLng)) userLng else NavConfig.DEFAULT_YEMEN_LNG
        val terms = QueryRewriter.expand(query)
        val nq = ArabicNormalizer.normalize(query)

        val local = mutableListOf<PlaceHit>()
        val acc = ArrayList<PlaceHit>()
        fun emitRanked(extra: List<PlaceHit>) {
            acc += extra
            trySend(dedupeAndRank(acc, terms, userLat, userLng))
        }

        // إحداثيات مباشرة أو Plus Code
        OfflineYemenGazetteer.parseCoordinates(query)?.let { (la, lo) ->
            local += PlaceHit(
                id = "coords",
                name = String.format(Locale.US, "%.5f, %.5f", la, lo),
                subtitle = "إحداثيات مباشرة (${OpenLocationCodeUtil.encode(la, lo)})",
                category = "إحداثيات",
                lat = la,
                lng = lo,
                source = "coordinates",
                distanceM = distOrNull(userLat, userLng, la, lo),
                icon = "🧭"
            )
        }
        OpenLocationCodeUtil.decode(query.trim())?.let { (la, lo) ->
            local += PlaceHit(
                id = "plus_code",
                name = query.trim().uppercase(Locale.US),
                subtitle = "رمز الموقع الرقمي",
                category = "رمز موقع",
                lat = la,
                lng = lo,
                source = "plus_code",
                distanceM = distOrNull(userLat, userLng, la, lo),
                icon = "🔢"
            )
        }

        // بيانات التطبيق المحلية (المزودين + المتاجر + العقارات + المعالم المحفوظة + المعالم المخصصة + القاموس اليمني)
        providers.asSequence()
            .filter { LandmarkAddress.isValid(it.latitude, it.longitude) && matchesAny(terms, "${it.name} ${it.area} ${it.profession} ${it.specialization}") }
            .take(10)
            .forEach { p ->
                local += PlaceHit(
                    id = "prov_${p.id}",
                    name = p.name,
                    subtitle = "${p.profession} · ${p.area}",
                    category = p.profession,
                    lat = p.latitude,
                    lng = p.longitude,
                    source = "provider",
                    distanceM = distOrNull(userLat, userLng, p.latitude, p.longitude),
                    icon = "👷"
                )
            }

        stores.asSequence()
            .filter { LandmarkAddress.isValid(it.latitude, it.longitude) && matchesAny(terms, "${it.name} ${it.localNeighborhood} ${it.cityId} ${it.categoryId} ${it.description}") }
            .take(10)
            .forEach { s ->
                local += PlaceHit(
                    id = "store_${s.id}",
                    name = s.name,
                    subtitle = s.localNeighborhood.ifBlank { s.cityId },
                    category = s.categoryId.ifBlank { "متجر" },
                    lat = s.latitude,
                    lng = s.longitude,
                    source = "store",
                    distanceM = distOrNull(userLat, userLng, s.latitude, s.longitude),
                    icon = "🏪"
                )
            }

        properties.asSequence()
            .filter { !it.isDeleted && LandmarkAddress.isValid(it.latitude, it.longitude) && matchesAny(terms, "${it.title} ${it.localNeighborhood} ${it.cityId} ${it.propertyType}") }
            .take(8)
            .forEach { pr ->
                local += PlaceHit(
                    id = "prop_${pr.id}",
                    name = pr.title,
                    subtitle = pr.localNeighborhood.ifBlank { pr.cityId },
                    category = pr.propertyType.ifBlank { "عقار" },
                    lat = pr.latitude,
                    lng = pr.longitude,
                    source = "property",
                    distanceM = distOrNull(userLat, userLng, pr.latitude, pr.longitude),
                    icon = "🏠"
                )
            }

        if (context != null) {
            runCatching {
                LandmarkAddressStore(context.applicationContext).getAll()
                    .filter { matchesAny(terms, "${it.label} ${it.landmarkName} ${it.description}") }
                    .take(6)
                    .forEach { addr ->
                        local += PlaceHit(
                            id = "saved_${addr.id}",
                            name = addr.label,
                            subtitle = addr.describe(),
                            category = "عنوان محفوظ",
                            lat = addr.pointLat,
                            lng = addr.pointLng,
                            source = "saved_landmark",
                            distanceM = distOrNull(userLat, userLng, addr.pointLat, addr.pointLng),
                            icon = "🏠"
                        )
                    }
            }
            CustomLandmarkStore.search(context.applicationContext, query).forEach { res ->
                local += PlaceHit(
                    id = "custom_${res.shortName}_${res.latitude}",
                    name = res.shortName,
                    subtitle = res.displayName,
                    category = "معلم مخصص",
                    lat = res.latitude,
                    lng = res.longitude,
                    source = "custom",
                    distanceM = distOrNull(userLat, userLng, res.latitude, res.longitude),
                    icon = res.icon
                )
            }
            OfflineYemenGazetteer.searchCachedOnlineResults(context.applicationContext, query).forEach { res ->
                local += PlaceHit(
                    id = "cache_${res.shortName}_${res.latitude}",
                    name = res.shortName,
                    subtitle = res.displayName,
                    category = res.type,
                    lat = res.latitude,
                    lng = res.longitude,
                    source = "cached",
                    distanceM = distOrNull(userLat, userLng, res.latitude, res.longitude),
                    icon = res.icon
                )
            }
        }

        OfflineYemenGazetteer.search(query, refLat, refLng, limit = 25).forEach { res ->
            local += PlaceHit(
                id = "gaz_${res.shortName}_${res.latitude}",
                name = res.shortName,
                subtitle = res.displayName,
                category = res.type,
                lat = res.latitude,
                lng = res.longitude,
                source = "gazetteer",
                distanceM = distOrNull(userLat, userLng, res.latitude, res.longitude),
                icon = res.icon
            )
        }

        emitRanked(local)

        val onlineOk = context == null || com.example.NetworkUtils.hasInternetTransport(context)
        if (nq.length >= 2 && onlineOk) {
            coroutineScope {
                val overpassJob = async(Dispatchers.IO) {
                    withTimeoutOrNull(4_500L) { OverpassClient.search(query, refLat, refLng) } ?: emptyList()
                }
                val photonJob = async(Dispatchers.IO) {
                    withTimeoutOrNull(4_000L) { Photon.search(terms.firstOrNull() ?: query, userLat, userLng) } ?: emptyList()
                }
                val nomJob = async(Dispatchers.IO) {
                    withTimeoutOrNull(4_000L) { NominatimV2.search(terms.firstOrNull() ?: query, userLat, userLng) } ?: emptyList()
                }
                val ov = overpassJob.await()
                if (ov.isNotEmpty()) emitRanked(ov)
                val ph = photonJob.await()
                if (ph.isNotEmpty()) emitRanked(ph)
                val nm = nomJob.await()
                if (nm.isNotEmpty()) emitRanked(nm)
            }
        }
    }

    private fun distOrNull(lat1: Double?, lng1: Double?, lat2: Double, lng2: Double): Double? =
        if (lat1 != null && lng1 != null && LandmarkAddress.isValid(lat1, lng1)) {
            HaversinePrecisionNavigator.calculateDistance(lat1, lng1, lat2, lng2)
        } else null

    private fun matchesAny(terms: List<String>, haystack: String): Boolean {
        val norm = ArabicNormalizer.normalize(haystack)
        if (norm.isBlank()) return false
        return terms.any { t ->
            t.length >= 2 && (norm.contains(t) || ArabicNormalizer.normalize(t).split(" ").filter { it.length >= 2 }.all { norm.contains(it) })
        }
    }

    private fun dedupeAndRank(
        raw: List<PlaceHit>,
        terms: List<String>,
        uLat: Double?,
        uLng: Double?
    ): List<PlaceHit> {
        val out = ArrayList<PlaceHit>(raw.size)
        for (h in raw) {
            val dup = out.any {
                ArabicNormalizer.normalize(it.name) == ArabicNormalizer.normalize(h.name) &&
                    HaversinePrecisionNavigator.calculateDistance(it.lat, it.lng, h.lat, h.lng) < 50.0
            }
            if (!dup) out += h.copy(score = score(h, terms, uLat, uLng))
        }
        return out.sortedByDescending { it.score }.take(35)
    }

    private fun score(h: PlaceHit, terms: List<String>, uLat: Double?, uLng: Double?): Double {
        val normName = ArabicNormalizer.normalize(h.name)
        val q0 = ArabicNormalizer.normalize(terms.firstOrNull().orEmpty())
        val textScore = when {
            normName == q0 -> 100.0
            normName.startsWith(q0) -> 75.0
            terms.any { normName.contains(ArabicNormalizer.normalize(it)) } -> 55.0
            else -> 25.0
        }
        val distBonus = if (uLat != null && uLng != null && LandmarkAddress.isValid(uLat, uLng)) {
            val dKm = HaversinePrecisionNavigator.calculateDistance(uLat, uLng, h.lat, h.lng) / 1000.0
            40.0 / (1.0 + dKm)
        } else 0.0
        val sourceBonus = when (h.source) {
            "coordinates", "plus_code", "saved_landmark", "custom" -> 18.0
            "provider", "store", "property" -> 12.0
            "osm", "photon", "nominatim" -> 8.0
            else -> 2.0
        }
        return textScore + distBonus + sourceBonus
    }
}
