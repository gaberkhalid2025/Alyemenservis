package com.example.ui.screens.map.utils

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import com.example.utils.HostHealth
import com.example.utils.SafeLog
import com.example.utils.TileHttp
import com.example.utils.TileStreaming
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File

private typealias Tile = OfflineTileSpec

// [نظام خرائط وملاحة عالمي - ملكنا]
object OfflineTileInterceptor {

    private const val TAG = "TileInterceptor"
    private const val USER_AGENT = "AlYemenServicesApp/1.0 (Android; MapLibre)"
    private const val MAX_TILE_BYTES = OfflineTileFallbackHelper.MAX_TILE_BYTES
    private const val CACHE_TTL_MS = 30L * 24L * 3600L * 1000L // 30 يوماً لتوفير الباقة
    private const val MAX_DISK_CACHE_BYTES = 120L * 1024L * 1024L
    private const val CACHE_VERSION = 9

    private val CACHEABLE_HOSTS = setOf(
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
            } catch (e: Exception) {
                SafeLog.warnHandled(TAG, e)
            }
            prefs.edit().putInt("v", CACHE_VERSION).putBoolean("clear_webview", true).apply()
        }
    }

    private fun isCacheable(tile: Tile, host: String, contentType: String?, bytes: ByteArray): Boolean {
        val allowedHost = host in CACHEABLE_HOSTS ||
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
    private val memoryCache = object : android.util.LruCache<String, CachedTile>(12 * 1024 * 1024) {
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

    internal fun isSupportedRemoteTileUrl(url: String, context: Context? = null): Boolean =
        parse(url, context) != null

    private fun parse(url: String, context: Context? = null): Tile? {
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
            "https://tile.openstreetmap.org/${t.z}/${t.x}/${t.y}.png" to "image/png",
            "https://tile.openstreetmap.de/${t.z}/${t.x}/${t.y}.png" to "image/png"
        )
        "gsat_y", "gsat_s", "gsat_h" -> listOf(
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
                val body = resp.body?.use { b ->
                    val maxBytes = 64 * 1024
                    val src = b.source()
                    src.request((maxBytes + 1).toLong())
                    val buf = src.buffer
                    if (buf.size > maxBytes) return null
                    buf.readUtf8()
                }.orEmpty()
                if (body.isBlank()) return null
                val tilesArr = org.json.JSONObject(body).optJSONArray("tiles") ?: return null
                val first = tilesArr.optString(0).trim()
                if (first.startsWith("https://") && first.contains("{z}")) {
                    ofmLiveTemplate = first
                    first
                } else null
            }
        }.getOrNull()
    }

    private fun isValidPayloadForTile(t: Tile, bytes: ByteArray): Boolean =
        OfflineTileFallbackHelper.isValidPayloadForTile(t, bytes)

    private fun isValidImageBytes(bytes: ByteArray): Boolean =
        OfflineTileFallbackHelper.isValidImageBytes(bytes)

    private fun isUniformPlaceholderTile(t: Tile, bytes: ByteArray): Boolean =
        OfflineTileFallbackHelper.isUniformPlaceholderTile(t, bytes)

    private fun findSameFamilyCachedTile(context: Context, requested: Tile): Pair<ByteArray, String>? =
        OfflineTileFallbackHelper.findSameFamilyCachedTile(context, requested)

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
        if (primaryHost.isNotBlank() && HostHealth.allow(primaryHost)) {
            val streamed = TileStreaming.fetch(
                url = effectiveUrl,
                host = primaryHost,
                target = cache,
                userAgent = USER_AGENT,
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
            } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("OfflineTileInterceptor", ignoredErr) } finally {
                pruneRunning.set(false)
            }
        }.apply { isDaemon = true; start() }
    }

    private fun writeAtomically(target: File, bytes: ByteArray) =
        OfflineTileFallbackHelper.writeAtomically(target, bytes)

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
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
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
    fun hasMbtiles(context: Context): Boolean = OfflineTileFallbackHelper.hasMbtiles(context)

    private fun readMbtile(context: Context, t: Tile): ByteArray? =
        OfflineTileFallbackHelper.readMbtile(context, t)

    /** استيراد ملف MBTiles يختاره المستخدم (OpenDocument). يُنسخ إلى ملف مؤقت ثم يُستبدل ذرياً. */
    fun importMbtiles(context: Context, uri: Uri): Result<Boolean> =
        OfflineTileFallbackHelper.importMbtiles(context, uri)

    /**
     * تخزين بلاطات ممر المسار مسبقاً في الكاش المحلي حتى يعمل المسار المحفوظ بالكامل بدون إنترنت.
     * يحسب البلاطات على طول الإحداثيات لمستويات التكبير z=12..15 (بحد أقصى 96 بلاطة لتوفير الباقة).
     */
    suspend fun prefetchCorridorTiles(
        context: Context,
        coords: List<Pair<Double, Double>>,
        baseMode: String = "SATELLITE",
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Int = OfflineTileFallbackHelper.prefetchCorridorTiles(
        context = context,
        coords = coords,
        baseMode = baseMode,
        onProgress = onProgress,
        cacheFileProvider = ::cacheFile,
        downloader = { url -> download(url) }
    )
}
