package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BusinessType
import com.example.data.JobEntity
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.data.UnifiedBusinessAccount
import com.example.ui.helpers.AppPreferenceHelper
import com.example.ui.screens.owner.GalleryManagementScreen
import com.example.ui.screens.owner.OffersManagementScreen
import com.example.ui.screens.owner.OwnerDashboardScreen
import com.example.ui.screens.owner.PriceManagementScreen
import com.example.ui.screens.owner.ProductServiceManagementScreen
import com.example.utils.VisualThemePalette

@Composable
internal fun OwnerRoutesHost(
    activeScreen: String,
    viewModel: MainViewModel,
    stores: List<StoreEntity>,
    providers: List<ProviderEntity>,
    properties: List<PropertyEntity>,
    jobs: List<JobEntity>,
    joinRequestPhone: String,
    currentUserPhone: String,
    currentUserId: String,
    currentUserName: String,
    themeColors: VisualThemePalette
) {
    val resolvedOwnerAccount = remember(
        viewModel.selectedStore,
        viewModel.selectedProvider,
        viewModel.selectedProperty,
        viewModel.selectedJob,
        stores,
        providers,
        properties,
        jobs,
        joinRequestPhone,
        currentUserPhone,
        currentUserId,
        currentUserName
    ) {
        resolveActiveOwnerAccount(
            viewModel = viewModel,
            stores = stores,
            providers = providers,
            properties = properties,
            jobs = jobs,
            joinPhone = joinRequestPhone,
            currentUserPhone = currentUserPhone,
            currentUserId = currentUserId,
            currentUserName = currentUserName
        )
    }
    BackHandler { viewModel.goBack() }
    when (activeScreen) {
        AppScreens.PRODUCTS_MGMT_VIEW -> {
            OwnerSubScreenScaffold(
                title = tr("إدارة المنتجات والخدمات", "Manage Products & Services"),
                themeColors = themeColors,
                onBack = { viewModel.goBack() }
            ) {
                ProductServiceManagementScreen(
                    account = resolvedOwnerAccount,
                    viewModel = viewModel,
                    themeColors = themeColors
                )
            }
        }
        AppScreens.PRICE_MGMT_VIEW -> {
            OwnerSubScreenScaffold(
                title = tr("إدارة وتحديث الأسعار", "Manage & Update Prices"),
                themeColors = themeColors,
                onBack = { viewModel.goBack() }
            ) {
                PriceManagementScreen(
                    account = resolvedOwnerAccount,
                    viewModel = viewModel,
                    themeColors = themeColors
                )
            }
        }
        AppScreens.OFFERS_MGMT_VIEW -> {
            OwnerSubScreenScaffold(
                title = tr("إدارة العروض والكوبونات", "Manage Offers & Coupons"),
                themeColors = themeColors,
                onBack = { viewModel.goBack() }
            ) {
                OffersManagementScreen(
                    account = resolvedOwnerAccount,
                    viewModel = viewModel,
                    themeColors = themeColors
                )
            }
        }
        AppScreens.GALLERY_MGMT_VIEW -> {
            OwnerSubScreenScaffold(
                title = tr("إدارة معرض الصور", "Manage Photo Gallery"),
                themeColors = themeColors,
                onBack = { viewModel.goBack() }
            ) {
                GalleryManagementScreen(
                    account = resolvedOwnerAccount,
                    viewModel = viewModel,
                    themeColors = themeColors
                )
            }
        }
        else -> {
            OwnerDashboardScreen(
                account = resolvedOwnerAccount,
                viewModel = viewModel,
                themeColors = themeColors,
                onNavigateTab = { tab ->
                    when (tab) {
                        1 -> viewModel.navigateToScreen(AppScreens.PRODUCTS_MGMT_VIEW)
                        2 -> viewModel.navigateToScreen(AppScreens.OFFERS_MGMT_VIEW)
                        3 -> viewModel.navigateToScreen(AppScreens.PRICE_MGMT_VIEW)
                        5 -> viewModel.navigateToScreen(AppScreens.GALLERY_MGMT_VIEW)
                        4, 6 -> viewModel.navigateToScreen(AppScreens.OWNER_PROFILE_VIEW)
                    }
                },
                onBackClick = { viewModel.goBack() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OwnerSubScreenScaffold(
    title: String,
    themeColors: VisualThemePalette,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = themeColors.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = themeColors.surface)
            )
        },
        containerColor = themeColors.background
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(themeColors.background)
        ) {
            content()
        }
    }
}

private fun resolveActiveOwnerAccount(
    viewModel: MainViewModel,
    stores: List<StoreEntity>,
    providers: List<ProviderEntity>,
    properties: List<PropertyEntity>,
    jobs: List<JobEntity> = emptyList(),
    joinPhone: String,
    currentUserPhone: String,
    currentUserId: String,
    currentUserName: String
): UnifiedBusinessAccount {
    val cleanPhone = AppPreferenceHelper.normalizePhoneNumber(joinPhone.ifBlank { currentUserPhone })

    val selStore = viewModel.selectedStore ?: stores.find {
        !it.isDeleted && (
            (cleanPhone.isNotBlank() && (AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanPhone || AppPreferenceHelper.normalizePhoneNumber(it.ownerId) == cleanPhone)) ||
                (currentUserId.isNotBlank() && (it.ownerId == currentUserId || it.id == currentUserId))
            )
    }
    if (selStore != null) {
        val sec = selStore.sectionId.lowercase()
        val resolvedSec = when {
            sec.contains("restaurant") || selStore.name.contains("مطعم") -> "restaurants"
            sec.contains("medical") || selStore.medicalLicenseNo.isNotBlank() || selStore.name.contains("طبي") || selStore.name.contains("عيادة") -> "medical"
            else -> "stores"
        }
        return UnifiedBusinessAccount.fromStore(selStore, resolvedSec).let { acc ->
            acc.copy(ownerName = acc.ownerName.ifBlank { currentUserName })
        }
    }

    val selProvider = viewModel.selectedProvider ?: providers.find {
        !it.isDeleted && (
            (cleanPhone.isNotBlank() && AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanPhone) ||
                (currentUserId.isNotBlank() && it.id == currentUserId)
            )
    }
    if (selProvider != null) {
        val isMed = selProvider.providerType.contains("medical", ignoreCase = true) ||
            selProvider.categoryId.contains("medical", ignoreCase = true) ||
            selProvider.profession.contains("طبي", ignoreCase = true) ||
            selProvider.profession.contains("عياد", ignoreCase = true) ||
            selProvider.profession.contains("مستشفى", ignoreCase = true)
        return UnifiedBusinessAccount.fromProvider(selProvider).copy(
            businessType = if (isMed) BusinessType.MEDICAL else BusinessType.TECHNICIAN
        )
    }

    val selProperty = viewModel.selectedProperty ?: properties.find {
        !it.isDeleted && (
            (cleanPhone.isNotBlank() && (AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanPhone || AppPreferenceHelper.normalizePhoneNumber(it.ownerId) == cleanPhone)) ||
                (currentUserId.isNotBlank() && (it.ownerId == currentUserId || it.id == currentUserId))
            )
    }
    if (selProperty != null) {
        return UnifiedBusinessAccount.fromProperty(selProperty).let { acc ->
            acc.copy(ownerName = acc.ownerName.ifBlank { currentUserName })
        }
    }

    val selJob = viewModel.selectedJob ?: jobs.find {
        !it.isDeleted && (
            (cleanPhone.isNotBlank() && (AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanPhone || AppPreferenceHelper.normalizePhoneNumber(it.ownerId) == cleanPhone)) ||
                (currentUserId.isNotBlank() && (it.ownerId == currentUserId || it.id == currentUserId))
            )
    }
    if (selJob != null) {
        return UnifiedBusinessAccount.fromJob(selJob).let { acc ->
            acc.copy(ownerName = acc.ownerName.ifBlank { currentUserName })
        }
    }

    return UnifiedBusinessAccount(
        id = currentUserId.ifBlank { cleanPhone.ifBlank { "owner_guest" } },
        name = currentUserName.ifBlank { "حساب الأعمال" },
        phone = joinPhone.ifBlank { currentUserPhone },
        description = "لوحة تحكم الأعمال"
    )
}
