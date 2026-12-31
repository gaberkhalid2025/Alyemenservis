package com.example.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.utils.FullSyncManager
import com.example.utils.OfflineQueueManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * 🔄 SyncWorker - عامل مزامنة البيانات المحلية وسجلات الحجوزات في الخلفية بذكاء لتوفير الإنترنت
 */
class SyncWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface SyncWorkerEntryPoint {
        fun fullSyncManager(): FullSyncManager
        fun offlineQueueManager(): OfflineQueueManager
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!com.example.NetworkUtils.isNetworkAvailable(applicationContext)) {
            com.example.utils.SafeLog.debug(TAG, "No validated network connection available, deferring background sync")
            return@withContext if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                Result.retry()
            } else {
                Result.failure()
            }
        }

        return@withContext try {
            val (syncManager, offlineQueue) = try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    applicationContext,
                    SyncWorkerEntryPoint::class.java
                )
                entryPoint.fullSyncManager() to entryPoint.offlineQueueManager()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                FullSyncManager(applicationContext) to OfflineQueueManager(applicationContext)
            }

            // 1. سحب أحدث الإعدادات من السحابة إلى الكاش المحلي فقط عند انتهاء صلاحية الكاش لتوفير حصة Spark
            if (syncManager.isSyncRequired()) {
                syncManager.pullRemoteSettingsToLocalCache()
            }

            // 1-ب. مزامنة تفاضلية للفهرس المحلي (Room catalog_items) فقط للوثائق المحدّثة مع احترام QuotaGuard (M5: نسخة مشتركة)
            try {
                com.example.data.repositories.CatalogRepository.getInstance(applicationContext).syncAllSections(force = false)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn(TAG, "Catalog delta sync skipped: ${e.message}")
            }

            // 2. معالجة طابور وضع عدم الاتصال (Offline Queue) والانتظار الفعلي حتى اكتمال الإرسال
            val queueSuccess = offlineQueue.processQueueSuspend()

            // 2-ب. تفريغ حجوزات طابور LocalAppCacheManager القديم بأمان (H7: فكّ JSON المتداخل، معرّف حتمي، حذف الناجح فقط)
            var legacyQueueSuccess = true
            try {
                val legacyCache = com.example.data.LocalAppCacheManager(applicationContext)
                val rawQueue = legacyCache.getOfflineQueueRaw()
                val arr = org.json.JSONArray(rawQueue)
                if (arr.length() > 0) {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    val syncedIds = mutableSetOf<String>()
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val itemId = com.example.data.LocalAppCacheManager.deterministicOfflineActionId(item)
                        if (item.optString("type") != "CREATE_BOOKING") {
                            // إبقاء الأنواع الأخرى غير المعالجة في الطابور وعدم مسحها
                            continue
                        }
                        val payloadStr = item.optString("payloadJson")
                        if (payloadStr.isBlank()) {
                            syncedIds.add(itemId)
                            continue
                        }
                        val payloadObj = try {
                            org.json.JSONObject(payloadStr)
                        } catch (pe: Exception) {
                            com.example.utils.SafeLog.warn(TAG, "Removing malformed legacy booking payload ($itemId): ${pe.message}")
                            syncedIds.add(itemId)
                            continue
                        }
                        val dataMap = payloadObj.toFirestoreMap()
                        val rawDocId = payloadObj.optString("id").trim()
                        val docId = if (rawDocId.isNotBlank()) rawDocId else "legacy_${itemId}"
                        try {
                            db.collection(com.example.utils.AppConstants.COL_BOOKINGS)
                                .document(docId)
                                .set(dataMap, com.google.firebase.firestore.SetOptions.merge())
                                .await()
                            syncedIds.add(itemId)
                        } catch (ce: kotlinx.coroutines.CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            com.example.utils.SafeLog.warn(TAG, "Legacy booking flush failed ($docId): ${e.message}")
                            legacyQueueSuccess = false
                        }
                    }
                    if (syncedIds.isNotEmpty()) {
                        legacyCache.removeOfflineActions(syncedIds)
                    }
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn(TAG, "Legacy offline queue flush skipped: ${e.message}")
                legacyQueueSuccess = false
            }

            // 3. تنظيف الكاش المحلي والرسائل القديمة (>30 يوماً) لتوفير الذاكرة وسعة الجهاز
            try {
                com.example.data.local.ChatLocalDataSource.getInstance(applicationContext).pruneStaleCache()
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn(TAG, "Chat cache prune warning: ${e.message}")
            }

            if (queueSuccess && legacyQueueSuccess) {
                Result.success()
            } else {
                if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                    Result.retry()
                } else {
                    Result.failure()
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.utils.SafeLog.error(TAG, "Background sync worker failed: ${e.message}", e)
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }

    companion object {
        private const val TAG = "SyncWorker"
        private const val MAX_RETRY_ATTEMPTS = 3
        const val WORK_NAME = "periodic_sync_work"

        internal fun org.json.JSONObject.toFirestoreMap(): Map<String, Any?> {
            val out = LinkedHashMap<String, Any?>()
            val keys = keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = unwrapJsonValue(opt(k))
            }
            return out
        }

        private fun unwrapJsonValue(v: Any?): Any? = when (v) {
            null, org.json.JSONObject.NULL -> null
            is org.json.JSONObject -> v.toFirestoreMap()
            is org.json.JSONArray -> (0 until v.length()).map { idx -> unwrapJsonValue(v.opt(idx)) }
            else -> v
        }
    }
}

