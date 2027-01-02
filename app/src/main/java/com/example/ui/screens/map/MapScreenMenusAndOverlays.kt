package com.example.ui.screens.map

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationDisabled
import androidx.compose.material.icons.filled.LocationSearching
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.MainViewModel
import com.example.ui.screens.map.components.MapLandmarkFilter
import com.example.ui.screens.map.components.MapLandmarkFilterSheet
import com.example.ui.screens.map.components.RoadReportDialog
import com.example.ui.theme.MapUi
import com.example.utils.GroupMember
import com.example.utils.LandmarkAddress
import com.example.utils.LandmarkAddressStore
import com.example.utils.LocationStatus
import com.example.utils.RealValhallaNavigator
import com.example.utils.RoadReportEntity
import com.example.utils.ValhallaTileDownloader
import com.example.utils.VisualThemePalette
import com.example.utils.VoiceSearchHelper
import com.example.utils.VoiceState
import com.example.utils.VoiceStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun MapFeatureDisabledScreen(onBackClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = scheme.surface,
            border = BorderStroke(1.dp, scheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("🗺️", fontSize = 42.sp)
                Text("خدمة الخرائط متوقفة مؤقتاً", color = scheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "أوقفت الإدارة ميزة الخرائط والملاحة مؤقتاً للصيانة أو التحديث.",
                    color = scheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onBackClick,
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary)
                ) {
                    Text("رجوع", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
internal fun BoxScope.MapToolsDropdownMenu(
    showToolsMenu: Boolean,
    onDismiss: () -> Unit,
    state: MapScreenState,
    onShowSos: () -> Unit,
    onShowServicesSheet: () -> Unit,
    onShowRoadReport: () -> Unit,
    onShowCoordinateDialog: () -> Unit,
    onShowGnss: () -> Unit,
    onShowGroupTracking: () -> Unit
) {
    if (!showToolsMenu) return
    Box(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 72.dp, bottom = 140.dp)
    ) {
        DropdownMenu(
            expanded = showToolsMenu,
            onDismissRequest = onDismiss,
            containerColor = MapUi.SurfaceSolid,
            modifier = Modifier.border(1.dp, MapUi.Border, RoundedCornerShape(MapUi.RadiusS))
        ) {
            DropdownMenuItem(
                text = { Text("فزعة طوارئ", color = MapUi.Danger, fontWeight = FontWeight.Bold) },
                leadingIcon = { Icon(Icons.Default.Emergency, null, tint = MapUi.Danger) },
                onClick = { onDismiss(); onShowSos() }
            )
            DropdownMenuItem(
                text = { Text("خدمات الطريق", color = MapUi.Ok) },
                leadingIcon = { Icon(Icons.Default.LocalShipping, null, tint = MapUi.Ok) },
                onClick = { onDismiss(); onShowServicesSheet() }
            )
            DropdownMenuItem(
                text = { Text("بلاغات الطرق", color = MapUi.Warn) },
                leadingIcon = { Icon(Icons.Default.Warning, null, tint = MapUi.Warn) },
                onClick = { onDismiss(); onShowRoadReport() }
            )
            HorizontalDivider(color = MapUi.Border)
            DropdownMenuItem(
                text = { Text(if (state.nightMode) "وضع النهار" else "الوضع الليلي", color = MapUi.TextPrimary) },
                leadingIcon = { Icon(if (state.nightMode) Icons.Default.LightMode else Icons.Default.Bedtime, null, tint = MapUi.RoyalTop) },
                onClick = { onDismiss(); state.nightMode = !state.nightMode }
            )
            DropdownMenuItem(
                text = { Text("إدخال إحداثيات", color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.EditLocationAlt, null, tint = MapUi.RoyalTop) },
                onClick = { onDismiss(); onShowCoordinateDialog() }
            )
            DropdownMenuItem(
                text = { Text("تشخيص GPS", color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.SatelliteAlt, null, tint = MapUi.Accent) },
                onClick = { onDismiss(); onShowGnss() }
            )
            DropdownMenuItem(
                text = { Text("تتبع المجموعة", color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.Group, null, tint = MapUi.Ok) },
                onClick = { onDismiss(); onShowGroupTracking() }
            )
            HorizontalDivider(color = MapUi.Border)
            DropdownMenuItem(
                text = { Text("كاميرا الواقع المعزز (AR)", color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.CameraAlt, null, tint = Color(0xFF38BDF8)) },
                onClick = {
                    onDismiss()
                    state.isRadarMode = false
                    state.isHeatmapActive = false
                    state.currentMapMode = MapMode.AR_VPS
                }
            )
            DropdownMenuItem(
                text = { Text(if (state.isRadarMode) "إغلاق الرادار المباشر" else "رادار الخدمات المباشر", color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.TrackChanges, null, tint = Color(0xFF00E5FF)) },
                onClick = {
                    onDismiss()
                    val nextRadar = !state.isRadarMode
                    state.isRadarMode = nextRadar
                    if (!nextRadar) state.isHeatmapActive = false
                    else if (state.currentMapMode == MapMode.AR_VPS) state.currentMapMode = MapMode.SATELLITE
                }
            )
            DropdownMenuItem(
                text = { Text("خريطة الحرارة بالرادار", color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.Whatshot, null, tint = Color(0xFFF59E0B)) },
                onClick = {
                    onDismiss()
                    if (state.currentMapMode == MapMode.AR_VPS) state.currentMapMode = MapMode.SATELLITE
                    state.isRadarMode = true
                    state.isHeatmapActive = !state.isHeatmapActive
                }
            )
        }
    }
}

@Composable
internal fun BoxScope.MapLocationStatusBanner(
    context: Context,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    areTilesFailing: Boolean,
    locationStatus: LocationStatus,
    locationPermissionLauncher: ActivityResultLauncher<Array<String>>,
    onOpenDownloadDialog: () -> Unit,
    onOpenLandmarkAddress: () -> Unit
) {
    MapContextBanner(
        text = when {
            areTilesFailing -> "الخريطة تحتاج إنترنت أو حزمة عرض"
            locationStatus is LocationStatus.NoPermission -> "اسمح بإذن الموقع لعرض مكانك"
            locationStatus is LocationStatus.ProviderOff -> "الموقع متوقف — يرجى تفعيل GPS"
            locationStatus is LocationStatus.Searching -> "جارٍ البحث عن الأقمار الصناعية (GPS)…"
            locationStatus is LocationStatus.Weak -> "إشارة ضعيفة (±${locationStatus.accuracyM} م) — اضغط «عنواني بالمعلم»"
            else -> null
        },
        color = when {
            areTilesFailing -> MapUi.Warn
            locationStatus is LocationStatus.NoPermission || locationStatus is LocationStatus.ProviderOff -> MapUi.Danger
            locationStatus is LocationStatus.Searching -> MapUi.Warn
            locationStatus is LocationStatus.Weak -> MapUi.RoyalTop
            else -> MapUi.RoyalTop
        },
        icon = when {
            areTilesFailing -> Icons.Default.CloudOff
            locationStatus is LocationStatus.NoPermission || locationStatus is LocationStatus.ProviderOff -> Icons.Default.LocationDisabled
            locationStatus is LocationStatus.Searching -> Icons.Default.GpsNotFixed
            else -> Icons.Default.LocationSearching
        },
        onClick = {
            when {
                areTilesFailing -> onOpenDownloadDialog()
                locationStatus is LocationStatus.NoPermission -> locationPermissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
                locationStatus is LocationStatus.ProviderOff -> {
                    try {
                        val settingsIntent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(settingsIntent)
                    } catch (_: Exception) {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("تعذر فتح إعدادات الموقع — افتح إعدادات GPS يدوياً")
                        }
                    }
                }
                locationStatus is LocationStatus.Weak -> onOpenLandmarkAddress()
            }
        },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(top = 78.dp, start = 14.dp, end = 70.dp)
    )
}

@Composable
internal fun MapSecondaryOverlaysHost(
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
    onStartRoutePreview: ((com.example.utils.NavWaypoint) -> Unit)? = null,
    onOpenCoordinateDialog: () -> Unit,
    showCoordinateDialog: Boolean,
    onDismissCoordinateDialog: () -> Unit,
    pinnedPoint: Pair<Double, Double>?,
    onPinConfirmedFromCoords: (Double, Double) -> Unit,
    showAddLandmarkForPin: Pair<Double, Double>?,
    onDismissAddLandmarkForPin: () -> Unit,
    map3dMessage: String?,
    onClearMap3dMessage: () -> Unit,
    voiceState: VoiceState,
    voiceHelper: VoiceSearchHelper,
    onVoiceUseKeyboard: () -> Unit,
    showRoadReportDialog: Boolean,
    centerCoords: Pair<Double, Double>?,
    roadReports: List<RoadReportEntity>,
    onRoadReportsUpdated: (List<RoadReportEntity>) -> Unit,
    onDismissRoadReport: () -> Unit
) {
    if (state.showLandmarkFilterSheet) {
        MapLandmarkFilterSheet(
            showLabelsOnMap = state.showLabelsOnMap,
            onToggleLabelsOnMap = { enabled ->
                state.showLabelsOnMap = enabled
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        if (enabled) "👁️ تم إظهار أسماء الشوارع والمعالم"
                        else "🙈 تم إخفاء أسماء الشوارع والمعالم لتخفيف الازدحام"
                    )
                }
            },
            visibleFilters = state.visibleLandmarkFilters,
            onToggleFilter = { filter ->
                val current = state.visibleLandmarkFilters.toMutableSet()
                if (current.contains(filter)) current.remove(filter) else current.add(filter)
                state.visibleLandmarkFilters = current
            },
            onSelectAll = { state.visibleLandmarkFilters = MapLandmarkFilter.entries.toSet() },
            onClearAll = { state.visibleLandmarkFilters = emptySet() },
            onDismiss = { state.showLandmarkFilterSheet = false }
        )
    }

    MapScreenDialogsHost(
        context = context,
        coroutineScope = coroutineScope,
        snackbarHostState = snackbarHostState,
        viewModel = viewModel,
        state = state,
        themeColors = themeColors,
        providers = providers,
        stores = stores,
        hasRealLocation = hasRealLocation,
        safeUserLat = safeUserLat,
        safeUserLng = safeUserLng,
        accuracyM = accuracyM,
        showLocationDisclosure = showLocationDisclosure,
        onDismissLocationDisclosure = onDismissLocationDisclosure,
        locationPermissionLauncher = locationPermissionLauncher,
        showGnss = showGnss,
        onDismissGnss = onDismissGnss,
        onOpenLandmarkAddress = onOpenLandmarkAddress,
        showGroupTracking = showGroupTracking,
        onDismissGroupTracking = onDismissGroupTracking,
        onGroupMembersUpdated = onGroupMembersUpdated,
        onFocusGroupMember = onFocusGroupMember,
        showDownloadDialog = showDownloadDialog,
        onDismissDownloadDialog = onDismissDownloadDialog,
        onTilesDownloaded = onTilesDownloaded,
        showSosDialog = showSosDialog,
        onDismissSosDialog = onDismissSosDialog,
        showDiagnostics = showDiagnostics,
        onDismissDiagnostics = onDismissDiagnostics,
        onDiagnosticsTilesUpdated = onDiagnosticsTilesUpdated,
        showSavedAddresses = showSavedAddresses,
        savedAddresses = savedAddresses,
        onSavedAddressesUpdated = onSavedAddressesUpdated,
        addressStore = addressStore,
        onDismissSavedAddresses = onDismissSavedAddresses,
        showDestinationPicker = showDestinationPicker,
        onDismissDestinationPicker = onDismissDestinationPicker,
        onEnablePinPickMode = onEnablePinPickMode,
        onStartRoutePreview = onStartRoutePreview,
        onOpenCoordinateDialog = onOpenCoordinateDialog,
        showCoordinateDialog = showCoordinateDialog,
        onDismissCoordinateDialog = onDismissCoordinateDialog,
        pinnedPoint = pinnedPoint,
        onPinConfirmedFromCoords = onPinConfirmedFromCoords,
        showAddLandmarkForPin = showAddLandmarkForPin,
        onDismissAddLandmarkForPin = onDismissAddLandmarkForPin
    )

    LaunchedEffect(map3dMessage) {
        map3dMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClearMap3dMessage()
        }
    }

    if (voiceState.status != VoiceStatus.IDLE) {
        VoiceSearchDialog(
            state = voiceState,
            onCancel = { voiceHelper.cancel() },
            onRetry = { voiceHelper.start() },
            onUseKeyboard = onVoiceUseKeyboard,
            onOpenSettings = { VoiceSearchHelper.openVoiceSettings(context) }
        )
    }

    if (showRoadReportDialog) {
        val reportLat = pinnedPoint?.first ?: centerCoords?.first ?: safeUserLat
        val reportLng = pinnedPoint?.second ?: centerCoords?.second ?: safeUserLng
        RoadReportDialog(
            targetLat = reportLat,
            targetLng = reportLng,
            hasValidLocation = LandmarkAddress.isValid(reportLat, reportLng),
            reports = roadReports,
            onReportsUpdated = onRoadReportsUpdated,
            onFeedback = { msg -> coroutineScope.launch { snackbarHostState.showSnackbar(msg) } },
            onDismiss = onDismissRoadReport
        )
    }
}
