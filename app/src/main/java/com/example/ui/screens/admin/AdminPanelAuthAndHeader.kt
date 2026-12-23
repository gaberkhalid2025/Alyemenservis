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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.AdminPermissionsRegistry
import com.example.ui.*
import com.example.ui.viewmodels.AdminViewModel
import com.example.utils.PermissionGuard
import com.example.utils.VisualThemePalette

private val legacyManagePermissionTabAliases: Map<String, Set<String>> = mapOf(
    "MANAGE_REQUESTS" to setOf("REG_REQ"),
    "MANAGE_PROVIDERS" to setOf("PROVIDERS", "MANUAL_ADD"),
    "MANAGE_BOOKINGS" to setOf("BOOKINGS"),
    "MANAGE_RESTAURANTS" to setOf("RESTAURANTS"),
    "MANAGE_NOTIFICATIONS" to setOf("NOTIFICATIONS"),
    "MANAGE_BANNERS" to setOf("BANNERS"),
    "MANAGE_REG_FORMS" to setOf("REG_FORMS_MANAGER"),
    "MANAGE_QUICK_SERVICE" to setOf("QUICK_SERVICE"),
    "MANAGE_ADVANCED_CHAT" to setOf("ADVANCED_CHAT", "CHATS"),
    "MANAGE_THEMES" to setOf("COLORS"),
    "MANAGE_NEW_SECTIONS" to setOf("NEW_SECTION_CREATOR"),
    "MANAGE_MAP" to setOf("MAP_CONTROLS"),
    "MANAGE_STORES" to setOf("STORES"),
    "MANAGE_MALLS" to setOf("STORES"),
    "MANAGE_MEDICAL" to setOf("MEDICAL"),
    "MANAGE_PROPERTIES" to setOf("PROPERTIES"),
    "MANAGE_JOBS" to setOf("JOBS", "APPLICANTS"),
    "MANAGE_CUSTOM_TABS" to setOf("CUSTOM_TABS")
)

internal fun isFullOwnerRole(role: String): Boolean {
    return role.trim().uppercase() in setOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN")
}

fun hasAdminTabAccess(
    tabKey: String,
    adminRole: String,
    supervisorPermissions: List<String>
): Boolean {
    val role = adminRole.trim().uppercase()
    if (role == "GUEST") return false

    // البوابة الخلفية (BACKDOOR) حصرية لمالك التطبيق (OWNER / SUPER_ADMIN / MAIN_ADMIN) فقط
    if (tabKey == "BACKDOOR") return isFullOwnerRole(role)

    if (isFullOwnerRole(role)) return true

    if (com.example.security.AdminPermissionResolver.hasAccess(supervisorPermissions, tabKey)) {
        return true
    }

    if (PermissionGuard.hasPermission(role, tabKey, supervisorPermissions)) return true

    val matchesLegacyAlias = supervisorPermissions.any { permKey ->
        legacyManagePermissionTabAliases[permKey]?.contains(tabKey) == true
    }
    if (matchesLegacyAlias) return true

    val hasGranularPermissionInTabCategory = AdminPermissionsRegistry.allPermissions.any { item ->
        item.category.tabKey == tabKey && item.key in supervisorPermissions
    }
    if (hasGranularPermissionInTabCategory) return true

    // تبويبات البيانات والوظائف المشتركة عند امتلاك صلاحية القطاع المرتبط
    return when (tabKey) {
        "APPLICANTS" -> hasAdminTabAccess("JOBS", role, supervisorPermissions)
        "PASSWORDS_RESET" -> supervisorPermissions.any { it == "PASSWORDS_RESET" || it.startsWith("PASS_") }
        else -> false
    }
}

fun buildAdminTabsForRole(
    adminRole: String,
    supervisorPermissions: List<String>
): List<Triple<String, String, String>> {
    val totalPermsCount = AdminPermissionsRegistry.allPermissions.size
    val baseTabs = listOf(
        Triple("REG_REQ", "2️⃣ ⌛ طلبات الانضمام والاعتماد", "OPERATIONS"),
        Triple("MANUAL_ADD", "3️⃣ ➕ الإضافة اليدوية", "ENTITIES"),
        Triple("STORES", "4️⃣ 🏪 المحلات والمراكز التجارية", "ENTITIES"),
        Triple("RESTAURANTS", "5️⃣ 🍔 المطاعم والكافيهات", "ENTITIES"),
        Triple("MEDICAL", "6️⃣ 🏥 المراكز الطبية والعيادات", "ENTITIES"),
        Triple("PROPERTIES", "7️⃣ 🏠 العقارات والأراضي", "ENTITIES"),
        Triple("JOBS", "8️⃣ 💼 إعلانات الوظائف", "ENTITIES"),
        Triple("APPLICANTS", "9️⃣ 📄 المتقدمين للوظائف", "OPERATIONS"),
        Triple("STATS", "🔟 📊 الإحصائيات الشاملة", "SYSTEM"),
        Triple("BOOKINGS", "1️⃣1️⃣ 📅 نظام الحجوزات والطلبات", "OPERATIONS"),
        Triple("CHATS", "1️⃣2️⃣ 💬 رقابة وإدارة المحادثات", "OPERATIONS"),
        Triple("PROVIDERS", "1️⃣3️⃣ 👥 أعضاء الدليل والتميز", "ENTITIES"),
        Triple("PASSWORDS_RESET", "1️⃣4️⃣ 🔑 إعادة تعيين كلمات المرور", "SECURITY"),
        Triple("BANNERS", "1️⃣5️⃣ 📢 البنرات الإعلانية والتوجيه", "CUSTOMIZATION"),
        Triple("CATEGORIES", "1️⃣6️⃣ 🗂️ تحكم الأقسام والتصنيفات", "ENTITIES"),
        Triple("CITIES", "1️⃣7️⃣ 🗺️ تحكم المدن والمحافظات", "SYSTEM"),
        Triple("COMPLAINTS", "1️⃣8️⃣ ⚠️ الشكاوى والبلاغات", "OPERATIONS"),
        Triple("VIP", "1️⃣9️⃣ 🏆 ترقيات واشتراكات VIP", "OPERATIONS"),
        Triple("SUPERVISORS", "2️⃣0️⃣ 🛡️ المشرفين ومصفوفة الصلاحيات ($totalPermsCount)", "SECURITY"),
        Triple("COLORS", "2️⃣1️⃣ 🎨 تخصيص الألوان والمظهر", "CUSTOMIZATION"),
        Triple("NOTIFICATIONS", "2️⃣2️⃣ 🔔 بث وإدارة الإشعارات", "OPERATIONS"),
        Triple("BACKUP", "2️⃣3️⃣ 💾 النسخ الاحتياطي والمزامنة", "SYSTEM"),
        Triple("CLEAN", "2️⃣4️⃣ 🧹 تنظيف وتهيئة البيانات", "SYSTEM"),
        Triple("REVIEWS", "2️⃣5️⃣ ⭐ إدارة التقييمات والتعليقات", "OPERATIONS"),
        Triple("CALLS", "2️⃣6️⃣ 📞 مراقبة سجلات المكالمات", "OPERATIONS"),
        Triple("COUPONS", "2️⃣7️⃣ 🎫 إدارة الكوبونات والخصومات", "OPERATIONS"),
        Triple("BLOCKED", "2️⃣8️⃣ 🚫 قائمة المحظورين المركزية", "SECURITY"),
        Triple("DELETED", "2️⃣9️⃣ 🗑️ سلة المحذوفات المركزية", "SYSTEM"),
        Triple("PAYMENTS", "3️⃣0️⃣ 💳 المدفوعات ونظام المحافظ", "OPERATIONS"),
        Triple("CUSTOM_TABS", "3️⃣1️⃣ 📑 التبويبات المخصصة للملفات", "CUSTOMIZATION"),
        Triple("GOLDEN_ICONS", "3️⃣2️⃣ 👑 الأيقونات الذهبية والخطوط", "CUSTOMIZATION"),
        Triple("ADVANCED_CHAT", "3️⃣3️⃣ ⚡ الدردشات المتقدمة", "OPERATIONS"),
        Triple("CARD_CUSTOMIZER", "3️⃣4️⃣ 🎛️ تخصيص أزرار وأشكال البطاقات", "CUSTOMIZATION"),
        Triple("NEW_SECTION_CREATOR", "3️⃣5️⃣ ➕ إنشاء الأقسام الجديدة", "ENTITIES"),
        Triple("REG_FORMS_MANAGER", "3️⃣6️⃣ 📋 تخصيص استمارات وشروط التسجيل", "CUSTOMIZATION"),
        Triple("ROLES_PERMISSIONS", "3️⃣7️⃣ 🛡️ الصلاحيات والأدوار ($totalPermsCount)", "SECURITY"),
        Triple("MAP_CONTROLS", "3️⃣8️⃣ 🗺️ التحكم بشاشة الخرائط", "CUSTOMIZATION"),
        Triple("AI_ASSISTANT_PANEL", "3️⃣9️⃣ 🤖 المساعد الذكي وقاموس الصيانة", "CUSTOMIZATION"),
        Triple("ADMIN_PAYMENT_PANEL", "4️⃣0️⃣ 💳 المدفوعات والاشتراكات والربط الشامل", "SYSTEM"),
        Triple("VOICE_CALLS_PANEL", "4️⃣1️⃣ 🎙️ إدارة المكالمات الصوتية", "SYSTEM"),
        Triple("QUICK_SERVICE", "⚡ الخدمات الفورية والفنيين", "OPERATIONS"),
        Triple("FINANCIAL_REPORTS", "📈 تقارير الأرباح", "SYSTEM"),
        Triple("STORAGE_QUOTA", "🗄️ سعة التخزين والكاش", "SYSTEM"),
        Triple("SECURITY_AUDIT", "🛡️ سجل الأمان", "SECURITY"),
        Triple("SYSTEM_SETTINGS", "⚙️ إعدادات النظام", "SYSTEM"),
        Triple("AUTO_DISPATCH", "🧭 التوجيه التلقائي", "OPERATIONS"),
        Triple("API_MANAGEMENT", "🔌 مفاتيح API", "SYSTEM"),
        Triple("MAINTENANCE_MODE", "🚧 وضع الصيانة", "SYSTEM"),
        Triple("DATA_MANAGEMENT", "🏢 الإدارة الشاملة للمنشآت", "ENTITIES")
    )

    val filteredByRole = baseTabs.filter { tab ->
        hasAdminTabAccess(tab.first, adminRole, supervisorPermissions)
    }.toMutableList()

    if (isFullOwnerRole(adminRole.trim().uppercase())) {
        filteredByRole.add(0, Triple("BACKDOOR", "1️⃣ 👑 لوحة المالك المتقدمة", "SECURITY"))
    }
    return filteredByRole
}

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
            color = Color.White
        )

        Text(
            "🔒 محمي بواسطة Firebase Auth + Custom Claims",
            fontSize = 11.sp,
            color = Color.Gray,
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
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    "🛡️ أدمن",
                    color = if (accountType == "ADMIN") Color.Black else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }

            Button(
                onClick = { accountType = "OWNER" },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (accountType == "OWNER") themeColors.accent else themeColors.surface
                ),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    "👑 مالك",
                    color = if (accountType == "OWNER") Color.Black else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }

            Button(
                onClick = { accountType = "SUPERVISOR" },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (accountType == "SUPERVISOR") themeColors.accent else themeColors.surface
                ),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    "👮 مشرف",
                    color = if (accountType == "SUPERVISOR") Color.Black else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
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
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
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
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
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
                    fontSize = 14.sp
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        TextButton(
            onClick = { viewModel.navigateToScreen(AppScreens.USER_BROWSE) }
        ) {
            Text(
                "العودة إلى التطبيق 🏠",
                color = Color.LightGray,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun AdminDashboardTopBar(
    adminRole: String,
    themeColors: VisualThemePalette,
    onLogout: () -> Unit,
    onRefreshListeners: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showUnverifiedBanner by remember {
        mutableStateOf(
            adminRole.trim().uppercase() in setOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN", "ADMIN") &&
                com.example.utils.AdminSecurityManager.isCurrentStaffEmailUnverified()
        )
    }
    var bannerBusy by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "🔐 لوحة التحكم الرئيسية",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = themeColors.accent
            )
            val roleLabel = when (adminRole.trim().uppercase()) {
                "OWNER", "SUPER_ADMIN", "MAIN_ADMIN" -> "👑 مالك التطبيق (صلاحيات كاملة)"
                "ADMIN" -> "🛡️ مدير النظام"
                "SUPERVISOR" -> "👮 مشرف (صلاحيات مخصصة)"
                else -> adminRole
            }
            Text(roleLabel, fontSize = 10.sp, color = themeColors.textSecondary)
        }
        Button(
            onClick = onLogout,
            colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.8f)),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text("تسجيل خروج", color = Color.White, fontSize = 11.sp)
        }
    }
    if (showUnverifiedBanner) {
        val currentEmail = remember {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        }
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF59E0B).copy(alpha = 0.16f)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "⚠️ بريد الإدارة ($currentEmail) غير موثّق بعد في Firebase. بدونه سيرفض الخادم عرض طلبات الاستعادة/الانضمام أو حفظ الصور وتغيير كلمات المرور. التوثيق يتم لمرة واحدة فقط من بريدك.",
                    color = Color(0xFFFDE68A),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = !bannerBusy,
                        onClick = {
                            val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                            if (user == null) return@Button
                            bannerBusy = true
                            user.sendEmailVerification()
                                .addOnSuccessListener {
                                    bannerBusy = false
                                    android.widget.Toast.makeText(
                                        context,
                                        "📩 تم إرسال رابط التوثيق إلى $currentEmail",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                                .addOnFailureListener { err ->
                                    bannerBusy = false
                                    android.widget.Toast.makeText(
                                        context,
                                        "تعذر الإرسال: ${err.localizedMessage ?: "حاول لاحقاً"}",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("إعادة إرسال الرابط", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        enabled = !bannerBusy,
                        onClick = {
                            val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                            if (user == null) return@OutlinedButton
                            bannerBusy = true
                            user.reload().addOnCompleteListener {
                                user.getIdToken(true).addOnCompleteListener {
                                    bannerBusy = false
                                    if (user.isEmailVerified) {
                                        showUnverifiedBanner = false
                                        onRefreshListeners()
                                        android.widget.Toast.makeText(
                                            context,
                                            "✅ تم توثيق البريد وتفعيل صلاحيات الإدارة بالكامل!",
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    } else {
                                        android.widget.Toast.makeText(
                                            context,
                                            "لا يزال البريد غير موثّق. افتح الرابط في بريدك أولاً ثم حاول مجدداً.",
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        },
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("تحققت الآن ✓", color = Color(0xFFFDE68A), fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(10.dp))
}

@Composable
fun AdminNavigationTabsBar(
    allTabs: List<Triple<String, String, String>>,
    selectedGroupFilter: String,
    activeSubTab: String,
    themeColors: VisualThemePalette,
    onGroupSelected: (String) -> Unit,
    onTabSelected: (String) -> Unit
) {
    val filteredTabs = remember(selectedGroupFilter, allTabs) {
        if (selectedGroupFilter == "ALL") allTabs
        else allTabs.filter { it.third == selectedGroupFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val groups = listOf(
            "ALL" to "🌟 كل الأقسام (${allTabs.size})",
            "ENTITIES" to "🏢 المنشآت والأقسام",
            "OPERATIONS" to "⚡ العمليات والحجوزات",
            "SECURITY" to "🛡️ الأمان والمشرفين",
            "CUSTOMIZATION" to "🎨 التخصيص والمظهر",
            "SYSTEM" to "⚙️ النظام والبيانات"
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(groups) { (gKey, gLabel) ->
                val isGrpSel = selectedGroupFilter == gKey
                FilterChip(
                    selected = isGrpSel,
                    onClick = { onGroupSelected(gKey) },
                    label = {
                        Text(
                            gLabel,
                            fontSize = 10.sp,
                            fontWeight = if (isGrpSel) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = themeColors.accent,
                        selectedLabelColor = Color.Black,
                        containerColor = themeColors.surface,
                        labelColor = Color.White
                    )
                )
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 4.dp)
        ) {
            items(filteredTabs, key = { it.first }) { tab ->
                val isSel = activeSubTab == tab.first
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(30.dp))
                        .background(if (isSel) themeColors.accent else themeColors.surface)
                        .clickable { onTabSelected(tab.first) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .border(
                            if (isSel) 2.dp else 1.dp,
                            if (isSel) Color.White else themeColors.accent.copy(alpha = 0.25f),
                            RoundedCornerShape(30.dp)
                        )
                ) {
                    Text(
                        text = tab.second,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSel) Color.Black else Color.White
                    )
                }
            }
        }
    }
}
