package com.example.data

import androidx.annotation.Keep
import com.google.firebase.firestore.PropertyName

@Keep
data class ProviderEntity(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val categoryId: String = "",
    val area: String = "",
    @get:PropertyName("isVip") @PropertyName("isVip") val isVip: Boolean = false,
    val subscriptionStatus: String = "PENDING", // e.g., "APPROVED"
    @get:PropertyName("isAvailable") @PropertyName("isAvailable") val isAvailable: Boolean = true,
    val cityId: String = "",
    val localNeighborhood: String = "",
    val rating: Float = 0.0f,
    val points: Int = 0,
    @get:PropertyName("isVerified") @PropertyName("isVerified") val isVerified: Boolean = true,
    @get:PropertyName("isRecommended") @PropertyName("isRecommended") val isRecommended: Boolean = true,
    val numReviews: Int = 0,
    val coverImage: String = "",
    val profileImage: String = "",
    val previewPrice: Double = 1500.0,
    val latitude: Double = 15.3694,
    val longitude: Double = 44.1910,
    val subscriptionExpiry: Long = System.currentTimeMillis() + (30L * 24 * 60 * 60 * 1000),
    // Legacy inline base64 photos retained for backward compatibility
    val workPhotosBase64: List<String> = emptyList(),
    val productAttachmentsJson: String = "",
    val specialOffersJson: String = "",
    val customCategoryName: String = "",
    val profession: String = "",
    val specialization: String = "",
    val chatRecipientId: String = "",
    @get:PropertyName("isBlocked") @PropertyName("isBlocked") override val isBlocked: Boolean = false,
    override val blockReason: String = "",
    @get:PropertyName("isChatDisabled") @PropertyName("isChatDisabled") val isChatDisabled: Boolean = false,
    @get:PropertyName("isNotificationsDisabled") @PropertyName("isNotificationsDisabled") val isNotificationsDisabled: Boolean = false,
    @get:PropertyName("isPaymentRequired") @PropertyName("isPaymentRequired") val isPaymentRequired: Boolean = false,
    val passwordHash: String = "",
    @get:PropertyName("isDeleted") @PropertyName("isDeleted") val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val providerType: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = 0L,
    @get:PropertyName("isApproved") @PropertyName("isApproved") val isApproved: Boolean = false
) : com.example.data.models.SupervisedEntity {
    @get:com.google.firebase.firestore.Exclude
    val password: String get() = passwordHash
    @get:com.google.firebase.firestore.Exclude
    val portfolioImages: List<String> get() = workPhotosBase64
    @get:com.google.firebase.firestore.Exclude
    val hasValidCoordinates: Boolean get() = latitude != 0.0 && longitude != 0.0
}

@Keep
data class PendingProviderEntity(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val categoryId: String = "",
    val area: String = "",
    val localNeighborhood: String = "",
    val status: String = "PENDING",
    val reason: String = "",
    // Legacy inline base64 ID photo retained for backward compatibility
    val idPhotoBase64: String = "",
    // Legacy inline base64 selfie retained for backward compatibility
    val selfiePhotoBase64: String = "",
    // Legacy inline base64 photos retained for backward compatibility
    val workPhotosBase64: List<String> = emptyList(),
    val productAttachmentsJson: String = "",
    val customCategoryName: String = "",
    val profession: String = "",
    val specialization: String = "",
    val chatRecipientId: String = "",
    val passwordHash: String = "",
    val providerType: String = "",
    val keywords: List<String> = emptyList(),
    val gpsCoords: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val experienceYears: String = "",
    val qualification: String = "",
    val description: String = "",
    val timestamp: Long = 0L
) {
    @get:com.google.firebase.firestore.Exclude
    val password: String get() = passwordHash
}
