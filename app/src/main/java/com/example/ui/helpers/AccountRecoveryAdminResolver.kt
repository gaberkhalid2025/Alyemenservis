package com.example.ui.helpers

import com.example.data.NotificationEntity
import com.example.data.isValid
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

internal fun resolvePasswordResetByAdminImpl(
    db: FirebaseFirestore,
    recoveryScope: CoroutineScope,
    phone: String,
    newPassword: String,
    onResult: (Boolean) -> Unit
) {
    val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
    val trimmedNewPass = newPassword.trim()
    if (cleanPhone.isBlank() || cleanPhone.length < 7 || trimmedNewPass.isBlank()) {
        onResult(false)
        return
    }
    recoveryScope.launch {
        try {
            val success = kotlinx.coroutines.withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                val hashedPassword = com.example.utils.PasswordHasher.hash(trimmedNewPass)
                // استخدام encryptCrossDevice ليتمكن جهاز المستخدم من فك تشفير كلمة المرور المؤقتة بأمان
                val encryptedDisplayPassword = com.example.utils.SecurityCryptoUtils.encryptCrossDevice(trimmedNewPass)
                val updates = mapOf(
                    "id" to cleanPhone,
                    "phone" to cleanPhone,
                    "status" to "RESOLVED",
                    "newPassword" to encryptedDisplayPassword,
                    "passwordHash" to hashedPassword,
                    "resolvedAt" to now,
                    "timestamp" to now
                )
                withTimeoutOrNull(8_000L) {
                    db.collection("password_recovery_requests").document(cleanPhone)
                        .set(updates, com.google.firebase.firestore.SetOptions.merge()).await()
                }
                withTimeoutOrNull(8_000L) {
                    runCatching {
                        db.collection("password_resets").document(cleanPhone).set(
                            mapOf(
                                "id" to cleanPhone,
                                "phone" to cleanPhone,
                                "status" to "RESOLVED",
                                "newPassword" to encryptedDisplayPassword,
                                "tempPassword" to hashedPassword,
                                "passwordHash" to hashedPassword,
                                "resolvedAt" to now,
                                "timestamp" to now
                            ),
                            com.google.firebase.firestore.SetOptions.merge()
                        ).await()
                    }
                }

                val passUpdate = mapOf(
                    "password" to "",
                    "passwordHash" to hashedPassword,
                    "updatedAt" to now
                )
                val phoneQueries = listOf(
                    cleanPhone,
                    "0$cleanPhone",
                    "+967$cleanPhone",
                    "967$cleanPhone",
                    "00967$cleanPhone"
                ).distinct()
                val collections = listOf("providers", "stores", "properties", "jobs", "users", "registered_users", "join_requests", "pending_providers")

                val safeQueries = phoneQueries.take(10)
                // Also resolve any retry-created timestamped recovery docs in both recovery collections
                for (recCol in listOf("password_recovery_requests", "password_resets")) {
                    withTimeoutOrNull(6_000L) {
                        runCatching {
                            val reqSnaps = db.collection(recCol)
                                .whereIn("phone", safeQueries)
                                .get()
                                .await()
                            for (doc in reqSnaps.documents) {
                                if (doc.id != cleanPhone) {
                                    withTimeoutOrNull(5_000L) {
                                        runCatching {
                                            doc.reference.set(updates + ("id" to doc.id), com.google.firebase.firestore.SetOptions.merge()).await()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                var updatedAnyAccount = false
                val touchedCollections = mutableSetOf<String>()
                for (col in collections) {
                    val snaps = withTimeoutOrNull(6_000L) {
                        runCatching {
                            db.collection(col).whereIn("phone", safeQueries).get().await()
                        }.getOrNull()
                    }
                    if (snaps != null) {
                        for (doc in snaps.documents) {
                            val res = withTimeoutOrNull(6_000L) {
                                runCatching {
                                    doc.reference.update(passUpdate).await()
                                }
                            }
                            if (res?.isSuccess == true) {
                                updatedAnyAccount = true
                                touchedCollections.add(col)
                            }
                        }
                    }
                    if (col in listOf("users", "registered_users")) {
                        for (docId in listOf(cleanPhone, "usr_$cleanPhone", "user_$cleanPhone")) {
                            withTimeoutOrNull(6_000L) {
                                runCatching {
                                    val docRef = db.collection(col).document(docId)
                                    val snap = docRef.get().await()
                                    if (snap.exists()) {
                                        docRef.update(passUpdate).await()
                                        updatedAnyAccount = true
                                        touchedCollections.add(col)
                                    }
                                }
                            }
                        }
                    }
                }

                val authSyncRes = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                    com.example.utils.TrustedBackendClient.resetUserPassword(cleanPhone, trimmedNewPass)
                }
                val authSynced = authSyncRes?.isSuccess == true
                if (!authSynced) {
                    com.example.utils.SafeLog.warn(
                        "AccountRecovery",
                        "TrustedBackendClient.resetUserPassword did not sync for $cleanPhone: ${authSyncRes?.exceptionOrNull()?.message ?: "timeout"}"
                    )
                }

                for (col in touchedCollections) {
                    runCatching {
                        com.example.data.sync.FirestoreDeltaSyncManager.bumpVersionForCollection(db, col)
                    }
                }

                // Log sensitive admin operation in activity_logs
                runCatching {
                    val logId = db.collection("activity_logs").document().id
                    val log = com.example.data.ActivityLogEntity(
                        id = logId,
                        action = "🔑 إعادة تعيين كلمة المرور برقم الهاتف: $cleanPhone بواسطة الإدارة",
                        timestamp = now
                    )
                    db.collection("activity_logs").document(logId).set(log)
                }

                runCatching {
                    val notifId = "PWD_RESOLVE_$cleanPhone"
                    val notif = NotificationEntity(
                        id = notifId,
                        title = "🔑 تم إعادة تعيين كلمة المرور",
                        message = "تم إعادة تعيين كلمة مرور حسابك بنجاح من قبل الإدارة.",
                        customerPhone = cleanPhone,
                        targetType = "USER",
                        targetValue = cleanPhone,
                        notificationType = "SYSTEM",
                        timestamp = now,
                        dedupKey = "PWD_RESOLVE_$cleanPhone"
                    )
                    if (notif.isValid()) db.collection("notifications").document(notifId).set(notif)
                }
                updatedAnyAccount || authSynced
            }
            onResult(success)
        } catch (e: Exception) {
            onResult(false)
        }
    }
}
