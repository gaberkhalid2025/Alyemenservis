@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens.register

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.*

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChatChannelEntity
import com.example.ui.MainViewModel
import com.example.ui.goBack
import com.example.ui.screens.register.status.*
import com.example.utils.VisualThemePalette
import kotlinx.coroutines.launch

/**
 * 📊 JoinRequestStatusScreen - الشاشة الموحدة لمتابعة حالة طلب الانضمام أو الدخول للوحات التحكم
 * تعتمد على UseCase و Router و StateFlow النظيف
 */
@Composable
fun JoinRequestStatusScreen(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier,
    preferredRole: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val useCase = remember { JoinStatusUseCase() }

    val joinPhone by viewModel.joinRequestPhone.collectAsStateWithLifecycle()
    val pendingProviders by viewModel.pendingProviders.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val bookings by viewModel.bookings.collectAsStateWithLifecycle()
    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val properties by viewModel.properties.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val jobs by viewModel.jobs.collectAsStateWithLifecycle()
    val registeredUsersList by viewModel.registeredUsersList.collectAsStateWithLifecycle()

    var activeChatChannel by remember { mutableStateOf<ChatChannelEntity?>(null) }

    val isEn = isEnglish()

    LaunchedEffect(activeChatChannel) {
        val ch = activeChatChannel ?: return@LaunchedEffect
        viewModel.targetChatChannelId = ch.id
        viewModel.targetChatUserId = ch.targetPhone.ifBlank { ch.clientId }
        viewModel.targetChatUserName = ch.title.ifBlank { ch.targetName.ifBlank { trText("المحادثة", "Chat", isEn) } }
        activeChatChannel = null
        viewModel.navigateToScreen(AppScreens.CHAT_DIRECT)
    }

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

    // Active Dashboards Routing
    if (currentStatus is JoinStatus.ActiveStore || 
        currentStatus is JoinStatus.ActiveProperty || 
        currentStatus is JoinStatus.ApprovedTechnician || 
        currentStatus is JoinStatus.ActiveJobPoster || 
        currentStatus is JoinStatus.ActiveClient
    ) {
        JoinStatusRouter.RouteToDashboard(
            status = currentStatus,
            viewModel = viewModel,
            themeColors = themeColors,
            context = context,
            scope = scope,
            snackbarHostState = snackbarHostState,
            onOpenChat = { activeChatChannel = it }
        )
        return
    }

    BackHandler { viewModel.goBack() }

    // Pending & Rejected Views
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = themeColors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val unspecified = tr("غير محدد", "Unspecified")
            when (currentStatus) {
                is JoinStatus.Rejected -> {
                    RejectedView(
                        reason = currentStatus.reason ?: tr(
                            "تم رفض الطلب لعدم استيفاء الشروط الخاصة بالخدمة.",
                            "The request was rejected for not meeting service requirements."
                        ),
                        onReapply = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingStore -> {
                    val store = currentStatus.store
                    val storeName = store.name.ifBlank { tr("متجر جديد", "New Store") }
                    val ownerName = store.ownerName.ifBlank { unspecified }
                    val phone = store.phone.ifBlank { unspecified }
                    val city = localizeCityName(store.cityId.ifBlank { "صنعاء" }, isEn)
                    val neighborhood = store.localNeighborhood
                    
                    PendingApprovalView(
                        title = tr("🏪 طلب انضمام المتجر / المحل قيد المراجعة", "🏪 Store / Shop Join Request Under Review"),
                        message = tr(
                            "تم استلام طلب انضمام المتجر '${storeName}' وهو قيد المراجعة والاعتماد التجاري حالياً.",
                            "Your join request for store '${storeName}' has been received and is currently under commercial review."
                        ),
                        detailsList = listOf(
                            tr("اسم المتجر / المحل", "Store / Shop Name") to storeName,
                            tr("اسم المالك / المسؤول", "Owner / Manager") to ownerName,
                            tr("رقم الهاتف", "Phone Number") to phone,
                            tr("المنطقة والحي", "City & District") to if (neighborhood.isNotBlank()) "$city - $neighborhood" else city
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingRestaurant -> {
                    val store = currentStatus.store
                    val storeName = store.name.ifBlank { tr("مطعم / كافيه جديد", "New Restaurant / Cafe") }
                    val ownerName = store.ownerName.ifBlank { unspecified }
                    val phone = store.phone.ifBlank { unspecified }
                    val city = localizeCityName(store.cityId.ifBlank { "صنعاء" }, isEn)
                    val neighborhood = store.localNeighborhood
                    
                    PendingApprovalView(
                        title = tr("🍽️ طلب انضمام المطعم / الكافيه قيد المراجعة", "🍽️ Restaurant / Cafe Request Under Review"),
                        message = tr(
                            "تم استلام طلب انضمام المطعم '${storeName}' وجاري مراجعته والتحقق من القوائم والبيانات من قِبل إدارة التطبيق.",
                            "Your request for restaurant '${storeName}' has been received and its menu and details are under review."
                        ),
                        detailsList = listOf(
                            tr("اسم المطعم / الكافيه", "Restaurant / Cafe Name") to storeName,
                            tr("اسم المالك / المدير", "Owner / Manager") to ownerName,
                            tr("رقم الهاتف", "Phone Number") to phone,
                            tr("المنطقة والحي", "City & District") to if (neighborhood.isNotBlank()) "$city - $neighborhood" else city
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingMedical -> {
                    val store = currentStatus.store
                    val storeName = store.name.ifBlank { tr("مركز طبي / عيادة جديدة", "New Medical Center / Clinic") }
                    val ownerName = store.ownerName.ifBlank { unspecified }
                    val phone = store.phone.ifBlank { unspecified }
                    val city = localizeCityName(store.cityId.ifBlank { "صنعاء" }, isEn)
                    val neighborhood = store.localNeighborhood
                    
                    PendingApprovalView(
                        title = tr("🏥 طلب انضمام المركز الطبي / العيادة قيد المراجعة", "🏥 Medical Center / Clinic Request Under Review"),
                        message = tr(
                            "تم استلام طلب انضمام '${storeName}' وجاري مراجعة التراخيص والاعتماد الطبي من قِبل إدارة التطبيق.",
                            "Your request for '${storeName}' has been received and its medical licenses are being reviewed."
                        ),
                        detailsList = listOf(
                            tr("اسم المركز / العيادة", "Center / Clinic Name") to storeName,
                            tr("اسم المسؤول / الطبيب", "Doctor / Manager") to ownerName,
                            tr("رقم الهاتف", "Phone Number") to phone,
                            tr("المنطقة والحي", "City & District") to if (neighborhood.isNotBlank()) "$city - $neighborhood" else city
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingJob -> {
                    val job = currentStatus.job
                    val title = job.title.ifBlank { tr("وظيفة جديدة", "New Job") }
                    val company = job.companyName.ifBlank { tr("منشأة غير محددة", "Unspecified Company") }
                    val phone = job.phone.ifBlank { unspecified }
                    val city = localizeCityName(job.cityId.ifBlank { "صنعاء" }, isEn)
                    PendingApprovalView(
                        title = tr("💼 طلب نشر الوظيفة قيد المراجعة", "💼 Job Posting Under Review"),
                        message = tr(
                            "تم استلام طلب نشر الشاغر الوظيفي '$title' وجاري مراجعته ونشره في قسم الوظائف.",
                            "Your job posting '$title' has been received and is under review before publishing."
                        ),
                        detailsList = listOf(
                            tr("المسمى الوظيفي", "Job Title") to title,
                            tr("اسم المنشأة / الشركة", "Company / Organization") to company,
                            tr("رقم التواصل", "Contact Phone") to phone,
                            tr("المدينة", "City") to city
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingProperty -> {
                    val prop = currentStatus.property
                    val title = prop.title.ifBlank { tr("عقار جديد", "New Property") }
                    val price = prop.price
                    val currency = prop.currency.ifBlank { tr("ريال يمني", "YER") }
                    val phone = prop.phone.ifBlank { unspecified }
                    val city = localizeCityName(prop.cityId.ifBlank { "صنعاء" }, isEn)
                    val neighborhood = prop.localNeighborhood
                    PendingApprovalView(
                        title = tr("🏢 طلب إدراج العقار قيد المراجعة", "🏢 Property Listing Under Review"),
                        message = tr(
                            "تم استلام بيانات العقار/المكتب '$title' وهو قيد المراجعة والاعتماد.",
                            "Your property listing '$title' has been received and is under review."
                        ),
                        detailsList = listOf(
                            tr("عنوان العقار", "Property Title") to title,
                            tr("السعر", "Price") to if (price > 0) "$price $currency" else tr("حسب الاتفاق", "Negotiable"),
                            tr("رقم التواصل", "Contact Phone") to phone,
                            tr("المنطقة والحي", "City & District") to if (neighborhood.isNotBlank()) "$city - $neighborhood" else city
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingTechnician -> {
                    val pending = currentStatus.provider
                    val name = pending.name.ifBlank { tr("فني جديد", "New Technician") }
                    val phone = pending.phone.ifBlank { unspecified }
                    val area = localizeCityName(pending.area.ifBlank { "صنعاء" }, isEn)
                    val neighborhood = pending.localNeighborhood
                    val profession = pending.profession.ifBlank { pending.specialization }.ifBlank { tr("مهنة فنية", "Technical Trade") }
                    PendingApprovalView(
                        title = tr("🔧 طلب الانضمام كفني / مهني قيد المراجعة", "🔧 Technician Join Request Under Review"),
                        message = tr(
                            "تم استلام بياناتك بنجاح وجاري مراجعة المؤهلات وتفعيل ملفك المهني في الدليل.",
                            "Your details have been received. Your qualifications are under review to activate your profile."
                        ),
                        detailsList = listOf(
                            tr("الاسم", "Name") to name,
                            tr("المهنة / التخصص", "Profession / Specialty") to profession,
                            tr("رقم التواصل", "Contact Phone") to phone,
                            tr("المنطقة والحي", "City & District") to if (neighborhood.isNotBlank()) "$area - $neighborhood" else area
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingJobSeeker -> {
                    val pending = currentStatus.provider
                    val name = pending.name.ifBlank { tr("متقدم للوظيفة", "Job Applicant") }
                    val phone = pending.phone.ifBlank { unspecified }
                    val area = localizeCityName(pending.area.ifBlank { "صنعاء" }, isEn)
                    val neighborhood = pending.localNeighborhood
                    val customCat = pending.customCategoryName.ifBlank { pending.specialization }.ifBlank { tr("باحث عن عمل", "Job Seeker") }
                    val qual = pending.qualification.ifBlank { tr("مؤهل مهني", "Professional Qualification") }
                    val exp = pending.experienceYears.takeIf { it.isNotBlank() } ?: unspecified
                    PendingApprovalView(
                        title = tr("👨‍💼 طلب التقديم للوظائف قيد المراجعة والاعتماد", "👨‍💼 Job Seeker Application Under Review"),
                        message = tr(
                            "تم استلام ملفك المهني بنجاح وجاري مراجعة مؤهلاتك من قِبل إدارة المنصة لربطك بالفرص المناسبة.",
                            "Your profile has been received and is under review to match you with relevant opportunities."
                        ),
                        detailsList = listOf(
                            tr("اسم المتقدم", "Applicant Name") to name,
                            tr("المجال والتخصص", "Field & Specialty") to customCat,
                            tr("المؤهل وسنوات الخبرة", "Qualification & Experience") to "$qual ($exp)",
                            tr("رقم التواصل", "Contact Phone") to phone,
                            tr("المدينة والحي", "City & District") to if (neighborhood.isNotBlank()) "$area - $neighborhood" else area
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingClient -> {
                    val userMap = currentStatus.userMap
                    val name = (userMap["name"] as? String)?.ifBlank { tr("عميل جديد", "New Customer") } ?: tr("عميل جديد", "New Customer")
                    val phone = (userMap["phone"] as? String)?.ifBlank { unspecified } ?: unspecified
                    val res = localizeCityName((userMap["residence"] as? String)?.ifBlank { "صنعاء" } ?: "صنعاء", isEn)
                    PendingApprovalView(
                        title = tr("👤 طلب تسجيل حساب العميل قيد المراجعة", "👤 Customer Account Registration Under Review"),
                        message = tr(
                            "تم استلام بيانات تسجيلك كعميل وجاري تفعيل حسابك للاستفادة من كافة خدمات التطبيق والعروض.",
                            "Your customer registration has been received and your account is being activated."
                        ),
                        detailsList = listOf(
                            tr("الاسم الكامل", "Full Name") to name,
                            tr("رقم الهاتف", "Phone Number") to phone,
                            tr("المدينة / المحافظة", "City / Governorate") to res
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingGeneric -> {
                    PendingApprovalView(
                        title = tr("⏳ طلب الانضمام قيد المراجعة والتدقيق", "⏳ Join Request Under Review"),
                        message = tr(
                            "طلبك قيد المراجعة الإدارية. سيصلك إشعار فور الاعتماد وتفعيل حسابك.",
                            "Your request is under admin review. You will be notified once your account is activated."
                        ),
                        detailsList = listOf(tr("رقم الهاتف المسجل", "Registered Phone") to (currentStatus.phone ?: unspecified)),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("📋", fontSize = 42.sp)
                        Text(
                            text = tr("لا يوجد طلب انضمام مسجل حالياً", "No join request registered"),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.textPrimary
                        )
                        Text(
                            text = tr("يمكنك تقديم طلب انضمام جديد أو استعادة حسابك برقم الهاتف.", "You can submit a new join request or recover your account with your phone number."),
                            fontSize = 12.sp,
                            color = themeColors.textSecondary
                        )
                        Button(
                            onClick = { viewModel.cancelOrResetJoinRequest(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                        ) {
                            Text(tr("بدء التسجيل الآن", "Start Registration"), color = androidx.compose.ui.graphics.Color.Black, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { viewModel.goBack() }) {
                            Text(tr("رجوع", "Back"), color = themeColors.textSecondary)
                        }
                    }
                }
            }
        }
    }
}
