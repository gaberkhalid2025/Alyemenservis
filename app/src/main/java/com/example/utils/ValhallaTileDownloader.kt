package com.example.utils

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * 📦 ValhallaTileDownloader
 * [إصلاح ملاحة نهائي] إدارة تحميل وتثبيت وتكوين حزمة خرائط اليمن (Yemen Valhalla Tiles)
 * - تحميل مباشر من GitHub Releases (~26 MB مضغوطة -> ~65 MB مفكوكة، 677 بلاطة طرق لليمن)
 * - حساب التقدم الفعلي من البث المضغوط حتى 100% دون التوقف عند 95%
 * - توليد والتحقق من valhalla.json بصيغة JSON قياسية كاملة متوافقة 100% مع محرك Valhalla-mobile
 *   (بدون الاعتماد على انعكاس Moshi الذي كان يسبب فقدان service_limits.isochrone.max_contours)
 */
object ValhallaTileDownloader {

    const val DEFAULT_DOWNLOAD_URL = "https://github.com/maher202021/Vela2026/releases/download/yemen-valhalla-1/yemen_valhalla_tiles.zip"
    val FALLBACK_MIRROR_URLS = listOf(
        DEFAULT_DOWNLOAD_URL,
        "https://github.com/maher202021/Vela2026/releases/latest/download/yemen_valhalla_tiles.zip"
    )
    const val EXPECTED_DOWNLOAD_MB = 26
    const val EXPECTED_INSTALLED_MB = 65
    private const val TAG = "ValhallaDownloader"
    private const val PREFS_NAME = "valhalla_prefs"
    private const val PREF_KEY_DOWNLOADED = "is_valhalla_downloaded"
    private const val MARKER_FILE_NAME = NavConfig.VALHALLA_MARKER_FILE
    private const val VALHALLA_DIR_NAME = NavConfig.VALHALLA_DIR
    private const val TILE_FILE_NAME = NavConfig.VALHALLA_TILES_FILE
    private const val ARCHIVE_CONFIG_COPY = "valhalla_archive.json"
    private const val LOCAL_ZIP_NAME = "yemen_valhalla_tiles.zip"
    private const val TMP_DIR_NAME = "valhalla_tmp"
    private const val OLD_DIR_NAME = "valhalla_old"
    private const val MIN_TILE_BYTES = 10L * 1024L * 1024L
    private const val MAX_TAR_BYTES = 400L * 1024L * 1024L
    private const val MAX_CONFIG_BYTES = 1024L * 1024L
    private const val MAX_ZIP_ENTRIES = 50
    private const val MIN_FREE_BYTES = 140L * 1024L * 1024L

    private class CountingInputStream(input: InputStream) : FilterInputStream(input) {
        @Volatile var bytesRead: Long = 0L
            private set

        override fun read(): Int {
            val b = super.read()
            if (b != -1) bytesRead++
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n > 0) bytesRead += n
            return n
        }
    }

    fun getValhallaDir(context: Context): File {
        val dir = File(context.filesDir, VALHALLA_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun valhallaDir(context: Context) = File(context.filesDir, VALHALLA_DIR_NAME)

    fun resolveTilesFile(dir: File): File {
        val exact = File(dir, TILE_FILE_NAME)
        if (exact.exists() && exact.length() >= MIN_TILE_BYTES) return exact
        return dir.listFiles()?.firstOrNull { it.name.endsWith(".tar") && it.length() >= MIN_TILE_BYTES } ?: exact
    }

    fun getInstalledSizeMb(context: Context): Int {
        val tile = resolveTilesFile(valhallaDir(context))
        return if (tile.exists()) ((tile.length() + (512L * 1024L)) / (1024L * 1024L)).toInt() else 0
    }

    fun isValidTarFile(tarFile: File): Boolean {
        if (!tarFile.exists() || tarFile.length() < MIN_TILE_BYTES) return false
        return try {
            val header = ByteArray(512)
            val read = FileInputStream(tarFile).use { it.read(header) }
            if (read < 512) return false
            val magic = String(header, 257, 5, Charsets.US_ASCII)
            if (magic == "ustar") return true
            val firstName = header.takeWhile { it != 0.toByte() }.toByteArray().toString(Charsets.US_ASCII).trim()
            firstName.isNotEmpty() &&
                !firstName.startsWith("<") &&
                !firstName.startsWith("{") &&
                (firstName == "index.bin" || firstName.endsWith(".gph") || firstName.startsWith("0/") || firstName.startsWith("1/") || firstName.startsWith("2/"))
        } catch (_: Throwable) {
            false
        }
    }

    // [نظام خرائط وملاحة عالمي - ملكنا]
    fun isTilesDownloaded(context: Context): Boolean {
        return try {
            val dir = valhallaDir(context)
            if (!dir.exists() || !dir.isDirectory) return false
            val files = dir.listFiles()
            if (files == null || files.isEmpty()) return false

            val marker = File(dir, MARKER_FILE_NAME)
            val tile = resolveTilesFile(dir)
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val isPrefMarked = prefs.getBoolean(PREF_KEY_DOWNLOADED, false)

            if (!marker.exists() && !isPrefMarked) return false
            if (!isValidTarFile(tile)) return false

            if (marker.exists()) {
                val text = marker.readText().trim()
                if (text.startsWith("{")) {
                    val expected = JSONObject(text).optLong("sizeBytes", -1L)
                    if (expected > 0 && expected != tile.length()) return false
                }
            }
            true
        } catch (t: Throwable) {
            false
        }
    }

    fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(16384)
            var n: Int
            while (fis.read(buf).also { n = it } != -1) {
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(java.util.Locale.US, it) }
    }

    suspend fun downloadAndExtractTiles(
        context: Context,
        downloadUrl: String = DEFAULT_DOWNLOAD_URL,
        onProgress: (Float, String) -> Unit
    ): Result<Boolean> = downloadAndExtractTilesVerified(
        context = context,
        downloadUrl = downloadUrl,
        expectedSha256 = null,
        onProgress = onProgress
    )

    suspend fun downloadAndExtractTilesVerified(
        context: Context,
        downloadUrl: String = DEFAULT_DOWNLOAD_URL,
        expectedSha256: String? = null,
        onProgress: (Float, String) -> Unit
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        if (context.filesDir.usableSpace < MIN_FREE_BYTES) {
            return@withContext Result.failure(IOException("مساحة التخزين غير كافية (يلزم نحو 140 ميجابايت للتثبيت الآمن)"))
        }
        onProgress(0.03f, "جاري الاتصال بخادم الخرائط...")

        val candidateUrls = (listOf(downloadUrl.trim()) + FALLBACK_MIRROR_URLS)
            .filter { it.isNotBlank() }
            .distinct()
        var lastError: Throwable = IOException("تعذر الاتصال بخوادم تحميل الخرائط")

        for ((mirrorIndex, candidateUrl) in candidateUrls.withIndex()) {
            var connection: HttpURLConnection? = null
            try {
                if (mirrorIndex > 0) {
                    onProgress(0.04f, "جاري المحاولة عبر الخادم البديل (${mirrorIndex + 1}/${candidateUrls.size})...")
                }
                var currentUrl = candidateUrl
                var redirectsCount = 0
                var finalConnection: HttpURLConnection? = null

                while (redirectsCount < 6) {
                    val url = URL(currentUrl)
                    connection = (url.openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 45_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "AlYemenServicesApp/1.0 (Android; MapTiles)")
                    }

                    val status = connection.responseCode
                    if (status == HttpURLConnection.HTTP_MOVED_TEMP ||
                        status == HttpURLConnection.HTTP_MOVED_PERM ||
                        status == 307 || status == 308
                    ) {
                        val newLocation = connection.getHeaderField("Location")
                        if (!newLocation.isNullOrBlank()) {
                            connection.disconnect()
                            currentUrl = newLocation
                            redirectsCount++
                            continue
                        }
                    }

                    if (status == HttpURLConnection.HTTP_OK) {
                        finalConnection = connection
                        break
                    } else {
                        throw IOException("رد الخادم: $status ($candidateUrl)")
                    }
                }

                if (finalConnection == null) {
                    throw IOException("تعذر متابعة رابط التحميل بعد عدة محاولات ($candidateUrl)")
                }

                val totalHint = finalConnection.contentLengthLong
                val installResult = finalConnection.inputStream.use {
                    installFromZip(context, it, totalHint, candidateUrl, onProgress, expectedSha256)
                }
                if (installResult.isSuccess) {
                    return@withContext installResult
                }
                lastError = installResult.exceptionOrNull() ?: lastError
            } catch (e: CancellationException) {
                File(context.filesDir, TMP_DIR_NAME).deleteRecursively()
                throw e
            } catch (t: Throwable) {
                SafeLog.warnHandled(TAG, t)
                File(context.filesDir, TMP_DIR_NAME).deleteRecursively()
                lastError = t
            } finally {
                try { connection?.disconnect() } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("ValhallaTileDownloader", ignoredErr) }
            }
        }
        Result.failure(lastError)
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        if (context.filesDir.usableSpace < MIN_FREE_BYTES) {
            return@withContext Result.failure(IOException("مساحة التخزين غير كافية (يلزم نحو 140 ميجابايت للتثبيت الآمن)"))
        }
        try {
            onProgress(0.03f, "جاري فحص ملف الخرائط المختار من ذاكرة الهاتف...")
            val totalHint = runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            }.getOrDefault(-1L)
            val input = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IOException("تعذر فتح الملف المحدد"))
            input.use { installFromZip(context, it, totalHint, uri.toString(), onProgress) }
        } catch (e: CancellationException) {
            File(context.filesDir, TMP_DIR_NAME).deleteRecursively()
            throw e
        } catch (t: Throwable) {
            File(context.filesDir, TMP_DIR_NAME).deleteRecursively()
            Result.failure(t)
        }
    }

    @Deprecated("استخدم importFromUri")
    suspend fun importLocalTiles(context: Context, onProgress: (Float, String) -> Unit = { _, _ -> }): Result<Boolean> =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                return@withContext Result.failure(
                    IOException("في أندرويد 10 وما فوق يرجى اختيار ملف $LOCAL_ZIP_NAME عبر منتقي الملفات (importFromUri).")
                )
            }
            @Suppress("DEPRECATION")
            val zipFile = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), LOCAL_ZIP_NAME)
            if (!zipFile.exists()) {
                return@withContext Result.failure(IOException("الملف $LOCAL_ZIP_NAME غير موجود."))
            }
            try {
                zipFile.inputStream().use { installFromZip(context, it, zipFile.length(), zipFile.absolutePath, onProgress) }
            } catch (t: Throwable) {
                Result.failure(t)
            }
        }

    private suspend fun installFromZip(
        context: Context,
        input: InputStream,
        totalHint: Long,
        sourceUrl: String,
        onProgress: (Float, String) -> Unit,
        expectedSha256: String? = null
    ): Result<Boolean> {
        val tmpDir = File(context.filesDir, TMP_DIR_NAME)
        tmpDir.deleteRecursively()
        tmpDir.mkdirs()
        val tmpTar = File(tmpDir, TILE_FILE_NAME)
        val digest = MessageDigest.getInstance("SHA-256")
        val bufferedIn = BufferedInputStream(input, 32768)
        bufferedIn.mark(8)
        val magic = ByteArray(4)
        val magicRead = bufferedIn.read(magic)
        bufferedIn.reset()
        val isZipHeader = magicRead >= 4 && magic[0] == 0x50.toByte() && magic[1] == 0x4B.toByte() &&
            ((magic[2] == 0x03.toByte() && magic[3] == 0x04.toByte()) ||
             (magic[2] == 0x05.toByte() && magic[3] == 0x06.toByte()))
        if (!isZipHeader) {
            tmpDir.deleteRecursively()
            return Result.failure(IOException("الملف المختار ليس أرشيف ZIP صالحاً. اختر ملف yemen_valhalla_tiles.zip"))
        }

        val countingIn = CountingInputStream(bufferedIn)
        var bytes = 0L
        var found = false
        var lastReportedPercent = -1
        var lastReportedBytes = 0L

        ZipInputStream(countingIn).use { zip ->
            var entry = zip.nextEntry
            var entryCount = 0
            while (entry != null) {
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw IOException("أرشيف الخرائط يحتوي على عدد ملفات غير طبيعي (أكثر من $MAX_ZIP_ENTRIES ملف)")
                }
                val entryName = entry.name.orEmpty()
                if (entryName.isBlank() ||
                    entryName.contains("..") ||
                    entryName.contains('\\') ||
                    entryName.contains('\u0000') ||
                    entryName.startsWith("/")
                ) {
                    throw IOException("تم رفض ملف غير آمن داخل أرشيف الخرائط (مسار مشبوه): $entryName")
                }
                val canonicalTmpRoot = tmpDir.canonicalPath + File.separator
                val candidateOut = File(tmpDir, entryName).canonicalPath
                if (!candidateOut.startsWith(canonicalTmpRoot) && candidateOut != tmpDir.canonicalPath) {
                    throw IOException("تم رفض ملف يخرج خارج مجلد الاستخراج: $entryName")
                }
                if (!entry.isDirectory && (entryName.endsWith(".tar") || entryName.contains("valhalla_tiles"))) {
                    val expectedUncompressed = entry.size.takeIf { it > 0L } ?: (EXPECTED_INSTALLED_MB.toLong() * 1024L * 1024L)
                    val targetUncompressedMb = ((expectedUncompressed + (512L * 1024L)) / (1024L * 1024L)).toInt().coerceAtLeast(1)
                    val totalZipMb = if (totalHint > 0L) ((totalHint + (512L * 1024L)) / (1024L * 1024L)).toInt().coerceAtLeast(1) else EXPECTED_DOWNLOAD_MB

                    FileOutputStream(tmpTar).use { fos ->
                        val buf = ByteArray(32768)
                        var n: Int
                        while (zip.read(buf).also { n = it } != -1) {
                            bytes += n
                            if (bytes > MAX_TAR_BYTES) {
                                throw IOException("حجم حزمة الخرائط داخل الأرشيف يتجاوز الحد المسموح به (400 MB)")
                            }
                            fos.write(buf, 0, n)
                            digest.update(buf, 0, n)

                            val fraction = if (totalHint > 0L) {
                                (countingIn.bytesRead.toFloat() / totalHint.toFloat()).coerceIn(0f, 1f)
                            } else {
                                (bytes.toFloat() / expectedUncompressed.toFloat()).coerceIn(0f, 1f)
                            }
                            val p = 0.06f + fraction * 0.88f // 6% -> 94%
                            val percent = (p * 100).toInt().coerceIn(6, 94)

                            if (percent != lastReportedPercent || (bytes - lastReportedBytes) >= 512L * 1024L) {
                                lastReportedPercent = percent
                                lastReportedBytes = bytes
                                val extractedMb = bytes / (1024L * 1024L)
                                val msg = if (totalHint > 0L) {
                                    val downloadedMb = (countingIn.bytesRead / (1024L * 1024L)).coerceAtMost(totalZipMb.toLong())
                                    "جاري التنزيل ($downloadedMb/$totalZipMb MB) والتثبيت ($extractedMb/$targetUncompressedMb MB) $percent%..."
                                } else {
                                    "جاري فك وتثبيت الخرائط ($extractedMb/$targetUncompressedMb ميجابايت) $percent%..."
                                }
                                onProgress(p, msg)
                            }
                        }
                        fos.fd.sync()
                    }
                    found = true
                } else if (!entry.isDirectory && entryName.endsWith("valhalla.json")) {
                    val archiveConfig = File(tmpDir, ARCHIVE_CONFIG_COPY)
                    FileOutputStream(archiveConfig).use { fos ->
                        val buf = ByteArray(8192)
                        var cfgBytes = 0L
                        var r: Int
                        while (zip.read(buf).also { r = it } != -1) {
                            cfgBytes += r
                            if (cfgBytes > MAX_CONFIG_BYTES) {
                                throw IOException("حجم ملف إعدادات الخرائط داخل الأرشيف يتجاوز الحد المسموح به (1 MB)")
                            }
                            fos.write(buf, 0, r)
                        }
                        fos.fd.sync()
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        if (!found) {
            tmpDir.deleteRecursively()
            return Result.failure(IOException("لم يتم العثور على $TILE_FILE_NAME داخل الأرشيف"))
        }
        if (!isValidTarFile(tmpTar)) {
            tmpDir.deleteRecursively()
            return Result.failure(IOException("ملف الخرائط المستخرج ناقص أو تالف (${bytes / (1024 * 1024)} MB)"))
        }

        onProgress(0.95f, "جاري تهيئة إعدادات محرك الملاحة...")

        // [إصلاح 20] تحرير محرك Valhalla النشط قبل تبديل المجلدات
        try {
            RealValhallaNavigator.releaseEngine()
        } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("ValhallaTileDownloader", ignoredErr) }

        // تبديل ذري: لا نحذف القديم إلا بعد التأكد من نقل الجديد
        val dir = valhallaDir(context)
        val old = File(context.filesDir, OLD_DIR_NAME)
        old.deleteRecursively()
        if (dir.exists() && !dir.renameTo(old)) {
            tmpDir.deleteRecursively()
            return Result.failure(IOException("تعذر استبدال الملفات القديمة"))
        }
        if (!tmpDir.renameTo(dir)) {
            if (old.exists()) old.renameTo(dir)
            tmpDir.deleteRecursively()
            return Result.failure(IOException("تعذر نقل الملفات الجديدة"))
        }

        val configOk = createValhallaConfig(context)
        if (!configOk || !isValhallaConfigValid(context)) {
            // استعادة النسخة القديمة إن فشل الإعداد
            dir.deleteRecursively()
            if (old.exists()) old.renameTo(dir)
            return Result.failure(IOException("تعذر كتابة ملف إعدادات محرك Valhalla"))
        }

        val sha = digest.digest().joinToString("") { "%02x".format(java.util.Locale.US, it) }
        if (!expectedSha256.isNullOrBlank() && !sha.equals(expectedSha256.trim(), ignoreCase = true)) {
            dir.deleteRecursively()
            if (old.exists()) old.renameTo(dir)
            return Result.failure(IOException("فشل التحقق من سلامة بصمة حزمة الخرائط (SHA-256 mismatch)"))
        }
        File(dir, MARKER_FILE_NAME).writeText(
            JSONObject().put("version", 2)
                .put("sha256", sha)
                .put("sizeBytes", bytes)
                .put("compressedBytes", countingIn.bytesRead)
                .put("downloadedAt", System.currentTimeMillis())
                .put("sourceUrl", sourceUrl).toString()
        )

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(PREF_KEY_DOWNLOADED, true).apply()

        old.deleteRecursively()
        val installedMb = ((bytes + (512L * 1024L)) / (1024L * 1024L)).toInt()
        onProgress(1.0f, "تم اكتمال تثبيت خرائط اليمن ($installedMb ميجابايت) بنجاح ✓")
        return Result.success(true)
    }

    suspend fun repairConfig(context: Context): Boolean = withContext(Dispatchers.IO) {
        try {
            RealValhallaNavigator.releaseEngine()
        } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("ValhallaTileDownloader", ignoredErr) }
        createValhallaConfig(context) && isValhallaConfigValid(context)
    }

    suspend fun clearCorruptedTiles(context: Context) = withContext(Dispatchers.IO) {
        try {
            RealValhallaNavigator.releaseEngine()
        } catch (ignoredErr: Throwable) { com.example.utils.SafeLog.warnHandled("ValhallaTileDownloader", ignoredErr) }
        valhallaDir(context).deleteRecursively()
        File(context.filesDir, TMP_DIR_NAME).deleteRecursively()
        File(context.filesDir, OLD_DIR_NAME).deleteRecursively()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(PREF_KEY_DOWNLOADED, false).apply()
    }

    fun isValhallaConfigValid(context: Context): Boolean =
        ValhallaConfigBuilder.isValhallaConfigValid(context, ::valhallaDir, ::resolveTilesFile)

    fun isValhallaConfigJsonValid(configText: String, expectedTileDir: String, expectedTileExtract: String): Boolean =
        ValhallaConfigBuilder.isValhallaConfigJsonValid(configText, expectedTileDir, expectedTileExtract)

    /**
     * يُنشئ أو يُصلح valhalla.json بصيغة JSON خالصة 100% (بدون Moshi reflection)
     * انطلاقاً من default.json الرسمي المدمج في valhalla-mobile مع دمج خيارات الأرشيف وضبط المسارات المحلية.
     */
    fun createValhallaConfig(context: Context): Boolean =
        ValhallaConfigBuilder.createValhallaConfig(context, ::valhallaDir, ::resolveTilesFile)

    fun buildConfigJsonString(
        tileDirPath: String,
        tileExtractPath: String,
        archiveJsonText: String? = null,
        resourceDefaultJsonText: String? = null,
        hasAdminDb: Boolean = false,
        adminPath: String = "",
        timezonePath: String = "",
        landmarksPath: String = "",
        trafficExtractPath: String = "",
        elevationPath: String = ""
    ): String = ValhallaConfigBuilder.buildConfigJsonString(
        tileDirPath = tileDirPath,
        tileExtractPath = tileExtractPath,
        archiveJsonText = archiveJsonText,
        resourceDefaultJsonText = resourceDefaultJsonText,
        hasAdminDb = hasAdminDb,
        adminPath = adminPath,
        timezonePath = timezonePath,
        landmarksPath = landmarksPath,
        trafficExtractPath = trafficExtractPath,
        elevationPath = elevationPath
    )
}
