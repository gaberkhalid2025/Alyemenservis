package com.example.data.repositories

import com.example.data.LocalAppCacheManager
import com.example.data.SpecialOfferEntity
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OffersRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val cacheManager: LocalAppCacheManager
) {
    companion object {
        private const val OFFERS_CACHE_TTL_MS = 5 * 60 * 1000L
        private const val OFFERS_QUERY_LIMIT = 30L
    }

    @Volatile
    private var lastOffersFetchMs: Long = 0L

    suspend fun getOffers(forceRefresh: Boolean = false): Result<List<SpecialOfferEntity>> {
        val now = System.currentTimeMillis()
        if (!forceRefresh && (now - lastOffersFetchMs) < OFFERS_CACHE_TTL_MS) {
            val cached = readLocalCache()
            if (cached.isNotEmpty()) {
                return Result.success(cached)
            }
        }
        return try {
            val snapshot = firestore.collection("special_offers")
                .limit(OFFERS_QUERY_LIMIT)
                .get()
                .await()

            var offers = snapshot.documents.mapNotNull { doc ->
                doc.toObject(SpecialOfferEntity::class.java)?.copy(id = doc.id)
            }

            if (offers.isEmpty()) {
                val legacySnapshot = firestore.collection("offers")
                    .limit(OFFERS_QUERY_LIMIT)
                    .get()
                    .await()
                offers = legacySnapshot.documents.mapNotNull { doc ->
                    doc.toObject(SpecialOfferEntity::class.java)?.copy(id = doc.id)
                }
            }

            lastOffersFetchMs = System.currentTimeMillis()
            cacheManager.saveOffersCache(SpecialOfferEntity.serializeList(offers))
            Result.success(offers)
        } catch (e: Exception) {
            val fallbackStr = cacheManager.getOffersCacheRaw()
            val fallback = if (fallbackStr != "[]") SpecialOfferEntity.parseList(fallbackStr) else emptyList()
            if (fallback.isNotEmpty()) {
                Result.success(fallback)
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun getOffersForEntity(entityId: String): Result<List<SpecialOfferEntity>> {
        if (entityId.isBlank()) return getOffers()
        return try {
            val byProvider = firestore.collection("special_offers")
                .whereEqualTo("providerId", entityId)
                .limit(OFFERS_QUERY_LIMIT)
                .get()
                .await()
            val byOwner = runCatching {
                firestore.collection("special_offers")
                    .whereEqualTo("ownerId", entityId)
                    .limit(OFFERS_QUERY_LIMIT)
                    .get()
                    .await()
            }.getOrNull()
            val merged = LinkedHashMap<String, SpecialOfferEntity>()
            byProvider.documents.forEach { doc ->
                doc.toObject(SpecialOfferEntity::class.java)?.copy(id = doc.id)?.let { merged[doc.id] = it }
            }
            byOwner?.documents?.forEach { doc ->
                doc.toObject(SpecialOfferEntity::class.java)?.copy(id = doc.id)?.let { merged.putIfAbsent(doc.id, it) }
            }
            Result.success(merged.values.toList())
        } catch (e: Exception) {
            val cached = readLocalCache().filter { it.providerId == entityId }
            if (cached.isNotEmpty()) Result.success(cached) else Result.failure(e)
        }
    }

    private fun readLocalCache(): MutableList<SpecialOfferEntity> {
        val raw = cacheManager.getOffersCacheRaw()
        return if (raw.isNotBlank() && raw != "[]") {
            SpecialOfferEntity.parseList(raw).toMutableList()
        } else {
            mutableListOf()
        }
    }

    suspend fun addOffer(offer: SpecialOfferEntity): Result<Unit> = saveOfferInternal(offer, isUpdate = false)

    suspend fun updateOffer(offer: SpecialOfferEntity): Result<Unit> = saveOfferInternal(offer, isUpdate = true)

    private suspend fun saveOfferInternal(offer: SpecialOfferEntity, isUpdate: Boolean): Result<Unit> {
        return try {
            val docId = offer.id.ifBlank { java.util.UUID.randomUUID().toString() }
            val finalOffer = offer.copy(id = docId)
            val currentUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
            val ownerUid = currentUser?.uid.orEmpty()
            val emailPhone = currentUser?.email
                ?.substringBefore("@")
                ?.removePrefix("user_")
                ?.removePrefix("usr_")
                ?.takeIf { it.any(Char::isDigit) }
                ?.let { com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(it).filter(Char::isDigit) }
                .orEmpty()
            val syncMeta = buildMap<String, Any> {
                put("ownerId", finalOffer.providerId)
                put("storeId", finalOffer.providerId)
                if (ownerUid.isNotBlank()) put("ownerUid", ownerUid)
                if (emailPhone.length >= 7) put("phone", emailPhone)
                put("isActive", finalOffer.isEnabled)
                put("updatedAt", System.currentTimeMillis())
            }
            val offerDoc = firestore.collection("special_offers").document(docId)
            offerDoc.set(finalOffer).await()
            offerDoc.set(syncMeta, com.google.firebase.firestore.SetOptions.merge()).await()
            try {
                val legacyDoc = firestore.collection("offers").document(docId)
                legacyDoc.set(finalOffer).await()
                runCatching { legacyDoc.set(syncMeta, com.google.firebase.firestore.SetOptions.merge()).await() }
            } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("OffersRepository", ignoredErr) }
            lastOffersFetchMs = 0L
            val updatedOffers = if (isUpdate) {
                readLocalCache().map { if (it.id == docId) finalOffer else it }
            } else {
                readLocalCache().also { list ->
                    if (list.none { it.id == docId }) list.add(0, finalOffer)
                }
            }
            cacheManager.saveOffersCache(SpecialOfferEntity.serializeList(updatedOffers))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteOffer(offerId: String): Result<Unit> {
        return try {
            firestore.collection("special_offers").document(offerId).delete().await()
            try {
                firestore.collection("offers").document(offerId).delete().await()
            } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("OffersRepository", ignoredErr) }
            lastOffersFetchMs = 0L
            val currentOffers = readLocalCache().filter { it.id != offerId }
            cacheManager.saveOffersCache(SpecialOfferEntity.serializeList(currentOffers))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
