package com.example.ui.screens.dashboard.viewmodels

import androidx.lifecycle.ViewModel
import com.example.ui.*
import androidx.lifecycle.viewModelScope
import com.example.data.repositories.IDashboardRepository
import com.example.data.repositories.IProductsRepository
import com.example.domain.entities.ProductItemEntity
import com.example.domain.entities.JobPostItem
import com.example.ui.screens.dashboard.DashboardEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.flow.catch
import javax.inject.Inject

@HiltViewModel
class JobPosterDashboardViewModel @Inject constructor(
    private val dashboardRepository: IDashboardRepository,
    private val productsRepository: IProductsRepository,
    private val jobRepository: com.example.data.repositories.JobRepository
) : ViewModel() {

    private var ownerId: String = ""
    private var ownerPhone: String = ""
    private var ownerCityId: String = ""
    private var ownerNeighborhood: String = ""

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val _jobs = MutableStateFlow<List<JobPostItem>>(emptySet<JobPostItem>().toList())
    val jobs: StateFlow<List<JobPostItem>> = _jobs.asStateFlow()

    private val _eventFlow = MutableSharedFlow<DashboardEvent>()
    val eventFlow: SharedFlow<DashboardEvent> = _eventFlow.asSharedFlow()

    private var jobsJob: kotlinx.coroutines.Job? = null

    fun initialize(id: String, phone: String = "", cityId: String = "", neighborhood: String = "") {
        if (ownerId == id && ownerPhone == phone) return
        ownerId = id
        ownerPhone = phone
        ownerCityId = cityId
        ownerNeighborhood = neighborhood
        loadDashboardData()
        jobsJob?.cancel()
        jobsJob = viewModelScope.launch {
            jobRepository.getJobs(ownerId, ownerPhone)
                .catch { /* silent */ }
                .collect {
                    _jobs.value = it
                }
        }
    }

    fun selectTab(tabIndex: Int) {
        _uiState.value = _uiState.value.copy(activeTab = tabIndex)
    }

    fun loadDashboardData() {
        if (ownerId.isBlank()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            supervisorScope {
                launch {
                    dashboardRepository.getDashboardStats(ownerId, "JOB")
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
            }
        }
    }

    fun postJob(title: String, company: String, salary: String, requirements: String) {
        if (title.isBlank()) return
        
        val jobId = java.util.UUID.randomUUID().toString()
        val existing = _jobs.value.find { it.title == title && it.companyName == company }
        if (existing != null) {
            viewModelScope.launch {
                _eventFlow.emit(DashboardEvent.ShowToast("الوظيفة موجودة مسبقاً ⚠️"))
            }
            return
        }

        val item = JobPostItem(
            id = jobId,
            title = title,
            companyName = company,
            salary = salary,
            requirements = requirements,
            applicantsCount = 0
        )
        viewModelScope.launch {
            jobRepository.postJob(ownerId, item, ownerPhone, ownerCityId, ownerNeighborhood).onSuccess {
                _eventFlow.emit(DashboardEvent.ShowToast("تم نشر الشاغر الوظيفي بنجاح 💼"))
            }.onFailure { e ->
                _eventFlow.emit(DashboardEvent.ShowToast(formatDashboardError(e, "حدث خطأ أثناء النشر", "تعذر نشر الوظيفة: يرجى إعادة تسجيل الدخول لتحديث الصلاحية")))
            }
        }
    }

    fun editJob(jobId: String, title: String, company: String, salary: String, requirements: String) {
        if (jobId.isBlank() || title.isBlank()) return
        val existing = _jobs.value.find { it.id == jobId } ?: JobPostItem(id = jobId)
        val updated = existing.copy(
            title = title.trim(),
            companyName = company.trim(),
            salary = salary.trim(),
            requirements = requirements.trim()
        )
        viewModelScope.launch {
            jobRepository.updateJob(updated).onSuccess {
                _jobs.value = _jobs.value.map { if (it.id == jobId) updated else it }
                _eventFlow.emit(DashboardEvent.ShowToast("تم تحديث بيانات الوظيفة بنجاح ✅"))
            }.onFailure { e ->
                _eventFlow.emit(DashboardEvent.ShowToast(formatDashboardError(e, "تعذر تحديث الوظيفة", "تعذر تحديث الوظيفة: يرجى إعادة تسجيل الدخول لتحديث الصلاحية")))
            }
        }
    }

    fun deleteJob(id: String) {
        viewModelScope.launch {
            jobRepository.deleteJob(id).onSuccess {
                _eventFlow.emit(DashboardEvent.ShowToast("تم حذف إعلان الوظيفة 🗑️"))
            }.onFailure { e ->
                _eventFlow.emit(DashboardEvent.ShowToast(formatDashboardError(e, "حدث خطأ أثناء الحذف", "تعذر حذف الوظيفة: يرجى إعادة تسجيل الدخول لتحديث الصلاحية")))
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
                role = "JOB",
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
                _eventFlow.emit(DashboardEvent.ShowToast("تم حفظ بيانات المعلن بنجاح ✅"))
            }.onFailure { e ->
                _eventFlow.emit(DashboardEvent.ShowToast(formatDashboardError(e, "فشل حفظ البيانات")))
            }
        }
    }

    fun changePassword(oldPass: String, newPass: String) {
        viewModelScope.launch {
            dashboardRepository.changeBusinessPassword(ownerId, "JOB", oldPass, newPass)
                .onSuccess { _eventFlow.emit(DashboardEvent.ShowToast("تم تغيير كلمة المرور بنجاح 🔑")) }
                .onFailure { e -> _eventFlow.emit(DashboardEvent.ShowToast(formatDashboardError(e, "فشل تغيير كلمة المرور"))) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        jobsJob?.cancel()
        jobsJob = null
    }
}
