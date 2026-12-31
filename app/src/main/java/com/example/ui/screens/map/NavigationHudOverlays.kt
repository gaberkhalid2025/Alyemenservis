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
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.45f)),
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
                    tint = scheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = info.name,
                        color = scheme.onSurface,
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
                            color = scheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إغلاق",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            info.nextGuidance?.takeIf { it.isNotBlank() }?.let { guide ->
                Text(
                    text = "التوجيه التالي: $guide",
                    color = scheme.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            hintText?.takeIf { it.isNotBlank() }?.let { hint ->
                Text(
                    text = hint,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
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
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = scheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.65f)),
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
                tint = scheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "محاكاة المسار ($progressPercent%)",
                color = scheme.onSurface,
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
                border = BorderStroke(1.dp, scheme.outlineVariant),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (isPaused) "استئناف" else "إيقاف مؤقت", fontSize = 10.5.sp, color = scheme.onSurface, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onCycleSpeed,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                border = BorderStroke(1.dp, scheme.outlineVariant),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("${speedMultiplier}x", fontSize = 10.5.sp, color = scheme.secondary, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onStop, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Close, contentDescription = "إنهاء المحاكاة", tint = scheme.error, modifier = Modifier.size(16.dp))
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

    val scheme = MaterialTheme.colorScheme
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
                    color = scheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.55f)),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("nav_alt_routes_dropdown_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.AltRoute, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(15.dp))
                        Text(
                            text = "${selectedAlt.label} (${alternatives.size})",
                            color = scheme.onSurface,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                    }
                }
                DropdownMenu(
                    expanded = showAltMenu,
                    onDismissRequest = { showAltMenu = false },
                    containerColor = scheme.surface,
                    modifier = Modifier.border(1.dp, scheme.outlineVariant, RoundedCornerShape(12.dp))
                ) {
                    alternatives.forEachIndexed { idx, alt ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "${alt.label} • ${alt.route.formattedDistance} (${alt.route.formattedDuration})",
                                    color = if (idx == selectedAltIndex) scheme.primary else scheme.onSurface,
                                    fontSize = 12.sp,
                                    fontWeight = if (idx == selectedAltIndex) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = {
                                if (idx == selectedAltIndex) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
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
                color = scheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, scheme.outlineVariant),
                modifier = Modifier.heightIn(min = 48.dp).testTag("nav_pretrip_tools_dropdown_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(15.dp))
                    Text("أدوات المسار", color = scheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                }
            }
            DropdownMenu(
                expanded = showToolsMenu,
                onDismissRequest = { showToolsMenu = false },
                containerColor = scheme.surface,
                modifier = Modifier.border(1.dp, scheme.outlineVariant, RoundedCornerShape(12.dp))
            ) {
                DropdownMenuItem(
                    text = { Text("عرض المسار بالكامل", color = scheme.onSurface, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.FitScreen, contentDescription = null, tint = scheme.secondary, modifier = Modifier.size(17.dp)) },
                    onClick = { showToolsMenu = false; onOverviewClick() }
                )
                DropdownMenuItem(
                    text = { Text(if (isSimulating) "إيقاف تجربة المسار" else "تجربة وتتبع المسار", color = scheme.onSurface, fontSize = 12.sp) },
                    leadingIcon = { Icon(if (isSimulating) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(17.dp)) },
                    onClick = { showToolsMenu = false; onToggleSimulation() }
                )
                DropdownMenuItem(
                    text = { Text(if (isSavingOffline) "جاري الحفظ أوفلاين..." else "حفظ المسار أوفلاين", color = scheme.onSurface, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.CloudDownload, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(17.dp)) },
                    enabled = !isSavingOffline,
                    onClick = { showToolsMenu = false; onSaveOffline() }
                )
            }
        }
    }
}
