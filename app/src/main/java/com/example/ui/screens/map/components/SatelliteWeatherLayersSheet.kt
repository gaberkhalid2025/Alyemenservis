package com.example.ui.screens.map.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.CoverageLog
import com.example.utils.EumetViewCatalog
import com.example.utils.NavConfig
import com.example.utils.WmsLayerInfo

/**
 * 🛰️ SecondaryLayersBottomSheet
 * قائمة مخصصة وحصرية للطبقات الثانوية فقط (بدون أي تبويبات أو طبقات أساسية):
 * - الأقمار الصناعية الحية المباشرة (UW RealEarth, NASA GIBS, EOX Sentinel-2, EUMETSAT)
 * - الوضع الليلي، الزلازل، الرادار، التحليل الأوفلاين، ومسح بيانات التغطية
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecondaryLayersBottomSheet(
    gibsEnabled: Boolean,
    gibsProduct: String,
    onToggleGibs: (Boolean) -> Unit,
    onSelectGibsProduct: (String) -> Unit,
    realTimeSatEnabled: Boolean,
    realTimeSatFeed: String,
    onToggleRealTimeSat: (Boolean) -> Unit,
    onSelectRealTimeSatFeed: (String) -> Unit,
    eoxEnabled: Boolean,
    onToggleEox: (Boolean) -> Unit,
    nightMode: Boolean,
    onToggleNight: (Boolean) -> Unit,
    quakesEnabled: Boolean,
    onToggleQuakes: (Boolean) -> Unit,
    rainEnabled: Boolean,
    onToggleRain: (Boolean) -> Unit,
    reliabilityEnabled: Boolean,
    onToggleReliability: (Boolean) -> Unit,
    peakEnabled: Boolean,
    onTogglePeak: (Boolean) -> Unit,
    coverageEnabled: Boolean,
    onToggleCoverage: (Boolean) -> Unit,
    hazardEnabled: Boolean,
    onToggleHazard: (Boolean) -> Unit,
    eumetEnabled: Boolean = false,
    onToggleEumet: (Boolean) -> Unit = {},
    eumetLayerName: String = "",
    onSelectEumetLayer: (String) -> Unit = {},
    onCoverageCleared: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showClearConfirm by remember { mutableStateOf(false) }
    var cellCount by remember { mutableIntStateOf(CoverageLog.cellCount(context)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0F172A),
        contentColor = Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.3f)) },
        modifier = Modifier.testTag("secondary_layers_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SatelliteAlt,
                    contentDescription = null,
                    tint = Color(0xFF00E5FF),
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "الطبقات الثانوية والأقمار الحية",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "بث الأقمار الحية، الطقس، والتحليل الأوفلاين",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("secondary_layers_minimize_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "تصغير وإغلاق",
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "تصغير",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            }

            SectionTitle("الأقمار الصناعية الحية المجانية", Color(0xFF00E5FF))

            SheetSwitchCard(
                icon = Icons.Default.Public,
                title = "صور EOX Sentinel-2 (بدون سحب)",
                subtitle = "خريطة فضائية نظيفة عالية التباين للمدن والصحاري",
                checked = eoxEnabled,
                onCheckedChange = { onToggleEox(it); onDismiss() },
                accentColor = Color(0xFF10B981),
                testTag = "layer_eox_switch"
            )

            SheetSwitchCard(
                icon = Icons.Default.SatelliteAlt,
                title = "بث ناسا اليومي المباشر (NASA GIBS)",
                subtitle = "صور أقمار Terra وNOAA-20 وSNPP وحرارة السطح",
                checked = gibsEnabled,
                onCheckedChange = { onToggleGibs(it); if (!it) onDismiss() },
                accentColor = Color(0xFF38BDF8),
                testTag = "layer_gibs_switch"
            ) {
                if (gibsEnabled) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("truecolor" to "SNPP", "noaa20" to "NOAA-20", "modis" to "MODIS", "landtemp" to "حرارة").forEach { (key, lbl) ->
                            FilterChip(
                                selected = gibsProduct == key,
                                onClick = { onSelectGibsProduct(key); onDismiss() },
                                label = { Text(lbl, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }

            if (NavConfig.ENABLE_REALEARTH) {
                SheetSwitchCard(
                    icon = Icons.Default.Radar,
                    title = "البث الفضائي الحي (UW RealEarth)",
                    subtitle = "مراقبة السحب المرئية والأشعة تحت الحمراء ليلاً ونهاراً",
                    checked = realTimeSatEnabled,
                    onCheckedChange = { onToggleRealTimeSat(it); if (!it) onDismiss() },
                    accentColor = Color(0xFF00E5FF),
                    testTag = "layer_realearth_switch"
                ) {
                    if (realTimeSatEnabled) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("globalvis" to "مرئي", "globalir" to "تحت الحمراء", "globalwv" to "بخار الماء").forEach { (feed, lbl) ->
                                FilterChip(
                                    selected = realTimeSatFeed == feed,
                                    onClick = { onSelectRealTimeSatFeed(feed); onDismiss() },
                                    label = { Text(lbl, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }

            SectionTitle("الطقس والمخاطر والتحليل الأوفلاين", Color(0xFF94A3B8))

            SheetSwitchCard(
                icon = Icons.Default.Bedtime,
                title = "الوضع الليلي للخريطة",
                subtitle = "حماية العين ليلاً مع عكس مريح لخرائط الشوارع",
                checked = nightMode,
                onCheckedChange = { onToggleNight(it); onDismiss() },
                accentColor = Color(0xFFA78BFA),
                testTag = "layer_night_switch"
            )
            SheetSwitchCard(
                icon = Icons.Default.WarningAmber,
                title = "زلازل USGS (≥ 2.5 آخر أسبوع)",
                subtitle = "عرض الهزات المسجلة عالمياً مجاناً مع تفاصيل كل نقطة",
                checked = quakesEnabled,
                onCheckedChange = { onToggleQuakes(it); onDismiss() },
                accentColor = Color(0xFFF59E0B),
                testTag = "layer_quakes_switch"
            )
            if (NavConfig.ENABLE_RAINVIEWER) {
                SheetSwitchCard(
                    icon = Icons.Default.Cloud,
                    title = "رادار الأمطار (RainViewer)",
                    subtitle = "تغطية السحب والأمطار الأخيرة",
                    checked = rainEnabled,
                    enabled = true,
                    onCheckedChange = { onToggleRain(it); onDismiss() },
                    accentColor = Color(0xFF38BDF8),
                    testTag = "layer_rain_switch"
                )
            }
            SheetSwitchCard(
                icon = Icons.Default.PieChart,
                title = "مناطق توفر وموثوقية الخدمات",
                subtitle = "توزيع الفنيين والمتاجر المتاحين حولك",
                checked = reliabilityEnabled,
                onCheckedChange = { onToggleReliability(it); onDismiss() },
                accentColor = Color(0xFF10B981),
                testTag = "layer_reliability_switch"
            )
            SheetSwitchCard(
                icon = Icons.Default.TrendingUp,
                title = "التنبؤ بساعات الذروة والطلب",
                subtitle = "تحليل محلي لسجل الحجوزات حسب الوقت",
                checked = peakEnabled,
                onCheckedChange = { onTogglePeak(it); onDismiss() },
                accentColor = Color(0xFF00E5FF),
                testTag = "layer_peak_switch"
            )
            SheetSwitchCard(
                icon = Icons.Default.SignalCellularOff,
                title = "مناطق ضعف الشبكة المتعلمة محلياً",
                subtitle = "نقاط الانقطاع المرصودة ذاتياً على جهازك ($cellCount خلية)",
                checked = coverageEnabled,
                onCheckedChange = { onToggleCoverage(it); onDismiss() },
                accentColor = Color(0xFFF59E0B),
                testTag = "layer_coverage_switch"
            )
            SheetSwitchCard(
                icon = Icons.Default.Warning,
                title = "مناطق وعورة الطريق والمنحدرات",
                subtitle = "إبراز العقبات والنقائل الصعبة مع تنبيه صوتي مسبق",
                checked = hazardEnabled,
                onCheckedChange = { onToggleHazard(it); onDismiss() },
                accentColor = Color(0xFFEF4444),
                testTag = "layer_hazard_switch"
            )

            OutlinedButton(
                onClick = { showClearConfirm = true },
                enabled = cellCount > 0,
                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("clear_coverage_data_btn")
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("مسح بيانات التغطية ($cellCount)", color = Color(0xFFFCA5A5), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    if (showClearConfirm) {
        CoverageClearConfirmDialog(
            onConfirm = {
                CoverageLog.clear(context)
                cellCount = 0
                showClearConfirm = false
                onCoverageCleared()
            },
            onDismiss = { showClearConfirm = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UnifiedLiveSatTabContent(
    eumetEnabled: Boolean,
    onToggleEumet: (Boolean) -> Unit,
    eumetLayers: List<WmsLayerInfo>?,
    eumetLayerName: String,
    onSelectEumetLayer: (String) -> Unit,
    eumetMenu: Boolean,
    onEumetMenuChange: (Boolean) -> Unit,
    realTimeSatEnabled: Boolean,
    realTimeSatFeed: String = "globalvis",
    onToggleRealTimeSat: (Boolean) -> Unit,
    onSelectRealTimeSatFeed: (String) -> Unit = {},
    gibsEnabled: Boolean,
    gibsProduct: String = "truecolor",
    onToggleGibs: (Boolean) -> Unit,
    onSelectGibsProduct: (String) -> Unit = {},
    eoxEnabled: Boolean,
    onToggleEox: (Boolean) -> Unit,
    quakesEnabled: Boolean,
    onToggleQuakes: (Boolean) -> Unit,
    isVisible: (String) -> Boolean,
    orderOf: (String, Int) -> Int,
    labelOf: (String, String) -> String,
    onDismiss: () -> Unit
) {
    SectionTitle("🛰️ طبقات الأقمار الصناعية المجانية", Color(0xFF00E5FF))

    LayerRow(
        title = labelOf("EOX_SENTINEL", "صور EOX Sentinel-2 (بدون سحب)"),
        subtitle = "خريطة فضائية عالية التباين تغطي كامل اليمن مجاناً",
        checked = eoxEnabled,
        onChange = { onToggleEox(it); onDismiss() },
        testTag = "unified_eox_switch"
    )

    LayerRow(
        title = labelOf("NASA_GIBS", "بث ناسا اليومي المباشر (NASA GIBS)"),
        subtitle = "VIIRS / MODIS ودرجة حرارة السطح بدون مفتاح API",
        checked = gibsEnabled,
        onChange = { onToggleGibs(it); if (!it) onDismiss() },
        testTag = "unified_gibs_switch"
    )
    if (gibsEnabled) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
        ) {
            listOf("truecolor" to "VIIRS SNPP", "noaa20" to "NOAA-20", "modis" to "MODIS", "landtemp" to "حرارة السطح").forEach { (key, lbl) ->
                FilterChip(
                    selected = gibsProduct == key,
                    onClick = { onSelectGibsProduct(key); onDismiss() },
                    label = { Text(lbl, fontSize = 11.5.sp) }
                )
            }
        }
    }

    if (NavConfig.ENABLE_REALEARTH) {
        LayerRow(
            title = labelOf("REALEARTH", "البث الفضائي الحي (UW RealEarth)"),
            subtitle = "الغطاء السحابي وبخار الماء والأشعة تحت الحمراء",
            checked = realTimeSatEnabled,
            onChange = { onToggleRealTimeSat(it); if (!it) onDismiss() },
            testTag = "unified_realearth_switch"
        )
        if (realTimeSatEnabled) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
            ) {
                listOf("globalvis" to "مرئي", "globalir" to "تحت الحمراء", "globalwv" to "بخار الماء").forEach { (feed, lbl) ->
                    FilterChip(
                        selected = realTimeSatFeed == feed,
                        onClick = { onSelectRealTimeSatFeed(feed); onDismiss() },
                        label = { Text(lbl, fontSize = 11.5.sp) }
                    )
                }
            }
        }
    }

    LayerRow(
        title = labelOf("EUMETSAT", "قمر Meteosat المحيط الهندي (EUMETSAT)"),
        subtitle = "الغبار والسحب والأشعة تحت الحمراء لليمن والجزيرة العربية",
        checked = eumetEnabled,
        onChange = { checked ->
            if (checked && eumetLayerName.isBlank() && !eumetLayers.isNullOrEmpty()) {
                onSelectEumetLayer(eumetLayers.first().name)
            }
            onToggleEumet(checked)
            if (!checked) onDismiss()
        },
        testTag = "unified_eumet_switch"
    )
    if (eumetEnabled) {
        val activeName = eumetLayers?.firstOrNull { it.name == eumetLayerName }?.arabicLabel()
            ?: eumetLayerName.ifBlank { "جاري جلب طبقات Meteosat…" }
        Box(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            OutlinedButton(
                onClick = { onEumetMenuChange(true) },
                border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(activeName, color = Color(0xFF00E5FF), fontSize = 12.sp)
            }
            DropdownMenu(expanded = eumetMenu, onDismissRequest = { onEumetMenuChange(false) }) {
                (eumetLayers ?: emptyList()).forEach { info ->
                    DropdownMenuItem(
                        text = { Text(info.arabicLabel(), fontSize = 12.sp) },
                        onClick = {
                            onSelectEumetLayer(info.name)
                            onEumetMenuChange(false)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }

    SectionTitle("🌋 الرصد الجيولوجي", Color(0xFF10B981))
    if (isVisible("USGS_QUAKES")) {
        LayerRow(
            title = labelOf("USGS_QUAKES", "زلازل USGS (≥ 2.5 آخر أسبوع)"),
            subtitle = "عرض الهزات المسجلة رسمياً مع تفاصيل النقطة",
            checked = quakesEnabled,
            onChange = { onToggleQuakes(it); onDismiss() },
            testTag = "unified_quakes_switch"
        )
    }
}
