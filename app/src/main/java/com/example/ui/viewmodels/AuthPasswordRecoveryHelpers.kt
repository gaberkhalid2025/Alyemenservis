package com.example.ui.viewmodels

import com.example.data.ActivityLogEntity
import com.example.domain.usecases.ValidatePhoneUseCase
import com.example.utils.SecureHasher
import com.example.utils.SecurityCryptoUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import androidx.lifecycle.viewModelScope

private fun decryptRecoveryTempPassword(rawPass: String): String {
    return when {
        rawPass.isEmpty() -> ""
        rawPass.startsWith("gcm3:") || rawPass.startsWith("gcm2:") || rawPass.startsWith("gcmx:") ->
            SecurityCryptoUtils.decryptCrossDevice(rawPass)
        rawPass.startsWith("gcm:") || rawPass.startsWith("enc::") ->
            SecurityCryptoUtils.decrypt(rawPass).ifBlank {
                SecurityCryptoUtils.decryptCrossDevice(rawPass)
            }
        SecureHasher.isValidHash(rawPass) -> ""
        else -> rawPass
    }
}

internal fun AuthViewModel.submitPasswordRecoveryRequestHelper(
    phone: String,
    channel: String,
    note: String,
    onComplete: (Boolean) -> Unit = {}
) {
    val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
    if (cleanPhone.length < 7) {
        onComplete(false)
        return
    }
    val currentTime = System.currentTimeMillis()
    val currentUid = FirebaseAuth.getInstance().currentUser?.uid ?: ""

    val resetRequest = mapOf(
        "id" to cleanPhone,
        "uid" to currentUid,
        "phone" to cleanPhone,
        "channel" to channel,
        "note" to note,
        "status" to "PENDING",
        "newPassword" to "",
        "passwordHash" to "",
        "createdAt" to currentTime,
        "requestedAt" to currentTime,
        "timestamp" to currentTime
    )
    fun sendAdminRecoveryNotif(savedDocId: String) {
        val adminNotifId = "PWD_RESET_ADMIN_$savedDocId"
        val adminNotif = mapOf(
            "id" to adminNotifId,
            "title" to "🔑 طلب استعادة حساب جديد",
            "message" to "ورد طلب استعادة حساب للرقم: $cleanPhone عبر قناة $channel".take(500),
            "targetType" to "ADMIN_ONLY",
            "targetValue" to "ADMIN",
            "targetAudience" to "ADMIN_ONLY",
            "notificationType" to "PASSWORD_RECOVERY",
            "senderId" to currentUid,
            "isRead" to false,
            "fcmSent" to false,
            "timestamp" to currentTime,
            "createdAt" to currentTime,
            "dedupKey" to "PWD_RESET_$cleanPhone"
        )
        db.collection("notifications").document(adminNotifId).set(adminNotif)
            .addOnFailureListener { ne ->
                com.example.utils.SafeLog.warnHandled("AuthRecoveryHelper", ne)
            }
    }

    db.collection("password_resets").document(cleanPhone).set(resetRequest)
        .addOnFailureListener {
            val retryResetId = "${cleanPhone}_$currentTime"
            db.collection("password_resets").document(retryResetId).set(resetRequest + ("id" to retryResetId))
        }

    val adminRecoveryRequest = mapOf(
        "id" to cleanPhone,
        "uid" to currentUid,
        "phone" to cleanPhone,
        "name" to "طلب استعادة ($cleanPhone)",
        "accountType" to "مسترجع",
        "status" to "PENDING",
        "createdAt" to currentTime,
        "requestedAt" to currentTime,
        "timestamp" to currentTime,
        "newPassword" to "",
        "passwordHash" to "",
        "adminNotes" to "القناة: $channel | ملاحظة: $note".take(500)
    )
    db.collection("password_recovery_requests").document(cleanPhone)
        .set(adminRecoveryRequest)
        .addOnSuccessListener {
            sendAdminRecoveryNotif(cleanPhone)
            onComplete(true)
        }
        .addOnFailureListener { firstErr ->
            val retryId = "${cleanPhone}_$currentTime"
            com.example.utils.SafeLog.warnHandled("AuthRecoveryHelper", firstErr)
            db.collection("password_recovery_requests").document(retryId)
                .set(adminRecoveryRequest + ("id" to retryId))
                .addOnSuccessListener {
                    sendAdminRecoveryNotif(retryId)
                    onComplete(true)
                }
                .addOnFailureListener { secondErr ->
                    com.example.utils.SafeLog.warnHandled("AuthRecoveryHelper", secondErr)
                    onComplete(false)
                }
        }
}

internal fun AuthViewModel.listenToPasswordRecoveryStatusHelper(phone: String) {
    passwordRecoveryStatusListener?.remove()
    val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
    if (cleanPhone.length < 7) return
    passwordRecoveryStatusListener = db.collection("password_recovery_requests")
        .whereEqualTo("phone", cleanPhone)
        .limit(10)
        .addSnapshotListener { snapshot, e ->
            if (e != null) {
                com.example.utils.SafeLog.warnHandled("AuthRecoveryHelper", e)
                return@addSnapshotListener
            }
            if (snapshot != null && !snapshot.isEmpty) {
                val doc = snapshot.documents
                    .sortedWith(
                        compareByDescending<DocumentSnapshot> {
                            maxOf(
                                it.getLong("resolvedAt") ?: 0L,
                                it.getLong("timestamp") ?: 0L,
                                it.getLong("createdAt") ?: 0L
                            )
                        }.thenByDescending {
                            val st = it.getString("status")?.uppercase().orEmpty()
                            if (st == "RESOLVED" || st == "APPROVED") 1 else 0
                        }
                    ).firstOrNull()
                if (doc != null) {
                    val status = doc.getString("status") ?: "PENDING"
                    val rawPass = (doc.getString("newPassword") ?: doc.getString("tempPassword") ?: "").trim()
                    val temp = decryptRecoveryTempPassword(rawPass)
                    _passwordRecoveryStatus.value = AuthViewModel.PasswordRecoveryStatus(status, temp)
                }
            }
        }
}

internal fun AuthViewModel.observePasswordRecoveryStatusHelper(
    phone: String,
    onUpdate: (status: String, newPassword: String, accountName: String, accountType: String) -> Unit
): ListenerRegistration? {
    if (phone.isBlank()) return null
    val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
    if (cleanPhone.length < 7) return null
    return try {
        db.collection("password_recovery_requests")
            .whereEqualTo("phone", cleanPhone)
            .limit(10)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    com.example.utils.SafeLog.warnHandled("AuthRecoveryHelper", e)
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.isEmpty) {
                    val doc = snapshot.documents
                        .sortedWith(
                            compareByDescending<DocumentSnapshot> {
                                maxOf(
                                    it.getLong("resolvedAt") ?: 0L,
                                    it.getLong("timestamp") ?: 0L,
                                    it.getLong("createdAt") ?: 0L
                                )
                            }.thenByDescending {
                                val st = it.getString("status")?.uppercase().orEmpty()
                                if (st == "RESOLVED" || st == "APPROVED") 1 else 0
                            }
                        ).firstOrNull()
                    if (doc != null) {
                        val status = doc.getString("status") ?: "PENDING"
                        val rawPass = (doc.getString("newPassword") ?: doc.getString("tempPassword") ?: "").trim()
                        val newPassword = decryptRecoveryTempPassword(rawPass)
                        val accountName = doc.getString("name") ?: "صاحب الحساب"
                        val accountType = doc.getString("accountType") ?: "حساب معتمد"
                        onUpdate(status, newPassword, accountName, accountType)
                    }
                }
            }
    } catch (e: Exception) {
        com.example.utils.SafeLog.warnHandled("AuthRecoveryHelper", e)
        null
    }
}

internal fun AuthViewModel.requestPasswordRecoveryHelper(
    phone: String,
    name: String,
    accountType: String
) {
    viewModelScope.launch {
        try {
            val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
            if (cleanPhone.length < 7) {
                triggerToast("❌ رقم الهاتف غير صالح")
                return@launch
            }
            val currentTime = System.currentTimeMillis()
            val currentUid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
            val requestData = mapOf(
                "id" to cleanPhone,
                "uid" to currentUid,
                "phone" to cleanPhone,
                "name" to name.ifBlank { "صاحب الحساب ($cleanPhone)" },
                "accountType" to accountType,
                "status" to "PENDING",
                "createdAt" to currentTime,
                "requestedAt" to currentTime,
                "timestamp" to currentTime,
                "newPassword" to "",
                "passwordHash" to "",
                "adminNotes" to ""
            )

            val savedDocId = try {
                withTimeoutOrNull(10_000L) {
                    db.collection("password_recovery_requests")
                        .document(cleanPhone)
                        .set(requestData)
                        .await()
                    true
                } ?: throw IllegalStateException("انتهت مهلة الاتصال بالخادم")
                cleanPhone
            } catch (firstErr: Exception) {
                val retryId = "${cleanPhone}_$currentTime"
                com.example.utils.SafeLog.warnHandled("AuthRecoveryHelper", firstErr)
                withTimeoutOrNull(10_000L) {
                    db.collection("password_recovery_requests")
                        .document(retryId)
                        .set(requestData + ("id" to retryId))
                        .await()
                    true
                } ?: throw IllegalStateException("انتهت مهلة إرسال طلب الاستعادة")
                retryId
            }

            withTimeoutOrNull(6_000L) {
                runCatching {
                    db.collection("password_resets").document(savedDocId).set(
                        mapOf(
                            "id" to savedDocId,
                            "uid" to currentUid,
                            "phone" to cleanPhone,
                            "status" to "PENDING",
                            "newPassword" to "",
                            "passwordHash" to "",
                            "createdAt" to currentTime,
                            "requestedAt" to currentTime,
                            "timestamp" to currentTime
                        )
                    ).await()
                }
            }

            val notifDocId = "PWD_RESET_NOTIF_$savedDocId"
            val adminNotif = mapOf(
                "id" to notifDocId,
                "title" to "🔑 طلب استعادة كلمة مرور ($name)".take(140),
                "message" to "ورد طلب استعادة وتعيين كلمة مرور للحساب: $name ($accountType) - الهاتف: $cleanPhone".take(500),
                "targetType" to "ADMIN_ONLY",
                "targetValue" to "ADMIN",
                "targetAudience" to "ADMIN_ONLY",
                "notificationType" to "PASSWORD_RECOVERY",
                "senderId" to currentUid,
                "isRead" to false,
                "fcmSent" to false,
                "timestamp" to currentTime,
                "createdAt" to currentTime,
                "dedupKey" to "PWD_RESET_$cleanPhone"
            )
            db.collection("notifications").document(notifDocId).set(adminNotif)
                .addOnFailureListener { ne ->
                    com.example.utils.SafeLog.warnHandled("AuthRecoveryHelper", ne)
                }

            if (currentUid.isNotBlank()) {
                val logId = db.collection("activity_logs").document().id
                val log = ActivityLogEntity(
                    id = logId,
                    action = "🔑 طلب استعادة كلمة المرور للحساب: $name ($cleanPhone - $accountType)",
                    timestamp = currentTime
                )
                db.collection("activity_logs").document(logId).set(log)
                    .addOnFailureListener { le ->
                        com.example.utils.SafeLog.warnHandled("AuthRecoveryHelper", le)
                    }
            }

            triggerToast("✅ تم إرسال طلبك للإدارة. سيتم مراجعته والتواصل معك قريباً")
        } catch (e: Exception) {
            triggerToast("❌ فشل إرسال الطلب: ${e.message}")
        }
    }
}
