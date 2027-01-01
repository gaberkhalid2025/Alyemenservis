package com.example.ui

import androidx.lifecycle.viewModelScope
import com.example.data.PropertyEntity
import kotlinx.coroutines.launch

fun MainViewModel.updatePropertyEntity(property: PropertyEntity) {
    val isStaff = com.example.utils.AdminSecurityManager.hasSupervisorPermission(adminRole.value)
    val now = System.currentTimeMillis()
    val updatedProp = property.copy(updatedAt = now)
    val onSaved: () -> Unit = {
        _properties.value = _properties.value.map { if (it.id == updatedProp.id) updatedProp else it }
        if (selectedProperty?.id == updatedProp.id) selectedProperty = updatedProp
        applyFilters()
        triggerNotification("✅ تم تحديث بيانات العقار بنجاح")
    }
    viewModelScope.launch {
        if (isStaff) {
            adminViewModel.crud.saveEntity(
                collection = "properties",
                id = updatedProp.id,
                data = updatedProp,
                onSuccess = onSaved,
                onError = { e ->
                    triggerNotification("❌ تعذر تحديث بيانات العقار: ${e.localizedMessage ?: "خطأ في الاتصال"}")
                }
            )
        } else {
            val ownerUpdate = mapOf<String, Any?>(
                "title" to updatedProp.title,
                "description" to updatedProp.description,
                "price" to updatedProp.price,
                "currency" to updatedProp.currency,
                "type" to updatedProp.type,
                "propertyType" to updatedProp.propertyType,
                "phone" to updatedProp.phone,
                "cityId" to updatedProp.cityId,
                "localNeighborhood" to updatedProp.localNeighborhood,
                "latitude" to updatedProp.latitude,
                "longitude" to updatedProp.longitude,
                "images" to updatedProp.images,
                "area" to updatedProp.area,
                "rooms" to updatedProp.rooms,
                "productAttachmentsJson" to updatedProp.productAttachmentsJson,
                "updatedAt" to now
            )
            adminViewModel.crud.updateFields(
                collection = "properties",
                id = updatedProp.id,
                fields = ownerUpdate,
                onSuccess = onSaved,
                onError = { e ->
                    triggerNotification("❌ تعذر تحديث بيانات العقار: ${e.localizedMessage ?: "خطأ في الاتصال"}")
                }
            )
        }
    }
}

fun MainViewModel.updateJobEntity(job: com.example.data.JobEntity) {
    val isStaff = com.example.utils.AdminSecurityManager.hasSupervisorPermission(adminRole.value)
    val now = System.currentTimeMillis()
    val updatedJob = job.copy(updatedAt = now)
    val onSaved: () -> Unit = {
        _jobs.value = _jobs.value.map { if (it.id == updatedJob.id) updatedJob else it }
        if (selectedJob?.id == updatedJob.id) selectedJob = updatedJob
        triggerNotification("✅ تم تحديث بيانات الوظيفة بنجاح")
    }
    viewModelScope.launch {
        if (isStaff) {
            adminViewModel.crud.saveEntity(
                collection = "jobs",
                id = updatedJob.id,
                data = updatedJob,
                onSuccess = onSaved,
                onError = { e ->
                    triggerNotification("❌ تعذر تحديث بيانات الوظيفة: ${e.localizedMessage ?: "خطأ في الاتصال"}")
                }
            )
        } else {
            val ownerUpdate = mapOf<String, Any?>(
                "title" to updatedJob.title,
                "companyName" to updatedJob.companyName,
                "managerName" to updatedJob.managerName,
                "phone" to updatedJob.phone,
                "cityId" to updatedJob.cityId,
                "address" to updatedJob.address,
                "jobType" to updatedJob.jobType,
                "salary" to updatedJob.salary,
                "description" to updatedJob.description,
                "requirements" to updatedJob.requirements,
                "updatedAt" to now
            )
            adminViewModel.crud.updateFields(
                collection = "jobs",
                id = updatedJob.id,
                fields = ownerUpdate,
                onSuccess = onSaved,
                onError = { e ->
                    triggerNotification("❌ تعذر تحديث بيانات الوظيفة: ${e.localizedMessage ?: "خطأ في الاتصال"}")
                }
            )
        }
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
