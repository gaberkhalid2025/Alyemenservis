package com.example.ui.screens.bookings

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import com.example.ui.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.ui.MainViewModel
import androidx.activity.compose.BackHandler
import com.example.utils.VisualThemePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstantRequestsScreen(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onBackClick: () -> Unit = {}
) {
    BackHandler { onBackClick() }
    val instantReqViewModel: InstantRequestScreenViewModel = hiltViewModel()
    val uiState by instantReqViewModel.uiState.collectAsStateWithLifecycle()

    val instantRequests by viewModel.instantRequests.collectAsStateWithLifecycle()
    val requestOffers by viewModel.requestOffers.collectAsStateWithLifecycle()
    
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()

    val cleanUserPhone = remember(currentUserPhone) {
        com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(currentUserPhone)
    }
    val fbUid = remember {
        runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }
            .getOrNull()?.takeIf { !it.isAnonymous }?.uid.orEmpty()
    }

    val filteredList = remember(instantRequests, uiState.selectedTab, uiState.searchQuery, cleanUserPhone, currentUserId, fbUid, adminRole) {
        instantRequests.filter { req ->
            val reqPhoneClean = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(req.userPhone)
            val isStaff = adminRole.trim().uppercase() in setOf("OWNER", "ADMIN", "SUPERVISOR", "SUPER_ADMIN", "MAIN_ADMIN")
            val matchesTab = if (uiState.selectedTab == 0) {
                isStaff ||
                    (cleanUserPhone.isNotBlank() && reqPhoneClean == cleanUserPhone) ||
                    (currentUserId.isNotBlank() && currentUserId != "guest" && req.userId == currentUserId) ||
                    (fbUid.isNotBlank() && req.userId == fbUid)
            } else {
                req.status == "WAITING_FOR_OFFERS" || req.status == "REVIEWING_OFFERS"
            }
            val matchesQuery = uiState.searchQuery.isBlank() ||
                    req.requestCode.contains(uiState.searchQuery, ignoreCase = true) ||
                    req.serviceTitle.contains(uiState.searchQuery, ignoreCase = true) ||
                    req.userCity.contains(uiState.searchQuery, ignoreCase = true)
            matchesTab && matchesQuery
        }.sortedByDescending { it.createdAt }
    }

    val isAccentLight = remember(themeColors.accent) {
        androidx.core.graphics.ColorUtils.calculateLuminance(
            android.graphics.Color.argb(
                (themeColors.accent.alpha * 255).toInt(),
                (themeColors.accent.red * 255).toInt(),
                (themeColors.accent.green * 255).toInt(),
                (themeColors.accent.blue * 255).toInt()
            )
        ) > 0.45
    }
    val onAccentColor = if (isAccentLight) Color(0xFF0B1120) else Color.White

    Scaffold(
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Column {
                        Text("🚨 اطلب خدمتك الآن (مزايدة فورية)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = themeColors.textPrimary)
                        Text("عروض أسعار تنافسية ومباشرة خلال ساعتين ⏱️", fontSize = 11.sp, color = themeColors.accent)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = themeColors.textPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = themeColors.surface)
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { instantReqViewModel.setShowCreateDialog(true) },
                containerColor = themeColors.accent,
                contentColor = onAccentColor,
                icon = { Icon(Icons.Default.Add, contentDescription = null, tint = onAccentColor) },
                text = { Text("اطلب خدمتك الآن ⚡", fontWeight = FontWeight.Bold, color = onAccentColor) }
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = themeColors.background
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            TabRow(
                selectedTabIndex = uiState.selectedTab,
                containerColor = themeColors.surface,
                contentColor = themeColors.accent
            ) {
                Tab(
                    selected = uiState.selectedTab == 0,
                    onClick = { instantReqViewModel.setTab(0) },
                    selectedContentColor = themeColors.accent,
                    unselectedContentColor = themeColors.textSecondary,
                    text = { Text("طلباتي السابقة 📑", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = uiState.selectedTab == 1,
                    onClick = { instantReqViewModel.setTab(1) },
                    selectedContentColor = themeColors.accent,
                    unselectedContentColor = themeColors.textSecondary,
                    text = { Text("سوق الطلبات المفتوحة (للفنيين) 🛠️", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
            }
            
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = { instantReqViewModel.setSearchQuery(it) },
                placeholder = { Text("بحث بالرقم أو الخدمة أو المدينة...", fontSize = 12.sp, color = themeColors.textSecondary) },
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = themeColors.accent,
                    unfocusedBorderColor = themeColors.border,
                    focusedTextColor = themeColors.textPrimary,
                    unfocusedTextColor = themeColors.textPrimary
                )
            )

            InstantRequestList(
                requests = filteredList,
                offers = requestOffers,
                currentUserId = currentUserId,
                themeColors = themeColors,
                onCreateRequestClick = { instantReqViewModel.setShowCreateDialog(true) },
                onRetryClick = { viewModel.refreshData() },
                onViewOffers = { instantReqViewModel.setSelectedRequestForOffers(it) },
                onSubmitOffer = { instantReqViewModel.setSelectedRequestForSubmitOffer(it) }
            )
        }
    }

    if (uiState.showCreateDialog) {
        CreateInstantRequestDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { instantReqViewModel.setShowCreateDialog(false) }
        )
    }

    uiState.selectedRequestForOffers?.let { req ->
        val reqOffers = requestOffers.filter { it.requestId == req.id }
        ReviewOffersDialog(
            request = req,
            offers = reqOffers,
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { instantReqViewModel.setSelectedRequestForOffers(null) },
            onAcceptOffer = { selectedOffer ->
                viewModel.acceptRequestOffer(req, selectedOffer)
                instantReqViewModel.setSelectedRequestForOffers(null)
            }
        )
    }

    uiState.selectedRequestForSubmitOffer?.let { req ->
        SubmitOfferDialog(
            request = req,
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { instantReqViewModel.setSelectedRequestForSubmitOffer(null) }
        )
    }
}
