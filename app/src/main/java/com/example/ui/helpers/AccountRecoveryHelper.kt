package com.example.ui.helpers
import com.example.data.isValid

import android.content.Context
import com.example.ui.*
import com.example.data.JobEntity
import com.example.data.NotificationEntity
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.MainViewModel.RestoreAccountMatch
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Helper class for searching accounts and managing password recovery / reset operations.
 */
class AccountRecoveryHelper(
    private val db: FirebaseFirestore,
    private val preferenceHelper: AppPreferenceHelper
) {

    private val recoveryScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun clear() {
        recoveryScope.coroutineContext.cancelChildren()
    }

    private fun maskDisplayName(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.length <= 2) return "***"
        return trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }.joinToString(" ") { part ->
            if (part.length <= 1) "*" else "${part.first()}${"*".repeat((part.length - 1).coerceIn(2, 4))}"
        }
    }

    fun searchAllAccountsForRestore(cleanPhone: String, onResult: (List<RestoreAccountMatch>) -> Unit) {
        val normalizedPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(cleanPhone).filter { it.isDigit() }
        if (normalizedPhone.isBlank() || normalizedPhone.length < 7) {
            onResult(emptyList())
            return
        }
        val phoneVariants = listOf(
            normalizedPhone,
            cleanPhone.trim(),
            "0$normalizedPhone",
            "+967$normalizedPhone",
            "967$normalizedPhone",
            "00967$normalizedPhone"
        ).filter { it.isNotBlank() }.distinct()

        val safeVariants = phoneVariants.take(10)

        recoveryScope.launch {
            try {
                val matches = supervisorScope {
                    val providerDef = async(Dispatchers.IO) {
                        withTimeoutOrNull(6_000L) {
                            runCatching {
                                val snap = db.collection("providers").whereIn("phone", safeVariants).limit(5).get().await()
                                val candidates = snap.documents.mapNotNull { doc ->
                                    doc.toObject(ProviderEntity::class.java)?.let { entity ->
                                        if (entity.id.isBlank()) entity.copy(id = doc.id) else entity
                                    }
                                }
                                val chosen = candidates.firstOrNull { !it.isDeleted } ?: candidates.firstOrNull()
                                if (chosen != null) {
                                    RestoreAccountMatch(
                                        type = "PROVIDER",
                                        name = maskDisplayName(chosen.name.ifBlank { "مزود خدمة" }),
                                        provider = chosen
                                    )
                                } else null
                            }.getOrNull()
                        }
                    }
                    val storeDef = async(Dispatchers.IO) {
                        withTimeoutOrNull(6_000L) {
                            runCatching {
                                val snap = db.collection("stores").whereIn("phone", safeVariants).limit(5).get().await()
                                val candidates = snap.documents.mapNotNull { doc ->
                                    doc.toObject(StoreEntity::class.java)?.let { entity ->
                                        if (entity.id.isBlank()) entity.copy(id = doc.id) else entity
                                    }
                                }
                                val chosen = candidates.firstOrNull { !it.isDeleted } ?: candidates.firstOrNull()
                                if (chosen != null) {
                                    val sec = chosen.sectionId.lowercase().trim()
                                    val resolvedType = when {
                                        sec == "malls" || sec.startsWith("mall") || chosen.categoryId.contains("مول") -> "MALL"
                                        sec == "restaurants" || sec.startsWith("restaurant") -> "RESTAURANT"
                                        sec == "medical" || sec.startsWith("medical") -> "MEDICAL"
                                        else -> "STORE"
                                    }
                                    RestoreAccountMatch(
                                        type = resolvedType,
                                        name = maskDisplayName(chosen.name.ifBlank { "متجر معتمد" }),
                                        store = chosen
                                    )
                                } else null
                            }.getOrNull()
                        }
                    }
                    val propDef = async(Dispatchers.IO) {
                        withTimeoutOrNull(6_000L) {
                            runCatching {
                                val snap = db.collection("properties").whereIn("phone", safeVariants).limit(5).get().await()
                                val candidates = snap.documents.mapNotNull { doc ->
                                    doc.toObject(PropertyEntity::class.java)?.let { entity ->
                                        if (entity.id.isBlank()) entity.copy(id = doc.id) else entity
                                    }
                                }
                                val chosen = candidates.firstOrNull { !it.isDeleted } ?: candidates.firstOrNull()
                                if (chosen != null) {
                                    RestoreAccountMatch(
                                        type = "PROPERTY",
                                        name = maskDisplayName(chosen.title.ifBlank { "مكتب عقارات" }),
                                        property = chosen
                                    )
                                } else null
                            }.getOrNull()
                        }
                    }
                    val jobDef = async(Dispatchers.IO) {
                        withTimeoutOrNull(6_000L) {
                            runCatching {
                                val snap = db.collection("jobs").whereIn("phone", safeVariants).limit(5).get().await()
                                val candidates = snap.documents.mapNotNull { doc ->
                                    doc.toObject(JobEntity::class.java)?.let { entity ->
                                        if (entity.id.isBlank()) entity.copy(id = doc.id) else entity
                                    }
                                }
                                val chosen = candidates.firstOrNull { !it.isDeleted } ?: candidates.firstOrNull()
                                if (chosen != null) {
                                    val jName = chosen.title.ifBlank { chosen.companyName }.ifBlank { "معلن وظائف" }
                                    RestoreAccountMatch("JOB", maskDisplayName(jName), job = chosen)
                                } else null
                            }.getOrNull()
                        }
                    }
                    val userDef = async(Dispatchers.IO) {
                        withTimeoutOrNull(6_000L) {
                            runCatching {
                                val userDoc = runCatching {
                                    db.collection("users").whereIn("phone", safeVariants).limit(1).get().await().documents.firstOrNull()
                                }.getOrNull()
                                    ?: runCatching {
                                        db.collection("registered_users").whereIn("phone", safeVariants).limit(1).get().await().documents.firstOrNull()
                                    }.getOrNull()
                                    ?: runCatching {
                                        db.collection("registered_users").document(normalizedPhone).get().await().takeIf { it.exists() }
                                    }.getOrNull()
                                if (userDoc != null) {
                                    val uName = userDoc.getString("name")?.takeIf { it.isNotBlank() }
                                        ?: userDoc.getString("fullName")?.takeIf { it.isNotBlank() }
                                        ?: "مستخدم مسجل"
                                    RestoreAccountMatch("CLIENT", maskDisplayName(uName))
                                } else null
                            }.getOrNull()
                        }
                    }
                    val joinReqDef = async(Dispatchers.IO) {
                        withTimeoutOrNull(6_000L) {
                            runCatching {
                                val snap = db.collection("join_requests").whereIn("phone", safeVariants).limit(1).get().await()
                                val rDoc = snap.documents.firstOrNull()
                                if (rDoc != null) {
                                    val rName = rDoc.getString("fullName")?.takeIf { it.isNotBlank() }
                                        ?: rDoc.getString("businessName")?.takeIf { it.isNotBlank() }
                                        ?: rDoc.getString("propertyTitle")?.takeIf { it.isNotBlank() }
                                        ?: rDoc.getString("jobTitle")?.takeIf { it.isNotBlank() }
                                        ?: rDoc.getString("name")?.takeIf { it.isNotBlank() }
                                        ?: "حساب مسجل"
                                    val rType = rDoc.getString("type")?.takeIf { it.isNotBlank() } ?: "CLIENT"
                                    RestoreAccountMatch(rType, maskDisplayName(rName))
                                } else null
                            }.getOrNull()
                        }
                    }

                    val results = awaitAll(providerDef, storeDef, propDef, jobDef, userDef, joinReqDef).filterNotNull()
                    results.distinctBy { "${it.type}_${it.provider?.id}_${it.store?.id}_${it.property?.id}_${it.name}" }
                }
                onResult(matches)
            } catch (e: Exception) {
                onResult(emptyList())
            }
        }
    }

    fun searchAccountForRestore(cleanPhone: String, onResult: (RestoreAccountMatch?) -> Unit) {
        searchAllAccountsForRestore(cleanPhone) { list ->
            onResult(list.firstOrNull())
        }
    }

    fun verifyRestorePassword(cleanPhone: String, accountType: String, passwordInput: String, onResult: (Boolean) -> Unit) {
        val trimmedInput = passwordInput.trim()
        val normalizedPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(cleanPhone).filter { it.isDigit() }
        if (trimmedInput.isBlank() || normalizedPhone.isBlank() || normalizedPhone.length < 7) {
            onResult(false)
            return
        }
        val primaryCols = when (accountType.uppercase().trim()) {
            "PROVIDER" -> listOf("providers")
            "STORE", "MALL", "RESTAURANT", "MEDICAL" -> listOf("stores")
            "PROPERTY" -> listOf("properties")
            "JOB" -> listOf("jobs")
            "CLIENT", "USER" -> listOf("users", "registered_users")
            else -> listOf("join_requests", "users", "registered_users")
        }
        recoveryScope.launch {
            try {
                val isVerified = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    val candidateCols = (primaryCols + listOf(
                        "registered_users",
                        "users",
                        "providers",
                        "stores",
                        "properties",
                        "jobs",
                        "join_requests",
                        "pending_providers"
                    )).distinct()
                    val phoneVariants = listOf(
                        normalizedPhone,
                        cleanPhone.trim(),
                        "0$normalizedPhone",
                        "+967$normalizedPhone",
                        "967$normalizedPhone",
                        "00967$normalizedPhone"
                    ).filter { it.isNotBlank() }.distinct()

                    var foundAnyStoredCredentialInPrimary = false

                    val safeVariants = phoneVariants.take(10)
                    for (col in candidateCols) {
                        // إذا وُجدت كلمة مرور في المجموعة الأساسية للكيان ولم تتطابق، نرفض الرجوع إلى مجموعات ثانوية قديمة
                        if (col !in primaryCols && foundAnyStoredCredentialInPrimary) {
                            continue
                        }
                        val snap = withTimeoutOrNull(6_000L) {
                            runCatching {
                                db.collection(col).whereIn("phone", safeVariants).get().await()
                            }.getOrNull()
                        }
                        val docs = snap?.documents.orEmpty().toMutableList()
                        if (col in listOf("users", "registered_users")) {
                            for (docId in listOf(normalizedPhone, "usr_$normalizedPhone", "user_$normalizedPhone")) {
                                withTimeoutOrNull(4_000L) {
                                    runCatching {
                                        val directDoc = db.collection(col).document(docId).get().await()
                                        if (directDoc.exists() && docs.none { it.id == directDoc.id }) {
                                            docs.add(directDoc)
                                        }
                                    }
                                }
                            }
                        }
                        for (doc in docs) {
                            val hashFieldVal = doc.getString("passwordHash")?.trim().orEmpty()
                            val passFieldVal = doc.getString("password")?.trim().orEmpty()
                            val storedHash = hashFieldVal.ifBlank { passFieldVal }
                            val fieldUsed = if (hashFieldVal.isNotBlank()) "passwordHash" else "password"

                            if (storedHash.isNotBlank()) {
                                if (col in primaryCols) {
                                    foundAnyStoredCredentialInPrimary = true
                                }
                                val matched = com.example.utils.PasswordHasher.verifyPassword(trimmedInput, storedHash) ||
                                    com.example.utils.SecurityCryptoUtils.verifyAdminPassword(trimmedInput, storedHash) ||
                                    com.example.utils.SecureAdminStorage.verifyAndMigrate(
                                        docRef = doc.reference,
                                        inputPassword = trimmedInput,
                                        storedPassOrHash = storedHash,
                                        fieldName = fieldUsed
                                    )
                                if (matched) return@withContext true
                            }
                        }
                    }

                    // التحقق الاحتياطي من طلبات استعادة كلمة المرور المعتمدة (بما في ذلك الوثائق المؤرخة)
                    for (resetCol in listOf("password_recovery_requests", "password_resets")) {
                        val candidateDocs = mutableListOf<com.google.firebase.firestore.DocumentSnapshot>()
                        withTimeoutOrNull(5_000L) {
                            runCatching {
                                val direct = db.collection(resetCol).document(normalizedPhone).get().await()
                                if (direct.exists()) candidateDocs.add(direct)
                            }
                        }
                        withTimeoutOrNull(5_000L) {
                            runCatching {
                                val queried = db.collection(resetCol).whereIn("phone", safeVariants).get().await()
                                for (d in queried.documents) {
                                    if (candidateDocs.none { it.id == d.id }) candidateDocs.add(d)
                                }
                            }
                        }
                        val resetDoc = candidateDocs
                            .filter { it.getString("status")?.uppercase()?.trim() in listOf("RESOLVED", "APPROVED", "ACCEPTED") }
                            .maxByOrNull { maxOf(it.getLong("resolvedAt") ?: 0L, it.getLong("timestamp") ?: 0L, it.getLong("createdAt") ?: 0L) }
                        if (resetDoc != null) {
                            val resetHash = resetDoc.getString("passwordHash")?.trim().orEmpty()
                                .ifBlank { resetDoc.getString("tempPassword")?.trim().orEmpty() }
                            val rawNewPass = resetDoc.getString("newPassword")?.trim().orEmpty()
                            val decryptedNewPass = if (com.example.utils.SecurityCryptoUtils.isEncryptedPayload(rawNewPass)) {
                                com.example.utils.SecurityCryptoUtils.decryptCrossDevice(rawNewPass)
                            } else if (!com.example.utils.SecureHasher.isValidHash(rawNewPass)) {
                                rawNewPass
                            } else ""

                            val resetMatched = (resetHash.isNotBlank() && (
                                    com.example.utils.PasswordHasher.verifyPassword(trimmedInput, resetHash) ||
                                    com.example.utils.SecurityCryptoUtils.verifyAdminPassword(trimmedInput, resetHash)
                                )) || (decryptedNewPass.isNotBlank() && trimmedInput == decryptedNewPass)

                            if (resetMatched) {
                                val finalHash = if (com.example.utils.SecureHasher.isValidHash(resetHash)) {
                                    resetHash
                                } else {
                                    com.example.utils.PasswordHasher.hash(trimmedInput)
                                }
                                // مزامنة التجزئة الجديدة مع المجموعات الأساسية ومسح كلمة المرور المؤقتة المعروضة بعد التأكد من نجاح التحديث
                                var updatedAny = false
                                for (col in primaryCols) {
                                    runCatching {
                                        val s = db.collection(col).whereIn("phone", safeVariants).get().await()
                                        for (d in s.documents) {
                                            d.reference.update(mapOf("password" to "", "passwordHash" to finalHash)).await()
                                            updatedAny = true
                                        }
                                    }
                                }
                                if (updatedAny) {
                                    runCatching {
                                        resetDoc.reference.update("newPassword", "")
                                    }
                                }
                                return@withContext true
                            }
                        }
                    }
                    false
                }
                onResult(isVerified)
            } catch (e: Exception) {
                onResult(false)
            }
        }
    }

    fun requestPasswordReset(
        context: Context,
        phone: String,
        name: String,
        accountType: String,
        onPasswordWaitingPhoneSet: (String) -> Unit,
        triggerNotification: (String) -> Unit,
        onResult: (Boolean) -> Unit,
        channel: String = "IN_APP_CHAT"
    ) {
        val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
        if (cleanPhone.isBlank() || cleanPhone.length < 7) {
            onResult(false)
            return
        }
        val safeName = name.trim().ifBlank { "مستخدم ($cleanPhone)" }
        val safeType = accountType.trim().ifBlank { "USER" }
        val safeChannel = channel.trim().ifBlank { "IN_APP_CHAT" }
        val currentUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
        val now = System.currentTimeMillis()
        val reqData = mapOf(
            "id" to cleanPhone,
            "uid" to currentUid,
            "phone" to cleanPhone,
            "name" to safeName,
            "accountType" to safeType,
            "channel" to safeChannel,
            "status" to "PENDING",
            "createdAt" to now,
            "requestedAt" to now,
            "timestamp" to now,
            "newPassword" to "",
            "passwordHash" to "",
            "adminNotes" to "القناة: $safeChannel"
        )
        fun onRecoverySaved(savedDocId: String) {
            runCatching {
                val resetData = mapOf(
                    "id" to savedDocId,
                    "uid" to currentUid,
                    "phone" to cleanPhone,
                    "channel" to safeChannel,
                    "status" to "PENDING",
                    "newPassword" to "",
                    "passwordHash" to "",
                    "createdAt" to now,
                    "requestedAt" to now,
                    "timestamp" to now
                )
                db.collection("password_resets").document(savedDocId).set(resetData)
                    .addOnFailureListener { e ->
                        android.util.Log.w("AccountRecovery", "password_resets write warning: ${e.message}")
                    }
            }
            onPasswordWaitingPhoneSet(cleanPhone)
            preferenceHelper.setPasswordRecoveryWaitingPhone(context, cleanPhone)
            val notifId = "PWD_NOTIF_$savedDocId"
            val adminNotif = mapOf(
                "id" to notifId,
                "title" to "🔑 طلب استعادة كلمة مرور ($safeName)".take(140),
                "message" to "قدم $safeName ($safeType) ذو الرقم $cleanPhone طلباً لاستعادة وتعيين كلمة المرور عبر قناة ($safeChannel).".take(500),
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
            db.collection("notifications").document(notifId).set(adminNotif)
                .addOnFailureListener { e ->
                    android.util.Log.w("AccountRecovery", "Admin recovery notif failed: ${e.message}")
                }

            if (currentUid.isNotBlank()) {
                val logId = db.collection("activity_logs").document().id
                val log = com.example.data.ActivityLogEntity(
                    id = logId,
                    action = "🔑 طلب استعادة كلمة مرور للحساب: $safeName ($cleanPhone - $safeType) عبر القناة: $safeChannel",
                    timestamp = now
                )
                db.collection("activity_logs").document(logId).set(log)
                    .addOnFailureListener { e ->
                        android.util.Log.w("AccountRecovery", "activity_logs write warning: ${e.message}")
                    }
            }

            triggerNotification("🔑 طلب استعادة كلمة مرور جديد من: $safeName ($cleanPhone)")
            onResult(true)
        }

        db.collection("password_recovery_requests").document(cleanPhone).set(reqData)
            .addOnSuccessListener { onRecoverySaved(cleanPhone) }
            .addOnFailureListener { firstErr ->
                // Existing PENDING doc blocks non-staff overwrite: retry with a unique timestamped doc ID.
                val retryId = "${cleanPhone}_$now"
                val retryData = reqData + ("id" to retryId)
                android.util.Log.w("AccountRecovery", "Initial recovery create failed (${firstErr.message}), retrying as $retryId")
                db.collection("password_recovery_requests").document(retryId).set(retryData)
                    .addOnSuccessListener { onRecoverySaved(retryId) }
                    .addOnFailureListener { secondErr ->
                        android.util.Log.e("AccountRecovery", "Recovery request failed: ${secondErr.message}", secondErr)
                        onResult(false)
                    }
            }
    }

    fun adminResolvePasswordReset(
        @Suppress("UNUSED_PARAMETER") context: Context,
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
                        android.util.Log.w(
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
}
