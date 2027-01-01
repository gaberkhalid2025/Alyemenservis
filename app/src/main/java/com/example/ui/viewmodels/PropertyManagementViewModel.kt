package com.example.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PropertyEntity
import com.example.ui.helpers.AppState
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

class PropertyManagementViewModel @Inject constructor(
    val appState: AppState,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ViewModel() {

    val crud = AdminCrudOperations(db)

    val _properties: MutableStateFlow<List<PropertyEntity>> get() = appState._properties
    val properties: StateFlow<List<PropertyEntity>> = _properties.asStateFlow()

    var onTriggerNotification: ((String) -> Unit)? = null

    private fun isStaff(): Boolean =
        com.example.utils.AdminSecurityManager.hasSupervisorPermission(appState._adminRole.value)

    private fun requireStaff(label: String): Boolean {
        if (!isStaff()) {
            onTriggerNotification?.invoke("⛔ غير مصرح: $label متاح للإدارة أو الإشراف فقط")
            return false
        }
        return true
    }

    private fun canManageOwnPropertyOrStaff(propertyId: String): Boolean {
        if (isStaff()) return true
        val fbUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
            ?: return false
        if (fbUser.isAnonymous) return false
        val existing = _properties.value.find { it.id == propertyId } ?: return false
        val uid = fbUser.uid
        val fbPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(fbUser.phoneNumber.orEmpty())
        val emailPhone = fbUser.email.orEmpty().substringBefore("@")
            .removePrefix("user_").removePrefix("usr_")
        val ownerPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(existing.phone)
        return (uid.isNotBlank() && (existing.ownerId == uid || existing.id == uid)) ||
            (fbPhone.isNotBlank() && fbPhone == ownerPhone) ||
            (emailPhone.isNotBlank() && (emailPhone == ownerPhone || emailPhone == existing.ownerId))
    }

    fun saveProperty(property: PropertyEntity) {
        val staff = isStaff()
        val existing = if (property.id.isNotBlank()) _properties.value.find { it.id == property.id } else null
        if (!staff && existing != null && !canManageOwnPropertyOrStaff(property.id)) {
            onTriggerNotification?.invoke("⛔ غير مصرح: لا يمكنك تعديل عقار لا تملكه")
            return
        }
        val safeProp = if (staff) {
            property
        } else {
            property.copy(
                isActive = existing?.isActive ?: false,
                isApproved = existing?.isApproved ?: false,
                isPinned = existing?.isPinned ?: false,
                isVip = existing?.isVip ?: false,
                isVerified = existing?.isVerified ?: false,
                isRecommended = existing?.isRecommended ?: false,
                isBlocked = existing?.isBlocked ?: false,
                paymentEnabled = existing?.paymentEnabled ?: false,
                pdfStatus = existing?.pdfStatus ?: "PENDING"
            )
        }
        viewModelScope.launch {
            val targetId = safeProp.id.ifBlank { db.collection("properties").document().id }
            val resolvedImages = safeProp.images.mapIndexed { idx, img ->
                com.example.utils.FirebaseStorageUploader.resolveBase64ToStorageUrl(
                    img,
                    com.example.utils.FirebaseStorageUploader.getPropertyPhotoPath(targetId, idx),
                    maxSizeBytes = 250 * 1024L
                )
            }
            val resolvedPdf = if (safeProp.pdfFileBase64.isNotBlank()) {
                com.example.utils.FirebaseStorageUploader.resolveBase64ToStorageUrl(
                    safeProp.pdfFileBase64,
                    "properties/$targetId/brochure.pdf"
                )
            } else ""
            val cleanProp = safeProp.copy(
                id = targetId,
                images = resolvedImages,
                pdfFileBase64 = resolvedPdf,
                updatedAt = System.currentTimeMillis()
            )
            if (!staff && existing != null) {
                val ownerUpdate = mapOf<String, Any?>(
                    "title" to cleanProp.title,
                    "description" to cleanProp.description,
                    "price" to cleanProp.price,
                    "currency" to cleanProp.currency,
                    "type" to cleanProp.type,
                    "propertyType" to cleanProp.propertyType,
                    "phone" to cleanProp.phone,
                    "cityId" to cleanProp.cityId,
                    "localNeighborhood" to cleanProp.localNeighborhood,
                    "latitude" to cleanProp.latitude,
                    "longitude" to cleanProp.longitude,
                    "images" to cleanProp.images,
                    "pdfFileUri" to cleanProp.pdfFileUri,
                    "pdfFileBase64" to cleanProp.pdfFileBase64,
                    "area" to cleanProp.area,
                    "rooms" to cleanProp.rooms,
                    "updatedAt" to cleanProp.updatedAt
                )
                crud.updateFields("properties", targetId, ownerUpdate,
                    onSuccess = {
                        _properties.value = _properties.value.filterNot { it.id == targetId } + cleanProp
                        onTriggerNotification?.invoke("✅ تم حفظ العقار بنجاح")
                    },
                    onError = { onTriggerNotification?.invoke("❌ فشل حفظ العقار: ${it.message}") }
                )
            } else {
                crud.saveEntity("properties", targetId, cleanProp,
                    onSuccess = {
                        _properties.value = _properties.value.filterNot { it.id == targetId } + cleanProp
                        onTriggerNotification?.invoke("✅ تم حفظ العقار بنجاح")
                    },
                    onError = { onTriggerNotification?.invoke("❌ فشل حفظ العقار: ${it.message}") }
                )
            }
        }
    }

    fun deleteProperty(propertyId: String) {
        if (!canManageOwnPropertyOrStaff(propertyId)) {
            onTriggerNotification?.invoke("⛔ غير مصرح: حذف العقار متاح لصاحب العقار أو الإدارة فقط")
            return
        }
        viewModelScope.launch {
            crud.deleteEntity("properties", propertyId, softDelete = true,
                onSuccess = { onTriggerNotification?.invoke("🗑️ تم نقل العقار للمهملات") },
                onError = { onTriggerNotification?.invoke("❌ فشل الحذف: ${it.message}") }
            )
        }
    }

    fun restoreProperty(propertyId: String) {
        if (!requireStaff("استعادة العقار")) return
        viewModelScope.launch {
            crud.updateFields("properties", propertyId, mapOf("isDeleted" to false, "deletedAt" to null),
                onSuccess = { onTriggerNotification?.invoke("♻️ تم استعادة العقار بنجاح") }
            )
        }
    }

    fun deletePropertyPermanently(propertyId: String) {
        if (!requireStaff("الحذف النهائي للعقار")) return
        viewModelScope.launch {
            crud.deleteEntity("properties", propertyId, softDelete = false,
                onSuccess = { onTriggerNotification?.invoke("🗑️ تم حذف العقار نهائياً") }
            )
        }
    }

    fun setPropertyActive(propertyId: String, isActive: Boolean) {
        if (!requireStaff("تفعيل أو إيقاف العقار")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isActive", isActive)
        }
    }

    fun setPropertyPinned(propertyId: String, isPinned: Boolean) {
        if (!requireStaff("تثبيت العقار")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isPinned", isPinned)
        }
    }

    fun setPropertyVip(propertyId: String, isVip: Boolean) {
        if (!requireStaff("تعديل VIP للعقار")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isVip", isVip)
        }
    }

    fun setPropertyVerified(propertyId: String, isVerified: Boolean) {
        if (!requireStaff("توثيق العقار")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isVerified", isVerified)
        }
    }

    fun setPropertyRecommended(propertyId: String, isRecommended: Boolean) {
        if (!requireStaff("ترشيح العقار")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isRecommended", isRecommended)
        }
    }

    fun setPropertyBlocked(propertyId: String, isBlocked: Boolean, reason: String = "") {
        if (!requireStaff("حظر العقار")) return
        viewModelScope.launch {
            crud.updateFields("properties", propertyId, mapOf("isBlocked" to isBlocked, "blockReason" to reason))
        }
    }

    fun setPropertyChatDisabled(propertyId: String, isDisabled: Boolean) {
        if (!requireStaff("إيقاف دردشة العقار")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isChatDisabled", isDisabled)
        }
    }

    fun setPropertyNotificationsDisabled(propertyId: String, isDisabled: Boolean) {
        if (!requireStaff("إيقاف إشعارات العقار")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isNotificationsDisabled", isDisabled)
        }
    }

    fun setPropertyPaymentEnabled(propertyId: String, isEnabled: Boolean) {
        if (!requireStaff("تعديل إعدادات الدفع للعقار")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isPaymentEnabled", isEnabled)
        }
    }

    fun approvePropertyPdf(propertyId: String, approve: Boolean) {
        if (!requireStaff("اعتماد ملف PDF للعقار")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("properties", propertyId, "isPdfApproved", approve)
        }
    }
}
