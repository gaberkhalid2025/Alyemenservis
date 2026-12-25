package com.example.ui.screens.register

import androidx.compose.material.icons.automirrored.filled.Send

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.ClipData
import com.example.ui.*
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.sp
import com.example.ui.MainViewModel
import com.example.ui.AppScreens
import com.example.utils.VisualThemePalette
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

// getPasswordResetSecurePrefs moved to PasswordResetWaitingComponents.kt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordResetWaitingScreen(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onBackClick: () -> Unit
) {
    BackHandler { onBackClick() }
    val context = LocalContext.current
    val sp = remember(context) { context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE) }
    
    val targetPhoneFromVm by viewModel.passwordRecoveryWaitingPhone.collectAsStateWithLifecycle()
    val cleanPhone = remember(targetPhoneFromVm, context) {
        val raw = targetPhoneFromVm.ifBlank {
            viewModel.preferenceHelper.getPasswordRecoveryWaitingPhone(context)
        }
        com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(raw).filter { it.isDigit() }
    }

    var status by rememberSaveable { mutableStateOf("PENDING") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var accountName by rememberSaveable { mutableStateOf("صاحب الحساب") }
    var accountType by rememberSaveable { mutableStateOf("حساب معتمد") }
    var showManualPasswordEntry by rememberSaveable { mutableStateOf(false) }
    var isSubmittingLogin by remember { mutableStateOf(false) }
    var enteredPassword by rememberSaveable { mutableStateOf("") }
    val clipboardScope = rememberCoroutineScope()
    var passwordError by remember { mutableStateOf<String?>(null) }
    var isPasswordVisible by remember { mutableStateOf(false) }

    val secureSp = remember(context) {
        try { getPasswordResetSecurePrefs(context) } catch (e: Exception) { null }
    }
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()
    val isResolved = status == "RESOLVED" || status == "APPROVED" || showManualPasswordEntry

    // ⏳ حماية زمنية (30 ثانية) لمنع تعليق زر تسجيل الدخول (القاعدة 7)
    LaunchedEffect(isSubmittingLogin) {
        if (isSubmittingLogin) {
            kotlinx.coroutines.delay(30_000L)
            isSubmittingLogin = false
        }
    }

    // ⏱️ مؤقت إخفاء كلمة المرور (10 ثوانٍ)
    LaunchedEffect(isPasswordVisible) {
        if (isPasswordVisible) {
            kotlinx.coroutines.delay(10_000L)
            isPasswordVisible = false
        }
    }

    // Listen in real-time to Firestore for reset completion
    DisposableEffect(cleanPhone) {
        if (cleanPhone.isBlank()) {
            onDispose { }
        } else {
            val listener = viewModel.observePasswordRecoveryStatus(cleanPhone) { newStatus, newPass, newName, newType ->
                status = newStatus
                newPassword = newPass
                accountName = newName
                accountType = newType
            }
            onDispose { listener?.remove() }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = "🔑 استعادة كلمة المرور",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = themeColors.textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = themeColors.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = themeColors.surface
                )
            )
        },
        containerColor = themeColors.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Main Status Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                border = BorderStroke(
                    1.5.dp,
                    if (isResolved) Color(0xFF10B981) else themeColors.accent.copy(alpha = 0.5f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Glowing Status Icon
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(
                                if (isResolved) Color(0xFF10B981).copy(alpha = 0.2f)
                                else themeColors.accent.copy(alpha = 0.2f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isResolved) Icons.Default.CheckCircle else Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (isResolved) Color(0xFF10B981) else themeColors.accent,
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    if (isResolved) {
                        Text(
                            text = if (status == "RESOLVED" || status == "APPROVED") {
                                "🎉 تم إعادة تعيين كلمة المرور بنجاح!"
                            } else {
                                "🔑 الدخول بكلمة المرور الجديدة"
                            },
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF10B981),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (newPassword.isNotBlank()) {
                                "مرحباً $accountName، قام مدير المنصة بتعيين كلمة المرور الجديدة لحسابك:"
                            } else {
                                "مرحباً $accountName، تمت الموافقة على إعادة تعيين كلمة المرور لحسابك. يرجى إدخال كلمة المرور الجديدة للدخول:"
                            },
                            fontSize = 12.sp,
                            color = themeColors.textSecondary,
                            textAlign = TextAlign.Center
                        )

                        if (newPassword.isNotBlank()) {
                            PasswordResetNewPasswordBox(
                                context = context,
                                newPassword = newPassword,
                                isPasswordVisible = isPasswordVisible,
                                themeColors = themeColors,
                                clipboardScope = clipboardScope,
                                onToggleVisibility = { isPasswordVisible = !isPasswordVisible }
                            )
                        }

                        // Direct Login Button
                        OutlinedTextField(
                            value = enteredPassword,
                            onValueChange = { 
                                enteredPassword = it
                                passwordError = null
                            },
                            label = { Text("أدخل كلمة المرور الجديدة للتأكيد") },
                            visualTransformation = PasswordVisualTransformation(),
                            isError = passwordError != null,
                            supportingText = { passwordError?.let { Text(it) } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = themeColors.textPrimary,
                                unfocusedTextColor = themeColors.textPrimary,
                                focusedBorderColor = themeColors.accent,
                                unfocusedBorderColor = Color.Gray
                            )
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                val cleanEntered = enteredPassword.trim()
                                val cleanExpected = newPassword.trim()
                                if (cleanEntered.isBlank()) {
                                    passwordError = "❌ يرجى إدخال كلمة المرور الجديدة"
                                    return@Button
                                }
                                if (cleanPhone.length < 7) {
                                    passwordError = "❌ رقم الهاتف غير صالح، يرجى العودة وإعادة المحاولة"
                                    return@Button
                                }
                                if (cleanExpected.isNotBlank() && cleanEntered != cleanExpected && !com.example.utils.SecureHasher.verifyPassword(cleanEntered, cleanExpected)) {
                                    passwordError = "❌ كلمة المرور المدخلة غير مطابقة لكلمة المرور الجديدة"
                                    return@Button
                                }
                                isSubmittingLogin = true
                                viewModel.searchAccountForRestore(cleanPhone) { match ->
                                    val resolvedType = match?.type?.takeIf { it.isNotBlank() } ?: "CLIENT"
                                    viewModel.verifyRestorePassword(cleanPhone, resolvedType, cleanEntered) { isVerified ->
                                        isSubmittingLogin = false
                                        if (!isVerified) {
                                            passwordError = "❌ كلمة المرور غير صحيحة أو لم تكتمل مزامنة التعيين بعد"
                                            return@verifyRestorePassword
                                        }
                                        val resolvedName = match?.provider?.name?.takeIf { it.isNotBlank() }
                                            ?: match?.store?.name?.takeIf { it.isNotBlank() }
                                            ?: match?.property?.title?.takeIf { it.isNotBlank() }
                                            ?: match?.job?.companyName?.takeIf { it.isNotBlank() }
                                            ?: match?.job?.title?.takeIf { it.isNotBlank() }
                                            ?: accountName.takeIf { it.isNotBlank() }
                                            ?: match?.name?.takeIf { it.isNotBlank() }
                                            ?: "مستخدم"
                                        val provArea = match?.provider?.area?.takeIf { it.isNotBlank() }
                                            ?: match?.store?.cityId?.takeIf { it.isNotBlank() }
                                            ?: match?.property?.cityId?.takeIf { it.isNotBlank() }
                                            ?: match?.job?.cityId?.takeIf { it.isNotBlank() }
                                            ?: "اليمن"
                                        viewModel.setUserSessionDetails(context, resolvedName, cleanPhone, provArea)
                                        viewModel.setJoinRequestPhone(context, cleanPhone)
                                        val resolvedAccountId = match?.provider?.id ?: match?.store?.id ?: match?.property?.id ?: match?.job?.id ?: ""

                                        sp.edit()
                                            .putBoolean("is_account_logged_in", true)
                                            .putString("user_account_type", resolvedType)
                                            .putString("logged_account_id", resolvedAccountId)
                                            .remove("password_recovery_waiting_phone")
                                            .apply()

                                        secureSp?.edit()
                                            ?.putBoolean("is_account_logged_in", true)
                                            ?.putString("user_account_type", resolvedType)
                                            ?.putString("logged_account_id", resolvedAccountId)
                                            ?.apply()

                                        viewModel.setPasswordRecoveryWaitingPhone("")

                                        if (viewModel.adminRole.value !in listOf("OWNER", "ADMIN", "SUPERVISOR")) {
                                            viewModel.authViewModel.setAdminRole(when (resolvedType.uppercase()) {
                                                "PROVIDER", "TECHNICIAN" -> "PROVIDER"
                                                "MALL" -> "MALL_OWNER"
                                                "STORE", "RESTAURANT", "MEDICAL" -> "STORE_OWNER"
                                                "PROPERTY" -> "PROPERTY_OWNER"
                                                "JOB", "JOB_POSTER" -> "JOB_POSTER"
                                                "CLIENT" -> "CLIENT"
                                                else -> "GUEST"
                                            })
                                        }

                                        val targetDest = if (match?.provider != null) {
                                            if (match.provider.isDeleted) viewModel.restoreProvider(match.provider.id)
                                            viewModel.selectedProvider = match.provider
                                            viewModel.selectedStore = null
                                            viewModel.selectedProperty = null
                                            viewModel.selectedJob = null
                                            AppScreens.DYNAMIC_PROFILE
                                        } else if (match?.store != null) {
                                            if (match.store.isDeleted) viewModel.restoreStore(match.store.id)
                                            viewModel.selectedStore = match.store
                                            viewModel.selectedProvider = null
                                            viewModel.selectedProperty = null
                                            viewModel.selectedJob = null
                                            AppScreens.DYNAMIC_PROFILE
                                        } else if (match?.property != null) {
                                            if (match.property.isDeleted) viewModel.restoreProperty(match.property.id)
                                            viewModel.selectedProperty = match.property
                                            viewModel.selectedProvider = null
                                            viewModel.selectedStore = null
                                            viewModel.selectedJob = null
                                            AppScreens.DYNAMIC_PROFILE
                                        } else if (match?.job != null) {
                                            if (match.job.isDeleted) viewModel.restoreJob(match.job.id)
                                            viewModel.selectedJob = match.job
                                            viewModel.selectedProvider = null
                                            viewModel.selectedStore = null
                                            viewModel.selectedProperty = null
                                            AppScreens.DYNAMIC_PROFILE
                                        } else {
                                            viewModel.selectedProvider = null
                                            viewModel.selectedStore = null
                                            viewModel.selectedProperty = null
                                            viewModel.selectedJob = null
                                            AppScreens.USER_BROWSE
                                        }
                                        viewModel.navigateAndRemoveScreens(
                                            targetScreen = targetDest,
                                            screensToRemove = listOf(AppScreens.REGISTER_FORM, AppScreens.PASSWORD_RESET_WAITING, "REGISTER", "REGISTER_FORM", "PASSWORD_RESET_WAITING")
                                        )
                                        Toast.makeText(context, "🔓 أهلاً بك، تم تسجيل الدخول إلى حسابك!", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            enabled = !isSubmittingLogin
                        ) {
                            Text(
                                text = if (isSubmittingLogin) "جاري الدخول..." else "تسجيل الدخول ومتابعة ملفي الشخصي 🔓",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    } else {
                        PasswordResetPendingContent(
                            cleanPhone = cleanPhone,
                            accountType = accountType,
                            themeColors = themeColors,
                            onShowManualEntry = { showManualPasswordEntry = true }
                        )
                    }
                }
            }

            // Quick Contact with Admin Card
            PasswordResetQuickContactCard(
                context = context,
                viewModel = viewModel,
                cleanPhone = cleanPhone,
                supportWhatsapp = settingsState.supportWhatsapp,
                themeColors = themeColors
            )

            // Return to Home Button (preserves waiting state across app restarts)
            OutlinedButton(
                onClick = onBackClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                border = BorderStroke(1.dp, Color.Gray)
            ) {
                Text("العودة إلى الصفحة الرئيسية 🏠", fontSize = 12.sp, color = Color.White, maxLines = 1, softWrap = false)
            }

            // Explicit cancel action so users can switch phone or return to registration if needed
            TextButton(
                onClick = {
                    viewModel.preferenceHelper.setPasswordRecoveryWaitingPhone(context, "")
                    viewModel.setPasswordRecoveryWaitingPhone("")
                    onBackClick()
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = "إلغاء طلب الاستعادة والعودة للتسجيل",
                    fontSize = 12.sp,
                    color = Color(0xFFF87171),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
