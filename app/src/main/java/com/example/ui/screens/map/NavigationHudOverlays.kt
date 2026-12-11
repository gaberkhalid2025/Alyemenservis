package com.example.ui.screens.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.map.utils.MapDistanceCalculator
import com.example.ui.theme.MapUi
import com.example.utils.NavRouteAlternative
import com.example.utils.PointInfo

@Composable
internal fun NavigationTapPointCard(
    info: PointInfo,
    onDismiss: () -> Unit,
    hintText: String? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MapUi.SurfaceSolid.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nav_tap_point_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Place,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(18.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = info.name,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        info.category?.takeIf { it.isNotBlank() }?.let { add(it) }
                        info.fromUserM?.let { add("يبعد ${MapDistanceCalculator.formatDistance(it)}") }
                        if (info.onRoute) {
                            info.fromStartM?.let { add("على المسار عند ${MapDistanceCalculator.formatDistance(it)}") }
                        }
                    }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إغلاق",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            info.nextGuidance?.takeIf { it.isNotBlank() }?.let { guide ->
                Text(
                    text = "التوجيه التالي: $guide",
                    color = Color(0xFF10B981),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            hintText?.takeIf { it.isNotBlank() }?.let { hint ->
                Text(
                    text = hint,
                    color = Color(0xFF64748B),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun NavigationSimulationBanner(
    isPaused: Boolean,
    speedMultiplier: Int,
    progressPercent: Int,
    onTogglePause: () -> Unit,
    onCycleSpeed: () -> Unit,
    onStop: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xEE0F172A),
        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nav_simulation_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Navigation,
                contentDescription = null,
                tint = Color(0xFF10B981),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "محاكاة المسار ($progressPercent%)",
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            OutlinedButton(
                onClick = onTogglePause,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                border = BorderStroke(1.dp, Color(0xFF334155)),
                modifier = Modifier.height(34.dp)
            ) {
                Text(if (isPaused) "استئناف" else "إيقاف مؤقت", fontSize = 10.5.sp, color = Color.White)
            }
            OutlinedButton(
                onClick = onCycleSpeed,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                border = BorderStroke(1.dp, Color(0xFF334155)),
                modifier = Modifier.height(34.dp)
            ) {
                Text("${speedMultiplier}x", fontSize = 10.5.sp, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onStop, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Close, contentDescription = "إنهاء المحاكاة", tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
internal fun NavigationPreTripBar(
    hasRoute: Boolean,
    alternatives: List<NavRouteAlternative>,
    selectedAltIndex: Int,
    onSelectAlternative: (Int) -> Unit,
    onOverviewClick: () -> Unit,
    isSimulating: Boolean,
    onToggleSimulation: () -> Unit,
    isSavingOffline: Boolean,
    onSaveOffline: () -> Unit
) {
    if (!hasRoute) return

    var showAltMenu by remember { mutableStateOf(false) }
    var showToolsMenu by remember { mutableStateOf(false) }
    val selectedAlt = alternatives.getOrNull(selectedAltIndex)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nav_pretrip_compact_bar"),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (alternatives.size > 1 && selectedAlt != null) {
            Box {
                Surface(
                    onClick = { showAltMenu = true },
                    shape = RoundedCornerShape(20.dp),
                    color = MapUi.SurfaceSolid.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
                    modifier = Modifier.height(38.dp).testTag("nav_alt_routes_dropdown_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.AltRoute, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(15.dp))
                        Text(
                            text = "${selectedAlt.label} (${alternatives.size})",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(15.dp))
                    }
                }
                DropdownMenu(
                    expanded = showAltMenu,
                    onDismissRequest = { showAltMenu = false },
                    containerColor = MapUi.SurfaceSolid,
                    modifier = Modifier.border(1.dp, MapUi.Border, RoundedCornerShape(12.dp))
                ) {
                    alternatives.forEachIndexed { idx, alt ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "${alt.label} • ${alt.route.formattedDistance} (${alt.route.formattedDuration})",
                                    color = if (idx == selectedAltIndex) Color(0xFF38BDF8) else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = if (idx == selectedAltIndex) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = {
                                if (idx == selectedAltIndex) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                                }
                            },
                            onClick = {
                                showAltMenu = false
                                onSelectAlternative(idx)
                            }
                        )
                    }
                }
            }
        }

        Box {
            Surface(
                onClick = { showToolsMenu = true },
                shape = RoundedCornerShape(20.dp),
                color = MapUi.SurfaceSolid.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, Color(0xFF334155)),
                modifier = Modifier.height(38.dp).testTag("nav_pretrip_tools_dropdown_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(15.dp))
                    Text("أدوات المسار", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(15.dp))
                }
            }
            DropdownMenu(
                expanded = showToolsMenu,
                onDismissRequest = { showToolsMenu = false },
                containerColor = MapUi.SurfaceSolid,
                modifier = Modifier.border(1.dp, MapUi.Border, RoundedCornerShape(12.dp))
            ) {
                DropdownMenuItem(
                    text = { Text("عرض المسار بالكامل", color = Color.White, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.FitScreen, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(17.dp)) },
                    onClick = { showToolsMenu = false; onOverviewClick() }
                )
                DropdownMenuItem(
                    text = { Text(if (isSimulating) "إيقاف تجربة المسار" else "تجربة وتتبع المسار", color = Color.White, fontSize = 12.sp) },
                    leadingIcon = { Icon(if (isSimulating) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(17.dp)) },
                    onClick = { showToolsMenu = false; onToggleSimulation() }
                )
                DropdownMenuItem(
                    text = { Text(if (isSavingOffline) "جاري الحفظ أوفلاين..." else "حفظ المسار أوفلاين", color = Color.White, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.CloudDownload, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(17.dp)) },
                    enabled = !isSavingOffline,
                    onClick = { showToolsMenu = false; onSaveOffline() }
                )
            }
        }
    }
}
