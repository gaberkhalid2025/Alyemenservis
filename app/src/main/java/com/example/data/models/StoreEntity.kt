package com.example.data

import androidx.annotation.Keep
import com.google.firebase.firestore.PropertyName

@Keep
data class StoreEntity(
    val id: String = "",
    val sectionId: String = "stores",
    val name: String = "",
    val description: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val phone: String = "",
    val categoryId: String = "",
    val cityId: String = "",
    val localNeighborhood: String = "",
    val coverImage: String = "",
    val logoImage: String = "",
    val rating: Float = 0.0f,
    val numReviews: Int = 0,
    @get:PropertyName("isActive") @PropertyName("isActive") val isActive: Boolean = true,
    @get:PropertyName("isPinned") @PropertyName("isPinned") val isPinned: Boolean = false,
    val displayOrder: Int = 0,
    val maxImages: Int = 5,
    val workingHours: String = "9:00 AM - 10:00 PM",
    val latitude: Double = 15.3694,
    val longitude: Double = 44.1910,
    @get:PropertyName("isDeleted") @PropertyName("isDeleted") val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val paymentEnabled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val passwordHash: String = "", // Secure salted PBKDF2 hash of the password
    val pdfFileUri: String = "",
    // Legacy inline base64 PDF retained for backward compatibility
    val pdfFileBase64: String = "",
    val pdfStatus: String = "",
    val images: List<String> = emptyList(),
    @get:PropertyName("isApproved") @PropertyName("isApproved") val isApproved: Boolean = false,
    @get:PropertyName("isVip") @PropertyName("isVip") val isVip: Boolean = false,
    @get:PropertyName("isVerified") @PropertyName("isVerified") val isVerified: Boolean = false,
    @get:PropertyName("isRecommended") @PropertyName("isRecommended") val isRecommended: Boolean = false,
    @get:PropertyName("isChatDisabled") @PropertyName("isChatDisabled") val isChatDisabled: Boolean = false,
    @get:PropertyName("isNotificationsDisabled") @PropertyName("isNotificationsDisabled") val isNotificationsDisabled: Boolean = false,
    val productAttachmentsJson: String = "",
    val specialOffersJson: String = "",
    @get:PropertyName("isBlocked") @PropertyName("isBlocked") override val isBlocked: Boolean = false,
    override val blockReason: String = "",
    val backgroundColorHex: String = "",
    val commercialRegisterNo: String = "",
    val medicalLicenseNo: String = "",
    val providerType: String = "",
    val keywords: List<String> = emptyList(),
    val updatedAt: Long = 0L,
    @get:PropertyName("isOpen") @PropertyName("isOpen") val isOpen: Boolean = true
) : com.example.data.models.SupervisedEntity {
    @get:com.google.firebase.firestore.Exclude
    val password: String get() = passwordHash
}
