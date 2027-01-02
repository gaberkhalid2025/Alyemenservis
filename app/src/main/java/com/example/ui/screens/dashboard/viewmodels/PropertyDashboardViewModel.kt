package com.example.ui.screens.dashboard.viewmodels

import androidx.lifecycle.ViewModel
import com.example.ui.*
import androidx.lifecycle.viewModelScope
import com.example.data.repositories.IDashboardRepository
import com.example.data.repositories.IProductsRepository
import com.example.data.repositories.IRatingsRepository
import com.example.domain.entities.ProductItemEntity
import com.example.ui.screens.dashboard.DashboardEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@HiltViewModel
class PropertyDashboardViewModel @Inject constructor(
    private val dashboardRepository: IDashboardRepository,
    private val productsRepository: IProductsRepository,
    private val ratingsRepository: IRatingsRepository
) : ViewModel() {

    private var ownerId: String = ""
    private var officeArea: String = ""
    private var officeNeighborhood: String = ""
    private var officeLat: Double = 0.0
    private var officeLng: Double = 0.0

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<DashboardEvent>()
    val eventFlow: SharedFlow<DashboardEvent> = _eventFlow.asSharedFlow()

    private var loadJob: Job? = null

    fun initialize(
        id: String,
        area: String = "",
        neighborhood: String = "",
        latitude: Double = 0.0,
        longitude: Double = 0.0
    ) {
        val cleanId = id.trim()
        if (area.isNotBlank()) officeArea = area.trim()
        if (neighborhood.isNotBlank()) officeNeighborhood = neighborhood.trim()
        if (latitude != 0.0) officeLat = latitude
        if (longitude != 0.0) officeLng = longitude
        if (cleanId.isBlank() || ownerId == cleanId) return
        ownerId = cleanId
        loadDashboardData()
    }

    fun selectTab(tabIndex: Int) {
        _uiState.value = _uiState.value.copy(activeTab = tabIndex)
    }

    fun loadDashboardData() {
        if (ownerId.isBlank()) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            supervisorScope {
                launch {
                    dashboardRepository.getDashboardStats(ownerId, "PROPERTY")
                        .catch { e -> 
                            _eventFlow.emit(DashboardEvent.ShowToast(e.message ?: "خطأ في الإحصائيات")) 
                            _uiState.value = _uiState.value.copy(isLoading = false)
                        }
                        .collect { stats ->
                            _uiState.value = _uiState.value.copy(stats = stats, isLoading = false)
                        }
                }
                launch {
                    productsRepository.getOwnerProducts(ownerId)
                        .catch { e -> _eventFlow.emit(DashboardEvent.ShowToast(e.message ?: "خطأ في المنتجات")) }
                        .collect { prods ->
                            _uiState.value = _uiState.value.copy(products = prods)
                        }
                }
                launch {
                    ratingsRepository.getTargetRatings(ownerId)
                        .catch { e -> _eventFlow.emit(DashboardEvent.ShowToast(e.message ?: "خطأ في التقييمات")) }
                        .collect { revs ->
                            _uiState.value = _uiState.value.copy(reviews = revs)
                        }
                }
            }
        }
    }

    fun addProperty(
        title: String,
        priceYer: Double,
        description: String = "",
        imageUrl: String = "",
        category: String = "PROPERTY",
        isAvailable: Boolean = true,
        isOffer: Boolean = false,
        discountPercent: Int = 0,
        oldPriceYer: Double = 0.0,
        unit: String = ""
    ) {
        viewModelScope.launch {
            if (title.isBlank()) {
                _eventFlow.emit(DashboardEvent.ShowToast("يرجى إدخال عنوان العقار"))
                return@launch
            }
            val prop = ProductItemEntity(
                ownerId = ownerId,
                title = title,
                priceYer = priceYer,
                description = description,
                imageUrl = imageUrl,
                category = category.ifBlank { "PROPERTY" },
                isAvailable = isAvailable,
                isOffer = isOffer || discountPercent > 0,
                discountPercent = discountPercent.coerceIn(0, 99),
                oldPriceYer = oldPriceYer.coerceAtLeast(0.0),
                unit = unit
            )
            val addProductRes = productsRepository.addProduct(prop)
            if (addProductRes.isFailure) {
                val e = addProductRes.exceptionOrNull() ?: IllegalStateException("خطأ غير معروف")
                _eventFlow.emit(DashboardEvent.ShowToast(formatDashboardError(e, "فشل إدراج العقار", "تعذر إدراج العقار: يرجى إعادة تسجيل الدخول لتحديث الصلاحية")))
                return@launch
            }

            val approvalResult = runCatching {
                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                val fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                val authUid = fbUser?.uid?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("يرجى تسجيل الدخول لإرسال طلب نشر العقار")
                val emailPhone = fbUser.email
                    ?.substringBefore("@")
                    ?.removePrefix("user_")
                    ?.removePrefix("usr_")
                    ?.takeIf { it.any(Char::isDigit) }
                    ?.let { com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(it).filter(Char::isDigit) }
                    .orEmpty()
                val cleanOfficePhone = emailPhone.ifBlank { ownerId.trim() }
                var resolvedArea = officeArea
                var resolvedNeighborhood = officeNeighborhood
                var resolvedLat = officeLat
                var resolvedLng = officeLng
                if (resolvedArea.isBlank() || resolvedLat == 0.0 || resolvedLng == 0.0) {
                    val officeSnap = runCatching {
                        db.collection("properties").document(ownerId.trim()).get().await()
                    }.getOrNull()
                    if (officeSnap != null && officeSnap.exists()) {
                        resolvedArea = resolvedArea.ifBlank { officeSnap.getString("cityId").orEmpty().ifBlank { "ye_sanaa" } }
                        resolvedNeighborhood = resolvedNeighborhood.ifBlank { officeSnap.getString("localNeighborhood").orEmpty() }
                        if (resolvedLat == 0.0) resolvedLat = officeSnap.getDouble("latitude") ?: 0.0
                        if (resolvedLng == 0.0) resolvedLng = officeSnap.getDouble("longitude") ?: 0.0
                    }
                }
                val finalArea = resolvedArea.ifBlank { "ye_sanaa" }
                val now = System.currentTimeMillis()
                val safeOwnerToken = cleanOfficePhone.replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { authUid }
                val reqId = "prop_add_${safeOwnerToken}_$now"
                val safeTitle = title.trim().take(160)
                val safeDesc = description.trim()
                val safeCategory = category.ifBlank { "PROPERTY" }

                val joinPayload = hashMapOf<String, Any>(
                    "id" to reqId,
                    "uid" to authUid,
                    "userId" to authUid,
                    "ownerId" to authUid,
                    "phone" to cleanOfficePhone,
                    "name" to safeTitle,
                    "type" to "PROPERTY",
                    "profession" to "PROPERTY",
                    "categoryId" to safeCategory,
                    "description" to safeDesc,
                    "area" to finalArea,
                    "localNeighborhood" to resolvedNeighborhood,
                    "latitude" to resolvedLat,
                    "longitude" to resolvedLng,
                    "chatRecipientId" to priceYer.toString(),
                    "selfiePhotoBase64" to imageUrl.trim(),
                    "status" to "PENDING",
                    "approvalStatus" to "PENDING",
                    "timestamp" to now,
                    "createdAt" to now,
                    "updatedAt" to now
                )
                val pendingPayload = hashMapOf<String, Any>(
                    "id" to reqId,
                    "ownerId" to authUid,
                    "uid" to authUid,
                    "phone" to cleanOfficePhone,
                    "name" to safeTitle,
                    "type" to "PROPERTY",
                    "profession" to "PROPERTY",
                    "categoryId" to safeCategory,
                    "description" to safeDesc,
                    "area" to finalArea,
                    "localNeighborhood" to resolvedNeighborhood,
                    "latitude" to resolvedLat,
                    "longitude" to resolvedLng,
                    "chatRecipientId" to priceYer.toString(),
                    "selfiePhotoBase64" to imageUrl.trim(),
                    "status" to "PENDING",
                    "timestamp" to now,
                    "createdAt" to now,
                    "updatedAt" to now
                )

                val batch = db.batch()
                batch.set(db.collection("join_requests").document(reqId), joinPayload)
                batch.set(db.collection("pending_providers").document(reqId), pendingPayload)
                kotlinx.coroutines.withTimeoutOrNull(12_000L) {
                    batch.commit().await()
                    true
                } ?: throw IllegalStateException("انتهت مهلة إرسال طلب اعتماد العقار")
            }

            approvalResult.onSuccess {
                _eventFlow.emit(DashboardEvent.ShowToast("تم إرسال العقار للمراجعة وسينشر في قسم العقارات بعد اعتماد الإدارة 🏠"))
            }.onFailure { e ->
                _eventFlow.emit(DashboardEvent.ShowToast(formatDashboardError(e, "فشل إرسال العقار للمراجعة", "تعذر إرسال طلب العقار: يرجى إعادة تسجيل الدخول لتحديث الصلاحية")))
            }
        }
    }

    fun deleteProperty(id: String) {
        viewModelScope.launch {
            productsRepository.deleteProduct(id).onSuccess {
                _eventFlow.emit(DashboardEvent.ShowToast("تم حذف العقار 🗑️"))
            }.onFailure { e ->
                _eventFlow.emit(DashboardEvent.ShowToast(formatDashboardError(e, "فشل حذف العقار", "تعذر حذف العقار: يرجى إعادة تسجيل الدخول لتحديث الصلاحية")))
            }
        }
    }

    fun updateProperty(product: ProductItemEntity) {
        viewModelScope.launch {
            productsRepository.updateProduct(product).onSuccess {
                _eventFlow.emit(DashboardEvent.ShowToast("تم تحديث بيانات العقار بنجاح ✅"))
            }.onFailure { e ->
                _eventFlow.emit(DashboardEvent.ShowToast(formatDashboardError(e, "فشل تحديث بيانات العقار", "تعذر تحديث العقار: يرجى إعادة تسجيل الدخول لتحديث الصلاحية")))
            }
        }
    }

    fun replyToReview(reviewId: String, replyText: String) {
        viewModelScope.launch {
            ratingsRepository.replyToRating(reviewId, replyText).onSuccess {
                _eventFlow.emit(DashboardEvent.ShowToast("تم الرد على تقييم المكتب بنجاح ✅"))
            }.onFailure { e ->
                _eventFlow.emit(DashboardEvent.ShowToast(formatDashboardError(e, "تعذر حفظ الرد", "تعذر إرسال الرد: يرجى إعادة تسجيل الدخول لتحديث الصلاحية")))
            }
        }
    }

    fun updateProfile(
        name: String,
        cityArea: String,
        description: String,
        workingHours: String,
        isAvailable: Boolean,
        photoUrl: String? = null,
        coverUrl: String? = null,
        phone: String? = null,
        latitude: Double? = null,
        longitude: Double? = null
    ) {
        viewModelScope.launch {
            dashboardRepository.updateBusinessProfile(
                ownerId = ownerId,
                role = "PROPERTY",
                name = name,
                cityArea = cityArea,
                description = description,
                workingHours = workingHours,
                isAvailable = isAvailable,
                photoUrl = photoUrl,
                coverUrl = coverUrl,
                phone = phone,
                latitude = latitude,
                longitude = longitude
            ).onSuccess {
                _eventFlow.emit(DashboardEvent.ShowToast("تم تحديث بيانات المكتب العقاري ✅"))
            }.onFailure { e ->
                _eventFlow.emit(DashboardEvent.ShowToast(formatDashboardError(e, "فشل تحديث البيانات")))
            }
        }
    }

    fun changePassword(oldPass: String, newPass: String) {
        viewModelScope.launch {
            dashboardRepository.changeBusinessPassword(ownerId, "PROPERTY", oldPass, newPass)
                .onSuccess { _eventFlow.emit(DashboardEvent.ShowToast("تم تغيير كلمة المرور بنجاح 🔑")) }
                .onFailure { e -> _eventFlow.emit(DashboardEvent.ShowToast(formatDashboardError(e, "فشل تغيير كلمة المرور"))) }
        }
    }

    fun dispose() {
        onCleared()
    }

    override fun onCleared() {
        super.onCleared()
        loadJob?.cancel()
        loadJob = null
    }
}
