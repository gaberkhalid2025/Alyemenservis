package com.example.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.JobEntity
import com.example.data.JobApplicationEntity
import com.example.ui.helpers.AppState
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

class JobManagementViewModel @Inject constructor(
    val appState: AppState,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ViewModel() {

    val crud = AdminCrudOperations(db)

    val _jobs: MutableStateFlow<List<JobEntity>> get() = appState._jobs
    val jobs: StateFlow<List<JobEntity>> = _jobs.asStateFlow()

    val _jobApplications: MutableStateFlow<List<JobApplicationEntity>> get() = appState._jobApplications
    val jobApplications: StateFlow<List<JobApplicationEntity>> = _jobApplications.asStateFlow()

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

    private fun canManageOwnJobOrStaff(jobId: String): Boolean {
        if (isStaff()) return true
        val fbUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
            ?: return false
        if (fbUser.isAnonymous) return false
        val existing = _jobs.value.find { it.id == jobId }
            ?: appState._jobListings.value.find { it.id == jobId }
            ?: return false
        val uid = fbUser.uid
        val fbPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(fbUser.phoneNumber.orEmpty())
        val emailPhone = fbUser.email.orEmpty().substringBefore("@")
            .removePrefix("user_").removePrefix("usr_")
        val ownerPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(existing.phone)
        return (uid.isNotBlank() && (existing.ownerId == uid || existing.id == uid)) ||
            (fbPhone.isNotBlank() && fbPhone == ownerPhone) ||
            (emailPhone.isNotBlank() && (emailPhone == ownerPhone || emailPhone == existing.ownerId))
    }

    fun saveJob(job: JobEntity) {
        val staff = isStaff()
        val existing = if (job.id.isNotBlank()) {
            _jobs.value.find { it.id == job.id } ?: appState._jobListings.value.find { it.id == job.id }
        } else null
        if (!staff && existing != null && !canManageOwnJobOrStaff(job.id)) {
            onTriggerNotification?.invoke("⛔ غير مصرح: لا يمكنك تعديل وظيفة لا تملكها")
            return
        }
        val safeJob = if (staff) {
            job
        } else {
            job.copy(
                ownerId = existing?.ownerId ?: job.ownerId,
                isApproved = existing?.isApproved ?: false,
                isActive = existing?.isActive ?: false,
                isPinned = existing?.isPinned ?: false,
                isVip = existing?.isVip ?: false,
                isBlocked = existing?.isBlocked ?: false
            )
        }
        val targetId = safeJob.id.ifBlank { java.util.UUID.randomUUID().toString() }
        val finalJob = (if (safeJob.id.isBlank()) safeJob.copy(id = targetId) else safeJob)
            .copy(updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            if (!staff && existing != null) {
                val ownerUpdate = mapOf(
                    "title" to finalJob.title,
                    "companyName" to finalJob.companyName,
                    "managerName" to finalJob.managerName,
                    "phone" to finalJob.phone,
                    "cityId" to finalJob.cityId,
                    "address" to finalJob.address,
                    "jobType" to finalJob.jobType,
                    "salary" to finalJob.salary,
                    "description" to finalJob.description,
                    "requirements" to finalJob.requirements,
                    "updatedAt" to finalJob.updatedAt
                )
                crud.updateFields("jobs", targetId, ownerUpdate,
                    onSuccess = {
                        _jobs.value = _jobs.value.filterNot { it.id == targetId } + finalJob
                        onTriggerNotification?.invoke("✅ تم حفظ الوظيفة بنجاح")
                    },
                    onError = { onTriggerNotification?.invoke("❌ فشل حفظ الوظيفة: ${it.message}") }
                )
            } else {
                crud.saveEntity("jobs", targetId, finalJob,
                    onSuccess = {
                        _jobs.value = _jobs.value.filterNot { it.id == targetId } + finalJob
                        onTriggerNotification?.invoke("✅ تم حفظ الوظيفة بنجاح")
                    },
                    onError = { onTriggerNotification?.invoke("❌ فشل حفظ الوظيفة: ${it.message}") }
                )
            }
        }
    }

    fun deleteJob(jobId: String) {
        if (!canManageOwnJobOrStaff(jobId)) {
            onTriggerNotification?.invoke("⛔ غير مصرح: حذف الوظيفة متاح لصاحب الإعلان أو الإدارة فقط")
            return
        }
        viewModelScope.launch {
            crud.deleteEntity("jobs", jobId, softDelete = true,
                onSuccess = {
                    _jobs.value = _jobs.value.map { if (it.id == jobId) it.copy(isDeleted = true) else it }
                    onTriggerNotification?.invoke("🗑️ تم نقل الوظيفة للمهملات")
                },
                onError = { onTriggerNotification?.invoke("❌ فشل الحذف: ${it.message}") }
            )
        }
    }

    fun restoreJob(jobId: String) {
        if (!requireStaff("استعادة الوظيفة")) return
        viewModelScope.launch {
            crud.updateFields("jobs", jobId, mapOf("isDeleted" to false, "deletedAt" to null),
                onSuccess = {
                    _jobs.value = _jobs.value.map { if (it.id == jobId) it.copy(isDeleted = false) else it }
                    onTriggerNotification?.invoke("♻️ تم استعادة الوظيفة بنجاح")
                }
            )
        }
    }

    fun deleteJobPermanently(jobId: String) {
        if (!requireStaff("الحذف النهائي للوظيفة")) return
        viewModelScope.launch {
            crud.deleteEntity("jobs", jobId, softDelete = false,
                onSuccess = {
                    _jobs.value = _jobs.value.filterNot { it.id == jobId }
                    onTriggerNotification?.invoke("🗑️ تم حذف الوظيفة نهائياً")
                }
            )
        }
    }

    fun setJobApproved(jobId: String, isApproved: Boolean) {
        if (!requireStaff("اعتماد الوظيفة")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("jobs", jobId, "isApproved", isApproved)
        }
    }

    fun setJobBlocked(jobId: String, isBlocked: Boolean, reason: String = "") {
        if (!requireStaff("حظر الوظيفة")) return
        viewModelScope.launch {
            crud.updateFields("jobs", jobId, mapOf("isBlocked" to isBlocked, "blockReason" to reason))
        }
    }

    fun setJobPinned(jobId: String, isPinned: Boolean) {
        if (!requireStaff("تثبيت الوظيفة")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("jobs", jobId, "isPinned", isPinned)
        }
    }

    fun setJobVip(jobId: String, isVip: Boolean) {
        if (!requireStaff("تعديل VIP للوظيفة")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("jobs", jobId, "isVip", isVip)
        }
    }

    fun setJobChatDisabled(jobId: String, isDisabled: Boolean) {
        if (!requireStaff("إيقاف دردشة الوظيفة")) return
        viewModelScope.launch {
            crud.toggleEntityStatus("jobs", jobId, "isChatDisabled", isDisabled)
        }
    }

    fun submitJobApplication(
        application: JobApplicationEntity,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        if (fbUser == null || fbUser.isAnonymous) {
            val msg = "يرجى تسجيل الدخول أولاً لإرسال طلب التوظيف"
            onTriggerNotification?.invoke("⚠️ $msg")
            onResult(false, msg)
            return
        }
        val targetId = application.id.ifBlank { java.util.UUID.randomUUID().toString() }
        val finalApp = application.copy(
            id = targetId,
            applicantId = application.applicantId.ifBlank { fbUser.uid }
        )
        viewModelScope.launch {
            crud.saveEntity("job_applications", targetId, finalApp,
                onSuccess = {
                    _jobApplications.value = _jobApplications.value.filterNot { it.id == targetId } + finalApp
                    onTriggerNotification?.invoke("📨 تم تقديم طلب التوظيف بنجاح")
                    onResult(true, null)
                },
                onError = { err ->
                    val errMsg = err.localizedMessage ?: err.message ?: "فشل إرسال الطلب"
                    onTriggerNotification?.invoke("❌ فشل التقديم: $errMsg")
                    onResult(false, errMsg)
                }
            )
        }
    }

    fun updateJobApplicationStatus(appId: String, status: String, reason: String = "") {
        val targetApp = _jobApplications.value.find { it.id == appId }
        val canManage = isStaff() || (targetApp != null && canManageOwnJobOrStaff(targetApp.jobId))
        if (!canManage) {
            onTriggerNotification?.invoke("⛔ غير مصرح: تعديل حالة طلب التوظيف متاح لصاحب الوظيفة أو الإدارة فقط")
            return
        }
        viewModelScope.launch {
            val fields = mutableMapOf<String, Any?>(
                "status" to status,
                "statusReason" to reason,
                "reviewedAt" to System.currentTimeMillis()
            )
            if (reason.isNotBlank()) {
                fields["rejectionReason"] = reason
            }
            crud.updateFields("job_applications", appId, fields,
                onSuccess = {
                    _jobApplications.value = _jobApplications.value.map {
                        if (it.id == appId) it.copy(status = status, rejectionReason = reason) else it
                    }
                    onTriggerNotification?.invoke("تم تحديث حالة طلب التوظيف إلى $status")
                },
                onError = {
                    onTriggerNotification?.invoke("❌ تعذر تحديث حالة طلب التوظيف: ${it.localizedMessage ?: "خطأ في الصلاحيات"}")
                }
            )
        }
    }

    fun acceptJobApplication(appId: String) {
        updateJobApplicationStatus(appId, "ACCEPTED")
    }

    fun rejectJobApplication(appId: String, reason: String) {
        updateJobApplicationStatus(appId, "REJECTED", reason)
    }

    fun deleteJobApplication(appId: String) {
        if (!requireStaff("حذف طلب التوظيف")) return
        viewModelScope.launch {
            crud.deleteEntity("job_applications", appId, softDelete = false,
                onSuccess = {
                    _jobApplications.value = _jobApplications.value.filterNot { it.id == appId }
                    onTriggerNotification?.invoke("🗑️ تم حذف طلب التوظيف")
                }
            )
        }
    }
}
