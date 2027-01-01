package com.example.data

import androidx.annotation.Keep
import com.google.firebase.firestore.PropertyName

@Keep
data class JobEntity(
    val id: String = "",
    val sectionId: String = "jobs",
    val title: String = "", // المسمى الوظيفي
    val companyName: String = "", // اسم الشركة أو الجهة
    val managerName: String = "", // اسم المسؤول
    val phone: String = "", // رقم الهاتف والواتساب
    val cityId: String = "", // المحافظة / المدينة
    val address: String = "", // الحي والشارع
    val jobType: String = "دوام كامل", // دوام كامل، دوام جزئي، عن بعد، بالساعة
    val salary: String = "", // الراتب المتوقع
    val description: String = "", // التفاصيل
    val requirements: String = "", // الشروط والمؤهلات
    @get:PropertyName("isApproved") @PropertyName("isApproved") val isApproved: Boolean = false,
    @get:PropertyName("isActive") @PropertyName("isActive") val isActive: Boolean = true,
    @get:PropertyName("isDeleted") @PropertyName("isDeleted") val isDeleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    @get:PropertyName("isPinned") @PropertyName("isPinned") val isPinned: Boolean = false,
    @get:PropertyName("isVip") @PropertyName("isVip") val isVip: Boolean = false,
    @get:PropertyName("isChatDisabled") @PropertyName("isChatDisabled") val isChatDisabled: Boolean = false,
    @get:PropertyName("isBlocked") @PropertyName("isBlocked") val isBlocked: Boolean = false,
    val blockReason: String = "",
    val ownerId: String = "",
    val updatedAt: Long = 0L
)

@Keep
data class JobApplicationEntity(
    val id: String = "",
    val jobId: String = "",
    val jobTitle: String = "",
    val companyName: String = "",
    val applicantName: String = "",
    val applicantPhone: String = "",
    val applicantQuals: String = "",
    // Legacy inline base64 CV retained for backward compatibility
    val cvBase64: String = "",
    val status: String = "PENDING",
    val rejectionReason: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val applicantId: String = ""
)
