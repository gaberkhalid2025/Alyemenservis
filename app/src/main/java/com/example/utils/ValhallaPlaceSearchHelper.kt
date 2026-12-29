package com.example.utils

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

/**
 * مساعد البحث الجغرافي والعنونة الشامل (أونلاين وأوفلاين) المفصول عن محرك الملاحة الأصلي
 * لتقليص حجم `RealValhallaNavigator.kt` دون المساس بمنطق Valhalla أو `nativeMutex`.
 */
internal object ValhallaPlaceSearchHelper {

    private const val TAG = "RealValhallaNavigator"

    @Volatile
    var lastSearchError: String? = null

    private val searchMutex = Mutex()
    private var lastNominatimAt = 0L
    private val searchCache = object : LinkedHashMap<String, List<RealValhallaNavigator.SearchAddressResult>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<RealValhallaNavigator.SearchAddressResult>>?) = size > 40
    }

    /**
     * [إصلاح ملاحة نهائي] البحث الشامل عن الأماكن والشوارع والمتاجر (أونلاين وأوفلاين)
     */
    suspend fun searchAddressAndPlaces(
        query: String,
        nearbyProviders: List<com.example.data.ProviderEntity> = emptyList(),
        nearbyStores: List<com.example.data.StoreEntity> = emptyList(),
        userLat: Double = 0.0,
        userLng: Double = 0.0,
        context: Context? = null,
        nearbyProperties: List<com.example.data.PropertyEntity> = emptyList(),
        biasCenter: Pair<Double, Double>? = null,
        isNetworkAvailable: (Context) -> Boolean
    ): List<RealValhallaNavigator.SearchAddressResult> = withContext(Dispatchers.IO) {
        lastSearchError = null
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val nq = normalizeArabic(clean)
        val hasUser = !(userLat == 0.0 && userLng == 0.0) && PlaceSearchV2.inYemenBounds(userLat, userLng)
        val validCenter = biasCenter?.takeIf { LandmarkAddress.isValid(it.first, it.second) }
        val hasCenter = validCenter != null
        val hasRef = hasUser || hasCenter
        val refLat = when {
            hasUser -> userLat
            validCenter != null -> validCenter.first
            else -> 15.3694
        }
        val refLng = when {
            hasUser -> userLng
            validCenter != null -> validCenter.second
            else -> 44.1910
        }

        // 1) محلي أولاً: إحداثيات مباشرة / Plus Code + العناوين المحفوظة + الفنيون والمتاجر والعقارات + القاموس الجغرافي اليمني + الكاش الدائم
        val local = mutableListOf<RealValhallaNavigator.SearchAddressResult>()
        OfflineYemenGazetteer.parseCoordinates(clean)?.let { (la, lo) ->
            val formatted = String.format(Locale.US, "%.5f, %.5f", la, lo)
            local.add(
                RealValhallaNavigator.SearchAddressResult(
                    displayName = "إحداثيات مباشرة: $formatted (${OpenLocationCodeUtil.encode(la, lo)})",
                    shortName = formatted,
                    latitude = la,
                    longitude = lo,
                    type = "coordinates",
                    icon = "🧭"
                )
            )
        }
        OpenLocationCodeUtil.decode(clean)?.let { (la, lo) ->
            val codeUpper = clean.uppercase(Locale.US)
            local.add(
                RealValhallaNavigator.SearchAddressResult(
                    displayName = "رمز الموقع الرقمي: $codeUpper",
                    shortName = codeUpper,
                    latitude = la,
                    longitude = lo,
                    type = "plus_code",
                    icon = "🔢"
                )
            )
        }
        val expansions = DialectSynonyms.expand(clean).ifEmpty { listOf(nq) }
        val tokens = nq.split(" ").filter { it.length >= 2 }
        fun hit(text: String): Boolean {
            val t = normalizeArabic(text)
            if (t.isBlank()) return false
            if (expansions.any { t.contains(it) }) return true
            if (tokens.isNotEmpty() && tokens.all { t.contains(it) }) return true
            return tolerantArabicMatch(nq, t)
        }

        if (context != null) {
            runCatching {
                LandmarkAddressStore(context.applicationContext).getAll()
                    .filter { hit(it.label) || hit(it.landmarkName) || hit(it.description) }
                    .take(6)
                    .forEach { addr ->
                        local.add(
                            RealValhallaNavigator.SearchAddressResult(
                                displayName = "${addr.label} — ${addr.describe()}",
                                shortName = addr.label,
                                latitude = addr.pointLat,
                                longitude = addr.pointLng,
                                type = "saved_landmark",
                                icon = "🏠"
                            )
                        )
                    }
            }
        }

        nearbyProviders.filter { it.latitude != 0.0 && it.longitude != 0.0 &&
            (hit(it.name) || hit(it.area) || hit(it.profession) || hit(it.specialization)) }
            .take(8).forEach { p ->
                local.add(RealValhallaNavigator.SearchAddressResult("${p.name} - ${p.area}", p.name, p.latitude, p.longitude, "provider", "👷"))
            }
        nearbyStores.filter { it.latitude != 0.0 && it.longitude != 0.0 &&
            (hit(it.name) || hit(it.cityId) || hit(it.localNeighborhood) || hit(it.categoryId) || hit(it.description)) }
            .take(8).forEach { s ->
                val loc = s.localNeighborhood.ifBlank { s.cityId }
                local.add(RealValhallaNavigator.SearchAddressResult("${s.name} - $loc", s.name, s.latitude, s.longitude, "store", "🏪"))
            }
        nearbyProperties.filter { !it.isDeleted && it.latitude != 0.0 && it.longitude != 0.0 &&
            (hit(it.title) || hit(it.cityId) || hit(it.localNeighborhood) || hit(it.propertyType) || hit(it.description)) }
            .take(8).forEach { pr ->
                val loc = pr.localNeighborhood.ifBlank { pr.cityId }
                local.add(RealValhallaNavigator.SearchAddressResult("${pr.title} - $loc", pr.title, pr.latitude, pr.longitude, "property", "🏠"))
            }

        // القاموس الجغرافي اليمني الشامل (مدن، شوارع، جولات، صالات، مساجد، مدارس، مستشفيات، جامعات، مطارات)
        local.addAll(OfflineYemenGazetteer.search(clean, refLat, refLng, limit = 60))

        // المعالم المخصصة المضافة يدوياً + كاش نتائج البحث السابقة المحفوظ على القرص
        if (context != null) {
            local.addAll(CustomLandmarkStore.search(context.applicationContext, clean))
            local.addAll(OfflineYemenGazetteer.searchCachedOnlineResults(context.applicationContext, clean))
        }

        // 2) بحث أونلاين متكامل (Nominatim العالمي + Photon + Overpass + المعالم المجتمعية المشتركة)
        val onlineAvailable = context == null || isNetworkAvailable(context)
        val cacheKey = String.format(Locale.US, "%s_%.2f_%.2f", nq, refLat, refLng)
        val remote: List<RealValhallaNavigator.SearchAddressResult> = if (onlineAvailable && clean.length >= 2) {
            searchMutex.withLock {
                searchCache[cacheKey]?.let { return@withLock it }
                val fetched = coroutineScope {
                    val wait = 900L - (System.currentTimeMillis() - lastNominatimAt)
                    val nomDef = async {
                        withTimeoutOrNull(4_000L) {
                            if (wait > 0 && local.isEmpty()) delay(wait)
                            fetchNominatim(clean, refLat, refLng, hasRef)
                        } ?: emptyList()
                    }
                    val photonDef = async {
                        withTimeoutOrNull(4_000L) {
                            fetchPhoton(clean, refLat, refLng, hasRef)
                        } ?: emptyList()
                    }
                    val overpassDef = async {
                        withTimeoutOrNull(7_500L) {
                            LandmarkFinder.searchByNameOrCategory(clean, refLat, refLng, radiusM = 30_000).map { c ->
                                RealValhallaNavigator.SearchAddressResult(
                                    displayName = "${c.name} (${c.kind})",
                                    shortName = c.name,
                                    latitude = c.lat,
                                    longitude = c.lng,
                                    type = "overpass",
                                    icon = iconForKind(c.kind)
                                )
                            }
                        } ?: emptyList()
                    }
                    val communityDef = async {
                        withTimeoutOrNull(3_000L) {
                            if (context != null) CustomLandmarkStore.searchOnlineCommunityPlaces(context.applicationContext, clean)
                            else emptyList()
                        } ?: emptyList()
                    }
                    var nomList = nomDef.await().orEmpty()
                    var photonList = photonDef.await()
                    val overpassList = overpassDef.await()
                    val communityList = communityDef.await()
                    if (nomList.isEmpty() && photonList.isEmpty()) {
                        val distTerm = QueryRewriter.extractDistinctiveTerm(clean)
                        val altQuery = distTerm.takeIf { it.length >= 2 }
                            ?: expansions.firstOrNull { it != clean && it != nq }
                            ?: nq
                        if (altQuery.isNotBlank() && altQuery != clean) {
                            nomList = withTimeoutOrNull(3_500L) { fetchNominatim(altQuery, refLat, refLng, hasRef) }.orEmpty()
                            photonList = withTimeoutOrNull(3_500L) { fetchPhoton(altQuery, refLat, refLng, hasRef) }.orEmpty()
                        }
                    }
                    lastNominatimAt = System.currentTimeMillis()
                    (communityList + overpassList + photonList + nomList)
                }
                if (fetched.isNotEmpty()) {
                    searchCache[cacheKey] = fetched
                    if (context != null) OfflineYemenGazetteer.cacheOnlineResults(context.applicationContext, fetched)
                }
                fetched
            }
        } else {
            emptyList()
        }

        val explicitOtherCity = listOf(
            "صنعاء", "عدن", "تعز", "الحديده", "اب", "المكلا", "حضرموت", "مارب",
            "ذمار", "سيئون", "صعده", "حجه", "شبوه", "المهره", "ابين", "لحج",
            "الضالع", "البيضاء", "عمران", "المحويت", "ريمه", "الجوف", "سقطري"
        ).any { nq.contains(it) }

        fun relevanceScore(r: RealValhallaNavigator.SearchAddressResult): Int {
            val sn = normalizeArabic(r.shortName)
            val dn = normalizeArabic(r.displayName)
            var s = when {
                sn == nq -> 130
                sn.startsWith(nq) -> 112
                sn.contains(nq) -> 100
                expansions.any { sn.contains(it) } -> 90
                dn.contains(nq) -> 80
                tokens.isNotEmpty() && tokens.all { sn.contains(it) || dn.contains(it) } -> 74
                expansions.any { dn.contains(it) } -> 65
                tolerantArabicMatch(nq, sn) -> 58
                else -> 40
            }
            if (r.type in setOf("coordinates", "plus_code")) s += 200
            // نتائج التطبيق المحلية والمجتمعية تتقدم على النتائج العامة
            if (r.type in setOf("saved_landmark", "provider", "store", "property", "custom_landmark", "community_place")) s += 35
            // أولوية جغرافية لليمن مع السماح بالنتائج العالمية
            if (r.latitude in 11.8..19.2 && r.longitude in 41.5..55.0) s += 45
            if (hasRef && !explicitOtherCity) {
                val distKm = HaversinePrecisionNavigator.calculateDistance(refLat, refLng, r.latitude, r.longitude) / 1000.0
                s += when {
                    distKm <= 10.0 -> 38
                    distKm <= 30.0 -> 24
                    distKm <= 75.0 -> 10
                    distKm > 150.0 -> -35
                    else -> 0
                }
            }
            return s
        }

        val combined = (local + remote)
            .distinctBy { "${normalizeArabic(it.shortName).take(20)}_${String.format(Locale.US, "%.4f_%.4f", it.latitude, it.longitude)}" }
            .sortedWith(
                compareByDescending<RealValhallaNavigator.SearchAddressResult> { relevanceScore(it) }
                    .thenBy { HaversinePrecisionNavigator.calculateDistance(refLat, refLng, it.latitude, it.longitude) }
            )
            .take(60)

        if (combined.isNotEmpty()) {
            lastSearchError = null
            combined
        } else {
            if (lastSearchError.isNullOrBlank()) {
                lastSearchError = "لم يُعثر على \"$clean\" — يمكنك تحديد موقعه يدوياً على الخريطة أو إضافته كمعلم دائم"
            }
            emptyList()
        }
    }

    private fun iconForKind(kind: String): String = when {
        kind.contains("مسجد") || kind.contains("جامع") -> "🕌"
        kind.contains("صالة") || kind.contains("قاعة") || kind.contains("أفراح") -> "💒"
        kind.contains("مدرسة") || kind.contains("ثانوية") -> "🏫"
        kind.contains("جامعة") || kind.contains("معهد") -> "🎓"
        kind.contains("مستشفى") || kind.contains("عيادة") -> "🏥"
        kind.contains("صيدلية") -> "💊"
        kind.contains("مطعم") -> "🍴"
        kind.contains("كافيه") -> "☕"
        kind.contains("شارع") -> "🛣️"
        kind.contains("جولة") -> "🔄"
        kind.contains("فندق") -> "🏨"
        kind.contains("سوق") || kind.contains("محل") -> "🛒"
        kind.contains("حكومي") || kind.contains("مكتب") -> "🏛️"
        kind.contains("منزل") || kind.contains("بيت") -> "🏠"
        kind.contains("شخص") -> "👤"
        kind.contains("بنك") -> "🏦"
        kind.contains("وقود") -> "⛽"
        kind.contains("حي") -> "🏘️"
        else -> "📍"
    }

    private fun iconForOsmKeyVal(osmKey: String, osmVal: String): String = when {
        osmVal == "place_of_worship" -> "🕌"
        osmVal in listOf("events_venue", "community_centre", "conference_centre") -> "💒"
        osmVal in listOf("school", "kindergarten") -> "🏫"
        osmVal in listOf("university", "college") -> "🎓"
        osmVal in listOf("hospital", "clinic") -> "🏥"
        osmVal == "pharmacy" -> "💊"
        osmVal in listOf("restaurant", "fast_food") -> "🍴"
        osmVal == "cafe" -> "☕"
        osmKey == "highway" -> "🛣️"
        osmKey == "shop" || osmVal in listOf("supermarket", "mall", "marketplace") -> "🛒"
        osmKey == "office" || osmVal in listOf("townhall", "police", "courthouse", "public_building", "government") -> "🏛️"
        osmVal in listOf("hotel", "guest_house", "motel") -> "🏨"
        osmKey == "building" || osmVal in listOf("residential", "house", "apartments") -> "🏠"
        else -> "📍"
    }

    private fun fetchPhoton(q: String, lat: Double, lng: Double, hasBias: Boolean): List<RealValhallaNavigator.SearchAddressResult> {
        return try {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val bias = if (hasBias) "&lat=$lat&lon=$lng" else ""
            val url = "https://photon.komoot.io/api/?q=$encoded&limit=25$bias"
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("User-Agent", "AlYemenServicesApp/1.0 (Android; Photon)")
                .build()
            TileHttp.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string() ?: return emptyList()
                val root = JSONObject(body)
                val features = root.optJSONArray("features") ?: return emptyList()
                val out = mutableListOf<RealValhallaNavigator.SearchAddressResult>()
                for (i in 0 until features.length()) {
                    val f = features.optJSONObject(i) ?: continue
                    val coords = f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                    if (coords.length() < 2) continue
                    val lo = coords.optDouble(0, Double.NaN)
                    val la = coords.optDouble(1, Double.NaN)
                    if (!LandmarkAddress.isValid(la, lo)) continue
                    val props = f.optJSONObject("properties") ?: JSONObject()
                    val houseNum = props.optString("housenumber").trim()
                    val street = props.optString("street").trim()
                    val streetWithNum = listOf(street, houseNum).filter { it.isNotBlank() }.joinToString(" ")
                    val name = props.optString("name").ifBlank { streetWithNum }.ifBlank { continue }
                    val city = props.optString("city").ifBlank { props.optString("state") }
                    val district = props.optString("district").ifBlank { props.optString("suburb") }
                    val country = props.optString("country")
                    val parts = listOf(name, if (streetWithNum != name) streetWithNum else "", district, city, country)
                        .filter { it.isNotBlank() }.distinct()
                    val osmKey = props.optString("osm_key")
                    val osmVal = props.optString("osm_value")
                    out.add(
                        RealValhallaNavigator.SearchAddressResult(
                            displayName = parts.joinToString(" — "),
                            shortName = name,
                            latitude = la,
                            longitude = lo,
                            type = osmVal.ifBlank { osmKey.ifBlank { "address" } },
                            icon = iconForOsmKeyVal(osmKey, osmVal)
                        )
                    )
                }
                out
            }
        } catch (t: Throwable) {
            SafeLog.warnHandled("RealValhallaNav", t)
            emptyList()
        }
    }

    /** null = فشل (يُسجَّل السبب في lastSearchError)، قائمة فارغة = لا نتائج. */
    private fun fetchNominatim(q: String, lat: Double, lng: Double, hasUser: Boolean): List<RealValhallaNavigator.SearchAddressResult>? {
        return try {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val viewbox = if (hasUser) "&viewbox=${lng - 1.5},${lat + 1.5},${lng + 1.5},${lat - 1.5}&bounded=0" else ""
            val url = "${NavConfig.NOMINATIM_BASE_URL}?format=jsonv2&q=$encoded&accept-language=ar&limit=25$viewbox"
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("User-Agent", "AlYemenServicesApp/1.0 (Android; Nominatim)")
                .build()
            TileHttp.client.newCall(req).execute().use { resp ->
                when (val code = resp.code) {
                    200 -> {
                        val body = resp.body?.string() ?: return emptyList()
                        val arr = JSONArray(body)
                        val out = mutableListOf<RealValhallaNavigator.SearchAddressResult>()
                        for (i in 0 until arr.length()) {
                            val o = arr.getJSONObject(i)
                            val la = o.optString("lat").toDoubleOrNull() ?: continue
                            val lo = o.optString("lon").toDoubleOrNull() ?: continue
                            if (la == 0.0 && lo == 0.0) continue
                            val display = o.optString("display_name")
                            val cls = o.optString("class")
                            val typ = o.optString("type")
                            out.add(
                                RealValhallaNavigator.SearchAddressResult(
                                    displayName = display,
                                    shortName = display.split(",").first().trim(),
                                    latitude = la,
                                    longitude = lo,
                                    type = typ.ifBlank { "address" },
                                    icon = iconForOsmKeyVal(cls, typ)
                                )
                            )
                        }
                        out
                    }
                    429 -> { lastSearchError = "تم تجاوز حد الطلبات، حاول بعد قليل"; null }
                    else -> { lastSearchError = "خدمة البحث غير متاحة حالياً (رمز $code)"; null }
                }
            }
        } catch (e: java.net.UnknownHostException) {
            lastSearchError = "لا يوجد اتصال بالإنترنت — البحث متاح فقط في الأماكن المحلية"; null
        } catch (e: java.net.SocketTimeoutException) {
            lastSearchError = "انتهت مهلة الاتصال بخدمة البحث"; null
        } catch (t: Throwable) {
            SafeLog.warnHandled(TAG, t); lastSearchError = "تعذر البحث الآن"; null
        }
    }

    private fun normalizeArabic(input: String): String = input.trim().lowercase(Locale.ROOT)
        .replace(Regex("[\\u064B-\\u0652\\u0640]"), "") // تشكيل + تطويل
        .replace(Regex("[إأآٱ]"), "ا")
        .replace('ى', 'ي').replace('ئ', 'ي')
        .replace('ؤ', 'و')
        .replace('ة', 'ه')
        .replace(Regex("\\s+"), " ")

    /** مطابقة عربية متسامحة للأخطاء الإملائية (حرف ناقص أو زائد أو مبدّل). */
    private fun tolerantArabicMatch(queryNorm: String, targetNorm: String): Boolean {
        if (queryNorm.length < 3 || targetNorm.length < 3) return false
        val qWords = queryNorm.split(" ").filter { it.length >= 3 }
        val tWords = targetNorm.split(" ").filter { it.length >= 3 }
        if (qWords.isEmpty() || tWords.isEmpty()) return false
        return qWords.all { qw ->
            tWords.any { tw ->
                tw.contains(qw) || qw.contains(tw) || editDistanceAtMost(qw, tw, if (qw.length >= 6) 2 else 1)
            }
        }
    }

    private fun editDistanceAtMost(a: String, b: String, maxDist: Int): Boolean {
        if (kotlin.math.abs(a.length - b.length) > maxDist) return false
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            var minRow = curr[0]
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost)
                if (curr[j] < minRow) minRow = curr[j]
            }
            if (minRow > maxDist) return false
            val tmp = prev; prev = curr; curr = tmp
        }
        return prev[b.length] <= maxDist
    }
}
