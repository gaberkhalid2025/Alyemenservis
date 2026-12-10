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
    var isSavingOffline by remember { mutableStateOf(false) }
    var saveStatusMessage by remember { mutableStateOf<String?>(null) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showLandmarksMenu by remember { mutableStateOf(false) }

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
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MapUi.SurfaceSolid,
            border = BorderStroke(1.2.dp, Color(0xFF0EA5E9).copy(alpha = 0.75f)),
            shadowElevation = 14.dp,
            modifier = modifier
                .fillMaxWidth()
                .testTag("route_preview_card")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = toggleSimulation,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("preview_sim_play_btn")
                    ) {
                        Icon(
                            imageVector = if (isPlayingSimulation) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlayingSimulation) "إيقاف المعاينة" else "تشغيل المعاينة",
                            tint = Color(0xFF38BDF8)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPlayingSimulation) "تتبع المسار • $currDistText / $distText" else "$distText • $etaText",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = destName,
                            color = Color(0xFF94A3B8),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = cycleSpeed,
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .testTag("preview_sim_speed_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)) {
                            Text(speedLabel, color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    IconButton(
                        onClick = { isCompactMode = false },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("preview_collapse_btn")
                    ) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "توسيع الخيارات", tint = Color(0xFFCBD5E1))
                    }
                    IconButton(onClick = onCancel, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق المعاينة", tint = Color(0xFF94A3B8))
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

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { onStartTrip(false) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF0F2537),
                            contentColor = Color(0xFF38BDF8)
                        ),
                        border = BorderStroke(1.dp, Color(0xFF0EA5E9)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("route_preview_start_2d_btn")
                    ) {
                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ابدأ عادي", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                    }
                    Button(
                        onClick = { onStartTrip(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("route_preview_start_btn")
                    ) {
                        Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ابدأ 3D", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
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
                            .size(40.dp)
                            .testTag("preview_collapse_btn")
                    ) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "تصغير المعاينة", tint = Color(0xFF38BDF8))
                    }
                    IconButton(onClick = onCancel, modifier = Modifier.size(40.dp)) {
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
                                        .size(34.dp)
                                        .testTag("preview_sim_play_btn")
                                ) {
                                    Icon(
                                        imageVector = if (isPlayingSimulation) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "تشغيل المحاكاة",
                                        tint = Color(0xFF38BDF8)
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (landmarks.isNotEmpty()) {
                        Box {
                            OutlinedButton(
                                onClick = { showLandmarksMenu = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE2E8F0)),
                                border = BorderStroke(1.dp, Color(0xFF334155)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("preview_landmarks_dropdown_btn")
                            ) {
                                Icon(Icons.Default.Place, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("معالم (${landmarks.size})", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                            DropdownMenu(
                                expanded = showLandmarksMenu,
                                onDismissRequest = { showLandmarksMenu = false },
                                containerColor = MapUi.SurfaceSolid,
                                modifier = Modifier.border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                            ) {
                                landmarks.forEach { lm ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "${lm.icon} ${lm.name}",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        onClick = {
                                            showLandmarksMenu = false
                                            onFocusLandmark(lm.lat, lm.lng, lm.name)
                                            onScrubPreviewCursor(lm.lat to lm.lng)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (!isSavingOffline) {
                                isSavingOffline = true
                                scope.launch {
                                    val saved = OfflineSavedRouteStore.save(
                                        context = context,
                                        title = destName,
                                        routeResult = route,
                                        hasOfflineTiles = true
                                    )
                                    val tileCount = runCatching {
                                        OfflineTileInterceptor.prefetchCorridorTiles(
                                            context = context,
                                            coords = route.coordinates,
                                            baseMode = "SATELLITE"
                                        )
                                    }.getOrDefault(0)
                                    isSavingOffline = false
                                    saveStatusMessage = if (saved != null) {
                                        "✓ تم حفظ المسار أوفلاين ($tileCount بلاطة)"
                                    } else {
                                        "تعذر حفظ المسار أوفلاين"
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF38BDF8)),
                        border = BorderStroke(1.dp, Color(0xFF0284C7)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("save_offline_btn")
                    ) {
                        if (isSavingOffline) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = Color(0xFF38BDF8), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("حفظ أوفلاين", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = { showShareSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF34D399)),
                        border = BorderStroke(1.dp, Color(0xFF059669)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("share_route_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مشاركة", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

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
        val shareText = remember(route, phase.travelMode, destName) {
            RouteShareHelper.buildRouteShareText(route, phase.travelMode, destName)
        }
        AlertDialog(
            onDismissRequest = { showShareSheet = false },
            title = { Text("مشاركة خط السير مع الأصدقاء", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("اختر التطبيق لمشاركة تفاصيل الوجهة والمسار والخريطة:", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    Surface(
                        onClick = {
                            showShareSheet = false
                            RouteShareHelper.shareToWhatsApp(context, shareText)
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text("💬", fontSize = 18.sp)
                            Spacer(Modifier.width(10.dp))
                            Text("واتساب (WhatsApp)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                        }
                    }
                    Surface(
                        onClick = {
                            showShareSheet = false
                            RouteShareHelper.shareToTelegram(context, shareText)
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text("✈️", fontSize = 18.sp)
                            Spacer(Modifier.width(10.dp))
                            Text("تليجرام (Telegram)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                        }
                    }
                    Surface(
                        onClick = {
                            showShareSheet = false
                            RouteShareHelper.shareGeneral(context, shareText, "مشاركة خط السير")
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text("📤", fontSize = 18.sp)
                            Spacer(Modifier.width(10.dp))
                            Text("مشاركة عبر تطبيقات أخرى...", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showShareSheet = false }) {
                    Text("إلغاء", color = Color(0xFF94A3B8))
                }
            },
            containerColor = Color(0xFF0F172A),
            textContentColor = Color.White,
            titleContentColor = Color.White,
            shape = RoundedCornerShape(20.dp)
        )
    }
}
