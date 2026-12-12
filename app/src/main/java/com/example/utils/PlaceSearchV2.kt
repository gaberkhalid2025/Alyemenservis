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
    private val STOP_WORDS = setOf(
        "مكتب", "مركز", "قسم", "مستشفى", "مشفى", "عيادة", "مستوصف",
        "مدرسة", "مدرسه", "معهد", "كلية", "كليه", "جامعة", "جامعه",
        "مسجد", "جامع", "مصلى", "جولة", "جوله", "دوار", "ميدان",
        "شارع", "طريق", "خط", "صالة", "صاله", "قاعة", "قاعه",
        "حديقة", "حديقه", "منتزه", "فندق", "بنك", "مصرف", "صرافة", "صرافه",
        "محطة", "محطه", "شرطة", "شرطه", "بريد", "سوق", "مول", "في", "من", "على"
    )

    fun expand(raw: String): List<String> {
        val q = raw.trim()
        if (q.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()
        out += q
        val nq = ArabicNormalizer.normalize(q)
        if (nq.isNotBlank()) {
            out += nq
            val alStripped = nq.split(Regex("\\s+")).map { tok ->
                if (tok.startsWith("ال") && tok.length >= 4) tok.substring(2) else tok
            }.joinToString(" ").trim()
            if (alStripped.length >= 2 && alStripped != nq) {
                out += alStripped
            }
        }
        DialectSynonyms.expand(q).forEach { if (it.isNotBlank()) out += it }
        val distinctive = extractDistinctiveTerm(q)
        if (distinctive.length >= 2) {
            out += distinctive
            val dNorm = ArabicNormalizer.normalize(distinctive)
            if (dNorm.startsWith("ال") && dNorm.length >= 4) {
                out += dNorm.substring(2)
            }
        }
        return out.toList().take(12)
    }

    fun extractDistinctiveTerm(raw: String): String {
        val tokens = raw.trim()
            .replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        if (tokens.size <= 1) return ""
        val remaining = tokens.filter { t ->
            val nt = ArabicNormalizer.normalize(t)
            nt.length >= 2 && nt !in STOP_WORDS
        }
        return remaining.joinToString(" ").trim()
    }
}

object CategoryIntent {
    data class Tag(val osmKey: String, val osmVal: String, val label: String, val isRegex: Boolean = false)

    private val MAP = listOf(
        listOf("بريد", "مكتب بريد", "بوسطة", "بوسطه", "بوستة") to Tag("amenity", "post_office", "مكتب بريد"),
        listOf("شرطة", "شرطه", "قسم شرطة", "مركز شرطة", "امن", "أمن", "نجدة", "نجده", "مرور") to Tag("amenity", "police", "قسم شرطة"),
        listOf("جولة", "جوله", "دوار", "ميدان", "تقاطع") to Tag("junction", "roundabout", "جولة"),
        listOf("صالة", "صاله", "قاعة", "أفراح", "افراح", "أعراس", "اعراس", "مناسبات") to Tag("amenity", "events_venue|community_centre|conference_centre", "صالة أفراح", true),
        listOf("مسجد", "جامع", "مصلى") to Tag("amenity", "place_of_worship", "مسجد"),
        listOf("مدرسة", "مدرسه", "مدارس", "ثانوية", "ثانويه", "أساسية", "اساسيه", "ابتدائية", "معهد", "روضة", "روضه") to Tag("amenity", "school|kindergarten|college", "مدرسة", true),
        listOf("جامعة", "جامعه", "كلية", "كليه") to Tag("amenity", "university|college", "جامعة", true),
        listOf("مستشفى", "مشفى", "عيادة", "عياده", "مستوصف", "مركز صحي", "طبي", "صحي") to Tag("amenity", "hospital|clinic|doctors", "مستشفى وعيادة", true),
        listOf("صيدلية", "صيدليه", "دواء") to Tag("amenity", "pharmacy", "صيدلية"),
        listOf("محطة", "محطه", "بنزين", "بترول", "ديزل", "غاز") to Tag("amenity", "fuel", "محطة وقود"),
        listOf("مطعم", "مندي", "مظبي", "كافتيريا", "بوفيه", "كافيه", "مقهى") to Tag("amenity", "restaurant|fast_food|cafe", "مطعم", true),
        listOf("صرافة", "صرافه", "بنك", "مصرف", "كريمي", "نجم", "حوالات") to Tag("amenity", "bank|atm", "صرافة وبنك", true),
        listOf("حديقة", "حديقه", "منتزه", "متنزه") to Tag("leisure", "park|garden", "حديقة", true),
        listOf("سوق", "مول", "مركز تجاري", "سوبرماركت", "متجر") to Tag("shop", "mall|supermarket|department_store", "سوق ومول", true),
        listOf("فندق", "لوقندة", "أجنحة", "اجنحه") to Tag("tourism", "hotel|guest_house|motel", "فندق", true),
        listOf("شارع", "خط", "طريق", "جادة", "الدائري", "الستين", "الخمسين", "السبعين") to Tag("highway", "motorway|trunk|primary|secondary|tertiary|unclassified|residential", "شارع", true)
    )

    fun detect(raw: String): Tag? {
        val n = ArabicNormalizer.normalize(raw)
        return MAP.firstOrNull { (keys, _) ->
            keys.any { k -> n.contains(ArabicNormalizer.normalize(k)) }
        }?.second
    }
}

private fun toFuzzyArabicRegex(clean: String): String {
    val stripped = clean
        .replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
        .replace("\\", "")
        .replace("\"", "")
        .replace(Regex("[.*+?^\${}()|\\[\\]]"), "")
        .trim()
    val sb = StringBuilder(stripped.length * 4)
    for (ch in stripped) {
        when (ch) {
            'ا', 'أ', 'إ', 'آ', 'ٱ' -> sb.append("[اأإآٱ]")
            'ه', 'ة' -> sb.append("[هة]")
            'ي', 'ى', 'ئ' -> sb.append("[يىئ]")
            'و', 'ؤ' -> sb.append("[وؤ]")
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

object OverpassClient {
    private val URLS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter"
    )
    private const val YEMEN_BBOX = "12.0,41.5,19.0,54.6"

    private fun tagClause(tag: CategoryIntent.Tag): String = if (tag.isRegex) {
        """["${tag.osmKey}"~"^(${tag.osmVal})$"]"""
    } else {
        """["${tag.osmKey}"="${tag.osmVal}"]"""
    }

    suspend fun search(query: String, lat: Double, lng: Double, radiusM: Int = 30_000): List<PlaceHit> {
        if (!LandmarkAddress.isValid(lat, lng)) return emptyList()
        val intent = CategoryIntent.detect(query)
        val safeRegex = toFuzzyArabicRegex(query)
        val distTerm = QueryRewriter.extractDistinctiveTerm(query)
        val distRegex = if (distTerm.length >= 2) toFuzzyArabicRegex(distTerm) else ""

        val localQl = buildString {
            append("[out:json][timeout:12];(")
            if (safeRegex.length >= 2) {
                append("""nwr["name"~"$safeRegex",i](around:$radiusM,$lat,$lng);""")
                append("""nwr["name:ar"~"$safeRegex",i](around:$radiusM,$lat,$lng);""")
                append("""nwr["alt_name"~"$safeRegex",i](around:$radiusM,$lat,$lng);""")
                append("""nwr["official_name"~"$safeRegex",i](around:$radiusM,$lat,$lng);""")
                append("""nwr["addr:street"~"$safeRegex",i](around:$radiusM,$lat,$lng);""")
            }
            if (intent != null) {
                val tc = tagClause(intent)
                if (distRegex.length >= 2) {
                    append("""nwr$tc["name"~"$distRegex",i](around:$radiusM,$lat,$lng);""")
                    append("""nwr["name"~"$distRegex",i](around:$radiusM,$lat,$lng);""")
                }
                if (intent.osmKey == "highway") {
                    append("""way["highway"~"${intent.osmVal}"]["name"](around:${radiusM.coerceAtMost(15_000)},$lat,$lng);""")
                } else {
                    append("""nwr$tc["name"](around:$radiusM,$lat,$lng);""")
                }
            }
            append(");out center 50;")
        }

        val localHits = executeQuery(localQl, lat, lng, intent)
        if (localHits.size >= 2 || (safeRegex.length < 2 && distRegex.length < 2)) {
            return localHits
        }

        // بحث شامل على مستوى الجمهورية اليمنية إذا لم تكفِ نتائج المحيط القريب
        val activeRegex = if (distRegex.length >= 3 && intent != null) distRegex else safeRegex
        val yemenQl = buildString {
            append("[out:json][timeout:12];(")
            if (activeRegex.length >= 2) {
                append("""nwr["name"~"$activeRegex",i]($YEMEN_BBOX);""")
                append("""nwr["name:ar"~"$activeRegex",i]($YEMEN_BBOX);""")
            }
            if (intent != null && distRegex.length >= 2) {
                append("""nwr${tagClause(intent)}["name"~"$distRegex",i]($YEMEN_BBOX);""")
            }
            append(");out center 30;")
        }
        val yemenHits = executeQuery(yemenQl, lat, lng, intent)
        return (localHits + yemenHits)
    }

    private fun executeQuery(
        ql: String,
        lat: Double,
        lng: Double,
        intent: CategoryIntent.Tag?
    ): List<PlaceHit> {
        for (ep in URLS) {
            try {
                val formBody = okhttp3.FormBody.Builder().add("data", ql).build()
                val req = Request.Builder()
                    .url(ep)
                    .header("User-Agent", "AlYemenServicesApp/1.0 (Android)")
                    .post(formBody)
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
                        val name = tags.optString("name:ar")
                            .ifBlank { tags.optString("name") }
                            .ifBlank { tags.optString("alt_name") }
                        if (name.isBlank()) continue
                        val center = el.optJSONObject("center")
                        val pLat = center?.optDouble("lat") ?: el.optDouble("lat", Double.NaN)
                        val pLng = center?.optDouble("lon") ?: el.optDouble("lon", Double.NaN)
                        if (!LandmarkAddress.isValid(pLat, pLng)) continue
                        val cat = classifyOverpassTag(tags, intent)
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

    private fun classifyOverpassTag(tags: JSONObject, intent: CategoryIntent.Tag?): String {
        val amenity = tags.optString("amenity")
        val highway = tags.optString("highway")
        val junction = tags.optString("junction")
        val leisure = tags.optString("leisure")
        val shop = tags.optString("shop")
        val tourism = tags.optString("tourism")
        return when {
            amenity == "post_office" -> "مكتب بريد"
            amenity == "police" -> "قسم شرطة"
            junction == "roundabout" -> "جولة"
            amenity == "place_of_worship" -> "مسجد"
            amenity in listOf("school", "kindergarten") -> "مدرسة"
            amenity in listOf("university", "college") -> "جامعة"
            amenity in listOf("hospital", "clinic", "doctors") -> "مستشفى وعيادة"
            amenity == "pharmacy" -> "صيدلية"
            amenity == "fuel" -> "محطة وقود"
            amenity in listOf("bank", "atm") -> "صرافة وبنك"
            amenity in listOf("restaurant", "fast_food", "cafe") -> "مطعم"
            leisure in listOf("park", "garden") -> "حديقة"
            tourism in listOf("hotel", "guest_house", "motel") -> "فندق"
            highway.isNotBlank() && amenity.isBlank() -> "شارع"
            shop.isNotBlank() -> "سوق ومول"
            else -> intent?.label ?: amenity.ifBlank { "معلم" }
        }
    }
}

object Photon {
    fun search(query: String, lat: Double?, lng: Double?): List<PlaceHit> {
        val hasValidYemenRef = lat != null && lng != null && LandmarkAddress.isValid(lat, lng) && PlaceSearchV2.inYemenBounds(lat, lng)
        val variants = buildList {
            add(query)
            val dist = QueryRewriter.extractDistinctiveTerm(query)
            if (dist.length >= 2 && dist != query) add(dist)
        }
        for (variant in variants) {
            val hits = executeSingle(variant, if (hasValidYemenRef) lat else null, if (hasValidYemenRef) lng else null)
            if (hits.isNotEmpty()) return hits
        }
        return emptyList()
    }

    private fun executeSingle(query: String, lat: Double?, lng: Double?): List<PlaceHit> {
        return try {
            val q = URLEncoder.encode(query, "UTF-8")
            val bias = if (lat != null && lng != null && LandmarkAddress.isValid(lat, lng)) "&lat=$lat&lon=$lng" else ""
            val req = Request.Builder()
                .url("https://photon.komoot.io/api/?q=$q&limit=18&bbox=41.5,12.0,54.6,19.0$bias")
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
                            icon = iconForCategory(cat)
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
        val hasValidYemenRef = lat != null && lng != null && LandmarkAddress.isValid(lat, lng) && PlaceSearchV2.inYemenBounds(lat, lng)
        val variants = buildList {
            add(query)
            val norm = ArabicNormalizer.normalize(query)
            if (norm.isNotBlank() && norm != query) add(norm)
            val dist = QueryRewriter.extractDistinctiveTerm(query)
            if (dist.length >= 2 && dist != query) add(dist)
        }
        val collected = mutableListOf<PlaceHit>()
        for (variant in variants) {
            val hits = executeSingle(variant, if (hasValidYemenRef) lat else null, if (hasValidYemenRef) lng else null, lat, lng)
            if (hits.isNotEmpty()) {
                collected += hits
                if (collected.size >= 2) return collected
                break
            }
        }
        if (collected.size < 2 && hasValidYemenRef) {
            val wideQuery = variants.first()
            val wideHits = executeSingle(wideQuery, null, null, lat, lng)
            if (wideHits.isNotEmpty()) {
                collected += wideHits
            }
        }
        return collected
    }

    private fun executeSingle(
        query: String,
        vbLat: Double?,
        vbLng: Double?,
        refLat: Double? = vbLat,
        refLng: Double? = vbLng
    ): List<PlaceHit> {
        return try {
            val q = URLEncoder.encode(query, "UTF-8")
            val viewbox = if (vbLat != null && vbLng != null && LandmarkAddress.isValid(vbLat, vbLng)) {
                val dLng = 0.4 / cos(Math.toRadians(vbLat)).coerceAtLeast(0.1)
                val dLat = 0.4
                "&viewbox=" + String.format(Locale.US, "%.4f,%.4f,%.4f,%.4f", vbLng - dLng, vbLat + dLat, vbLng + dLng, vbLat - dLat)
            } else ""
            val req = Request.Builder()
                .url("https://nominatim.openstreetmap.org/search?q=$q&format=jsonv2&countrycodes=ye&limit=18&accept-language=ar&addressdetails=1$viewbox")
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
                    val cat = o.optString("type").ifBlank { "عنوان" }
                    val dist = if (refLat != null && refLng != null && LandmarkAddress.isValid(refLat, refLng)) {
                        HaversinePrecisionNavigator.calculateDistance(refLat, refLng, pLat, pLng)
                    } else null
                    out.add(
                        PlaceHit(
                            id = "nom_${o.optLong("osm_id", i.toLong())}",
                            name = shortName,
                            subtitle = display.substringAfter(",", "").trim(),
                            category = cat,
                            lat = pLat,
                            lng = pLng,
                            source = "nominatim",
                            distanceM = dist,
                            icon = iconForCategory(cat)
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
    cat.contains("بريد") || cat.contains("post_office") -> "📮"
    cat.contains("شرطة") || cat.contains("شرطه") || cat.contains("police") -> "🚓"
    cat.contains("حديقة") || cat.contains("حديقه") || cat.contains("park") -> "🌳"
    cat.contains("مسجد") || cat.contains("جامع") || cat.contains("worship") -> "🕌"
    cat.contains("صالة") || cat.contains("قاعة") || cat.contains("events") -> "💒"
    cat.contains("مدرسة") || cat.contains("مدرسه") || cat.contains("جامعة") || cat.contains("school") || cat.contains("university") -> "🏫"
    cat.contains("مستشفى") || cat.contains("عيادة") || cat.contains("hospital") || cat.contains("clinic") -> "🏥"
    cat.contains("صيدلية") || cat.contains("pharmacy") -> "💊"
    cat.contains("مطعم") || cat.contains("restaurant") || cat.contains("cafe") -> "🍴"
    cat.contains("صراف") || cat.contains("بنك") || cat.contains("bank") -> "🏦"
    cat.contains("سوق") || cat.contains("مول") || cat.contains("mall") -> "🛒"
    cat.contains("جولة") || cat.contains("دوار") || cat.contains("roundabout") -> "🔄"
    cat.contains("شارع") || cat.contains("طريق") || cat.contains("highway") || cat.contains("residential") -> "🛣️"
    cat.contains("فندق") || cat.contains("hotel") -> "🏨"
    cat.contains("وقود") || cat.contains("fuel") -> "⛽"
    else -> "📍"
}

object PlaceSearchV2 {
    fun inYemenBounds(lat: Double, lng: Double): Boolean =
        lat in 11.8..19.2 && lng in 41.5..54.7

    fun search(
        query: String,
        userLat: Double?,
        userLng: Double?,
        providers: List<ProviderEntity>,
        stores: List<StoreEntity>,
        properties: List<PropertyEntity> = emptyList(),
        context: Context? = null,
        selectedCity: String = "الكل"
    ): Flow<List<PlaceHit>> = channelFlow {
        val gpsInYemen = userLat != null && userLng != null &&
            LandmarkAddress.isValid(userLat, userLng) &&
            inYemenBounds(userLat, userLng)
        val explicitCity = com.example.ui.screens.map.utils.OfflineMapManager.findCity(query)
        val selectedCityCoords = if (selectedCity != "الكل") {
            com.example.ui.screens.map.utils.OfflineMapManager.findCity(selectedCity)
        } else null
        val refLat = when {
            explicitCity != null -> explicitCity.latitude
            gpsInYemen && userLat != null -> userLat
            selectedCityCoords != null -> selectedCityCoords.latitude
            else -> NavConfig.DEFAULT_YEMEN_LAT
        }
        val refLng = when {
            explicitCity != null -> explicitCity.longitude
            gpsInYemen && userLng != null -> userLng
            selectedCityCoords != null -> selectedCityCoords.longitude
            else -> NavConfig.DEFAULT_YEMEN_LNG
        }
        val effectiveUserLat = if (gpsInYemen) userLat else null
        val effectiveUserLng = if (gpsInYemen) userLng else null

        val terms = QueryRewriter.expand(query)
        val nq = ArabicNormalizer.normalize(query)

        val local = mutableListOf<PlaceHit>()
        val acc = ArrayList<PlaceHit>()
        fun emitRanked(extra: List<PlaceHit>) {
            acc += extra
            trySend(dedupeAndRank(acc, terms, effectiveUserLat, effectiveUserLng))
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
                distanceM = distOrNull(effectiveUserLat, effectiveUserLng, la, lo),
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
                distanceM = distOrNull(effectiveUserLat, effectiveUserLng, la, lo),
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
                    distanceM = distOrNull(effectiveUserLat, effectiveUserLng, p.latitude, p.longitude),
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
                    distanceM = distOrNull(effectiveUserLat, effectiveUserLng, s.latitude, s.longitude),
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
                    distanceM = distOrNull(effectiveUserLat, effectiveUserLng, pr.latitude, pr.longitude),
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
                            distanceM = distOrNull(effectiveUserLat, effectiveUserLng, addr.pointLat, addr.pointLng),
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
                    distanceM = distOrNull(effectiveUserLat, effectiveUserLng, res.latitude, res.longitude),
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
                    distanceM = distOrNull(effectiveUserLat, effectiveUserLng, res.latitude, res.longitude),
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
                distanceM = distOrNull(effectiveUserLat, effectiveUserLng, res.latitude, res.longitude),
                icon = res.icon
            )
        }

        emitRanked(local)

        val onlineOk = context == null || com.example.NetworkUtils.hasInternetTransport(context)
        if (nq.length >= 2 && onlineOk) {
            coroutineScope {
                val overpassJob = async(Dispatchers.IO) {
                    withTimeoutOrNull(10_000L) { OverpassClient.search(query, refLat, refLng) } ?: emptyList()
                }
                val photonJob = async(Dispatchers.IO) {
                    withTimeoutOrNull(7_000L) { Photon.search(query, refLat, refLng) } ?: emptyList()
                }
                val nomJob = async(Dispatchers.IO) {
                    withTimeoutOrNull(7_000L) { NominatimV2.search(query, refLat, refLng) } ?: emptyList()
                }
                val allOnline = mutableListOf<PlaceHit>()
                val ov = overpassJob.await()
                if (ov.isNotEmpty()) {
                    allOnline += ov
                    emitRanked(ov)
                }
                val ph = photonJob.await()
                if (ph.isNotEmpty()) {
                    allOnline += ph
                    emitRanked(ph)
                }
                val nm = nomJob.await()
                if (nm.isNotEmpty()) {
                    allOnline += nm
                    emitRanked(nm)
                }
                if (context != null && allOnline.isNotEmpty()) {
                    runCatching {
                        OfflineYemenGazetteer.cacheOnlineResults(
                            context.applicationContext,
                            allOnline.take(40).map { it.toSearchAddressResult() }
                        )
                    }
                }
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
