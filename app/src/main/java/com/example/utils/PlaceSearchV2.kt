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
