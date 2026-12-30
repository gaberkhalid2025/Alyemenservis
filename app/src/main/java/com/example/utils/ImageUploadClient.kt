package com.example.utils

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * ☁️ ImageUploadClient
 * Free replacement for Firebase Storage using ImageKit via our authenticated Cloudflare Worker.
 *
 * Upload flow (zero Private Key in APK):
 * 1. Checks sensitive KYC path exclusion & [FirebaseStorageQuotaGuard] limits.
 * 2. Requests short-lived HMAC-SHA1 signature (`token`, `expire`, `signature`, `publicKey`)
 *    from `POST {IMAGE_WORKER_URL}/auth` with the user's Firebase ID token.
 * 3. Uploads compressed WebP bytes directly from OkHttp to ImageKit's Upload API
 *    (`https://upload.imagekit.io/api/v1/files/upload`) and returns the public `url` + `fileId`.
 * 4. If `/auth` is unavailable (404/405), gracefully falls back to `POST {IMAGE_WORKER_URL}/upload`.
 * 5. Includes a Firestore image-count check helper ([checkFirestoreImageLimit]) before uploading.
 */
object ImageUploadClient {

    private const val TAG = "ImageUploadClient"
    const val IMAGEKIT_ENDPOINT = ImageKitUrl.ENDPOINT_PREFIX
    const val IMAGEKIT_UPLOAD_API = "https://upload.imagekit.io/api/v1/files/upload"
    const val DEFAULT_WORKER_URL = "https://image-upload.maa736462.workers.dev"
    const val DEFAULT_APPWRITE_URL = "https://alyemen-backend.fra.appwrite.run"

    enum class ImageKinds(val folder: String, val maxDimPx: Int, val maxBytes: Long) {
        PROVIDER_PROFILE("providers/profiles", 640, 150 * 1024L),
        PROVIDER_WORK("providers/work", 960, 280 * 1024L),
        STORE_LOGO("stores/logos", 512, 150 * 1024L),
        STORE_COVER("stores/covers", 1080, 300 * 1024L),
        STORE_PRODUCT("stores/products", 800, 250 * 1024L),
        STORE_PHOTO("stores/photos", 960, 280 * 1024L),
        PROPERTY_PHOTO("properties/photos", 1080, 320 * 1024L),
        CHAT_IMAGE("chat/images", 800, 220 * 1024L),
        PORTFOLIO("providers/portfolio", 960, 280 * 1024L),
        PAYMENT_PROOF("payments/proofs", 1024, 300 * 1024L);

        companion object {
            fun fromStoragePath(path: String): ImageKinds {
                val p = path.lowercase()
                return when {
                    p.startsWith("chat/") || p.startsWith("chats/") -> CHAT_IMAGE
                    p.contains("/logo") -> STORE_LOGO
                    p.contains("/cover") -> STORE_COVER
                    p.contains("/products/") -> STORE_PRODUCT
                    p.contains("/properties/") -> PROPERTY_PHOTO
                    p.contains("/portfolio/") -> PORTFOLIO
                    p.contains("/work_photos/") || p.contains("/galleries/") -> PROVIDER_WORK
                    p.contains("/profile") -> PROVIDER_PROFILE
                    p.contains("payment") || p.contains("proof") || p.contains("receipt") -> PAYMENT_PROOF
                    else -> STORE_PHOTO
                }
            }
        }
    }

    data class UploadResult(
        val url: String,
        val fileId: String
    )

    private data class AuthSignature(
        val token: String,
        val expire: Long,
        val signature: String,
        val publicKey: String,
        val folder: String,
        val fileName: String,
        val ownerTag: String
    )

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(ResilientImageDns)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    fun workerBaseUrl(): String {
        val configured = BuildConfig.IMAGE_WORKER_URL.trim().trimEnd('/')
        return if (configured.startsWith("https://", ignoreCase = true)) configured else DEFAULT_WORKER_URL
    }

    fun appwriteFunctionUrl(): String {
        val configured = BuildConfig.APPWRITE_FUNCTION_URL.trim().trimEnd('/')
        return if (configured.startsWith("https://", ignoreCase = true)) configured else DEFAULT_APPWRITE_URL
    }

    /**
     * Ordered failover list:
     * 1. Appwrite Cloud (`alyemen-backend.fra.appwrite.run`) — verified reachable in Yemen without VPN.
     * 2. Cloudflare Worker (`image-upload.maa736462.workers.dev`) — automatic secondary backup.
     */
    internal fun candidateBaseUrls(
        primary: String = appwriteFunctionUrl(),
        backup: String = workerBaseUrl()
    ): List<String> {
        return listOf(primary.trim().trimEnd('/'), backup.trim().trimEnd('/'))
            .filter { it.startsWith("https://", ignoreCase = true) && it.length > 12 }
            .distinct()
    }

    fun isConfigured(): Boolean = candidateBaseUrls().isNotEmpty()

    /**
     * Sensitive identity/KYC documents must stay outside public ImageKit CDN.
     */
    fun isSensitivePath(storagePath: String): Boolean {
        val p = storagePath.lowercase()
        return p.contains("id_card") ||
            p.contains("idcard") ||
            p.contains("national_id") ||
            p.contains("selfie") ||
            p.contains("license") ||
            p.contains("passport") ||
            p.contains("/kyc/")
    }

    /**
     * Checks Firestore gallery/image count against [FirebaseStorageQuotaGuard] maxFilesPerUser
     * before allowing a new public image upload. Fails open safely only on offline cache miss
     * so transient network hiccups do not block legitimate single updates.
     */
    suspend fun checkFirestoreImageLimit(
        collection: String = "galleries",
        ownerField: String = "ownerId",
        ownerId: String? = FirebaseAuth.getInstance().currentUser?.uid,
        maxAllowed: Int = FirebaseStorageQuotaGuard.getCurrentPermissions().maxFilesPerUser
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val uid = ownerId?.trim().orEmpty()
        if (uid.isBlank() || maxAllowed <= 0) return@withContext true to ""
        if (QuotaGuard.isExhausted()) return@withContext true to ""
        return@withContext try {
            val snap = FirebaseFirestore.getInstance()
                .collection(collection)
                .whereEqualTo(ownerField, uid)
                .limit((maxAllowed + 1).toLong())
                .get()
                .await()
            FsMeter.add("img_quota:$collection", snap.size().coerceAtLeast(1))
            if (snap.size() >= maxAllowed) {
                false to "وصلت للحد الأقصى المسموح به للصور ($maxAllowed صورة)."
            } else {
                true to ""
            }
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "Image quota check skipped: ${e.message}")
            true to ""
        }
    }

    private suspend fun getFirebaseIdToken(): String? {
        return try {
            val user = FirebaseAuth.getInstance().currentUser ?: return null
            if (user.isAnonymous) return null
            user.getIdToken(false).await().token
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "Unable to obtain Firebase ID token: ${e.message}")
            null
        }
    }

    suspend fun upload(
        context: Context,
        uri: Uri,
        kind: ImageKinds,
        entityId: String = "",
        userType: String = "USER"
    ): Result<UploadResult> {
        val bytes = FirebaseStorageUploader.compressImageToBytes(
            context = context,
            imageUri = uri,
            maxDimension = kind.maxDimPx,
            maxSizeBytes = kind.maxBytes
        ) ?: return Result.failure(IllegalStateException("فشل ضغط الصورة قبل الرفع"))
        val safeName = buildSafeFileName(entityId, "webp")
        return uploadBytes(
            bytes = bytes,
            folder = kind.folder,
            fileName = safeName,
            mimeType = "image/webp",
            userType = userType
        )
    }

    suspend fun uploadBytes(
        bytes: ByteArray,
        folder: String,
        fileName: String,
        mimeType: String = "image/webp",
        userType: String = "USER"
    ): Result<UploadResult> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(IllegalStateException("IMAGE_WORKER_URL غير مهيأ بعد"))
        }
        if (isSensitivePath("$folder/$fileName")) {
            return@withContext Result.failure(IllegalArgumentException("يُمنع رفع الوثائق الحساسة إلى CDN العام"))
        }
        val (canUpload, quotaMsg) = FirebaseStorageQuotaGuard.canUpload(userType, bytes.size.toLong())
        if (!canUpload) {
            return@withContext Result.failure(IllegalStateException(quotaMsg.ifBlank { "تم رفض الرفع وفق سياسة الحصة." }))
        }
        if (bytes.isEmpty() || bytes.size > 500 * 1024) {
            return@withContext Result.failure(IllegalArgumentException("حجم الصورة يجب أن يكون أقل من 500 كيلوبايت"))
        }
        val token = getFirebaseIdToken()
            ?: return@withContext Result.failure(IllegalStateException("يتطلب رفع الصورة تسجيل الدخول بحساب موثق"))

        val safeFolder = folder.trim('/').replace("..", "").ifBlank { "uploads" }
        val safeFile = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80).ifBlank {
            "img_${UUID.randomUUID().toString().take(8)}.webp"
        }

        return@withContext executeUploadPipeline(
            bytes = bytes,
            safeFolder = safeFolder,
            safeFile = safeFile,
            mimeType = mimeType,
            token = token,
            baseUrls = candidateBaseUrls(),
            imageKitUploadUrl = IMAGEKIT_UPLOAD_API
        )
    }

    internal fun executeUploadPipeline(
        bytes: ByteArray,
        safeFolder: String,
        safeFile: String,
        mimeType: String,
        token: String,
        baseUrls: List<String>,
        imageKitUploadUrl: String = IMAGEKIT_UPLOAD_API,
        forceJsonProxy: Boolean = false
    ): Result<UploadResult> {
        var lastError: Throwable? = null
        for (baseUrl in baseUrls) {
            // 1. Preferred mode: request short-lived signature from /auth, then upload directly to ImageKit
            val sigResult = requestUploadSignature(baseUrl, token, safeFolder, safeFile)
            if (sigResult.isSuccess) {
                val directRes = uploadDirectlyToImageKit(bytes, mimeType, sigResult.getOrThrow(), imageKitUploadUrl)
                if (directRes.isSuccess) return directRes
                // Direct upload to upload.imagekit.io failed — retry via this backend's /upload proxy
                com.example.utils.SafeLog.warn(TAG, "Direct ImageKit upload failed (${directRes.exceptionOrNull()?.message}); retrying via $baseUrl/upload")
                val proxyRes = uploadViaBackendProxy(baseUrl, bytes, safeFolder, safeFile, mimeType, token, forceJsonProxy)
                if (proxyRes.isSuccess) return proxyRes
                lastError = proxyRes.exceptionOrNull() ?: directRes.exceptionOrNull()
                continue
            }

            // 2. If backend does not expose /auth (404/405), try its /upload proxy endpoint
            val authMsg = sigResult.exceptionOrNull()?.message.orEmpty()
            if (authMsg.contains("(404)") || authMsg.contains("(405)")) {
                val proxyRes = uploadViaBackendProxy(baseUrl, bytes, safeFolder, safeFile, mimeType, token, false)
                if (proxyRes.isSuccess) return proxyRes
                lastError = proxyRes.exceptionOrNull()
                continue
            }

            // Do not bypass real caller auth/validation rejections (400/401/403)
            if (authMsg.contains("(400)") || authMsg.contains("(401)") || authMsg.contains("(403)")) {
                return Result.failure(sigResult.exceptionOrNull() ?: IllegalStateException("تم رفض طلب التوقيع: $authMsg"))
            }

            // Transient network/DNS/SNI/5xx error — automatically fail over to next backend (e.g. Appwrite)
            com.example.utils.SafeLog.warn(TAG, "Backend $baseUrl unavailable ($authMsg); trying next backend")
            lastError = sigResult.exceptionOrNull()
        }

        return Result.failure(lastError ?: IllegalStateException("فشل رفع الصورة عبر جميع الخوادم المتاحة"))
    }

    private fun requestUploadSignature(
        baseUrl: String,
        firebaseIdToken: String,
        folder: String,
        fileName: String
    ): Result<AuthSignature> {
        return try {
            val payload = JSONObject()
                .put("folder", folder)
                .put("fileName", fileName)
                .toString()
                .toRequestBody("application/json; charset=utf-8".toMediaType())

            val request = Request.Builder()
                .url("$baseUrl/auth")
                .header("Authorization", "Bearer $firebaseIdToken")
                .post(payload)
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(
                        IllegalStateException("فشل توقيع رفع الصورة (${response.code})")
                    )
                }
                val json = JSONObject(rawBody)
                val sigToken = json.optString("token").trim()
                val expire = json.optLong("expire", 0L)
                val signature = json.optString("signature").trim()
                val publicKey = json.optString("publicKey").trim()
                if (sigToken.isBlank() || expire <= 0L || signature.isBlank() || publicKey.isBlank()) {
                    return Result.failure(IllegalStateException("بيانات توقيع ImageKit غير مكتملة"))
                }
                Result.success(
                    AuthSignature(
                        token = sigToken,
                        expire = expire,
                        signature = signature,
                        publicKey = publicKey,
                        folder = json.optString("folder", "/alyemenservices/$folder").trim(),
                        fileName = json.optString("fileName", fileName).trim(),
                        ownerTag = json.optString("ownerTag").trim()
                    )
                )
            }
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "ImageKit /auth signature failed: ${e.message}")
            Result.failure(e)
        }
    }

    private fun uploadDirectlyToImageKit(
        bytes: ByteArray,
        mimeType: String,
        auth: AuthSignature,
        imageKitUploadUrl: String = IMAGEKIT_UPLOAD_API
    ): Result<UploadResult> {
        return try {
            val bodyBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", auth.fileName, bytes.toRequestBody(mimeType.toMediaType()))
                .addFormDataPart("fileName", auth.fileName)
                .addFormDataPart("folder", auth.folder)
                .addFormDataPart("publicKey", auth.publicKey)
                .addFormDataPart("token", auth.token)
                .addFormDataPart("expire", auth.expire.toString())
                .addFormDataPart("signature", auth.signature)
                .addFormDataPart("useUniqueFileName", "true")
            if (auth.ownerTag.isNotBlank()) {
                bodyBuilder.addFormDataPart("tags", auth.ownerTag)
            }

            val request = Request.Builder()
                .url(imageKitUploadUrl)
                .post(bodyBuilder.build())
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(
                        IllegalStateException("فشل الرفع المباشر إلى ImageKit (${response.code})")
                    )
                }
                parseUploadResponse(rawBody)
            }
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "Direct ImageKit upload failed: ${e.message}")
            Result.failure(e)
        }
    }

    private fun uploadViaBackendProxy(
        baseUrl: String,
        bytes: ByteArray,
        safeFolder: String,
        safeFile: String,
        mimeType: String,
        firebaseIdToken: String,
        forceJsonProxy: Boolean = false
    ): Result<UploadResult> {
        return try {
            val isAppwrite = forceJsonProxy || baseUrl.contains(".appwrite.", ignoreCase = true)
            val requestBody = if (isAppwrite) {
                val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                JSONObject()
                    .put("folder", safeFolder)
                    .put("fileName", safeFile)
                    .put("mimeType", mimeType)
                    .put("fileBase64", b64)
                    .toString()
                    .toRequestBody("application/json; charset=utf-8".toMediaType())
            } else {
                MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("file", safeFile, bytes.toRequestBody(mimeType.toMediaType()))
                    .addFormDataPart("folder", safeFolder)
                    .addFormDataPart("fileName", safeFile)
                    .build()
            }

            val request = Request.Builder()
                .url("$baseUrl/upload")
                .header("Authorization", "Bearer $firebaseIdToken")
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(
                        IllegalStateException("فشل رفع الصورة عبر الوسيط (${response.code})")
                    )
                }
                parseUploadResponse(rawBody)
            }
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "Proxy upload failed on $baseUrl: ${e.message}")
            Result.failure(e)
        }
    }

    internal fun parseUploadResponse(rawBody: String): Result<UploadResult> {
        return try {
            val json = JSONObject(rawBody)
            val url = json.optString("url").trim()
            val fileId = json.optString("fileId").trim()
            if (!ImageKitUrl.isImageKitUrl(url) || fileId.isBlank()) {
                Result.failure(IllegalStateException("استجابة غير صالحة من خدمة رفع الصور"))
            } else {
                Result.success(UploadResult(url = url, fileId = fileId))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun delete(fileId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanId = fileId.trim()
        if (cleanId.isBlank() || !isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Cannot delete image: missing fileId or worker URL"))
        }
        val token = getFirebaseIdToken()
            ?: return@withContext Result.failure(IllegalStateException("Sign-in required to delete image"))
        val payload = JSONObject().put("fileId", cleanId).toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        var lastError: Throwable? = null
        for (baseUrl in candidateBaseUrls()) {
            try {
                val request = Request.Builder()
                    .url("$baseUrl/delete")
                    .header("Authorization", "Bearer $token")
                    .delete(payload)
                    .build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) return@withContext Result.success(Unit)
                    if (response.code in listOf(400, 401, 403, 404)) {
                        return@withContext Result.failure(IllegalStateException("Image delete failed (${response.code})"))
                    }
                    lastError = IllegalStateException("Image delete failed (${response.code})")
                }
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn(TAG, "ImageKit delete failed on $baseUrl: ${e.message}")
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("Image delete failed"))
    }

    fun buildSafeFileName(entityId: String, extension: String = "webp"): String {
        val cleanEntity = entityId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
        val suffix = UUID.randomUUID().toString().take(8)
        return if (cleanEntity.isNotBlank()) "${cleanEntity}_${suffix}.$extension" else "img_${suffix}.$extension"
    }

    fun folderFromStoragePath(storagePath: String): String {
        val trimmed = storagePath.trim('/').substringBeforeLast('/', "")
        val safe = trimmed.replace("..", "").replace(Regex("[^a-zA-Z0-9/_-]"), "")
        return if (safe.isBlank()) "uploads" else safe
    }
}
