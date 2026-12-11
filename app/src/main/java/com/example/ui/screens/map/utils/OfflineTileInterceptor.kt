package com.example.ui.screens.map.utils

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.util.Log
import android.webkit.WebResourceResponse
import com.example.utils.HostHealth
import com.example.utils.TileHttp
import com.example.utils.TileStreaming
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException

// [نظام خرائط وملاحة عالمي - ملكنا]
object OfflineTileInterceptor {

    private const val TAG = "TileInterceptor"
    private const val MBTILES_PATH = "maps/yemen.mbtiles"      // داخل filesDir
    private const val USER_AGENT = "AlYemenServicesApp/1.0 (+https://alyemenservices.app; Android)"
    private const val GOOGLE_USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    private const val MAX_TILE_BYTES = 2 * 1024 * 1024
    private const val CACHE_TTL_MS = 30L * 24L * 3600L * 1000L // 30 يوماً لتوفير الباقة
    private const val MAX_DISK_CACHE_BYTES = 120L * 1024L * 1024L
    private const val CACHE_VERSION = 9

    private val CACHEABLE_HOSTS = setOf(
        "mt0.google.com",
        "mt1.google.com",
        "mt2.google.com",
        "mt3.google.com",
        "mt.google.com",
        "tile.openstreetmap.org",
        "tile.openstreetmap.de",
        "tile.openstreetmap.fr",
        "tile.opentopomap.org",
        "server.arcgisonline.com",
        "services.arcgisonline.com",
        "clarity.maptiles.arcgis.com",
        "tiles.maps.eox.at",
        "s3.amazonaws.com",
        "tiles.openfreemap.org",
        "gibs.earthdata.nasa.gov",
        "view.eumetsat.int",
        "realearth.ssec.wisc.edu",
        "tilecache.rainviewer.com"
    )

    fun migrateCacheIfNeeded(context: Context) {
        val prefs = context.getSharedPreferences("tile_cache_meta", Context.MODE_PRIVATE)
        if (prefs.getInt("v", 0) < CACHE_VERSION) {
            try {
                OfflineMapManager.getTileCacheDir(context).deleteRecursively()
            } catch (_: Exception) {}
            prefs.edit().putInt("v", CACHE_VERSION).putBoolean("clear_webview", true).apply()
        }
    }

    private fun isCacheable(tile: Tile, host: String, contentType: String?, bytes: ByteArray): Boolean {
        val allowedHost = host in CACHEABLE_HOSTS ||
            host.endsWith(".google.com") ||
            host.contains("openstreetmap") ||
            host.contains("arcgisonline.com") ||
            tile.isCustomServer
        if (tile.isBinaryPayload) {
            return allowedHost && bytes.size in 16..1_800_000
        }
        return allowedHost &&
            bytes.size in 300..900_000 && (contentType == null || contentType.startsWith("image/"))
    }

    private data class CachedTile(val bytes: ByteArray, val mime: String)
    private val memoryCache = object : android.util.LruCache<String, CachedTile>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: CachedTile): Int = value.bytes.size
    }
    @Volatile private var lastPruneAt = 0L
    private val pruneRunning = java.util.concurrent.atomic.AtomicBoolean(false)

    private val CORS_HEADERS = mapOf(
        "Access-Control-Allow-Origin" to "*",
        "Access-Control-Allow-Methods" to "GET, HEAD, OPTIONS",
        "Access-Control-Allow-Headers" to "*",
        "Cache-Control" to "public, max-age=2592000"
    )

    private val OSM = Regex("^https://(?:[a-c]\\.)?tile\\.openstreetmap\\.org/(\\d+)/(\\d+)/(\\d+)\\.png$")
    private val OSM_DE = Regex("^https://tile\\.openstreetmap\\.de/(\\d+)/(\\d+)/(\\d+)\\.png$")
    private val HOT = Regex("^https://[a-c]\\.tile\\.openstreetmap\\.fr/hot/(\\d+)/(\\d+)/(\\d+)\\.png$")
    private val TOPO = Regex("^https://[a-c]\\.tile\\.opentopomap\\.org/(\\d+)/(\\d+)/(\\d+)\\.png$")
    private val ESRI_TOPO = Regex("^https://(?:server|services)\\.arcgisonline\\.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/(\\d+)/(\\d+)/(\\d+)$")
    private val SAT = Regex("^https://(?:server|services)\\.arcgisonline\\.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/(\\d+)/(\\d+)/(\\d+)$")
    private val SAT_CLARITY = Regex("^https://clarity\\.maptiles\\.arcgis\\.com/arcgis/rest/services/World_Imagery/MapServer/tile/(\\d+)/(\\d+)/(\\d+)$")
    private val VELA = Regex("^https://(?:server|services)\\.arcgisonline\\.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/(\\d+)/(\\d+)/(\\d+)$")
    private val ESRI_LABELS = Regex("^https://(?:server|services)\\.arcgisonline\\.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/(\\d+)/(\\d+)/(\\d+)$")
    private val ESRI_TRANS = Regex("^https://(?:server|services)\\.arcgisonline\\.com/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/(\\d+)/(\\d+)/(\\d+)$")
    private val EOX = Regex("^https://tiles\\.maps\\.eox\\.at/wmts/1\\.0\\.0/s2cloudless_3857/default/GoogleMapsCompatible/(\\d+)/(\\d+)/(\\d+)\\.jpg$")
    private val DEM_TERRARIUM = Regex("^https://s3\\.amazonaws\\.com/elevation-tiles-prod/terrarium/(\\d+)/(\\d+)/(\\d+)\\.png$")
    private val OFM_VECTOR = Regex("^https://tiles\\.openfreemap\\.org/planet/(?:[A-Za-z0-9._-]+/)?(\\d+)/(\\d+)/(\\d+)\\.pbf$")
    private val OFM_FONT = Regex("^https://tiles\\.openfreemap\\.org/fonts/([^/?#]+)/(\\d+-\\d+)\\.pbf$")
    private val GIBS = Regex("^https://gibs\\.earthdata\\.nasa\\.gov/wmts/epsg3857/best/([^/]+)/default/[^/]+/GoogleMapsCompatible_Level\\d+/(\\d+)/(\\d+)/(\\d+)\\.(jpg|png)$")
    private val REALEARTH = Regex("^https://realearth\\.ssec\\.wisc\\.edu/tiles/([^/]+)/(\\d+)/(\\d+)/(\\d+)\\.png$")
    private val EUMET_WMS = Regex("^https://view\\.eumetsat\\.int/geoserver/wms\\?.*$")
    private val RAINVIEWER = Regex("^https://tilecache\\.rainviewer\\.com/v2/radar/(\\d+)/(\\d+)/(\\d+)/(\\d+)/(\\d+)/\\d+_\\d+\\.png$")

    private val GOOGLE_TILE_HOST = Regex("^mt\\d*\\.google\\.com$")

    internal fun isSupportedRemoteTileUrl(url: String, context: Context? = null): Boolean =
        parse(url, context) != null

    private data class Tile(
        val source: String,
        val z: Int,
        val x: Int,
        val y: Int,
        val ext: String,
        val mime: String,
        val customRelativePath: String? = null,
        val isCustomServer: Boolean = false
    ) {
        val key: String get() = customRelativePath ?: "$source/$z/$x/$y"
        val isSatelliteFamily: Boolean get() = source == "sat" || source == "sat_clarity" || source == "gsat_y" || source == "gsat_s" || source == "gsat_h"
        val isBinaryPayload: Boolean get() = source == "ofm_vec" || source == "ofm_font" || ext == "pbf" || ext == "mvt"
        val isOverlay: Boolean
            get() = source in setOf("dem", "eox16", "esri_labels", "esri_trans", "ofm_vec", "ofm_font", "eumet") ||
                source.startsWith("gibs_") || source.startsWith("re_") || source.startsWith("rain_")
    }

    private fun parse(url: String, context: Context? = null): Tile? {
        runCatching {
            val uri = Uri.parse(url)
            val host = uri.host.orEmpty().lowercase(java.util.Locale.ROOT)
            if (uri.scheme == "https" && GOOGLE_TILE_HOST.matches(host) && uri.path?.startsWith("/vt") == true) {
                val paramSource = uri.query?.takeIf { it.isNotBlank() }
                    ?: uri.path?.substringAfter("/vt/", "")?.takeIf { it.contains("=") }.orEmpty()
                val params = paramSource.split("&").mapNotNull { pair ->
                    val idx = pair.indexOf('=')
                    if (idx > 0) pair.substring(0, idx) to Uri.decode(pair.substring(idx + 1)) else null
                }.toMap()
                val z = params["z"]?.toIntOrNull()
                val x = params["x"]?.toIntOrNull()
                val y = params["y"]?.toIntOrNull()
                val lyrs = params["lyrs"].orEmpty().replace(Regex("[^A-Za-z0-9_-]"), "").ifBlank { "y" }
                if (z != null && x != null && y != null && z in 0..22 && x >= 0 && y >= 0) {
                    return Tile("gsat_$lyrs", z, x, y, "jpg", "image/jpeg")
                }
            }
        }
        OSM.matchEntire(url)?.let { return Tile("osm", it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toInt(), "png", "image/png") }
        OSM_DE.matchEntire(url)?.let { return Tile("osm_de", it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toInt(), "png", "image/png") }
        HOT.matchEntire(url)?.let { return Tile("hot", it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toInt(), "png", "image/png") }
        TOPO.matchEntire(url)?.let { return Tile("topo", it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toInt(), "png", "image/png") }
        DEM_TERRARIUM.matchEntire(url)?.let { return Tile("dem", it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toInt(), "png", "image/png") }
        OFM_VECTOR.matchEntire(url)?.let { return Tile("ofm_vec", it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toInt(), "pbf", "application/x-protobuf") }
        OFM_FONT.matchEntire(url)?.let {
            val safeFont = Uri.decode(it.groupValues[1]).replace(Regex("[^A-Za-z0-9._,-]+"), "_").take(80)
            val range = it.groupValues[2]
            if (safeFont.isNotBlank() && !safeFont.contains("..")) {
                return Tile("ofm_font", 0, 0, 0, "pbf", "application/x-protobuf", "ofm_fonts/$safeFont/$range.pbf")
            }
        }
        // Esri & EOX: {z}/{y}/{x}
        ESRI_TOPO.matchEntire(url)?.let { return Tile("esri_topo", it.groupValues[1].toInt(), it.groupValues[3].toInt(), it.groupValues[2].toInt(), "jpg", "image/jpeg") }
        VELA.matchEntire(url)?.let { return Tile("vela_esri", it.groupValues[1].toInt(), it.groupValues[3].toInt(), it.groupValues[2].toInt(), "jpg", "image/jpeg") }
        SAT.matchEntire(url)?.let { return Tile("sat", it.groupValues[1].toInt(), it.groupValues[3].toInt(), it.groupValues[2].toInt(), "jpg", "image/jpeg") }
        SAT_CLARITY.matchEntire(url)?.let { return Tile("sat_clarity", it.groupValues[1].toInt(), it.groupValues[3].toInt(), it.groupValues[2].toInt(), "jpg", "image/jpeg") }
        ESRI_LABELS.matchEntire(url)?.let { return Tile("esri_labels", it.groupValues[1].toInt(), it.groupValues[3].toInt(), it.groupValues[2].toInt(), "png", "image/png") }
        ESRI_TRANS.matchEntire(url)?.let { return Tile("esri_trans", it.groupValues[1].toInt(), it.groupValues[3].toInt(), it.groupValues[2].toInt(), "png", "image/png") }
        EOX.matchEntire(url)?.let { return Tile("eox16", it.groupValues[1].toInt(), it.groupValues[3].toInt(), it.groupValues[2].toInt(), "jpg", "image/jpeg") }
        GIBS.matchEntire(url)?.let {
            val layer = it.groupValues[1].replace(Regex("[^A-Za-z0-9._-]+"), "_").take(36)
            val ext = it.groupValues[5]
            val mime = if (ext == "png") "image/png" else "image/jpeg"
            return Tile("gibs_$layer", it.groupValues[2].toInt(), it.groupValues[4].toInt(), it.groupValues[3].toInt(), ext, mime)
        }
        REALEARTH.matchEntire(url)?.let {
            val feed = it.groupValues[1].replace(Regex("[^A-Za-z0-9._-]+"), "_").take(24)
            return Tile("re_$feed", it.groupValues[2].toInt(), it.groupValues[3].toInt(), it.groupValues[4].toInt(), "png", "image/png")
        }
        RAINVIEWER.matchEntire(url)?.let {
            val ts = it.groupValues[1].take(14)
            return Tile("rain_$ts", it.groupValues[3].toInt(), it.groupValues[4].toInt(), it.groupValues[5].toInt(), "png", "image/png")
        }
        if (EUMET_WMS.matches(url)) {
            val hash = url.hashCode().toUInt().toString(16)
            return Tile("eumet", 0, 0, 0, "png", "image/png", "eumet/$hash.png")
        }
        if (context != null) {
            MapCustomLayerPrefs.parseCustomTileCoords(context, url)?.let { custom ->
                return Tile(custom.source, custom.z, custom.x, custom.y, custom.ext, custom.mime, isCustomServer = true)
            }
        }
        return null
    }

    private fun mirrorUrls(t: Tile): List<Pair<String, String>> = when (t.source) {
        "osm" -> listOf(
            "https://tile.openstreetmap.de/${t.z}/${t.x}/${t.y}.png" to "image/png"
        )
        "hot" -> listOf(
            "https://tile.openstreetmap.de/${t.z}/${t.x}/${t.y}.png" to "image/png"
        )
        "topo" -> listOf(
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/${t.z}/${t.y}/${t.x}" to "image/jpeg"
        )
        "vela_esri" -> listOf(
            "https://services.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/${t.z}/${t.y}/${t.x}" to "image/jpeg"
        )
        "gsat_m" -> listOf(
            "https://mt1.google.com/vt/lyrs=m&hl=ar&x=${t.x}&y=${t.y}&z=${t.z}" to "image/jpeg",
            "https://tile.openstreetmap.org/${t.z}/${t.x}/${t.y}.png" to "image/png",
            "https://tile.openstreetmap.de/${t.z}/${t.x}/${t.y}.png" to "image/png"
        )
        "gsat_y", "gsat_s", "gsat_h" -> listOf(
            "https://mt1.google.com/vt/lyrs=y&hl=ar&x=${t.x}&y=${t.y}&z=${t.z}" to "image/jpeg",
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/${t.z}/${t.y}/${t.x}" to "image/jpeg",
            "https://clarity.maptiles.arcgis.com/arcgis/rest/services/World_Imagery/MapServer/tile/${t.z}/${t.y}/${t.x}" to "image/jpeg"
        )
        "sat" -> listOf(
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/${t.z}/${t.y}/${t.x}" to "image/jpeg",
            "https://clarity.maptiles.arcgis.com/arcgis/rest/services/World_Imagery/MapServer/tile/${t.z}/${t.y}/${t.x}" to "image/jpeg"
        )
        "sat_clarity" -> listOf(
            "https://clarity.maptiles.arcgis.com/arcgis/rest/services/World_Imagery/MapServer/tile/${t.z}/${t.y}/${t.x}" to "image/jpeg",
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/${t.z}/${t.y}/${t.x}" to "image/jpeg"
        )
        "ofm_vec" -> {
            val tpl = resolveOpenFreeMapTemplate()
            if (tpl != null) {
                val resolved = tpl
                    .replace("{z}", t.z.toString())
                    .replace("{x}", t.x.toString())
                    .replace("{y}", t.y.toString())
                listOf(resolved to "application/x-protobuf")
            } else emptyList()
        }
        else -> emptyList()
    }

    @Volatile private var ofmLiveTemplate: String? = null
    @Volatile private var ofmTemplateAttemptedAt: Long = 0L

    private fun resolveOpenFreeMapTemplate(): String? {
        ofmLiveTemplate?.let { return it }
        val now = System.currentTimeMillis()
        if (now - ofmTemplateAttemptedAt < 60_000L) return null
        ofmTemplateAttemptedAt = now
        return runCatching {
            val req = Request.Builder()
                .url("https://tiles.openfreemap.org/planet")
                .header("User-Agent", USER_AGENT)
                .build()
            TileHttp.tileDownloadClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                val tilesArr = org.json.JSONObject(body).optJSONArray("tiles") ?: return null
                val first = tilesArr.optString(0).trim()
                if (first.startsWith("https://") && first.contains("{z}")) {
                    ofmLiveTemplate = first
                    first
                } else null
            }
        }.getOrNull()
    }

    private fun isValidBinaryTileBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 12 || bytes.size > MAX_TILE_BYTES) return false
        val first = bytes[0]
        // Reject HTML/XML error payloads masquerading as protobuf
        return first != '<'.code.toByte()
    }

    private fun isValidPayloadForTile(t: Tile, bytes: ByteArray): Boolean =
        if (t.isBinaryPayload) isValidBinaryTileBytes(bytes) else isValidImageBytes(bytes)

    private fun isValidImageBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 64) return false
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isJpg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
        val isWebp = bytes.size >= 12 && bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() && bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte()
        return isPng || isJpg || isWebp
    }

    /**
     * يكتشف ويرفض البلاطات البيضاء أو الرمادية الفارغة ("Map data not yet available") أو السوداء تماماً
     * لمنع ظهور مربعات بيضاء/سوداء متقطعة على الخريطة.
     */
    private fun isUniformPlaceholderTile(t: Tile, bytes: ByteArray): Boolean {
        if (t.isOverlay || t.isBinaryPayload) return false
        val sizeThreshold = if (t.isSatelliteFamily) 4_500 else 1_400
        if (bytes.size > sizeThreshold) return false
        return try {
            val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return true
            try {
                val w = bmp.width
                val h = bmp.height
                if (w < 8 || h < 8) return true
                var minLum = 255
                var maxLum = 0
                var greyLightCount = 0
                var pitchBlackCount = 0
                var total = 0
                val stepX = (w / 5).coerceAtLeast(1)
                val stepY = (h / 5).coerceAtLeast(1)
                var y = stepY
                while (y < h - 1) {
                    var x = stepX
                    while (x < w - 1) {
                        val px = bmp.getPixel(x, y)
                        val r = (px ushr 16) and 0xFF
                        val g = (px ushr 8) and 0xFF
                        val b = px and 0xFF
                        val lum = (r * 299 + g * 587 + b * 114) / 1000
                        if (lum < minLum) minLum = lum
                        if (lum > maxLum) maxLum = lum
                        val maxDiff = maxOf(kotlin.math.abs(r - g), kotlin.math.abs(g - b), kotlin.math.abs(r - b))
                        if (lum >= 205 && maxDiff <= 8) greyLightCount++
                        if (lum <= 8) pitchBlackCount++
                        total++
                        x += stepX
                    }
                    y += stepY
                }
                if (total == 0) return false
                val spread = maxLum - minLum
                (spread <= 8 && (maxLum >= 215 || minLum <= 8)) ||
                    (t.isSatelliteFamily && (greyLightCount * 100 / total) >= 92) ||
                    (t.isSatelliteFamily && (pitchBlackCount * 100 / total) >= 94)
            } finally {
                bmp.recycle()
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun findSameFamilyCachedTile(context: Context, requested: Tile): Pair<ByteArray, String>? {
        if (requested.isOverlay || requested.isBinaryPayload) return null
        val fallbackOrder = when {
            requested.isSatelliteFamily -> buildList {
                add("gsat_y" to ("jpg" to "image/jpeg"))
                add("sat" to ("jpg" to "image/jpeg"))
                add("sat_clarity" to ("jpg" to "image/jpeg"))
                if (requested.z <= 14) add("eox16" to ("jpg" to "image/jpeg"))
            }
            requested.source == "topo" || requested.source == "esri_topo" -> listOf(
                "topo" to ("png" to "image/png"),
                "esri_topo" to ("jpg" to "image/jpeg")
            )
            requested.source == "vela_esri" -> listOf(
                "vela_esri" to ("jpg" to "image/jpeg")
            )
            requested.source == "gsat_m" -> listOf(
                "gsat_m" to ("jpg" to "image/jpeg"),
                "osm" to ("png" to "image/png"),
                "hot" to ("png" to "image/png")
            )
            else -> listOf(
                "osm" to ("png" to "image/png"),
                "hot" to ("png" to "image/png")
            )
        }

        // 1) قص البلاطة الأم من نفس المصدر أولاً (حتى dz=10 لدعم Over-Zoom بلا انقطاع)
        for (dz in 1..10) {
            if (requested.z - dz < 2) break
            val pz = requested.z - dz
            val scale = 1 shl dz
            val px = requested.x ushr dz
            val py = requested.y ushr dz
            val subX = requested.x and (scale - 1)
            val subY = requested.y and (scale - 1)
            val ownParent = if (requested.source == "osm") {
                readMbtile(context, Tile("osm", pz, px, py, "png", "image/png"))
                    ?: File(OfflineMapManager.getTileCacheDir(context), "osm/$pz/$px/$py.png").takeIf { it.exists() && it.length() > 0 }?.readBytes()
            } else {
                File(OfflineMapManager.getTileCacheDir(context), "${requested.source}/$pz/$px/$py.${requested.ext}").takeIf { it.exists() && it.length() > 0 }?.readBytes()
            }
            if (ownParent != null && isValidImageBytes(ownParent) && !isUniformPlaceholderTile(requested, ownParent)) {
                cropTileQuadrant(ownParent, scale, subX, subY)?.let { cropped ->
                    return cropped to "image/jpeg"
                }
            }
        }

        // 2) نفس المستوى من البدائل المتجانسة (شوارع <-> شوارع، أقمار <-> أقمار)
        for ((src, extMime) in fallbackOrder) {
            if (src == requested.source) continue
            if (src == "osm") {
                readMbtile(context, requested.copy(source = "osm", ext = "png", mime = "image/png"))?.let {
                    if (isValidImageBytes(it) && !isUniformPlaceholderTile(requested, it)) return it to "image/png"
                }
            }
            val f = File(OfflineMapManager.getTileCacheDir(context), "$src/${requested.z}/${requested.x}/${requested.y}.${extMime.first}")
            if (f.exists() && f.length() > 0) {
                val b = f.readBytes()
                if (isValidImageBytes(b) && !isUniformPlaceholderTile(requested, b)) return b to extMime.second
            }
        }

        // 3) قص البلاطة الأم من البديل المتجانس (بدون خلط صور الأقمار مع الشوارع إطلاقاً)
        for (dz in 1..10) {
            if (requested.z - dz < 2) break
            val pz = requested.z - dz
            val scale = 1 shl dz
            val px = requested.x ushr dz
            val py = requested.y ushr dz
            val subX = requested.x and (scale - 1)
            val subY = requested.y and (scale - 1)
            for ((src, extMime) in fallbackOrder) {
                if (src == requested.source) continue
                val parentBytes = if (src == "osm") {
                    readMbtile(context, Tile("osm", pz, px, py, "png", "image/png"))
                        ?: File(OfflineMapManager.getTileCacheDir(context), "osm/$pz/$px/$py.png").takeIf { it.exists() && it.length() > 0 }?.readBytes()
                } else {
                    File(OfflineMapManager.getTileCacheDir(context), "$src/$pz/$px/$py.${extMime.first}").takeIf { it.exists() && it.length() > 0 }?.readBytes()
                }
                if (parentBytes != null && isValidImageBytes(parentBytes) && !isUniformPlaceholderTile(requested, parentBytes)) {
                    cropTileQuadrant(parentBytes, scale, subX, subY)?.let { cropped ->
                        return cropped to "image/jpeg"
                    }
                }
            }
        }

        // 4) تجميع بلاطة التكبير المنخفض من البلاطات الفرعية المخزنة (Child-to-Parent) مع خلفية متوافقة غير سوداء
        if (requested.z in 4..16) {
            composeFromChildTiles(context, requested, fallbackOrder)?.let { return it }
        }
        return null
    }

    private fun composeFromChildTiles(
        context: Context,
        requested: Tile,
        fallbackOrder: List<Pair<String, Pair<String, String>>>
    ): Pair<ByteArray, String>? {
        val cacheDir = OfflineMapManager.getTileCacheDir(context)
        val orderedSources = buildList {
            add(requested.source to (requested.ext to requested.mime))
            fallbackOrder.forEach { if (it.first != requested.source) add(it) }
        }
        for (dz in 1..3) {
            val cz = requested.z + dz
            if (cz > 18) break
            val scale = 1 shl dz
            val cellSize = 256 / scale
            val baseCx = requested.x shl dz
            val baseCy = requested.y shl dz
            val foundTiles = ArrayList<Triple<Int, Int, ByteArray>>(4)
            for (subX in 0 until scale) {
                for (subY in 0 until scale) {
                    val cx = baseCx + subX
                    val cy = baseCy + subY
                    var childBytes: ByteArray? = null
                    for ((src, extMime) in orderedSources) {
                        val b = if (src == "osm") {
                            readMbtile(context, Tile("osm", cz, cx, cy, "png", "image/png"))
                                ?: File(cacheDir, "osm/$cz/$cx/$cy.png").takeIf { it.exists() && it.length() > 0 }?.readBytes()
                        } else {
                            File(cacheDir, "$src/$cz/$cx/$cy.${extMime.first}").takeIf { it.exists() && it.length() > 0 }?.readBytes()
                        }
                        if (b != null && isValidImageBytes(b)) {
                            childBytes = b
                            break
                        }
                    }
                    if (childBytes != null) {
                        foundTiles.add(Triple(subX, subY, childBytes))
                    }
                }
            }
            if (foundTiles.isNotEmpty()) {
                return try {
                    val outBmp = android.graphics.Bitmap.createBitmap(256, 256, android.graphics.Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(outBmp)
                    val neutralBg = if (requested.isSatelliteFamily) "#162235" else "#ECE8DF"
                    canvas.drawColor(android.graphics.Color.parseColor(neutralBg))
                    val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
                    for ((sx, sy, bytes) in foundTiles) {
                        val cb = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
                        try {
                            val dst = android.graphics.Rect(sx * cellSize, sy * cellSize, (sx + 1) * cellSize, (sy + 1) * cellSize)
                            canvas.drawBitmap(cb, null, dst, paint)
                        } finally {
                            cb.recycle()
                        }
                    }
                    val baos = java.io.ByteArrayOutputStream()
                    outBmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 84, baos)
                    outBmp.recycle()
                    baos.toByteArray() to "image/jpeg"
                } catch (_: Throwable) {
                    null
                }
            }
        }
        return null
    }

    private fun cropTileQuadrant(parentBytes: ByteArray, scale: Int, subX: Int, subY: Int): ByteArray? {
        return try {
            val bmp = android.graphics.BitmapFactory.decodeByteArray(parentBytes, 0, parentBytes.size) ?: return null
            val qW = (bmp.width / scale).coerceAtLeast(1)
            val qH = (bmp.height / scale).coerceAtLeast(1)
            val left = (subX * qW).coerceIn(0, bmp.width - qW)
            val top = (subY * qH).coerceIn(0, bmp.height - qH)
            val sub = android.graphics.Bitmap.createBitmap(bmp, left, top, qW, qH)
            val scaled = if (qW != 256 || qH != 256) android.graphics.Bitmap.createScaledBitmap(sub, 256, 256, true) else sub
            val out = java.io.ByteArrayOutputStream()
            scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
            if (scaled !== sub) scaled.recycle()
            if (sub !== bmp) sub.recycle()
            bmp.recycle()
            out.toByteArray()
        } catch (_: Throwable) {
            null
        }
    }

    /** يعيد استجابة البلاطة من الذاكرة أو الكاش المحلي أو الشبكة (مع وضع أوفلاين صارم لـ MapLayer.VALHALLA_OFFLINE). */
    fun intercept(context: Context, url: String, offlineOnly: Boolean = false): WebResourceResponse? {
        val lowerUrl = url.lowercase(java.util.Locale.ROOT)
        if (lowerUrl.contains("cartocdn.com") || lowerUrl.contains("carto.com/basemaps") || lowerUrl.contains("stadiamaps.com")) {
            return TileStreaming.empty(404)
        }
        migrateCacheIfNeeded(context)
        val rawTile = parse(url, context) ?: return null
        val (tile, effectiveUrl) = if (!MapFlags.allowUnofficialGoogleTiles && rawTile.source.startsWith("gsat_")) {
            if (rawTile.source == "gsat_m") {
                Tile("osm", rawTile.z, rawTile.x, rawTile.y, "png", "image/png") to
                    "https://tile.openstreetmap.org/${rawTile.z}/${rawTile.x}/${rawTile.y}.png"
            } else {
                Tile("sat", rawTile.z, rawTile.x, rawTile.y, "jpg", "image/jpeg") to
                    "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/${rawTile.z}/${rawTile.y}/${rawTile.x}"
            }
        } else {
            rawTile to url
        }

        memoryCache.get(tile.key)?.let { cached ->
            return tileResponse(cached.bytes, cached.mime)
        }

        if (tile.source == "osm") {
            readMbtile(context, tile)?.let { bytes ->
                if (isValidImageBytes(bytes)) {
                    memoryCache.put(tile.key, CachedTile(bytes, "image/png"))
                    return tileResponse(bytes, "image/png")
                }
            }
        }

        val cache = cacheFile(context, tile)
        val eco = com.example.utils.MapPowerDataPrefs.isEcoMode(context)
        if (cache.exists() && cache.length() > 0) {
            val age = System.currentTimeMillis() - cache.lastModified()
            if (offlineOnly || eco || age <= CACHE_TTL_MS) {
                val bytes = cache.readBytes()
                if (isValidPayloadForTile(tile, bytes) && (bytes.size > 1200 || !isUniformPlaceholderTile(tile, bytes))) {
                    memoryCache.put(tile.key, CachedTile(bytes, tile.mime))
                    return tileResponse(bytes, tile.mime)
                } else {
                    cache.delete()
                }
            }
        }

        if (offlineOnly) {
            findSameFamilyCachedTile(context, tile)?.let { (bytes, mime) ->
                memoryCache.put(tile.key, CachedTile(bytes, mime))
                return tileResponse(bytes, mime)
            }
            return TileStreaming.empty(404)
        }

        // بث HTTP/2 مباشر عبر TileStreaming + HostHealth على المسار الأساسي
        val primaryHost = try { Uri.parse(effectiveUrl).host.orEmpty() } catch (_: Throwable) { "" }
        val uaForPrimary = if (primaryHost.contains("google.com")) GOOGLE_USER_AGENT else USER_AGENT
        if (primaryHost.isNotBlank() && HostHealth.allow(primaryHost)) {
            val streamed = TileStreaming.fetch(
                url = effectiveUrl,
                host = primaryHost,
                target = cache,
                userAgent = uaForPrimary,
                allowBinaryPayload = tile.isBinaryPayload,
                defaultMime = tile.mime,
                minCacheBytes = if (tile.isBinaryPayload) 16L else 300L,
                cacheableCheck = { ct, bytes ->
                    isValidPayloadForTile(tile, bytes) &&
                        !isUniformPlaceholderTile(tile, bytes) &&
                        isCacheable(tile, primaryHost, ct, bytes)
                }
            )
            if (streamed != null) {
                maybePruneDiskCacheAsync(context)
                return streamed
            }
        }

        // محاولة المرايا المتجانسة (مثلاً OSM DE أو Clarity أو OpenFreeMap TileJSON) عند تعطل المضيف الأساسي
        var mirrorResult: Pair<ByteArray, String>? = null
        for ((mirrorUrl, mirrorMime) in mirrorUrls(tile)) {
            val mHost = try { Uri.parse(mirrorUrl).host.orEmpty() } catch (_: Throwable) { "" }
            if (mHost.isNotBlank() && !HostHealth.allow(mHost)) continue
            val mBytes = download(mirrorUrl, tile)?.takeUnless { isUniformPlaceholderTile(tile, it) }
            if (mBytes != null) {
                HostHealth.ok(mHost)
                if (isCacheable(tile, mHost, mirrorMime, mBytes)) {
                    runCatching { writeAtomically(cache, mBytes) }
                }
                mirrorResult = mBytes to mirrorMime
                break
            } else if (mHost.isNotBlank()) {
                HostHealth.fail(mHost)
            }
        }

        if (mirrorResult != null) {
            val (bytes, mime) = mirrorResult
            memoryCache.put(tile.key, CachedTile(bytes, mime))
            return tileResponse(bytes, mime)
        }

        if (cache.exists() && cache.length() > 0) {
            val old = cache.readBytes()
            if (isValidPayloadForTile(tile, old) && !isUniformPlaceholderTile(tile, old)) {
                memoryCache.put(tile.key, CachedTile(old, tile.mime))
                return tileResponse(old, tile.mime)
            }
        }
        findSameFamilyCachedTile(context, tile)?.let { (fallbackBytes, mime) ->
            memoryCache.put(tile.key, CachedTile(fallbackBytes, mime))
            return tileResponse(fallbackBytes, mime)
        }
        return TileStreaming.empty(504)
    }

    private fun tileResponse(bytes: ByteArray, mime: String) =
        WebResourceResponse(mime, null, 200, "OK", CORS_HEADERS, ByteArrayInputStream(bytes))

    private fun cacheFile(context: Context, t: Tile) =
        File(OfflineMapManager.getTileCacheDir(context), t.customRelativePath ?: "${t.source}/${t.z}/${t.x}/${t.y}.${t.ext}")

    private fun maybePruneDiskCacheAsync(context: Context) {
        val now = System.currentTimeMillis()
        if (now - lastPruneAt < 15 * 60_000L) return
        if (!pruneRunning.compareAndSet(false, true)) return
        lastPruneAt = now
        val appCtx = context.applicationContext
        Thread {
            try {
                val dir = OfflineMapManager.getTileCacheDir(appCtx)
                val files = dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.toList()
                var total = files.sumOf { it.length() }
                if (total > MAX_DISK_CACHE_BYTES) {
                    for (f in files.sortedBy { it.lastModified() }) {
                        if (total <= MAX_DISK_CACHE_BYTES * 8 / 10) break
                        val len = f.length()
                        if (f.delete()) total -= len
                    }
                }
            } catch (_: Throwable) {
            } finally {
                pruneRunning.set(false)
            }
        }.apply { isDaemon = true; start() }
    }

    private fun writeAtomically(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) { tmp.delete() }
    }

    private val failedTileUrls = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private fun isUrlRecentlyFailed(url: String): Boolean {
        val failedAt = failedTileUrls[url] ?: return false
        if (System.currentTimeMillis() - failedAt < 15_000L) return true
        failedTileUrls.remove(url)
        return false
    }

    private fun download(url: String, tile: Tile? = null): ByteArray? {
        if (isUrlRecentlyFailed(url)) return null
        return try {
            val host = try { Uri.parse(url).host.orEmpty() } catch (_: Throwable) { "" }
            val ua = if (host.contains("google.com")) GOOGLE_USER_AGENT else USER_AGENT
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", ua)
                .build()
            TileHttp.tileDownloadClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    failedTileUrls[url] = System.currentTimeMillis()
                    return null
                }
                val ct = resp.header("Content-Type")
                val allowBinary = tile?.isBinaryPayload == true
                if (!allowBinary && ct != null && !ct.startsWith("image/", ignoreCase = true)) {
                    failedTileUrls[url] = System.currentTimeMillis()
                    return null
                }
                val data = resp.body?.bytes() ?: return null
                val valid = if (tile != null) isValidPayloadForTile(tile, data) else isValidImageBytes(data)
                if (data.isEmpty() || data.size > MAX_TILE_BYTES || !valid) {
                    failedTileUrls[url] = System.currentTimeMillis()
                    null
                } else data
            }
        } catch (_: Throwable) {
            failedTileUrls[url] = System.currentTimeMillis()
            null
        }
    }

    // ───────── MBTiles (raster png/jpg، ترميز TMS) ─────────
    @Volatile private var mbtiles: SQLiteDatabase? = null

    fun hasMbtiles(context: Context): Boolean = File(context.filesDir, MBTILES_PATH).exists()

    private fun db(context: Context): SQLiteDatabase? {
        mbtiles?.let { return it }
        synchronized(this) {
            mbtiles?.let { return it }
            val f = File(context.filesDir, MBTILES_PATH)
            if (!f.exists()) return null
            return try {
                SQLiteDatabase.openDatabase(f.absolutePath, null, SQLiteDatabase.OPEN_READONLY).also { mbtiles = it }
            } catch (t: Throwable) {
                Log.e(TAG, "open mbtiles failed: ${t.message}"); null
            }
        }
    }

    private fun readMbtile(context: Context, t: Tile): ByteArray? {
        val database = db(context) ?: return null
        val tmsY = (1 shl t.z) - 1 - t.y
        return try {
            database.rawQuery(
                "SELECT tile_data FROM tiles WHERE zoom_level=? AND tile_column=? AND tile_row=?",
                arrayOf(t.z.toString(), t.x.toString(), tmsY.toString())
            ).use { c -> if (c.moveToFirst()) c.getBlob(0) else null }
        } catch (t2: Throwable) { null }
    }

    /** استيراد ملف MBTiles يختاره المستخدم (OpenDocument). يُنسخ إلى ملف مؤقت ثم يُستبدل ذرياً. */
    fun importMbtiles(context: Context, uri: Uri): Result<Boolean> {
        return try {
            val target = File(context.filesDir, MBTILES_PATH)
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "yemen.mbtiles.tmp")
            context.contentResolver.openInputStream(uri)?.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                ?: return Result.failure(IOException("تعذر فتح الملف"))
            if (tmp.length() < 1024) { tmp.delete(); return Result.failure(IOException("الملف صغير جداً")) }
            synchronized(this) { mbtiles?.close(); mbtiles = null }
            target.delete()
            if (!tmp.renameTo(target)) return Result.failure(IOException("تعذر حفظ الملف"))
            Result.success(true)
        } catch (t: Throwable) { Result.failure(t) }
    }

    /**
     * تخزين بلاطات ممر المسار مسبقاً في الكاش المحلي حتى يعمل المسار المحفوظ بالكامل بدون إنترنت.
     * يحسب البلاطات على طول الإحداثيات لمستويات التكبير z=13..15 (بحد أقصى 96 بلاطة لتوفير الباقة).
     */
    suspend fun prefetchCorridorTiles(
        context: Context,
        coords: List<Pair<Double, Double>>,
        baseMode: String = "SATELLITE",
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Int = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        if (coords.size < 2) return@withContext 0
        val modeUpper = baseMode.uppercase()
        val source = when (modeUpper) {
            "NAV_TACTICAL" -> if (MapFlags.allowUnofficialGoogleTiles) "gsat_m" else "osm"
            "OSM" -> "osm"
            "HOT" -> "hot"
            "TOPO" -> "topo"
            "VELA" -> "vela_esri"
            "SATELLITE_CLARITY" -> "sat_clarity"
            else -> if (MapFlags.allowUnofficialGoogleTiles) "gsat_y" else "sat"
        }
        val ext = if (source in setOf("osm", "hot", "topo")) "png" else "jpg"
        val sampleStep = maxOf(1, coords.size / 36)
        val sampled = ArrayList<Pair<Double, Double>>()
        var idx = 0
        while (idx < coords.size) {
            sampled.add(coords[idx])
            idx += sampleStep
        }
        if (sampled.last() != coords.last()) sampled.add(coords.last())

        val targets = LinkedHashSet<Triple<Int, Int, Int>>()
        for (z in listOf(12, 13, 14, 15)) {
            val n = 1 shl z
            for ((lat, lng) in sampled) {
                val x = (((lng + 180.0) / 360.0) * n).toInt().coerceIn(0, n - 1)
                val latRad = Math.toRadians(lat.coerceIn(-85.0, 85.0))
                val y = (((1.0 - kotlin.math.ln(kotlin.math.tan(latRad) + 1.0 / kotlin.math.cos(latRad)) / Math.PI) / 2.0) * n).toInt().coerceIn(0, n - 1)
                targets.add(Triple(z, x, y))
                if (z == 14) {
                    if (x + 1 < n) targets.add(Triple(z, x + 1, y))
                    if (x - 1 >= 0) targets.add(Triple(z, x - 1, y))
                    if (y + 1 < n) targets.add(Triple(z, x, y + 1))
                    if (y - 1 >= 0) targets.add(Triple(z, x, y - 1))
                }
                if (targets.size >= 96) break
            }
            if (targets.size >= 96) break
        }

        val total = targets.size
        var readyCount = 0
        var doneCount = 0
        for ((z, x, y) in targets) {
            val tile = Tile(source, z, x, y, ext, if (ext == "png") "image/png" else "image/jpeg")
            val cache = cacheFile(context, tile)
            if (cache.exists() && cache.length() > 300) {
                readyCount++
            } else {
                val url = when (source) {
                    "osm" -> "https://tile.openstreetmap.org/$z/$x/$y.png"
                    "hot" -> "https://a.tile.openstreetmap.fr/hot/$z/$x/$y.png"
                    "topo" -> "https://a.tile.opentopomap.org/$z/$x/$y.png"
                    "vela_esri" -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/$z/$y/$x"
                    "sat_clarity" -> "https://clarity.maptiles.arcgis.com/arcgis/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
                    "sat" -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
                    "gsat_m" -> "https://mt0.google.com/vt/lyrs=m&hl=ar&x=$x&y=$y&z=$z"
                    else -> "https://mt0.google.com/vt/lyrs=y&hl=ar&x=$x&y=$y&z=$z"
                }
                val bytes = download(url) ?: when (source) {
                    "gsat_y" -> download("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x")
                    "sat" -> download("https://clarity.maptiles.arcgis.com/arcgis/rest/services/World_Imagery/MapServer/tile/$z/$y/$x")
                    "gsat_m" -> download("https://tile.openstreetmap.org/$z/$x/$y.png")
                    else -> null
                }
                if (bytes != null && !isUniformPlaceholderTile(tile, bytes)) {
                    writeAtomically(cache, bytes)
                    readyCount++
                }
            }
            doneCount++
            onProgress(doneCount, total)
        }
        readyCount
    }
}
