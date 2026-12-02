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

    LaunchedEffect(activeChatChannel) {
        val ch = activeChatChannel ?: return@LaunchedEffect
        viewModel.targetChatChannelId = ch.id
        viewModel.targetChatUserId = ch.targetPhone.ifBlank { ch.clientId }
        viewModel.targetChatUserName = ch.title.ifBlank { ch.targetName.ifBlank { "المحادثة" } }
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
            when (currentStatus) {
                is JoinStatus.Rejected -> {
                    RejectedView(
                        reason = currentStatus.reason ?: "تم رفض الطلب لعدم استيفاء الشروط الخاصة بالخدمة.",
                        onReapply = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingStore -> {
                    val store = currentStatus.store
                    val storeName = store.name.ifBlank { "متجر جديد" }
                    val ownerName = store.ownerName.ifBlank { "غير محدد" }
                    val phone = store.phone.ifBlank { "غير محدد" }
                    val city = store.cityId.ifBlank { "صنعاء" }
                    val neighborhood = store.localNeighborhood
                    
                    PendingApprovalView(
                        title = "🏪 طلب انضمام المتجر / المحل قيد المراجعة",
                        message = "تم استلام طلب انضمام المتجر '${storeName}' وهو قيد المراجعة والاعتماد التجاري حالياً.",
                        detailsList = listOf(
                            "اسم المتجر / المحل" to storeName,
                            "اسم المالك / المسؤول" to ownerName,
                            "رقم الهاتف" to phone,
                            "المنطقة والحي" to "$city - $neighborhood"
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingRestaurant -> {
                    val store = currentStatus.store
                    val storeName = store.name.ifBlank { "مطعم / كافيه جديد" }
                    val ownerName = store.ownerName.ifBlank { "غير محدد" }
                    val phone = store.phone.ifBlank { "غير محدد" }
                    val city = store.cityId.ifBlank { "صنعاء" }
                    val neighborhood = store.localNeighborhood
                    
                    PendingApprovalView(
                        title = "🍽️ طلب انضمام المطعم / الكافيه قيد المراجعة",
                        message = "تم استلام طلب انضمام المطعم '${storeName}' وجاري مراجعته والتحقق من القوائم والبيانات من قِبل إدارة التطبيق.",
                        detailsList = listOf(
                            "اسم المطعم / الكافيه" to storeName,
                            "اسم المالك / المدير" to ownerName,
                            "رقم الهاتف" to phone,
                            "المنطقة والحي" to "$city - $neighborhood"
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingMedical -> {
                    val store = currentStatus.store
                    val storeName = store.name.ifBlank { "مركز طبي / عيادة جديدة" }
                    val ownerName = store.ownerName.ifBlank { "غير محدد" }
                    val phone = store.phone.ifBlank { "غير محدد" }
                    val city = store.cityId.ifBlank { "صنعاء" }
                    val neighborhood = store.localNeighborhood
                    
                    PendingApprovalView(
                        title = "🏥 طلب انضمام المركز الطبي / العيادة قيد المراجعة",
                        message = "تم استلام طلب انضمام '${storeName}' وجاري مراجعة التراخيص والاعتماد الطبي من قِبل إدارة التطبيق.",
                        detailsList = listOf(
                            "اسم المركز / العيادة" to storeName,
                            "اسم المسؤول / الطبيب" to ownerName,
                            "رقم الهاتف" to phone,
                            "المنطقة والحي" to "$city - $neighborhood"
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingJob -> {
                    val job = currentStatus.job
                    val title = job.title.ifBlank { "وظيفة جديدة" }
                    val company = job.companyName.ifBlank { "منشأة غير محددة" }
                    val phone = job.phone.ifBlank { "غير محدد" }
                    val city = job.cityId.ifBlank { "صنعاء" }
                    PendingApprovalView(
                        title = "💼 طلب نشر الوظيفة قيد المراجعة",
                        message = "تم استلام طلب نشر الشاغر الوظيفي '$title' وجاري مراجعته ونشره في قسم الوظائف.",
                        detailsList = listOf(
                            "المسمى الوظيفي" to title,
                            "اسم المنشأة / الشركة" to company,
                            "رقم التواصل" to phone,
                            "المدينة" to city
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingProperty -> {
                    val prop = currentStatus.property
                    val title = prop.title.ifBlank { "عقار جديد" }
                    val price = prop.price
                    val currency = prop.currency.ifBlank { "ريال يمني" }
                    val phone = prop.phone.ifBlank { "غير محدد" }
                    val city = prop.cityId.ifBlank { "صنعاء" }
                    val neighborhood = prop.localNeighborhood
                    PendingApprovalView(
                        title = "🏢 طلب إدراج العقار قيد المراجعة",
                        message = "تم استلام بيانات العقار/المكتب '$title' وهو قيد المراجعة والاعتماد.",
                        detailsList = listOf(
                            "عنوان العقار" to title,
                            "السعر" to if (price > 0) "$price $currency" else "حسب الاتفاق",
                            "رقم التواصل" to phone,
                            "المنطقة والحي" to "$city - $neighborhood"
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingTechnician -> {
                    val pending = currentStatus.provider
                    val name = pending.name.ifBlank { "فني جديد" }
                    val phone = pending.phone.ifBlank { "غير محدد" }
                    val area = pending.area.ifBlank { "صنعاء" }
                    val neighborhood = pending.localNeighborhood
                    val profession = pending.profession.ifBlank { pending.specialization }.ifBlank { "مهنة فنية" }
                    PendingApprovalView(
                        title = "🔧 طلب الانضمام كفني / مهني قيد المراجعة",
                        message = "تم استلام بياناتك بنجاح وجاري مراجعة المؤهلات وتفعيل ملفك المهني في الدليل.",
                        detailsList = listOf(
                            "الاسم" to name,
                            "المهنة / التخصص" to profession,
                            "رقم التواصل" to phone,
                            "المنطقة والحي" to "$area - $neighborhood"
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingJobSeeker -> {
                    val pending = currentStatus.provider
                    val name = pending.name.ifBlank { "متقدم للوظيفة" }
                    val phone = pending.phone.ifBlank { "غير محدد" }
                    val area = pending.area.ifBlank { "صنعاء" }
                    val neighborhood = pending.localNeighborhood
                    val customCat = pending.customCategoryName.ifBlank { pending.specialization }.ifBlank { "باحث عن عمل" }
                    val qual = pending.qualification.ifBlank { "مؤهل مهني" }
                    val exp = pending.experienceYears.takeIf { it.isNotBlank() } ?: "غير محدد"
                    PendingApprovalView(
                        title = "👨‍💼 طلب التقديم للوظائف قيد المراجعة والاعتماد",
                        message = "تم استلام ملفك المهني بنجاح وجاري مراجعة مؤهلاتك من قِبل إدارة المنصة لربطك بالفرص المناسبة.",
                        detailsList = listOf(
                            "اسم المتقدم" to name,
                            "المجال والتخصص" to customCat,
                            "المؤهل وسنوات الخبرة" to "$qual ($exp)",
                            "رقم التواصل" to phone,
                            "المدينة والحي" to "$area - $neighborhood"
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingClient -> {
                    val userMap = currentStatus.userMap
                    val name = (userMap["name"] as? String)?.ifBlank { "عميل جديد" } ?: "عميل جديد"
                    val phone = (userMap["phone"] as? String)?.ifBlank { "غير محدد" } ?: "غير محدد"
                    val res = (userMap["residence"] as? String)?.ifBlank { "صنعاء" } ?: "صنعاء"
                    PendingApprovalView(
                        title = "👤 طلب تسجيل حساب العميل قيد المراجعة",
                        message = "تم استلام بيانات تسجيلك كعميل وجاري تفعيل حسابك للاستفادة من كافة خدمات التطبيق والعروض.",
                        detailsList = listOf(
                            "الاسم الكامل" to name,
                            "رقم الهاتف" to phone,
                            "المدينة / المحافظة" to res
                        ),
                        onCancelRequest = { viewModel.cancelOrResetJoinRequest(context) },
                        themeColors = themeColors
                    )
                }
                is JoinStatus.PendingGeneric -> {
                    PendingApprovalView(
                        title = "⏳ طلب الانضمام قيد المراجعة والتدقيق",
                        message = "طلبك قيد المراجعة الإدارية. سيصلك إشعار فور الاعتماد وتفعيل حسابك.",
                        detailsList = listOf("رقم الهاتف المسجل" to (currentStatus.phone ?: "غير محدد")),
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
                            text = "لا يوجد طلب انضمام مسجل حالياً",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.textPrimary
                        )
                        Text(
                            text = "يمكنك تقديم طلب انضمام جديد أو استعادة حسابك برقم الهاتف.",
                            fontSize = 12.sp,
                            color = themeColors.textSecondary
                        )
                        Button(
                            onClick = { viewModel.cancelOrResetJoinRequest(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                        ) {
                            Text("بدء التسجيل الآن", color = androidx.compose.ui.graphics.Color.Black, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { viewModel.goBack() }) {
                            Text("رجوع", color = themeColors.textSecondary)
                        }
                    }
                }
            }
        }
    }
}
