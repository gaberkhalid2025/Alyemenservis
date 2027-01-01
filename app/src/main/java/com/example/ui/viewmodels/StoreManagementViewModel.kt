package com.example.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.StoreEntity
import com.example.data.ProductEntity
import com.example.ui.helpers.AppState
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

class StoreManagementViewModel @Inject constructor(
    val appState: AppState,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ViewModel() {

    val crud = AdminCrudOperations(db)

    val _stores: MutableStateFlow<List<StoreEntity>> get() = appState._stores
    val stores: StateFlow<List<StoreEntity>> = _stores.asStateFlow()

    val _products: MutableStateFlow<List<ProductEntity>> get() = appState._products
    val products: StateFlow<List<ProductEntity>> = _products.asStateFlow()

    var onTriggerNotification: ((String) -> Unit)? = null
    private var productListener: ListenerRegistration? = null

    private fun isStaff(): Boolean =
        com.example.utils.AdminSecurityManager.hasSupervisorPermission(appState._adminRole.value)

    private fun requireStaff(label: String): Boolean {
        if (!isStaff()) {
            onTriggerNotification?.invoke("⛔ غير مصرح: $label متاح للإدارة أو الإشراف فقط")
            return false
        }
        return true
    }

    private fun canManageOwnStoreOrStaff(storeId: String): Boolean {
        if (isStaff()) return true
        val fbUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
            ?: return false
        if (fbUser.isAnonymous) return false
        val existing = _stores.value.find { it.id == storeId } ?: return false
        val uid = fbUser.uid
        val fbPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(fbUser.phoneNumber.orEmpty())
        val emailPhone = fbUser.email.orEmpty().substringBefore("@")
            .removePrefix("user_").removePrefix("usr_")
        val ownerPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(existing.phone)
        return (uid.isNotBlank() && (existing.ownerId == uid || existing.id == uid)) ||
            (fbPhone.isNotBlank() && fbPhone == ownerPhone) ||
            (emailPhone.isNotBlank() && (emailPhone == ownerPhone || emailPhone == existing.ownerId))
    }

    fun saveStore(store: StoreEntity) {
        val staff = isStaff()
        val existing = if (store.id.isNotBlank()) _stores.value.find { it.id == store.id } else null
        if (!staff && existing != null && !canManageOwnStoreOrStaff(store.id)) {
            onTriggerNotification?.invoke("⛔ غير مصرح: لا يمكنك تعديل متجر لا تملكه")
            return
        }
        val safeStore = if (staff) {
            store
        } else {
            store.copy(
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
            val targetId = safeStore.id.ifBlank { db.collection("stores").document().id }
            val resolvedLogo = com.example.utils.FirebaseStorageUploader.resolveBase64ToStorageUrl(
                safeStore.logoImage,
                com.example.utils.FirebaseStorageUploader.getStoreLogoPath(targetId),
                maxSizeBytes = 150 * 1024L
            )
            val resolvedCover = com.example.utils.FirebaseStorageUploader.resolveBase64ToStorageUrl(
                safeStore.coverImage,
                com.example.utils.FirebaseStorageUploader.getStoreCoverPath(targetId),
                maxSizeBytes = 250 * 1024L
            )
            val resolvedImages = safeStore.images.mapIndexed { idx, img ->
                com.example.utils.FirebaseStorageUploader.resolveBase64ToStorageUrl(
                    img,
                    com.example.utils.FirebaseStorageUploader.getStorePhotoPath(targetId, idx),
                    maxSizeBytes = 250 * 1024L
                )
            }
            val resolvedPdf = if (safeStore.pdfFileBase64.isNotBlank()) {
                com.example.utils.FirebaseStorageUploader.resolveBase64ToStorageUrl(
                    safeStore.pdfFileBase64,
                    "stores/$targetId/catalog.pdf"
                )
            } else ""
            val cleanStore = safeStore.copy(
                id = targetId,
                logoImage = resolvedLogo,
                coverImage = resolvedCover,
                images = resolvedImages,
                pdfFileBase64 = resolvedPdf,
                updatedAt = System.currentTimeMillis()
            )
            if (!staff && existing != null) {
                val ownerUpdate = mapOf<String, Any?>(
                    "name" to cleanStore.name,
                    "description" to cleanStore.description,
                    "phone" to cleanStore.phone,
                    "categoryId" to cleanStore.categoryId,
                    "cityId" to cleanStore.cityId,
                    "localNeighborhood" to cleanStore.localNeighborhood,
                    "workingHours" to cleanStore.workingHours,
                    "latitude" to cleanStore.latitude,
                    "longitude" to cleanStore.longitude,
                    "logoImage" to cleanStore.logoImage,
                    "coverImage" to cleanStore.coverImage,
                    "images" to cleanStore.images,
                    "pdfFileUri" to cleanStore.pdfFileUri,
                    "pdfFileBase64" to cleanStore.pdfFileBase64,
                    "productAttachmentsJson" to cleanStore.productAttachmentsJson,
                    "specialOffersJson" to cleanStore.specialOffersJson,
                    "isOpen" to cleanStore.isOpen,
                    "updatedAt" to cleanStore.updatedAt
                )
                crud.updateFields("stores", targetId, ownerUpdate,
                    onSuccess = {
                        _stores.value = _stores.value.filterNot { it.id == targetId } + cleanStore
                        onTriggerNotification?.invoke("✅ تم حفظ المتجر بنجاح")
                    },
                    onError = { onTriggerNotification?.invoke("❌ فشل حفظ المتجر: ${it.message}") }
                )
            } else {
                crud.saveEntity("stores", targetId, cleanStore,
                    onSuccess = {
                        _stores.value = _stores.value.filterNot { it.id == targetId } + cleanStore
                        onTriggerNotification?.invoke("✅ تم حفظ المتجر بنجاح")
                    },
                    onError = { onTriggerNotification?.invoke("❌ فشل حفظ المتجر: ${it.message}") }
                )
            }
        }
    }

    fun deleteStore(storeId: String) {
        if (!canManageOwnStoreOrStaff(storeId)) {
            onTriggerNotification?.invoke("⛔ غير مصرح: حذف المتجر متاح لصاحب المتجر أو الإدارة فقط")
            return
        }
        viewModelScope.launch {
            crud.deleteEntity("stores", storeId, softDelete = true,
                onSuccess = { onTriggerNotification?.invoke("🗑️ تم نقل المتجر للمهملات") },
                onError = { onTriggerNotification?.invoke("❌ فشل الحذف: ${it.message}") }
            )
        }
    }

    fun restoreStore(storeId: String) {
        if (!requireStaff("استعادة المتجر")) return
        viewModelScope.launch {
            crud.updateFields("stores", storeId, mapOf("isDeleted" to false, "deletedAt" to null),
                onSuccess = { onTriggerNotification?.invoke("♻️ تم استعادة المتجر بنجاح") }
            )
        }
    }

    fun deleteStorePermanently(storeId: String) {
        if (!requireStaff("الحذف النهائي للمتجر")) return
        viewModelScope.launch {
            crud.deleteEntity("stores", storeId, softDelete = false,
                onSuccess = { onTriggerNotification?.invoke("🗑️ تم حذف المتجر نهائياً") }
            )
        }
    }

    fun setStoreActive(storeId: String, isActive: Boolean) {
        if (!requireStaff("تفعيل أو إيقاف المتجر")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isActive", isActive)
        }
    }

    fun setStorePinned(storeId: String, isPinned: Boolean) {
        if (!requireStaff("تثبيت المتجر")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isPinned", isPinned)
        }
    }

    fun setStoreVip(storeId: String, isVip: Boolean) {
        if (!requireStaff("تعديل VIP للمتجر")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isVip", isVip)
        }
    }

    fun setStoreVerified(storeId: String, isVerified: Boolean) {
        if (!requireStaff("توثيق المتجر")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isVerified", isVerified)
        }
    }

    fun setStoreRecommended(storeId: String, isRecommended: Boolean) {
        if (!requireStaff("ترشيح المتجر")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isRecommended", isRecommended)
        }
    }

    fun setStoreBlocked(storeId: String, isBlocked: Boolean, reason: String = "") {
        if (!requireStaff("حظر المتجر")) return
        viewModelScope.launch {
            crud.updateFields("stores", storeId, mapOf("isBlocked" to isBlocked, "blockReason" to reason))
        }
    }

    fun setStoreChatDisabled(storeId: String, isDisabled: Boolean) {
        if (!requireStaff("إيقاف دردشة المتجر")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isChatDisabled", isDisabled)
        }
    }

    fun setStoreNotificationsDisabled(storeId: String, isDisabled: Boolean) {
        if (!requireStaff("إيقاف إشعارات المتجر")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isNotificationsDisabled", isDisabled)
        }
    }

    fun setStorePaymentEnabled(storeId: String, isEnabled: Boolean) {
        if (!requireStaff("تعديل إعدادات الدفع للمتجر")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isPaymentEnabled", isEnabled)
        }
    }

    fun approveStorePdf(storeId: String, approve: Boolean) {
        if (!requireStaff("اعتماد ملف PDF للمتجر")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("stores", storeId, "isPdfApproved", approve)
        }
    }

    fun listenToProductsForStore(storeId: String, onResult: (List<ProductEntity>) -> Unit) {
        productListener?.remove()
        productListener = db.collection("products")
            .whereEqualTo("storeId", storeId)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    com.example.utils.SafeLog.warn("StoreManagementVM", "Products listener error for $storeId: ${error.message}")
                    return@addSnapshotListener
                }
                if (snap != null) {
                    val list = snap.toObjects(ProductEntity::class.java)
                    onResult(list)
                }
            }
    }

    override fun onCleared() {
        super.onCleared()
        productListener?.remove()
    }
}
