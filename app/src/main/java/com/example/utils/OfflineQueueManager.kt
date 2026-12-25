package com.example.utils

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class OfflineRequest(
    val id: String = UUID.randomUUID().toString(),
    val type: String, // "BOOKING", "REQUEST", "MESSAGE", "OFFER", "ADMIN_UPDATE"
    val data: Map<String, Any?>,
    val timestamp: Long = System.currentTimeMillis(),
    val priority: Int = 3, // 1 (Highest) to 5 (Lowest)
    val retryCount: Int = 0,
    val status: String = "PENDING" // "PENDING", "PROCESSING", "COMPLETED", "FAILED"
)

/**
 * 📦 OfflineQueueManager
 * إدارة وتخزين الطلبات في وضع الأوفلاين وإعادة جدولتها ومعالجتها تلقائياً عند استعادة الاتصال بالإنترنت.
 */
@Singleton
class OfflineQueueManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val prefs: SharedPreferences = initSecurePrefs(context.applicationContext)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private fun initSecurePrefs(appCtx: Context): SharedPreferences {
        val encName = "app_offline_queue_prefs_enc"
        val encrypted = try {
            val masterKey = androidx.security.crypto.MasterKey.Builder(appCtx)
                .setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM)
                .build()
            androidx.security.crypto.EncryptedSharedPreferences.create(
                appCtx,
                encName,
                masterKey,
                androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (t: Throwable) {
            Log.w(TAG, "EncryptedSharedPreferences unavailable, using AES-GCM fallback: ${t.message}")
            SecurityCryptoUtils.createEncryptedFallbackPrefs(appCtx, encName)
        }
        try {
            val legacy = appCtx.getSharedPreferences("app_offline_queue_prefs", Context.MODE_PRIVATE)
            val legacyJson = legacy.getString(KEY_QUEUE, null)
            if (!legacyJson.isNullOrBlank() && !encrypted.contains(KEY_QUEUE)) {
                encrypted.edit().putString(KEY_QUEUE, legacyJson).apply()
            }
            if (legacy.all.isNotEmpty()) {
                legacy.edit().clear().apply()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Legacy offline queue migration warning: ${e.message}")
        }
        return encrypted
    }

    private val _pendingRequests = MutableStateFlow<List<OfflineRequest>>(emptyList())
    val pendingRequests: StateFlow<List<OfflineRequest>> = _pendingRequests.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    companion object {
        private const val TAG = "OfflineQueueManager"
        private const val KEY_QUEUE = "key_offline_requests_queue_json"
        private const val MAX_RETRIES = 5
        private const val BASE_RETRY_DELAY_MS = 2000L
        private const val INTER_REQUEST_DELAY_MS = 2500L
    }

    private val storageLock = Any()

    init {
        loadQueueFromStorage()
    }

    private fun loadQueueFromStorage() = synchronized(storageLock) {
        val jsonStr = prefs.getString(KEY_QUEUE, null) ?: return@synchronized
        try {
            val arr = JSONArray(jsonStr)
            val list = mutableListOf<OfflineRequest>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id", UUID.randomUUID().toString())
                val type = obj.optString("type", "BOOKING")
                val timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                val priority = obj.optInt("priority", 3)
                val retryCount = obj.optInt("retryCount", 0)
                val status = obj.optString("status", "PENDING")

                val dataObj = obj.optJSONObject("data")
                val dataMap = mutableMapOf<String, Any?>()
                if (dataObj != null) {
                    val keys = dataObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        dataMap[k] = dataObj.opt(k)
                    }
                }

                list.add(
                    OfflineRequest(
                        id = id,
                        type = type,
                        data = dataMap,
                        timestamp = timestamp,
                        priority = priority,
                        retryCount = retryCount,
                        status = status
                    )
                )
            }
            _pendingRequests.value = list
        } catch (e: Exception) {
            Log.e(TAG, "Failed parsing saved offline queue: ${e.message}")
        }
    }

    private fun saveQueueToStorage() = synchronized(storageLock) {
        try {
            val arr = JSONArray()
            _pendingRequests.value.forEach { req ->
                val obj = JSONObject()
                obj.put("id", req.id)
                obj.put("type", req.type)
                obj.put("timestamp", req.timestamp)
                obj.put("priority", req.priority)
                obj.put("retryCount", req.retryCount)
                obj.put("status", req.status)

                val dataObj = JSONObject()
                req.data.forEach { (k, v) ->
                    dataObj.put(k, v ?: JSONObject.NULL)
                }
                obj.put("data", dataObj)
                arr.put(obj)
            }
            prefs.edit().putString(KEY_QUEUE, arr.toString()).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving queue: ${e.message}")
        }
    }

    /**
     * 1. إضافة طلب إلى قائمة الانتظار
     */
    fun addToQueue(request: OfflineRequest) {
        synchronized(storageLock) {
            _pendingRequests.update { (it.filterNot { existing -> existing.id == request.id } + request).sortedBy { r -> r.priority } }
            saveQueueToStorage()
        }
        com.example.utils.SafeLog.debug(TAG, "Request added to offline queue: ${request.id} (Type: ${request.type})")

        val urgent = request.type == "SOS"
        if (isOnline()) {
            processQueue()
        } else {
            scheduleSyncWhenOnline(urgent)
        }
    }

    fun scheduleSyncWhenOnline(urgent: Boolean = false) {
        try {
            val builder = androidx.work.OneTimeWorkRequestBuilder<QueueSyncWorker>()
                .setConstraints(
                    androidx.work.Constraints.Builder()
                        .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                        .build()
                )
                .setBackoffCriteria(
                    androidx.work.BackoffPolicy.EXPONENTIAL,
                    15,
                    java.util.concurrent.TimeUnit.SECONDS
                )
            if (urgent) {
                builder.setExpedited(androidx.work.OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }
            val workName = if (urgent) "offline_queue_sos_sync" else "offline_queue_sync"
            androidx.work.WorkManager.getInstance(context)
                .enqueueUniqueWork(workName, androidx.work.ExistingWorkPolicy.KEEP, builder.build())
        } catch (e: Exception) {
            Log.e(TAG, "Failed scheduling offline queue work: ${e.message}")
        }
    }

    /**
     * 2. الحصول على الطلبات المعلقة
     */
    fun getPendingRequests(): List<OfflineRequest> {
        return _pendingRequests.value.filter { it.status == "PENDING" || it.status == "FAILED" }
    }

    /**
     * 3. معالجة قائمة الانتظار وإرسال الطلبات للسيرفر (غير معلقة للاستدعاء من الواجهة)
     */
    fun processQueue(onItemProcessed: ((OfflineRequest, Boolean) -> Unit)? = null) {
        if (!isOnline() || _isProcessing.value) return
        scope.launch {
            processQueueSuspend(onItemProcessed)
        }
    }

    /**
     * 3-ب. معالجة قائمة الانتظار بشكل معلّق (Suspend) متوافق مع WorkManager (`SyncWorker`)
     * يعيد `true` إذا تمت معالجة جميع الطلبات بنجاح أو كانت القائمة فارغة، و `false` إذا بقيت طلبات معلقة لإعادة المحاولة.
     */
    suspend fun processQueueSuspend(
        onItemProcessed: ((OfflineRequest, Boolean) -> Unit)? = null
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isOnline()) return@withContext _pendingRequests.value.isEmpty()
        if (!_isProcessing.compareAndSet(expect = false, update = true)) {
            return@withContext _pendingRequests.value.none { it.status == "PENDING" || it.status == "FAILED" }
        }

        try {
            val currentList = _pendingRequests.value.filter { it.status == "PENDING" || it.status == "FAILED" }
            if (currentList.isEmpty()) return@withContext true

            val completedOrDroppedIds = mutableSetOf<String>()
            val updatedFailedItems = mutableMapOf<String, OfflineRequest>()

            for ((index, req) in currentList.withIndex()) {
                try {
                    if (!isOnline()) {
                        continue
                    }

                    // Throttle between consecutive requests (2.5s delay between items) to protect network & quota
                    if (index > 0) {
                        delay(INTER_REQUEST_DELAY_MS)
                    }

                    val success = try {
                        executeRequest(req)
                    } catch (e: Exception) {
                        Log.e(TAG, "Execution error for request ${req.id}: ${e.message}")
                        false
                    }

                    if (success) {
                        completedOrDroppedIds.add(req.id)
                        onItemProcessed?.invoke(req, true)
                    } else {
                        val nextRetry = req.retryCount + 1
                        val isCritical = req.type == "SOS" // لا يُسقط أبداً
                        if (isCritical || nextRetry < MAX_RETRIES) {
                            updatedFailedItems[req.id] = req.copy(retryCount = nextRetry, status = "FAILED")
                            val backoffDelayMs = BASE_RETRY_DELAY_MS * (1L shl (nextRetry - 1).coerceIn(0, 4))
                            delay(backoffDelayMs)
                        } else {
                            Log.w(TAG, "Request ${req.id} exceeded max retries and will be dropped.")
                            completedOrDroppedIds.add(req.id)
                        }
                        onItemProcessed?.invoke(req, false)
                    }
                } catch (itemEx: Exception) {
                    Log.e(TAG, "Unexpected queue item error for ${req.id}: ${itemEx.message}")
                }
            }

            val mergedList = synchronized(storageLock) {
                val updated = _pendingRequests.value
                    .filterNot { it.id in completedOrDroppedIds }
                    .map { updatedFailedItems[it.id] ?: it }
                    .sortedBy { it.priority }
                _pendingRequests.value = updated
                saveQueueToStorage()
                updated
            }
            mergedList.none { it.status == "PENDING" || it.status == "FAILED" }
        } finally {
            _isProcessing.value = false
        }
    }

    private suspend fun executeRequest(req: OfflineRequest): Boolean = withContext(Dispatchers.IO) {
        try {
            val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
            val chId = req.data["channelId"] as? String
            if (req.type == "MESSAGE" && chId.isNullOrBlank()) {
                Log.w(TAG, "Dropping unrouted MESSAGE offline request without channelId: ${req.id}")
                return@withContext true
            }

            val explicitCollection = (req.data["collection"] as? String)?.trim().orEmpty()
            val explicitDocId = (req.data["docId"] as? String)?.trim().orEmpty()
            val collection = when (req.type) {
                "BOOKING" -> "bookings"
                "REQUEST" -> "instant_requests"
                "OFFER" -> "offers"
                "SOS" -> "sos_alerts"
                "ADMIN_UPDATE" -> explicitCollection.ifBlank { "offline_sync_logs" }
                else -> "offline_sync_logs"
            }
            val targetDoc = when {
                req.type == "ADMIN_UPDATE" && explicitDocId.isNotBlank() -> explicitDocId
                req.data["id"] is String && (req.data["id"] as String).isNotBlank() -> req.data["id"] as String
                else -> req.id
            }

            val payloadData = if (req.type == "ADMIN_UPDATE" && explicitCollection.isNotBlank() && explicitDocId.isNotBlank()) {
                req.data.filterKeys { it != "collection" && it != "docId" }
            } else {
                req.data
            }

            val docRef = if (req.type == "MESSAGE" && !chId.isNullOrBlank()) {
                db.collection("chat_channels").document(chId).collection("messages").document(targetDoc)
            } else {
                db.collection(collection).document(targetDoc)
            }

            withTimeoutOrNull(8000L) {
                suspendCancellableCoroutine { continuation ->
                    docRef.set(payloadData, com.google.firebase.firestore.SetOptions.merge())
                        .addOnSuccessListener {
                            if (continuation.isActive) continuation.resume(true)
                        }
                        .addOnFailureListener {
                            if (continuation.isActive) continuation.resume(false)
                        }
                }
            } ?: false
        } catch (e: Exception) {
            Log.w(TAG, "executeRequest failed for ${req.id}: ${e.message}")
            false
        }
    }

    /**
     * 4. إلغاء طلب من القائمة
     */
    fun cancelRequest(requestId: String) = synchronized(storageLock) {
        _pendingRequests.update { list -> list.filterNot { it.id == requestId } }
        saveQueueToStorage()
    }

    /**
     * 5. إعادة محاولة الطلبات الفاشلة
     */
    fun retryFailedRequests() {
        synchronized(storageLock) {
            _pendingRequests.update { list ->
                list.map {
                    if (it.status == "FAILED") it.copy(status = "PENDING", retryCount = 0) else it
                }
            }
            saveQueueToStorage()
        }
        if (isOnline()) {
            processQueue()
        }
    }

    /**
     * 6. مسح قائمة الانتظار
     */
    fun clearQueue() = synchronized(storageLock) {
        _pendingRequests.value = emptyList()
        prefs.edit().remove(KEY_QUEUE).apply()
    }

    /**
     * 6-ب. مسح عند الخروج من الحساب مع الإبقاء على نداءات الفزعة SOS فقط
     */
    fun clearForLogout() = synchronized(storageLock) {
        _pendingRequests.update { list -> list.filter { it.type == "SOS" } }
        saveQueueToStorage()
    }

    /**
     * 7. حجم قائمة الانتظار
     */
    fun getQueueSize(): Int = _pendingRequests.value.size

    /**
     * 8. التحقق من توفر وسيط اتصال الإنترنت
     */
    fun isOnline(): Boolean = com.example.NetworkUtils.hasInternetTransport(context)
}
