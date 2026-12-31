@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.ui.screens.admin

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.AdminPermissionsRegistry
import com.example.ui.*
import com.example.ui.viewmodels.AdminViewModel
import com.example.utils.PermissionGuard
import com.example.utils.VisualThemePalette

// Tab access rules moved to AdminPanelTabsAndAccess.kt

@Composable
fun AdminSecureLoginScreen(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    context: Context,
    onAuthenticated: (role: String, defaultTab: String) -> Unit
) {
    var accountType by rememberSaveable { mutableStateOf("ADMIN") }
    var emailInput by rememberSaveable { mutableStateOf("") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var loginError by rememberSaveable { mutableStateOf<String?>(null) }
    var isLoginLoading by remember { mutableStateOf(false) }
    var rememberMe by rememberSaveable { mutableStateOf(true) }

    val adminViewModelForLogin: AdminViewModel = viewModel.adminViewModel

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(
                    themeColors.accent.copy(alpha = 0.15f),
                    RoundedCornerShape(20.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.AdminPanelSettings,
                contentDescription = "قفل الأدمن",
                tint = themeColors.accent,
                modifier = Modifier.size(40.dp)
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            "لوحة تحكم الإدارة العليا",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = themeColors.textPrimary
        )

        Text(
            "🔒 محمي بواسطة Firebase Auth + Custom Claims",
            fontSize = 11.sp,
            color = themeColors.textSecondary,
            modifier = Modifier.padding(top = 4.dp),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { accountType = "ADMIN" },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (accountType == "ADMIN") themeColors.accent else themeColors.surface
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    "🛡️ أدمن",
                    color = if (accountType == "ADMIN") themeColors.scheme.onTertiary else themeColors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = { accountType = "OWNER" },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (accountType == "OWNER") themeColors.accent else themeColors.surface
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    "👑 مالك",
                    color = if (accountType == "OWNER") themeColors.scheme.onTertiary else themeColors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = { accountType = "SUPERVISOR" },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (accountType == "SUPERVISOR") themeColors.accent else themeColors.surface
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    "👮 مشرف",
                    color = if (accountType == "SUPERVISOR") themeColors.scheme.onTertiary else themeColors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = emailInput,
            onValueChange = {
                emailInput = it.trim()
                loginError = null
            },
            label = { Text(if (accountType == "SUPERVISOR") "اسم المستخدم أو معرف المشرف" else "البريد الإلكتروني") },
            leadingIcon = {
                Icon(
                    if (accountType == "SUPERVISOR") Icons.Default.Person else Icons.Default.Email,
                    null,
                    tint = Color(0xFFF59E0B)
                )
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = if (accountType == "SUPERVISOR") KeyboardType.Text else KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            singleLine = true,
            enabled = !isLoginLoading,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFFF59E0B),
                focusedTextColor = themeColors.textPrimary,
                unfocusedTextColor = themeColors.textPrimary,
                focusedLabelColor = Color(0xFFF59E0B)
            )
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = passwordInput,
            onValueChange = {
                passwordInput = it
                loginError = null
            },
            label = { Text(if (accountType == "SUPERVISOR") "رمز المرور (Passcode)" else "كلمة المرور") },
            leadingIcon = {
                Icon(Icons.Default.Lock, null, tint = Color(0xFFF59E0B))
            },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (accountType == "SUPERVISOR") KeyboardType.NumberPassword else KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "تبديل الرؤية",
                        tint = Color.Gray
                    )
                }
            },
            singleLine = true,
            enabled = !isLoginLoading,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFFF59E0B),
                focusedTextColor = themeColors.textPrimary,
                unfocusedTextColor = themeColors.textPrimary,
                focusedLabelColor = Color(0xFFF59E0B)
            )
        )

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { rememberMe = !rememberMe }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Checkbox(
                checked = rememberMe,
                onCheckedChange = { rememberMe = it },
                colors = CheckboxDefaults.colors(
                    checkedColor = Color(0xFFF59E0B),
                    uncheckedColor = Color.LightGray,
                    checkmarkColor = Color.Black
                )
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "تذكرني على هذا الجهاز",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }

        loginError?.let { error ->
            Spacer(Modifier.height(8.dp))
            Surface(
                color = Color(0xFFEF5350).copy(alpha = 0.15f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, null, tint = Color(0xFFEF5350))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        error,
                        color = Color(0xFFEF5350),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = {
                if (emailInput.isBlank() || passwordInput.isBlank()) {
                    loginError = if (accountType == "SUPERVISOR") {
                        "يرجى إدخال اسم المستخدم ورمز المرور"
                    } else {
                        "يرجى إدخال البريد وكلمة المرور"
                    }
                    return@Button
                }

                isLoginLoading = true
                loginError = null

                when (accountType) {
                    "OWNER" -> {
                        adminViewModelForLogin.loginOwnerSecure(
                            email = emailInput,
                            password = passwordInput,
                            rememberMe = rememberMe
                        ) { success, errorMsg ->
                            isLoginLoading = false
                            if (success) {
                                viewModel.authenticateAdmin(context, "OWNER", rememberMe)
                                viewModel.adminViewModel.loadPendingTechnicians()
                                viewModel.setupRealtimeFirestoreListeners()
                                viewModel.triggerNotification("👑 مرحباً بك في لوحة التحكم (المالك)")
                                onAuthenticated("OWNER", "BACKDOOR")
                            } else {
                                loginError = errorMsg ?: "فشل تسجيل الدخول"
                            }
                        }
                    }

                    "ADMIN" -> {
                        adminViewModelForLogin.loginAdminSecure(
                            email = emailInput,
                            password = passwordInput,
                            rememberMe = rememberMe
                        ) { success, errorMsg ->
                            isLoginLoading = false
                            if (success) {
                                viewModel.authenticateAdmin(context, "ADMIN", rememberMe)
                                viewModel.adminViewModel.loadPendingTechnicians()
                                viewModel.setupRealtimeFirestoreListeners()
                                viewModel.triggerNotification("👑 مرحباً بك في لوحة التحكم")
                                onAuthenticated("ADMIN", "REG_REQ")
                            } else {
                                loginError = errorMsg ?: "فشل تسجيل الدخول"
                            }
                        }
                    }

                    "SUPERVISOR" -> {
                        adminViewModelForLogin.loginSupervisorSecure(
                            usernameOrEmail = emailInput,
                            passcode = passwordInput,
                            rememberMe = rememberMe
                        ) { success, errorMsg ->
                            isLoginLoading = false
                            if (success) {
                                viewModel.authenticateAdmin(context, "SUPERVISOR", rememberMe)
                                viewModel.adminViewModel.loadPendingTechnicians()
                                viewModel.setupRealtimeFirestoreListeners()
                                viewModel.triggerNotification("💼 مرحباً بك في لوحة التحكم (مشرف)")
                                onAuthenticated("SUPERVISOR", "REG_REQ")
                            } else {
                                loginError = errorMsg ?: "بيانات دخول المشرف غير صحيحة"
                            }
                        }
                    }
                }
            },
            enabled = emailInput.isNotBlank() && passwordInput.isNotBlank() && !isLoginLoading,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFF59E0B),
                contentColor = Color.Black,
                disabledContainerColor = if (isLoginLoading) Color(0xFFF59E0B).copy(alpha = 0.88f) else Color(0xFFF59E0B).copy(alpha = 0.35f),
                disabledContentColor = if (isLoginLoading) Color.Black else Color.Black.copy(alpha = 0.6f)
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            if (isLoginLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.Black,
                        strokeWidth = 2.5.dp
                    )
                    Text(
                        "جاري التحقق والدخول...",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.Black
                    )
                }
            } else {
                Icon(Icons.Default.Login, null)
                Spacer(Modifier.width(8.dp))
                Text(
                    "تسجيل الدخول الآمن",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        TextButton(
            onClick = { viewModel.navigateToScreen(AppScreens.USER_BROWSE) }
        ) {
            Text(
                "العودة إلى التطبيق 🏠",
                color = themeColors.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
