package com.example.data.repositories

import android.content.Context
import com.example.domain.entities.ProductItemEntity
import com.example.utils.AppConstants
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * 📦 ProductsRepositoryImpl
 */
class ProductsRepositoryImpl(
    @Suppress("UNUSED_PARAMETER") context: Context? = null
) : IProductsRepository {

    private val firestore = FirebaseFirestore.getInstance()

    override fun getOwnerProducts(ownerId: String): Flow<List<ProductItemEntity>> = callbackFlow {
        val cleanOwnerId = ownerId.trim()
        if (cleanOwnerId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val byOwnerMap = linkedMapOf<String, ProductItemEntity>()
        val byStoreMap = linkedMapOf<String, ProductItemEntity>()

        fun emitMerged() {
            val merged = LinkedHashMap<String, ProductItemEntity>(byOwnerMap.size + byStoreMap.size)
            byOwnerMap.forEach { (k, v) -> merged[k] = v }
            byStoreMap.forEach { (k, v) -> merged.putIfAbsent(k, v) }
            trySend(merged.values.sortedByDescending { it.createdAt })
        }

        fun mapDoc(doc: com.google.firebase.firestore.DocumentSnapshot): ProductItemEntity? {
            val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
            if (isDel) return null
            return ProductItemEntity(
                id = doc.id,
                ownerId = doc.getString("ownerId")?.ifBlank { doc.getString("storeId") ?: cleanOwnerId } ?: cleanOwnerId,
                title = doc.getString("title") ?: doc.getString("name") ?: "",
                description = doc.getString("description") ?: "",
                category = doc.getString("category")?.takeIf { it.isNotBlank() }
                    ?: doc.getString("subCategory") ?: "",
                priceYer = doc.getDouble("priceYer") ?: doc.getDouble("price") ?: 0.0,
                imageUrl = doc.getString("imageUrl") ?: "",
                isAvailable = doc.getBoolean("isAvailable") ?: true,
                createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                isOffer = doc.getBoolean("isOffer") == true,
                discountPercent = (doc.getLong("discountPercent") ?: 0L).toInt(),
                oldPriceYer = doc.getDouble("oldPriceYer") ?: doc.getDouble("oldPrice") ?: 0.0,
                unit = doc.getString("unit") ?: ""
            )
        }

        val ownerListener: ListenerRegistration = firestore.collection(AppConstants.COL_PRODUCTS)
            .whereEqualTo("ownerId", cleanOwnerId)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error == null && snapshot != null) {
                    byOwnerMap.clear()
                    snapshot.documents.forEach { doc ->
                        mapDoc(doc)?.let { byOwnerMap[it.id] = it }
                    }
                    emitMerged()
                }
            }

        val storeListener: ListenerRegistration = firestore.collection(AppConstants.COL_PRODUCTS)
            .whereEqualTo("storeId", cleanOwnerId)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error == null && snapshot != null) {
                    byStoreMap.clear()
                    snapshot.documents.forEach { doc ->
                        mapDoc(doc)?.let { byStoreMap[it.id] = it }
                    }
                    emitMerged()
                }
            }

        awaitClose {
            ownerListener.remove()
            storeListener.remove()
        }
    }

    override fun getAllAvailableProducts(): Flow<List<ProductItemEntity>> = callbackFlow {
        val listener: ListenerRegistration = firestore.collection(AppConstants.COL_PRODUCTS)
            .whereEqualTo("isAvailable", true)
            .limit(80)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val items = snapshot.documents.mapNotNull { doc ->
                    val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                    if (isDel) return@mapNotNull null
                    ProductItemEntity(
                        id = doc.id,
                        ownerId = doc.getString("ownerId") ?: "",
                        title = doc.getString("title") ?: doc.getString("name") ?: "",
                        description = doc.getString("description") ?: "",
                        category = doc.getString("category")?.takeIf { it.isNotBlank() }
                            ?: doc.getString("subCategory") ?: "",
                        priceYer = doc.getDouble("priceYer") ?: doc.getDouble("price") ?: 0.0,
                        imageUrl = doc.getString("imageUrl") ?: "",
                        isAvailable = true,
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                        isOffer = doc.getBoolean("isOffer") == true,
                        discountPercent = (doc.getLong("discountPercent") ?: 0L).toInt(),
                        oldPriceYer = doc.getDouble("oldPriceYer") ?: doc.getDouble("oldPrice") ?: 0.0,
                        unit = doc.getString("unit") ?: ""
                    )
                }
                trySend(items)
            }

        awaitClose { listener.remove() }
    }

    override suspend fun addProduct(product: ProductItemEntity): Result<String> {
        return try {
            val id = product.id.trim().ifBlank { UUID.randomUUID().toString() }
            val createdAt = if (product.createdAt > 0L) product.createdAt else System.currentTimeMillis()
            val safePrice = if (product.priceYer.isNaN() || product.priceYer.isInfinite() || product.priceYer < 0.0) 0.0 else product.priceYer
            val safeOldPrice = if (product.oldPriceYer.isNaN() || product.oldPriceYer.isInfinite() || product.oldPriceYer < 0.0) 0.0 else product.oldPriceYer
            val safeDiscount = product.discountPercent.coerceIn(0, 99)
            val currentUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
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
                put("ownerId", product.ownerId.trim())
                put("storeId", product.ownerId.trim())
                if (ownerUid.isNotBlank()) put("ownerUid", ownerUid)
                if (emailPhone.length >= 7) put("phone", emailPhone)
                put("title", product.title.trim())
                put("name", product.title.trim())
                put("description", product.description.trim())
                put("category", product.category.trim())
                put("subCategory", product.category.trim())
                put("priceYer", safePrice)
                put("price", safePrice)
                put("imageUrl", product.imageUrl.trim())
                put("isAvailable", product.isAvailable)
                put("isDeleted", false)
                put("isOffer", product.isOffer || safeDiscount > 0)
                put("discountPercent", safeDiscount)
                put("oldPriceYer", safeOldPrice)
                put("oldPrice", safeOldPrice)
                put("unit", product.unit.trim())
                put("createdAt", createdAt)
                put("updatedAt", System.currentTimeMillis())
            }
            firestore.collection(AppConstants.COL_PRODUCTS).document(id).set(map).await()
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(firestore, "products")
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateProduct(product: ProductItemEntity): Result<Unit> {
        return try {
            val cleanId = product.id.trim()
            if (cleanId.isBlank()) {
                return Result.failure(IllegalArgumentException("معرف المنتج غير صالح"))
            }
            val safePrice = if (product.priceYer.isNaN() || product.priceYer.isInfinite() || product.priceYer < 0.0) 0.0 else product.priceYer
            val safeOldPrice = if (product.oldPriceYer.isNaN() || product.oldPriceYer.isInfinite() || product.oldPriceYer < 0.0) 0.0 else product.oldPriceYer
            val safeDiscount = product.discountPercent.coerceIn(0, 99)
            val map = mapOf(
                "title" to product.title.trim(),
                "name" to product.title.trim(),
                "description" to product.description.trim(),
                "category" to product.category.trim(),
                "subCategory" to product.category.trim(),
                "priceYer" to safePrice,
                "price" to safePrice,
                "imageUrl" to product.imageUrl.trim(),
                "isAvailable" to product.isAvailable,
                "isOffer" to (product.isOffer || safeDiscount > 0),
                "discountPercent" to safeDiscount,
                "oldPriceYer" to safeOldPrice,
                "oldPrice" to safeOldPrice,
                "unit" to product.unit.trim(),
                "updatedAt" to System.currentTimeMillis()
            )
            firestore.collection(AppConstants.COL_PRODUCTS).document(cleanId).update(map).await()
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(firestore, "products")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteProduct(productId: String): Result<Unit> {
        return try {
            val cleanId = productId.trim()
            if (cleanId.isBlank()) {
                return Result.failure(IllegalArgumentException("معرف المنتج غير صالح"))
            }
            firestore.collection(AppConstants.COL_PRODUCTS).document(cleanId).delete().await()
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(firestore, "products", includeFullRefresh = true)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
