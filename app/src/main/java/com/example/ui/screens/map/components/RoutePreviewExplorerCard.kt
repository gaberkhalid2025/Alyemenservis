package com.example.ui.screens.map.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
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
import com.example.utils.NavRouteAlternative
import com.example.utils.NavRouteResult
import com.example.utils.NavTravelMode
import com.example.utils.OfflineSavedRouteStore
import kotlinx.coroutines.launch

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
    var scrubProgress by remember { mutableFloatStateOf(0f) }
    var isSavingOffline by remember { mutableStateOf(false) }
    var saveStatusMessage by remember { mutableStateOf<String?>(null) }
    var showShareSheet by remember { mutableStateOf(false) }

    // استخراج المعالم البارزة على طول المسار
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

    // محاكاة خط السير
    LaunchedEffect(isPlayingSimulation) {
        if (isPlayingSimulation && coords.size >= 2) {
            while (isPlayingSimulation) {
                scrubProgress = (scrubProgress + 0.015f)
                if (scrubProgress >= 1f) {
                    scrubProgress = 1f
                    isPlayingSimulation = false
                }
                val idx = ((coords.size - 1) * scrubProgress).toInt().coerceIn(0, coords.lastIndex)
                onScrubPreviewCursor(coords[idx])
                kotlinx.coroutines.delay(120)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onScrubPreviewCursor(null)
        }
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MapUi.SurfaceSolid,
        border = BorderStroke(1.2.dp, Color(0xFF2563EB).copy(alpha = 0.7f)),
        shadowElevation = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("route_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // العنوان ومعلومات المسار + زر الإغلاق
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "معاينة المسار • $destName",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$distText • $etaText · ${route.engineSource}",
                        color = Color(0xFF38BDF8),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق المعاينة", tint = Color(0xFF94A3B8))
                }
            }

            // 1) وسيلة التنقل (سيارة • دراجة نارية • مشي)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val modes = listOf(NavTravelMode.CAR, NavTravelMode.MOTORCYCLE, NavTravelMode.WALKING)
                modes.forEach { mode ->
                    val isSelected = phase.travelMode == mode
                    Surface(
                        onClick = { onSelectTravelMode(mode) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) Color(0xFF2563EB) else Color(0xFF1E293B),
                        border = BorderStroke(1.dp, if (isSelected) Color(0xFF60A5FA) else Color(0xFF334155)),
                        modifier = Modifier.weight(1f).height(38.dp).testTag("travel_mode_${mode.name}")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(mode.emoji, fontSize = 14.sp)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                mode.labelAr,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }

            // 2) البدائل (الأسرع • الأقصر • الأسهل)
            if (phase.alternatives.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectAlternative(idx) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF1E3A8A),
                                selectedLabelColor = Color(0xFF60A5FA),
                                containerColor = Color(0xFF0F172A),
                                labelColor = Color(0xFF94A3B8)
                            ),
                            label = {
                                Text(
                                    "$chipLabel ($altDist · ${altMins}د)",
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        )
                    }
                }
            }

            // 3) تتبع وتجربة خط السير قبل التحرك (Scrub Slider)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF0F172A),
                border = BorderStroke(1.dp, Color(0xFF1E293B)),
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { isPlayingSimulation = !isPlayingSimulation },
                                modifier = Modifier.size(34.dp)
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
                                color = Color.White
                            )
                        }
                        val currDistMeters = (totalMeters * scrubProgress).toInt()
                        val currDistText = if (currDistMeters >= 1000) String.format("%.1f كم", currDistMeters / 1000.0) else "$currDistMeters م"
                        Text(
                            "$currDistText من $distText",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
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
                        modifier = Modifier.height(26.dp)
                    )
                }
            }

            // 4) شريط المعالم البارزة على المسار (جولات، جامعات، مساجد، مدارس)
            if (landmarks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "معالم بارزة على خط السير:",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8),
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        landmarks.forEach { lm ->
                            Surface(
                                onClick = {
                                    onFocusLandmark(lm.lat, lm.lng, lm.name)
                                    onScrubPreviewCursor(lm.lat to lm.lng)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF1E293B),
                                border = BorderStroke(0.8.dp, Color(0xFF334155)),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Text(lm.icon, fontSize = 12.sp)
                                    Spacer(Modifier.width(4.dp))
                                    Text(lm.name, fontSize = 10.5.sp, color = Color(0xFFE2E8F0))
                                }
                            }
                        }
                    }
                }
            }

            // رسالة حالة الحفظ الأوفلاين إن وجدت
            saveStatusMessage?.let { msg ->
                Text(
                    text = msg,
                    fontSize = 11.sp,
                    color = Color(0xFF34D399),
                    fontWeight = FontWeight.SemiBold
                )
            }

            // 5) أزرار الحفظ أوفلاين والمشاركة + اختيار الملاحة العادية (2D) أو ثلاثية الأبعاد (3D)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // زر الحفظ أوفلاين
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
                                    "✓ تم حفظ المسار أوفلاين وتجهيز $tileCount بلاطة"
                                } else {
                                    "تعذر حفظ المسار أوفلاين"
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF38BDF8)),
                    border = BorderStroke(1.dp, Color(0xFF0284C7)),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_offline_btn")
                ) {
                    if (isSavingOffline) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color(0xFF38BDF8), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("حفظ أوفلاين", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // زر مشاركة المسار (واتساب / تليجرام)
                OutlinedButton(
                    onClick = { showShareSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF34D399)),
                    border = BorderStroke(1.dp, Color(0xFF059669)),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("share_route_btn")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("مشاركة", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // زر ابدأ الملاحة العادية (2D)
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

                // زر ابدأ الملاحة ثلاثية الأبعاد (3D)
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

    // نافذة اختيار تطبيق المشاركة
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
