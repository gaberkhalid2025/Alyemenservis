package com.example.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class LandmarkCandidate(val name: String, val lat: Double, val lng: Double, val kind: String, val distanceM: Double)

object LandmarkFinder {
    @Volatile var lastError: String? = null
    private val cache = ConcurrentHashMap<String, Pair<Long, List<LandmarkCandidate>>>()
    private val viewportMutex = Mutex()
    private val searchMutex = Mutex()
    private val ENDPOINTS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter"
    )
    private var endpointIdx = 0

    suspend fun nearby(lat: Double, lng: Double, radiusM: Int = 1200): List<LandmarkCandidate> = withContext(Dispatchers.IO) {
        lastError = null
        if (!LandmarkAddress.isValid(lat, lng)) return@withContext emptyList()
        val key = String.format(Locale.US, "%.3f_%.3f_%d", lat, lng, radiusM)
        cache[key]?.let { (t, v) -> if (System.currentTimeMillis() - t < 5 * 60_000L) return@withContext v }

        val la = String.format(Locale.US, "%.6f", lat)
        val lo = String.format(Locale.US, "%.6f", lng)
        val q = "[out:json][timeout:15];(" +
            "nwr(around:$radiusM,$la,$lo)[\"amenity\"~\"^(place_of_worship|school|marketplace|hospital|pharmacy|bank|fuel|restaurant|cafe)\$\"][\"name\"];" +
            "nwr(around:$radiusM,$la,$lo)[\"tourism\"~\"^(hotel|guest_house|motel)\$\"][\"name\"];" +
            "nwr(around:$radiusM,$la,$lo)[\"junction\"=\"roundabout\"][\"name\"];" +
            "way(around:$radiusM,$la,$lo)[\"highway\"~\"^(primary|secondary|tertiary|residential|trunk)\$\"][\"name\"];" +
            ");out center 45;"

        val result = postOverpass(q, lat, lng) { tags ->
            when {
                tags.optString("tourism") in listOf("hotel", "guest_house", "motel") -> "فندق"
                tags.optString("junction") == "roundabout" -> "جولة"
                tags.has("highway") && !tags.has("amenity") -> "شارع"
                else -> when (tags.optString("amenity")) {
                    "place_of_worship" -> if (tags.optString("religion") == "muslim" || tags.optString("religion").isBlank()) "مسجد" else "دار عبادة"
                    "school" -> "مدرسة"
                    "marketplace" -> "سوق"
                    "hospital" -> "مستشفى"
                    "pharmacy" -> "صيدلية"
                    "bank" -> "بنك"
                    "fuel" -> "محطة وقود"
                    "restaurant", "cafe" -> "مطعم"
                    else -> "معلم"
                }
            }
        }
        if (result.isNotEmpty()) {
            cache[key] = System.currentTimeMillis() to result
        }
        result
    }

    /**
     * يجلب أقرب المعالم (مساجد، فنادق، شوارع، جولات، محطات) أونلاين مع دمج تلقائي للمعالم المضافة محلياً
     * وقاعدة البيانات الأوفلاين حتى لا يفشل أبداً عند انقطاع الإنترنت.
     */
    suspend fun nearbyWithOfflineFallback(
        context: android.content.Context,
        lat: Double,
        lng: Double,
        radiusM: Int = 1500
    ): List<LandmarkCandidate> = withContext(Dispatchers.IO) {
        if (!LandmarkAddress.isValid(lat, lng)) return@withContext emptyList()
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val net = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(net)
        val hasNet = caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        val remote = if (hasNet) nearby(lat, lng, radiusM) else emptyList()
        val custom = CustomLandmarkStore.nearby(context, lat, lng, maxDistanceM = 15_000.0)
        val gazSource = if (NavConfig.USE_HANDWRITTEN_GAZETTEER) OfflineYemenGazetteer.PLACES else OfflineYemenGazetteer.VERIFIED_HUBS
        val offlineGaz = gazSource.mapNotNull { p ->
            val d = HaversinePrecisionNavigator.calculateDistance(lat, lng, p.latitude, p.longitude)
            if (d <= 20_000.0) LandmarkCandidate(p.name, p.latitude, p.longitude, p.category, d) else null
        }

        val combined = (custom + remote + offlineGaz)
            .distinctBy { "${it.name}_${String.format(Locale.US, "%.4f", it.lat)}" }
            .sortedBy { it.distanceM }
            .take(30)

        if (combined.isNotEmpty()) lastError = null
        combined
    }

    private fun toArabicRegex(clean: String): String {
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

    suspend fun fetchViewportPois(lat: Double, lng: Double, radiusM: Int = 2500): List<LandmarkCandidate> = withContext(Dispatchers.IO) {
        lastError = null
        if (!LandmarkAddress.isValid(lat, lng)) return@withContext emptyList()
        val key = String.format(Locale.US, "vp2_%.2f_%.2f_%d", lat, lng, radiusM)
        cache[key]?.let { (t, v) -> if (System.currentTimeMillis() - t < 10 * 60_000L) return@withContext v }

        val la = String.format(Locale.US, "%.5f", lat)
        val lo = String.format(Locale.US, "%.5f", lng)
        val streetRadius = radiusM.coerceAtMost(1800)
        val q = "[out:json][timeout:14];(" +
            "nwr(around:$radiusM,$la,$lo)[\"amenity\"~\"^(place_of_worship|school|university|college|kindergarten|hospital|clinic|doctors|pharmacy|restaurant|cafe|fast_food|bank|fuel|marketplace|townhall|police|courthouse|post_office|events_venue|community_centre|conference_centre|social_centre|banquet_hall)\$\"][\"name\"];" +
            "nwr(around:$radiusM,$la,$lo)[\"tourism\"~\"^(hotel|guest_house|motel)\$\"][\"name\"];" +
            "nwr(around:$radiusM,$la,$lo)[\"junction\"=\"roundabout\"][\"name\"];" +
            "nwr(around:$radiusM,$la,$lo)[\"leisure\"~\"^(park|garden)\$\"][\"name\"];" +
            "nwr(around:$radiusM,$la,$lo)[\"shop\"][\"name\"];" +
            "nwr(around:$radiusM,$la,$lo)[\"office\"][\"name\"];" +
            "nwr(around:$radiusM,$la,$lo)[\"building\"~\"^(mosque|school|hall|events_venue|government|public|residential)\$\"][\"name\"];" +
            "nwr(around:$radiusM,$la,$lo)[\"place\"~\"^(neighbourhood|suburb|quarter|village|hamlet)\$\"][\"name\"];" +
            "way(around:$streetRadius,$la,$lo)[\"highway\"~\"^(trunk|primary|secondary|tertiary|residential)\$\"][\"name\"];" +
            ");out center 160;"

        val result = viewportMutex.withLock {
            postOverpass(q, lat, lng, maxResults = 140, kindOf = ::classifyOsmTags)
        }
        if (result.isNotEmpty()) {
            cache[key] = System.currentTimeMillis() to result
        }
        result
    }

    suspend fun searchByNameOrCategory(
        query: String,
        centerLat: Double,
        centerLng: Double,
        radiusM: Int = 20000
    ): List<LandmarkCandidate> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2 || !LandmarkAddress.isValid(centerLat, centerLng)) return@withContext emptyList()
        val nq = ArabicNormalizer.normalize(clean)
        val cacheKey = String.format(Locale.US, "q2_%s_%.2f_%.2f", nq, centerLat, centerLng)
        cache[cacheKey]?.let { (t, v) -> if (System.currentTimeMillis() - t < 5 * 60_000L) return@withContext v }

        val la = String.format(Locale.US, "%.5f", centerLat)
        val lo = String.format(Locale.US, "%.5f", centerLng)
        val arRegex = toArabicRegex(clean)

        val clauses = StringBuilder()
        if (arRegex.length >= 2) {
            clauses.append("nwr(around:$radiusM,$la,$lo)[\"name\"~\"$arRegex\",i];")
            clauses.append("nwr(around:$radiusM,$la,$lo)[\"name:ar\"~\"$arRegex\",i];")
            clauses.append("nwr(around:$radiusM,$la,$lo)[\"alt_name\"~\"$arRegex\",i];")
            clauses.append("nwr(around:$radiusM,$la,$lo)[\"addr:housename\"~\"$arRegex\",i];")
            clauses.append("nwr(around:$radiusM,$la,$lo)[\"addr:street\"~\"$arRegex\",i];")
            clauses.append("nwr(around:$radiusM,$la,$lo)[\"operator\"~\"$arRegex\",i];")
        }
        when {
            nq.contains("صاله") || nq.contains("قاعه") || nq.contains("افراح") || nq.contains("اعراس") || nq.contains("مناسبات") -> {
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"amenity\"~\"^(events_venue|community_centre|conference_centre|social_centre|banquet_hall)\$\"][\"name\"];")
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"building\"~\"^(hall|events_venue)\$\"][\"name\"];")
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"name\"~\"([صق]ال[ةه]|[أا]فراح|[أا]عراس|مناسبات|قصر)\",i];")
            }
            nq.contains("بريد") || nq.contains("بوسطه") -> {
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"amenity\"=\"post_office\"][\"name\"];")
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"name\"~\"(بريد|بوسط[ةه])\",i];")
            }
            nq.contains("جوله") || nq.contains("دوار") -> {
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"junction\"=\"roundabout\"][\"name\"];")
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"name\"~\"(جول[ةه]|دوار)\",i];")
            }
            nq.contains("فندق") || nq.contains("اجنحه") || nq.contains("شقق") || nq.contains("استراحه") -> {
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"tourism\"~\"^(hotel|guest_house|motel|apartment)\$\"][\"name\"];")
            }
            nq.contains("مستشفي") || nq.contains("مستوصف") || nq.contains("عياده") || nq.contains("طبي") || nq.contains("صيدليه") -> {
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"amenity\"~\"^(hospital|clinic|doctors|pharmacy)\$\"][\"name\"];")
            }
            nq.contains("بنك") || nq.contains("صراف") || nq.contains("مصرف") || nq.contains("تحويل") -> {
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"amenity\"~\"^(bank|atm)\$\"][\"name\"];")
            }
            nq.contains("مسجد") || nq.contains("جامع") || nq.contains("مصلي") -> {
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"amenity\"=\"place_of_worship\"][\"name\"];")
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"building\"=\"mosque\"][\"name\"];")
            }
            nq.contains("مدرسه") || nq.contains("مدارس") || nq.contains("ثانويه") || nq.contains("معهد") || nq.contains("جامعه") || nq.contains("كليه") || nq.contains("روضه") -> {
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"amenity\"~\"^(school|college|university|kindergarten)\$\"][\"name\"];")
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"building\"=\"school\"][\"name\"];")
            }
            nq.contains("مطعم") || nq.contains("كافيه") || nq.contains("مقهي") || nq.contains("بوفيه") -> {
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"amenity\"~\"^(restaurant|fast_food|cafe)\$\"][\"name\"];")
            }
            nq.contains("مول") || nq.contains("سوق") || nq.contains("متجر") || nq.contains("محل") || nq.contains("دكان") || nq.contains("بقاله") || nq.contains("سوبرماركت") -> {
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"shop\"][\"name\"];")
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"amenity\"=\"marketplace\"][\"name\"];")
            }
            nq.contains("مكتب") || nq.contains("شركه") || nq.contains("مقر") || nq.contains("حكومي") || nq.contains("وزاره") || nq.contains("محكمه") || nq.contains("شرطه") || nq.contains("امانه") || nq.contains("بلديه") || nq.contains("محافظه") || nq.contains("مديريه") -> {
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"office\"][\"name\"];")
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"amenity\"~\"^(townhall|police|courthouse|public_building|embassy)\$\"][\"name\"];")
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"building\"~\"^(government|public|civic|office)\$\"][\"name\"];")
            }
            nq.contains("شارع") || nq.contains("طريق") || nq.contains("دائري") || nq.contains("خط") -> {
                clauses.append("way(around:$radiusM,$la,$lo)[\"highway\"][\"name\"];")
            }
            nq.contains("بيت") || nq.contains("منزل") || nq.contains("حاره") || nq.contains("حي") || nq.contains("شقه") || nq.contains("عماره") || nq.contains("مبني") || nq.contains("سكن") || nq.contains("شخص") -> {
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"place\"~\"^(neighbourhood|suburb|quarter|village|hamlet)\$\"][\"name\"];")
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"addr:housename\"];")
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"addr:housenumber\"][\"addr:street\"];")
                clauses.append("nwr(around:$radiusM,$la,$lo)[\"building\"~\"^(house|residential|apartments)\$\"][\"name\"];")
            }
        }
        if (clauses.isEmpty()) return@withContext emptyList()
        val q = "[out:json][timeout:14];(${clauses});out center 70;"
        val result = searchMutex.withLock {
            postOverpass(q, centerLat, centerLng, maxResults = 45, kindOf = ::classifyOsmTags)
        }
        if (result.isNotEmpty()) {
            cache[cacheKey] = System.currentTimeMillis() to result
        }
        result
    }

    private fun classifyOsmTags(tags: JSONObject): String {
        val amenity = tags.optString("amenity")
        val shop = tags.optString("shop")
        val office = tags.optString("office")
        val place = tags.optString("place")
        val tourism = tags.optString("tourism")
        val leisure = tags.optString("leisure")
        val building = tags.optString("building")
        val junction = tags.optString("junction")
        val houseName = tags.optString("addr:housename")
        val name = tags.optString("name")
        return when {
            amenity == "post_office" || name.contains("بريد") -> "مكتب بريد"
            amenity == "police" || name.contains("شرطة") || name.contains("شرطه") -> "قسم شرطة"
            leisure in listOf("park", "garden") -> "حديقة"
            junction == "roundabout" || name.contains("جولة") || name.contains("جوله") -> "جولة"
            tourism in listOf("hotel", "guest_house", "motel") -> "فندق"
            amenity in listOf("events_venue", "community_centre", "conference_centre", "social_centre", "banquet_hall") ||
                building in listOf("hall", "events_venue") -> "صالة أفراح"
            amenity == "place_of_worship" || building == "mosque" -> "مسجد"
            amenity == "school" || amenity == "kindergarten" || building == "school" -> "مدرسة"
            amenity == "university" || amenity == "college" -> "جامعة"
            amenity == "hospital" -> "مستشفى"
            amenity == "clinic" || amenity == "doctors" -> "عيادة"
            amenity == "pharmacy" -> "صيدلية"
            amenity == "restaurant" || amenity == "fast_food" -> "مطعم"
            amenity == "cafe" -> "كافيه"
            amenity == "bank" || amenity == "atm" -> "بنك/صراف"
            amenity == "fuel" -> "محطة وقود"
            office.isNotBlank() || amenity in listOf("townhall", "courthouse", "public_building", "embassy") ||
                building in listOf("government", "public", "civic", "office") -> "مقر حكومي/مكتب"
            amenity == "marketplace" || shop.isNotBlank() -> "محل/سوق"
            place in listOf("neighbourhood", "suburb", "quarter", "village", "hamlet") -> "حي"
            houseName.isNotBlank() || building in listOf("house", "residential", "apartments") -> "منزل/مبنى"
            tags.has("highway") && !tags.has("amenity") -> "شارع"
            tags.has("building") -> "مبنى"
            else -> "معلم"
        }
    }

    suspend fun nearbyWalkingAid(lat: Double, lng: Double, radiusM: Int = 800): List<LandmarkCandidate> = withContext(Dispatchers.IO) {
        val la = String.format(Locale.US, "%.6f", lat)
        val lo = String.format(Locale.US, "%.6f", lng)
        val q = "[out:json][timeout:15];(" +
            "nwr(around:$radiusM,$la,$lo)[\"amenity\"~\"^(place_of_worship|drinking_water|pharmacy)\$\"];" +
            "nwr(around:$radiusM,$la,$lo)[\"shop\"~\"^(convenience|supermarket|grocery)\$\"];" +
            ");out center 40;"
        postOverpass(q, lat, lng) { tags ->
            when {
                tags.optString("amenity") == "drinking_water" -> "مصدر مياه"
                tags.optString("amenity") == "pharmacy" -> "صيدلية"
                tags.optString("amenity") == "place_of_worship" -> "مسجد"
                else -> "بقالة"
            }
        }
    }

    private fun postOverpass(
        query: String,
        originLat: Double,
        originLng: Double,
        maxResults: Int = 25,
        kindOf: (JSONObject) -> String
    ): List<LandmarkCandidate> {
        var lastLocalError: String? = null
        val startIdx = endpointIdx
        for (attempt in ENDPOINTS.indices) {
            val idx = (startIdx + attempt) % ENDPOINTS.size
            val url = ENDPOINTS[idx]
            try {
                val formBody = okhttp3.FormBody.Builder()
                    .add("data", query)
                    .build()
                val req = okhttp3.Request.Builder()
                    .url(url)
                    .header("User-Agent", "AlYemenServicesApp/1.0")
                    .post(formBody)
                    .build()
                TileHttp.client.newCall(req).execute().use { resp ->
                    when (val code = resp.code) {
                        200 -> {
                            endpointIdx = idx
                            val body = resp.body?.string() ?: return emptyList()
                            val root = JSONObject(body)
                            val els = root.optJSONArray("elements")
                            val out = mutableListOf<LandmarkCandidate>()
                            if (els != null) for (i in 0 until els.length()) {
                                val e = els.getJSONObject(i)
                                val tags = e.optJSONObject("tags") ?: JSONObject()
                                val kind = kindOf(tags)
                                val rawName = tags.optString("name:ar")
                                    .ifBlank { tags.optString("name") }
                                    .ifBlank { tags.optString("addr:housename") }
                                    .ifBlank {
                                        val st = tags.optString("addr:street")
                                        val hn = tags.optString("addr:housenumber")
                                        if (st.isNotBlank() && hn.isNotBlank()) "$st ($hn)" else st
                                    }
                                val name = rawName.ifBlank { kind }
                                val center = e.optJSONObject("center")
                                val la2 = if (e.has("lat")) e.optDouble("lat") else center?.optDouble("lat") ?: Double.NaN
                                val lo2 = if (e.has("lon")) e.optDouble("lon") else center?.optDouble("lon") ?: Double.NaN
                                if (!LandmarkAddress.isValid(la2, lo2)) continue
                                out.add(LandmarkCandidate(name, la2, lo2, kind, HaversinePrecisionNavigator.calculateDistance(originLat, originLng, la2, lo2)))
                            }
                            lastError = null
                            return out.distinctBy { "${it.name}_${"%.4f".format(Locale.US, it.lat)}" }.sortedBy { it.distanceM }.take(maxResults)
                        }
                        429, 502, 503, 504 -> { lastLocalError = "خدمة المعالم مشغولة، حاول بعد قليل" }
                        else -> { lastLocalError = "تعذر جلب المعالم (رمز $code)" }
                    }
                }
            } catch (e: java.net.UnknownHostException) {
                lastLocalError = "لا يوجد اتصال بالإنترنت"
                break
            } catch (e: java.net.SocketTimeoutException) {
                lastLocalError = "انتهت مهلة جلب المعالم"
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                lastLocalError = "تعذر جلب المعالم"
            }
        }
        lastError = lastLocalError
        return emptyList()
    }
}
