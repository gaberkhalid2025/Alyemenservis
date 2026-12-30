package com.example.data.sync

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/**
 * 🏅 الطبقة 5.2: StatsAggregationManager
 * قراءة وتحديث عدادات الإحصائيات المجمّعة (agg_stats/global) بقراءة واحدة فقط
 * بدلاً من عمل count/get على آلاف مستندات الطلبات والحجوزات.
 */
object StatsAggregationManager {

    private const val TAG = "StatsAggregation"
    const val AGG_COLLECTION = "agg_stats"
    const val GLOBAL_DOC = "global"

    data class GlobalStatsSnapshot(
        val totalBookings: Long = 0L,
        val totalOrders: Long = 0L,
        val totalInstantRequests: Long = 0L,
        val totalProviders: Long = 0L,
        val totalStores: Long = 0L,
        val totalUsers: Long = 0L,
        val updatedAt: Long = 0L
    )

    suspend fun fetchGlobalStats(
        db: FirebaseFirestore,
        forceServer: Boolean = false
    ): GlobalStatsSnapshot? {
        return try {
            val snap = FirestoreDeltaSyncManager.getDocumentCacheFirst(
                ref = db.collection(AGG_COLLECTION).document(GLOBAL_DOC),
                forceServer = forceServer
            )
            if (snap != null && snap.exists()) {
                GlobalStatsSnapshot(
                    totalBookings = snap.getLong("totalBookings") ?: 0L,
                    totalOrders = snap.getLong("totalOrders") ?: 0L,
                    totalInstantRequests = snap.getLong("totalInstantRequests") ?: 0L,
                    totalProviders = snap.getLong("totalProviders") ?: 0L,
                    totalStores = snap.getLong("totalStores") ?: 0L,
                    totalUsers = snap.getLong("totalUsers") ?: 0L,
                    updatedAt = snap.getLong("updatedAt") ?: 0L
                )
            } else null
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "fetchGlobalStats failed: ${e.message}")
            null
        }
    }

    fun recordBookingCreated(db: FirebaseFirestore) {
        incrementCounter(db, "totalBookings")
    }

    fun recordOrderCreated(db: FirebaseFirestore) {
        incrementCounter(db, "totalOrders")
    }

    fun recordInstantRequestCreated(db: FirebaseFirestore) {
        incrementCounter(db, "totalInstantRequests")
    }

    private fun incrementCounter(db: FirebaseFirestore, field: String) {
        try {
            val payload = hashMapOf<String, Any>(
                field to FieldValue.increment(1L),
                "updatedAt" to System.currentTimeMillis()
            )
            db.collection(AGG_COLLECTION)
                .document(GLOBAL_DOC)
                .set(payload, SetOptions.merge())
                .addOnFailureListener { e ->
                    com.example.utils.SafeLog.warn(TAG, "incrementCounter($field) warning: ${e.message}")
                }
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "incrementCounter($field) skipped: ${e.message}")
        }
    }
}
