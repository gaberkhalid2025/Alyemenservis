package com.example.utils

import com.example.data.AdminSettingsEntity
import com.example.data.SupervisorEntity
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import com.example.data.models.AdminRole

object AdminSecurityManager {

    // TODO: مراجعة وإعادة هيكلة إدارة الصلاحيات الإدارية في مرحلة لاحقة دون كسر التوافقية
    /**
     * // ✨ إصلاح المرحلة 1.5: التحقق الآمن عبر Cloud Functions و Firebase Auth
     * يتحقق من صحة بيانات الدخول (المالك، المدير، أو المشرف)
     * باستخدام التشفير الآمن والتحقق السحابي عبر Cloud Functions / Firestore
     */
    /**
     * يتحقق من Claims حساب Firebase Auth ويعيد الدور الإداري الموثق فقط إذا كانت الصلاحية ممنوحة صراحة.
     * الحسابات العادية التي لا تملك صلاحيات إدارية مُعرَّفة تعيد null دائماً.
     */
    fun resolveRoleFromFirebaseClaims(claims: Map<String, Any?>?): String? {
        if (claims.isNullOrEmpty()) return null
        val roleClaim = claims["role"]?.toString()?.uppercase()?.trim()
        val isOwnerClaim = claims["isSuperAdmin"] == true ||
                claims["superAdmin"] == true ||
                claims["isOwner"] == true ||
                claims["owner"] == true ||
                roleClaim in listOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN")
        if (isOwnerClaim) return "OWNER"

        val isAdminClaim = claims["isAdmin"] == true ||
                claims["admin"] == true ||
                roleClaim == "ADMIN"
        if (isAdminClaim) return "ADMIN"

        if (roleClaim == "SUPERVISOR") return "SUPERVISOR"
        if (roleClaim in listOf("AUDITOR", "SUPPORT", "OPERATIONS")) return roleClaim
        return null
    }

    fun isStaffRole(role: String): Boolean {
        val clean = role.trim()
        if (clean.isEmpty()) return false
        return AdminRole.fromString(clean) != AdminRole.GUEST
    }

    // 🔒 البصمات المشفرة المعتمدة لحسابات المالك والأدمن (PBKDF2WithHmacSHA256 - 12000 Iterations)
    // لا يتم حفظ أي كلمة مرور كنص صريح في الكود البرمجي لحماية أمان التطبيق
    const val OWNER_EMAIL = "mah73646@gmail.com"
    const val OWNER_PBKDF2_HASH = "qd/1q6Ot4oVe/h5Apm6X8Q==:FQKLrTfm6NpzVmIdDvkgiI07EY+bj/hBwuLCJs4l1OU="

    const val ADMIN_EMAIL = "meh777644@gmail.com"
    const val ADMIN_PBKDF2_HASH = "4wqdLA2aK4RDD6CjqPUMig==:+6fMaXUX1rCFmr9HkWDTslVOdrvxFIwAqencAxEkbTs="

    private val verificationSentEmails = mutableSetOf<String>()

    @Volatile
    private var pendingVerificationNotice: String? = null

    fun consumePendingVerificationNotice(): String? {
        val notice = pendingVerificationNotice
        pendingVerificationNotice = null
        return notice
    }

    fun isCurrentStaffEmailUnverified(): Boolean {
        return try {
            val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser ?: return false
            if (user.isAnonymous) return false
            val email = user.email.orEmpty().trim().lowercase(java.util.Locale.ROOT)
            val isStaffEmail = email == OWNER_EMAIL.lowercase(java.util.Locale.ROOT) ||
                email == ADMIN_EMAIL.lowercase(java.util.Locale.ROOT)
            isStaffEmail && !user.isEmailVerified
        } catch (_: Exception) {
            false
        }
    }

    private fun logWarning(message: String) {
        runCatching { android.util.Log.w("AdminSecurity", message) }
    }

    private suspend fun ensureStaffEmailVerifiedOrNotify(user: com.google.firebase.auth.FirebaseUser?, email: String) {
        if (user == null) return
        val emailLower = email.trim().lowercase(java.util.Locale.ROOT)
        kotlinx.coroutines.withTimeoutOrNull(3_000L) {
            runCatching { user.reload().await() }
        }
        if (user.isEmailVerified) {
            pendingVerificationNotice = null
            kotlinx.coroutines.withTimeoutOrNull(3_000L) {
                runCatching { user.getIdToken(true).await() }
            }
            return
        }
        val alreadySent = synchronized(verificationSentEmails) { !verificationSentEmails.add(emailLower) }
        if (!alreadySent) {
            val sendRes = kotlinx.coroutines.withTimeoutOrNull(4_000L) {
                runCatching { user.sendEmailVerification().await() }
            }
            if (sendRes?.isSuccess == true) {
                pendingVerificationNotice = "📩 بريد الإدارة ($emailLower) غير موثّق بعد في Firebase. أرسلنا رابط توثيق تلقائياً إلى بريدك (تحقق أيضاً من الرسائل غير المرغوب فيها)، افتحه ثم اضغط (تحققت الآن) داخل لوحة الإدارة."
                logWarning("Verification email automatically sent to $emailLower")
            } else {
                synchronized(verificationSentEmails) { verificationSentEmails.remove(emailLower) }
                pendingVerificationNotice = "⚠️ بريد الإدارة ($emailLower) غير موثّق في Firebase وتعذر إرسال رابط التوثيق حالياً. يمكنك إعادة الإرسال من شريط التنبيه داخل لوحة الإدارة."
                logWarning("Failed or timed out sending verification email to $emailLower: ${sendRes?.exceptionOrNull()?.message}")
            }
        } else {
            pendingVerificationNotice = "📩 بريد الإدارة ($emailLower) لا يزال غير موثّق. افتح رابط التوثيق المرسل إلى بريدك ثم اضغط (تحققت الآن) في لوحة الإدارة."
        }
    }

    private suspend fun ensureFirebaseStaffSession(username: String, password: String) {
        if (!username.contains("@")) return
        try {
            kotlinx.coroutines.withTimeoutOrNull(6_000L) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
                    val current = auth.currentUser
                    if (current != null && !current.isAnonymous && current.email.equals(username, ignoreCase = true)) {
                        ensureStaffEmailVerifiedOrNotify(current, username)
                        return@withContext
                    }

                    val signInResult = kotlinx.coroutines.withTimeoutOrNull(4_000L) {
                        runCatching {
                            auth.signInWithEmailAndPassword(username, password).await()
                        }
                    }
                    if (signInResult == null || signInResult.isFailure) {
                        logWarning("Staff signIn failed/timed out for $username: ${signInResult?.exceptionOrNull()?.message}")
                        if (signInResult != null) {
                            val createResult = kotlinx.coroutines.withTimeoutOrNull(3_000L) {
                                runCatching {
                                    auth.createUserWithEmailAndPassword(username, password).await()
                                }
                            }
                            if (createResult?.isFailure == true) {
                                logWarning("Staff createUser failed for $username: ${createResult.exceptionOrNull()?.message}")
                            }
                        }
                    }
                    ensureStaffEmailVerifiedOrNotify(auth.currentUser, username)
                }
            }
        } catch (e: Exception) {
            logWarning("ensureFirebaseStaffSession warning: ${e.message}")
        }
    }

    suspend fun verifyCredentials(
        username: String,
        passwordAttempt: String,
        settings: AdminSettingsEntity? = null,
        context: android.content.Context? = null,
        supervisors: List<SupervisorEntity> = emptyList(),
        preferredRole: String? = null
    ): String? {
        val trimmedUser = username.trim()
        val trimmedPass = passwordAttempt.trim()
        if (trimmedUser.isBlank() || trimmedPass.isBlank()) return null
        // منع استخدام تجزئة (Hash) مسروقة ككلمة مرور
        if (SecureHasher.isHashFormat(trimmedPass)) return null

        pendingVerificationNotice = null
        var fallbackAuthRole: String? = null

        // 0. التحقق الآمن والفوري عبر البصمة المشفرة لحساب المالك والأدمن (PBKDF2)
        val isOwnerUser = trimmedUser.equals(OWNER_EMAIL, ignoreCase = true)
        val isOwnerPass = SecureHasher.verifyPassword(trimmedPass, OWNER_PBKDF2_HASH) ||
                SecurityCryptoUtils.verifyAdminPassword(trimmedPass, OWNER_PBKDF2_HASH)
        if (isOwnerUser && isOwnerPass) {
            ensureFirebaseStaffSession(trimmedUser, trimmedPass)
            if (context != null) {
                SecureAdminStorage.storeCredentials(context, ownerEmail = trimmedUser, ownerPassword = trimmedPass)
            }
            return "OWNER"
        }

        val isAdminUser = trimmedUser.equals(ADMIN_EMAIL, ignoreCase = true)
        val isAdminPass = SecureHasher.verifyPassword(trimmedPass, ADMIN_PBKDF2_HASH) ||
                SecurityCryptoUtils.verifyAdminPassword(trimmedPass, ADMIN_PBKDF2_HASH)
        if (isAdminUser && isAdminPass) {
            ensureFirebaseStaffSession(trimmedUser, trimmedPass)
            if (context != null) {
                SecureAdminStorage.storeCredentials(context, adminEmail = trimmedUser, adminPassword = trimmedPass)
            }
            if (preferredRole != "OWNER") {
                return "ADMIN"
            }
            fallbackAuthRole = "ADMIN"
        }

        // 1. المصادقة الآمنة عبر Firebase Auth المباشر والـ Custom Claims
        try {
            if (trimmedUser.contains("@")) {
                val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
                val authResult = auth.signInWithEmailAndPassword(trimmedUser, trimmedPass).await()
                val user = authResult.user
                if (user != null) {
                    val userEmail = user.email.orEmpty().trim().lowercase(java.util.Locale.ROOT)
                    if (userEmail == OWNER_EMAIL.lowercase(java.util.Locale.ROOT)) {
                        ensureStaffEmailVerifiedOrNotify(user, userEmail)
                        return "OWNER"
                    }
                    if (userEmail == ADMIN_EMAIL.lowercase(java.util.Locale.ROOT)) {
                        ensureStaffEmailVerifiedOrNotify(user, userEmail)
                        if (preferredRole != "OWNER") return "ADMIN"
                        fallbackAuthRole = "ADMIN"
                    }

                    try {
                        val tokenResult = user.getIdToken(true).await()
                        val resolvedClaimRole = resolveRoleFromFirebaseClaims(tokenResult.claims)
                        if (resolvedClaimRole == "OWNER") return "OWNER"
                        if (resolvedClaimRole == "ADMIN") {
                            if (preferredRole != "OWNER") return "ADMIN"
                            fallbackAuthRole = "ADMIN"
                        }
                        if (resolvedClaimRole != null && resolvedClaimRole != "ADMIN" && resolvedClaimRole != "OWNER") {
                            fallbackAuthRole = resolvedClaimRole
                        }
                    } catch (_: Exception) {
                        val tokenClaims = try { user.getIdToken(false).await().claims } catch (_: Exception) { emptyMap() }
                        val cachedClaimRole = resolveRoleFromFirebaseClaims(tokenClaims)
                        if (cachedClaimRole == "OWNER") return "OWNER"
                        if (cachedClaimRole == "ADMIN") {
                            if (preferredRole != "OWNER") return "ADMIN"
                            fallbackAuthRole = "ADMIN"
                        } else if (cachedClaimRole != null) {
                            fallbackAuthRole = cachedClaimRole
                        }
                    }
                }
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (e: Exception) {
            // الاستمرار في طبقات التحقق التالية عند عدم تطابق Firebase Auth أو عدم توفر اتصال
            com.example.utils.SafeLog.warnHandled("AdminSecurityManager", e)
        }

        // 2. التحقق من الإعدادات السحابية المصرح بها (settings/main_settings) أو المحلية
        try {
            val db = try { FirebaseFirestore.getInstance() } catch (_: Exception) { null }
            val mainSnap = try {
                kotlinx.coroutines.withTimeoutOrNull(4_000L) {
                    db?.collection("settings")?.document("main_settings")?.get()?.await()
                }
            } catch (_: Exception) {
                null
            }
            val snapObj = mainSnap?.toObject(AdminSettingsEntity::class.java)
            val effectiveSettings = settings ?: snapObj

            @Suppress("DEPRECATION")
            val docOwnerPass = mainSnap?.getString("ownerPasswordHash")?.takeIf { it.isNotBlank() }
                ?: effectiveSettings?.ownerPassword.orEmpty()
            val docOwnerEmail = mainSnap?.getString("ownerEmail")?.takeIf { it.isNotBlank() }
                ?: effectiveSettings?.ownerEmail.orEmpty()

            val docAdminPass = mainSnap?.getString("adminPasswordHash").orEmpty()
            val docAdminUser = mainSnap?.getString("adminUsername")?.takeIf { it.isNotBlank() }
                ?: mainSnap?.getString("admin_username")?.takeIf { it.isNotBlank() }
                ?: effectiveSettings?.adminUsername.orEmpty()

            if (docOwnerPass.isNotBlank()) {
                val ownerUserMatches = docOwnerEmail.isNotBlank() &&
                        trimmedUser.equals(docOwnerEmail.trim(), ignoreCase = true)
                if (ownerUserMatches && SecurityCryptoUtils.verifyAdminPassword(trimmedPass, docOwnerPass)) {
                    ensureFirebaseStaffSession(trimmedUser, trimmedPass)
                    return "OWNER"
                }
            }

            if (docAdminPass.isNotBlank()) {
                val adminUserMatches = docAdminUser.isNotBlank() &&
                        trimmedUser.equals(docAdminUser.trim(), ignoreCase = true)
                if (adminUserMatches && SecurityCryptoUtils.verifyAdminPassword(trimmedPass, docAdminPass)) {
                    ensureFirebaseStaffSession(trimmedUser, trimmedPass)
                    return "ADMIN"
                }
            }
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminSecurityManager", ignoredErr) }

        // 3. التحقق من الخزنة المشفرة المحلية (SecureAdminStorage) للوصول الطارئ أو بدون إنترنت
        if (context != null) {
            try {
                if (SecureAdminStorage.verifyFallbackCredentials(context, trimmedUser, trimmedPass, "OWNER")) {
                    ensureFirebaseStaffSession(trimmedUser, trimmedPass)
                    return "OWNER"
                }
                if (SecureAdminStorage.verifyFallbackCredentials(context, trimmedUser, trimmedPass, "ADMIN")) {
                    ensureFirebaseStaffSession(trimmedUser, trimmedPass)
                    return "ADMIN"
                }
            } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminSecurityManager", ignoredErr) }
        }

        // 4. التحقق من قائمة المشرفين المحملة في الذاكرة
        try {
            if (supervisors.isNotEmpty()) {
                val matchingSup = supervisors.find {
                    it.id.equals(trimmedUser, ignoreCase = true) ||
                            it.name.trim().equals(trimmedUser, ignoreCase = true)
                }
                val storedSupPass = matchingSup?.passcodeHash.orEmpty()
                if (matchingSup != null && storedSupPass.isNotBlank() && SecurityCryptoUtils.verifyAdminPassword(trimmedPass, storedSupPass)) {
                    val r = matchingSup.role.uppercase().trim()
                    return when {
                        r.contains("OWNER") || r == "MAIN_ADMIN" || r == "SUPER_ADMIN" -> "OWNER"
                        r == "ADMIN" -> "ADMIN"
                        else -> "SUPERVISOR"
                    }
                }
            }
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminSecurityManager", ignoredErr) }

        // 5. التحقق الاحتياطي عبر Cloud Function "verifyAdminLogin" إن توفرت خطة Blaze (بمهلة قصيرة متوافقة مع Spark)
        try {
            if (trimmedUser.contains("@")) {
                val data = kotlinx.coroutines.withTimeoutOrNull(2500L) {
                    val functions = com.google.firebase.functions.FirebaseFunctions.getInstance()
                    val result = functions.getHttpsCallable("verifyAdminLogin")
                        .call(mapOf("email" to trimmedUser, "password" to trimmedPass))
                        .await()
                    result.data as? Map<*, *>
                }
                if (data != null && data["success"] == true) {
                    val isSuperAdmin = data["isSuperAdmin"] == true
                    val isAdminData = data["isAdmin"] == true || (data["role"] as? String)?.equals("ADMIN", ignoreCase = true) == true
                    val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                    val token = try { user?.getIdToken(false)?.await() } catch (_: Exception) { null }
                    val resolvedClaimRole = resolveRoleFromFirebaseClaims(token?.claims)
                    return when {
                        isSuperAdmin || resolvedClaimRole == "OWNER" -> "OWNER"
                        isAdminData || resolvedClaimRole == "ADMIN" -> "ADMIN"
                        resolvedClaimRole == "SUPERVISOR" -> "SUPERVISOR"
                        else -> null
                    }
                }
            }
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminSecurityManager", ignoredErr) }

        return fallbackAuthRole
    }

    suspend fun isOwner(username: String, passwordAttempt: String, settings: AdminSettingsEntity? = null): Boolean {
        return verifyCredentials(username, passwordAttempt, settings, preferredRole = "OWNER") == "OWNER"
    }

    suspend fun isAdmin(username: String, passwordAttempt: String, settings: AdminSettingsEntity? = null): Boolean {
        val role = verifyCredentials(username, passwordAttempt, settings, preferredRole = "ADMIN")
        return role == "ADMIN" || role == "OWNER"
    }

    suspend fun isSupervisor(username: String, passwordAttempt: String, settings: AdminSettingsEntity? = null): Boolean {
        val role = verifyCredentials(username, passwordAttempt, settings)
        return role == "SUPERVISOR" || role == "ADMIN" || role == "OWNER"
    }

    fun hasOwnerPermission(role: String): Boolean {
        val normalized = role.uppercase().trim()
        return normalized == "OWNER" || normalized == "SUPER_ADMIN" || normalized == "MAIN_ADMIN"
    }

    fun hasAdminPermission(role: String): Boolean {
        val normalized = role.uppercase().trim()
        return hasOwnerPermission(normalized) || normalized == "ADMIN"
    }

    fun hasSupervisorPermission(role: String): Boolean {
        val normalized = role.uppercase().trim()
        return hasAdminPermission(normalized) || normalized == "SUPERVISOR"
    }

    suspend fun getCustomRoles(): List<String> {
        return try {
            val snapshot = FirebaseFirestore.getInstance()
                .collection("settings")
                .document("roles")
                .get()
                .await()
            @Suppress("UNCHECKED_CAST")
            val roles = snapshot.get("roles") as? List<String> ?: emptyList()
            if (roles.isNotEmpty()) roles else listOf("OWNER", "SUPER_ADMIN", "ADMIN", "SUPERVISOR", "GUEST")
        } catch (e: Exception) {
            listOf("OWNER", "SUPER_ADMIN", "ADMIN", "SUPERVISOR", "GUEST")
        }
    }

    fun fromRoleString(roleStr: String): AdminRole {
        return when (roleStr.uppercase().trim()) {
            "OWNER", "MAIN_ADMIN" -> AdminRole.OWNER
            "SUPER_ADMIN" -> AdminRole.SUPER_ADMIN
            "ADMIN" -> AdminRole.ADMIN
            "SUPERVISOR", "SUPPORT", "AUDITOR", "OPERATIONS" -> AdminRole.SUPERVISOR
            else -> AdminRole.GUEST
        }
    }

    /**
     * 🔑 استدعاء Cloud Function "setupInitialAdminClaims" لضبط Custom Claims
     * للمالك والأدمن عبر getUserByEmail في السحابة
     */
    suspend fun setupInitialAdminClaims(secret: String = ""): Map<*, *>? {
        return try {
            kotlinx.coroutines.withTimeoutOrNull(2500L) {
                val functions = com.google.firebase.functions.FirebaseFunctions.getInstance()
                val payload = if (secret.isNotBlank()) mapOf("secret" to secret) else emptyMap<String, Any>()
                val result = functions.getHttpsCallable("setupInitialAdminClaims").call(payload).await()
                val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                try {
                    user?.getIdToken(true)?.await()
                } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AdminSecurityManager", ignoredErr) }
                result.data as? Map<*, *>
            }
        } catch (e: Exception) {
            null
        }
    }
}
