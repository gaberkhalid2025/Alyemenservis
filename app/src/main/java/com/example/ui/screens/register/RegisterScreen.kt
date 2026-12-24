package com.example.ui.screens.register

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.animation.*
import com.example.ui.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.MainViewModel
import com.example.ui.dialogs.RestoreAccountDialog
import com.example.ui.screens.register.forms.*
import com.example.ui.screens.register.status.JoinStatus
import com.example.ui.screens.register.status.JoinStatusUseCase
import com.example.utils.VisualThemePalette

/**
 * 📝 RegisterScreen - الشاشة المتكاملة لخيارات التسجيل والانضمام بـ "دليل خدمات اليمن"
 * - تعرض حقول التسجيل المكتملة لجميع الأقسام (فنيين، متاجر، مطاعم، مراكز، عقارات، وظائف، مستخدمين)
 * - تتحول لشاشة انتظار تفاعلية فور إرسال الطلب
 * - تتحول لشاشة الملف الشخصي ومساحة العمل فور موافقة الأدمن
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onBackClick: () -> Unit = {},
    onSelectRegistrationType: (RegistrationType) -> Unit = {},
    onOpenRestoreDialog: () -> Unit = {},
    modifier: Modifier = Modifier,
    preferredRole: String? = null
) {
    val context = LocalContext.current
    var showRestoreDialog by remember { mutableStateOf(false) }
    val targetTypeStr by viewModel.targetRegistrationType.collectAsStateWithLifecycle()
    var selectedType by remember(targetTypeStr) {
        mutableStateOf(RegistrationType.fromId(targetTypeStr))
    }
    var forceShowForm by remember(targetTypeStr) {
        mutableStateOf(!targetTypeStr.isNullOrBlank())
    }
    var submissionResetSignal by remember { mutableIntStateOf(0) }
    var submissionExternalError by remember { mutableStateOf<String?>(null) }

    val joinPhone by viewModel.joinRequestPhone.collectAsStateWithLifecycle()
    val passwordRecoveryWaitingPhone by viewModel.passwordRecoveryWaitingPhone.collectAsStateWithLifecycle()
    val pendingProviders by viewModel.pendingProviders.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val properties by viewModel.properties.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val jobs by viewModel.jobs.collectAsStateWithLifecycle()
    val registeredUsersList by viewModel.registeredUsersList.collectAsStateWithLifecycle()

    // إذا كان لدى المستخدم طلب استعادة كلمة مرور قيد الانتظار، نبقيه على شاشة انتظار الاستعادة حتى بعد إعادة فتح التطبيق
    if (passwordRecoveryWaitingPhone.isNotBlank() && !forceShowForm) {
        PasswordResetWaitingScreen(
            viewModel = viewModel,
            themeColors = themeColors,
            onBackClick = onBackClick
        )
        return
    }

    val useCase = remember { JoinStatusUseCase() }
    val currentStatus = remember(joinPhone, pendingProviders, providers, stores, properties, categories, notifications, jobs, registeredUsersList, preferredRole) {
        useCase.determineStatus(
            joinPhone = joinPhone,
            pendingProviders = pendingProviders,
            providers = providers,
            stores = stores,
            properties = properties,
            categories = categories,
            notifications = notifications,
            jobs = jobs,
            registeredUsersList = registeredUsersList,
            preferredRole = preferredRole
        )
    }

    // إذا كان للمستخدم طلب قيد الانتظار أو تم اعتماده، نعرض شاشة الانتظار أو الملف الشخصي المعتمد مباشرة
    if (currentStatus !is JoinStatus.NoRequest && !forceShowForm) {
        JoinRequestStatusScreen(
            viewModel = viewModel,
            themeColors = themeColors,
            modifier = modifier,
            preferredRole = preferredRole
        )
        return
    }

    // دوال إرسال النموذج وتوجيهه بحسب القسم
    val handleFormSubmit: (Map<String, Any>, RegistrationType) -> Unit = { data, type ->
        val phone = (data["phone"] as? String)?.trim() ?: ""
        val password = (data["password"] as? String) ?: ""
        val area = (data["city"] as? String) ?: "صنعاء"
        val address = (data["address"] as? String) ?: ""
        val photoPath = (data["imageUri"] as? String) ?: ""
        val idCardPath = (data["idCardUri"] as? String) ?: ""
        val gpsCoords = (data["gpsCoords"] as? String)?.takeIf { it.isNotBlank() } ?: ""
        val metadataJson = (data["productAttachmentsJson"] as? String) ?: ""
        val cleanPhone = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(phone)

        val onSubmitComplete: (Boolean) -> Unit = { success ->
            if (success) {
                submissionExternalError = null
                val sp = context.getSharedPreferences("yemen_service_prefs", android.content.Context.MODE_PRIVATE)
                sp.edit().putString("user_phone", cleanPhone).commit()
                viewModel.setJoinRequestPhone(context, cleanPhone)
                forceShowForm = false
                selectedType = null
            } else {
                submissionExternalError = "تعذر إرسال الطلب. راجع الرسالة الظاهرة بالأعلى وتأكد من اتصال الإنترنت ثم أعد المحاولة."
                submissionResetSignal += 1
            }
        }

        when (type) {
            RegistrationType.PROVIDER -> {
                val fullName = (data["fullName"] as? String) ?: "فني جديد"
                val craftType = (data["craftType"] as? String) ?: (data["specialization"] as? String) ?: "صيانة عامة"
                viewModel.submitJoinForm(
                    context = context,
                    name = fullName,
                    phone = phone,
                    catId = craftType,
                    area = area,
                    neighborhood = address,
                    photoPath = photoPath,
                    idCardPath = idCardPath,
                    gpsCoords = gpsCoords,
                    customCategoryName = craftType,
                    password = password,
                    productAttachmentsJson = metadataJson,
                    onSubmissionResult = onSubmitComplete
                )
            }
            RegistrationType.STORE -> {
                val storeName = (data["entityName"] as? String) ?: "متجر جديد"
                val category = (data["specialization"] as? String) ?: "محلات ومراكز تجارية"
                viewModel.submitJoinForm(
                    context = context,
                    name = storeName,
                    phone = phone,
                    catId = "STORE",
                    area = area,
                    neighborhood = address,
                    photoPath = photoPath,
                    idCardPath = idCardPath,
                    gpsCoords = gpsCoords,
                    customCategoryName = category,
                    password = password,
                    productAttachmentsJson = metadataJson,
                    onSubmissionResult = onSubmitComplete
                )
            }
            RegistrationType.MALL -> {
                val mallName = (data["entityName"] as? String) ?: "مول تجاري جديد"
                val category = (data["specialization"] as? String) ?: "مراكز تجارية ومولات"
                viewModel.submitJoinForm(
                    context = context,
                    name = mallName,
                    phone = phone,
                    catId = "MALL",
                    area = area,
                    neighborhood = address,
                    photoPath = photoPath,
                    idCardPath = idCardPath,
                    gpsCoords = gpsCoords,
                    customCategoryName = category,
                    password = password,
                    productAttachmentsJson = metadataJson,
                    onSubmissionResult = onSubmitComplete
                )
            }
            RegistrationType.RESTAURANT -> {
                val restaurantName = (data["entityName"] as? String) ?: "مطعم جديد"
                val cuisine = (data["specialization"] as? String) ?: "مطاعم وكافيهات"
                viewModel.submitJoinForm(
                    context = context,
                    name = restaurantName,
                    phone = phone,
                    catId = "RESTAURANT",
                    area = area,
                    neighborhood = address,
                    photoPath = photoPath,
                    idCardPath = idCardPath,
                    gpsCoords = gpsCoords,
                    customCategoryName = cuisine,
                    password = password,
                    productAttachmentsJson = metadataJson,
                    onSubmissionResult = onSubmitComplete
                )
            }
            RegistrationType.MEDICAL -> {
                val centerName = (data["entityName"] as? String) ?: "مركز طبي / عيادة"
                val specialty = (data["specialization"] as? String) ?: "مراكز طبية وعيادات"
                viewModel.submitJoinForm(
                    context = context,
                    name = centerName,
                    phone = phone,
                    catId = "MEDICAL",
                    area = area,
                    neighborhood = address,
                    photoPath = photoPath,
                    idCardPath = idCardPath,
                    gpsCoords = gpsCoords,
                    customCategoryName = specialty,
                    password = password,
                    productAttachmentsJson = metadataJson,
                    onSubmissionResult = onSubmitComplete
                )
            }
            RegistrationType.PROPERTY -> {
                val propTitle = (data["entityName"] as? String) ?: "مكتب عقاري"
                val propType = (data["specialization"] as? String) ?: "عقارات وأراضي"
                viewModel.submitJoinForm(
                    context = context,
                    name = propTitle,
                    phone = phone,
                    catId = "PROPERTY",
                    area = area,
                    neighborhood = address,
                    photoPath = photoPath,
                    idCardPath = idCardPath,
                    gpsCoords = gpsCoords,
                    customCategoryName = propType,
                    password = password,
                    productAttachmentsJson = metadataJson,
                    onSubmissionResult = onSubmitComplete
                )
            }
            RegistrationType.JOB -> {
                val company = (data["entityName"] as? String) ?: "شركة معلنة"
                val title = (data["specialization"] as? String) ?: "إعلان وظيفة"
                viewModel.submitJoinForm(
                    context = context,
                    name = company,
                    phone = phone,
                    catId = "JOB",
                    area = area,
                    neighborhood = address,
                    photoPath = photoPath,
                    idCardPath = idCardPath,
                    gpsCoords = gpsCoords,
                    customCategoryName = title,
                    password = password,
                    productAttachmentsJson = metadataJson,
                    onSubmissionResult = onSubmitComplete
                )
            }
            RegistrationType.JOB_SEEKER -> {
                val name = (data["fullName"] as? String) ?: (data["entityName"] as? String) ?: "متقدم للوظيفة"
                val cat = (data["specialization"] as? String) ?: "باحث عن عمل"
                viewModel.submitJoinForm(
                    context = context,
                    name = name,
                    phone = phone,
                    catId = "JOB_SEEKER",
                    area = area,
                    neighborhood = address,
                    photoPath = photoPath,
                    idCardPath = idCardPath,
                    gpsCoords = gpsCoords,
                    customCategoryName = cat,
                    password = password,
                    productAttachmentsJson = metadataJson,
                    onSubmissionResult = onSubmitComplete
                )
            }
            RegistrationType.CLIENT -> {
                val clientName = (data["fullName"] as? String) ?: (data["entityName"] as? String) ?: "عميل جديد"
                viewModel.submitJoinForm(
                    context = context,
                    name = clientName,
                    phone = phone,
                    catId = "CLIENT",
                    area = area,
                    neighborhood = address,
                    photoPath = photoPath,
                    idCardPath = idCardPath,
                    gpsCoords = gpsCoords,
                    customCategoryName = "حساب عميل",
                    password = password,
                    productAttachmentsJson = metadataJson,
                    onSubmissionResult = onSubmitComplete
                )
            }
        }
    }

    androidx.activity.compose.BackHandler(enabled = selectedType != null) {
        selectedType = null
        viewModel.setTargetRegistrationType(null)
    }

    // واجهة التسجيل (اختيار النوع أو تعبئة الاستمارة)
    Scaffold(
        topBar = {
            if (selectedType == null) {
                TopAppBar(
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    title = {
                        Column {
                            Text(
                                text = "📝 التسجيل والانضمام",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "منصتك الشاملة للخدمات والأنشطة في اليمن",
                                fontSize = 10.5.sp,
                                color = themeColors.accent
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                viewModel.setTargetRegistrationType(null)
                                onBackClick()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "رجوع",
                                tint = Color.White
                            )
                        }
                    },
                    actions = {
                        if (currentStatus !is JoinStatus.NoRequest) {
                            TextButton(onClick = { forceShowForm = false }) {
                                Text("حالة طلبي ⏳", color = themeColors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF0F172A))
                )
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color(0xFF0F172A),
        modifier = modifier.fillMaxSize()
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (selectedType == null) {
                // 1. شاشة اختيار نوع الحساب من الـ 7 خيارات
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 🎯 Section Header
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "📌 اختر نوع الحساب المناسب لك:",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.accent
                            )
                            Text(
                                text = "${RegistrationType.values().size} خيارات معتمدة",
                                fontSize = 10.5.sp,
                                color = Color.Gray
                            )
                        }
                    }

                    // 📱 Grid of Registration Types (7 Options)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            RegistrationType.values().forEach { regType ->
                                Card(
                                    onClick = {
                                        selectedType = regType
                                        onSelectRegistrationType(regType)
                                    },
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(themeColors.accent.copy(alpha = 0.15f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(regType.icon, fontSize = 22.sp)
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = regType.title,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = regType.description,
                                                fontSize = 10.5.sp,
                                                color = Color.LightGray,
                                                lineHeight = 15.sp
                                            )
                                        }

                                        Button(
                                            onClick = {
                                                selectedType = regType
                                                onSelectRegistrationType(regType)
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = "تعبئة 👈",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.Black
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 🔓 Restore Account Link
                    item {
                        Card(
                            onClick = {
                                showRestoreDialog = true
                                onOpenRestoreDialog()
                            },
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("🔓", fontSize = 20.sp)
                                    Column {
                                        Text(
                                            text = "لديك حساب بالفعل في دليل الخدمات؟",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "اضغط هنا لاسترجاع حسابك وحجوزاتك السابقة بالكامل",
                                            fontSize = 10.5.sp,
                                            color = themeColors.accent
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "استرجاع",
                                    tint = themeColors.accent
                                )
                            }
                        }
                    }

                    // 📜 Bottom Terms Footer
                    item {
                        Text(
                            text = "بالتسجيل بالمنصة، فإنك توافق على شروط الاستخدام وسياسة حماية البيانات بالجمهورية اليمنية.",
                            fontSize = 10.sp,
                            color = Color.Gray,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            } else {
                // 2. شاشة استمارة التسجيل المحددة بحقولها الكاملة والواضحة
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    // شريط معلومات القسم المختار - مبسط جداً وموفر للمساحة
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    selectedType = null
                                    viewModel.setTargetRegistrationType(null)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "رجوع",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(selectedType?.icon ?: "📋", fontSize = 18.sp)
                            Text(
                                text = selectedType?.title ?: "استمارة التسجيل",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        TextButton(
                            onClick = {
                                selectedType = null
                                viewModel.setTargetRegistrationType(null)
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("تغيير 🔁", color = themeColors.accent, fontSize = 11.sp)
                        }
                    }

                    // عرض النموذج المناسب حسب نوع التسجيل المختار
                    Box(modifier = Modifier.weight(1f)) {
                        when (selectedType) {
                            RegistrationType.PROVIDER -> {
                                ProviderForm(
                                    themeColors = themeColors,
                                    submissionResetSignal = submissionResetSignal,
                                    externalError = submissionExternalError,
                                    onSubmit = { data -> handleFormSubmit(data, RegistrationType.PROVIDER) }
                                )
                            }
                            RegistrationType.STORE -> {
                                UnifiedRegistrationForm(
                                    role = "STORE",
                                    themeColors = themeColors,
                                    submissionResetSignal = submissionResetSignal,
                                    externalError = submissionExternalError,
                                    onRegistrationSuccess = { map ->
                                        handleFormSubmit(map, RegistrationType.STORE)
                                    }
                                )
                            }
                            RegistrationType.MALL -> {
                                UnifiedRegistrationForm(
                                    role = "MALL",
                                    themeColors = themeColors,
                                    submissionResetSignal = submissionResetSignal,
                                    externalError = submissionExternalError,
                                    onRegistrationSuccess = { map ->
                                        handleFormSubmit(map, RegistrationType.MALL)
                                    }
                                )
                            }
                            RegistrationType.RESTAURANT -> {
                                UnifiedRegistrationForm(
                                    role = "RESTAURANT",
                                    themeColors = themeColors,
                                    submissionResetSignal = submissionResetSignal,
                                    externalError = submissionExternalError,
                                    onRegistrationSuccess = { map ->
                                        handleFormSubmit(map, RegistrationType.RESTAURANT)
                                    }
                                )
                            }
                            RegistrationType.MEDICAL -> {
                                UnifiedRegistrationForm(
                                    role = "MEDICAL",
                                    themeColors = themeColors,
                                    submissionResetSignal = submissionResetSignal,
                                    externalError = submissionExternalError,
                                    onRegistrationSuccess = { map ->
                                        handleFormSubmit(map, RegistrationType.MEDICAL)
                                    }
                                )
                            }
                            RegistrationType.PROPERTY -> {
                                UnifiedRegistrationForm(
                                    role = "PROPERTY",
                                    themeColors = themeColors,
                                    submissionResetSignal = submissionResetSignal,
                                    externalError = submissionExternalError,
                                    onRegistrationSuccess = { map ->
                                        handleFormSubmit(map, RegistrationType.PROPERTY)
                                    }
                                )
                            }
                            RegistrationType.JOB -> {
                                UnifiedRegistrationForm(
                                    role = "JOB",
                                    themeColors = themeColors,
                                    submissionResetSignal = submissionResetSignal,
                                    externalError = submissionExternalError,
                                    onRegistrationSuccess = { map ->
                                        handleFormSubmit(map, RegistrationType.JOB)
                                    }
                                )
                            }
                            RegistrationType.JOB_SEEKER -> {
                                com.example.ui.screens.register.forms.JobSeekerForm(
                                    viewModel = viewModel,
                                    themeColors = themeColors,
                                    submissionResetSignal = submissionResetSignal,
                                    externalError = submissionExternalError,
                                    onFailure = { msg ->
                                        submissionExternalError = msg
                                        submissionResetSignal++
                                    },
                                    onSuccess = { selectedType = null }
                                )
                            }
                            RegistrationType.CLIENT, null -> {
                                UnifiedRegistrationForm(
                                    role = com.example.data.models.UserRole.CLIENT.code,
                                    themeColors = themeColors,
                                    submissionResetSignal = submissionResetSignal,
                                    externalError = submissionExternalError,
                                    onRegistrationSuccess = { map ->
                                        handleFormSubmit(map, RegistrationType.CLIENT)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRestoreDialog) {
        RestoreAccountDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { showRestoreDialog = false }
        )
    }
}
