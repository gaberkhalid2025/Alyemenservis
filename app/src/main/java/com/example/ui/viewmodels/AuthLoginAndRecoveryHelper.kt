package com.example.ui.viewmodels

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.data.ActivityLogEntity
import com.example.data.isValid
import com.example.data.repositories.RegistrationRepositoryImpl
import com.example.domain.entities.RegistrationEntity
import com.example.domain.usecases.ValidatePhoneUseCase
import com.example.utils.PasswordHasher
import com.example.utils.SecureAdminStorage
import com.example.utils.SecureHasher
import com.example.utils.SecurityCryptoUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

internal fun AuthViewModel.registerGuestUserHelper(
    context: Context,
    name: String,
    phone: String,
    residence: String,
    password: String = "",
    confirmPassword: String = password
) {
    cachedAppContext = context.applicationContext
    val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
    val cleanPassword = password.trim()
    val cleanConfirm = confirmPassword.trim()
    if (cleanPhone.length < 7) {
        triggerToast("⚠️ يرجى إدخال رقم هاتف صحيح")
        return
    }
    if (cleanPassword.isBlank()) {
        triggerToast("⚠️ لا يمكن التسجيل بدون كلمة مرور، يرجى إدخال كلمة مرور صريحة لتأمين حسابك")
        return
    }
    if (cleanPassword != cleanConfirm) {
        triggerToast("⚠️ كلمة المرور وتأكيد كلمة المرور غير متطابقين")
        return
    }

    val valResult = SecurityCryptoUtils.validatePasswordPolicy(cleanPassword)
    if (!valResult.first) {
        triggerToast("⚠️ ${valResult.second ?: "يرجى إدخال كلمة مرور قوية لحماية حسابك"}")
        return
    }

    viewModelScope.launch {
        try {
            val client = RegistrationEntity.Client(
                fullName = name.trim(),
                phone = cleanPhone,
                city = residence.trim(),
                rawPassword = cleanPassword
            )

            val repository = RegistrationRepositoryImpl(context)
            val result = repository.registerClient(client)

            if (result.isSuccess) {
                val userId = result.getOrNull() ?: ("usr_" + cleanPhone)

                _currentUserId.value = userId
                _currentUserName.value = name.trim()
                _currentUserPhone.value = cleanPhone
                _currentUserResidence.value = residence.trim()
                _joinRequestPhone.value = cleanPhone

                val sp = context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
                sp.edit().apply {
                    putString("user_id", SecurityCryptoUtils.encrypt(userId))
                    putString("user_name", SecurityCryptoUtils.encrypt(name.trim()))
                    putString("user_phone", SecurityCryptoUtils.encrypt(cleanPhone))
                    putString("user_residence", SecurityCryptoUtils.encrypt(residence.trim()))
                    putString("join_request_phone", "enc::" + SecurityCryptoUtils.encrypt(cleanPhone))
                    commit()
                }

                triggerToast("🎉 أهلاً بك في الدليل $name، تم تسجيل وحماية حسابك آمنياً بنجاح!")
            } else {
                val errorMsg = result.exceptionOrNull()?.localizedMessage ?: "فشل تسجيل حساب العميل"
                triggerToast("❌ $errorMsg")
            }
        } catch (e: Exception) {
            triggerToast("❌ حدث خطأ أثناء التسجيل: ${e.localizedMessage}")
        }
    }
}

internal fun AuthViewModel.loginUserDirectlyHelper(
    context: Context,
    phone: String,
    password: String
) {
    val finalPhone = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
    val cleanPassword = password.trim()
    if (finalPhone.length < 7 || cleanPassword.isBlank()) {
        triggerToast("❌ يرجى إدخال رقم الهاتف وكلمة المرور بشكل صحيح")
        return
    }
    val phoneVariants = listOf(finalPhone, "0$finalPhone", "+967$finalPhone", "967$finalPhone", "00967$finalPhone").distinct()

    viewModelScope.launch {
        try {
            val auth = FirebaseAuth.getInstance()
            val primaryEmail = "user_${finalPhone}@yemen-services.app"
            val legacyEmail = "usr_${finalPhone}@yemen-services.app"
            val altEmail = "${finalPhone}@yemen-services.app"
            val expectedEmails = setOf(primaryEmail, legacyEmail, altEmail)
            val preCurEmail = auth.currentUser?.email.orEmpty()
            if (auth.currentUser == null || auth.currentUser?.isAnonymous == true ||
                expectedEmails.none { it.equals(preCurEmail, ignoreCase = true) }
            ) {
                for (candidateEmail in expectedEmails) {
                    val signedIn = withTimeoutOrNull(5_000L) {
                        runCatching {
                            auth.signInWithEmailAndPassword(candidateEmail, cleanPassword).await()
                            true
                        }.getOrDefault(false)
                    } ?: false
                    if (signedIn) break
                }
            }

            var matchedDoc: DocumentSnapshot? = null
            var matchedCol = "users"
            val candidateCols = listOf("registered_users", "users", "providers", "stores", "properties", "jobs")
            val limitedVariants = phoneVariants.take(10)
            val candidateMatches = coroutineScope {
                candidateCols.map { col ->
                    async {
                        val docs = withTimeoutOrNull(6_000L) {
                            runCatching {
                                db.collection(col).whereIn("phone", limitedVariants).limit(5).get().await()
                            }.getOrNull()
                        }?.documents.orEmpty().toMutableList()

                        if (col in listOf("registered_users", "users")) {
                            withTimeoutOrNull(4_000L) {
                                runCatching {
                                    val direct = db.collection(col).document(finalPhone).get().await()
                                    if (direct.exists() && docs.none { it.id == direct.id }) {
                                        docs.add(direct)
                                    }
                                }
                            }
                        }

                        val validDoc = docs.firstOrNull { doc ->
                            val isDeleted = doc.getBoolean("isDeleted") == true
                            val hasCredential = !doc.getString("passwordHash").isNullOrBlank() || !doc.getString("password").isNullOrBlank()
                            !isDeleted && hasCredential
                        }
                        if (validDoc != null) col to validDoc else null
                    }
                }.awaitAll().filterNotNull()
            }
            val prioritizedMatch = candidateCols.firstNotNullOfOrNull { col ->
                candidateMatches.firstOrNull { it.first == col }
            }
            if (prioritizedMatch != null) {
                matchedCol = prioritizedMatch.first
                matchedDoc = prioritizedMatch.second
            }
            val targetDoc = matchedDoc

            if (targetDoc != null) {
                val storedHash = targetDoc.getString("passwordHash")?.trim().orEmpty()
                    .ifBlank { targetDoc.getString("password")?.trim().orEmpty() }
                val fieldUsed = if (!targetDoc.getString("passwordHash").isNullOrBlank()) "passwordHash" else "password"
                val isVerified = SecureHasher.verifyPassword(cleanPassword, storedHash) ||
                    PasswordHasher.verifyPassword(cleanPassword, storedHash) ||
                    SecureAdminStorage.verifyAndMigrate(
                        docRef = targetDoc.reference,
                        inputPassword = cleanPassword,
                        storedPassOrHash = storedHash,
                        fieldName = fieldUsed
                    )
                if (isVerified) {
                    val userName = targetDoc.getString("name")?.takeIf { it.isNotBlank() }
                        ?: targetDoc.getString("fullName")?.takeIf { it.isNotBlank() }
                        ?: targetDoc.getString("title")?.takeIf { it.isNotBlank() }
                        ?: targetDoc.getString("companyName")?.takeIf { it.isNotBlank() }
                        ?: "عميل"
                    val userCity = targetDoc.getString("city")?.takeIf { it.isNotBlank() }
                        ?: targetDoc.getString("cityId")?.takeIf { it.isNotBlank() }
                        ?: targetDoc.getString("area")?.takeIf { it.isNotBlank() }
                        ?: "اليمن"
                    val resolvedAccountType = when (matchedCol) {
                        "providers" -> "PROVIDER"
                        "stores" -> {
                            val sec = targetDoc.getString("sectionId")?.lowercase().orEmpty()
                            when {
                                sec == "malls" || sec.startsWith("mall") -> "MALL"
                                sec == "restaurants" || sec.startsWith("restaurant") -> "RESTAURANT"
                                sec == "medical" || sec.startsWith("medical") -> "MEDICAL"
                                else -> "STORE"
                            }
                        }
                        "properties" -> "PROPERTY"
                        "jobs" -> "JOB"
                        else -> "CLIENT"
                    }
                    setUserSessionDetails(context, userName, finalPhone, userCity)
                    _joinRequestPhone.value = finalPhone
                    val sp = context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
                    sp.edit().apply {
                        putBoolean("is_account_logged_in", true)
                        putString("user_account_type", resolvedAccountType)
                        putString("logged_account_id", targetDoc.id)
                        putString("join_request_phone", "enc::" + SecurityCryptoUtils.encrypt(finalPhone))
                        commit()
                    }
                    runCatching {
                        val masterKey = MasterKey.Builder(context)
                            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                            .build()
                        val secureSp = EncryptedSharedPreferences.create(
                            context,
                            "yemen_service_secure_prefs",
                            masterKey,
                            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                        )
                        secureSp.edit()
                            .putBoolean("is_account_logged_in", true)
                            .putString("user_account_type", resolvedAccountType)
                            .putString("logged_account_id", targetDoc.id)
                            .apply()
                    }
                    val fbAuthSynced = runCatching {
                        val auth = FirebaseAuth.getInstance()
                        val primaryEmail = "user_${finalPhone}@yemen-services.app"
                        val legacyEmail = "usr_${finalPhone}@yemen-services.app"
                        val altEmail = "${finalPhone}@yemen-services.app"
                        val curEmail = auth.currentUser?.email.orEmpty()
                        val expectedEmails = setOf(primaryEmail, legacyEmail, altEmail)
                        if (auth.currentUser != null && auth.currentUser?.isAnonymous == false &&
                            expectedEmails.any { it.equals(curEmail, ignoreCase = true) }
                        ) {
                            true
                        } else {
                            val signedInPrimary = runCatching {
                                auth.signInWithEmailAndPassword(primaryEmail, cleanPassword).await()
                                true
                            }.getOrDefault(false)
                            val signedInLegacy = if (!signedInPrimary) {
                                runCatching {
                                    auth.signInWithEmailAndPassword(legacyEmail, cleanPassword).await()
                                    true
                                }.getOrDefault(false)
                            } else false
                            val signedInAlt = if (!signedInPrimary && !signedInLegacy) {
                                runCatching {
                                    auth.signInWithEmailAndPassword(altEmail, cleanPassword).await()
                                    true
                                }.getOrDefault(false)
                            } else false
                            val createdPrimary = if (!signedInPrimary && !signedInLegacy && !signedInAlt) {
                                runCatching {
                                    auth.createUserWithEmailAndPassword(primaryEmail, cleanPassword).await()
                                    true
                                }.onFailure { err ->
                                    android.util.Log.w("AuthLoginHelper", "Virtual Firebase Auth sync skipped: ${err.message}")
                                }.getOrDefault(false)
                            } else false
                            signedInPrimary || signedInLegacy || signedInAlt || createdPrimary
                        }
                    }.getOrDefault(false)
                    if (!fbAuthSynced) {
                        android.util.Log.w("AuthLoginHelper", "Firebase Auth session not established for $finalPhone")
                        triggerToast("⚠️ تم الدخول محلياً، لكن تعذر توثيق جلسة الخادم — قد يفشل رفع الصور وحفظ التعديلات حتى تتطابق كلمة المرور مع الخادم")
                    }
                    if (_adminRole.value !in listOf("OWNER", "ADMIN", "SUPERVISOR")) {
                        _adminRole.value = when (resolvedAccountType) {
                            "PROVIDER" -> "PROVIDER"
                            "MALL" -> "MALL_OWNER"
                            "STORE", "RESTAURANT", "MEDICAL" -> "STORE_OWNER"
                            "PROPERTY" -> "PROPERTY_OWNER"
                            "JOB" -> "JOB_POSTER"
                            else -> "GUEST"
                        }
                    }
                    triggerToast("✅ تم تسجيل الدخول بنجاح")
                } else {
                    triggerToast("❌ كلمة المرور غير صحيحة")
                }
            } else {
                triggerToast("❌ الحساب غير موجود")
            }
        } catch (e: Exception) {
            triggerToast("❌ حدث خطأ أثناء التحقق: ${e.message}")
        }
    }
}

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
                android.util.Log.w("AuthRecoveryHelper", "Admin recovery notif warning: ${ne.message}")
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
            android.util.Log.w("AuthRecoveryHelper", "Recovery doc create retry ($retryId): ${firstErr.message}")
            db.collection("password_recovery_requests").document(retryId)
                .set(adminRecoveryRequest + ("id" to retryId))
                .addOnSuccessListener {
                    sendAdminRecoveryNotif(retryId)
                    onComplete(true)
                }
                .addOnFailureListener { secondErr ->
                    android.util.Log.e("AuthRecoveryHelper", "Recovery request failed: ${secondErr.message}")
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
                android.util.Log.w("AuthRecoveryHelper", "Status listener error: ${e.message}")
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
                    android.util.Log.w("AuthRecoveryHelper", "Observe recovery listener error: ${e.message}")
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
        android.util.Log.w("AuthRecoveryHelper", "listenToPasswordRecoveryStatus error: ${e.message}")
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
                android.util.Log.w("AuthRecoveryHelper", "Retrying recovery doc as $retryId: ${firstErr.message}")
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
                    android.util.Log.w("AuthRecoveryHelper", "Recovery admin notif warning: ${ne.message}")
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
                        android.util.Log.w("AuthRecoveryHelper", "Recovery log warning: ${le.message}")
                    }
            }

            triggerToast("✅ تم إرسال طلبك للإدارة. سيتم مراجعته والتواصل معك قريباً")
        } catch (e: Exception) {
            triggerToast("❌ فشل إرسال الطلب: ${e.message}")
        }
    }
}
