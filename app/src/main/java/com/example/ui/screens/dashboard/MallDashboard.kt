package com.example.ui.screens.dashboard

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import androidx.activity.compose.BackHandler
import com.example.ui.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.data.MallEntity
import com.example.data.StoreEntity
import com.example.data.UnifiedBusinessAccount
import com.example.data.repositories.MallRepository
import com.example.data.repositories.MallTenantItem
import com.example.domain.entities.DashboardStatsEntity
import com.example.ui.MainViewModel
import com.example.ui.helpers.AppPreferenceHelper
import com.example.ui.screens.dashboard.components.AddMallTenantDialog
import com.example.ui.screens.dashboard.components.MallDirectoryTab
import com.example.ui.screens.dashboard.components.UnifiedLoadingIndicator
import com.example.ui.screens.dashboard.viewmodels.StoreDashboardViewModel
import com.example.ui.screens.dashboard.viewmodels.formatDashboardError
import com.example.utils.BookingStatus
import com.example.utils.VisualThemePalette
import kotlinx.coroutines.launch

/**
 * 🏬 MallDashboard
 * لوحة تحكم مخصصة للمراكز التجارية والمولات:
 * إدارة عدد الطوابق، دليل المحلات المستأجرة داخل كل دور، العروض، التقييمات، وإعدادات المول.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MallDashboard(
    account: UnifiedBusinessAccount,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onBackClick: () -> Unit,
    initialTab: Int = 0,
    mallViewModel: StoreDashboardViewModel = hiltViewModel()
) {
    BackHandler { onBackClick() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 5)) }

    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val liveAccount = remember(stores, account) {
        stores.find { it.id == account.id }
            ?.let { UnifiedBusinessAccount.fromStore(it, "malls") }
            ?: account
    }

    LaunchedEffect(liveAccount.id) {
        mallViewModel.initialize(liveAccount.id)
    }

    val uiState by mallViewModel.uiState.collectAsStateWithLifecycle()
    val allBookings by viewModel.bookings.collectAsStateWithLifecycle()

    val cleanAccPhone = remember(liveAccount.phone) {
        AppPreferenceHelper.normalizePhoneNumber(liveAccount.phone)
    }
    val mallOrders = remember(allBookings, liveAccount.id, cleanAccPhone) {
        allBookings.filter { b ->
            b.providerId == liveAccount.id ||
                (cleanAccPhone.isNotBlank() &&
                    AppPreferenceHelper.normalizePhoneNumber(b.providerPhone) == cleanAccPhone)
        }
    }

    var mallEntity by remember(liveAccount.id) {
        mutableStateOf(
            MallRepository.defaultMallFromStore(
                liveAccount.rawStore ?: StoreEntity(
                    id = liveAccount.id,
                    sectionId = "malls",
                    name = liveAccount.name,
                    description = liveAccount.description,
                    phone = liveAccount.phone,
                    cityId = liveAccount.cityId,
                    localNeighborhood = liveAccount.neighborhood,
                    coverImage = liveAccount.coverImage,
                    logoImage = liveAccount.logoImage,
                    workingHours = liveAccount.workingHours,
                    latitude = liveAccount.latitude,
                    longitude = liveAccount.longitude
                )
            )
        )
    }
    var tenants by remember(liveAccount.id) { mutableStateOf<List<MallTenantItem>>(emptyList()) }
    var floorsCount by remember(liveAccount.id) { mutableIntStateOf(3) }
    var isMallLoading by remember(liveAccount.id) { mutableStateOf(true) }
    var isSavingMall by remember { mutableStateOf(false) }
    var selectedFloorFilter by remember { mutableIntStateOf(-1) }
    var showAddTenantDialog by remember { mutableStateOf(false) }

    LaunchedEffect(liveAccount.id) {
        isMallLoading = true
        val storeSource = liveAccount.rawStore ?: StoreEntity(
            id = liveAccount.id,
            sectionId = "malls",
            name = liveAccount.name,
            description = liveAccount.description,
            phone = liveAccount.phone,
            cityId = liveAccount.cityId,
            localNeighborhood = liveAccount.neighborhood,
            coverImage = liveAccount.coverImage,
            logoImage = liveAccount.logoImage,
            workingHours = liveAccount.workingHours,
            latitude = liveAccount.latitude,
            longitude = liveAccount.longitude
        )
        val resolved = MallRepository.getOrResolveMall(storeSource)
        mallEntity = resolved
        floorsCount = resolved.floorsCount.coerceIn(1, 20)
        tenants = MallRepository.parseTenantsJson(resolved.floorsDirectoryJson)
        isMallLoading = false
    }

    LaunchedEffect(mallViewModel) {
        mallViewModel.eventFlow.collect { event ->
            when (event) {
                is DashboardEvent.ShowToast ->
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                else -> {}
            }
        }
    }

    val computedStats = remember(uiState.stats, uiState.isLoading, mallOrders, uiState.reviews, tenants, liveAccount) {
        val activeCount = mallOrders.count {
            it.status.uppercase() in listOf(
                BookingStatus.PENDING.code,
                BookingStatus.ACCEPTED.code,
                BookingStatus.IN_PROGRESS.code,
                "IN_PREPARATION",
                "READY"
            )
        }
        val completedCount = mallOrders.count {
            it.status.uppercase() in listOf(BookingStatus.COMPLETED.code, BookingStatus.PAID.code, BookingStatus.CLOSED.code, "DELIVERED")
        }
        val revenue = mallOrders
            .filter { it.status.uppercase() in listOf(BookingStatus.COMPLETED.code, BookingStatus.PAID.code, BookingStatus.CLOSED.code, "DELIVERED") }
            .sumOf { if (it.totalAmount > 0.0) it.totalAmount else it.price }
        val avgRating = if (uiState.reviews.isNotEmpty()) {
            uiState.reviews.map { it.rating }.average()
        } else {
            liveAccount.rating.toDouble().takeIf { it > 0.0 } ?: 5.0
        }
        // [إصلاح 10/10] اعتماد القائمة الحية بدلاً من maxOf لمنع بقاء أعداد قديمة منتفخة بعد الحذف أو الإلغاء
        val ordersReady = mallOrders.isNotEmpty() || !uiState.isLoading
        val liveReviewsCount = maxOf(uiState.reviews.size, liveAccount.numReviews)
        DashboardStatsEntity(
            totalViews = uiState.stats.totalViews,
            activeBookingsCount = if (ordersReady) activeCount else uiState.stats.activeBookingsCount,
            completedBookingsCount = if (ordersReady) completedCount else uiState.stats.completedBookingsCount,
            averageRating = avgRating,
            totalReviewsCount = if (liveReviewsCount > 0 || !uiState.isLoading) liveReviewsCount else uiState.stats.totalReviewsCount,
            totalRevenueYer = if (ordersReady) revenue else uiState.stats.totalRevenueYer,
            totalProductsCount = if (tenants.isNotEmpty() || !uiState.isLoading) tenants.size else uiState.stats.totalProductsCount,
            pendingRequestsCount = mallOrders.count { it.status.equals(BookingStatus.PENDING.code, ignoreCase = true) }
        )
    }

    val openClientChat: (String) -> Unit = { clientIdOrPhone ->
        val matched = mallOrders.find {
            it.clientId == clientIdOrPhone ||
                it.customerPhone == clientIdOrPhone ||
                it.customerPhone.ifBlank { it.clientPhone } == clientIdOrPhone
        }
        val targetName = matched?.customerName?.ifBlank { matched.clientName }
            ?.ifBlank { "العميل" } ?: "العميل"
        val targetPhone = matched?.customerPhone?.ifBlank { matched.clientPhone }
            ?.ifBlank { clientIdOrPhone } ?: clientIdOrPhone
        viewModel.openOrCreateChatChannel(
            targetId = clientIdOrPhone.ifBlank { targetPhone },
            targetType = "CLIENT",
            targetName = targetName,
            targetPhone = targetPhone,
            relatedEntityId = liveAccount.id,
            relatedEntityType = "STORE",
            onCreated = { channel ->
                if (channel != null) {
                    viewModel.targetChatChannelId = channel.id
                    viewModel.targetChatUserId = clientIdOrPhone.ifBlank { targetPhone }
                    viewModel.targetChatUserName = targetName
                    viewModel.targetChatRelatedEntityId = liveAccount.id
                    viewModel.targetChatRelatedEntityType = "STORE"
                    viewModel.navigateToScreen(com.example.ui.AppScreens.CHAT_DIRECT)
                }
            }
        )
    }

    val tabs = listOf(
        "طوابق ومحلات المول 🏬",
        "العروض 🔥",
        "الطلبات 📦",
        "التقييمات ⭐",
        "الإحصائيات 📊",
        "الإعدادات ⚙️"
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Column {
                        Text(
                            text = "لوحة إدارة المركز التجاري 🏬",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.textPrimary
                        )
                        Text(
                            text = "${liveAccount.name} • $floorsCount طوابق • ${tenants.size} محل",
                            fontSize = 11.sp,
                            color = themeColors.textSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("mall_dashboard_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = themeColors.textPrimary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.logout(context) },
                        modifier = Modifier.size(48.dp).testTag("mall_dashboard_logout_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "تسجيل الخروج",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = themeColors.surface)
            )
        },
        containerColor = themeColors.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            ScrollableTabRow(
                selectedTabIndex = activeTab,
                containerColor = themeColors.surface,
                contentColor = themeColors.accent,
                edgePadding = 12.dp
            ) {
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = activeTab == index,
                        onClick = { activeTab = index },
                        text = {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (activeTab == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (activeTab == index) themeColors.accent else themeColors.textSecondary
                            )
                        }
                    )
                }
            }

            if (uiState.isLoading && isMallLoading) {
                UnifiedLoadingIndicator(themeColors = themeColors)
            } else {
                when (activeTab) {
                    0 -> MallDirectoryTab(
                        mall = mallEntity,
                        floorsCount = floorsCount,
                        tenants = tenants,
                        selectedFloorFilter = selectedFloorFilter,
                        isSaving = isSavingMall,
                        themeColors = themeColors,
                        onSelectFloor = { selectedFloorFilter = it },
                        onFloorsCountChange = { newCount ->
                            val clamped = newCount.coerceIn(1, 20)
                            floorsCount = clamped
                            isSavingMall = true
                            scope.launch {
                                val res = MallRepository.saveMallDirectory(mallEntity, tenants, clamped)
                                isSavingMall = false
                                res.onSuccess { mallEntity = it }
                            }
                        },
                        onOpenAddTenant = { showAddTenantDialog = true },
                        onDeleteTenant = { itemId ->
                            val updated = tenants.filterNot { it.id == itemId }
                            tenants = updated
                            isSavingMall = true
                            scope.launch {
                                val res = MallRepository.saveMallDirectory(mallEntity, updated, floorsCount)
                                isSavingMall = false
                                res.onSuccess {
                                    mallEntity = it
                                    Toast.makeText(context, "تم حذف المحل من الدليل 🗑️", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        formatDashboardError(err, "تعذر الحفظ الآن، يرجى المحاولة"),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    )
                    1 -> TabOffersCoupons(storeId = liveAccount.id, themeColors = themeColors)
                    2 -> TabBookingsOrders(
                        bookings = mallOrders,
                        themeColors = themeColors,
                        onAcceptBooking = { bId -> viewModel.updateBookingStatus(bId, "IN_PREPARATION") },
                        onRejectBooking = { bId, reason -> viewModel.updateBookingStatus(bId, BookingStatus.REJECTED.code, reason) },
                        onStartProgress = { bId -> viewModel.updateBookingStatus(bId, "READY") },
                        onCompleteBooking = { bId -> viewModel.updateBookingStatus(bId, "DELIVERED") },
                        onChatWithClient = openClientChat,
                        onUpdateOrderStatus = { bId, status ->
                            viewModel.updateBookingStatus(bId, status)
                            Toast.makeText(context, "تم تحديث حالة الطلب ✅", Toast.LENGTH_SHORT).show()
                        }
                    )
                    3 -> TabReviewsFeedback(
                        reviews = uiState.reviews,
                        themeColors = themeColors,
                        onReplySubmit = { revId, reply -> mallViewModel.replyToReview(revId, reply) }
                    )
                    4 -> TabStatisticsGrowth(stats = computedStats, themeColors = themeColors)
                    5 -> TabProfileEdit(
                        name = liveAccount.name,
                        phone = liveAccount.phone,
                        cityArea = liveAccount.neighborhood.ifBlank { liveAccount.cityId },
                        description = liveAccount.description,
                        workingHours = liveAccount.workingHours,
                        photoUrl = liveAccount.logoImage,
                        coverUrl = liveAccount.coverImage,
                        isAvailable = liveAccount.rawStore?.isOpen ?: true,
                        rating = liveAccount.rating.toDouble(),
                        reviewCount = liveAccount.numReviews,
                        latitude = liveAccount.latitude,
                        longitude = liveAccount.longitude,
                        themeColors = themeColors,
                        onChangePhoto = { url ->
                            mallViewModel.updateProfile(
                                name = liveAccount.name,
                                cityArea = liveAccount.neighborhood.ifBlank { liveAccount.cityId },
                                description = liveAccount.description,
                                workingHours = liveAccount.workingHours,
                                isAvailable = liveAccount.rawStore?.isOpen ?: true,
                                photoUrl = url
                            )
                        },
                        onChangeCover = { url ->
                            mallViewModel.updateProfile(
                                name = liveAccount.name,
                                cityArea = liveAccount.neighborhood.ifBlank { liveAccount.cityId },
                                description = liveAccount.description,
                                workingHours = liveAccount.workingHours,
                                isAvailable = liveAccount.rawStore?.isOpen ?: true,
                                coverUrl = url
                            )
                        },
                        onSaveLocation = { lat, lng ->
                            mallViewModel.updateProfile(
                                name = liveAccount.name,
                                cityArea = liveAccount.neighborhood.ifBlank { liveAccount.cityId },
                                description = liveAccount.description,
                                workingHours = liveAccount.workingHours,
                                isAvailable = liveAccount.rawStore?.isOpen ?: true,
                                latitude = lat,
                                longitude = lng
                            )
                        },
                        onSaveProfileWithLocation = { name, editedPhone, city, desc, hours, available, lat, lng ->
                            mallViewModel.updateProfile(
                                name = name,
                                cityArea = city,
                                description = desc,
                                workingHours = hours,
                                isAvailable = available,
                                phone = editedPhone,
                                latitude = lat,
                                longitude = lng
                            )
                        },
                        onSaveProfile = { name, editedPhone, city, desc, hours, available ->
                            mallViewModel.updateProfile(name, city, desc, hours, available, phone = editedPhone)
                        },
                        onChangePassword = { oldP, newP -> mallViewModel.changePassword(oldP, newP) }
                    )
                }
            }
        }
    }

    if (showAddTenantDialog) {
        AddMallTenantDialog(
            maxFloors = floorsCount,
            themeColors = themeColors,
            onDismiss = { showAddTenantDialog = false },
            onAdd = { newItem ->
                val updated = tenants + newItem
                tenants = updated
                showAddTenantDialog = false
                isSavingMall = true
                scope.launch {
                    val res = MallRepository.saveMallDirectory(mallEntity, updated, floorsCount)
                    isSavingMall = false
                    res.onSuccess {
                        mallEntity = it
                        Toast.makeText(context, "تمت إضافة المحل إلى دليل المول ✅", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            formatDashboardError(err, "فشل حفظ الدليل"),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        )
    }
}

