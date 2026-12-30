package com.example.ui.screens.admin

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.BorderStroke
import com.example.ui.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MainViewModel
import com.example.ui.screens.admin.components.AdminEntityCard
import com.example.ui.screens.admin.components.AdminFilterChips
import com.example.utils.VisualThemePalette
import com.example.ui.viewmodels.AdminViewModel
import java.util.UUID
import kotlinx.coroutines.launch

/**
 * 👑 Admin Panel: User & Accounts Manager (إدارة المستخدمين والحسابات)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUserManager(
    onBack: () -> Unit = {},
    mainViewModel: MainViewModel,
    adminViewModel: AdminViewModel = mainViewModel.adminViewModel,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier,
    isPanelMode: Boolean = false
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current

    val adminRoleStr by mainViewModel.adminRole.collectAsStateWithLifecycle()
    val supervisorPermissions by mainViewModel.authViewModel.currentSupervisorPermissions.collectAsStateWithLifecycle()
    val canAccessUsers = com.example.utils.PermissionGuard.hasPermission(adminRoleStr, "PROVIDERS", supervisorPermissions) ||
        com.example.utils.PermissionGuard.hasPermission(adminRoleStr, "REG_REQ", supervisorPermissions) ||
        com.example.utils.PermissionGuard.hasPermission(adminRoleStr, "BLOCKED", supervisorPermissions)
    if (!canAccessUsers) {
        com.example.utils.PermissionGuard.UnauthorizedView()
        return
    }

    val rawUsersList by mainViewModel.registeredUsersList.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("الكل") }
    val filters = listOf("الكل", "عميل", "فني", "متجر", "محظور")
    var visibleLimit by remember(searchQuery, selectedFilter) { mutableIntStateOf(30) }

    var resetPasswordTargetUser by remember { mutableStateOf<Map<String, Any>?>(null) }
    var newTempPasswordInput by remember { mutableStateOf("") }
    var generatedPasswordSuccess by remember { mutableStateOf<Pair<String, String>?>(null) }

    val filteredUsers = remember(rawUsersList, searchQuery, selectedFilter) {
        rawUsersList.filter { userMap ->
            val name = userMap["name"] as? String ?: ""
            val phone = userMap["phone"] as? String ?: ""
            val role = userMap["role"] as? String ?: "CLIENT"
            val isBlocked = userMap["isBlocked"] as? Boolean ?: false

            val matchesSearch = name.contains(searchQuery, ignoreCase = true) ||
                    phone.contains(searchQuery, ignoreCase = true)

            val matchesFilter = when (selectedFilter) {
                "عميل" -> role == "CLIENT" && !isBlocked
                "فني" -> role == "PROVIDER" && !isBlocked
                "متجر" -> role == "STORE" && !isBlocked
                "محظور" -> isBlocked
                else -> true
            }

            matchesSearch && matchesFilter
        }
    }

    val content = @Composable { padding: PaddingValues ->
        Column(
            modifier = if (isPanelMode) {
                Modifier
                    .fillMaxWidth()
                    .padding(padding)
                    .padding(vertical = 4.dp)
            } else {
                modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(12.dp)
            },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("بحث باسم المستخدم أو رقم الهاتف...", color = themeColors.textSecondary, fontSize = 11.5.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = themeColors.accent) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = themeColors.accent,
                    unfocusedBorderColor = themeColors.border.copy(alpha = 0.35f),
                    focusedContainerColor = themeColors.surface,
                    unfocusedContainerColor = themeColors.surface,
                    focusedTextColor = themeColors.textPrimary,
                    unfocusedTextColor = themeColors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            AdminFilterChips(
                categories = filters,
                selectedCategory = selectedFilter,
                onSelectCategory = { selectedFilter = it },
                themeColors = themeColors
            )

            if (filteredUsers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("لا يوجد مستخدمون يطابقون خيارات البحث", color = themeColors.textSecondary, fontSize = 13.sp)
                }
            } else {
                // Safely render list based on mode to prevent nested scrollable crashes & ANRs on 10k+ users
                if (isPanelMode) {
                    val displayedUsers = remember(filteredUsers, visibleLimit) { filteredUsers.take(visibleLimit) }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        displayedUsers.forEachIndexed { index, userMap ->
                            UserItem(userMap, index, adminViewModel, scope, snackbarHostState, themeColors, { resetPasswordTargetUser = it }, { newTempPasswordInput = "" })
                        }
                        if (filteredUsers.size > displayedUsers.size) {
                            OutlinedButton(
                                onClick = { visibleLimit += 30 },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    "عرض المزيد (${displayedUsers.size} من ${filteredUsers.size})",
                                    color = themeColors.accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(filteredUsers, key = { index, userMap -> (userMap["id"] as? String)?.ifBlank { null } ?: (userMap["phone"] as? String)?.ifBlank { null } ?: "user_$index" }) { index, userMap ->
                            UserItem(userMap, index, adminViewModel, scope, snackbarHostState, themeColors, { resetPasswordTargetUser = it }, { newTempPasswordInput = "" })
                        }
                    }
                }
            }
        }
    }

    if (isPanelMode) {
        content(PaddingValues(0.dp))
    } else {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    title = { Text("👥 إدارة المستخدمين والحسابات", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            scope.launch {
                                val exportedOk = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    try {
                                        fun csvEscape(value: Any?): String {
                                            val raw = (value?.toString() ?: "").replace("\"", "\"\"")
                                            return "\"$raw\""
                                        }
                                        val csv = buildString {
                                            append('\uFEFF')
                                            appendLine("Name,Phone,Role,City")
                                            rawUsersList.forEach { u ->
                                                appendLine("${csvEscape(u["name"])},${csvEscape(u["phone"])},${csvEscape(u["role"])},${csvEscape(u["city"])}")
                                            }
                                        }
                                        val exportsDir = java.io.File(context.cacheDir, "exports").apply { mkdirs() }
                                        val csvFile = java.io.File(exportsDir, "users_${System.currentTimeMillis()}.csv")
                                        csvFile.writeText(csv, Charsets.UTF_8)
                                        val uri = androidx.core.content.FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            csvFile
                                        )
                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                type = "text/csv"
                                                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                                putExtra(android.content.Intent.EXTRA_SUBJECT, "تصدير بيانات المستخدمين - دليل خدمات اليمن")
                                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(android.content.Intent.createChooser(shareIntent, "مشاركة ملف المستخدمين CSV"))
                                        }
                                        true
                                    } catch (e: Exception) {
                                        com.example.utils.SafeLog.warn("AdminUserManager", "CSV export failed", e)
                                        false
                                    }
                                }
                                if (exportedOk) {
                                    adminViewModel.recordAuditLog("EXPORT_USERS", "تصدير المستخدمين (${rawUsersList.size})")
                                    snackbarHostState.showSnackbar("📥 تم تصدير ومشاركة ملف المستخدمين بنجاح")
                                } else {
                                    snackbarHostState.showSnackbar("⚠️ تعذر تصدير ملف المستخدمين")
                                }
                            }
                        }) {
                            Icon(Icons.Default.Share, contentDescription = "تصدير", tint = themeColors.accent)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = themeColors.surface)
                )
            },
            containerColor = themeColors.surface
        ) { paddingValues ->
            content(paddingValues)
        }
    }

    val targetUserForReset = resetPasswordTargetUser
    if (targetUserForReset != null) {
        PasswordResetDialog(
            userMap = targetUserForReset,
            newPasswordInput = newTempPasswordInput,
            onPasswordChange = { newTempPasswordInput = it },
            onDismiss = { resetPasswordTargetUser = null },
            onSave = { userId, phone, name, pass ->
                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                val normalized = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(phone).filter { it.isDigit() }
                val cleanPhone = normalized.ifBlank { phone.replace("+", "").replace(" ", "").trim() }
                val hashedPass = com.example.utils.SecureHasher.hashPassword(pass)
                val passData = mapOf(
                    "password" to "",
                    "passwordHash" to hashedPass,
                    "updatedAt" to System.currentTimeMillis()
                )
                val targetRefId = userId.ifBlank { cleanPhone }
                if (targetRefId.isBlank()) {
                    scope.launch { snackbarHostState.showSnackbar("❌ معرف المستخدم غير صالح لتحديث كلمة المرور") }
                    return@PasswordResetDialog
                }
                db.collection("registered_users").document(targetRefId).update(passData)
                    .addOnSuccessListener {
                        if (cleanPhone.isNotEmpty()) {
                            if (cleanPhone != targetRefId) {
                                db.collection("registered_users").document(cleanPhone).update(passData)
                                    .addOnFailureListener { e ->
                                        com.example.utils.SafeLog.warn("AdminUserManager", "Secondary registered_users/$cleanPhone update skipped/failed: ${e.message}")
                                    }
                            }
                            val phoneVariants = listOf(cleanPhone, "0$cleanPhone", "+967$cleanPhone", "967$cleanPhone").distinct()
                            db.collection("providers").whereIn("phone", phoneVariants).limit(10).get()
                                .addOnSuccessListener { snap ->
                                    snap.documents.forEach { doc -> doc.reference.update(passData) }
                                }
                                .addOnFailureListener { e ->
                                    com.example.utils.SafeLog.warn("AdminUserManager", "Secondary providers query update skipped/failed: ${e.message}")
                                }
                        }
                        mainViewModel.addNotification(
                            title = "🔑 تم تحديث كلمة المرور للحساب",
                            message = "عزيزي $name، تم تعيين كلمة مرور جديدة لحسابك من قبل الإدارة، يرجى التواصل مع الإدارة للحصول عليها.",
                            targetType = "USER",
                            targetValue = phone
                        )
                        resetPasswordTargetUser = null
                        generatedPasswordSuccess = Pair(name, pass)
                        scope.launch { snackbarHostState.showSnackbar("✅ تم تحديث كلمة المرور وحفظ البصمة المشفرة بنجاح") }
                    }
                    .addOnFailureListener { e ->
                        com.example.utils.SafeLog.warn("AdminUserManager", "Reset password failed", e)
                        resetPasswordTargetUser = targetUserForReset
                        scope.launch {
                            snackbarHostState.showSnackbar("❌ تعذر تحديث كلمة المرور سحابياً، تحقق من الاتصال بالإنترنت")
                        }
                    }
            },
            snackbarHostState = snackbarHostState,
            scope = scope
        )
    }

    val genPassSuccess = generatedPasswordSuccess
    if (genPassSuccess != null) {
        val (targetName, plainPass) = genPassSuccess
        GeneratedPasswordSuccessDialog(
            targetName = targetName,
            plainPass = plainPass,
            themeColors = themeColors,
            snackbarHostState = snackbarHostState,
            scope = scope,
            onDismiss = { generatedPasswordSuccess = null }
        )
    }
}
