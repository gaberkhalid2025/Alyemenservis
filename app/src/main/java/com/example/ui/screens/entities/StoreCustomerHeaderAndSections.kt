package com.example.ui.screens.entities

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RatingEntity
import com.example.data.SpecialOfferEntity
import com.example.data.StoreEntity
import com.example.domain.entities.DoctorItem
import com.example.ui.AppScreens
import com.example.ui.MainViewModel
import com.example.ui.components.SmartAsyncImage
import com.example.ui.navigateToScreen
import com.example.ui.theme.OnColorLight
import com.example.ui.theme.StatusAccentPurple
import com.example.ui.theme.StatusChipDarkContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoStrong
import com.example.ui.theme.StatusOrange
import com.example.ui.theme.StatusRatingBg
import com.example.ui.theme.StatusRatingFg
import com.example.ui.theme.StatusSelectedGreenContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.isEnglish
import com.example.ui.toggleFavorite
import com.example.ui.tr
import com.example.ui.trText
import com.example.utils.ChatTypeResolver
import com.example.utils.VisualThemePalette
import com.example.utils.safeStartActivity
import java.util.Locale

@Composable
internal fun StoreHeroBanner(
    store: StoreEntity,
    isMedical: Boolean,
    isRestaurant: Boolean,
    isFav: Boolean,
    viewModel: MainViewModel,
    onBackClick: () -> Unit,
    onReportClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .background(androidx.compose.material3.MaterialTheme.colorScheme.surface)
    ) {
        val bannerUrl = store.coverImage.ifBlank { store.logoImage }
        if (bannerUrl.isNotBlank()) {
            SmartAsyncImage(
                model = bannerUrl,
                contentDescription = store.name,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            when {
                                isMedical -> listOf(StatusChipDarkContainer, StatusSelectedGreenContainer)
                                isRestaurant -> listOf(StatusChipDarkContainer, StatusOrange)
                                else -> listOf(StatusChipDarkContainer, StatusInfoStrong)
                            }
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = store.name,
                    color = OnColorLight.copy(alpha = 0.92f),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.55f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.45f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBackClick,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.6f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("←", color = OnColorLight, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = { viewModel.toggleFavorite(store.id) },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = tr("المفضلة", "Favorite"),
                            tint = if (isFav) StatusError else OnColorLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    onClick = {
                        val shareText = trText(
                            "تفضل بزيارة ${store.name} على منصة دليل خدمات اليمن 🇾🇪\nالعنوان: ${store.localNeighborhood}\nالهاتف: ${store.phone}",
                            "Visit ${store.name} on Al-Yemen Services 🇾🇪\nAddress: ${store.localNeighborhood}\nPhone: ${store.phone}",
                            isEn
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.safeStartActivity(
                            Intent.createChooser(intent, trText("مشاركة", "Share", isEn)),
                            trText("تعذر فتح قائمة المشاركة", "Could not open share menu", isEn)
                        )
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = tr("مشاركة", "Share"),
                            tint = OnColorLight,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (onReportClick != null) {
                    Surface(
                        onClick = onReportClick,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.6f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = tr("إبلاغ عن مخالفة", "Report issue"),
                                tint = StatusWarning,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StoreInfoAndActionsCard(
    store: StoreEntity,
    isMedical: Boolean,
    isRestaurant: Boolean,
    isMall: Boolean,
    storeReviews: List<RatingEntity>,
    currentUserId: String,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onOpenRatingDialog: () -> Unit,
    onRequireGuestRegistration: () -> Unit
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = BorderStroke(1.dp, themeColors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = store.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (store.isVerified || store.isActive) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = tr("موثق رسميًا", "Verified"),
                                tint = StatusSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (isMall) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = StatusAccentPurple.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(0.6.dp, StatusAccentPurple)
                            ) {
                                Text(
                                    text = tr("🏬 مول / مركز تجاري", "🏬 Mall / Center"),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusAccentPurple,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = store.description.ifBlank {
                            when {
                                isMedical -> tr("مركز طبي / عيادة معتمدة", "Verified medical center / clinic")
                                isRestaurant -> tr("مطعم وكافيه معتمد", "Verified restaurant & cafe")
                                else -> tr("منشأة معتمدة لتقديم أرقى المنتجات والخدمات", "Verified business offering quality products & services")
                            }
                        },
                        fontSize = 11.5.sp,
                        color = themeColors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = StatusRatingBg,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.6.dp, StatusWarning),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onOpenRatingDialog() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(13.dp))
                        val reviewTotal = maxOf(store.numReviews, storeReviews.size)
                        Text(
                            text = if (store.rating <= 0f && reviewTotal == 0) tr("جديد ✨", "New ✨") else String.format(Locale.US, "%.1f", store.rating),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = StatusRatingFg
                        )
                        if (reviewTotal > 0) {
                            Text("($reviewTotal)", fontSize = 9.5.sp, color = StatusRatingFg)
                        }
                    }
                }
            }

            HorizontalDivider(color = themeColors.border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val addressText = store.localNeighborhood.ifBlank { store.cityId.ifBlank { tr("اليمن", "Yemen") } }
                Text(
                    text = "📍 $addressText",
                    fontSize = 11.5.sp,
                    color = themeColors.textSecondary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Surface(
                    onClick = {
                        viewModel.selectedStore = store
                        viewModel.selectedProvider = null
                        viewModel.selectedProperty = null
                        viewModel.selectedJob = null
                        viewModel.navigateToScreen(AppScreens.MAP_VIEW)
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = StatusInfoStrong.copy(alpha = 0.15f),
                    border = BorderStroke(0.6.dp, StatusInfo),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Map, contentDescription = null, tint = StatusInfo, modifier = Modifier.size(14.dp))
                        Text(tr("الخريطة 🧭", "Map 🧭"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StatusInfo)
                    }
                }
            }

            // Action Buttons Row (Chat + Call + Book Appointment for Medical)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (com.example.utils.AuthSessionHelper.isGuestUserId(currentUserId)) {
                            onRequireGuestRegistration()
                        } else {
                            viewModel.openDirectChat(
                                targetUserId = store.id,
                                targetUserName = store.name,
                                targetUserPhoto = store.logoImage,
                                relatedEntityId = store.id,
                                relatedEntityType = ChatTypeResolver.forStore(
                                    store.sectionId,
                                    store.categoryId,
                                    store.name
                                )
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text(tr("محادثة 💬", "Chat 💬"), color = themeColors.scheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                if (store.phone.isNotBlank()) {
                    Button(
                        onClick = {
                            context.safeStartActivity(
                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${store.phone}")),
                                trText("تعذر فتح تطبيق الاتصال", "Could not open dialer", isEn)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(tr("اتصال 📞", "Call 📞"), color = OnColorLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                if (isMedical) {
                    Button(
                        onClick = {
                            viewModel.selectedStore = store
                            viewModel.navigateToScreen(AppScreens.CREATE_BOOKING)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.2f).heightIn(min = 48.dp)
                    ) {
                        Text(tr("حجز موعد 🩺", "Book 🩺"), color = OnColorLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
