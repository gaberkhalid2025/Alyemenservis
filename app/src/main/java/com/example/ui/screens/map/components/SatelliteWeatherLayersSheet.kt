package com.example.ui.screens.map.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.NavConfig
import com.example.utils.WmsLayerInfo

/**
 * 🛰️ SatelliteWeatherLayersSheet
 * محتوى تبويب الأقمار الحية والطقس والرصد الجيولوجي داخل نافذة الطبقات الموحدة
 */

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
