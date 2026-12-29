package com.example.ui.screens.map.utils

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import com.example.utils.SafeLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.tan

internal data class OfflineTileSpec(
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
    val isSatelliteFamily: Boolean
        get() = source == "sat" || source == "sat_clarity" || source == "gsat_y" || source == "gsat_s" || source == "gsat_h"
    val isBinaryPayload: Boolean
        get() = source == "ofm_vec" || source == "ofm_font" || ext == "pbf" || ext == "mvt"
    val isOverlay: Boolean
        get() = source in setOf("dem", "eox16", "esri_labels", "esri_trans", "ofm_vec", "ofm_font", "eumet") ||
            source.startsWith("gibs_") || source.startsWith("re_") || source.startsWith("rain_")
}

/**
 * مساعد داخلي معزول للتحقق من صلاحية بلاطات الخرائط، بناء البدائل المحلية المتجانسة (Parent/Child)،
 * قراءة/استيراد ملفات MBTiles، والتخزين المسبق لممر المسار.
 */
internal object OfflineTileFallbackHelper {

    private const val TAG = "OfflineTileFallback"
    internal const val MBTILES_PATH = "maps/yemen.mbtiles"
    internal const val MAX_TILE_BYTES = 2 * 1024 * 1024

    @Volatile private var mbtiles: SQLiteDatabase? = null

    fun isValidBinaryTileBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 12 || bytes.size > MAX_TILE_BYTES) return false
        val first = bytes[0]
        // Reject HTML/XML error payloads masquerading as protobuf
        return first != '<'.code.toByte()
    }

    fun isValidPayloadForTile(t: OfflineTileSpec, bytes: ByteArray): Boolean =
        if (t.isBinaryPayload) isValidBinaryTileBytes(bytes) else isValidImageBytes(bytes)

    fun isValidImageBytes(bytes: ByteArray): Boolean {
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
    fun isUniformPlaceholderTile(t: OfflineTileSpec, bytes: ByteArray): Boolean {
        if (t.isOverlay || t.isBinaryPayload) return false
        val sizeThreshold = if (t.isSatelliteFamily) 4_500 else 1_400
        if (bytes.size > sizeThreshold) return false
        return try {
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return true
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
                        val maxDiff = maxOf(abs(r - g), abs(g - b), abs(r - b))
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

    fun findSameFamilyCachedTile(context: Context, requested: OfflineTileSpec): Pair<ByteArray, String>? {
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
                readMbtile(context, OfflineTileSpec("osm", pz, px, py, "png", "image/png"))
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
                    readMbtile(context, OfflineTileSpec("osm", pz, px, py, "png", "image/png"))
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
        requested: OfflineTileSpec,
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
                            readMbtile(context, OfflineTileSpec("osm", cz, cx, cy, "png", "image/png"))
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
                    val outBmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(outBmp)
                    val neutralBg = if (requested.isSatelliteFamily) "#162235" else "#ECE8DF"
                    canvas.drawColor(Color.parseColor(neutralBg))
                    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                    for ((sx, sy, bytes) in foundTiles) {
                        val cb = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
                        try {
                            val dst = Rect(sx * cellSize, sy * cellSize, (sx + 1) * cellSize, (sy + 1) * cellSize)
                            canvas.drawBitmap(cb, null, dst, paint)
                        } finally {
                            cb.recycle()
                        }
                    }
                    val baos = ByteArrayOutputStream()
                    outBmp.compress(Bitmap.CompressFormat.JPEG, 84, baos)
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
            val bmp = BitmapFactory.decodeByteArray(parentBytes, 0, parentBytes.size) ?: return null
            val qW = (bmp.width / scale).coerceAtLeast(1)
            val qH = (bmp.height / scale).coerceAtLeast(1)
            val left = (subX * qW).coerceIn(0, bmp.width - qW)
            val top = (subY * qH).coerceIn(0, bmp.height - qH)
            val sub = Bitmap.createBitmap(bmp, left, top, qW, qH)
            val scaled = if (qW != 256 || qH != 256) Bitmap.createScaledBitmap(sub, 256, 256, true) else sub
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            if (scaled !== sub) scaled.recycle()
            if (sub !== bmp) sub.recycle()
            bmp.recycle()
            out.toByteArray()
        } catch (_: Throwable) {
            null
        }
    }

    fun writeAtomically(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            tmp.delete()
        }
    }

    // ───────── MBTiles (raster png/jpg، ترميز TMS) ─────────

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
                SafeLog.warnHandled(TAG, t)
                null
            }
        }
    }

    fun readMbtile(context: Context, t: OfflineTileSpec): ByteArray? {
        val database = db(context) ?: return null
        val tmsY = (1 shl t.z) - 1 - t.y
        return try {
            database.rawQuery(
                "SELECT tile_data FROM tiles WHERE zoom_level=? AND tile_column=? AND tile_row=?",
                arrayOf(t.z.toString(), t.x.toString(), tmsY.toString())
            ).use { c -> if (c.moveToFirst()) c.getBlob(0) else null }
        } catch (_: Throwable) {
            null
        }
    }

    /** استيراد ملف MBTiles يختاره المستخدم (OpenDocument). يُنسخ إلى ملف مؤقت ثم يُستبدل ذرياً. */
    fun importMbtiles(context: Context, uri: Uri): Result<Boolean> {
        return try {
            val target = File(context.filesDir, MBTILES_PATH)
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "yemen.mbtiles.tmp")
            context.contentResolver.openInputStream(uri)?.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                ?: return Result.failure(IOException("تعذر فتح الملف"))
            if (tmp.length() < 1024) {
                tmp.delete()
                return Result.failure(IOException("الملف صغير جداً"))
            }
            synchronized(this) {
                mbtiles?.close()
                mbtiles = null
            }
            target.delete()
            if (!tmp.renameTo(target)) return Result.failure(IOException("تعذر حفظ الملف"))
            Result.success(true)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun prefetchCorridorTiles(
        context: Context,
        coords: List<Pair<Double, Double>>,
        baseMode: String,
        onProgress: (Int, Int) -> Unit,
        cacheFileProvider: (Context, OfflineTileSpec) -> File,
        downloader: (String) -> ByteArray?
    ): Int = withContext(Dispatchers.IO) {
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
                val y = (((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / Math.PI) / 2.0) * n).toInt().coerceIn(0, n - 1)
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
            val tile = OfflineTileSpec(source, z, x, y, ext, if (ext == "png") "image/png" else "image/jpeg")
            val cache = cacheFileProvider(context, tile)
            if (cache.exists() && cache.length() > 300) {
                readyCount++
            } else {
                val url = when (source) {
                    "osm" -> "https://tile.openstreetmap.org/$z/$x/$y.png"
                    "hot" -> "https://a.tile.openstreetmap.fr/hot/$z/$x/$y.png"
                    "topo" -> "https://a.tile.opentopomap.org/$z/$x/$y.png"
                    "vela_esri" -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/$z/$y/$x"
                    "sat_clarity" -> "https://clarity.maptiles.arcgis.com/arcgis/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
                    "gsat_m" -> "https://tile.openstreetmap.org/$z/$x/$y.png"
                    else -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
                }
                val bytes = downloader(url) ?: when (source) {
                    "sat", "gsat_y" -> downloader("https://clarity.maptiles.arcgis.com/arcgis/rest/services/World_Imagery/MapServer/tile/$z/$y/$x")
                    "gsat_m" -> downloader("https://tile.openstreetmap.de/$z/$x/$y.png")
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
