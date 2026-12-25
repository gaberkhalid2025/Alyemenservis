package com.example.ui.screens.entities

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RatingEntity
import com.example.data.StoreEntity
import com.example.ui.*
import com.example.utils.VisualThemePalette

@Composable
internal fun OwnerDashboardBannerCard(
    liveStore: StoreEntity?,
    entityType: ProfileEntityType,
    themeColors: VisualThemePalette,
    onOpenDashboard: (String) -> Unit,
    onPreviewAsCustomer: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, themeColors.accent)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "👑 مرحباً بك يا صاحب المنشأة / الفني!",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = themeColors.accent
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val isMallStore = liveStore != null && (
                            liveStore.sectionId.contains("mall", ignoreCase = true) ||
                                liveStore.name.contains("مول") ||
                                liveStore.categoryId.contains("مول")
                            )
                        val destination = when {
                            isMallStore -> "MALL_DASHBOARD"
                            entityType == ProfileEntityType.TECHNICIAN -> "TECHNICIAN_DASHBOARD"
                            entityType == ProfileEntityType.STORE -> "STORE_DASHBOARD"
                            entityType == ProfileEntityType.RESTAURANT -> "RESTAURANT_DASHBOARD"
                            entityType == ProfileEntityType.MEDICAL -> "MEDICAL_DASHBOARD"
                            entityType == ProfileEntityType.REAL_ESTATE -> "PROPERTY_DASHBOARD"
                            entityType == ProfileEntityType.JOB -> "JOB_POSTER_DASHBOARD"
                            else -> "TECHNICIAN_DASHBOARD"
                        }
                        onOpenDashboard(destination)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1.3f)
                ) {
                    Text(
                        text = "لوحة التحكم ⚙️",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
                OutlinedButton(
                    onClick = onPreviewAsCustomer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, themeColors.accent),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "معاينة كعميل 👁️",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.accent
                    )
                }
            }
        }
    }
}

@Composable
internal fun ProfileRatingDialog(
    entityId: String,
    entityName: String,
    entityType: ProfileEntityType,
    currentUserId: String,
    currentUserName: String,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var ratingStars by remember { mutableIntStateOf(5) }
    var reviewComment by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = themeColors.surface,
        titleContentColor = themeColors.textPrimary,
        title = {
            Text("تقييم $entityName ⭐", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    (1..5).forEach { star ->
                        IconButton(onClick = { ratingStars = star }) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "$star نجوم",
                                tint = if (star <= ratingStars) Color(0xFFFFD700) else themeColors.textSecondary.copy(alpha = 0.4f),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = reviewComment,
                    onValueChange = { reviewComment = it },
                    label = { Text("اكتب رأيك وتجربتك (اختياري)", color = themeColors.textSecondary) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ratingObj = RatingEntity(
                        id = com.example.utils.EntityIdGenerator.generate("REV"),
                        targetId = entityId,
                        targetType = entityType.name,
                        userId = currentUserId.ifBlank { "guest" },
                        userName = currentUserName.ifBlank { "عميل" },
                        rating = ratingStars.toFloat(),
                        comment = reviewComment.trim(),
                        timestamp = System.currentTimeMillis()
                    )
                    viewModel.adminViewModel.submitRating(ratingObj) {
                        Toast.makeText(context, "شكراً لك! تم حفظ تقييمك بنجاح ✅", Toast.LENGTH_SHORT).show()
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
            ) {
                Text("إرسال التقييم ⭐", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = themeColors.textSecondary, maxLines = 1, softWrap = false)
            }
        }
    )
}
