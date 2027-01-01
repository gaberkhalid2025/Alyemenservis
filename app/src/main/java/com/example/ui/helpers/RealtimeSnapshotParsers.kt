package com.example.ui.helpers

import com.example.data.PropertyEntity
import com.example.data.StoreEntity
import com.google.firebase.firestore.DocumentSnapshot

internal fun parseStoreSnapshot(doc: DocumentSnapshot): StoreEntity? = try {
    val obj = doc.toObject(StoreEntity::class.java)
    if (obj != null) {
        val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
        val act = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
        val appr = doc.getBoolean("isApproved") ?: doc.getBoolean("approved") ?: false
        val pin = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true
        val vip = doc.getBoolean("isVip") == true || doc.getBoolean("vip") == true
        val rec = doc.getBoolean("isRecommended") == true || doc.getBoolean("recommended") == true
        val ver = doc.getBoolean("isVerified") == true || doc.getBoolean("verified") == true
        val blk = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true
        val chatDis = doc.getBoolean("isChatDisabled") == true || doc.getBoolean("chatDisabled") == true
        val open = doc.getBoolean("isOpen") ?: doc.getBoolean("open") ?: true
        obj.copy(
            id = doc.id,
            isDeleted = isDel,
            isActive = act,
            isApproved = appr,
            isPinned = pin,
            isVip = vip,
            isRecommended = rec,
            isVerified = ver,
            isBlocked = blk,
            isChatDisabled = chatDis,
            isOpen = open,
            updatedAt = doc.getLong("updatedAt") ?: obj.updatedAt
        )
    } else null
} catch (e: Exception) {
    com.example.utils.SafeLog.warnHandled("RealtimeCatalog", e)
    try {
        StoreEntity(
            id = doc.id,
            sectionId = doc.getString("sectionId") ?: "stores",
            name = doc.getString("name") ?: "",
            description = doc.getString("description") ?: "",
            phone = doc.getString("phone") ?: "",
            categoryId = doc.getString("categoryId") ?: "",
            cityId = doc.getString("cityId") ?: "",
            localNeighborhood = doc.getString("localNeighborhood") ?: "",
            coverImage = doc.getString("coverImage") ?: "",
            logoImage = doc.getString("logoImage") ?: "",
            rating = (doc.getDouble("rating") ?: doc.getLong("rating")?.toDouble() ?: 5.0).toFloat(),
            numReviews = (doc.getLong("numReviews") ?: 0L).toInt(),
            isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true,
            isPinned = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true,
            latitude = doc.getDouble("latitude") ?: doc.getString("latitude")?.toDoubleOrNull() ?: 15.3694,
            longitude = doc.getDouble("longitude") ?: doc.getString("longitude")?.toDoubleOrNull() ?: 44.1910,
            isDeleted = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true,
            isApproved = doc.getBoolean("isApproved") ?: doc.getBoolean("approved") ?: false,
            isVip = doc.getBoolean("isVip") == true || doc.getBoolean("vip") == true,
            isVerified = doc.getBoolean("isVerified") == true || doc.getBoolean("verified") == true,
            isRecommended = doc.getBoolean("isRecommended") == true || doc.getBoolean("recommended") == true,
            isBlocked = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true,
            medicalLicenseNo = doc.getString("medicalLicenseNo") ?: "",
            commercialRegisterNo = doc.getString("commercialRegisterNo") ?: "",
            providerType = doc.getString("providerType") ?: "",
            updatedAt = doc.getLong("updatedAt") ?: 0L,
            isOpen = doc.getBoolean("isOpen") ?: doc.getBoolean("open") ?: true
        )
    } catch (ex: Exception) {
        com.example.utils.SafeLog.warnHandled("RealtimeCatalog", ex)
        null
    }
}

internal fun parsePropertySnapshot(doc: DocumentSnapshot): PropertyEntity? = try {
    val obj = doc.toObject(PropertyEntity::class.java)
    if (obj != null) {
        val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
        val act = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
        val appr = doc.getBoolean("isApproved") ?: doc.getBoolean("approved") ?: false
        val pin = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true
        val vip = doc.getBoolean("isVip") == true || doc.getBoolean("vip") == true
        val rec = doc.getBoolean("isRecommended") == true || doc.getBoolean("recommended") == true
        val ver = doc.getBoolean("isVerified") == true || doc.getBoolean("verified") == true
        val blk = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true
        obj.copy(
            id = doc.id,
            isDeleted = isDel,
            isActive = act,
            isApproved = appr,
            isPinned = pin,
            isVip = vip,
            isRecommended = rec,
            isVerified = ver,
            isBlocked = blk,
            updatedAt = doc.getLong("updatedAt") ?: obj.updatedAt
        )
    } else null
} catch (e: Exception) {
    com.example.utils.SafeLog.warnHandled("RealtimeCatalog", e)
    try {
        PropertyEntity(
            id = doc.id,
            sectionId = doc.getString("sectionId") ?: "properties",
            title = doc.getString("title") ?: "",
            description = doc.getString("description") ?: "",
            price = doc.getDouble("price") ?: doc.getLong("price")?.toDouble() ?: 0.0,
            currency = doc.getString("currency") ?: "YER",
            type = doc.getString("type") ?: "rent",
            propertyType = doc.getString("propertyType") ?: "apartment",
            phone = doc.getString("phone") ?: "",
            cityId = doc.getString("cityId") ?: "",
            localNeighborhood = doc.getString("localNeighborhood") ?: "",
            rating = (doc.getDouble("rating") ?: doc.getLong("rating")?.toDouble() ?: 5.0).toFloat(),
            numReviews = (doc.getLong("numReviews") ?: 0L).toInt(),
            isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true,
            isPinned = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true,
            latitude = doc.getDouble("latitude") ?: doc.getString("latitude")?.toDoubleOrNull() ?: 15.3694,
            longitude = doc.getDouble("longitude") ?: doc.getString("longitude")?.toDoubleOrNull() ?: 44.1910,
            isDeleted = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true,
            isApproved = doc.getBoolean("isApproved") ?: doc.getBoolean("approved") ?: false,
            isVip = doc.getBoolean("isVip") == true || doc.getBoolean("vip") == true,
            isVerified = doc.getBoolean("isVerified") == true || doc.getBoolean("verified") == true,
            isRecommended = doc.getBoolean("isRecommended") == true || doc.getBoolean("recommended") == true,
            isBlocked = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true,
            updatedAt = doc.getLong("updatedAt") ?: 0L
        )
    } catch (ex: Exception) {
        com.example.utils.SafeLog.warnHandled("RealtimeCatalog", ex)
        null
    }
}
