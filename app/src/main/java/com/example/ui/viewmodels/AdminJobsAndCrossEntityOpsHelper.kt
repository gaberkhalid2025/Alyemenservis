package com.example.ui.viewmodels

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.example.data.JobApplicationEntity
import com.example.data.JobEntity
import com.example.data.NotificationEntity
import com.example.data.isValid
import com.example.domain.usecases.ValidatePhoneUseCase
import com.example.utils.AdminSecurityManager
import com.example.utils.DateFormatter
import com.google.firebase.firestore.SetOptions
import java.util.UUID

private fun requireJobStaff(vm: AdminViewModel, label: String): Boolean {
    if (!AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: $label متاح للإدارة أو الإشراف فقط")
        return false
    }
    return true
}

internal fun saveJobOp(vm: AdminViewModel, job: JobEntity) {
    val isStaff = AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)
    val existing = if (job.id.isNotBlank()) {
        vm._jobs.value.find { it.id == job.id } ?: vm.appState._jobListings.value.find { it.id == job.id }
    } else null
    val fbUser = vm.firebaseAuth.currentUser
    val authVm = vm.getAuthViewModel?.invoke()
    val currentPhone = ValidatePhoneUseCase.normalizePhone(authVm?.currentUserPhone?.value ?: fbUser?.phoneNumber ?: "")
    if (!isStaff && existing != null) {
        val isOwner = fbUser != null && !fbUser.isAnonymous && (
            (existing.ownerId.isNotBlank() && existing.ownerId == fbUser.uid) ||
                (currentPhone.isNotBlank() && currentPhone == ValidatePhoneUseCase.normalizePhone(existing.phone))
            )
        if (!isOwner) {
            vm.mainViewModel.triggerNotification("⛔ غير مصرح: لا يمكنك تعديل وظيفة لا تملكها")
            return
        }
    }
    val safeJob = when {
        isStaff -> job
        existing != null -> job.copy(
            ownerId = existing.ownerId,
            isApproved = existing.isApproved,
            isActive = existing.isActive,
            isPinned = existing.isPinned,
            isVip = existing.isVip,
            isBlocked = existing.isBlocked,
            createdAt = existing.createdAt
        )
        else -> job.copy(isApproved = false, isActive = false, isPinned = false, isVip = false, isBlocked = false)
    }
    val cleanPhone = safeJob.phone.trim().replace(" ", "").replace("+", "")
    val targetId = if (safeJob.id.isEmpty()) vm.db.collection("jobs").document().id else safeJob.id
    val now = System.currentTimeMillis()
    val finalJob = safeJob.copy(id = targetId, phone = cleanPhone, updatedAt = now)

    val saveTask = if (!isStaff && existing != null) {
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
            "updatedAt" to now
        )
        vm.db.collection("jobs").document(targetId).update(ownerUpdate)
    } else {
        vm.db.collection("jobs").document(targetId).set(finalJob)
    }

    saveTask
        .addOnSuccessListener {
            val updatedJobs = vm._jobs.value.filter { it.id != targetId }.toMutableList()
            updatedJobs.add(finalJob)
            vm._jobs.value = updatedJobs
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "jobs")
            vm.mainViewModel.triggerNotification(
                if (finalJob.isApproved) "✅ تم حفظ ونشر الإعلان الوظيفي على السحابة بنجاح!" else "📨 تم تقديم إعلان الوظيفة للمراجعة من قبل الأدمن!"
            )
        }
        .addOnFailureListener { e ->
            com.example.utils.SafeLog.error("AdminJobs", "saveJob failed", e)
            vm.mainViewModel.triggerNotification("❌ تعذر حفظ الوظيفة على السحابة: ${e.localizedMessage ?: "خطأ في الاتصال أو الصلاحيات"}")
        }
}

internal fun deleteJobOp(vm: AdminViewModel, jobId: String) {
    if (!requireJobStaff(vm, "حذف الإعلان الوظيفي")) return
    val prev = vm._jobs.value
    val now = System.currentTimeMillis()
    vm._jobs.value = prev.map { if (it.id == jobId) it.copy(isDeleted = true, updatedAt = now) else it }
    val updates = hashMapOf<String, Any?>("isDeleted" to true, "deletedAt" to now, "updatedAt" to now)
    vm.db.collection("jobs").document(jobId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "jobs")
            vm.mainViewModel.triggerNotification("🗑️ تم نقل الإعلان الوظيفي لسلة المحذوفات")
        }
        .addOnFailureListener { err ->
            vm._jobs.value = prev
            vm.mainViewModel.triggerNotification("❌ فشل حذف الإعلان الوظيفي: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun restoreJobOp(vm: AdminViewModel, jobId: String) {
    if (!requireJobStaff(vm, "استعادة الإعلان الوظيفي")) return
    val prev = vm._jobs.value
    val now = System.currentTimeMillis()
    vm._jobs.value = prev.map { if (it.id == jobId) it.copy(isDeleted = false, updatedAt = now) else it }
    val updates = hashMapOf<String, Any?>("isDeleted" to false, "deletedAt" to null, "updatedAt" to now)
    vm.db.collection("jobs").document(jobId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "jobs")
            vm.mainViewModel.triggerNotification("♻️ تم استعادة الإعلان الوظيفي بنجاح")
        }
        .addOnFailureListener { err ->
            vm._jobs.value = prev
            vm.mainViewModel.triggerNotification("❌ فشل استعادة الإعلان الوظيفي: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun deleteJobPermanentlyOp(vm: AdminViewModel, jobId: String) {
    if (!requireJobStaff(vm, "الحذف النهائي للإعلان الوظيفي")) return
    vm.db.collection("jobs").document(jobId).delete()
        .addOnSuccessListener {
            vm._jobs.value = vm._jobs.value.filterNot { it.id == jobId }
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "jobs", includeFullRefresh = true)
            vm.mainViewModel.triggerNotification("🗑️ تم حذف الإعلان الوظيفي نهائياً من النظام")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل الحذف النهائي للوظيفة: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun setJobApprovedOp(vm: AdminViewModel, jobId: String, isApproved: Boolean) {
    if (!requireJobStaff(vm, "اعتماد الإعلان الوظيفي")) return
    val prev = vm._jobs.value
    val now = System.currentTimeMillis()
    vm._jobs.value = prev.map { if (it.id == jobId) it.copy(isApproved = isApproved, isActive = isApproved, updatedAt = now) else it }
    val updates = mapOf("isApproved" to isApproved, "isActive" to isApproved, "updatedAt" to now)
    val targetJob = vm._jobs.value.find { it.id == jobId }
    vm.db.collection("jobs").document(jobId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "jobs")
            if (targetJob != null && isApproved) {
                val notification = NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    title = "🎉 تم قبول ونشر إعلان وظيفتك!",
                    message = "تهانينا! تم قبول ونشر إعلان الوظيفة (${targetJob.title}) للجميع!",
                    targetType = "USER",
                    targetValue = targetJob.phone,
                    targetAudience = "SPECIFIC_USERS",
                    timestamp = now
                )
                vm.mainViewModel._notifications.value = listOf(notification) + vm.mainViewModel._notifications.value
                runCatching {
                    if (notification.isValid()) {
                        vm.db.collection("notifications").document(notification.id).set(notification)
                            .addOnFailureListener { e -> com.example.utils.SafeLog.warn("AdminJobs", "Job approval notif failed: ${e.message}") }
                    }
                }
            }
            vm.db.collection("pending_providers").document(jobId).delete()
            vm.db.collection("join_requests").document(jobId).update(
                mapOf(
                    "status" to if (isApproved) "APPROVED" else "REJECTED",
                    "approvalStatus" to if (isApproved) "APPROVED" else "REJECTED"
                )
            )
            vm._pendingProviders.value = vm._pendingProviders.value.filter { it.id != jobId }
            vm.mainViewModel.triggerNotification(
                if (isApproved) "✅ تم قبول ونشر إعلان الوظيفة بنجاح!" else "❌ تم رفض إعلان الوظيفة"
            )
        }
        .addOnFailureListener { err ->
            vm._jobs.value = prev
            vm.mainViewModel.triggerNotification("❌ تعذر تحديث حالة الإعلان الوظيفي: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun setJobBlockedOp(vm: AdminViewModel, jobId: String, isBlocked: Boolean, reason: String) {
    if (!requireJobStaff(vm, "حظر الإعلان الوظيفي")) return
    val updates = mapOf("isBlocked" to isBlocked, "blockReason" to reason, "updatedAt" to System.currentTimeMillis())
    vm.db.collection("jobs").document(jobId).update(updates)
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "jobs")
            vm.mainViewModel.triggerNotification(
                if (isBlocked) "🚫 تم حظر الإعلان الوظيفي ($reason)" else "✅ تم إلغاء حظر الإعلان الوظيفي"
            )
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل تحديث حظر الوظيفة: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun setJobPinnedOp(vm: AdminViewModel, jobId: String, isPinned: Boolean) {
    if (!requireJobStaff(vm, "تثبيت الوظيفة")) return
    vm.db.collection("jobs").document(jobId).update(mapOf("isPinned" to isPinned, "updatedAt" to System.currentTimeMillis()))
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "jobs")
            vm.mainViewModel.triggerNotification(
                if (isPinned) "📌 تم تثبيت الوظيفة في الصدارة" else "📌 تم إلغاء تثبيت الوظيفة"
            )
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل تثبيت الوظيفة: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun setJobVipOp(vm: AdminViewModel, jobId: String, isVip: Boolean) {
    if (!requireJobStaff(vm, "تمييز الوظيفة")) return
    vm.db.collection("jobs").document(jobId).update(mapOf("isVip" to isVip, "updatedAt" to System.currentTimeMillis()))
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "jobs")
            vm.mainViewModel.triggerNotification(
                if (isVip) "🏆 تم تمييز الإعلان الوظيفي كـ VIP" else "🔒 تم إلغاء شارة VIP عن الوظيفة"
            )
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل تحديث شارة VIP للوظيفة: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun setJobChatDisabledOp(vm: AdminViewModel, jobId: String, isDisabled: Boolean) {
    if (!requireJobStaff(vm, "إيقاف دردشة الوظيفة")) return
    vm.db.collection("jobs").document(jobId).update(mapOf("isChatDisabled" to isDisabled, "updatedAt" to System.currentTimeMillis()))
        .addOnSuccessListener {
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "jobs")
            vm.mainViewModel.triggerNotification(
                if (isDisabled) "🔇 تم إيقاف الدردشة للإعلان الوظيفي" else "💬 تم تفعيل الدردشة للإعلان الوظيفي"
            )
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ فشل تحديث دردشة الوظيفة: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun submitJobApplicationOp(vm: AdminViewModel, application: JobApplicationEntity) {
    val targetId = vm.db.collection("job_applications").document().id
    val finalApp = application.copy(id = targetId)
    val prev = vm._jobApplications.value
    vm._jobApplications.value = prev + finalApp
    vm.db.collection("job_applications").document(targetId).set(finalApp)
        .addOnSuccessListener {
            vm.mainViewModel.triggerNotification("📨 تم إرسال طلب التقديم على الوظيفة بنجاح!")
        }
        .addOnFailureListener {
            vm._jobApplications.value = prev
            vm.mainViewModel.triggerNotification("❌ فشل تقديم الطلب: ${it.message}")
        }
}

internal fun updateJobApplicationStatusOp(vm: AdminViewModel, appId: String, status: String, reason: String) {
    val isStaff = AdminSecurityManager.hasSupervisorPermission(vm.adminRole.value)
    val appItem = vm._jobApplications.value.find { it.id == appId }
    val matchingJob = appItem?.let { item ->
        vm._jobs.value.find { it.id == item.jobId }
            ?: vm.appState._jobListings.value.find { it.id == item.jobId }
    }
    val fbUser = vm.firebaseAuth.currentUser
    val authVm = vm.getAuthViewModel?.invoke()
    val currentPhone = ValidatePhoneUseCase.normalizePhone(authVm?.currentUserPhone?.value ?: fbUser?.phoneNumber ?: "")
    val isJobOwner = fbUser != null && !fbUser.isAnonymous && matchingJob != null && (
        (matchingJob.ownerId.isNotBlank() && matchingJob.ownerId == fbUser.uid) ||
            (currentPhone.isNotBlank() && currentPhone == ValidatePhoneUseCase.normalizePhone(matchingJob.phone))
        )
    if (!isStaff && !isJobOwner) {
        vm.mainViewModel.triggerNotification("⛔ غير مصرح: تحديث طلبات التوظيف متاح لصاحب الوظيفة أو الإدارة فقط")
        return
    }
    val prev = vm._jobApplications.value
    vm._jobApplications.value = prev.map {
        if (it.id == appId) it.copy(status = status, rejectionReason = reason) else it
    }
    val updates = mutableMapOf<String, Any>(
        "status" to status,
        "reviewedAt" to System.currentTimeMillis()
    )
    if (reason.isNotEmpty()) {
        updates["statusReason"] = reason
        updates["rejectionReason"] = reason
    }
    vm.db.collection("job_applications").document(appId).update(updates)
        .addOnSuccessListener {
            vm.mainViewModel.triggerNotification("✅ تم تحديث حالة طلب التقديم إلى: $status")
        }
        .addOnFailureListener { err ->
            vm._jobApplications.value = prev
            com.example.utils.SafeLog.error("AdminJobs", "updateJobApplicationStatus failed for $appId", err)
            vm.mainViewModel.triggerNotification("❌ تعذر تحديث حالة طلب التوظيف: ${err.localizedMessage ?: "خطأ في الصلاحيات"}")
        }
}

internal fun deleteJobApplicationOp(vm: AdminViewModel, appId: String) {
    if (!requireJobStaff(vm, "حذف طلب التقديم")) return
    val prev = vm._jobApplications.value
    vm._jobApplications.value = prev.filter { it.id != appId }
    vm.db.collection("job_applications").document(appId).delete()
        .addOnSuccessListener {
            vm.mainViewModel.triggerNotification("🗑️ تم حذف طلب التقديم من النظام بنجاح")
        }
        .addOnFailureListener { err ->
            vm._jobApplications.value = prev
            vm.mainViewModel.triggerNotification("❌ تعذر حذف طلب التقديم: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun sendNotificationToApplicantsOp(vm: AdminViewModel, title: String, message: String, jobId: String) {
    if (!requireJobStaff(vm, "إرسال إشعارات للمتقدمين")) return
    val notif = NotificationEntity(
        id = UUID.randomUUID().toString(),
        title = title,
        message = message,
        targetType = if (jobId.isNotEmpty()) "JOB_APPLICANTS" else "ALL",
        targetValue = if (jobId.isNotEmpty()) jobId else "ALL",
        timestamp = System.currentTimeMillis()
    )
    if (notif.isValid()) {
        vm.db.collection("notifications").document(notif.id).set(notif)
            .addOnSuccessListener {
                vm.mainViewModel.triggerNotification("🔔 تم إرسال الإشعار لجميع المتقدمين للوظائف بنجاح!")
            }
            .addOnFailureListener { e ->
                vm.mainViewModel.triggerNotification("❌ تعذر إرسال الإشعار: ${e.localizedMessage ?: "خطأ في الاتصال أو الصلاحيات"}")
            }
    }
}

internal fun exportJobApplicantsCsvOp(vm: AdminViewModel, context: Context) {
    if (!requireJobStaff(vm, "تصدير بيانات المتقدمين")) return
    try {
        val apps = vm._jobApplications.value
        val csvContent = StringBuilder()
        csvContent.append("المعرف,اسم المتقدم,رقم الهاتف,الوظيفة,الشركة,المؤهلات,الحالة,تاريخ التقديم\n")
        apps.forEach { app ->
            val dateStr = DateFormatter.formatCustom(app.createdAt, "yyyy-MM-dd HH:mm")
            csvContent.append(
                "${app.id},\"${app.applicantName}\",\"${app.applicantPhone}\",\"${app.jobTitle}\",\"${app.companyName}\",\"${app.applicantQuals.replace("\n", " ")}\",\"${app.status}\",\"$dateStr\"\n"
            )
        }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Job Applicants CSV", csvContent.toString())
        clipboard.setPrimaryClip(clip)
        vm.mainViewModel.triggerNotification("📋 تم نسخ بيانات المتقدمين للوظائف بصيغة CSV إلى الحافظة بنجاح (${apps.size} متقدم)!")
    } catch (e: Exception) {
        vm.mainViewModel.triggerNotification("❌ فشل تصدير البيانات: ${e.message}")
    }
}

internal fun redirectBookingToEntityOp(
    vm: AdminViewModel,
    bookingId: String,
    targetEntityId: String,
    targetEntityName: String,
    targetPhone: String
) {
    if (!requireJobStaff(vm, "تحويل الحجز")) return
    val updates = mapOf(
        "providerId" to targetEntityId,
        "providerName" to targetEntityName,
        "providerPhone" to targetPhone,
        "status" to "PENDING"
    )
    vm.db.collection("bookings").document(bookingId).update(updates)
        .addOnSuccessListener {
            vm.mainViewModel.triggerNotification("🔄 تم توجيه الحجز للجهة/الفني ($targetEntityName) بنجاح!")
        }
        .addOnFailureListener { err ->
            vm.mainViewModel.triggerNotification("❌ تعذر توجيه الحجز: ${err.localizedMessage ?: "خطأ"}")
        }
}

internal fun unbanEntityOp(vm: AdminViewModel, entityType: String, entityId: String) {
    if (!requireJobStaff(vm, "رفع الحظر")) return
    val now = System.currentTimeMillis()
    val payload = mapOf("isBlocked" to false, "updatedAt" to now)
    when (entityType.uppercase()) {
        "PROVIDER" -> {
            vm.db.collection("providers").document(entityId).update(payload)
                .addOnSuccessListener {
                    com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, "providers")
                    vm.mainViewModel.triggerNotification("✅ تم إلغاء حظر الكيان بنجاح!")
                }
                .addOnFailureListener { err ->
                    vm.mainViewModel.triggerNotification("❌ فشل رفع الحظر: ${err.localizedMessage ?: "خطأ"}")
                }
        }
        "STORE", "RESTAURANT", "MEDICAL" -> setStoreBlockedOp(vm, entityId, false, "")
        "PROPERTY" -> setPropertyBlockedOp(vm, entityId, false, "")
        "JOB" -> setJobBlockedOp(vm, entityId, false, "")
        else -> {
            val cols = listOf("stores", "properties", "jobs", "providers")
            val tasks = cols.map { col ->
                vm.db.collection(col).document(entityId).update(payload)
                    .addOnSuccessListener { com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(vm.db, col) }
                    .addOnFailureListener { err -> com.example.utils.SafeLog.warn("AdminCrossOps", "unban skipped on $col/$entityId: ${err.message}") }
            }
            com.google.android.gms.tasks.Tasks.whenAllComplete(tasks)
                .addOnSuccessListener { results ->
                    if (results.any { it.isSuccessful }) {
                        vm.mainViewModel.triggerNotification("✅ تم إلغاء حظر الكيان بنجاح!")
                    } else {
                        vm.mainViewModel.triggerNotification("❌ تعذر إلغاء حظر الكيان")
                    }
                }
                .addOnFailureListener { err ->
                    vm.mainViewModel.triggerNotification("❌ تعذر إلغاء حظر الكيان: ${err.localizedMessage ?: "خطأ"}")
                }
        }
    }
}

internal fun restoreEntityOp(vm: AdminViewModel, entityType: String, entityId: String) {
    if (!requireJobStaff(vm, "استعادة الكيان")) return
    when (entityType.uppercase()) {
        "PROVIDER" -> vm.restoreProvider(entityId)
        "STORE", "RESTAURANT", "MEDICAL" -> restoreStoreOp(vm, entityId)
        "PROPERTY" -> restorePropertyOp(vm, entityId)
        "JOB" -> restoreJobOp(vm, entityId)
        else -> {
            restoreStoreOp(vm, entityId)
            restorePropertyOp(vm, entityId)
            restoreJobOp(vm, entityId)
        }
    }
}

internal fun hardDeleteEntityOp(vm: AdminViewModel, entityType: String, entityId: String, reason: String) {
    if (!requireJobStaff(vm, "الحذف النهائي للكيان")) return
    val cleanReason = reason.trim()
    if (cleanReason.isNotBlank()) {
        vm.logAdminActivity("🗑️ حذف نهائي للسجل ($entityType: $entityId) | السبب: $cleanReason")
    }
    when (entityType.uppercase()) {
        "PROVIDER" -> vm.removeProviderPermanently(entityId)
        "STORE", "RESTAURANT", "MEDICAL" -> deleteStorePermanentlyOp(vm, entityId)
        "PROPERTY" -> deletePropertyPermanentlyOp(vm, entityId)
        "JOB" -> deleteJobPermanentlyOp(vm, entityId)
        else -> {
            deleteStorePermanentlyOp(vm, entityId)
            deletePropertyPermanentlyOp(vm, entityId)
            deleteJobPermanentlyOp(vm, entityId)
        }
    }
}
