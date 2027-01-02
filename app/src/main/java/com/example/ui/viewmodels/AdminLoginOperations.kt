package com.example.ui.viewmodels

import androidx.lifecycle.viewModelScope
import com.example.utils.AdminSecurityManager
import com.example.utils.AdminSession
import com.example.utils.EntityIdGenerator
import com.example.utils.SecureAdminStorage
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

internal fun AdminAuthAndSystemDelegate.loginAdminSecureImpl(
    email: String,
    password: String,
    rememberMe: Boolean = true,
    onResult: (success: Boolean, errorMessage: String?) -> Unit
) {
    vm.viewModelScope.launch {
        val preLockRemaining = checkLockoutRemainingSec()
        if (preLockRemaining > 0L) {
            onResult(false, "محاولات خاطئة متكررة — تم القفل مؤقتاً لـ $preLockRemaining ثانية")
            return@launch
        }
        try {
            vm._isLoadingState.value = true
            val trimmedEmail = email.trim()
            val trimmedPass = password.trim()

            val verifiedRole = AdminSecurityManager.verifyCredentials(
                username = trimmedEmail,
                passwordAttempt = trimmedPass,
                settings = vm.appState._settings.value,
                context = vm.application,
                supervisors = vm.appState._supervisors.value,
                preferredRole = "ADMIN"
            )

            if (verifiedRole != null && (verifiedRole == "ADMIN" || verifiedRole in fullAccessRoles)) {
                resetLoginLockout()
                val assignedRole: String = verifiedRole
                val perms = resolveCachedRolePermissions(assignedRole, emptyList())

                SecureAdminStorage.storeCredentials(
                    context = vm.application,
                    ownerEmail = if (assignedRole in fullAccessRoles) trimmedEmail else null,
                    ownerPassword = if (assignedRole in fullAccessRoles) trimmedPass else null,
                    adminEmail = if (assignedRole == "ADMIN") trimmedEmail else null,
                    adminPassword = if (assignedRole == "ADMIN") trimmedPass else null
                )

                if (rememberMe) {
                    vm.secureStorage.saveAdminSession(
                        AdminSession(
                            uid = EntityIdGenerator.generate("ADM"),
                            email = trimmedEmail,
                            loginTime = System.currentTimeMillis(),
                            refreshToken = "ADMIN_SESSION",
                            role = assignedRole,
                            permissions = perms
                        )
                    )
                }
                if (!com.example.BuildConfig.DEBUG && com.example.security.SecurityManager.isDeviceCompromised()) {
                    recordAuditLog("SECURITY_WARNING", "Admin sign-in from rooted or hooked environment")
                }
                vm._adminRole.value = assignedRole
                vm._supervisorPermissions.value = perms
                ensurePasswordRecoveryListenerIfStaff(assignedRole)
                refreshStaffRealtimeListeners()
                if (assignedRole !in fullAccessRoles) {
                    refreshAdminMatrixPermissionsFromFirestore(assignedRole, emptyList())
                }
                vm._isLoadingState.value = false
                AdminSecurityManager.consumePendingVerificationNotice()?.let { notice ->
                    vm.mainViewModel.triggerNotification(notice)
                }
                onResult(true, null)
                return@launch
            }

            val remaining = checkLockoutRemainingSec()
            if (remaining > 0L) {
                vm._isLoadingState.value = false
                onResult(false, "محاولات خاطئة متكررة — تم القفل مؤقتاً لـ $remaining ثانية")
                return@launch
            }

            val lockSec = recordLoginFailure()
            vm._isLoadingState.value = false
            val msg = if (lockSec > 0L) "محاولات خاطئة متكررة — تم القفل مؤقتاً لـ $lockSec ثانية" else "بيانات الدخول غير صحيحة"
            onResult(false, msg)
        } catch (e: Exception) {
            vm._isLoadingState.value = false
            onResult(false, e.message ?: "فشل تسجيل الدخول")
        }
    }
}

internal fun AdminAuthAndSystemDelegate.loginOwnerSecureImpl(
    email: String,
    password: String,
    rememberMe: Boolean = true,
    onResult: (success: Boolean, errorMessage: String?) -> Unit
) {
    vm.viewModelScope.launch {
        val preLockRemaining = checkLockoutRemainingSec()
        if (preLockRemaining > 0L) {
            onResult(false, "محاولات خاطئة متكررة — تم القفل مؤقتاً لـ $preLockRemaining ثانية")
            return@launch
        }
        try {
            vm._isLoadingState.value = true
            val trimmedEmail = email.trim()
            val trimmedPass = password.trim()

            val verifiedRole = AdminSecurityManager.verifyCredentials(
                username = trimmedEmail,
                passwordAttempt = trimmedPass,
                settings = vm.appState._settings.value,
                context = vm.application,
                supervisors = vm.appState._supervisors.value,
                preferredRole = "OWNER"
            )

            if (verifiedRole == "OWNER") {
                resetLoginLockout()
                SecureAdminStorage.storeCredentials(
                    context = vm.application,
                    ownerEmail = trimmedEmail,
                    ownerPassword = trimmedPass
                )

                if (rememberMe) {
                    vm.secureStorage.saveAdminSession(
                        AdminSession(
                            uid = EntityIdGenerator.generate("OWN"),
                            email = trimmedEmail,
                            loginTime = System.currentTimeMillis(),
                            refreshToken = "OWNER_SESSION",
                            role = "OWNER",
                            permissions = listOf("ALL")
                        )
                    )
                }
                if (!com.example.BuildConfig.DEBUG && com.example.security.SecurityManager.isDeviceCompromised()) {
                    recordAuditLog("SECURITY_WARNING", "Owner sign-in from rooted or hooked environment")
                }
                vm._adminRole.value = "OWNER"
                vm._supervisorPermissions.value = listOf("ALL")
                ensurePasswordRecoveryListenerIfStaff("OWNER")
                refreshStaffRealtimeListeners()
                vm._isLoadingState.value = false
                AdminSecurityManager.consumePendingVerificationNotice()?.let { notice ->
                    vm.mainViewModel.triggerNotification(notice)
                }
                onResult(true, null)
                return@launch
            }

            val remaining = checkLockoutRemainingSec()
            if (remaining > 0L) {
                vm._isLoadingState.value = false
                onResult(false, "محاولات خاطئة متكررة — تم القفل مؤقتاً لـ $remaining ثانية")
                return@launch
            }

            val lockSec = recordLoginFailure()
            vm._isLoadingState.value = false
            val msg = if (lockSec > 0L) "محاولات خاطئة متكررة — تم القفل مؤقتاً لـ $lockSec ثانية" else "بيانات دخول المالك غير صحيحة"
            onResult(false, msg)
        } catch (e: Exception) {
            vm._isLoadingState.value = false
            onResult(false, e.message ?: "فشل تسجيل الدخول")
        }
    }
}

internal fun AdminAuthAndSystemDelegate.loginSupervisorSecureImpl(
    usernameOrEmail: String,
    passcode: String,
    rememberMe: Boolean = true,
    onResult: (success: Boolean, errorMessage: String?) -> Unit
) {
    vm.viewModelScope.launch {
        val remaining = checkLockoutRemainingSec()
        if (remaining > 0L) {
            onResult(false, "تم تقييد المحاولات مؤقتاً لأمان الحساب. انتظر $remaining ثانية")
            return@launch
        }
        try {
            vm._isLoadingState.value = true
            val trimmedEmail = usernameOrEmail.trim()
            val trimmedPass = passcode.trim()
            if (trimmedEmail.isBlank() || !trimmedEmail.contains("@") || trimmedPass.isBlank()) {
                vm._isLoadingState.value = false
                onResult(false, "يرجى إدخال البريد الإلكتروني المسجّل للمشرف وكلمة المرور.")
                return@launch
            }

            val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
            val authResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                auth.signInWithEmailAndPassword(trimmedEmail, trimmedPass).await()
            }
            val fbUser = authResult.user
            if (fbUser == null || fbUser.isAnonymous) {
                recordLoginFailure()
                vm._isLoadingState.value = false
                onResult(false, "بيانات دخول المشرف غير صحيحة")
                return@launch
            }

            val uid = fbUser.uid
            val tokenResult = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                fbUser.getIdToken(true).await()
            }
            val claimRole = AdminSecurityManager.resolveRoleFromFirebaseClaims(tokenResult.claims)
            val supDoc = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("supervisors")
                    .document(uid)
                    .get()
                    .await()
            }

            val docActive = supDoc.exists() && supDoc.getBoolean("isActive") != false
            val isAuthorizedSupervisor = docActive || claimRole == "SUPERVISOR" || claimRole in fullAccessRoles
            if (!isAuthorizedSupervisor) {
                auth.signOut()
                val lockSec = recordLoginFailure()
                vm._isLoadingState.value = false
                val msg = if (lockSec > 0L) "محاولات خاطئة متكررة — تم القفل مؤقتاً لـ $lockSec ثانية" else "هذا الحساب غير مفعّل كمشرف في النظام."
                onResult(false, msg)
                return@launch
            }

            val verifiedRole = claimRole ?: (supDoc.getString("role")?.uppercase()?.takeIf { it.isNotBlank() } ?: "SUPERVISOR")
            @Suppress("UNCHECKED_CAST")
            val docPerms = (supDoc.get("permissions") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            val perms = resolveCachedRolePermissions(
                role = verifiedRole,
                sessionPerms = docPerms
            )

            resetLoginLockout()
            if (rememberMe) {
                vm.secureStorage.saveAdminSession(
                    AdminSession(
                        uid = uid,
                        email = trimmedEmail,
                        loginTime = System.currentTimeMillis(),
                        refreshToken = "SUPERVISOR_SESSION",
                        role = verifiedRole,
                        permissions = perms
                    )
                )
            }

            vm._adminRole.value = verifiedRole
            vm._supervisorPermissions.value = perms
            ensurePasswordRecoveryListenerIfStaff(verifiedRole)
            refreshStaffRealtimeListeners()
            if (verifiedRole.uppercase() !in fullAccessRoles) {
                refreshAdminMatrixPermissionsFromFirestore(verifiedRole, docPerms)
            }
            vm._isLoadingState.value = false
            onResult(true, null)
        } catch (e: Exception) {
            val lockSec = recordLoginFailure()
            vm._isLoadingState.value = false
            val msg = if (lockSec > 0L) {
                "محاولات خاطئة متكررة — تم القفل مؤقتاً لـ $lockSec ثانية"
            } else {
                e.localizedMessage ?: "بيانات دخول المشرف غير صحيحة"
            }
            onResult(false, msg)
        }
    }
}
