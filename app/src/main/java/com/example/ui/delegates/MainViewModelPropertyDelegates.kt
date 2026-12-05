package com.example.ui

import androidx.lifecycle.viewModelScope
import com.example.data.PropertyEntity
import kotlinx.coroutines.launch

fun MainViewModel.updatePropertyEntity(property: PropertyEntity) {
    viewModelScope.launch {
        adminViewModel.crud.saveEntity(
            collection = "properties",
            id = property.id,
            data = property,
            onSuccess = {
                _properties.value = _properties.value.map { if (it.id == property.id) property else it }
                if (selectedProperty?.id == property.id) selectedProperty = property
                applyFilters()
                triggerNotification("✅ تم تحديث بيانات العقار بنجاح")
            },
            onError = { e ->
                triggerNotification("❌ تعذر تحديث بيانات العقار: ${e.localizedMessage ?: "خطأ في الاتصال"}")
            }
        )
    }
}

fun MainViewModel.updateJobEntity(job: com.example.data.JobEntity) {
    viewModelScope.launch {
        adminViewModel.crud.saveEntity(
            collection = "jobs",
            id = job.id,
            data = job,
            onSuccess = {
                _jobs.value = _jobs.value.map { if (it.id == job.id) job else it }
                if (selectedJob?.id == job.id) selectedJob = job
                triggerNotification("✅ تم تحديث بيانات الوظيفة بنجاح")
            },
            onError = { e ->
                triggerNotification("❌ تعذر تحديث بيانات الوظيفة: ${e.localizedMessage ?: "خطأ في الاتصال"}")
            }
        )
    }
}

fun MainViewModel.setPropertyBlocked(propertyId: String, isBlocked: Boolean, reason: String = "") =
    adminViewModel.setPropertyBlocked(propertyId, isBlocked, reason)

fun MainViewModel.toggleBlockProperty(propertyId: String) {
    val prop = _properties.value.find { it.id == propertyId }
    if (prop != null) {
        adminViewModel.setPropertyBlocked(propertyId, !prop.isBlocked)
    } else if (propertyId.isNotBlank()) {
        db.collection("properties").document(propertyId).get().addOnSuccessListener { doc ->
            if (doc != null && doc.exists()) {
                val currentlyBlocked = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true
                adminViewModel.setPropertyBlocked(propertyId, !currentlyBlocked)
            }
        }
    }
}
