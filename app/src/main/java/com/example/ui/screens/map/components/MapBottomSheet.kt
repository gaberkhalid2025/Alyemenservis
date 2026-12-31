package com.example.ui.screens.map.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.screens.map.utils.MapDistanceCalculator
import com.example.utils.VisualThemePalette

/**
 * 📋 MapBottomSheet
 * Hidden by default, appears only upon tapping a place/pin:
 * - Accurate road-snapped distance & ETA
 * - Emerald Green [بدء الملاحة] button (#10B981)
 * - [اتصال] (Call)
 * - [حجز] (Book)
 * - Glassmorphism dark styling (#0B0F19)
 */
@Composable
fun MapBottomSheet(
    entity: Any,
    userLat: Double,
    userLng: Double,
    onDismiss: () -> Unit,
    onRequestBooking: (Any) -> Unit,
    onOpenDetails: (Any) -> Unit,
    themeColors: VisualThemePalette,
    onAskAleph: ((Any) -> Unit)? = null,
    onStartNavigation: ((Any) -> Unit)? = null,
    onAddStop: ((Any) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val entityInfo = remember(entity) {
        when (entity) {
            is ProviderEntity -> MapSheetDisplayInfo(
                title = entity.name,
                subtitle = entity.customCategoryName.ifEmpty { entity.specialization.ifEmpty { entity.profession } },
                categoryLabel = "👷 فني صيانة معتمد",
                badgeColor = Color(0xFF10B981),
                rating = entity.rating.toDouble(),
                phone = entity.phone,
                imageUrl = entity.profileImage.ifEmpty { entity.coverImage },
                isAvailable = entity.isAvailable,
                lat = entity.latitude,
                lng = entity.longitude
            )
            is StoreEntity -> {
                val isMedical = entity.sectionId.contains("medical") || entity.categoryId.contains("medical") || entity.name.contains("طبي") || entity.name.contains("صيدلية")
                val isRestaurant = !isMedical && (entity.sectionId.contains("restaurant") || entity.categoryId.contains("restaurant") || entity.name.contains("مطعم") || entity.name.contains("كافيه"))
                MapSheetDisplayInfo(
                    title = entity.name,
                    subtitle = entity.description.take(50).ifEmpty { if (isMedical) "خدمات طبية وصيدلانية" else "محل تجاري معتمد" },
                    categoryLabel = if (isMedical) "🏥 مركز طبي / صيدلية" else if (isRestaurant) "🍔 مطعم / كافيه" else "🏪 متجر معتمد",
                    badgeColor = if (isMedical) Color(0xFFEC4899) else if (isRestaurant) Color(0xFFF59E0B) else Color(0xFF10B981),
                    rating = entity.rating.toDouble(),
                    phone = entity.phone,
                    imageUrl = entity.logoImage.ifEmpty { entity.coverImage },
                    isAvailable = entity.isActive,
                    lat = entity.latitude,
                    lng = entity.longitude
                )
            }
            is PropertyEntity -> MapSheetDisplayInfo(
                title = entity.title,
                subtitle = "${entity.price} ${entity.currency} - ${entity.description.take(40)}",
                categoryLabel = "🏠 عقار معروض",
                badgeColor = Color(0xFF8B5CF6),
                rating = 5.0,
                phone = entity.phone,
                imageUrl = entity.images.firstOrNull() ?: "",
                isAvailable = entity.isActive,
                lat = entity.latitude,
                lng = entity.longitude
            )
            else -> MapSheetDisplayInfo()
        }
    }
    val title = entityInfo.title
    val subtitle = entityInfo.subtitle
    val categoryLabel = entityInfo.categoryLabel
    val badgeColor = entityInfo.badgeColor
    val rating = entityInfo.rating
    val phone = entityInfo.phone
    val imageUrl = entityInfo.imageUrl
    val isAvailable = entityInfo.isAvailable
    val lat = entityInfo.lat
    val lng = entityInfo.lng
    val hasValidCoords = lat != 0.0 && lng != 0.0 && !lat.isNaN() && !lng.isNaN()
    val hasUser = userLat != 0.0 && userLng != 0.0 && !userLat.isNaN() && !userLng.isNaN()
    val distanceMeters = if (hasValidCoords && hasUser)
        MapDistanceCalculator.calculateDistanceMeters(userLat, userLng, lat, lng) else 0.0
    val distanceText = when {
        !hasValidCoords -> "الموقع غير محدد"
        !hasUser -> "فعّل GPS لحساب المسافة"
        else -> MapDistanceCalculator.formatDistance(distanceMeters)
    }
    val etaText = if (hasValidCoords && hasUser) MapDistanceCalculator.computeEta(distanceMeters) else "—"

    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = scheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("map_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Drag Handle
            Box(
                modifier = Modifier
                    .size(36.dp, 4.dp)
                    .clip(CircleShape)
                    .background(scheme.onSurfaceVariant.copy(alpha = 0.35f))
                    .align(Alignment.CenterHorizontally)
            )

            // Header Row: Avatar, Info, Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.surfaceVariant,
                    border = BorderStroke(1.5.dp, badgeColor.copy(alpha = 0.6f)),
                    modifier = Modifier.size(50.dp)
                ) {
                    if (imageUrl.isNotBlank()) {
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = if (entity is ProviderEntity) "👷" else if (entity is StoreEntity) "🏪" else "🏠",
                                fontSize = 22.sp
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeColor.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = categoryLabel,
                                color = badgeColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = if (isAvailable) "متاح 🟢" else "غير متاح 🔴",
                            color = if (isAvailable) scheme.primary else scheme.error,
                            fontSize = 10.sp
                        )
                    }

                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Add Stop / Bookmark Action
                IconButton(
                    onClick = { onAddStop?.invoke(entity) },
                    modifier = Modifier.size(48.dp).testTag("add_stop_btn")
                ) {
                    Icon(
                        Icons.Default.AddLocationAlt,
                        contentDescription = "إضافة محطة",
                        tint = scheme.secondary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Close Button
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp).testTag("close_bottom_sheet_btn")
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "إغلاق",
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Distance & ETA Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceVariant, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Place, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                    Text(
                        text = "المسافة المباشرة: $distanceText",
                        color = scheme.onSurface,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = etaText,
                    color = scheme.primary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (!hasValidCoords) {
                Text(
                    text = "⚠️ لا يمكن الملاحة: موقع هذا المكان غير مسجّل بإحداثيات دقيقة",
                    color = scheme.tertiary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // Multi-Stop Waypoint Button
            OutlinedButton(
                onClick = { onAddStop?.invoke(entity) },
                enabled = hasValidCoords,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, if (hasValidCoords) scheme.secondary else scheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = scheme.surfaceVariant.copy(alpha = 0.55f), contentColor = scheme.secondary),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("add_stop_main_btn")
            ) {
                Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "➕ إضافة هذه الوجهة كمحطة توقف للمسار",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Action Buttons: [بدء الملاحة] + [اتصال] + [حجز]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. [بدء الملاحة]
                Button(
                    onClick = { onStartNavigation?.invoke(entity) },
                    enabled = hasValidCoords,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.primary,
                        contentColor = scheme.onPrimary,
                        disabledContainerColor = scheme.surfaceVariant,
                        disabledContentColor = scheme.onSurfaceVariant
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("start_navigation_btn")
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("بدء الملاحة", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }

                // 2. [اتصال] Call Action
                if (phone.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val clean = phone.filter { it.isDigit() || it == '+' }
                            val ok = clean.isNotEmpty() && com.example.utils.SosDispatcher.safeStart(
                                context, com.example.utils.SosDispatcher.dialIntent(clean)
                            )
                            if (!ok) android.widget.Toast.makeText(context, "تعذر فتح تطبيق الاتصال", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, scheme.secondary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.secondary),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .heightIn(min = 48.dp)
                            .testTag("call_action_btn")
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("اتصال", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }

                // 3. [حجز] Booking Action
                val bookingBtnText = when (entity) {
                    is ProviderEntity -> "حجز"
                    is StoreEntity -> {
                        val isMedical = entity.sectionId.contains("medical") || entity.categoryId.contains("medical") || entity.name.contains("طبي")
                        val isRestaurant = entity.sectionId.contains("restaurant") || entity.categoryId.contains("restaurant") || entity.name.contains("مطعم")
                        when {
                            isMedical -> "موعد"
                            isRestaurant -> "طاولة"
                            else -> "طلب"
                        }
                    }
                    is PropertyEntity -> "معاينة"
                    else -> "حجز"
                }

                Button(
                    onClick = { onRequestBooking(entity) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.surfaceVariant,
                        contentColor = scheme.onSurface
                    ),
                    border = BorderStroke(1.dp, scheme.outlineVariant),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(min = 48.dp)
                        .testTag("book_entity_btn")
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(bookingBtnText, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private data class MapSheetDisplayInfo(
    val title: String = "",
    val subtitle: String = "",
    val categoryLabel: String = "",
    val badgeColor: Color = Color(0xFF10B981),
    val rating: Double = 5.0,
    val phone: String = "",
    val imageUrl: String = "",
    val isAvailable: Boolean = true,
    val lat: Double = 0.0,
    val lng: Double = 0.0
)
