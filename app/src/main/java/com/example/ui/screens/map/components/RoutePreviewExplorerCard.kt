package com.example.ui.screens.map.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.map.state.NavPhase
import com.example.ui.screens.map.utils.MapDistanceCalculator
import com.example.ui.screens.map.utils.OfflineTileInterceptor
import com.example.ui.screens.map.utils.RouteShareHelper
import com.example.ui.theme.MapUi
import com.example.utils.NavTravelMode
import com.example.utils.OfflineSavedRouteStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

data class RouteLandmarkItem(
    val name: String,
    val icon: String,
    val lat: Double,
    val lng: Double,
    val distanceMetersFromStart: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutePreviewExplorerCard(
    phase: NavPhase.Preview,
    onSelectTravelMode: (NavTravelMode) -> Unit,
    onSelectAlternative: (Int) -> Unit,
    onScrubPreviewCursor: (Pair<Double, Double>?) -> Unit,
    onFocusLandmark: (Double, Double, String) -> Unit,
    onStartTrip: (Boolean) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val route = phase.activeRoute
    val coords = route.coordinates
    val totalMeters = route.totalDistanceMeters
    val distText = MapDistanceCalculator.formatDistance(totalMeters)
    val mins = (route.totalDurationSeconds / 60.0).toInt().coerceAtLeast(1)
    val etaText = if (mins >= 60) "${mins / 60} س ${mins % 60} د" else "$mins دقيقة"
    val destName = phase.waypoints.lastOrNull()?.name ?: "الوجهة المحددة"

    var isPlayingSimulation by remember { mutableStateOf(false) }
    var isCompactMode by remember { mutableStateOf(false) }
    var simSpeedMultiplier by remember { mutableFloatStateOf(1f) }
    var scrubProgress by remember { mutableFloatStateOf(0f) }
    var saveStatusMessage by remember { mutableStateOf<String?>(null) }
    var showShareSheet by remember { mutableStateOf(false) }

    val landmarks = remember(route) {
        val list = mutableListOf<RouteLandmarkItem>()
        var accumulatedDist = 0.0
        route.legs.flatMap { it.steps }.forEach { step ->
            accumulatedDist += step.distanceMeters
            val text = "${step.streetName} ${step.instruction}"
            val icon = when {
                text.contains("جولة") || text.contains("دوار") -> "🔄"
                text.contains("جامعة") || text.contains("كلية") -> "🎓"
                text.contains("مدرسة") || text.contains("ثانوية") -> "🏫"
                text.contains("مسجد") || text.contains("جامع") -> "🕌"
                text.contains("مستشفى") || text.contains("مركز صحي") -> "🏥"
                text.contains("شارع") || text.contains("طريق") -> "🛣️"
                else -> null
            }
            if (icon != null && step.streetName.isNotBlank() && list.none { it.name == step.streetName }) {
                val ptIdx = step.polylineIndex.coerceIn(0, coords.lastIndex)
                val pt = coords.getOrNull(ptIdx) ?: coords.firstOrNull()
                if (pt != null) {
                    list.add(RouteLandmarkItem(step.streetName, icon, pt.first, pt.second, accumulatedDist))
                }
            }
        }
        list.take(8)
    }

    // محاكاة بطيئة ومريحة لخط السير مع تتبع الكاميرا للمؤشر
    LaunchedEffect(isPlayingSimulation, simSpeedMultiplier, route) {
        if (isPlayingSimulation && coords.size >= 2) {
            if (scrubProgress >= 0.99f) scrubProgress = 0f
            while (isPlayingSimulation) {
                val step = 0.0055f * simSpeedMultiplier
                scrubProgress = (scrubProgress + step).coerceAtMost(1f)
                val idx = ((coords.size - 1) * scrubProgress).toInt().coerceIn(0, coords.lastIndex)
                onScrubPreviewCursor(coords[idx])
                if (scrubProgress >= 1f) {
                    isPlayingSimulation = false
                    break
                }
                delay(260L)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onScrubPreviewCursor(null)
        }
    }

    val currDistMeters = (totalMeters * scrubProgress).toInt()
    val currDistText = if (currDistMeters >= 1000) {
        String.format(Locale.US, "%.1f كم", currDistMeters / 1000.0)
    } else {
        "$currDistMeters م"
    }
    val speedLabel = when {
        simSpeedMultiplier < 0.8f -> "0.5x"
        simSpeedMultiplier > 1.5f -> "2x"
        else -> "1x"
    }
    val cycleSpeed: () -> Unit = {
        simSpeedMultiplier = when {
            simSpeedMultiplier < 0.8f -> 1f
            simSpeedMultiplier < 1.5f -> 2f
            else -> 0.5f
        }
    }
    val toggleSimulation: () -> Unit = {
        if (isPlayingSimulation) {
            isPlayingSimulation = false
        } else {
            if (scrubProgress >= 0.99f) scrubProgress = 0f
            isCompactMode = true
            isPlayingSimulation = true
        }
    }

    if (isCompactMode) {
        RoutePreviewCompactCard(
            destName = destName,
            distText = distText,
            etaText = etaText,
            currDistText = currDistText,
            isPlayingSimulation = isPlayingSimulation,
            speedLabel = speedLabel,
            scrubProgress = scrubProgress,
            coords = coords,
            onToggleSimulation = toggleSimulation,
            onCycleSpeed = cycleSpeed,
            onExpand = { isCompactMode = false },
            onCancel = onCancel,
            onScrubChange = { frac ->
                isPlayingSimulation = false
                scrubProgress = frac
                if (coords.isNotEmpty()) {
                    val idx = ((coords.size - 1) * frac).toInt().coerceIn(0, coords.lastIndex)
                    onScrubPreviewCursor(coords[idx])
                }
            },
            onStartTrip = onStartTrip,
            modifier = modifier
        )
    } else {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MapUi.SurfaceSolid,
            border = BorderStroke(1.2.dp, Color(0xFF2563EB).copy(alpha = 0.7f)),
            shadowElevation = 18.dp,
            modifier = modifier
                .fillMaxWidth()
                .testTag("route_preview_card")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "معاينة • $destName",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$distText • $etaText",
                            color = Color(0xFF38BDF8),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { isCompactMode = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("preview_collapse_btn")
                    ) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "تصغير المعاينة", tint = Color(0xFF38BDF8))
                    }
                    IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق المعاينة", tint = Color(0xFF94A3B8))
                    }
                }

                // 1) وسيلة التنقل (سيارة • دراجة نارية • مشي)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val modes = listOf(NavTravelMode.CAR, NavTravelMode.MOTORCYCLE, NavTravelMode.WALKING)
                    modes.forEach { mode ->
                        val isSelected = phase.travelMode == mode
                        Surface(
                            onClick = { onSelectTravelMode(mode) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) Color(0xFF2563EB) else Color(0xFF1E293B),
                            border = BorderStroke(1.dp, if (isSelected) Color(0xFF60A5FA) else Color(0xFF334155)),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .testTag("travel_mode_${mode.name}")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(mode.emoji, fontSize = 13.sp)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    mode.labelAr,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else Color(0xFFCBD5E1),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // 2) البدائل (الأسرع • الأقصر • الأسهل)
                if (phase.alternatives.size > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        phase.alternatives.forEachIndexed { idx, alt ->
                            val selected = idx == phase.selectedAltIndex
                            val altDist = MapDistanceCalculator.formatDistance(alt.route.totalDistanceMeters)
                            val altMins = (alt.route.totalDurationSeconds / 60.0).toInt().coerceAtLeast(1)
                            val chipLabel = when (alt.routeType) {
                                "FASTEST" -> "⚡ الأسرع"
                                "SHORTEST" -> "📏 الأقصر"
                                "EASIEST" -> "🛣️ الأسهل"
                                else -> alt.label
                            }
                            Surface(
                                onClick = { onSelectAlternative(idx) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) Color(0xFF1E3A8A) else Color(0xFF0F172A),
                                border = BorderStroke(1.dp, if (selected) Color(0xFF60A5FA) else Color(0xFF334155)),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                    Text(
                                        "$chipLabel ($altDist · ${altMins}د)",
                                        fontSize = 11.sp,
                                        color = if (selected) Color(0xFF7DD3FC) else Color(0xFF94A3B8),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // 3) تتبع وتجربة خط السير (يُصغّر البطاقة تلقائياً عند التشغيل لتظهر الخريطة والمسار بوضوح)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0F172A),
                    border = BorderStroke(1.dp, Color(0xFF1E293B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                IconButton(
                                    onClick = toggleSimulation,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("preview_sim_play_btn")
                                ) {
                                    Icon(
                                        imageVector = if (isPlayingSimulation) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "تشغيل المحاكاة",
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Text(
                                    "تتبع وتجربة المسار",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    onClick = cycleSpeed,
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFF1E293B),
                                    border = BorderStroke(0.8.dp, Color(0xFF38BDF8)),
                                    modifier = Modifier.testTag("preview_sim_speed_btn")
                                ) {
                                    Text(
                                        speedLabel,
                                        fontSize = 10.sp,
                                        color = Color(0xFF38BDF8),
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    "$currDistText / $distText",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF94A3B8),
                                    maxLines = 1
                                )
                            }
                        }
                        Slider(
                            value = scrubProgress,
                            onValueChange = { frac ->
                                isPlayingSimulation = false
                                scrubProgress = frac
                                if (coords.isNotEmpty()) {
                                    val idx = ((coords.size - 1) * frac).toInt().coerceIn(0, coords.lastIndex)
                                    onScrubPreviewCursor(coords[idx])
                                }
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFF38BDF8),
                                activeTrackColor = Color(0xFF2563EB),
                                inactiveTrackColor = Color(0xFF334155)
                            ),
                            modifier = Modifier.height(22.dp)
                        )
                    }
                }

                saveStatusMessage?.let { msg ->
                    Text(
                        text = msg,
                        fontSize = 11.sp,
                        color = Color(0xFF34D399),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 4) شريط أدوات مدمج (معالم منسدلة + حفظ أوفلاين + مشاركة)
                RoutePreviewToolbarRow(
                    landmarks = landmarks,
                    destName = destName,
                    route = route,
                    onFocusLandmark = onFocusLandmark,
                    onScrubPreviewCursor = onScrubPreviewCursor,
                    onSaveStatusMessage = { saveStatusMessage = it },
                    onOpenShareSheet = { showShareSheet = true }
                )

                // 5) أزرار بدء الملاحة
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { onStartTrip(false) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF0F2537),
                            contentColor = Color(0xFF38BDF8)
                        ),
                        border = BorderStroke(1.2.dp, Color(0xFF0EA5E9)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("route_preview_start_2d_btn")
                    ) {
                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("ابدأ عادي (2D)", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1)
                    }

                    Button(
                        onClick = { onStartTrip(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("route_preview_start_btn")
                    ) {
                        Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("ابدأ 3D", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
        }
    }

    if (showShareSheet) {
        RouteShareSheetDialog(
            phase = phase,
            destName = destName,
            onDismiss = { showShareSheet = false }
        )
    }
}
