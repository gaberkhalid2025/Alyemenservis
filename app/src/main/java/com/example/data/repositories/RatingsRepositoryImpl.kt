package com.example.data.repositories

import android.content.Context
import com.example.domain.entities.RatingReviewEntity
import com.example.utils.AppConstants
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * 📦 RatingsRepositoryImpl
 */
class RatingsRepositoryImpl(
    @Suppress("UNUSED_PARAMETER") context: Context? = null
) : IRatingsRepository {

    private val firestore = FirebaseFirestore.getInstance()

    override fun getTargetRatings(targetId: String): Flow<List<RatingReviewEntity>> = callbackFlow {
        val cleanTargetId = targetId.trim()
        if (cleanTargetId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener: ListenerRegistration = firestore.collection(AppConstants.COL_RATINGS)
            .whereEqualTo("targetId", cleanTargetId)
            .limit(60)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val list = snapshot.documents.mapNotNull { doc ->
                    val entity = try {
                        doc.toObject(com.example.data.RatingEntity::class.java)?.copy(id = doc.id)
                    } catch (_: Exception) {
                        null
                    }
                    RatingReviewEntity(
                        id = doc.id,
                        targetId = cleanTargetId,
                        authorName = doc.getString("userName")?.takeIf { it.isNotBlank() }
                            ?: doc.getString("authorName")?.takeIf { it.isNotBlank() }
                            ?: entity?.userName?.takeIf { it.isNotBlank() }
                            ?: "عميل",
                        authorPhone = doc.getString("userPhone")?.takeIf { it.isNotBlank() }
                            ?: doc.getString("authorPhone")
                            ?: entity?.userPhone
                            ?: "",
                        rating = doc.getDouble("rating") ?: entity?.rating?.toDouble() ?: 5.0,
                        comment = doc.getString("comment") ?: doc.getString("review") ?: entity?.comment ?: "",
                        dateTimestamp = doc.getLong("timestamp") ?: doc.getLong("dateTimestamp") ?: entity?.timestamp ?: System.currentTimeMillis(),
                        ownerReply = doc.getString("ownerReply")
                            ?: doc.getString("replyText")
                            ?: doc.getString("reply")
                            ?: ""
                    )
                }
                trySend(list)
            }

        awaitClose { listener.remove() }
    }

    override suspend fun addRating(rating: RatingReviewEntity): Result<String> {
        return try {
            val cleanTargetId = rating.targetId.trim()
            if (cleanTargetId.isBlank()) {
                return Result.failure(IllegalArgumentException("معرف الجهة المقيمة غير صالح"))
            }
            val currentUid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
            val id = rating.id.trim().ifBlank { com.example.utils.EntityIdGenerator.generateReviewId() }
            val now = if (rating.dateTimestamp > 0L) rating.dateTimestamp else System.currentTimeMillis()
            val safeRating = if (rating.rating.isNaN() || rating.rating.isInfinite()) 5.0 else rating.rating.coerceIn(1.0, 5.0)
            val inferredTargetType = when {
                cleanTargetId.startsWith("p_", ignoreCase = true) || cleanTargetId.endsWith("_PROVIDER", ignoreCase = true) -> "PROVIDER"
                cleanTargetId.startsWith("prop_", ignoreCase = true) || cleanTargetId.endsWith("_PROPERTY", ignoreCase = true) -> "PROPERTY"
                cleanTargetId.endsWith("_RESTAURANT", ignoreCase = true) -> "RESTAURANT"
                cleanTargetId.endsWith("_MEDICAL", ignoreCase = true) -> "MEDICAL"
                else -> "STORE"
            }
            val map = buildMap<String, Any> {
                put("id", id)
                put("targetId", cleanTargetId)
                put("targetType", inferredTargetType)
                if (currentUid.isNotBlank()) put("userId", currentUid)
                put("userName", rating.authorName.trim().ifBlank { "عميل" })
                put("authorName", rating.authorName.trim().ifBlank { "عميل" })
                put("userPhone", rating.authorPhone.trim())
                put("authorPhone", rating.authorPhone.trim())
                put("rating", safeRating)
                put("qualityRating", safeRating)
                put("speedRating", safeRating)
                put("professionalismRating", safeRating)
                put("priceFairnessRating", safeRating)
                put("comment", rating.comment.trim())
                put("isApproved", true)
                put("timestamp", now)
                put("dateTimestamp", now)
            }
            firestore.collection(AppConstants.COL_RATINGS).document(id).set(map).await()
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun replyToRating(ratingId: String, replyText: String): Result<Unit> {
        val cleanId = ratingId.trim()
        val cleanReply = replyText.trim()
        if (cleanId.isBlank() || cleanReply.isBlank()) {
            return Result.failure(IllegalArgumentException("نص الرد ومعرف التقييم مطلوبان"))
        }
        return try {
            val currentUid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
            val updates = buildMap<String, Any> {
                put("ownerReply", cleanReply)
                put("replyText", cleanReply)
                put("repliedAt", System.currentTimeMillis())
                if (currentUid.isNotBlank()) put("repliedByUid", currentUid)
            }
            firestore.collection(AppConstants.COL_RATINGS).document(cleanId)
                .update(updates).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
