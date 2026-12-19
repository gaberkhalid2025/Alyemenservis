package com.example.utils

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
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
 * Free alternative to Firebase Storage using ImageKit via a lightweight authenticated Worker.
 *
 * Security invariants:
 * - NO ImageKit private key is ever stored in the Android client.
 * - All uploads/deletes require a signed-in Firebase ID token sent over HTTPS.
 * - Sensitive KYC documents (id_card / selfie / license / kyc) are explicitly excluded.
 */
object ImageUploadClient {

    private const val TAG = "ImageUploadClient"
    const val IMAGEKIT_ENDPOINT = ImageKitUrl.ENDPOINT_PREFIX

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

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private fun workerBaseUrl(): String {
        return BuildConfig.IMAGE_WORKER_URL.trim().trimEnd('/')
    }

    fun isConfigured(): Boolean {
        val url = workerBaseUrl()
        return url.startsWith("https://", ignoreCase = true) && url.length > 12
    }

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

    private suspend fun getFirebaseIdToken(): String? {
        return try {
            val user = FirebaseAuth.getInstance().currentUser ?: return null
            if (user.isAnonymous) return null
            user.getIdToken(false).await().token
        } catch (e: Exception) {
            Log.w(TAG, "Unable to obtain Firebase ID token: ${e.message}")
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

        try {
            val safeFolder = folder.trim('/').replace("..", "").ifBlank { "misc" }
            val safeFile = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80).ifBlank {
                "img_${UUID.randomUUID().toString().take(8)}.webp"
            }

            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    safeFile,
                    bytes.toRequestBody(mimeType.toMediaType())
                )
                .addFormDataPart("folder", safeFolder)
                .addFormDataPart("fileName", safeFile)
                .build()

            val request = Request.Builder()
                .url("${workerBaseUrl()}/upload")
                .header("Authorization", "Bearer $token")
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("فشل رفع الصورة إلى ImageKit (${response.code})")
                    )
                }
                val json = JSONObject(rawBody)
                val url = json.optString("url").trim()
                val fileId = json.optString("fileId").trim()
                if (!ImageKitUrl.isImageKitUrl(url) || fileId.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("استجابة غير صالحة من خدمة رفع الصور")
                    )
                }
                Result.success(UploadResult(url = url, fileId = fileId))
            }
        } catch (e: Exception) {
            Log.w(TAG, "ImageKit upload failed: ${e.message}")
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
        try {
            val payload = JSONObject().put("fileId", cleanId).toString()
                .toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url("${workerBaseUrl()}/delete")
                .header("Authorization", "Bearer $token")
                .delete(payload)
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) Result.success(Unit)
                else Result.failure(IllegalStateException("Image delete failed (${response.code})"))
            }
        } catch (e: Exception) {
            Log.w(TAG, "ImageKit delete failed: ${e.message}")
            Result.failure(e)
        }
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
