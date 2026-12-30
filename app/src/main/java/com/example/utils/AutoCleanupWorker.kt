package com.example.utils

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class AutoCleanupWorker(
    ctx: Context,
    params: WorkerParameters
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        return try {
            val currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                ?: return Result.success()
            val claims = runCatching { currentUser.getIdToken(true).await().claims }.getOrNull().orEmpty()
            val isStaff = (claims["admin"] == true) ||
                (claims["isAdmin"] == true) ||
                (claims["isOwner"] == true) ||
                (claims["isSuperAdmin"] == true) ||
                (claims["role"]?.toString()?.lowercase() in listOf("admin", "owner", "super_admin", "supervisor"))

            val daysToKeep = inputData.getInt(KEY_DAYS_TO_KEEP, 30).coerceAtLeast(1)
            val cutoffTime = System.currentTimeMillis() - (daysToKeep * 24L * 60L * 60L * 1000L)
            val db = FirebaseFirestore.getInstance()

            val snapshot = if (isStaff) {
                db.collection("notifications")
                    .whereLessThan("timestamp", cutoffTime)
                    .limit(450)
                    .get()
                    .await()
            } else {
                val sp = applicationContext.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
                val rawPhone = sp.getString("user_phone", "").orEmpty()
                val decPhone = when {
                    rawPhone.isBlank() -> ""
                    SecurityCryptoUtils.isEncryptedPayload(rawPhone) -> SecurityCryptoUtils.decrypt(rawPhone).ifBlank { rawPhone }
                    else -> rawPhone
                }
                val normPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(decPhone)
                if (normPhone.isBlank()) return Result.success()
                db.collection("notifications")
                    .whereEqualTo("targetValue", normPhone)
                    .whereLessThan("timestamp", cutoffTime)
                    .limit(200)
                    .get()
                    .await()
            }

            if (!snapshot.isEmpty) {
                snapshot.documents.chunked(450).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit().await()
                }
            }
            Result.success()
        } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
            when (e.code) {
                com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
                    com.example.utils.SafeLog.warn("AutoCleanupWorker", "Skipping cleanup without admin permissions")
                    Result.success()
                }
                com.google.firebase.firestore.FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                com.google.firebase.firestore.FirebaseFirestoreException.Code.INVALID_ARGUMENT -> {
                    com.example.utils.SafeLog.error("AutoCleanupWorker", "Non-retryable Firestore cleanup error: ${e.code}", e)
                    Result.failure()
                }
                else -> {
                    com.example.utils.SafeLog.error("AutoCleanupWorker", "Firestore error cleaning expired notifications", e)
                    Result.retry()
                }
            }
        } catch (e: Exception) {
            com.example.utils.SafeLog.error("AutoCleanupWorker", "Error cleaning expired notifications", e)
            Result.retry()
        }
    }

    companion object {
        const val KEY_DAYS_TO_KEEP = "days_to_keep"
        const val UNIQUE_WORK_NAME = "auto_cleanup_notifications"
    }
}
