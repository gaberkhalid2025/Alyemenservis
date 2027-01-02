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
import javax.inject.Inject

@HiltViewModel
class PropertyDashboardViewModel @Inject constructor(
    private val dashboardRepository: IDashboardRepository,
    private val productsRepository: IProductsRepository,
    private val ratingsRepository: IRatingsRepository
) : ViewModel() {

    private var ownerId: String = ""

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<DashboardEvent>()
    val eventFlow: SharedFlow<DashboardEvent> = _eventFlow.asSharedFlow()

    private var loadJob: Job? = null

    fun initialize(id: String) {
        val cleanId = id.trim()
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
            productsRepository.addProduct(prop).onSuccess {
                runCatching {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    val propRef = db.collection("properties").document()
                    val now = System.currentTimeMillis()
                    val propMap = mapOf<String, Any>(
                        "id" to propRef.id,
                        "ownerId" to ownerId,
                        "title" to title.trim(),
                        "description" to description.trim(),
                        "price" to priceYer,
                        "currency" to "YER",
                        "type" to "SALE",
                        "propertyType" to category.ifBlank { "REAL_ESTATE" },
                        "images" to if (imageUrl.isNotBlank()) listOf(imageUrl) else emptyList<String>(),
                        "isApproved" to false,
                        "isActive" to false,
                        "isDeleted" to false,
                        "updatedAt" to now,
                        "timestamp" to now
                    )
                    propRef.set(propMap)
                }
                _eventFlow.emit(DashboardEvent.ShowToast("تم إرسال العقار للمراجعة وسينشر في قسم العقارات بعد اعتماد الإدارة 🏠"))
            }.onFailure { e ->
                _eventFlow.emit(DashboardEvent.ShowToast(formatDashboardError(e, "فشل إدراج العقار", "تعذر إدراج العقار: يرجى إعادة تسجيل الدخول لتحديث الصلاحية")))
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
