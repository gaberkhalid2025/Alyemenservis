package com.example.ui.components

import androidx.compose.material.icons.automirrored.filled.Send

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Context
import com.example.ui.*
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ProviderEntity
import com.example.data.RatingEntity
import com.example.ui.MainViewModel
import com.example.utils.VisualThemePalette
import com.example.utils.getStarsString
import com.example.utils.safeStartActivity

@Composable
fun ProviderDetailsDialog(
    provider: ProviderEntity,
    themeColors: VisualThemePalette,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onChatOpen: ((String) -> Unit)? = null,
    onBookClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val detailProfessionText = provider.profession.ifEmpty { "صيانة فنية شاملة وخدمات" }
    val detailSpecializationText = provider.specialization.ifEmpty { "جميع أعمال وتطبيقات الصيانة المعتمدة" }
    val isVerified = provider.isVerified || provider.subscriptionStatus == "APPROVED"

    val coverImg = provider.coverImage.ifBlank { "" }
    val avatarImg = provider.profileImage.ifBlank { "" }
    val workPhotos = provider.portfolioImages.ifEmpty { provider.workPhotosBase64 }

    var selectedPreviewImage by remember { mutableStateOf<String?>(null) }
    var showReviewSection by remember { mutableStateOf(false) }

    val allRatingsState = viewModel.ratings.collectAsStateWithLifecycle()
    val providerRatings = remember(allRatingsState.value, provider.id) {
        allRatingsState.value.filter { it.targetId == provider.id }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = themeColors.background
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Top App Bar
                Surface(
                    color = themeColors.surface,
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = themeColors.textPrimary)
                        }

                        Text(
                            text = "الملف التعريفي لمقدم الخدمة",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.textPrimary
                        )

                        IconButton(
                            onClick = {
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, "تعرّف على مقدم الخدمة ${provider.name} (${provider.profession}) عبر تطبيق دليل اليمن!\nهاتف: ${provider.phone}")
                                    type = "text/plain"
                                }
                                context.safeStartActivity(
                                    Intent.createChooser(sendIntent, "مشاركة بيانات مقدم الخدمة"),
                                    "تعذر فتح قائمة المشاركة"
                                )
                            }
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share", tint = themeColors.accent)
                        }
                    }
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    // 1. Cover Photo Hero Banner (Full Screen Width)
                    val scheme = MaterialTheme.colorScheme
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .background(scheme.surfaceVariant)
                    ) {
                        if (coverImg.isNotBlank()) {
                            SmartAsyncImage(
                                model = coverImg,
                                contentDescription = "Cover Image",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { selectedPreviewImage = coverImg }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(scheme.surfaceVariant, scheme.surface, scheme.primaryContainer.copy(alpha = 0.5f))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("🛠️", fontSize = 42.sp)
                                    Text("دليل اليمن للخدمات المعتمدة", color = scheme.onSurfaceVariant, fontSize = 12.sp)
                                }
                            }
                        }

                        // Gradient overlay for smooth transition
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color(0x99000000), themeColors.background),
                                        startY = 60f
                                    )
                                )
                        )

                        // Top Badges
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (provider.isVip) {
                                Surface(
                                    color = scheme.primary,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        "👑 فني معتمد VIP",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = scheme.onPrimary
                                    )
                                }
                            } else if (isVerified) {
                                Surface(
                                    color = scheme.tertiary,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        "موثق ومعتمد ✓",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = scheme.onTertiary
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }

                            Surface(
                                color = Color.Black.copy(alpha = 0.75f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFFFFD700).copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (provider.rating <= 0f && providerRatings.isEmpty() && provider.numReviews == 0) {
                                            "جديد ✨"
                                        } else {
                                            "${String.format(java.util.Locale.US, "%.1f", provider.rating)} (${maxOf(providerRatings.size, provider.numReviews)} تقييم)"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    // 2. Profile Avatar & Basic Information Section
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            // Large Circular Profile Avatar
                            Box(
                                modifier = Modifier
                                    .offset(y = (-35).dp)
                                    .size(80.dp)
                                    .clip(CircleShape)
                                    .background(scheme.surface)
                                    .border(3.dp, scheme.primary, CircleShape)
                                    .clickable {
                                        if (avatarImg.isNotBlank()) selectedPreviewImage = avatarImg
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (avatarImg.isNotBlank()) {
                                    SmartAsyncImage(
                                        model = avatarImg,
                                        contentDescription = provider.name,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text("👤", fontSize = 36.sp)
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(bottom = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = provider.name,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = scheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isVerified) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("✔️", fontSize = 13.sp, color = scheme.primary)
                                    }
                                }

                                Text(
                                    text = detailProfessionText,
                                    fontSize = 12.5.sp,
                                    color = scheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Text(
                                    text = if (provider.isAvailable) "🟢 متاح للعمل الفوري" else "🔴 مشغول حالياً",
                                    fontSize = 11.sp,
                                    color = if (provider.isAvailable) scheme.tertiary else scheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // 3. Quick Action Buttons Row (Chat, Call, Book)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = (-15).dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Direct Chat Button (إصلاح التوجيه لمقدم الخدمة مباشرة بدلاً من الدعم الفني)
                            Button(
                                onClick = {
                                    onDismiss()
                                    if (onChatOpen != null) {
                                        onChatOpen(provider.id.ifBlank { provider.phone })
                                    } else {
                                        viewModel.openDirectChat(
                                            targetUserId = provider.id.ifBlank { provider.phone },
                                            targetUserName = provider.name,
                                            targetUserPhoto = provider.profileImage,
                                            relatedEntityId = provider.id,
                                            relatedEntityType = "PROVIDER"
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = scheme.primaryContainer,
                                    contentColor = scheme.onPrimaryContainer
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("محادثة فورية 💬", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }

                            // Direct Phone Call Button
                            Button(
                                onClick = {
                                    context.safeStartActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${provider.phone}")),
                                        "تعذر فتح الهاتف"
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = scheme.tertiary,
                                    contentColor = scheme.onTertiary
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp)
                            ) {
                                Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("اتصال 📞", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }

                            // Instant Booking Button
                            Button(
                                onClick = {
                                    onDismiss()
                                    onBookClick?.invoke()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = scheme.primary,
                                    contentColor = scheme.onPrimary
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp)
                            ) {
                                Text("حجز موعد 📅", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // 4. Details Information Card
                        Card(
                            colors = CardDefaults.cardColors(containerColor = scheme.surface),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, scheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "📋 البيانات الرسمية والتخصص",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.primary
                                )

                                DetailRowItem(icon = Icons.Default.Person, label = "الاسم الكامل:", value = provider.name)
                                DetailRowItem(icon = Icons.Default.Build, label = "المهنة:", value = detailProfessionText)
                                DetailRowItem(icon = Icons.Default.CheckCircle, label = "التخصص الدقيق:", value = detailSpecializationText)
                                DetailRowItem(
                                    icon = Icons.Default.LocationOn,
                                    label = "المنطقة والحي:",
                                    value = "${provider.area} - ${provider.localNeighborhood.ifBlank { "المركز الرئيسي" }}"
                                )
                                if (com.example.utils.LandmarkAddress.isValid(provider.latitude, provider.longitude)) {
                                    FilledTonalButton(
                                        onClick = {
                                            onDismiss()
                                            viewModel.openInAppMap(provider.latitude, provider.longitude, provider.name, startNavigation = false)
                                        },
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = scheme.secondaryContainer,
                                            contentColor = scheme.onSecondaryContainer
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.LocationOn, contentDescription = "عرض على الخريطة", modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("عرض الموقع على الخريطة", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                DetailRowItem(icon = Icons.Default.Phone, label = "رقم الهاتف المعتمد:", value = provider.phone)
                                DetailRowItem(
                                    icon = Icons.Default.ShoppingCart,
                                    label = "سعر المعاينة المبدئي:",
                                    value = "${provider.previewPrice.toInt()} ريال يمني تقريباً"
                                )
                                DetailRowItem(
                                    icon = Icons.Default.Star,
                                    label = "النقاط المهنية التراكمية:",
                                    value = "${provider.points} نقطة ثقة"
                                )
                            }
                        }

                        ProviderPortfolioAndReviewsSections(
                            providerId = provider.id,
                            workPhotos = workPhotos,
                            providerRatings = providerRatings,
                            showReviewSection = showReviewSection,
                            onToggleReviewSection = { showReviewSection = !showReviewSection },
                            onHideReviewSection = { showReviewSection = false },
                            onSelectPreviewImage = { selectedPreviewImage = it },
                            themeColors = themeColors,
                            viewModel = viewModel
                        )

                        // Full Close Button
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = scheme.surfaceVariant,
                                contentColor = scheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("رجوع للقائمة 🔙", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    selectedPreviewImage?.let { previewImg ->
        FullscreenPhotoPreviewDialog(
            imageModel = previewImg,
            onDismiss = { selectedPreviewImage = null }
        )
    }
}
