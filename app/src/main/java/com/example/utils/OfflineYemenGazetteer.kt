package com.example.utils

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * 🇾🇪 OfflineYemenGazetteer
 * قاعدة بيانات جغرافية محلية شاملة لأشهر المدن والشوارع والجولات والمعالم والمستشفيات والجامعات والمطارات في اليمن.
 * تعمل 100% بدون إنترنت وتدعم:
 * - تطبيع الحروف العربية ومرادفات اللهجة اليمنية
 * - تحليل الإحداثيات المباشرة (مثل: 15.3694, 44.1910)
 * - كاش محلي دائم لنتائج البحث السابقة على القرص
 */
object OfflineYemenGazetteer {

    data class OfflinePlace(
        val name: String,
        val city: String,
        val category: String,
        val icon: String,
        val latitude: Double,
        val longitude: Double,
        val aliases: List<String> = emptyList()
    )

    private const val CACHE_FILE_NAME = "offline_search_cache.json"
    private const val MAX_PERSISTENT_CACHE = 1500
    private val cacheLock = Any()
    @Volatile private var memCacheFilePath: String? = null
    @Volatile private var memCachedList: List<RealValhallaNavigator.SearchAddressResult>? = null

    val PLACES: List<OfflinePlace>
        get() = OfflineYemenGazetteerCoreData.PLACES

    /**
     * المراكز الحضرية والمطارات وأشهر المعالم والجولات الرئيسية الموثوقة في اليمن.
     */
    private val MAJOR_VERIFIED_LANDMARKS = setOf(
        "جولة كنتاكي", "جولة حدة", "جولة الرويشان", "جولة المصباحي", "جولة ريماس",
        "جولة عصر", "جولة مذبح", "جولة الحصبة", "جولة الجامعة", "جولة الرقاص",
        "جولة سبأ", "جولة شيراتون", "جولة آية", "جولة دار سلم", "جولة الخمسين",
        "جولة 45", "ميدان التحرير", "باب اليمن", "حديقة السبعين", "سوق شميلة",
        "شارع الزبيري", "شارع حدة", "شارع الستين الشمالي", "شارع الستين الجنوبي"
    )

    val VERIFIED_HUBS: List<OfflinePlace> by lazy {
        PLACES.filter {
            it.category in setOf("مدينة", "مطار") || it.name in MAJOR_VERIFIED_LANDMARKS
        }
    }

    fun search(
        query: String,
        userLat: Double = 0.0,
        userLng: Double = 0.0,
        limit: Int = 60
    ): List<RealValhallaNavigator.SearchAddressResult> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()

        // 1) فحص الإحداثيات المباشرة (مثل 15.3694, 44.1910)
        parseCoordinates(clean)?.let { (lat, lng) ->
            return listOf(
                RealValhallaNavigator.SearchAddressResult(
                    displayName = String.format(Locale.US, "إحداثيات GPS (%.5f, %.5f)", lat, lng),
                    shortName = String.format(Locale.US, "%.4f, %.4f", lat, lng),
                    latitude = lat,
                    longitude = lng,
                    type = "coords",
                    icon = "🎯"
                )
            )
        }

        val normClean = ArabicNormalizer.normalize(clean)
        val expansions = DialectSynonyms.expand(clean).ifEmpty { listOf(normClean) }
        val tokens = normClean.split(" ").filter { it.length >= 2 }

        val isPostOfficeQuery = normClean.contains("بريد") || normClean.contains("مكتب بريد")
        val isRoundaboutQuery = normClean.contains("جوله") || normClean.contains("دوار") || normClean.contains("ميدان")
        val isMosqueQuery = normClean.contains("مسجد") || normClean.contains("جامع") || normClean.contains("مصلى")
        val isHallQuery = normClean.contains("صاله") || normClean.contains("قاعه") || normClean.contains("افراح") || normClean.contains("اعراس") || normClean.contains("مناسبات")
        val isSchoolQuery = normClean.contains("مدرسه") || normClean.contains("ثانويه") || normClean.contains("معهد") || normClean.contains("جامعه") || normClean.contains("كليه")
        val isStreetQuery = normClean.contains("شارع") || normClean.contains("طريق") || normClean.contains("دائري") || isRoundaboutQuery
        val isHouseQuarterQuery = normClean.contains("بيت") || normClean.contains("حي") || normClean.contains("حاره") || normClean.contains("قريه") || normClean.contains("منطقه") || normClean.contains("مديريه")

        val genericPlaceTokens = setOf(
            "جامع", "مسجد", "مصلي", "مدرسه", "مدارس", "ثانويه", "معهد", "جامعه", "كليه",
            "مستشفي", "مستوصف", "عياده", "شارع", "طريق", "دائري", "خط", "جوله", "دوار",
            "ميدان", "بريد", "مكتب", "قاعه", "صاله", "افراح", "مناسبات", "مدينه", "محافظه",
            "مطار", "حي", "حاره", "بيت", "قريه", "منطقه", "مديريه", "عزله", "محله", "عاصمه"
        )
        val specificTokens = tokens.filterNot { it in genericPlaceTokens }

        val sourcePlaces = if (NavConfig.USE_HANDWRITTEN_GAZETTEER) PLACES else VERIFIED_HUBS
        val scored = sourcePlaces.mapNotNull { place ->
            val normName = ArabicNormalizer.normalize(place.name)
            val normCity = ArabicNormalizer.normalize(place.city)
            val normCat = ArabicNormalizer.normalize(place.category)
            val normAliases = place.aliases.map { ArabicNormalizer.normalize(it) }

            if (specificTokens.isNotEmpty()) {
                val matchesSpecificToken = specificTokens.any { tok ->
                    normName.contains(tok) || normAliases.any { it.contains(tok) } || normCity.contains(tok)
                }
                if (!matchesSpecificToken) return@mapNotNull null
            }

            var score = 0
            for (exp in expansions) {
                when {
                    normName == exp || normAliases.any { it == exp } -> score = maxOf(score, 120)
                    normName.startsWith(exp) || normAliases.any { it.startsWith(exp) } -> score = maxOf(score, 105)
                    normName.contains(exp) || normAliases.any { it.contains(exp) } -> score = maxOf(score, 90)
                    normCat == exp -> score = maxOf(score, 80)
                    normCat.contains(exp) -> score = maxOf(score, 70)
                    normCity.contains(exp) -> score = maxOf(score, 50)
                }
            }

            if (tokens.isNotEmpty()) {
                var tokenHits = 0
                for (tok in tokens) {
                    if (normName.contains(tok) || normAliases.any { it.contains(tok) }) {
                        tokenHits += 35
                    } else if (normCat.contains(tok)) {
                        tokenHits += 20
                    } else if (normCity.contains(tok)) {
                        tokenHits += 15
                    }
                }
                score = maxOf(score, tokenHits)

                // تطابق جميع كلمات البحث المتعددة (مثل: "بريد شعوب" أو "جولة الضبيبي") يرفع النتيجة للقمة فوراً
                if (tokens.size >= 2 && tokens.all { tok -> normName.contains(tok) || normAliases.any { it.contains(tok) } || normCat.contains(tok) }) {
                    score = maxOf(score, 145)
                }
            }

            // تعزيز الفئات العامة (البريد، الجولات، المساجد، الصالات، المدارس، الشوارع، البيوت)
            if (isPostOfficeQuery && (place.category == "بريد" || normName.contains("بريد"))) {
                score = maxOf(score, 85)
            }
            if (isRoundaboutQuery && (place.category == "جولة" || normName.contains("جولة") || normName.contains("دوار"))) {
                score = maxOf(score, 85)
            }
            if (isMosqueQuery && (place.category == "جامع" || normName.contains("جامع") || normName.contains("مسجد"))) {
                score = maxOf(score, 75)
            }
            if (isHallQuery && (place.category == "صالة أفراح" || normName.contains("قاعة") || normName.contains("صالة") || normName.contains("أفراح"))) {
                score = maxOf(score, 75)
            }
            if (isSchoolQuery && (place.category in setOf("مدرسة", "معهد", "جامعة") || normName.contains("مدرسة") || normName.contains("ثانوية") || normName.contains("كلية") || normName.contains("جامعة"))) {
                score = maxOf(score, 75)
            }
            if (isStreetQuery && (place.category in setOf("شارع", "جولة") || normName.contains("شارع") || normName.contains("جولة"))) {
                score = maxOf(score, 75)
            }
            if (isHouseQuarterQuery && (normName.startsWith("بيت") || place.category == "حي" || normName.contains("حي") || normName.contains("قرية"))) {
                score = maxOf(score, 75)
            }

            if (score == 0) return@mapNotNull null
            place to score
        }

        val hasUser = !(userLat == 0.0 && userLng == 0.0)
        return scored
            .sortedWith(
                compareByDescending<Pair<OfflinePlace, Int>> { it.second }
                    .thenBy { (p, _) ->
                        if (hasUser) HaversinePrecisionNavigator.calculateDistance(userLat, userLng, p.latitude, p.longitude)
                        else 0.0
                    }
            )
            .take(limit)
            .map { (p, _) ->
                RealValhallaNavigator.SearchAddressResult(
                    displayName = "${p.name} — ${p.city} (${p.category} · بحث محلي)",
                    shortName = p.name,
                    latitude = p.latitude,
                    longitude = p.longitude,
                    type = "offline_gazetteer",
                    icon = p.icon
                )
            }
    }

    /** اقتراحات قريبة سريعة عند فتح البحث دون اتصال أو قبل الكتابة. */
    fun suggestionsNear(
        userLat: Double,
        userLng: Double,
        limit: Int = 8
    ): List<RealValhallaNavigator.SearchAddressResult> {
        val hasUser = !(userLat == 0.0 && userLng == 0.0)
        val sourcePlaces = if (NavConfig.USE_HANDWRITTEN_GAZETTEER) PLACES else VERIFIED_HUBS
        val sorted = if (hasUser) {
            sourcePlaces.sortedBy { HaversinePrecisionNavigator.calculateDistance(userLat, userLng, it.latitude, it.longitude) }
        } else {
            sourcePlaces
        }
        return sorted.take(limit).map { p ->
            RealValhallaNavigator.SearchAddressResult(
                displayName = "${p.name} — ${p.city} (${p.category})",
                shortName = p.name,
                latitude = p.latitude,
                longitude = p.longitude,
                type = "offline_gazetteer",
                icon = p.icon
            )
        }
    }

    /**
     * يحلّل الإحداثيات بأي صيغة شائعة:
     * - 15.3694, 44.1910 (أو بأرقام عربية ١٥.٣٦٩٤، ٤٤.١٩١٠)
     * - روابط خرائط جوجل أو واتساب: ?q=lat,lng أو @lat,lng أو ll=lat,lng
     * - روابط geo:lat,lng أو OpenStreetMap #map=zoom/lat/lng
     * - درجات ودقائق: 15°22'10"N 44°11'28"E
     */
    fun parseCoordinates(raw: String): Pair<Double, Double>? {
        val normalized = normalizeDigits(raw).trim()
        if (normalized.isBlank()) return null

        // 1) روابط التطبيق الداخلية أو خرائط جوجل / واتساب / OSM / geo
        val urlPatterns = listOf(
            Regex("[?&]lat=([+-]?\\d+(?:\\.\\d+)?)[^\\s]*?&lng=([+-]?\\d+(?:\\.\\d+)?)"),
            Regex("[?&]lng=([+-]?\\d+(?:\\.\\d+)?)[^\\s]*?&lat=([+-]?\\d+(?:\\.\\d+)?)"),
            Regex("(?:q|ll|center)=([+-]?\\d+(?:\\.\\d+)?),\\s*([+-]?\\d+(?:\\.\\d+)?)"),
            Regex("@([+-]?\\d+(?:\\.\\d+)?),([+-]?\\d+(?:\\.\\d+)?)"),
            Regex("geo:([+-]?\\d+(?:\\.\\d+)?),([+-]?\\d+(?:\\.\\d+)?)"),
            Regex("#map=\\d+/([+-]?\\d+(?:\\.\\d+)?)/([+-]?\\d+(?:\\.\\d+)?)")
        )
        for ((index, p) in urlPatterns.withIndex()) {
            p.find(normalized)?.let { m ->
                val rawFirst = m.groupValues[1].toDoubleOrNull()
                val rawSecond = m.groupValues[2].toDoubleOrNull()
                val lat = if (index == 1) rawSecond else rawFirst
                val lng = if (index == 1) rawFirst else rawSecond
                if (lat != null && lng != null && LandmarkAddress.isValid(lat, lng)) return lat to lng
            }
        }

        // 2) درجات ودقائق وثواني: 15°22'10.5"N 44°11'28"E
        val dmsRegex = Regex("(\\d{1,3})°\\s*(\\d{1,2})['′]\\s*(\\d{1,2}(?:\\.\\d+)?)[\"″]?\\s*([NSns]).*?(\\d{1,3})°\\s*(\\d{1,2})['′]\\s*(\\d{1,2}(?:\\.\\d+)?)[\"″]?\\s*([EWew])")
        dmsRegex.find(normalized)?.let { m ->
            val latDeg = m.groupValues[1].toDouble() + m.groupValues[2].toDouble() / 60.0 + m.groupValues[3].toDouble() / 3600.0
            val latSign = if (m.groupValues[4].equals("S", true)) -1.0 else 1.0
            val lngDeg = m.groupValues[5].toDouble() + m.groupValues[6].toDouble() / 60.0 + m.groupValues[7].toDouble() / 3600.0
            val lngSign = if (m.groupValues[8].equals("W", true)) -1.0 else 1.0
            val lat = latDeg * latSign
            val lng = lngDeg * lngSign
            if (LandmarkAddress.isValid(lat, lng)) return lat to lng
        }

        // 3) إحداثيات عشرية مباشرة (lat, lng أو lat lng)
        val cleaned = normalized
            .replace("،", ",")
            .replace("؛", ",")
            .replace(";", ",")
            .replace("|", ",")
        val decimalPair = Regex("^\\s*([+-]?\\d+(?:\\.\\d+)?)\\s*[,\\s]+\\s*([+-]?\\d+(?:\\.\\d+)?)\\s*$")
        decimalPair.matchEntire(cleaned)?.let { m ->
            val lat = m.groupValues[1].toDoubleOrNull()
            val lng = m.groupValues[2].toDoubleOrNull()
            if (lat != null && lng != null && LandmarkAddress.isValid(lat, lng)) return lat to lng
        }

        // 4) استخراج زوج إحداثيات من أي نص مشاركة (مثل رسالة واتساب)
        val embedded = Regex("([+-]?\\d{1,2}\\.\\d{3,})\\s*[,،\\s]+\\s*([+-]?\\d{1,3}\\.\\d{3,})")
        embedded.find(normalized)?.let { m ->
            val lat = m.groupValues[1].toDoubleOrNull()
            val lng = m.groupValues[2].toDoubleOrNull()
            if (lat != null && lng != null && LandmarkAddress.isValid(lat, lng)) return lat to lng
        }

        return null
    }

    fun buildAppLocationUri(lat: Double, lng: Double, label: String = "موقع محدد"): String {
        val latStr = String.format(Locale.US, "%.6f", lat)
        val lngStr = String.format(Locale.US, "%.6f", lng)
        val encodedLabel = android.net.Uri.encode(label.ifBlank { "موقع محدد" })
        return "yemenserv://map?lat=$latStr&lng=$lngStr&label=$encodedLabel"
    }

    fun extractLocationLabel(raw: String): String? {
        return try {
            val uri = android.net.Uri.parse(raw)
            uri.getQueryParameter("label")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun formatCoordinates(lat: Double, lng: Double): String =
        String.format(Locale.US, "%.5f, %.5f", lat, lng)

    fun nearestReferenceSummary(context: Context?, lat: Double, lng: Double): String {
        if (!LandmarkAddress.isValid(lat, lng)) return ""
        val custom = if (context != null) CustomLandmarkStore.nearby(context, lat, lng, 25_000.0) else emptyList()
        val gazSource = if (NavConfig.USE_HANDWRITTEN_GAZETTEER) PLACES else VERIFIED_HUBS
        val gaz = gazSource.map { p ->
            LandmarkCandidate(
                name = p.name,
                lat = p.latitude,
                lng = p.longitude,
                kind = p.category,
                distanceM = HaversinePrecisionNavigator.calculateDistance(lat, lng, p.latitude, p.longitude)
            ) to p.city
        }
        val allCandidates = custom.map { it to "" } + gaz
        val nearestPair = allCandidates.minByOrNull { it.first.distanceM }
            ?: return formatCoordinates(lat, lng)
        val nearest = nearestPair.first
        val nearestCity = nearestPair.second.trim()
        if (!NavConfig.USE_HANDWRITTEN_GAZETTEER && nearest.distanceM > 25_000.0 && custom.isEmpty()) {
            return "موقع محدد على الخريطة (${formatCoordinates(lat, lng)})"
        }
        val cityDesc = if (nearestCity.isNotEmpty() && !nearest.name.contains(nearestCity)) nearestCity else ""
        val helperAddr = LandmarkAddress(
            label = "",
            landmarkName = nearest.name,
            landmarkLat = nearest.lat,
            landmarkLng = nearest.lng,
            pointLat = lat,
            pointLng = lng,
            description = cityDesc
        )
        return helperAddr.describe()
    }

    private fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                '٫' -> sb.append('.')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun cacheOnlineResults(context: Context, results: List<RealValhallaNavigator.SearchAddressResult>) {
        if (results.isEmpty()) return
        synchronized(cacheLock) {
            try {
                val file = File(context.filesDir, CACHE_FILE_NAME)
                val existing = loadCachedInternal(file).toMutableList()
                for (r in results) {
                    val key = String.format(Locale.US, "%.5f_%.5f", r.latitude, r.longitude)
                    existing.removeAll { String.format(Locale.US, "%.5f_%.5f", it.latitude, it.longitude) == key }
                    existing.add(0, r)
                }
                val trimmed = existing.take(MAX_PERSISTENT_CACHE)
                val arr = JSONArray()
                for (item in trimmed) {
                    arr.put(JSONObject().apply {
                        put("displayName", item.displayName)
                        put("shortName", item.shortName)
                        put("latitude", item.latitude)
                        put("longitude", item.longitude)
                        put("type", item.type)
                        put("icon", item.icon)
                    })
                }
                file.writeText(arr.toString())
                memCacheFilePath = file.absolutePath
                memCachedList = trimmed
            } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("OfflineYemenGazetteer", ignoredErr) }
        }
    }

    fun searchCachedOnlineResults(context: Context, query: String): List<RealValhallaNavigator.SearchAddressResult> {
        val expansions = DialectSynonyms.expand(query).ifEmpty { listOf(ArabicNormalizer.normalize(query)) }
        if (expansions.all { it.length < 2 }) return emptyList()
        val tokens = ArabicNormalizer.normalize(query).split(" ").filter { it.length >= 2 }
        synchronized(cacheLock) {
            return try {
                val file = File(context.filesDir, CACHE_FILE_NAME)
                loadCachedInternal(file).filter { item ->
                    if (!NavConfig.USE_HANDWRITTEN_GAZETTEER && item.type == "offline_gazetteer") {
                        return@filter false
                    }
                    val sn = ArabicNormalizer.normalize(item.shortName)
                    val dn = ArabicNormalizer.normalize(item.displayName)
                    expansions.any { exp -> sn.contains(exp) || dn.contains(exp) } ||
                        (tokens.isNotEmpty() && tokens.all { tok -> sn.contains(tok) || dn.contains(tok) })
                }.take(12)
            } catch (_: Throwable) {
                emptyList()
            }
        }
    }

    fun nearbyCachedResults(
        context: Context,
        lat: Double,
        lng: Double,
        radiusM: Double = 3_500.0,
        limit: Int = 50
    ): List<Pair<RealValhallaNavigator.SearchAddressResult, Double>> {
        if (!LandmarkAddress.isValid(lat, lng)) return emptyList()
        synchronized(cacheLock) {
            return try {
                val file = File(context.filesDir, CACHE_FILE_NAME)
                loadCachedInternal(file)
                    .asSequence()
                    .filter { item ->
                        NavConfig.USE_HANDWRITTEN_GAZETTEER || item.type != "offline_gazetteer"
                    }
                    .map { item ->
                        item to HaversinePrecisionNavigator.calculateDistance(lat, lng, item.latitude, item.longitude)
                    }
                    .filter { (_, dist) -> dist <= radiusM }
                    .sortedBy { (_, dist) -> dist }
                    .take(limit)
                    .toList()
            } catch (_: Throwable) {
                emptyList()
            }
        }
    }

    private fun loadCachedInternal(file: File): List<RealValhallaNavigator.SearchAddressResult> {
        val path = file.absolutePath
        memCachedList?.let { cached ->
            if (memCacheFilePath == path) return cached
        }
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText())
        val out = ArrayList<RealValhallaNavigator.SearchAddressResult>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val lat = o.optDouble("latitude", 0.0)
            val lng = o.optDouble("longitude", 0.0)
            if (lat == 0.0 && lng == 0.0) continue
            out.add(
                RealValhallaNavigator.SearchAddressResult(
                    displayName = o.optString("displayName"),
                    shortName = o.optString("shortName"),
                    latitude = lat,
                    longitude = lng,
                    type = o.optString("type", "cached"),
                    icon = o.optString("icon", "📍")
                )
            )
        }
        memCacheFilePath = path
        memCachedList = out
        return out
    }
}
