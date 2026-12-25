package com.example.ui.screens.map.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.map.utils.MapDistanceCalculator
import com.example.utils.CustomLandmarkStore
import com.example.utils.NavConfig
import com.example.utils.NavRouteResult
import com.example.utils.OfflineYemenGazetteer
import org.json.JSONArray
import org.json.JSONObject

data class RouteStreetItem(
    val index: Int,
    val name: String,
    val instruction: String,
    val distanceM: Double,
    val lat: Double,
    val lng: Double,
    val isArea: Boolean = false,
    val icon: String = "🛣️"
)

object RouteStreetsHelper {

    fun extractRouteStreets(result: NavRouteResult?, context: android.content.Context? = null): List<RouteStreetItem> {
        if (result == null || result.coordinates.isEmpty()) return emptyList()
        val allSteps = result.getAllSteps()
        val coords = result.coordinates

        val items = mutableListOf<RouteStreetItem>()
        val seenNames = mutableSetOf<String>()
        var counter = 0

        // 1. استخراج الشوارع من خطوات الملاحة
        for (step in allSteps) {
            val rawName = step.streetName.trim()
            if (rawName.isBlank()) continue
            val coord = coords.getOrNull(step.polylineIndex)
                ?: coords.firstOrNull() ?: continue

            val lastItem = items.lastOrNull()
            if (lastItem != null && lastItem.name == rawName) {
                // تجميع المسافة المتتالية لنفس الشارع
                items[items.size - 1] = lastItem.copy(
                    distanceM = lastItem.distanceM + step.distanceMeters
                )
            } else {
                counter++
                seenNames.add(rawName)
                items.add(
                    RouteStreetItem(
                        index = counter,
                        name = rawName,
                        instruction = step.instruction,
                        distanceM = step.distanceMeters,
                        lat = coord.first,
                        lng = coord.second,
                        isArea = false,
                        icon = "🛣️"
                    )
                )
            }
        }

        // 2. فحص ممر مسار الملاحة (Corridor) لاكتشاف المناطق، الجولات، والمؤسسات الواقعة على طول الخط
        if (coords.isNotEmpty()) {
            val stepStride = kotlin.math.max(1, coords.size / 30)
            val sampledPoints = (0 until coords.size step stepStride).map { coords[it] }
            val corridorPlaces = mutableListOf<RouteStreetItem>()

            val corridorSource = buildList {
                if (context != null) {
                    CustomLandmarkStore.getAll(context).forEach { lm ->
                        add(
                            Triple(lm.name, lm.kind, lm.latitude to lm.longitude)
                        )
                    }
                }
                val gazList = if (NavConfig.USE_HANDWRITTEN_GAZETTEER) OfflineYemenGazetteer.PLACES else OfflineYemenGazetteer.VERIFIED_HUBS
                gazList.forEach { p ->
                    add(Triple(p.name, p.category, p.latitude to p.longitude))
                }
            }

            for ((pName, pCat, pCoords) in corridorSource) {
                if (pName in seenNames) continue
                // فحص إذا كان المكان قريباً من أي نقطة على المسار (ضمن 450 متراً)
                var minD = Double.MAX_VALUE
                for (pt in sampledPoints) {
                    val d = MapDistanceCalculator.calculateDistanceMeters(pt.first, pt.second, pCoords.first, pCoords.second)
                    if (d < minD) minD = d
                    if (minD <= 450.0) break
                }
                if (minD <= 450.0) {
                    seenNames.add(pName)
                    val isRnd = pCat == "roundabout" || pCat == "جولة" || pName.contains("جولة")
                    val isPost = pCat == "post_office" || pCat == "بريد" || pName.contains("بريد")
                    val icon = if (isRnd) "🔄" else if (isPost) "📮" else "📍"
                    corridorPlaces.add(
                        RouteStreetItem(
                            index = 0, // سيتم ترقيمه لاحقاً
                            name = pName,
                            instruction = if (isRnd) "جولة/دوار موثق على المسار" else if (isPost) "مكتب بريد في المنطقة" else "معلم على مسار الرحلة",
                            distanceM = minD,
                            lat = pCoords.first,
                            lng = pCoords.second,
                            isArea = true,
                            icon = icon
                        )
                    )
                    if (corridorPlaces.size >= 12) break
                }
            }

            // دمج المناطق مع شوارع المسار
            if (corridorPlaces.isNotEmpty()) {
                items.addAll(corridorPlaces)
            }
        }

        // إعادة ضبط الأرقام التسلسلية
        return items.mapIndexed { idx, itm -> itm.copy(index = idx + 1) }
    }

    fun routeStreetsToJson(streets: List<RouteStreetItem>): String {
        if (streets.isEmpty()) return ""
        val arr = JSONArray()
        streets.take(40).forEach { st ->
            arr.put(JSONObject().apply {
                put("name", st.name)
                put("lat", st.lat)
                put("lng", st.lng)
                put("isArea", st.isArea)
                put("icon", st.icon)
            })
        }
        return arr.toString()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteStreetsBottomSheet(
    streets: List<RouteStreetItem>,
    currentStreetIndex: Int,
    onSelectStreet: (Double, Double, String) -> Unit,
    onDismiss: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        contentColor = scheme.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = scheme.onSurfaceVariant.copy(alpha = 0.4f)) },
        modifier = Modifier.testTag("route_streets_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AltRoute,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "شوارع ومناطق خط السير (${streets.size})",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface
                        )
                        Text(
                            text = "انقر على أي شارع أو منطقة لتفقدها على الخريطة دون قطع الملاحة",
                            fontSize = 11.sp,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إغلاق",
                        tint = scheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.4f))

            if (streets.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "جاري استخراج أسماء الشوارع من خط السير...",
                        color = scheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(streets) { idx, street ->
                        val isCurrent = idx == currentStreetIndex
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCurrent) scheme.primaryContainer.copy(alpha = 0.55f) else scheme.surfaceVariant.copy(alpha = 0.7f),
                            border = BorderStroke(
                                1.dp,
                                if (isCurrent) scheme.primary else scheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    onSelectStreet(street.lat, street.lng, street.name)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isCurrent) scheme.primary else scheme.surface,
                                    border = BorderStroke(1.dp, if (isCurrent) scheme.primary else scheme.secondary.copy(alpha = 0.6f)),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${street.index}",
                                            color = if (isCurrent) scheme.onPrimary else scheme.onSurface,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = street.name,
                                        color = if (isCurrent) scheme.primary else scheme.onSurface,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (street.instruction.isNotBlank()) {
                                        Text(
                                            text = street.instruction,
                                            color = scheme.onSurfaceVariant,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = MapDistanceCalculator.formatDistance(street.distanceM),
                                        color = scheme.secondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isCurrent) {
                                        Text(
                                            text = "المسار الحالي 📍",
                                            color = scheme.primary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}
