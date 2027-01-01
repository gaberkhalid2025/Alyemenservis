package com.example.data.models

import androidx.annotation.Keep
import com.google.firebase.firestore.PropertyName

@Keep
data class RequestOfferEntity(
    val id: String = "",
    val requestId: String = "",
    val requestCode: String = "",
    val technicianId: String = "",
    val technicianName: String = "",
    val technicianPhone: String = "",
    val technicianAvatar: String = "",
    val technicianRating: Float = 5.0f,
    val price: Double = 0.0,
    val estimatedArrivalTime: String = "خلال 30 دقيقة",
    val estimatedDuration: String = "ساعتان",
    val notes: String = "",
    val status: String = "PENDING", // PENDING, ACCEPTED, REJECTED
    val technicianLatitude: Double? = null,
    val technicianLongitude: Double? = null,
    val distanceKm: Double? = null,
    @get:PropertyName("isAvailable") @PropertyName("isAvailable")
    val isAvailable: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val requestOwnerId: String = ""
)
