package com.example

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.example.utils.*
import com.example.ui.*

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.*
import com.example.ui.*
import com.example.ui.MainViewModel
import com.example.ui.theme.*
import com.example.utils.*

// --------------------------------------------------------
// PROPERTY DETAILS DIALOG
// --------------------------------------------------------
@Composable
fun PropertyDetailsDialog(
    property: PropertyEntity,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val ratings by viewModel.ratings.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserName by viewModel.currentUserName.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isEn = isEnglish()

    val propReviews = remember(ratings) { ratings.filter { it.targetId == property.id && it.targetType == "PROPERTY" && it.isApproved } }

    var userRatingInput by remember { mutableStateOf(5f) }
    var userCommentInput by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = themeColors.background,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // Photo Gallery/Cover
                val hasImages = property.images.isNotEmpty()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (hasImages) 150.dp else 90.dp)
                        .background(themeColors.primary.copy(alpha = 0.15f))
                ) {
                    if (!hasImages) {
                        Text("🏠 ${property.title}", modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp), color = themeColors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Text(tr("📸 معرض صور العقار التفصيلية", "📸 Property Photo Gallery"), modifier = Modifier.align(Alignment.Center), color = themeColors.textSecondary, fontSize = 12.sp)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(48.dp)
                            .background(StatusChipDarkContainer.copy(alpha = 0.72f), CircleShape)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = tr("إغلاق", "Close"), tint = OnColorLight)
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .background(if (property.type == "rent") StatusSky else StatusSuccessGreen, RoundedCornerShape(bottomEnd = 8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (property.type == "rent") tr("للإيجار", "For Rent") else tr("للبيع", "For Sale"),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnColorLight
                        )
                    }
                }

                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()
                    var showEditDialog by remember { mutableStateOf(false) }

                    if (AdminSecurityManager.isStaffRole(adminRole)) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StatusErrorDark.copy(alpha = 0.2f)),
                            border = BorderStroke(1.dp, StatusError),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(tr("🛠️ لوحة تحكم الإدارة الفورية لهذا العقار:", "🛠️ Admin Quick Control for Property:"), color = themeColors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { showEditDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(tr("📝 تعديل البيانات", "📝 Edit Details"), color = OnColorLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.deleteProperty(property.id)
                                            onDismiss()
                                            Toast.makeText(
                                                context,
                                                trText("🗑️ تم حذف وحظر العقار من النظام بنجاح!", "🗑️ Property deleted and blocked successfully!", isEn),
                                                Toast.LENGTH_LONG
                                            ).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(tr("🗑️ حذف وحظر", "🗑️ Delete & Block"), color = OnColorLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    if (showEditDialog) {
                        PropertyCreateEditDialog(
                            property = property,
                            viewModel = viewModel,
                            themeColors = themeColors,
                            onDismiss = { showEditDialog = false }
                        )
                    }

                    Text(property.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(tr("السعر المطلوب المالي:", "Asking Price:"), fontSize = 9.sp, color = themeColors.textSecondary)
                            Text("${property.price} ${property.currency}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("⭐", fontSize = 12.sp)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(String.format(java.util.Locale.US, "%.1f", property.rating), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                        }
                    }

                    HorizontalDivider(color = themeColors.accent.copy(alpha = 0.15f))

                    Text(tr("📝 تفاصيل و مواصفات العقار:", "📝 Property Details & Specifications:"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                    Text(property.description, fontSize = 11.sp, color = themeColors.textPrimary)

                    // Show image gallery if available
                    if (property.images.isNotEmpty()) {
                        Text(tr("📸 معرض صور العقار التفصيلية (${property.images.size}):", "📸 Property Photo Gallery (${property.images.size}):"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().height(120.dp)
                        ) {
                            items(property.images.size) { index ->
                                val bMap = rememberBase64Bitmap(property.images[index])
                                if (bMap != null) {
                                    Image(
                                        bitmap = bMap,
                                        contentDescription = null,
                                        modifier = Modifier.width(160.dp).fillMaxHeight().clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }
                        }
                    }

                    // Show PDF link if available and approved
                    if (property.pdfFileBase64.isNotEmpty() && property.pdfStatus == "APPROVED") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    Toast.makeText(
                                        context,
                                        trText("📄 تم تحميل مستندات وخرائط وثيقة الملكية المعتمدة للعقار بنجاح!", "📄 Approved property ownership & engineering documents loaded!", isEn),
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("📄", fontSize = 24.sp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(tr("عرض وثائق وتفاصيل المخططات الهندسية والملكية (PDF)", "View Ownership & Engineering Plans (PDF)"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                                    Text(tr("مستند رسمي معتمد وموثق ومفحوص من الإدارة", "Official document verified & approved by management"), fontSize = 9.sp, color = themeColors.textSecondary)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(tr("نوع العقار", "Property Type"), fontSize = 8.sp, color = themeColors.textSecondary)
                                Text(property.propertyType, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                            }
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(tr("📍 الحي والمربع السكني", "📍 Neighborhood & Block"), fontSize = 8.sp, color = themeColors.textSecondary)
                                Text(property.localNeighborhood, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                            }
                        }
                    }

                    // Contacts panel
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (property.phone.isNotBlank()) {
                                    SosDispatcher.safeStart(context, SosDispatcher.dialIntent(property.phone))
                                } else {
                                    Toast.makeText(
                                        context,
                                        trText("⚠️ رقم الهاتف غير متوفر", "⚠️ Phone number unavailable", isEn),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccessGreen),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr("اتصال بالمالك", "Call Owner"), color = OnColorLight, fontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                runCatching {
                                    val u = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${property.phone.replace("+", "")}"))
                                    context.startActivity(u)
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        trText("تعذر فتح تطبيق واتساب", "Could not open WhatsApp", isEn),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusTealBright),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(tr("💬 واتساب", "💬 WhatsApp"), color = OnColorLight, fontSize = 11.sp)
                        }
                    }

                    HorizontalDivider(color = themeColors.accent.copy(alpha = 0.15f))

                    // Reviews/Comments list
                    Text(tr("💬 الاستفسارات والتعليقات (${propReviews.size}):", "💬 Inquiries & Comments (${propReviews.size}):"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                    propReviews.forEach { rev ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(rev.userName, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                                    Row {
                                        repeat(rev.rating.toInt()) { Text("★", fontSize = 8.sp, color = themeColors.accent) }
                                    }
                                }
                                Text(rev.comment, fontSize = 10.sp, color = themeColors.textSecondary)
                            }
                        }
                    }

                    // Add comment form
                    Card(
                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("➕ أضف استفسارك أو تقييمك للعقار:", "➕ Add your inquiry or review:"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                            OutlinedTextField(
                                value = userCommentInput,
                                onValueChange = { userCommentInput = it },
                                placeholder = { Text(tr("اكتب سؤالك أو تعليقك...", "Write your question or comment..."), fontSize = 11.sp, color = themeColors.textSecondary) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = themeColors.textPrimary,
                                    unfocusedTextColor = themeColors.textPrimary
                                )
                            )
                            Button(
                                onClick = {
                                    val cleanComment = userCommentInput.trim()
                                    if (cleanComment.isNotEmpty()) {
                                        viewModel.addRating(
                                            RatingEntity(
                                                targetId = property.id,
                                                targetType = "PROPERTY",
                                                userId = currentUserId,
                                                userName = currentUserName.ifEmpty { trText("عميل عقارات", "Property Client", isEn) },
                                                rating = userRatingInput,
                                                comment = cleanComment
                                            )
                                        )
                                        userCommentInput = ""
                                    } else {
                                        Toast.makeText(
                                            context,
                                            trText("⚠️ يرجى كتابة تعليق قبل الإرسال", "⚠️ Please write a comment before sending", isEn),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                                modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)
                            ) {
                                Text(tr("إرسال", "Send"), color = themeColors.scheme.onTertiary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
