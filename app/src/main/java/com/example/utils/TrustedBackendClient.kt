package com.example.utils

import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 🛡️ TrustedBackendClient
 * Calls server-side sensitive operations hosted on our free Appwrite Function:
 * - POST /wallet/verify-payment  (staff-only verification + idempotent wallet credit + audit log)
 * - POST /orders/accept-offer    (owner-only atomic offer acceptance using stored offer price)
 * - POST /admin/set-role         (owner-only Firebase Auth Custom Claims + audit log)
 */
object TrustedBackendClient {

    private const val TAG = "TrustedBackendClient"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(ResilientImageDns)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    fun baseUrl(): String {
        val url = BuildConfig.APPWRITE_FUNCTION_URL.trim().trimEnd('/')
        return if (url.startsWith("https://", ignoreCase = true)) url else ImageUploadClient.DEFAULT_APPWRITE_URL
    }

    fun isConfigured(): Boolean = isValidHttpsEndpoint(baseUrl())

    internal fun isValidHttpsEndpoint(raw: String): Boolean {
        val trimmed = raw.trim().trimEnd('/')
        return trimmed.startsWith("https://", ignoreCase = true) && trimmed.length > 12
    }

    private suspend fun getFirebaseIdToken(): String? {
        return try {
            val user = FirebaseAuth.getInstance().currentUser ?: return null
            if (user.isAnonymous) return null
            user.getIdToken(false).await().token
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "Unable to read Firebase ID token: ${e.message}")
            null
        }
    }

    class ServerException(val statusCode: Int, message: String) : IllegalStateException(message)

    fun isAuthoritativeRejection(error: Throwable?): Boolean {
        val code = (error as? ServerException)?.statusCode ?: return false
        return code in setOf(400, 401, 403, 404, 409)
    }

    private suspend fun postAuthenticated(path: String, payload: JSONObject): Result<JSONObject> =
        withContext(Dispatchers.IO) {
            val urlBase = baseUrl()
            if (!isValidHttpsEndpoint(urlBase)) {
                return@withContext Result.failure(
                    IllegalStateException("خادم العمليات الحساسة غير مفعّل بعد (APPWRITE_FUNCTION_URL)")
                )
            }
            val token = getFirebaseIdToken()
                ?: return@withContext Result.failure(
                    ServerException(401, "يتطلب هذا الإجراء تسجيل الدخول بحساب موثق")
                )
            try {
                val request = Request.Builder()
                    .url("$urlBase$path")
                    .header("Authorization", "Bearer $token")
                    .post(payload.toString().toRequestBody(JSON_MEDIA))
                    .build()
                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
                    if (!response.isSuccessful) {
                        val msg = json.optString("error").ifBlank { "فشل الطلب على الخادم (${response.code})" }
                        return@withContext Result.failure(ServerException(response.code, msg))
                    }
                    Result.success(json)
                }
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn(TAG, "POST $path failed: ${e.message}")
                Result.failure(e)
            }
        }

    suspend fun verifyPayment(
        paymentId: String,
        isVerified: Boolean,
        creditWallet: Boolean = false,
        note: String = "",
        adminName: String = ""
    ): Result<JSONObject> {
        val payload = JSONObject()
            .put("paymentId", paymentId.trim())
            .put("isVerified", isVerified)
            .put("creditWallet", creditWallet)
            .put("note", note.trim())
            .put("adminName", adminName.trim())
        return postAuthenticated("/wallet/verify-payment", payload)
    }

    suspend fun acceptOffer(
        requestId: String,
        offerId: String
    ): Result<JSONObject> {
        val payload = JSONObject()
            .put("requestId", requestId.trim())
            .put("offerId", offerId.trim())
        return postAuthenticated("/orders/accept-offer", payload)
    }

    suspend fun setUserRole(
        targetUid: String,
        role: String
    ): Result<JSONObject> {
        val payload = JSONObject()
            .put("targetUid", targetUid.trim())
            .put("role", role.trim().uppercase())
        return postAuthenticated("/admin/set-role", payload)
    }

    suspend fun resetUserPassword(
        phone: String,
        newPassword: String
    ): Result<JSONObject> {
        val payload = JSONObject()
            .put("phone", phone.trim())
            .put("newPassword", newPassword.trim())
        return postAuthenticated("/admin/reset-password", payload)
    }

    suspend fun recalculateTargetRating(
        targetId: String,
        targetType: String
    ): Result<JSONObject> {
        val payload = JSONObject()
            .put("targetId", targetId.trim())
            .put("targetType", targetType.trim().uppercase())
        return postAuthenticated("/ratings/recalculate", payload)
    }

    suspend fun sendPushNotification(
        targetUserId: String = "",
        targetPhone: String = "",
        title: String,
        body: String,
        contextType: String = "",
        contextId: String = "",
        data: Map<String, String> = emptyMap()
    ): Result<JSONObject> {
        val payload = JSONObject()
            .put("targetUserId", targetUserId.trim())
            .put("targetPhone", targetPhone.trim())
            .put("title", title.trim())
            .put("body", body.trim())
            .put("contextType", contextType.trim().uppercase())
            .put("contextId", contextId.trim())
        if (data.isNotEmpty()) {
            val dataJson = JSONObject()
            data.forEach { (k, v) ->
                if (k.isNotBlank() && v.isNotBlank()) dataJson.put(k, v)
            }
            payload.put("data", dataJson)
        }
        return postAuthenticated("/notifications/push", payload)
    }

    fun sendPushNotificationAsync(
        targetUserId: String = "",
        targetPhone: String = "",
        title: String,
        body: String,
        contextType: String = "",
        contextId: String = "",
        data: Map<String, String> = emptyMap(),
        scope: kotlinx.coroutines.CoroutineScope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO)
    ) {
        if (!isConfigured()) return
        if (targetUserId.isBlank() && targetPhone.isBlank()) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                sendPushNotification(targetUserId, targetPhone, title, body, contextType, contextId, data)
            }
        }
    }
}
