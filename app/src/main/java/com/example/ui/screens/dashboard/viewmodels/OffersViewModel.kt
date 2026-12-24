package com.example.ui.screens.dashboard.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SpecialOfferEntity
import com.example.data.repositories.OffersRepository
import com.example.ui.screens.dashboard.DashboardEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OffersViewModel @Inject constructor(
    private val repository: OffersRepository
) : ViewModel() {

    private val _offers = MutableStateFlow<List<SpecialOfferEntity>>(emptyList())
    val offers: StateFlow<List<SpecialOfferEntity>> = _offers.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _eventFlow = MutableSharedFlow<DashboardEvent>()
    val eventFlow: SharedFlow<DashboardEvent> = _eventFlow.asSharedFlow()

    @Volatile
    private var activeEntityId: String = ""

    init {
        loadOffers()
    }

    fun loadOffers() {
        activeEntityId = ""
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            repository.getOffers().onSuccess {
                _offers.value = it
            }.onFailure {
                _error.value = it.message
            }
            _isLoading.value = false
        }
    }

    fun loadOffersForEntity(entityId: String) {
        if (entityId.isBlank()) {
            loadOffers()
            return
        }
        activeEntityId = entityId
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            repository.getOffersForEntity(entityId).onSuccess {
                _offers.value = it
            }.onFailure {
                _error.value = it.message
            }
            _isLoading.value = false
        }
    }

    private fun reloadCurrentScope() {
        val currentId = activeEntityId
        if (currentId.isNotBlank()) {
            loadOffersForEntity(currentId)
        } else {
            loadOffers()
        }
    }

    fun addOffer(offer: SpecialOfferEntity) {
        viewModelScope.launch {
            repository.addOffer(offer)
                .onSuccess {
                    reloadCurrentScope()
                    _eventFlow.emit(DashboardEvent.ShowToast("تمت إضافة العرض بنجاح ✅"))
                }
                .onFailure { e ->
                    val msg = formatDashboardError(e, "فشل إضافة العرض", "تعذر إضافة العرض: يرجى إعادة تسجيل الدخول لتحديث الصلاحية")
                    _eventFlow.emit(DashboardEvent.ShowToast(msg))
                    _error.value = msg
                }
        }
    }

    fun updateOffer(offer: SpecialOfferEntity) {
        viewModelScope.launch {
            repository.updateOffer(offer)
                .onSuccess {
                    reloadCurrentScope()
                    _eventFlow.emit(DashboardEvent.ShowToast("تم تحديث العرض بنجاح ✅"))
                }
                .onFailure { e ->
                    val msg = formatDashboardError(e, "فشل تحديث العرض", "تعذر تحديث العرض: يرجى إعادة تسجيل الدخول لتحديث الصلاحية")
                    _eventFlow.emit(DashboardEvent.ShowToast(msg))
                    _error.value = msg
                }
        }
    }

    fun deleteOffer(offerId: String) {
        viewModelScope.launch {
            repository.deleteOffer(offerId)
                .onSuccess {
                    reloadCurrentScope()
                    _eventFlow.emit(DashboardEvent.ShowToast("تم حذف العرض بنجاح 🗑️"))
                }
                .onFailure { e ->
                    val msg = formatDashboardError(e, "فشل حذف العرض", "تعذر حذف العرض: يرجى إعادة تسجيل الدخول لتحديث الصلاحية")
                    _eventFlow.emit(DashboardEvent.ShowToast(msg))
                    _error.value = msg
                }
        }
    }
}
