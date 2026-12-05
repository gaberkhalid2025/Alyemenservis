package com.example.utils

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * بيانات فحص اتصال كل سيرفر خريطة
 */
data class HostProbe(
    val name: String,
    val url: String,
    val ok: Boolean,
    val ms: Long,
    val code: Int
)

/**
 * 🛰️ TileReachability
 * أداة تشخيص وصولية خوادم الخرائط والبلاطات والأوفلاين في اليمن (المستند 86 - القسم 2).
 * تفحص الخوادم الـ12 الأساسية وتقيس زمن الاستجابة والرموز لكشف المحجوب والبطيء بدقة.
 */
object TileReachability {

    val PROBES = listOf(
        "OSM (خرائط الشوارع)" to "https://tile.openstreetmap.org/5/19/14.png",
        "OSM فرنسا (HOT)" to "https://a.tile.openstreetmap.fr/hot/5/19/14.png",
        "OpenTopoMap" to "https://a.tile.opentopomap.org/5/19/14.png",
        "Esri (أقمار)" to "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/5/14/19",
        "NASA GIBS" to "https://gibs.earthdata.nasa.gov/wmts/epsg3857/best/BlueMarble_ShadedRelief_Bathymetry/default/GoogleMapsCompatible_Level8/5/14/19.jpeg",
        "EOX Sentinel" to "https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless_3857/default/g/5/14/19.jpg",
        "OpenFreeMap (متجه)" to "https://tiles.openfreemap.org/styles/liberty",
        "Overpass (بحث)" to "https://overpass-api.de/api/status",
        "Nominatim (بحث)" to "https://nominatim.openstreetmap.org/status",
        "Photon (بحث)" to "https://photon.komoot.io/api/?q=sanaa&limit=1",
        "GitHub (حزم الأوفلاين)" to "https://github.com",
        "Firebase" to "https://firestore.googleapis.com"
    )

    suspend fun run(): List<HostProbe> = coroutineScope {
        PROBES.map { (name, url) ->
            async(Dispatchers.IO) { probe(name, url) }
        }.awaitAll()
    }

    private fun probe(name: String, url: String): HostProbe {
        val t0 = SystemClock.elapsedRealtime()
        return try {
            val c = TileHttp.client.newBuilder()
                .callTimeout(9, TimeUnit.SECONDS)
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .build()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "AlYemenServicesApp/1.0 (Android)")
                .build()
            c.newCall(req).execute().use { response ->
                val elapsed = SystemClock.elapsedRealtime() - t0
                HostProbe(name, url, response.isSuccessful, elapsed, response.code)
            }
        } catch (e: Exception) {
            val elapsed = SystemClock.elapsedRealtime() - t0
            HostProbe(name, url, false, elapsed, -1)
        }
    }

    fun report(list: List<HostProbe>): String = list.joinToString("\n") {
        val status = if (it.ok) "✅" else "❌"
        val timeOrCode = if (it.ok) "${it.ms}ms" else if (it.code > 0) "رمز ${it.code}" else "تعذر الاتصال"
        "$status ${it.name}: $timeOrCode"
    }
}

/**
 * 🎯 TileProviderSelector
 * يحدد ترتيب المصادر الأسرع تلقائياً واستبعاد ما فشل (المستند 86 - القسم 3).
 */
object TileProviderSelector {

    /** مصادر الشوارع بترتيب الأسرع، ويستبعد ما فشل تماماً */
    fun streetsOrder(probes: List<HostProbe>): List<String> {
        val working = probes.filter { it.ok && (it.name.startsWith("OSM") || it.name.contains("HOT") || it.name.contains("OpenTopo")) }
            .sortedBy { it.ms }
            .map {
                when {
                    it.name.contains("HOT") -> "HOT"
                    it.name.contains("OpenTopo") -> "TOPO"
                    else -> "OSM"
                }
            }
        return working.ifEmpty { listOf("OSM", "HOT", "TOPO") }
    }

    /** فحص جاهزية سيرفرات الأقمار الصناعية */
    fun hasSatellite(probes: List<HostProbe>): Boolean =
        probes.any { (it.name.startsWith("Esri") || it.name.contains("EOX")) && it.ok }
}
