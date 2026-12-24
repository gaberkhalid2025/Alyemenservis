package com.example.data.repositories

import android.content.Context
import com.example.domain.entities.FavoriteItemEntity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * 📦 FavoritesRepositoryImpl
 */
class FavoritesRepositoryImpl(
    @Suppress("UNUSED_PARAMETER") context: Context? = null
) : IFavoritesRepository {

    private val firestore = FirebaseFirestore.getInstance()

    override fun getUserFavorites(userId: String): Flow<List<FavoriteItemEntity>> = callbackFlow {
        val cleanUserId = userId.trim()
        if (cleanUserId.isBlank() || cleanUserId.equals("guest", ignoreCase = true) || cleanUserId.startsWith("USR_GUEST_")) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener: ListenerRegistration = firestore.collection("users")
            .document(cleanUserId)
            .collection("favorites")
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val list = snapshot.documents.mapNotNull { doc ->
                    FavoriteItemEntity(
                        id = doc.id,
                        userId = cleanUserId,
                        targetId = doc.getString("targetId") ?: "",
                        targetType = doc.getString("targetType") ?: "PROVIDER",
                        title = doc.getString("title") ?: "",
                        category = doc.getString("category") ?: "",
                        city = doc.getString("city") ?: "",
                        imageUrl = doc.getString("imageUrl") ?: "",
                        rating = doc.getDouble("rating") ?: 5.0,
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    )
                }
                trySend(list)
            }

        awaitClose { listener.remove() }
    }

    override suspend fun addFavorite(favorite: FavoriteItemEntity): Result<Unit> {
        return try {
            val cleanUserId = favorite.userId.trim()
            val favId = favorite.id.trim().ifBlank { favorite.targetId.trim() }
            if (cleanUserId.isBlank() || favId.isBlank()) {
                return Result.failure(IllegalArgumentException("معرف المستخدم أو العنصر المفضل غير صالح"))
            }
            val map = mapOf(
                "targetId" to favorite.targetId.trim(),
                "targetType" to favorite.targetType.trim().ifBlank { "PROVIDER" },
                "title" to favorite.title.trim(),
                "category" to favorite.category.trim(),
                "city" to favorite.city.trim(),
                "imageUrl" to favorite.imageUrl.trim(),
                "rating" to favorite.rating.coerceIn(0.0, 5.0),
                "createdAt" to System.currentTimeMillis()
            )
            firestore.collection("users").document(cleanUserId)
                .collection("favorites").document(favId).set(map).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeFavorite(userId: String, targetId: String): Result<Unit> {
        return try {
            val cleanUserId = userId.trim()
            val cleanTargetId = targetId.trim()
            if (cleanUserId.isBlank() || cleanTargetId.isBlank()) {
                return Result.failure(IllegalArgumentException("معرف المستخدم أو العنصر المفضل غير صالح"))
            }
            firestore.collection("users").document(cleanUserId)
                .collection("favorites").document(cleanTargetId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun isFavorite(userId: String, targetId: String): Boolean {
        val cleanUserId = userId.trim()
        val cleanTargetId = targetId.trim()
        if (cleanUserId.isBlank() || cleanTargetId.isBlank()) return false
        return try {
            val doc = firestore.collection("users").document(cleanUserId)
                .collection("favorites").document(cleanTargetId).get().await()
            doc.exists()
        } catch (e: Exception) {
            false
        }
    }
}
