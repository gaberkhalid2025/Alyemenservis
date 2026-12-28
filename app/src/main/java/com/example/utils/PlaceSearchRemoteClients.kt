package com.example.utils

import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.cos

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

internal fun iconForCategory(cat: String): String = when {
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
