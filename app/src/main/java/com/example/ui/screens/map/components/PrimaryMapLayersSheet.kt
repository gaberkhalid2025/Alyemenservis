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
import com.example.ui.screens.map.MapLayer
import com.example.ui.screens.map.MapMode
import com.example.ui.screens.map.utils.MapCustomLayerPrefs
import com.example.utils.ValhallaTileDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 🗺️ PrimaryLayersBottomSheet
 * قائمة مخصصة وحصرية للطبقات الأساسية فقط (بدون أي تبويبات أو طبقات ثانوية):
 * - وضع أوفلاين Valhalla
 * - عرض التضاريس ثلاثية الأبعاد (3D Terrain)
 * - خرائط الأساس (أقمار Esri، وضوح Clarity، VELA، OSM، HOT، Topo، أو خادم خاص)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrimaryLayersBottomSheet(
    mapLayer: MapLayer,
    onToggleMapLayer: (MapLayer) -> Unit,
    isValhallaDownloaded: Boolean,
    valhallaSizeMb: Int,
    onOpenValhallaDownload: () -> Unit,
    currentMapMode: MapMode,
    onSelectMapMode: (MapMode) -> Unit,
    is3DAvailable: Boolean,
    is3DTerrainEnabled: Boolean,
    onToggle3DTerrain: (Boolean) -> Unit,
    includeTacticalMode: Boolean = false,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val valhallaMb = if (valhallaSizeMb > 0) valhallaSizeMb else ValhallaTileDownloader.EXPECTED_INSTALLED_MB
    var showCustomTileDialog by remember { mutableStateOf(false) }
    val hasCustomUrl = MapCustomLayerPrefs.getCustomTileUrl(context).isNotBlank()

    val scheme = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = scheme.background,
        contentColor = scheme.onBackground,
        dragHandle = { BottomSheetDefaults.DragHandle(color = scheme.outline.copy(alpha = 0.55f)) },
        modifier = Modifier.testTag("primary_layers_bottom_sheet")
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
                    imageVector = Icons.Default.Layers,
                    contentDescription = null,
                    tint = scheme.tertiary,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "الطبقات الأساسية للخريطة",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onBackground
                    )
                    Text(
                        text = "خرائط الأساس ووضع العمل بلا إنترنت",
                        fontSize = 11.sp,
                        color = scheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.surface,
                    border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("primary_layers_minimize_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "تصغير وإغلاق",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "تصغير",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }

            SectionTitle("وضع التشغيل بلا إنترنت", scheme.tertiary)

            SheetSwitchCard(
                icon = Icons.Default.OfflinePin,
                title = "خرائط بلا إنترنت",
                subtitle = if (isValhallaDownloaded) {
                    "حزمة اليمن جاهزة محلياً (~$valhallaMb ميجابايت) — توفير 100% للبيانات"
                } else {
                    "استعمل الخريطة المحفوظة على الجهاز (حزم المناطق)"
                },
                checked = mapLayer == MapLayer.VALHALLA_OFFLINE,
                onCheckedChange = { checked ->
                    onToggleMapLayer(if (checked) MapLayer.VALHALLA_OFFLINE else MapLayer.STANDARD)
                    onDismiss()
                },
                accentColor = scheme.primary,
                testTag = "sheet_valhalla_offline_switch"
            ) {
                if (!isValhallaDownloaded) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenValhallaDownload()
                        },
                        border = BorderStroke(1.dp, scheme.tertiary.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sheet_download_valhalla_btn")
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "حزمة التوجيه بلا إنترنت (${ValhallaTileDownloader.EXPECTED_DOWNLOAD_MB} ميجابايت)",
                            color = scheme.tertiary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (is3DAvailable) {
                SheetSwitchCard(
                    icon = Icons.Default.ViewInAr,
                    title = "المباني والمنظور ثلاثي الأبعاد 3D",
                    subtitle = "عرض مجسمات المباني بزاوية القيادة المائلة والشريط المتوهج",
                    checked = is3DTerrainEnabled,
                    onCheckedChange = { checked ->
                        onToggle3DTerrain(checked)
                        onDismiss()
                    },
                    accentColor = scheme.tertiary,
                    testTag = "sheet_3d_terrain_switch"
                )
            }

            HorizontalDivider(color = scheme.outline.copy(alpha = 0.25f))

            SectionTitle("🗺️ خرائط الأساس والأقمار عالية الدقة", scheme.tertiary)

            val baseModes = buildList {
                if (includeTacticalMode) {
                    add(Triple(MapMode.NAV_TACTICAL, "🗺️ خريطة الملاحة التكتيكية الداكنة", "خريطة ملاحة عالية التباين تبرز الشوارع والمعالم والمسار المتوهج"))
                }
                add(Triple(MapMode.SATELLITE, "🛰️ أقمار هجينة عالية الدقة", "صور جوية فائقة الوضوح مع أسماء الشوارع والمعالم بالعربية"))
                add(Triple(MapMode.SATELLITE_CLARITY, "💎 أقمار فائقة الوضوح (Esri Clarity)", "صور فضائية عالية الحدة للمدن والطرق الجبلية"))
                add(Triple(MapMode.VELA, "✨ خرائط شوارع Esri VELA", "خريطة شوارع حديثة وسريعة بتفاصيل واضحة"))
                add(Triple(MapMode.OSM, "🌐 OpenStreetMap القياسية", "خريطة OSM الكاملة بأسماء الشوارع والمعالم"))
                add(Triple(MapMode.HOT, "🗺️ شوارع HOT الميدانية", "نمط ميداني واضح للطرق والأحياء اليمنية"))
                add(Triple(MapMode.TOPO, "⛰️ تضاريس OpenTopoMap", "خريطة جغرافية بخطوط الكنتور والارتفاعات"))
                add(Triple(MapMode.CUSTOM_SERVER, "🖥️ خادم خاص (Protomaps / TileServer GL)", if (hasCustomUrl) "متصل بالخادم الذاتي المحفوظ ✓" else "استضافة PMTiles أو خادم بلاطات خاص بك"))
            }

            baseModes.forEach { (mode, title, desc) ->
                val selected = currentMapMode == mode || (currentMapMode == MapMode.VELA_3D && mode == MapMode.SATELLITE)
                Surface(
                    onClick = {
                        onSelectMapMode(mode)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) scheme.primary.copy(alpha = 0.20f) else scheme.surface,
                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) scheme.tertiary else scheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("sheet_base_${mode.name.lowercase()}_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                title,
                                color = if (selected) scheme.tertiary else scheme.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(desc, color = scheme.onSurfaceVariant, fontSize = 11.sp)
                        }
                        if (selected) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "مفعّل", tint = scheme.tertiary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { showCustomTileDialog = true },
                border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("open_custom_tile_server_btn")
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "🖥️ إعداد خادم خرائط خاص (Protomaps / TileServer)",
                    color = scheme.tertiary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    if (showCustomTileDialog) {
        CustomTileServerDialog(
            onDismiss = { showCustomTileDialog = false },
            onSaved = {
                showCustomTileDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UnifiedMapBaseTabContent(
    currentMapMode: MapMode,
    onSelectMapMode: (MapMode) -> Unit,
    mapLayer: MapLayer,
    onToggleMapLayer: (MapLayer) -> Unit,
    isValhallaDownloaded: Boolean,
    valhallaMb: Int,
    onOpenValhallaDownload: () -> Unit,
    is3DAvailable: Boolean,
    is3DTerrainEnabled: Boolean,
    onToggle3DTerrain: (Boolean) -> Unit,
    nightMode: Boolean,
    onToggleNight: (Boolean) -> Unit,
    adminRole: String,
    isRegisteredUser: Boolean,
    isProvider: Boolean,
    isVisible: (String) -> Boolean,
    orderOf: (String, Int) -> Int,
    labelOf: (String, String) -> String,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    SectionTitle("خريطة الأساس", scheme.tertiary)
    var showCustomServerDialog by remember { mutableStateOf(false) }

    val allBaseModes = listOf(
        Triple(MapMode.SATELLITE, "SATELLITE", "🛰️ أقمار"),
        Triple(MapMode.SATELLITE_CLARITY, "SATELLITE_CLARITY", "💎 وضوح"),
        Triple(MapMode.VELA, "VELA", "✨ VELA"),
        Triple(MapMode.OSM, "OSM", "🌐 قياسي"),
        Triple(MapMode.HOT, "HOT", "🗺️ شوارع HOT"),
        Triple(MapMode.TOPO, "TOPO", "⛰️ تضاريس"),
        Triple(MapMode.CUSTOM_SERVER, "CUSTOM_SERVER", "🖥️ خادم خاص")
    )
    val visibleBaseModes = remember(adminRole, isRegisteredUser, isProvider) {
        allBaseModes
            .filter { (_, id, _) -> isVisible(id) }
            .sortedBy { (_, id, _) -> orderOf(id, 99) }
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        visibleBaseModes.forEach { (mode, _, defaultLabel) ->
            val selected = currentMapMode == mode
            FilterChip(
                selected = selected,
                onClick = { onSelectMapMode(mode); onDismiss() },
                label = {
                    Text(
                        defaultLabel,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = scheme.surface,
                    labelColor = scheme.onSurfaceVariant,
                    selectedContainerColor = scheme.primary.copy(alpha = 0.24f),
                    selectedLabelColor = scheme.tertiary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = scheme.outline.copy(alpha = 0.45f),
                    selectedBorderColor = scheme.tertiary
                )
            )
        }
    }

    OutlinedButton(
        onClick = { showCustomServerDialog = true },
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .heightIn(min = 48.dp)
            .testTag("open_custom_tile_server_btn")
    ) {
        Icon(Icons.Default.Tune, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = "🖥️ إعداد خادم خرائط خاص (Protomaps / TileServer)",
            color = scheme.tertiary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }

    if (showCustomServerDialog) {
        CustomTileServerDialog(
            onDismiss = { showCustomServerDialog = false },
            onSaved = { showCustomServerDialog = false }
        )
    }

    HorizontalDivider(color = scheme.outline.copy(alpha = 0.2f))

    if (isVisible("VALHALLA_OFFLINE")) {
        LayerRow(
            title = labelOf("VALHALLA_OFFLINE", "خرائط بلا إنترنت"),
            subtitle = if (isValhallaDownloaded) "حزمة اليمن جاهزة محلياً (~$valhallaMb ميجابايت)" else "استعمل الخريطة المحفوظة على الجهاز (حزم المناطق)",
            checked = mapLayer == MapLayer.VALHALLA_OFFLINE,
            onChange = { checked ->
                onToggleMapLayer(if (checked) MapLayer.VALHALLA_OFFLINE else MapLayer.STANDARD)
                onDismiss()
            },
            testTag = "unified_valhalla_switch"
        )

        if (!isValhallaDownloaded) {
            OutlinedButton(
                onClick = { onDismiss(); onOpenValhallaDownload() },
                border = BorderStroke(1.dp, scheme.tertiary.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.CloudDownload, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "حزمة التوجيه بلا إنترنت (${ValhallaTileDownloader.EXPECTED_DOWNLOAD_MB} ميجابايت)",
                    color = scheme.tertiary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (is3DAvailable && isVisible("TERRAIN_3D")) {
        LayerRow(
            title = labelOf("TERRAIN_3D", "العرض ثلاثي الأبعاد (3D المباني والتضاريس)"),
            subtitle = "إمالة الكاميرا (55°) مع مجسمات ثلاثية الأبعاد للمباني",
            checked = is3DTerrainEnabled,
            onChange = { onToggle3DTerrain(it); onDismiss() },
            testTag = "unified_3d_switch"
        )
    }

    if (isVisible("NIGHT_MODE")) {
        LayerRow(
            title = labelOf("NIGHT_MODE", "الوضع الليلي للخريطة"),
            subtitle = "تعتيم مريح للعين أثناء القيادة ليلاً",
            checked = nightMode,
            onChange = { onToggleNight(it); onDismiss() },
            testTag = "unified_night_switch"
        )
    }

    HorizontalDivider(color = scheme.outline.copy(alpha = 0.2f))

    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var cacheSizeMb by remember { mutableDoubleStateOf(0.0) }
    var hasMbtiles by remember { mutableStateOf(com.example.ui.screens.map.utils.OfflineTileInterceptor.hasMbtiles(ctx)) }
    var isImportingMbtiles by remember { mutableStateOf(false) }
    var importMsg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        cacheSizeMb = com.example.ui.screens.map.utils.OfflineMapManager.getCacheSizeMb(ctx)
    }
    val mbtilesPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isImportingMbtiles = true
                importMsg = null
                val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.example.ui.screens.map.utils.OfflineTileInterceptor.importMbtiles(ctx, uri)
                }
                hasMbtiles = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.example.ui.screens.map.utils.OfflineTileInterceptor.hasMbtiles(ctx)
                }
                importMsg = res.fold(
                    onSuccess = { "✅ تم استيراد ملف MBTiles بنجاح ويعمل الآن بلا إنترنت" },
                    onFailure = { e -> "❌ فشل استيراد الملف: ${e.message}" }
                )
                isImportingMbtiles = false
            }
        }
    }
    Text(
        text = "حجم الكاش المحفوظ: ${String.format(java.util.Locale.US, "%.1f", cacheSizeMb)} ميجابايت" +
            if (hasMbtiles) " • MBTiles مفعّل ✓" else "",
        color = scheme.onSurfaceVariant,
        fontSize = 11.5.sp,
        modifier = Modifier.padding(vertical = 4.dp)
    )
    OutlinedButton(
        onClick = { mbtilesPicker.launch(arrayOf("application/octet-stream", "*/*")) },
        enabled = !isImportingMbtiles,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("import_mbtiles_btn")
    ) {
        if (isImportingMbtiles) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = scheme.tertiary)
            Spacer(Modifier.width(8.dp))
            Text("جارٍ استيراد الخريطة المحلية...", color = scheme.tertiary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        } else {
            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("📦 استيراد خريطة محلية (MBTiles)", color = scheme.tertiary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
    importMsg?.let { msg ->
        Text(msg, color = if (msg.startsWith("✅")) scheme.tertiary else Color(0xFFEF4444), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
