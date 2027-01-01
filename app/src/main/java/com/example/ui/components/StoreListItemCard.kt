package com.example.ui.components

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StoreEntity
import com.example.ui.*
import com.example.ui.categories.AppCategoryTaxonomy
import com.example.ui.theme.StatusInfoStrong
import com.example.ui.theme.StatusRatingBg
import com.example.ui.theme.StatusRatingFg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.utils.ChatTypeResolver
import com.example.utils.VisualThemePalette
import com.example.utils.safeStartActivity
import java.util.Locale

/**
 * 🌟 Master Blueprint: بطاقة المتجر والمطعم والمركز التجاري
 * مصممة وفق أحدث معايير المتاجر العالمية:
 * - زوايا مستديرة 16dp، ظلال ناعمة وتأثير عمق طبقي
 * - غلاف بنسبة 16:9 مع شارات ذكية (مفتوح الآن/مغلق، وتقييم ذهبي)
 * - شعار عائم بإطار أبيض ناصع
 * - شريط ذكي للمسافة وساعات الدوام بصيغة عربية صحيحة RTL
 * - أزرار إجراء مباشر واسعة بنصوص واضحة غير قابلة للقطع
 */
@Composable
fun StoreListItemCard(
    store: StoreEntity,
    themeColors: VisualThemePalette,
    onClick: () -> Unit,
    viewModel: MainViewModel,
    onChatClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isVip = store.isVip
    val isVerified = store.isVerified
    val isOpen = store.isActive && store.isOpen

    val hoursFormatted = remember(store.workingHours) {
        AppCategoryTaxonomy.formatArabicWorkingHours(store.workingHours)
    }

    val userLat by viewModel.userLatitude.collectAsStateWithLifecycle()
    val userLon by viewModel.userLongitude.collectAsStateWithLifecycle()

    // حساب المسافة بأمان فقط عند توفر إحداثيات صحيحة للطرفين
    val hasStoreCoords = remember(store.latitude, store.longitude) {
        com.example.utils.LandmarkAddress.isValid(store.latitude, store.longitude)
    }
    val isEn = isEnglish()
    val kmUnit = trText("كم", "km", isEn)
    val distanceLabel = remember(store.latitude, store.longitude, userLat, userLon, kmUnit) {
        try {
            if (com.example.utils.LandmarkAddress.isValid(store.latitude, store.longitude) &&
                com.example.utils.LandmarkAddress.isValid(userLat, userLon)
            ) {
                val meters = com.example.utils.calculateDistanceInMeters(userLat, userLon, store.latitude, store.longitude)
                val km = meters / 1000.0
                String.format(Locale.US, "%.1f %s", km, kmUnit)
            } else {
                com.example.domain.YemenCities.getCityNameById(store.cityId)
            }
        } catch (_: Exception) {
            com.example.domain.YemenCities.getCityNameById(store.cityId)
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = themeColors.surface,
        shadowElevation = if (isVip) 6.dp else 3.dp,
        border = BorderStroke(
            width = if (isVip) 1.2.dp else 0.8.dp,
            color = if (isVip) StatusWarning else themeColors.border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_card_${store.id}")
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {

            // 1. شريط الغلاف العلوي (نسبة 16:9 مع صور واضحة وشارات عائمة)
            StoreCardCoverHeader(store = store, isOpen = isOpen)

            // 2. المحتوى السفلي للبطاقة
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                // صف الشعار والعناوين (الشعار يطفو في إطار أبيض ناصع)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .shadow(3.dp, CircleShape)
                            .clip(CircleShape)
                            .background(themeColors.surface)
                            .border(1.5.dp, themeColors.border, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (store.logoImage.isNotBlank()) {
                            SmartAsyncImage(
                                model = store.logoImage,
                                contentDescription = store.name,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Storefront,
                                contentDescription = null,
                                tint = themeColors.accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = store.name,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isVip) {
                                Surface(
                                    color = StatusRatingBg,
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(0.5.dp, StatusWarning)
                                ) {
                                    Text(
                                        text = "VIP ⭐",
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StatusRatingFg,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (isVerified) {
                                Surface(
                                    color = StatusSuccess.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(0.5.dp, StatusSuccess)
                                ) {
                                    Text(
                                        text = tr("موثق ✓", "Verified ✓"),
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StatusSuccess,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        val subCategoryOrDesc = store.description.ifBlank {
                            when (store.sectionId.lowercase()) {
                                "restaurants" -> tr("مطعم وكافيه معتمد", "Verified restaurant & cafe")
                                "medical" -> tr("مركز طبي / عيادة معتمدة", "Verified medical center / clinic")
                                else -> tr("متجر تجاري معتمد", "Verified store")
                            }
                        }
                        Text(
                            text = subCategoryOrDesc,
                            fontSize = 10.5.sp,
                            color = themeColors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 3. شريط المعلومات الذكي (المسافة بالكيلومتر + ساعات العمل)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(themeColors.secondary.copy(alpha = 0.45f))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (hasStoreCoords) {
                                    Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            viewModel.openInAppMap(store.latitude, store.longitude, store.name, startNavigation = false)
                                        }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = StatusInfoStrong,
                            modifier = Modifier.size(13.dp)
                        )
                        val locationString = listOfNotNull(
                            store.localNeighborhood.takeIf { it.isNotBlank() },
                            distanceLabel
                        ).joinToString(" • ")
                        Text(
                            text = locationString,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = themeColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = StatusWarning,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = hoursFormatted,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = themeColors.textSecondary,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 4. شريط الإجراء المباشر: أزرار واسعة تظهر بكامل حروفها بدون أي بتر أو اختصار
                StoreCardActionButtons(
                    store = store,
                    viewModel = viewModel,
                    onClick = onClick,
                    onChatClick = onChatClick
                )
            }
        }
    }
}
