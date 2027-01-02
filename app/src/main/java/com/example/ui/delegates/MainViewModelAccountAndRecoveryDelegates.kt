package com.example.ui

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.data.models.*
import com.example.utils.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

fun MainViewModel.submitJoinForm(
    context: Context,
    name: String, phone: String, catId: String, area: String,
    neighborhood: String, photoPath: String, idCardPath: String, gpsCoords: String,
    workPhotos: List<String> = emptyList(),
    customCategoryName: String = "",
    password: String = "",
    productAttachmentsJson: String = "",
    onSubmissionResult: ((Boolean) -> Unit)? = null
) {
    registrationHelper.submitJoinForm(
        context = context,
        scope = viewModelScope,
        name = name,
        phone = phone,
        catId = catId,
        area = area,
        neighborhood = neighborhood,
        photoPath = photoPath,
        idCardPath = idCardPath,
        gpsCoords = gpsCoords,
        workPhotos = workPhotos,
        customCategoryName = customCategoryName,
        password = password,
        productAttachmentsJson = productAttachmentsJson,
        checkDuplicate = { checkAndGetDuplicateAccountType(it, "") },
        logAdminActivity = { logAdminActivity(it) },
        triggerNotification = { triggerNotification(it) },
        addApplicantNotification = { title, msg, type, targetVal ->
            addNotification(
                title = title,
                message = msg,
                targetType = type,
                targetValue = targetVal
            )
        },
        onPendingAdded = { newReq ->
            val currentPending = _pendingProviders.value.filter { it.id != newReq.id }.toMutableList()
            currentPending.add(newReq)
            _pendingProviders.value = currentPending
            val currentTechs = _pendingTechnicians.value.filter { it.id != newReq.id }.toMutableList()
            currentTechs.add(newReq)
            _pendingTechnicians.value = currentTechs
        },
        onStoreAdded = { newStore ->
            val sList = _stores.value.toMutableList()
            sList.removeAll { it.id == newStore.id }
            sList.add(newStore)
            _stores.value = sList
        },
        onPropertyAdded = { newProp ->
            val pList = _properties.value.toMutableList()
            pList.removeAll { it.id == newProp.id }
            pList.add(newProp)
            _properties.value = pList
        },
        onJobAdded = { newJob ->
            val jList = _jobs.value.toMutableList()
            jList.removeAll { it.id == newJob.id }
            jList.add(newJob)
            _jobs.value = jList
        },
        onClientAdded = { userMap ->
            val uList = _registeredUsersList.value.toMutableList()
            uList.removeAll { it["phone"] == userMap["phone"] }
            uList.add(userMap)
            _registeredUsersList.value = uList
        },
        onJoinRequestPhoneUpdated = { _joinRequestPhone.value = it },
        onNavigateToScreen = { _currentScreen.value = it },
        onSubmissionResult = onSubmissionResult
    )
}

fun MainViewModel.registerClientUser(name: String, phone: String, residence: String, password: String = "") {
    registrationHelper.registerClientUser(name, phone, residence, password) { userMap ->
        val uList = _registeredUsersList.value.toMutableList()
        uList.removeAll { it["phone"] == userMap["phone"] }
        uList.add(userMap)
        _registeredUsersList.value = uList
    }
}

fun MainViewModel.cancelOrResetJoinRequest(context: Context) {
    registrationHelper.cancelOrResetJoinRequest(
        context = context,
        phone = _joinRequestPhone.value,
        pendingProviders = _pendingProviders.value,
        onPendingRemoved = { id ->
            _pendingProviders.value = _pendingProviders.value.filter { it.id != id }
        },
        onPhoneCleared = { _joinRequestPhone.value = "" },
        onGoBack = { goBack() }
    )
}

fun MainViewModel.setJoinRequestPhone(context: Context, phone: String) {
    registrationHelper.setJoinRequestPhone(context, phone) {
        _joinRequestPhone.value = it
    }
}

fun MainViewModel.setPasswordRecoveryWaitingPhone(phone: String) = authViewModel.setPasswordRecoveryWaitingPhone(phone)
fun MainViewModel.resetRegistrationState() = authViewModel.resetRegistrationState()
fun MainViewModel.searchAccountForRestore(cleanPhone: String, onResult: (MainViewModel.RestoreAccountMatch?) -> Unit) {
    accountRecoveryHelper.searchAccountForRestore(cleanPhone, onResult)
}
fun MainViewModel.searchAllAccountsForRestore(cleanPhone: String, onResult: (List<MainViewModel.RestoreAccountMatch>) -> Unit) {
    accountRecoveryHelper.searchAllAccountsForRestore(cleanPhone, onResult)
}

fun MainViewModel.verifyRestorePassword(cleanPhone: String, accountType: String, passwordInput: String, onResult: (Boolean) -> Unit) {
    accountRecoveryHelper.verifyRestorePassword(cleanPhone, accountType, passwordInput, onResult)
}

fun MainViewModel.requestPasswordReset(
    context: Context,
    phone: String,
    name: String,
    accountType: String,
    channel: String = "IN_APP_CHAT",
    onResult: (Boolean) -> Unit
) {
    accountRecoveryHelper.requestPasswordReset(
        context = context,
        phone = phone,
        name = name,
        accountType = accountType,
        onPasswordWaitingPhoneSet = { setPasswordRecoveryWaitingPhone(it) },
        triggerNotification = { triggerNotification(it) },
        onResult = onResult,
        channel = channel
    )
}

fun MainViewModel.adminResolvePasswordReset(
    context: Context,
    phone: String,
    newPassword: String = "",
    onResult: (Boolean) -> Unit
) {
    accountRecoveryHelper.adminResolvePasswordReset(
        context = context,
        phone = phone,
        newPassword = newPassword,
        onResult = onResult
    )
}

fun MainViewModel.adminResolvePasswordResetWithTemp(
    context: Context,
    phone: String,
    onResult: (Boolean, String) -> Unit
) {
    accountRecoveryHelper.adminResolvePasswordResetWithTemp(
        context = context,
        phone = phone,
        onResult = onResult
    )
}

fun MainViewModel.isUserLoggedIn(context: Context): Boolean {
    val isLoggedIn = preferenceHelper.isAccountLoggedIn(context)
    val phone = currentUserPhone.value
    return isLoggedIn || (phone.isNotBlank() && currentUserId.value != "guest" && currentUserId.value.isNotBlank())
}

fun MainViewModel.restoreUserAccountByPhoneAndPassword(
    context: Context,
    phone: String,
    password: String,
    onResult: (Boolean, String) -> Unit
) {
    val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
    val cleanPassword = password.trim()
    if (cleanPhone.length < 7 || cleanPassword.isBlank()) {
        onResult(false, "يرجى إدخال رقم الهاتف وكلمة المرور بشكل صحيح")
        return
    }
    val phoneVariants = listOf(cleanPhone, "0$cleanPhone", "+967$cleanPhone", "967$cleanPhone", "00967$cleanPhone")
        .filter { it.isNotBlank() }
        .distinct()
        .take(10)

    fun finalizeRestore(authUid: String = "") {
        viewModelScope.launch {
            val activeFbUser = auth.currentUser
            if (activeFbUser == null || activeFbUser.isAnonymous) {
                onResult(false, "تعذر التحقق من جلسة المصادقة لاستعادة الحساب")
                return@launch
            }
            var restoredName = ""
            var restoredCity = "اليمن"
            for (col in listOf("users", "registered_users", "providers", "stores", "properties", "jobs")) {
                val snap = runCatching {
                    db.collection(col).whereIn("phone", phoneVariants).limit(5).get().await()
                }.getOrNull()
                snap?.documents?.forEach { doc ->
                    if (restoredName.isBlank()) {
                        restoredName = doc.getString("name")?.takeIf { it.isNotBlank() }
                            ?: doc.getString("fullName")?.takeIf { it.isNotBlank() }
                            ?: doc.getString("title")?.takeIf { it.isNotBlank() }
                            ?: ""
                    }
                    if (restoredCity == "اليمن") {
                        restoredCity = doc.getString("city")?.takeIf { it.isNotBlank() }
                            ?: doc.getString("area")?.takeIf { it.isNotBlank() }
                            ?: doc.getString("cityId")?.takeIf { it.isNotBlank() }
                            ?: "اليمن"
                    }
                    runCatching {
                        doc.reference.update(mapOf("isDeleted" to false, "deleted" to false)).await()
                    }
                }
            }
            val effectiveUid = authUid.ifBlank { activeFbUser.uid }
            if (effectiveUid.isNotBlank()) {
                runCatching {
                    adminViewModel.crud.updateFields("users", effectiveUid, mapOf("isDeleted" to false))
                }
            }
            setUserSessionDetails(context, restoredName.ifBlank { "عميل" }, cleanPhone, restoredCity)
            context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("is_account_logged_in", true)
                .apply()
            onResult(true, "تم استعادة الحساب بنجاح!")
        }
    }

    val primaryEmail = getAuthEmailForPhone(cleanPhone)
    val legacyEmail = "usr_$cleanPhone@yemen-services.app"
    val altEmail = "$cleanPhone@yemen-services.app"
    auth.signInWithEmailAndPassword(primaryEmail, cleanPassword)
        .addOnSuccessListener { authResult ->
            finalizeRestore(authResult.user?.uid ?: "")
        }
        .addOnFailureListener {
            auth.signInWithEmailAndPassword(legacyEmail, cleanPassword)
                .addOnSuccessListener { authResult ->
                    finalizeRestore(authResult.user?.uid ?: "")
                }
                .addOnFailureListener {
                    auth.signInWithEmailAndPassword(altEmail, cleanPassword)
                        .addOnSuccessListener { authResult ->
                            finalizeRestore(authResult.user?.uid ?: "")
                        }
                        .addOnFailureListener { authErr ->
                            accountRecoveryHelper.verifyRestorePassword(cleanPhone, "CLIENT", cleanPassword) { verified ->
                                if (verified) {
                                    auth.createUserWithEmailAndPassword(primaryEmail, cleanPassword)
                                        .addOnSuccessListener { created ->
                                            finalizeRestore(created.user?.uid ?: "")
                                        }
                                        .addOnFailureListener {
                                            val curUser = auth.currentUser
                                            if (curUser != null && !curUser.isAnonymous) {
                                                finalizeRestore(curUser.uid)
                                            } else {
                                                onResult(false, authErr.localizedMessage ?: "تعذر تأمين جلسة المصادقة لاستعادة الحساب")
                                            }
                                        }
                                } else {
                                    onResult(false, authErr.localizedMessage ?: "فشل التحقق من كلمة المرور أو رقم الهاتف")
                                }
                            }
                        }
                }
        }
}

fun MainViewModel.restoreGuestUser(context: Context, phone: String, password: String, onResult: (Boolean, String) -> Unit) {
    restoreUserAccountByPhoneAndPassword(context, phone, password, onResult)
}

fun MainViewModel.loginUserDirectly(context: Context, phone: String, password: String) = authViewModel.loginUserDirectly(context, phone, password)
fun MainViewModel.showBackdoorDialog() = authViewModel.showBackdoorDialog()
fun MainViewModel.dismissBackdoorDialog() = authViewModel.dismissBackdoorDialog()
fun MainViewModel.setSupervisorSession(sup: SupervisorEntity) {
    authViewModel.setSupervisorSession(sup)
    adminViewModel._adminRole.value = "SUPERVISOR"
    adminViewModel._supervisorPermissions.value = sup.permissions
}
fun MainViewModel.hasAdminPermission(permissionKey: String): Boolean = authViewModel.hasAdminPermission(permissionKey)
fun MainViewModel.updateSupervisorPermissions(id: String, permissions: List<String>) = authViewModel.updateSupervisorPermissions(id, permissions)
fun MainViewModel.removeSupervisor(id: String) = authViewModel.removeSupervisor(id)

val MainViewModel.isProviderUser: Boolean get() = adminRole.value == "PROVIDER" || adminRole.value == "TECHNICIAN"
val MainViewModel._currentSupervisorPermissions get() = authViewModel._currentSupervisorPermissions
val MainViewModel.currentSupervisorPermissions get() = authViewModel.currentSupervisorPermissions

fun MainViewModel.verifyAdminOrOwnerPassword(password: String, adminPass: String = "", ownerPass: String = ""): Boolean {
    val effectiveAdmin = adminPass
    val effectiveOwner = ownerPass
    if (authViewModel.verifyAdminOrOwnerPassword(password, effectiveAdmin, effectiveOwner)) {
        return true
    }
    val ctx = appContext
    return if (ctx != null) {
        SecureAdminStorage.verifyStoredPasswordOnly(ctx, password)
    } else {
        false
    }
}

fun MainViewModel.setUserSessionDetails(context: Context, name: String, phone: String, residence: String = "اليمن") {
    authViewModel.setUserSessionDetails(context, name, phone, residence)
}

fun MainViewModel.registerGuestUser(
    context: Context,
    name: String,
    phone: String,
    residence: String,
    password: String = "",
    confirmPassword: String = password
) {
    authViewModel.registerGuestUser(context, name, phone, residence, password, confirmPassword)
}

fun MainViewModel.toggleFavorite(id: String) {
    val current = _favoriteIds.value.toMutableSet()
    if (current.contains(id)) {
        current.remove(id)
        triggerNotification("💔 تم إزالة العنصر من المفضلة")
    } else {
        current.add(id)
        triggerNotification("💖 تم إضافة العنصر إلى المفضلة")
    }
    _favoriteIds.value = current
    appContext?.let { ctx ->
        runCatching {
            ctx.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
                .edit()
                .putStringSet("favorite_ids_set", current.toSet())
                .apply()
        }
    }
}

fun MainViewModel.addSupervisor(
    name: String,
    role: String,
    passcode: String,
    permissions: List<String> = emptyList(),
    email: String = ""
) = authViewModel.addSupervisor(name, role, passcode, permissions, email)

fun MainViewModel.editSupervisor(id: String, name: String, role: String, passcode: String, permissions: List<String> = emptyList()) =
    authViewModel.editSupervisor(id, name, role, passcode, permissions)
