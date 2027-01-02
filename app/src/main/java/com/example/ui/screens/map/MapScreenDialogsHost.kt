package com.example.ui.screens.map

import android.Manifest
import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.MainViewModel
import com.example.ui.components.AddCustomLandmarkDialog
import com.example.ui.components.ManualCoordinateDialog
import com.example.ui.dialogs.BookingDialog
import com.example.ui.screens.map.components.GroupTrackingDialog
import com.example.ui.screens.map.utils.MapDistanceCalculator
import com.example.utils.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 🗨️ MapScreenDialogsHost
 * استضافة جميع النوافذ والحوارات المنبثقة لشاشة الخريطة الرئيسية:
 * أذونات الموقع، حزم Valhalla، نداء SOS، تشخيص الخرائط، GNSS، تتبع المجموعة، الحجز، العناوين المحفوظة، اختيار الوجهة، والإحداثيات اليدوية
 */
@Composable
internal fun MapScreenDialogsHost(
    context: Context,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    viewModel: MainViewModel,
    state: MapScreenState,
    themeColors: VisualThemePalette,
    providers: List<ProviderEntity>,
    stores: List<StoreEntity>,
    hasRealLocation: Boolean,
    safeUserLat: Double,
    safeUserLng: Double,
    accuracyM: Float,
    showLocationDisclosure: Boolean,
    onDismissLocationDisclosure: () -> Unit,
    locationPermissionLauncher: ActivityResultLauncher<Array<String>>,
    showGnss: Boolean,
    onDismissGnss: () -> Unit,
    onOpenLandmarkAddress: () -> Unit,
    showGroupTracking: Boolean,
    onDismissGroupTracking: () -> Unit,
    onGroupMembersUpdated: (List<GroupMember>) -> Unit,
    onFocusGroupMember: (RealValhallaNavigator.SearchAddressResult) -> Unit,
    showDownloadDialog: Boolean,
    onDismissDownloadDialog: () -> Unit,
    onTilesDownloaded: () -> Unit,
    showSosDialog: Boolean,
    onDismissSosDialog: () -> Unit,
    showDiagnostics: Boolean,
    onDismissDiagnostics: () -> Unit,
    onDiagnosticsTilesUpdated: () -> Unit,
    showSavedAddresses: Boolean,
    savedAddresses: List<LandmarkAddress>,
    onSavedAddressesUpdated: (List<LandmarkAddress>) -> Unit,
    addressStore: LandmarkAddressStore,
    onDismissSavedAddresses: () -> Unit,
    showDestinationPicker: Boolean,
    onDismissDestinationPicker: () -> Unit,
    onEnablePinPickMode: () -> Unit,
    onStartRoutePreview: ((NavWaypoint) -> Unit)? = null,
    onOpenCoordinateDialog: () -> Unit,
    showCoordinateDialog: Boolean,
    onDismissCoordinateDialog: () -> Unit,
    pinnedPoint: Pair<Double, Double>?,
    onPinConfirmedFromCoords: (Double, Double) -> Unit,
    showAddLandmarkForPin: Pair<Double, Double>?,
    onDismissAddLandmarkForPin: () -> Unit
) {
    if (showLocationDisclosure) {
        AlertDialog(
            onDismissRequest = onDismissLocationDisclosure,
            title = { Text("لماذا نطلب موقعك؟", fontWeight = FontWeight.Bold) },
            text = { Text(PermissionManager.getRationaleForPermission(PermissionManager.PERMISSION_FINE_LOCATION)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDismissLocationDisclosure()
                        locationPermissionLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        )
                    }
                ) { Text("متابعة", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = onDismissLocationDisclosure) { Text("ليس الآن") }
            }
        )
    }

    if (showGnss) {
        GnssPanelDialog(
            accuracyM = accuracyM.takeIf { it < Float.MAX_VALUE },
            onOpenLandmarkAddress = onOpenLandmarkAddress,
            onDismiss = onDismissGnss
        )
    }

    if (showGroupTracking) {
        GroupTrackingDialog(
            onMembersUpdated = onGroupMembersUpdated,
            onFocusMember = { member ->
                val lat = member.lastLat
                val lng = member.lastLng
                if (lat != null && lng != null) {
                    onFocusGroupMember(
                        RealValhallaNavigator.SearchAddressResult(
                            displayName = "موقع ${member.label} في المجموعة",
                            shortName = "👥 ${member.label}",
                            latitude = lat,
                            longitude = lng,
                            type = "group",
                            icon = "👥"
                        )
                    )
                    onDismissGroupTracking()
                }
            },
            onDismiss = onDismissGroupTracking
        )
    }

    // 📥 Download Dialog for Offline Maps
    if (showDownloadDialog) {
        MapOfflineDownloadDialog(
            context = context,
            coroutineScope = coroutineScope,
            snackbarHostState = snackbarHostState,
            onTilesDownloaded = onTilesDownloaded,
            onDismiss = onDismissDownloadDialog
        )
    }

    // 🚨 10. SOS / الفزعة Confirmation Dialog
    if (showSosDialog) {
        MapSosEmergencyDialog(
            context = context,
            coroutineScope = coroutineScope,
            snackbarHostState = snackbarHostState,
            viewModel = viewModel,
            providers = providers,
            hasRealLocation = hasRealLocation,
            safeUserLat = safeUserLat,
            safeUserLng = safeUserLng,
            accuracyM = accuracyM,
            onDismiss = onDismissSosDialog
        )
    }

    if (showDiagnostics) {
        MapDiagnosticsDialog(
            hasRealLocation = hasRealLocation,
            accuracyM = accuracyM.takeIf { it < Float.MAX_VALUE },
            onTilesUpdated = onDiagnosticsTilesUpdated,
            onDismiss = onDismissDiagnostics
        )
    }

    // Provider Booking Dialog
    state.bookingProviderTarget?.let { provider ->
        BookingDialog(
            provider = provider,
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { state.bookingProviderTarget = null }
        )
    }

    if (showSavedAddresses) {
        SavedLandmarkAddressesDialog(
            addresses = savedAddresses,
            onNavigate = { a ->
                onDismissSavedAddresses()
                if (!hasRealLocation) {
                    viewModel.startLocationUpdates()
                    coroutineScope.launch { snackbarHostState.showSnackbar("فعّل GPS وانتظر تحديد موقعك") }
                } else {
                    state.startNavigationViaLandmark(a)
                }
            },
            onDelete = { a ->
                coroutineScope.launch {
                    withContext(Dispatchers.IO) { addressStore.delete(a.id) }
                    onSavedAddressesUpdated(withContext(Dispatchers.IO) { addressStore.getAll() })
                }
            },
            onAddNew = {
                onDismissSavedAddresses()
                onOpenLandmarkAddress()
            },
            onDismiss = onDismissSavedAddresses
        )
    }

    if (showDestinationPicker) {
        MapDestinationPickerDialog(
            context = context,
            state = state,
            providers = providers,
            stores = stores,
            savedAddresses = savedAddresses,
            hasRealLocation = hasRealLocation,
            safeUserLat = safeUserLat,
            safeUserLng = safeUserLng,
            onEnablePinPickMode = onEnablePinPickMode,
            onOpenCoordinateDialog = onOpenCoordinateDialog,
            onDismiss = onDismissDestinationPicker,
            onStartRoutePreview = onStartRoutePreview
        )
    }

    if (showCoordinateDialog) {
        ManualCoordinateDialog(
            initialLat = pinnedPoint?.first ?: safeUserLat,
            initialLng = pinnedPoint?.second ?: safeUserLng,
            gpsLat = safeUserLat,
            gpsLng = safeUserLng,
            hasGps = hasRealLocation,
            confirmLabel = "📌 عرض على الخريطة",
            onDismiss = onDismissCoordinateDialog,
            onConfirm = { lat, lng, _ ->
                onPinConfirmedFromCoords(lat, lng)
                onDismissCoordinateDialog()
            },
            onNavigate = { lat, lng, _ ->
                val wp = NavWaypoint(
                    name = "إحداثيات (${OfflineYemenGazetteer.formatCoordinates(lat, lng)})",
                    latitude = lat,
                    longitude = lng
                )
                onDismissCoordinateDialog()
                if (!hasRealLocation) {
                    coroutineScope.launch { snackbarHostState.showSnackbar("حدد موقع انطلاقك أولاً عبر GPS أو «📍 كموقعي»") }
                } else if (onStartRoutePreview != null) {
                    onStartRoutePreview(wp)
                } else {
                    state.startNavigation(wp)
                }
            },
            onSetAsMyLocation = { lat, lng ->
                viewModel.setManualUserLocation(lat, lng)
                onDismissCoordinateDialog()
                coroutineScope.launch { snackbarHostState.showSnackbar("✓ تم اعتماد الإحداثيات كموقع انطلاقك اليدوي") }
            }
        )
    }

    showAddLandmarkForPin?.let { (lat, lng) ->
        AddCustomLandmarkDialog(
            latitude = lat,
            longitude = lng,
            onDismiss = onDismissAddLandmarkForPin,
            onAdded = { saved ->
                onDismissAddLandmarkForPin()
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("✓ تم حفظ المعلم «${saved.name}» وسيظهر في البحث أوفلاين")
                }
            }
        )
    }
}
