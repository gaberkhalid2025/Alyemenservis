package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.RatingEntity
import com.example.ui.MainViewModel
import com.example.utils.VisualThemePalette
import com.example.utils.getStarsString

@Composable
internal fun DetailRowItem(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, fontSize = 11.5.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, fontSize = 11.5.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
    }
}

@Composable
internal fun ProviderPortfolioAndReviewsSections(
    providerId: String,
    workPhotos: List<String>,
    providerRatings: List<RatingEntity>,
    showReviewSection: Boolean,
    onToggleReviewSection: () -> Unit,
    onHideReviewSection: () -> Unit,
    onSelectPreviewImage: (String) -> Unit,
    themeColors: VisualThemePalette,
    viewModel: MainViewModel
) {
    // 5. Portfolio & Work Photos Gallery
    if (workPhotos.isNotEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🖼️ معرض صور الأعمال والمشاريع السابقة (${workPhotos.size})",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.accent
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(workPhotos) { photo ->
                        Box(
                            modifier = Modifier
                                .size(110.dp, 85.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(themeColors.surface)
                                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                .clickable { onSelectPreviewImage(photo) }
                        ) {
                            SmartAsyncImage(
                                model = photo,
                                contentDescription = "Work photo",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }

    // 6. Reviews Section & Experience Ratings
    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "💬 آراء وتجارب العملاء (${providerRatings.size})",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.accent
                )
                TextButton(onClick = onToggleReviewSection) {
                    Text(if (showReviewSection) "إخفاء التقييم ✕" else "إضافة تقييمك ✍️", fontSize = 11.5.sp, color = themeColors.accent)
                }
            }

            if (showReviewSection) {
                AddReviewForm(
                    providerId = providerId,
                    viewModel = viewModel,
                    themeColors = themeColors,
                    onSubmitted = onHideReviewSection
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (providerRatings.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "لا توجد تقييمات مكتوبة حتى الآن، شارك أول تجربة!",
                        fontSize = 11.5.sp,
                        color = themeColors.textSecondary
                    )
                }
            } else {
                providerRatings.take(4).forEach { rev ->
                    Surface(
                        color = themeColors.surface,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = rev.userName.ifBlank { "عميل موثوق" },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = themeColors.accent
                                )
                                Text(getStarsString(rev.rating), color = Color.Yellow, fontSize = 11.sp)
                            }
                            if (rev.comment.isNotBlank()) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(rev.comment, fontSize = 11.sp, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FullscreenPhotoPreviewDialog(
    imageModel: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.95f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            SmartAsyncImage(
                model = imageModel,
                contentDescription = "Full photo preview",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(12.dp))
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
    }
}
