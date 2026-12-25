package com.example.utils

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.floor

/**
 * 📍 OpenLocationCodeUtil (Google Plus Codes Standard)
 * يتيح تحويل أي نقطة أو بيت أو زقاق إلى عنوان رقمي عالمي قصير وقابل للبحث والنسخ.
 */
object OpenLocationCodeUtil {
    private const val CODE_ALPHABET = "23456789CFGHJMPQRVWX"
    private const val SEPARATOR = '+'
    private const val SEPARATOR_POSITION = 8
    private const val PADDING_CHARACTER = '0'
    private const val ENCODING_BASE = CODE_ALPHABET.length // 20
    private val PAIR_RESOLUTIONS = doubleArrayOf(20.0, 1.0, 0.05, 0.0025, 0.000125)

    fun encode(latitude: Double, longitude: Double, codeLength: Int = 10): String {
        if (!LandmarkAddress.isValid(latitude, longitude)) return ""
        var lat = latitude.coerceIn(-90.0, 90.0)
        if (lat == 90.0) lat = 89.999999
        var lng = ((longitude + 180.0) % 360.0 + 360.0) % 360.0
        var nLat = lat + 90.0
        val sb = StringBuilder()
        val steps = (codeLength.coerceIn(2, 10)) / 2
        var latPlaceVal = 400.0
        var lngPlaceVal = 400.0
        for (i in 0 until steps) {
            latPlaceVal /= ENCODING_BASE
            lngPlaceVal /= ENCODING_BASE
            val latDigit = floor(nLat / latPlaceVal).toInt().coerceIn(0, ENCODING_BASE - 1)
            val lngDigit = floor(lng / lngPlaceVal).toInt().coerceIn(0, ENCODING_BASE - 1)
            nLat -= latDigit * latPlaceVal
            lng -= lngDigit * lngPlaceVal
            sb.append(CODE_ALPHABET[latDigit])
            sb.append(CODE_ALPHABET[lngDigit])
            if (sb.length == SEPARATOR_POSITION) {
                sb.append(SEPARATOR)
            }
        }
        return sb.toString()
    }

    fun decode(rawCode: String): Pair<Double, Double>? {
        val cleaned = rawCode.trim().uppercase(Locale.US).replace(" ", "")
        val plusIdx = cleaned.indexOf(SEPARATOR)
        if (plusIdx < 4 || plusIdx > SEPARATOR_POSITION || plusIdx % 2 != 0) return null
        val stripped = cleaned.replace(SEPARATOR.toString(), "").trimEnd(PADDING_CHARACTER)
        if (stripped.length < 4 || stripped.length % 2 != 0) return null
        var latLow = -90.0
        var lngLow = -180.0
        var placeVal = 20.0
        var res = 20.0
        var i = 0
        while (i < stripped.length && i < 10) {
            val latIdx = CODE_ALPHABET.indexOf(stripped[i])
            val lngIdx = CODE_ALPHABET.indexOf(stripped[i + 1])
            if (latIdx < 0 || lngIdx < 0) return null
            val step = PAIR_RESOLUTIONS.getOrElse(i / 2) { placeVal }
            latLow += latIdx * step
            lngLow += lngIdx * step
            res = step
            placeVal = step / ENCODING_BASE
            i += 2
        }
        val centerLat = latLow + res / 2.0
        val centerLng = lngLow + res / 2.0
        return if (LandmarkAddress.isValid(centerLat, centerLng)) Pair(centerLat, centerLng) else null
    }
}

/**
 * 🕌 CustomLandmarkStore
 * مخزن محلي + سحابي مشترك (community_places) للمعالم والمنازل والأشخاص والمحلات والمدارس والمقرات الحكومية،
 * لتظهر لجميع المستخدمين في البحث حتى للأماكن والأشخاص غير المسجلين كمزودي خدمة.
 */
data class CustomLandmark(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val kind: String = "معلم",
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long = System.currentTimeMillis(),
    val plusCode: String = OpenLocationCodeUtil.encode(latitude, longitude)
)

object CustomLandmarkStore {
    private const val FILE_NAME = "custom_landmarks.json"
    private const val COMMUNITY_CACHE_FILE = "community_places_cache.json"
    private val lock = Any()
    @Volatile private var lastCloudSyncAt = 0L

    fun getAll(context: Context): List<CustomLandmark> {
        synchronized(lock) {
            val file = File(context.applicationContext.filesDir, FILE_NAME)
            val localList = readListFromFile(file)
            val communityFile = File(context.applicationContext.filesDir, COMMUNITY_CACHE_FILE)
            val communityList = readListFromFile(communityFile)
            return (localList + communityList).distinctBy {
                "${it.name}_${String.format(Locale.US, "%.4f_%.4f", it.latitude, it.longitude)}"
            }
        }
    }

    private fun readListFromFile(file: File): List<CustomLandmark> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            val out = ArrayList<CustomLandmark>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                val lat = o.optDouble("latitude", 0.0)
                val lng = o.optDouble("longitude", 0.0)
                if (name.isBlank() || !LandmarkAddress.isValid(lat, lng)) continue
                val pc = o.optString("plusCode").ifBlank { OpenLocationCodeUtil.encode(lat, lng) }
                out.add(
                    CustomLandmark(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        name = name,
                        kind = o.optString("kind").ifBlank { "معلم" },
                        latitude = lat,
                        longitude = lng,
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        plusCode = pc
                    )
                )
            }
            out
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun writeListToFile(file: File, items: List<CustomLandmark>, maxItems: Int = 300) {
        val arr = JSONArray()
        items.take(maxItems).forEach { lm ->
            arr.put(
                JSONObject()
                    .put("id", lm.id)
                    .put("name", lm.name)
                    .put("kind", lm.kind)
                    .put("latitude", lm.latitude)
                    .put("longitude", lm.longitude)
                    .put("createdAt", lm.createdAt)
                    .put("plusCode", lm.plusCode)
            )
        }
        file.writeText(arr.toString())
    }

    fun add(
        context: Context,
        name: String,
        kind: String,
        latitude: Double,
        longitude: Double,
        sharePublic: Boolean = false
    ): CustomLandmark? {
        val cleanName = name.trim()
        if (cleanName.length < 2 || !LandmarkAddress.isValid(latitude, longitude)) return null
        val resolvedKind = kind.trim().ifBlank { "معلم" }
        val item = CustomLandmark(
            name = cleanName,
            kind = resolvedKind,
            latitude = latitude,
            longitude = longitude,
            plusCode = OpenLocationCodeUtil.encode(latitude, longitude)
        )
        synchronized(lock) {
            val file = File(context.applicationContext.filesDir, FILE_NAME)
            val existing = readListFromFile(file).filterNot {
                it.name == cleanName &&
                    HaversinePrecisionNavigator.calculateDistance(it.latitude, it.longitude, latitude, longitude) < 40.0
            }.toMutableList()
            existing.add(0, item)
            writeListToFile(file, existing, 250)
        }
        if (sharePublic) {
            publishToCommunityPlaces(item)
        }
        return item
    }

    fun publishToCommunityPlaces(item: CustomLandmark) {
        try {
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
            val doc = hashMapOf(
                "ownerUid" to uid,
                "name" to item.name,
                "nameNorm" to ArabicNormalizer.normalize(item.name),
                "kind" to item.kind,
                "category" to item.kind,
                "lat" to item.latitude,
                "lng" to item.longitude,
                "plusCode" to item.plusCode,
                "createdAt" to item.createdAt
            )
            FirebaseFirestore.getInstance()
                .collection("community_places")
                .document(item.id)
                .set(doc)
        } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("CustomLandmarkStore", ignoredErr) }
    }

    suspend fun searchOnlineCommunityPlaces(context: Context, query: String): List<RealValhallaNavigator.SearchAddressResult> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()
        val nq = ArabicNormalizer.normalize(clean)
        val tokens = nq.split(" ").filter { it.length >= 2 }
        return try {
            val now = System.currentTimeMillis()
            val cacheFile = File(context.applicationContext.filesDir, COMMUNITY_CACHE_FILE)
            if (now - lastCloudSyncAt > 3 * 60_000L) {
                val snap = withTimeout(4_000L) {
                    FirebaseFirestore.getInstance()
                        .collection("community_places")
                        .limit(200)
                        .get()
                        .await()
                }
                val downloaded = snap.documents.mapNotNull { doc ->
                    val name = doc.getString("name")?.trim().orEmpty()
                    val lat = doc.getDouble("lat") ?: return@mapNotNull null
                    val lng = doc.getDouble("lng") ?: return@mapNotNull null
                    if (name.isBlank() || !LandmarkAddress.isValid(lat, lng)) return@mapNotNull null
                    CustomLandmark(
                        id = doc.id,
                        name = name,
                        kind = doc.getString("kind")?.ifBlank { "مكان مشترك" } ?: "مكان مشترك",
                        latitude = lat,
                        longitude = lng,
                        createdAt = doc.getLong("createdAt") ?: now,
                        plusCode = doc.getString("plusCode")?.ifBlank { OpenLocationCodeUtil.encode(lat, lng) }
                            ?: OpenLocationCodeUtil.encode(lat, lng)
                    )
                }
                if (downloaded.isNotEmpty()) {
                    synchronized(lock) { writeListToFile(cacheFile, downloaded, 400) }
                    lastCloudSyncAt = now
                }
            }
            val list = synchronized(lock) { readListFromFile(cacheFile) }
            list.filter { lm ->
                val nl = ArabicNormalizer.normalize(lm.name)
                val nk = ArabicNormalizer.normalize(lm.kind)
                nl.contains(nq) || nk.contains(nq) ||
                    lm.plusCode.equals(clean, ignoreCase = true) ||
                    (tokens.isNotEmpty() && tokens.all { nl.contains(it) || nk.contains(it) })
            }.take(15).map { lm ->
                RealValhallaNavigator.SearchAddressResult(
                    displayName = "${lm.name} (${lm.kind} · ${lm.plusCode})",
                    shortName = lm.name,
                    latitude = lm.latitude,
                    longitude = lm.longitude,
                    type = "community_place",
                    icon = if (lm.kind.contains("شخص")) "👤" else if (lm.kind.contains("بيت") || lm.kind.contains("منزل")) "🏠" else "📌"
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun nearby(context: Context, lat: Double, lng: Double, maxDistanceM: Double = 15_000.0): List<LandmarkCandidate> {
        if (!LandmarkAddress.isValid(lat, lng)) return emptyList()
        return getAll(context).mapNotNull { lm ->
            val d = HaversinePrecisionNavigator.calculateDistance(lat, lng, lm.latitude, lm.longitude)
            if (d <= maxDistanceM) LandmarkCandidate(lm.name, lm.latitude, lm.longitude, lm.kind, d) else null
        }.sortedBy { it.distanceM }
    }

    fun search(context: Context, query: String): List<RealValhallaNavigator.SearchAddressResult> {
        val raw = query.trim()
        if (raw.length < 2) return emptyList()
        val nq = ArabicNormalizer.normalize(raw)
        val tokens = nq.split(" ").filter { it.length >= 2 }
        return getAll(context).filter { lm ->
            val nl = ArabicNormalizer.normalize(lm.name)
            val nk = ArabicNormalizer.normalize(lm.kind)
            nl.contains(nq) || nk.contains(nq) ||
                lm.plusCode.equals(raw, ignoreCase = true) ||
                (tokens.isNotEmpty() && tokens.all { nl.contains(it) || nk.contains(it) })
        }.take(15).map { lm ->
            RealValhallaNavigator.SearchAddressResult(
                displayName = "${lm.name} (${lm.kind} · ${lm.plusCode})",
                shortName = lm.name,
                latitude = lm.latitude,
                longitude = lm.longitude,
                type = "custom_landmark",
                icon = if (lm.kind.contains("شخص")) "👤" else if (lm.kind.contains("بيت") || lm.kind.contains("منزل")) "🏠" else "📌"
            )
        }
    }
}
