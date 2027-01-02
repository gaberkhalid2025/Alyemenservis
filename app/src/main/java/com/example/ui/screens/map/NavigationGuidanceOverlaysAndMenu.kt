package com.example.ui.screens.map

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.screens.map.utils.MapDistanceCalculator
import com.example.ui.theme.MapUi
import com.example.ui.tr
import com.example.ui.trText
import com.example.utils.ManeuverType
import com.example.utils.NavRouteAlternative
import com.example.utils.NavRouteResult
import com.example.utils.NavStep
import com.example.utils.NavWaypoint
import com.example.utils.PointInfo
import com.example.utils.TripRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun BoxScope.NavigationTopGuidanceColumn(
    simpleMode: Boolean,
    activeManeuver: ManeuverType,
    distToManeuver: Double,
    instructionText: String,
    activeStatus: String?,
    thenText: String?,
    currentSpeedKmh: Int,
    isTopCardCollapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onExpandSteps: () -> Unit,
    isSimulating: Boolean,
    isSimPaused: Boolean,
    simSpeedMultiplier: Int,
    progress: Float,
    onToggleSimPause: () -> Unit,
    onCycleSimSpeed: () -> Unit,
    onStopSim: () -> Unit,
    isApproximate: Boolean = false,
    isDemoRoutingServer: Boolean = false,
    onRetryRoute: (() -> Unit)? = null,
    onOpenOfflineMaps: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (simpleMode) {
            SimpleNavTopCard(
                maneuver = activeManeuver,
                distanceMeters = distToManeuver,
                instruction = instructionText,
                statusText = activeStatus,
                onExpandSteps = onExpandSteps,
                isCollapsed = isTopCardCollapsed,
                onToggleCollapse = onToggleCollapse
            )
        } else {
            NavTopCard(
                maneuver = activeManeuver,
                distanceMeters = distToManeuver,
                instruction = instructionText,
                thenText = thenText,
                statusText = activeStatus,
                speedKmh = currentSpeedKmh,
                onExpand = onExpandSteps,
                isCollapsed = isTopCardCollapsed,
                onToggleCollapse = onToggleCollapse
            )
        }
        if (isApproximate && onRetryRoute != null) {
            androidx.compose.material3.Surface(
                color = androidx.compose.ui.graphics.Color(0xE67F1D1D),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.border(1.dp, androidx.compose.ui.graphics.Color(0xFFFCA5A5), RoundedCornerShape(12.dp))
            ) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "تعذر حساب المسار على الطرق — يُعرض خط مستقيم تقريبي",
                        color = androidx.compose.ui.graphics.Color.White,
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                    )
                    androidx.compose.foundation.layout.Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        androidx.compose.material3.TextButton(onClick = onRetryRoute) {
                            Text("إعادة المحاولة", color = androidx.compose.ui.graphics.Color(0xFFFDE68A))
                        }
                        if (onOpenOfflineMaps != null) {
                            androidx.compose.material3.TextButton(onClick = onOpenOfflineMaps) {
                                Text("تنزيل خرائط أوفلاين", color = androidx.compose.ui.graphics.Color(0xFFBAE6FD))
                            }
                        }
                    }
                }
            }
        } else if (isDemoRoutingServer) {
            androidx.compose.material3.Surface(
                color = androidx.compose.ui.graphics.Color(0xD91E293B),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "تنبيه: خادم التوجيه عبر الإنترنت تجريبي وقد يتأخر أحياناً؛ يُنصح بتنزيل خرائط أوفلاين.",
                    color = androidx.compose.ui.graphics.Color(0xFFFDE68A),
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
        if (isSimulating) {
            NavigationSimulationBanner(
                isPaused = isSimPaused,
                speedMultiplier = simSpeedMultiplier,
                progressPercent = (progress * 100f).toInt().coerceIn(0, 100),
                onTogglePause = onToggleSimPause,
                onCycleSpeed = onCycleSimSpeed,
                onStop = onStopSim
            )
        }
    }
}

@Composable
internal fun BoxScope.NavigationBottomActionColumn(
    tapPointInfo: PointInfo?,
    onDismissTapPoint: () -> Unit,
    hasRoute: Boolean,
    routeAlternatives: List<NavRouteAlternative>,
    selectedAltIndex: Int,
    onSelectAlternative: (Int) -> Unit,
    onOverviewClick: () -> Unit,
    isSimulating: Boolean,
    onToggleSimulation: () -> Unit,
    isSavingOffline: Boolean,
    onSaveOffline: () -> Unit,
    simpleMode: Boolean,
    remainingSeconds: Double,
    remainingMeters: Double,
    currentSpeedKmh: Int,
    voiceEnabled: Boolean,
    onToggleVoice: () -> Unit,
    etaClock: String,
    destinationName: String,
    progress: Float,
    isApproximate: Boolean,
    isBottomCardCollapsed: Boolean,
    onToggleBottomCollapse: () -> Unit,
    onEnd: () -> Unit,
    onMore: () -> Unit
) {
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tapPointInfo?.let { info ->
            NavigationTapPointCard(
                info = info,
                onDismiss = onDismissTapPoint
            )
        }
        NavigationPreTripBar(
            hasRoute = hasRoute,
            alternatives = routeAlternatives,
            selectedAltIndex = selectedAltIndex,
            onSelectAlternative = onSelectAlternative,
            onOverviewClick = onOverviewClick,
            isSimulating = isSimulating,
            onToggleSimulation = onToggleSimulation,
            isSavingOffline = isSavingOffline,
            onSaveOffline = onSaveOffline
        )

        if (simpleMode) {
            SimpleNavBottomBar(
                durationSeconds = remainingSeconds,
                remainingMeters = remainingMeters,
                speedKmh = currentSpeedKmh,
                voiceEnabled = voiceEnabled,
                onToggleVoice = onToggleVoice,
                onEnd = onEnd,
                onMore = onMore,
                isCollapsed = isBottomCardCollapsed,
                onToggleCollapse = onToggleBottomCollapse
            )
        } else {
            NavBottomPanel(
                arrivalClock = etaClock,
                durationText = MapDistanceCalculator.formatDuration(remainingSeconds),
                distanceText = MapDistanceCalculator.formatDistance(remainingMeters),
                destinationName = destinationName,
                progress = progress,
                isApproximate = isApproximate,
                onEnd = onEnd,
                onMore = onMore,
                isCollapsed = isBottomCardCollapsed,
                onToggleCollapse = onToggleBottomCollapse
            )
        }
    }
}

@Composable
internal fun BoxScope.NavigationOverflowMenu(
    showNavMenu: Boolean,
    onDismiss: () -> Unit,
    simpleMode: Boolean,
    onToggleSimpleMode: () -> Unit,
    navPrefs: SharedPreferences,
    voiceEnabled: Boolean,
    onToggleVoice: () -> Unit,
    onShowHud: () -> Unit,
    isRecordingTrip: Boolean,
    recordedPointCount: Int,
    onSetRecordingTrip: (Boolean, Int) -> Unit,
    tripRecorder: TripRecorder,
    hasRealLocation: Boolean,
    userLat: Double,
    userLng: Double,
    context: Context,
    scope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    isEn: Boolean,
    target: NavWaypoint?,
    result: NavRouteResult?,
    waypoints: List<NavWaypoint>,
    steps: List<NavStep>,
    totalMeters: Double,
    onOverviewFullRoute: () -> Unit,
    onSaveOffline: () -> Unit,
    onOpenAddStop: () -> Unit,
    onOpenLayers: () -> Unit
) {
    if (!showNavMenu) return
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 120.dp)
    ) {
        DropdownMenu(
            expanded = showNavMenu,
            onDismissRequest = onDismiss,
            containerColor = MapUi.SurfaceSolid,
            modifier = Modifier.border(1.dp, MapUi.Border, RoundedCornerShape(MapUi.RadiusS))
        ) {
            DropdownMenuItem(
                text = { Text(if (simpleMode) tr("الوضع المتقدم", "Advanced Mode") else tr("الوضع المبسّط", "Simple Mode"), color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.DirectionsCar, null, tint = MapUi.Accent) },
                onClick = {
                    onDismiss()
                    onToggleSimpleMode()
                    navPrefs.edit().putBoolean("simple_mode", !simpleMode).apply()
                }
            )
            DropdownMenuItem(
                text = { Text(if (voiceEnabled) tr("كتم الصوت", "Mute Voice") else tr("تشغيل الصوت", "Unmute Voice"), color = MapUi.TextPrimary) },
                leadingIcon = { Icon(if (voiceEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff, null, tint = MapUi.RoyalTop) },
                onClick = { onDismiss(); onToggleVoice() }
            )
            DropdownMenuItem(
                text = { Text(tr("وضع HUD للزجاج", "HUD Mirror Mode"), color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.Speed, null, tint = MapUi.Ok) },
                onClick = { onDismiss(); onShowHud() }
            )
            DropdownMenuItem(
                text = { Text(if (isRecordingTrip) tr("إيقاف وتصدير الرحلة ($recordedPointCount)", "Stop & Export Trip ($recordedPointCount)") else tr("تسجيل الرحلة (GPX)", "Record Trip (GPX)"), color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.FiberManualRecord, null, tint = MapUi.Danger) },
                onClick = {
                    onDismiss()
                    if (isRecordingTrip) {
                        val snap = tripRecorder.snapshot()
                        onSetRecordingTrip(false, recordedPointCount)
                        if (snap.size >= 2 || (result?.coordinates?.size ?: 0) >= 2) {
                            shareNavigationGpx(
                                context = context,
                                scope = scope,
                                snackbarHostState = snackbarHostState,
                                title = target?.name?.ifBlank { trText("رحلة", "Trip", isEn) } ?: trText("رحلة", "Trip", isEn),
                                recordedPoints = snap,
                                routeCoordinates = result?.coordinates.orEmpty()
                            )
                        } else {
                            scope.launch {
                                snackbarHostState.showSnackbar(trText("تم إيقاف التسجيل — لا توجد نقاط كافية لتصدير GPX", "Recording stopped — not enough points for GPX export", isEn))
                            }
                        }
                    } else {
                        tripRecorder.clear()
                        if (hasRealLocation) {
                            tripRecorder.record(userLat, userLng)
                        }
                        onSetRecordingTrip(true, tripRecorder.size)
                        scope.launch {
                            snackbarHostState.showSnackbar(trText("⏺️ بدأ تسجيل مسار الرحلة (GPX)", "⏺️ Trip recording started (GPX)", isEn))
                        }
                    }
                }
            )
            DropdownMenuItem(
                text = { Text(tr("تصدير تقرير PDF", "Export PDF Report"), color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.PictureAsPdf, null, tint = MapUi.Warn) },
                onClick = {
                    onDismiss()
                    shareNavigationPdf(
                        context = context,
                        scope = scope,
                        snackbarHostState = snackbarHostState,
                        targetName = target?.name ?: trText("الوجهة", "Destination", isEn),
                        coords = result?.coordinates.orEmpty(),
                        waypoints = waypoints,
                        steps = steps,
                        totalDistanceMeters = totalMeters,
                        totalDurationSeconds = result?.totalDurationSeconds ?: 0.0
                    )
                }
            )
            DropdownMenuItem(
                text = { Text(tr("عرض المسار كاملاً", "Show Full Route"), color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.ZoomOutMap, null, tint = MapUi.Accent) },
                onClick = { onDismiss(); onOverviewFullRoute() }
            )
            DropdownMenuItem(
                text = { Text(tr("حفظ المسار للعمل أوفلاين", "Save Route Offline"), color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.CloudDownload, null, tint = MapUi.Ok) },
                onClick = { onDismiss(); onSaveOffline() }
            )
            DropdownMenuItem(
                text = { Text(tr("إضافة محطة وسيطة", "Add Waypoint Stop"), color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.AddLocationAlt, null, tint = MapUi.Accent) },
                onClick = { onDismiss(); onOpenAddStop() }
            )
            DropdownMenuItem(
                text = { Text(tr("طبقات الخريطة", "Map Layers"), color = MapUi.TextPrimary) },
                leadingIcon = { Icon(Icons.Default.Layers, null, tint = MapUi.Ok) },
                onClick = { onDismiss(); onOpenLayers() }
            )
        }
    }
}
