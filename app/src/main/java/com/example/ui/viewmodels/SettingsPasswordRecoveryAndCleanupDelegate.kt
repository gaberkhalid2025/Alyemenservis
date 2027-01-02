package com.example.ui.viewmodels

import com.example.utils.SafeLog
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.MyApplication
import com.example.data.ActivityLogEntity
import com.example.data.NotificationEntity
import com.example.domain.usecases.ValidatePhoneUseCase
import com.example.utils.AppConstants
import com.example.utils.AutoCleanupWorker
import com.example.utils.SecureHasher
import com.example.utils.SecurityCryptoUtils
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.TimeUnit

internal class SettingsPasswordRecoveryAndCleanupDelegate(private val vm: SettingsViewModel) {

    private fun isAdminAuthorized(): Boolean =
        com.example.utils.AdminSecurityManager.hasAdminPermission(vm.mainViewModel.adminViewModel.adminRole.value)

    private fun isSupervisorAuthorized(): Boolean =
        com.example.utils.AdminSecurityManager.hasSupervisorPermission(vm.mainViewModel.adminViewModel.adminRole.value)

    fun resetAccountPassword(
        entityType: String,
        phoneOrId: String,
        @Suppress("UNUSED_PARAMETER") newPass: String = "",
        onResult: ((Boolean, String?) -> Unit)? = null
    ) {
        if (!isAdminAuthorized()) {
            val msg = "⛔ غير مصرح: هذه العملية متاحة للإدارة فقط"
            vm.mainViewModel.triggerNotification(msg)
            onResult?.invoke(false, msg)
            return
        }
        val normalized = ValidatePhoneUseCase.normalizePhone(phoneOrId).filter { it.isDigit() }
        val targetPhone = normalized.ifBlank { phoneOrId.filter { it.isDigit() } }
        if (targetPhone.length < 7) {
            val msg = "❌ رقم الهاتف غير صالح لإعادة التعيين"
            vm.mainViewModel.triggerNotification(msg)
            onResult?.invoke(false, msg)
            return
        }

        val now = System.currentTimeMillis()
        val passUpdate = mapOf<String, Any>(
            "password" to com.google.firebase.firestore.FieldValue.delete(),
            "passwordHash" to com.google.firebase.firestore.FieldValue.delete(),
            "tempPassword" to com.google.firebase.firestore.FieldValue.delete(),
            "updatedAt" to now
        )
        val phoneVariants = listOf(targetPhone, "0$targetPhone", "+967$targetPhone", "967$targetPhone", "00967$targetPhone")
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)

        val targetCollections = when (entityType) {
            "PROVIDER", "TECHNICIAN", "TECH" -> listOf("providers")
            "STORE", "RESTAURANT", "MEDICAL", "CENTER", "MALL" -> listOf("stores")
            "PROPERTY", "PROPERTIES" -> listOf("properties")
            "JOB" -> listOf("jobs")
            "USER" -> listOf("registered_users", "users")
            else -> listOf("stores", "providers", "properties", "registered_users", "users")
        }

        vm.viewModelScope.launch {
            val authSyncResult = withTimeoutOrNull(10_000L) {
                com.example.utils.TrustedBackendClient.resetUserPassword(targetPhone)
            }
            val issuedTemp = authSyncResult?.getOrNull()?.optString("tempPassword", "").orEmpty()
            if (authSyncResult?.isSuccess != true || issuedTemp.isBlank()) {
                val errDetail = authSyncResult?.exceptionOrNull()?.localizedMessage
                    ?: if (authSyncResult == null) "انتهت مهلة الاتصال بالخادم" else "لم يصدر الخادم كلمة مرور مؤقتة"
                val msg = "❌ تعذر إصدار كلمة المرور المؤقتة من الخادم ($phoneOrId): $errDetail"
                vm.mainViewModel.triggerNotification(msg)
                onResult?.invoke(false, msg)
                return@launch
            }

            var updatedCount = 0
            for (collectionName in targetCollections) {
                val updatedIds = mutableSetOf<String>()
                try {
                    if (phoneVariants.isNotEmpty()) {
                        val qs = withTimeoutOrNull(8_000L) {
                            vm.db.collection(collectionName)
                                .whereIn("phone", phoneVariants)
                                .limit(10)
                                .get()
                                .await()
                        } ?: continue
                        for (doc in qs.documents) {
                            val updated = withTimeoutOrNull(8_000L) {
                                doc.reference.update(passUpdate).await()
                                true
                            } ?: false
                            if (updated) {
                                updatedIds.add(doc.id)
                                updatedCount++
                            }
                        }
                    }
                    if (targetPhone.length >= 7 && targetPhone !in updatedIds) {
                        val direct = withTimeoutOrNull(6_000L) {
                            vm.db.collection(collectionName).document(targetPhone).get().await()
                        }
                        if (direct != null && direct.exists()) {
                            val updated = withTimeoutOrNull(8_000L) {
                                direct.reference.update(passUpdate).await()
                                true
                            } ?: false
                            if (updated) {
                                updatedIds.add(direct.id)
                                updatedCount++
                            }
                        }
                    }
                    if (phoneOrId.isNotBlank() && phoneOrId !in updatedIds && !phoneOrId.contains("/")) {
                        val byId = withTimeoutOrNull(6_000L) {
                            runCatching {
                                vm.db.collection(collectionName).document(phoneOrId.trim()).get().await()
                            }.getOrNull()
                        }
                        if (byId != null && byId.exists()) {
                            val updated = withTimeoutOrNull(8_000L) {
                                byId.reference.update(passUpdate).await()
                                true
                            } ?: false
                            if (updated) {
                                updatedIds.add(byId.id)
                                updatedCount++
                            }
                        }
                    }
                    if (updatedIds.isNotEmpty()) {
                        withTimeoutOrNull(4_000L) {
                            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersionForCollection(vm.db, collectionName)
                        }
                    }
                } catch (e: Exception) {
                    SafeLog.warn("SettingsRecovery", "resetAccountPassword cleanup warning in $collectionName: ${e.message}", e)
                }
            }

            when (entityType) {
                "PROVIDER", "TECHNICIAN", "TECH" -> {
                    vm.mainViewModel.homeViewModel._providers.value = vm.mainViewModel.homeViewModel._providers.value.map {
                        if (ValidatePhoneUseCase.normalizePhone(it.phone).filter { c -> c.isDigit() } == targetPhone || it.id == phoneOrId.trim()) {
                            it.copy(passwordHash = "", updatedAt = now)
                        } else it
                    }
                }
                "STORE", "RESTAURANT", "MEDICAL", "CENTER", "MALL" -> {
                    vm.mainViewModel.adminViewModel._stores.value = vm.mainViewModel.adminViewModel._stores.value.map {
                        if (ValidatePhoneUseCase.normalizePhone(it.phone).filter { c -> c.isDigit() } == targetPhone || it.id == phoneOrId.trim()) {
                            it.copy(passwordHash = "", updatedAt = now)
                        } else it
                    }
                }
                "PROPERTY", "PROPERTIES" -> {
                    vm.mainViewModel._properties.value = vm.mainViewModel._properties.value.map {
                        if (ValidatePhoneUseCase.normalizePhone(it.phone).filter { c -> c.isDigit() } == targetPhone || it.id == phoneOrId.trim()) {
                            it.copy(passwordHash = "", updatedAt = now)
                        } else it
                    }
                }
            }
            val logId = vm.db.collection("activity_logs").document().id
            val log = ActivityLogEntity(
                id = logId,
                action = "🔑 إصدار كلمة مرور مؤقتة للحساب ($entityType - $targetPhone) ($updatedCount سجل)",
                timestamp = now
            )
            runCatching { vm.db.collection("activity_logs").document(logId).set(log) }

            val msg = "✅ تم إصدار كلمة مرور مؤقتة من الخادم للحساب ($phoneOrId): $issuedTemp"
            vm.mainViewModel.triggerNotification(msg)
            onResult?.invoke(true, issuedTemp)
        }
    }

    internal fun buildPasswordRecoveryAdminNotifMap(
        notifId: String,
        cleanPhone: String,
        now: Long = System.currentTimeMillis()
    ): Map<String, Any> {
        val currentUid = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
        return mapOf(
            "id" to notifId,
            "title" to "🔑 طلب إعادة تعيين كلمة مرور لمستخدم".take(140),
            "message" to "طلب صاحب الهاتف $cleanPhone إعادة تعيين كلمة المرور الخاصة بحسابه الشخصي نظراً لنسيانها أو فقدانها.".take(500),
            "targetType" to "ADMIN_ONLY",
            "targetValue" to "ADMIN",
            "targetAudience" to "ADMIN_ONLY",
            "notificationType" to "PASSWORD_RECOVERY",
            "senderId" to currentUid,
            "isRead" to false,
            "fcmSent" to false,
            "timestamp" to now,
            "createdAt" to now,
            "dedupKey" to "PWD_RESET_$cleanPhone"
        )
    }

    fun requestAdminPasswordReset(phone: String) {
        val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
            .ifBlank { phone.trim().replace(" ", "").replace("+", "") }
        if (cleanPhone.length < 7) {
            vm.mainViewModel.triggerNotification("❌ رقم الهاتف غير صالح")
            return
        }
        val notifId = "reset_" + UUID.randomUUID().toString().take(8)
        val notifMap = buildPasswordRecoveryAdminNotifMap(notifId, cleanPhone)
        vm.viewModelScope.launch {
            val saved = withTimeoutOrNull(8_000L) {
                runCatching {
                    vm.db.collection("notifications").document(notifId).set(notifMap).await()
                    true
                }.getOrDefault(false)
            } ?: false
            if (saved) {
                vm.mainViewModel.triggerNotification("📩 تم إرسال طلب استعادة وإعادة تعيين كلمة المرور لإدارة التطبيق بنجاح")
            } else {
                vm.mainViewModel.triggerNotification("❌ تعذر إرسال طلب استعادة كلمة المرور. تحقق من الاتصال وأعد المحاولة.")
            }
        }
    }

    fun requestPasswordReset(phone: String, onResult: (Boolean, String) -> Unit) {
        val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
        if (cleanPhone.length < 7) {
            onResult(false, "رقم الهاتف غير صالح")
            return
        }
        vm.mainViewModel.requestPasswordRecovery(cleanPhone, cleanPhone, "USER")
        val notifId = "reset_" + UUID.randomUUID().toString().take(8)
        val notifMap = buildPasswordRecoveryAdminNotifMap(notifId, cleanPhone)
        vm.viewModelScope.launch {
            val saved = withTimeoutOrNull(8_000L) {
                runCatching {
                    vm.db.collection("notifications").document(notifId).set(notifMap).await()
                    true
                }.getOrDefault(false)
            } ?: false
            if (saved) {
                onResult(true, "تم إرسال طلب إعادة التعيين للإدارة بنجاح")
            } else {
                onResult(false, "تعذر إرسال إشعار إعادة التعيين للإدارة. تحقق من الإنترنت وأعد المحاولة.")
            }
        }
    }

    fun approvePasswordReset(phone: String, onResult: (Boolean, String) -> Unit) {
        if (!isAdminAuthorized()) {
            onResult(false, "غير مصرح: اعتماد الاستعادة متاح للإدارة فقط")
            return
        }
        val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
        if (cleanPhone.length < 7) {
            onResult(false, "رقم الهاتف غير صالح")
            return
        }

        val now = System.currentTimeMillis()
        val statusPayload = mapOf<String, Any>(
            "status" to "APPROVED",
            "newPassword" to com.google.firebase.firestore.FieldValue.delete(),
            "tempPassword" to com.google.firebase.firestore.FieldValue.delete(),
            "passwordHash" to com.google.firebase.firestore.FieldValue.delete(),
            "resolvedAt" to now,
            "timestamp" to now,
            "oneTimeResetIssued" to true
        )
        val phoneVariants = listOf(cleanPhone, "0$cleanPhone", "+967$cleanPhone", "967$cleanPhone", "00967$cleanPhone")
            .distinct()
            .take(10)
        val passUpdate = mapOf<String, Any>(
            "password" to com.google.firebase.firestore.FieldValue.delete(),
            "passwordHash" to com.google.firebase.firestore.FieldValue.delete(),
            "tempPassword" to com.google.firebase.firestore.FieldValue.delete(),
            "updatedAt" to now
        )
        val collections = listOf("providers", "pending_providers", "stores", "properties", "registered_users", "users", "join_requests")

        vm.viewModelScope.launch {
            try {
                val authSyncResult = withTimeoutOrNull(10_000L) {
                    com.example.utils.TrustedBackendClient.resetUserPassword(cleanPhone)
                }
                val issuedTemp = authSyncResult?.getOrNull()?.optString("tempPassword", "").orEmpty()
                if (authSyncResult?.isSuccess != true || issuedTemp.isBlank()) {
                    val errDetail = authSyncResult?.exceptionOrNull()?.localizedMessage
                        ?: if (authSyncResult == null) "انتهت مهلة الاتصال بالخادم" else "لم يصدر الخادم كلمة مرور مؤقتة"
                    val errMsg = "❌ تعذر إصدار كلمة المرور المؤقتة من الخادم: $errDetail"
                    vm.mainViewModel.triggerNotification(errMsg)
                    onResult(false, errMsg)
                    return@launch
                }

                withTimeoutOrNull(8_000L) {
                    vm.db.collection("password_recovery_requests").document(cleanPhone)
                        .set(statusPayload, SetOptions.merge()).await()
                    vm.db.collection("password_resets").document(cleanPhone)
                        .set(statusPayload, SetOptions.merge()).await()
                    true
                } ?: throw IllegalStateException("انتهت مهلة تحديث حالة طلب الاستعادة")

                for (recCol in listOf("password_recovery_requests", "password_resets")) {
                    withTimeoutOrNull(6_000L) {
                        runCatching {
                            val recSnaps = vm.db.collection(recCol).whereIn("phone", phoneVariants).get().await()
                            for (doc in recSnaps.documents) {
                                if (doc.id != cleanPhone) {
                                    runCatching { doc.reference.set(statusPayload + ("id" to doc.id), SetOptions.merge()).await() }
                                }
                            }
                        }
                    }
                }

                var updatedCount = 0
                for (col in collections) {
                    val updatedIds = mutableSetOf<String>()
                    try {
                        val qs = withTimeoutOrNull(8_000L) {
                            vm.db.collection(col).whereIn("phone", phoneVariants).get().await()
                        } ?: continue
                        for (doc in qs.documents) {
                            val ok = withTimeoutOrNull(8_000L) {
                                doc.reference.update(passUpdate).await()
                                true
                            } ?: false
                            if (ok) {
                                updatedIds.add(doc.id)
                                updatedCount++
                            }
                        }
                        if (cleanPhone !in updatedIds) {
                            val doc = withTimeoutOrNull(6_000L) {
                                vm.db.collection(col).document(cleanPhone).get().await()
                            }
                            if (doc != null && doc.exists()) {
                                val ok = withTimeoutOrNull(8_000L) {
                                    doc.reference.update(passUpdate).await()
                                    true
                                } ?: false
                                if (ok) {
                                    updatedIds.add(doc.id)
                                    updatedCount++
                                }
                            }
                        }
                        if (updatedIds.isNotEmpty()) {
                            withTimeoutOrNull(4_000L) {
                                com.example.data.sync.FirestoreDeltaSyncManager.bumpVersionForCollection(vm.db, col)
                            }
                        }
                    } catch (e: Exception) {
                        SafeLog.warn("SettingsRecovery", "approvePasswordReset update skipped in $col: ${e.message}", e)
                    }
                }

                val batch = vm.db.batch()
                val notifId = UUID.randomUUID().toString()
                val notifRef = vm.db.collection("notifications").document(notifId)
                val notif = NotificationEntity(
                    id = notifId,
                    title = "🔑 تم إعادة تعيين كلمة المرور",
                    message = "تمت الموافقة على طلبك لإعادة تعيين كلمة المرور وإصدار كلمة مؤقتة لمرة واحدة. يرجى استلامها من الإدارة وتغييرها فوراً بعد الدخول.",
                    targetType = "USER",
                    targetValue = cleanPhone,
                    notificationType = "PASSWORD_RESET_APPROVED",
                    timestamp = now,
                    dedupKey = "PWD_RESET_APPROVED_$cleanPhone"
                )
                batch.set(notifRef, notif)

                val logId = vm.db.collection("activity_logs").document().id
                val log = ActivityLogEntity(
                    id = logId,
                    action = "🔑 الموافقة على إعادة تعيين كلمة المرور للهاتف: $cleanPhone ($updatedCount سجل)",
                    timestamp = now
                )
                batch.set(vm.db.collection("activity_logs").document(logId), log)
                batch.commit().await()

                vm.mainViewModel.triggerNotification("🔑 تمت الموافقة وإصدار كلمة مؤقتة للهاتف ($cleanPhone): $issuedTemp")
                onResult(true, issuedTemp)
            } catch (e: Exception) {
                vm.mainViewModel.triggerNotification("❌ تعذر حفظ التحديثات: ${e.localizedMessage ?: "خطأ في الاتصال"}")
                onResult(false, "تعذر حفظ التحديثات: ${e.localizedMessage ?: "يرجى المحاولة مجدداً"}")
            }
        }
    }

    fun adminResetAccountPassword(
        phone: String,
        @Suppress("UNUSED_PARAMETER") newPassword: String = "",
        notifyAction: String,
        customerName: String,
        onResult: ((Boolean, String) -> Unit)? = null
    ) {
        if (!isAdminAuthorized()) {
            val msg = "⛔ غير مصرح: هذه العملية متاحة للإدارة فقط"
            vm.mainViewModel.triggerNotification(msg)
            onResult?.invoke(false, msg)
            return
        }
        val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
        if (cleanPhone.length < 7) {
            val msg = "❌ يرجى التأكد من رقم الهاتف المستهدف"
            vm.mainViewModel.triggerNotification(msg)
            onResult?.invoke(false, msg)
            return
        }
        val now = System.currentTimeMillis()
        val passUpdateWithTime = mapOf<String, Any>(
            "password" to com.google.firebase.firestore.FieldValue.delete(),
            "passwordHash" to com.google.firebase.firestore.FieldValue.delete(),
            "tempPassword" to com.google.firebase.firestore.FieldValue.delete(),
            "updatedAt" to now
        )
        val phoneVariants = listOf(cleanPhone, "0$cleanPhone", "+967$cleanPhone", "967$cleanPhone", "00967$cleanPhone")
            .distinct()
            .take(10)

        val collections = listOf("providers", "pending_providers", "stores", "properties", "registered_users", "users", "join_requests")
        val resolvePayload = mapOf<String, Any>(
            "id" to cleanPhone,
            "phone" to cleanPhone,
            "status" to "RESOLVED",
            "newPassword" to com.google.firebase.firestore.FieldValue.delete(),
            "tempPassword" to com.google.firebase.firestore.FieldValue.delete(),
            "passwordHash" to com.google.firebase.firestore.FieldValue.delete(),
            "resolvedAt" to now,
            "timestamp" to now,
            "oneTimeResetIssued" to true
        )
        vm.viewModelScope.launch {
            val authSyncResult = withTimeoutOrNull(10_000L) {
                com.example.utils.TrustedBackendClient.resetUserPassword(cleanPhone)
            }
            val issuedTemp = authSyncResult?.getOrNull()?.optString("tempPassword", "").orEmpty()
            if (authSyncResult?.isSuccess != true || issuedTemp.isBlank()) {
                val errDetail = authSyncResult?.exceptionOrNull()?.localizedMessage
                    ?: if (authSyncResult == null) "انتهت مهلة الاتصال بالخادم" else "لم يصدر الخادم كلمة مرور مؤقتة"
                val errMsg = "❌ تعذر إصدار كلمة المرور المؤقتة من الخادم: $errDetail"
                vm.mainViewModel.triggerNotification(errMsg)
                onResult?.invoke(false, errMsg)
                return@launch
            }

            var updatedCount = 0
            for (col in collections) {
                val updatedIds = mutableSetOf<String>()
                try {
                    val snap = withTimeoutOrNull(8_000L) {
                        vm.db.collection(col).whereIn("phone", phoneVariants).get().await()
                    } ?: continue
                    for (doc in snap.documents) {
                        val ok = withTimeoutOrNull(8_000L) {
                            doc.reference.update(passUpdateWithTime).await()
                            true
                        } ?: false
                        if (ok) {
                            updatedIds.add(doc.id)
                            updatedCount++
                        }
                    }
                    if (cleanPhone !in updatedIds) {
                        val direct = withTimeoutOrNull(6_000L) {
                            vm.db.collection(col).document(cleanPhone).get().await()
                        }
                        if (direct != null && direct.exists()) {
                            val ok = withTimeoutOrNull(8_000L) {
                                direct.reference.update(passUpdateWithTime).await()
                                true
                            } ?: false
                            if (ok) {
                                updatedIds.add(direct.id)
                                updatedCount++
                            }
                        }
                    }
                    if (updatedIds.isNotEmpty()) {
                        withTimeoutOrNull(4_000L) {
                            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersionForCollection(vm.db, col)
                        }
                    }
                } catch (e: Exception) {
                    SafeLog.warn("SettingsRecovery", "adminResetAccountPassword cleanup skipped in $col: ${e.message}", e)
                }
            }
            for (recCol in listOf("password_recovery_requests", "password_resets")) {
                withTimeoutOrNull(6_000L) {
                    runCatching {
                        vm.db.collection(recCol).document(cleanPhone)
                            .set(resolvePayload, SetOptions.merge()).await()
                    }
                }
                withTimeoutOrNull(6_000L) {
                    runCatching {
                        val recSnaps = vm.db.collection(recCol).whereIn("phone", phoneVariants).get().await()
                        for (doc in recSnaps.documents) {
                            if (doc.id != cleanPhone) {
                                runCatching { doc.reference.set(resolvePayload + ("id" to doc.id), SetOptions.merge()).await() }
                            }
                        }
                    }
                }
            }

            vm.mainViewModel.homeViewModel._providers.value = vm.mainViewModel.homeViewModel._providers.value.map {
                if (ValidatePhoneUseCase.normalizePhone(it.phone).filter { c -> c.isDigit() } == cleanPhone) {
                    it.copy(passwordHash = "")
                } else it
            }
            vm.mainViewModel.adminViewModel._stores.value = vm.mainViewModel.adminViewModel._stores.value.map {
                if (ValidatePhoneUseCase.normalizePhone(it.phone).filter { c -> c.isDigit() } == cleanPhone) {
                    it.copy(passwordHash = "")
                } else it
            }

            val logId = vm.db.collection("activity_logs").document().id
            val log = ActivityLogEntity(
                id = logId,
                action = "🔑 إعادة تعيين كلمة المرور للحساب: $customerName ($cleanPhone) - الإجراء: $notifyAction",
                timestamp = now
            )
            runCatching { vm.db.collection("activity_logs").document(logId).set(log) }

            val notifId = UUID.randomUUID().toString()
            val (title, message) = when (notifyAction) {
                "DIRECT_PASSWORD" -> Pair(
                    "🔑 إعادة تعيين كلمة المرور بنجاح",
                    "تم إصدار كلمة مرور مؤقتة لمرة واحدة لحسابك. يرجى استلامها من الإدارة وتسجيل الدخول ثم تغييرها فوراً."
                )
                "VERIFICATION_WHATSAPP" -> Pair(
                    "🔐 التحقق من الهوية - استعادة الحساب",
                    "عزيزي المشترك، يرجى التواصل عبر الواتساب أو التليجرام أو المحادثة الفورية مع الإدارة للتحقق من هويتك واستلام كلمة المرور المؤقتة."
                )
                "INSTANT_CHAT" -> Pair(
                    "💬 محادثة فورية لاستعادة الحساب",
                    "تم فتح قناة دعم فورية لك. يرجى التوجه للمحادثة المباشرة مع الإدارة للتحقق من هويتك واسترجاع حسابك فوراً."
                )
                else -> Pair(
                    "🔑 تحديث كلمة المرور",
                    "قامت الإدارة بتحديث ومعالجة طلب استعادة كلمة المرور الخاصة بحسابك."
                )
            }

            val userNotif = NotificationEntity(
                id = notifId,
                title = title,
                message = message,
                targetType = "USER",
                targetValue = cleanPhone,
                targetAudience = "SPECIFIC_USERS",
                targetUserIds = listOf(cleanPhone),
                notificationType = "PASSWORD_RESET",
                timestamp = now,
                dedupKey = "PWD_RESET_${cleanPhone}_$now"
            )
            vm.db.collection("notifications").document(notifId).set(userNotif)
                .addOnSuccessListener {
                    vm.mainViewModel.triggerNotification("✅ تم إصدار كلمة المرور المؤقتة ($updatedCount سجل): $issuedTemp")
                }
                .addOnFailureListener { err ->
                    SafeLog.error("SettingsRecovery", "Failed sending password reset notif", err)
                    vm.mainViewModel.triggerNotification("⚠️ تم إصدار كلمة المرور المؤقتة: $issuedTemp (تعذر حفظ الإشعار: ${err.localizedMessage ?: "خطأ"})")
                }
            onResult?.invoke(true, issuedTemp)
        }
    }

    fun requestPasswordRecoveryForStore(name: String, phone: String, password: String) {
        val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
        vm.mainViewModel.setPasswordRecoveryWaitingPhone(cleanPhone)
        vm.mainViewModel.requestPasswordRecovery(cleanPhone, name, "STORE")
    }

    fun requestPasswordRecoveryForProperty(title: String, phone: String, password: String) {
        val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
        vm.mainViewModel.setPasswordRecoveryWaitingPhone(cleanPhone)
        vm.mainViewModel.requestPasswordRecovery(cleanPhone, title, "PROPERTY")
    }

    fun requestPasswordRecoveryGeneral(accountName: String, phone: String, accountType: String, currentPassword: String) {
        val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
        vm.mainViewModel.setPasswordRecoveryWaitingPhone(cleanPhone)
        vm.mainViewModel.requestPasswordRecovery(cleanPhone, accountName, accountType)
    }

    fun wipeAllDatabaseData(password: String): Boolean {
        return if (vm.mainViewModel.verifyAdminOrOwnerPassword(password)) {
            val collections = listOf(
                "categories", "providers", "pending_providers", "banners", "settings", "reports",
                "bookings", "notifications", "chat_channels", "cities", "stores", "medical",
                "restaurants", AppConstants.COL_JOBS, "job_applications", "properties", "products", "reviews"
            )
            collections.forEach { col ->
                vm.db.collection(col).limit(300).get().addOnSuccessListener { snapshot ->
                    snapshot.documents.forEach { doc -> doc.reference.delete() }
                }
            }
            vm.mainViewModel.triggerNotification("💥 تم مسح كامل قاعدة البيانات المحددة بنجاح وإعادتها إلى الصفر!")
            true
        } else {
            vm.mainViewModel.triggerNotification("❌ كلمة المرور غير صحيحة! فشل تطهير البيانات.")
            false
        }
    }

    fun wipeSelectedDatabaseData(password: String, selectedCollections: List<String>): Boolean {
        return if (vm.mainViewModel.verifyAdminOrOwnerPassword(password)) {
            selectedCollections.forEach { col ->
                vm.db.collection(col).limit(300).get().addOnSuccessListener { snapshot ->
                    snapshot.documents.forEach { doc ->
                        doc.reference.delete()
                    }
                }
            }
            vm.mainViewModel.triggerNotification("🧹 تم مسح الفئات المحددة وإعادتها إلى الصفر بنجاح!")
            true
        } else {
            vm.mainViewModel.triggerNotification("❌ كلمة المرور غير صحيحة! فشل تطهير البيانات.")
            false
        }
    }

    fun wipeAllMockAndTemporaryData() {
        if (!isAdminAuthorized()) {
            vm.mainViewModel.triggerNotification("⛔ غير مصرح: تنظيف البيانات متاح للإدارة فقط")
            return
        }
        vm.viewModelScope.launch {
            try {
                val mockPrefixes = listOf("mock_", "test_", "demo_", "temp_", "sample_")
                fun isMockDoc(doc: DocumentSnapshot): Boolean {
                    val idLower = doc.id.lowercase()
                    val isFlagged = doc.getBoolean("isMock") == true ||
                        doc.getBoolean("isTest") == true ||
                        doc.getBoolean("isTemporary") == true
                    val hasPrefix = mockPrefixes.any { idLower.startsWith(it) }
                    return isFlagged || hasPrefix
                }

                for (col in listOf("notifications", "chat_channels", "reports", "bookings", "providers")) {
                    vm.db.collection(col).whereEqualTo("isMock", true).limit(300).get().addOnSuccessListener { snapshot ->
                        snapshot?.documents?.forEach { doc ->
                            if (isMockDoc(doc)) doc.reference.delete()
                        }
                    }
                    vm.db.collection(col).whereEqualTo("isTest", true).limit(300).get().addOnSuccessListener { snapshot ->
                        snapshot?.documents?.forEach { doc ->
                            if (isMockDoc(doc)) doc.reference.delete()
                        }
                    }
                }
                vm.db.collection("admin_audit_logs").add(
                    mapOf(
                        "action" to "WIPE_MOCK_DATA",
                        "performedBy" to vm.mainViewModel.adminViewModel.adminRole.value,
                        "details" to "تنظيف البيانات التجريبية والوهمية",
                        "timestamp" to System.currentTimeMillis()
                    )
                )
                vm.mainViewModel.triggerNotification("🧹 تم تنظيف البيانات التجريبية والوهمية فقط مع تسجيل العملية في سجل التدقيق!")
            } catch (e: Exception) {
                SafeLog.error("SettingsViewModel", "Error wiping mock data", e)
                vm.mainViewModel.triggerNotification("❌ حدث خطأ أثناء عملية التنظيف")
            }
        }
    }

    fun autoCleanupData(daysToKeep: Int = 30) {
        if (!isSupervisorAuthorized()) return
        vm.viewModelScope.launch {
            try {
                val safeDays = daysToKeep.coerceAtLeast(1)
                val cutoffTime = System.currentTimeMillis() - (safeDays * 24L * 60L * 60L * 1000L)
                vm.db.collection("notifications").whereLessThan("timestamp", cutoffTime).limit(300).get()
                    .addOnSuccessListener { snapshot ->
                        snapshot?.documents?.chunked(450)?.forEach { chunk ->
                            val batch = vm.db.batch()
                            chunk.forEach { doc -> batch.delete(doc.reference) }
                            batch.commit().addOnFailureListener { err ->
                                SafeLog.warn("SettingsViewModel", "autoCleanupData batch delete failed: ${err.message}", err)
                            }
                        }
                    }
                    .addOnFailureListener { err ->
                        SafeLog.warn("SettingsViewModel", "autoCleanupData query failed: ${err.message}", err)
                    }
            } catch (e: Exception) {
                SafeLog.error("SettingsViewModel", "Error in autoCleanupData", e)
            }
        }
    }

    fun scheduleAutoCleanup(days: Int = 30) {
        val ctx = vm.appContext ?: MyApplication.instance
        if (ctx != null) {
            try {
                val constraints = androidx.work.Constraints.Builder()
                    .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                    .build()
                val request = PeriodicWorkRequestBuilder<AutoCleanupWorker>(24, TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .setInputData(workDataOf(AutoCleanupWorker.KEY_DAYS_TO_KEEP to days.coerceAtLeast(1)))
                    .build()
                WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                    AutoCleanupWorker.UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            } catch (e: Exception) {
                SafeLog.error("SettingsViewModel", "Failed to schedule AutoCleanupWorker", e)
                autoCleanupData(days)
            }
        } else {
            autoCleanupData(days)
        }
    }
}
