package com.example.ui.viewmodels

import android.content.Context
import com.example.BuildConfig
import com.example.data.SupervisorEntity
import com.example.domain.usecases.ValidatePhoneUseCase
import com.example.utils.AdminSession
import com.example.utils.PermissionGuard
import com.example.utils.RoleManager
import com.example.utils.SecureHasher
import com.example.utils.SecureStorage
import com.example.utils.SecurityCryptoUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject

open class AuthViewModel @Inject constructor() : BaseViewModel() {

    fun updateUserFcmToken(userId: String, token: String, currentUserPhone: String) =
        updateUserFcmTokenHelper(userId, token, currentUserPhone)

    internal val _currentUserId = MutableStateFlow("guest")
    val currentUserId: StateFlow<String> = _currentUserId.asStateFlow()

    internal val _currentUserName = MutableStateFlow("")
    val currentUserName: StateFlow<String> = _currentUserName.asStateFlow()

    internal val _currentUserPhone = MutableStateFlow("")
    val currentUserPhone: StateFlow<String> = _currentUserPhone.asStateFlow()

    fun setCurrentUserPhone(phone: String) {
        _currentUserPhone.value = phone
    }

    internal val _currentUserResidence = MutableStateFlow("")
    val currentUserResidence: StateFlow<String> = _currentUserResidence.asStateFlow()

    internal val _joinRequestPhone = MutableStateFlow("")
    val joinRequestPhone: StateFlow<String> = _joinRequestPhone.asStateFlow()

    internal val _adminRole = MutableStateFlow("GUEST")
    val adminRole: StateFlow<String> = _adminRole.asStateFlow()

    internal val _passwordRecoveryWaitingPhone = MutableStateFlow("")
    val passwordRecoveryWaitingPhone: StateFlow<String> = _passwordRecoveryWaitingPhone.asStateFlow()

    internal val _showBackdoorDialog = MutableStateFlow(false)
    val showBackdoorDialog: StateFlow<Boolean> = _showBackdoorDialog.asStateFlow()

    internal val _supervisors = MutableStateFlow<List<SupervisorEntity>>(emptyList())
    val supervisors: StateFlow<List<SupervisorEntity>> = _supervisors.asStateFlow()

    internal val _currentSupervisorPermissions = MutableStateFlow<List<String>>(emptyList())
    val currentSupervisorPermissions: StateFlow<List<String>> = _currentSupervisorPermissions.asStateFlow()

    val auth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance()
    }

    fun resetRegistrationState() {
        _joinRequestPhone.value = ""
        _passwordRecoveryWaitingPhone.value = ""
    }

    private var clickCount = 0
    private var lastBackdoorClickTime = 0L
    @Volatile
    private var failedAdminVerifyAttempts = 0
    @Volatile
    private var adminVerifyLockoutUntilMs = 0L
    @Volatile
    internal var cachedAppContext: Context? = null

    fun getOrGenerateUserId(): String = getOrGenerateUserIdHelper()

    fun setPasswordRecoveryWaitingPhone(phone: String) {
        val cleanPhone = if (phone.isBlank()) {
            ""
        } else {
            ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }.ifBlank { phone.trim() }
        }
        _passwordRecoveryWaitingPhone.value = cleanPhone
        cachedAppContext?.let { ctx ->
            runCatching { com.example.ui.helpers.AppPreferenceHelper().setPasswordRecoveryWaitingPhone(ctx, cleanPhone) }
        }
    }

    fun setJoinRequestPhone(context: Context, phone: String) {
        cachedAppContext = context.applicationContext
        val normalized = ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
        val finalPhone = normalized.ifBlank { phone.trim() }
        _joinRequestPhone.value = finalPhone
        val sp = context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
        sp.edit().putString("join_request_phone", "enc::" + SecurityCryptoUtils.encrypt(finalPhone)).commit()
    }

    fun initializeUserIdentity(context: Context, onFavoritesLoaded: ((Set<String>) -> Unit)? = null) =
        initializeUserIdentityHelper(context, onFavoritesLoaded)

    fun registerGuestUser(
        context: Context,
        name: String,
        phone: String,
        residence: String,
        password: String = "",
        confirmPassword: String = password
    ) = registerGuestUserHelper(context, name, phone, residence, password, confirmPassword)

    fun setUserSessionDetails(context: Context, name: String, phone: String, residence: String = "اليمن") =
        setUserSessionDetailsHelper(context, name, phone, residence)

    fun loginUserDirectly(context: Context, phone: String, password: String) =
        loginUserDirectlyHelper(context, phone, password)

    internal var currentSupervisorId: String = ""

    fun setAdminRole(role: String) {
        _adminRole.value = role
        if (role == "OWNER") {
            _currentSupervisorPermissions.value = listOf("ALL")
        }
    }

    fun authenticateAdmin(role: String) {
        _adminRole.value = role
        if (role == "OWNER") {
            _currentSupervisorPermissions.value = listOf("ALL")
        }
        triggerToast("🔓 تم تسجيل الدخول بنجاح بصلاحية: $role")
    }

    fun authenticateAdmin(context: Context, role: String, remember: Boolean) {
        _adminRole.value = role
        if (role == "OWNER") {
            _currentSupervisorPermissions.value = listOf("ALL")
        }
        try {
            val secureStorage = SecureStorage(context)
            val existingSession = secureStorage.getAdminSession()
            if (role == "SUPERVISOR" && _currentSupervisorPermissions.value.isEmpty() && existingSession?.role == "SUPERVISOR" && existingSession.permissions.isNotEmpty()) {
                _currentSupervisorPermissions.value = existingSession.permissions
            }
            if (remember) {
                val perms = if (role == "OWNER") listOf("ALL") else _currentSupervisorPermissions.value
                val resolvedUid = if (role == "SUPERVISOR") {
                    currentSupervisorId.ifBlank {
                        existingSession?.uid?.takeIf { it.isNotBlank() && !it.startsWith("supervisor_") }
                            ?: "${role.lowercase()}_${System.currentTimeMillis()}"
                    }
                } else {
                    "${role.lowercase()}_${System.currentTimeMillis()}"
                }
                secureStorage.saveAdminSession(
                    AdminSession(
                        uid = resolvedUid,
                        email = existingSession?.email?.takeIf { it.isNotBlank() } ?: role,
                        loginTime = System.currentTimeMillis(),
                        refreshToken = "${role}_SESSION",
                        role = role,
                        permissions = perms
                    )
                )
            } else {
                secureStorage.clearAdminSession()
            }
        } catch (e: Exception) {
            com.example.utils.SafeLog.warnHandled("AuthViewModel", e)
        }
        triggerToast("🔓 تم تسجيل الدخول بنجاح بصلاحية: $role")
    }

    fun logout(context: Context) {
        _currentUserId.value = "guest"
        _currentUserName.value = ""
        _currentUserPhone.value = ""
        _currentUserResidence.value = ""
        _joinRequestPhone.value = ""
        _passwordRecoveryWaitingPhone.value = ""
        _adminRole.value = "GUEST"
        _currentSupervisorPermissions.value = emptyList()
        currentSupervisorId = ""
        runCatching {
            context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
                .edit()
                .remove("user_id")
                .remove("user_name")
                .remove("user_phone")
                .remove("user_residence")
                .remove("join_request_phone")
                .remove("user_account_type")
                .remove("logged_account_id")
                .remove("favorite_ids")
                .remove("favorite_ids_set")
                .putBoolean("is_account_logged_in", false)
                .apply()
        }
        runCatching {
            com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
        }
        try {
            SecureStorage(context).clearAdminSession()
        } catch (e: Exception) {
            com.example.utils.SafeLog.warnHandled("AuthViewModel", e)
        }
        // [إصلاح 10/10] مسح مفاتيح التشفير المؤقتة من الذاكرة عند تسجيل الخروج
        com.example.utils.ChatCryptoManager.clearSensitiveKeyCaches()
        triggerToast("🔒 تم تسجيل الخروج بنجاح")
    }

    fun clearClientSessionAfterDeletion(context: Context) {
        _currentUserId.value = "guest"
        _currentUserName.value = ""
        _currentUserPhone.value = ""
        _currentUserResidence.value = ""
        _joinRequestPhone.value = ""
        _passwordRecoveryWaitingPhone.value = ""
        _adminRole.value = "GUEST"
        _currentSupervisorPermissions.value = emptyList()
        currentSupervisorId = ""
        try {
            SecureStorage(context).clearAdminSession()
        } catch (e: Exception) {
            com.example.utils.SafeLog.warnHandled("AuthViewModel", e)
        }
        // [إصلاح 10/10] مسح مفاتيح التشفير المؤقتة من الذاكرة بعد حذف الحساب
        com.example.utils.ChatCryptoManager.clearSensitiveKeyCaches()
    }

    fun verifyAdminOrOwnerPassword(password: String, adminPass: String = "", ownerPass: String = ""): Boolean {
        val now = System.currentTimeMillis()
        if (now < adminVerifyLockoutUntilMs) {
            val remainingSec = ((adminVerifyLockoutUntilMs - now) / 1000L).coerceAtLeast(1L)
            triggerToast("⏳ محاولات كثيرة خاطئة. يرجى الانتظار $remainingSec ثانية")
            return false
        }

        val trimmed = password.trim()
        if (trimmed.isEmpty() || SecureHasher.isHashFormat(trimmed)) return false

        val isStaffMatch = SecurityCryptoUtils.verifyAdminPassword(trimmed, adminPass) ||
            SecurityCryptoUtils.verifyAdminPassword(trimmed, ownerPass)
        val matchSup = if (!isStaffMatch) {
            _supervisors.value.find {
                it.passcodeHash.isNotBlank() && SecurityCryptoUtils.verifyAdminPassword(trimmed, it.passcodeHash)
            }
        } else null

        if (isStaffMatch || matchSup != null) {
            failedAdminVerifyAttempts = 0
            adminVerifyLockoutUntilMs = 0L
            return true
        }

        failedAdminVerifyAttempts++
        if (failedAdminVerifyAttempts >= 5) {
            adminVerifyLockoutUntilMs = now + 30_000L
            failedAdminVerifyAttempts = 0
            triggerToast("🔒 تم قفل التحقق لمدة 30 ثانية بعد 5 محاولات خاطئة")
        }
        return false
    }

    fun registerBackdoorInteraction() {
        if (!BuildConfig.DEBUG) return
        val now = System.currentTimeMillis()
        if (now - lastBackdoorClickTime > 3000L) {
            clickCount = 0
        }
        lastBackdoorClickTime = now
        clickCount++
        if (clickCount >= 3) {
            clickCount = 0
            _showBackdoorDialog.value = true
        }
    }

    fun showBackdoorDialog() {
        if (!BuildConfig.DEBUG) return
        _showBackdoorDialog.value = true
    }

    fun dismissBackdoorDialog() {
        _showBackdoorDialog.value = false
    }

    fun setSupervisorSession(sup: SupervisorEntity) {
        currentSupervisorId = sup.id
        _adminRole.value = "SUPERVISOR"
        _currentSupervisorPermissions.value = sup.permissions
    }

    fun hasAdminPermission(permissionKey: String): Boolean {
        return PermissionGuard.hasPermission(
            role = RoleManager.fromRoleString(_adminRole.value),
            permission = permissionKey,
            supervisorGrantedPermissions = _currentSupervisorPermissions.value
        )
    }

    fun addSupervisor(
        name: String,
        role: String,
        passcode: String,
        permissions: List<String> = emptyList(),
        email: String = ""
    ) {
        if (!com.example.utils.AdminSecurityManager.hasOwnerPermission(_adminRole.value)) {
            triggerToast("⛔ غير مصرح: إضافة المشرفين متاحة للمالك فقط")
            return
        }
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        val cleanPasscode = passcode.trim()
        if (cleanName.isBlank() || cleanPasscode.isBlank() || !cleanEmail.contains("@")) {
            triggerToast("❌ يرجى إدخال اسم المشرف والبريد الإلكتروني الصحيح وكلمة المرور")
            return
        }
        if (cleanPasscode.length < 6) {
            triggerToast("❌ كلمة مرور المشرف يجب أن تكون 6 أحرف على الأقل")
            return
        }
        viewModelScope.launch {
            try {
                val appCtx = cachedAppContext ?: runCatching {
                    com.google.firebase.FirebaseApp.getInstance().applicationContext
                }.getOrNull()
                if (appCtx == null) {
                    triggerToast("❌ تعذر تهيئة سياق التطبيق لإنشاء حساب المشرف")
                    return@launch
                }
                val newUid = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val primaryApp = com.google.firebase.FirebaseApp.getInstance()
                    val appName = "SupervisorCreator_${System.currentTimeMillis()}"
                    val secondaryApp = com.google.firebase.FirebaseApp.initializeApp(appCtx, primaryApp.options, appName)
                    try {
                        val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
                        val result = secondaryAuth.createUserWithEmailAndPassword(cleanEmail, cleanPasscode).await()
                        val uid = result.user?.uid?.takeIf { it.isNotBlank() }
                            ?: throw IllegalStateException("تعذر الحصول على معرّف حساب المشرف الجديد")
                        secondaryAuth.signOut()
                        uid
                    } finally {
                        runCatching { secondaryApp.delete() }
                    }
                }
                val hashedPass = if (SecureHasher.isValidHash(cleanPasscode)) {
                    cleanPasscode
                } else {
                    SecureHasher.hashPassword(cleanPasscode)
                }
                val newSup = SupervisorEntity(
                    id = newUid,
                    name = cleanName,
                    role = role,
                    passcodeHash = hashedPass,
                    permissions = permissions,
                    email = cleanEmail,
                    isActive = true
                )
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    db.collection("supervisors").document(newUid).set(newSup).await()
                }
                val roleResult = com.example.utils.TrustedBackendClient.setUserRole(newUid, "SUPERVISOR")
                if (roleResult.isFailure) {
                    val errMsg = roleResult.exceptionOrNull()?.localizedMessage ?: "تعذر منح ختم الدور من الخادم"
                    triggerToast("⚠️ تم إنشاء حساب المشرف $cleanName لكن فشل ختم دور SUPERVISOR: $errMsg")
                } else {
                    triggerToast("🔑 تم إنشاء حساب دخول المشرف $cleanName وتعيين دور SUPERVISOR و${permissions.size} صلاحية بنجاح")
                }
            } catch (err: Exception) {
                triggerToast("❌ تعذر إضافة المشرف $cleanName: ${err.localizedMessage ?: "خطأ في إنشاء الحساب أو الصلاحيات"}")
            }
        }
    }

    fun editSupervisor(id: String, name: String, role: String, passcode: String, permissions: List<String> = emptyList()) {
        if (!com.example.utils.AdminSecurityManager.hasOwnerPermission(_adminRole.value)) {
            triggerToast("⛔ غير مصرح: تعديل المشرفين متاح للمالك فقط")
            return
        }
        val cleanName = name.trim()
        val cleanPasscode = passcode.trim()
        val existingHash = _supervisors.value.firstOrNull { it.id == id }?.passcodeHash.orEmpty()
        if (id.isBlank() || cleanName.isBlank() || (cleanPasscode.isBlank() && existingHash.isBlank())) {
            triggerToast("❌ بيانات المشرف غير مكتملة")
            return
        }
        val finalPass = when {
            cleanPasscode.isBlank() -> existingHash
            SecureHasher.isValidHash(cleanPasscode) -> cleanPasscode
            else -> SecureHasher.hashPassword(cleanPasscode)
        }
        val updatedSup = SupervisorEntity(id = id, name = cleanName, role = role, passcodeHash = finalPass, permissions = permissions)
        db.collection("supervisors").document(id).set(updatedSup)
            .addOnSuccessListener {
                triggerToast("✏️ تم تعديل بيانات وصلاحيات المشرف $cleanName (${permissions.size} صلاحية) بنجاح")
            }
            .addOnFailureListener { err ->
                triggerToast("❌ تعذر تعديل المشرف $cleanName: ${err.localizedMessage ?: "خطأ في الصلاحيات أو الاتصال"}")
            }
    }

    fun updateSupervisorPermissions(id: String, permissions: List<String>) {
        if (!com.example.utils.AdminSecurityManager.hasOwnerPermission(_adminRole.value)) {
            triggerToast("⛔ غير مصرح: تعديل الصلاحيات متاح للمالك فقط")
            return
        }
        db.collection("supervisors").document(id).update("permissions", permissions)
            .addOnSuccessListener {
                triggerToast("🛡️ تم تحديث الصلاحيات الممنوحة للمشرف (${permissions.size} صلاحية)")
            }
            .addOnFailureListener { err ->
                triggerToast("❌ تعذر تحديث صلاحيات المشرف: ${err.localizedMessage ?: "خطأ في الصلاحيات أو الاتصال"}")
            }
    }

    fun removeSupervisor(id: String) {
        if (!com.example.utils.AdminSecurityManager.hasOwnerPermission(_adminRole.value)) {
            triggerToast("⛔ غير مصرح: حذف المشرفين متاح للمالك فقط")
            return
        }
        db.collection("supervisors").document(id).delete()
            .addOnSuccessListener {
                triggerToast("🗑️ تم إلغاء صلاحية المشرف بنجاح")
            }
            .addOnFailureListener { err ->
                triggerToast("❌ تعذر حذف المشرف: ${err.localizedMessage ?: "خطأ في الصلاحيات أو الاتصال"}")
            }
    }

    fun submitPasswordRecoveryRequest(
        phone: String,
        channel: String,
        note: String,
        onComplete: (Boolean) -> Unit = {}
    ) = submitPasswordRecoveryRequestHelper(phone, channel, note, onComplete)

    data class PasswordRecoveryStatus(val status: String = "", val tempPassword: String = "")

    internal val _passwordRecoveryStatus = MutableStateFlow(PasswordRecoveryStatus())
    val passwordRecoveryStatus: StateFlow<PasswordRecoveryStatus> = _passwordRecoveryStatus.asStateFlow()

    internal var passwordRecoveryStatusListener: ListenerRegistration? = null

    fun listenToPasswordRecoveryStatus(phone: String) =
        listenToPasswordRecoveryStatusHelper(phone)

    override fun onCleared() {
        super.onCleared()
        passwordRecoveryStatusListener?.remove()
    }

    fun observePasswordRecoveryStatus(
        phone: String,
        onUpdate: (status: String, newPassword: String, accountName: String, accountType: String) -> Unit
    ): ListenerRegistration? = observePasswordRecoveryStatusHelper(phone, onUpdate)

    fun requestPasswordRecovery(
        phone: String,
        name: String,
        accountType: String
    ) = requestPasswordRecoveryHelper(phone, name, accountType)
}
