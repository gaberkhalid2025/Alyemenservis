package com.example.data.repositories

import android.content.Context
import com.example.domain.entities.GalleryAlbumEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * 📦 GalleryRepositoryImpl
 */
class GalleryRepositoryImpl(
    @Suppress("UNUSED_PARAMETER") context: Context? = null
) : IGalleryRepository {

    private val firestore = FirebaseFirestore.getInstance()

    override fun getOwnerGallery(ownerId: String): Flow<List<GalleryAlbumEntity>> = callbackFlow {
        val cleanOwnerId = ownerId.trim()
        if (cleanOwnerId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val listener: ListenerRegistration = firestore.collection("galleries")
            .whereEqualTo("ownerId", cleanOwnerId)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val list = snapshot.documents.mapNotNull { doc ->
                    @Suppress("UNCHECKED_CAST")
                    GalleryAlbumEntity(
                        id = doc.id,
                        ownerId = cleanOwnerId,
                        title = doc.getString("title") ?: "معرض الصور",
                        imageUrls = (doc.get("imageUrls") as? List<String>) ?: emptyList(),
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    )
                }
                trySend(list)
            }

        awaitClose { listener.remove() }
    }

    override suspend fun saveGalleryAlbum(album: GalleryAlbumEntity): Result<String> {
        return try {
            val id = album.id.trim().ifBlank { UUID.randomUUID().toString() }
            val createdAt = if (album.createdAt > 0L) album.createdAt else System.currentTimeMillis()
            val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            val ownerUid = currentUser?.uid.orEmpty()
            val emailPhone = currentUser?.email
                ?.substringBefore("@")
                ?.removePrefix("user_")
                ?.removePrefix("usr_")
                ?.takeIf { it.any(Char::isDigit) }
                ?.let { com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(it).filter(Char::isDigit) }
                .orEmpty()
            val map = buildMap<String, Any> {
                put("id", id)
                put("ownerId", album.ownerId.trim())
                if (ownerUid.isNotBlank()) put("ownerUid", ownerUid)
                if (emailPhone.length >= 7) put("phone", emailPhone)
                put("title", album.title.trim().ifBlank { "معرض الصور" })
                put("imageUrls", album.imageUrls.filter { it.isNotBlank() })
                put("createdAt", createdAt)
            }
            firestore.collection("galleries").document(id).set(map).await()
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteGalleryAlbum(albumId: String): Result<Unit> {
        return try {
            val cleanId = albumId.trim()
            if (cleanId.isBlank()) {
                return Result.failure(IllegalArgumentException("معرف الألبوم غير صالح"))
            }
            firestore.collection("galleries").document(cleanId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
