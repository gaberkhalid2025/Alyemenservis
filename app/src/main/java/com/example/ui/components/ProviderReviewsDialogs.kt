package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ProviderEntity
import com.example.data.RatingEntity
import com.example.ui.MainViewModel
import com.example.ui.addRating
import com.example.utils.VisualThemePalette
import com.example.utils.getStarsString

@Composable
internal fun AddReviewForm(
    providerId: String,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onSubmitted: () -> Unit
) {
    val context = LocalContext.current
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserName by viewModel.currentUserName.collectAsStateWithLifecycle()
    var ratingStars by remember { mutableStateOf(5) }
    var commentText by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }

    Surface(
        color = themeColors.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("تقييمك لمقدم الخدمة:", fontSize = 11.5.sp, color = themeColors.textPrimary, fontWeight = FontWeight.Bold)

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                (1..5).forEach { star ->
                    IconButton(
                        onClick = { ratingStars = star },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Text(if (star <= ratingStars) "⭐" else "☆", fontSize = 18.sp)
                    }
                }
            }

            OutlinedTextField(
                value = commentText,
                onValueChange = { commentText = it },
                placeholder = { Text("اكتب تجربتك أو رأيك هنا...", fontSize = 11.sp, color = Color.Gray) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = themeColors.textPrimary,
                    unfocusedTextColor = themeColors.textPrimary,
                    focusedBorderColor = themeColors.accent,
                    unfocusedBorderColor = Color.DarkGray
                ),
                maxLines = 2
            )

            Button(
                onClick = {
                    val cleanUid = currentUserId.trim()
                    if (cleanUid.isBlank() ||
                        cleanUid.equals("guest", ignoreCase = true) ||
                        cleanUid.startsWith("guest_", ignoreCase = true) ||
                        cleanUid.startsWith("usr_guest_", ignoreCase = true)
                    ) {
                        Toast.makeText(context, "يرجى تسجيل الدخول أولاً لإرسال تقييمك", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (commentText.trim().isBlank()) {
                        Toast.makeText(context, "يرجى كتابة تعليقك أولاً", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    isSending = true
                    val r = RatingEntity(
                        id = com.example.utils.EntityIdGenerator.generateReviewId(),
                        targetId = providerId,
                        targetType = "PROVIDER",
                        userId = cleanUid,
                        rating = ratingStars.toFloat(),
                        comment = commentText.trim(),
                        userName = currentUserName.ifBlank { "عميل تطبيق دليل اليمن" },
                        timestamp = System.currentTimeMillis()
                    )
                    viewModel.addRating(r)
                    isSending = false
                    onSubmitted()
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = !isSending,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("إرسال التقييم 🚀", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ProviderReviewsListDialog(
    provider: ProviderEntity,
    themeColors: VisualThemePalette,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserName by viewModel.currentUserName.collectAsStateWithLifecycle()
    val allRatingsState = viewModel.ratings.collectAsStateWithLifecycle()
    val providerRatings = remember(allRatingsState.value, provider.id) {
        allRatingsState.value.filter { it.targetId == provider.id }
    }

    var selectedRating by remember { mutableStateOf(5) }
    var reviewComment by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.padding(12.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("💬 الآراء والتجارب لـ ${provider.name}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                val ratingDisplay = if (provider.rating <= 0f && providerRatings.isEmpty() && provider.numReviews == 0) {
                    "جديد ✨ (بانتظار أول تقييم)"
                } else {
                    "${String.format(java.util.Locale.US, "%.1f", provider.rating)} / 5.0 (إجمالي ${maxOf(providerRatings.size, provider.numReviews)} رأي وتجربة)"
                }
                Text("التقييم العام: $ratingDisplay", fontSize = 11.sp, color = Color.LightGray)

                if (providerRatings.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("📝 لا توجد آراء أو تجارب مسجلة حالياً.", fontSize = 11.5.sp, color = Color.LightGray, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("كن أول من يشارك رأيه وتجربته مع هذا المقدم!", fontSize = 10.5.sp, color = themeColors.accent)
                        }
                    }
                } else {
                    providerRatings.forEach { rev ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (rev.userName.isNotBlank()) rev.userName else "عميل مجهول",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = themeColors.accent
                                    )
                                    Text(getStarsString(rev.rating), color = Color.Yellow, fontSize = 11.sp)
                                }
                                if (rev.comment.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(rev.comment, fontSize = 11.sp, color = Color.White)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color.DarkGray, modifier = Modifier.padding(vertical = 4.dp))

                Text("✍️ إضافة رأيك وتجربتك:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (1..5).forEach { star ->
                        IconButton(
                            onClick = { selectedRating = star },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Text(
                                text = if (star <= selectedRating) "⭐" else "☆",
                                fontSize = 18.sp
                            )
                        }
                    }
                    Text("($selectedRating / 5)", fontSize = 11.sp, color = Color.Yellow, fontWeight = FontWeight.Bold)
                }

                OutlinedTextField(
                    value = reviewComment,
                    onValueChange = { reviewComment = it },
                    placeholder = { Text("اكتب رأيك وتجربتك بالتفصيل هنا...", fontSize = 11.sp, color = Color.Gray) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary,
                        focusedBorderColor = themeColors.accent,
                        unfocusedBorderColor = Color.Gray
                    ),
                    maxLines = 3
                )

                Button(
                    onClick = {
                        val cleanUid = currentUserId.trim()
                        if (cleanUid.isBlank() ||
                            cleanUid.equals("guest", ignoreCase = true) ||
                            cleanUid.startsWith("guest_", ignoreCase = true) ||
                            cleanUid.startsWith("usr_guest_", ignoreCase = true)
                        ) {
                            Toast.makeText(context, "يرجى تسجيل الدخول أولاً لإرسال تقييمك", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (reviewComment.trim().isBlank()) {
                            Toast.makeText(context, "يرجى كتابة ملاحظتك أو تجربتك أولاً", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        isSubmitting = true
                        val newRating = RatingEntity(
                            id = com.example.utils.EntityIdGenerator.generateReviewId(),
                            targetId = provider.id,
                            targetType = "PROVIDER",
                            userId = cleanUid,
                            rating = selectedRating.toFloat(),
                            comment = reviewComment.trim(),
                            userName = currentUserName.ifBlank { "عميل تطبيق دليل اليمن" },
                            timestamp = System.currentTimeMillis()
                        )
                        viewModel.addRating(newRating)
                        reviewComment = ""
                        isSubmitting = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("إرسال الرأي والتجربة 🚀", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("إغلاق ❌", color = Color.White, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun GenericEntityReviewsDialog(
    title: String,
    rating: Float,
    numReviews: Int,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.padding(16.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("💬 الآراء والتجارب لـ $title", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                val genericRating = if (rating <= 0f && numReviews == 0) {
                    "جديد ✨ (بانتظار أول تقييم)"
                } else {
                    "${String.format(java.util.Locale.US, "%.1f", rating)} / 5.0 (إجمالي $numReviews تقييم)"
                }
                Text("التقييم العام: $genericRating", fontSize = 10.5.sp, color = Color.LightGray)

                Card(
                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("📝 لا توجد آراء أو تجارب مسجلة حالياً لهذا القسم.", fontSize = 11.sp, color = Color.LightGray)
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("إغلاق ❌", color = Color.White, fontSize = 11.sp)
                }
            }
        }
    }
}
