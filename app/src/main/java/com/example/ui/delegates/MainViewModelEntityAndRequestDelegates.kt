package com.example.ui

import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.data.models.*
import com.example.utils.*
import kotlinx.coroutines.launch

fun MainViewModel.updateBusinessAccountStatus(accountId: String, isActive: Boolean) {
    val isStaff = AdminSecurityManager.isStaffRole(adminRole.value)
    val isOwnerSelf = accountId.isNotBlank() && accountId == currentUserId.value
    if (!isStaff && !isOwnerSelf) {
        triggerNotification("⛔ غير مصرح: لا يمكنك تعديل حالة هذا الحساب")
        return
    }
    viewModelScope.launch {
        try {
            adminViewModel.crud.updateFields("stores", accountId, mapOf("isActive" to isActive))
        } catch (e: Exception) {
            com.example.utils.SafeLog.error("MainViewModel", "Error: ", e)
        }
        try {
            adminViewModel.crud.updateFields("providers", accountId, mapOf("isAvailable" to isActive))
        } catch (e: Exception) {
            com.example.utils.SafeLog.error("MainViewModel", "Error: ", e)
        }
    }
}

fun MainViewModel.acceptRequestOffer(
    req: InstantRequestEntity,
    offer: RequestOfferEntity
) = instantRequestViewModel.acceptRequestOffer(req, offer)

fun MainViewModel.completeInstantRequest(requestId: String) = instantRequestViewModel.completeInstantRequest(requestId)

fun MainViewModel.createInstantRequest(
    userId: String,
    userName: String,
    userPhone: String,
    userCity: String,
    userNeighborhood: String,
    categoryId: String,
    categoryName: String,
    serviceTitle: String,
    description: String,
    images: List<String> = emptyList(),
    urgencyTime: String = "فوراً (خلال 30 دقيقة)",
    deliveryMethod: String = "",
    customPin: String = "",
    latitude: Double = 0.0,
    longitude: Double = 0.0,
    sectionType: String = "",
    onResult: (Boolean, String, String) -> Unit = { _, _, _ -> }
) {
    instantRequestViewModel.createInstantRequest(
        userId = userId,
        userName = userName,
        userPhone = userPhone,
        userCity = userCity,
        userNeighborhood = userNeighborhood,
        categoryId = categoryId,
        categoryName = categoryName,
        serviceTitle = serviceTitle,
        description = description,
        images = images,
        urgencyTime = urgencyTime,
        deliveryMethod = deliveryMethod,
        customPin = customPin,
        latitude = latitude,
        longitude = longitude,
        sectionType = sectionType,
        onResult = onResult
    )
}

fun MainViewModel.submitOfferForRequest(
    requestId: String,
    requestCode: String,
    technicianId: String,
    technicianName: String,
    technicianPhone: String,
    technicianAvatar: String,
    technicianRating: Float,
    price: Double,
    estimatedArrivalTime: String = "خلال 30 دقيقة",
    estimatedDuration: String = "ساعتان",
    notes: String = "",
    onResult: (Boolean, String) -> Unit = { _, _ -> }
) {
    instantRequestViewModel.submitOfferForRequest(
        requestId = requestId,
        requestCode = requestCode,
        technicianId = technicianId,
        technicianName = technicianName,
        technicianPhone = technicianPhone,
        technicianAvatar = technicianAvatar,
        technicianRating = technicianRating,
        price = price,
        estimatedArrivalTime = estimatedArrivalTime,
        estimatedDuration = estimatedDuration,
        notes = notes,
        onResult = onResult
    )
}

fun MainViewModel.cancelInstantRequest(
    requestId: String,
    userPin: String = "",
    onResult: (Boolean, String?) -> Unit = { _, _ -> }
) {
    instantRequestViewModel.cancelInstantRequest(
        requestId = requestId,
        userPin = userPin,
        onResult = onResult
    )
}

fun MainViewModel.setCurrentUserPhone(phone: String) {
    authViewModel.setCurrentUserPhone(phone)
}
