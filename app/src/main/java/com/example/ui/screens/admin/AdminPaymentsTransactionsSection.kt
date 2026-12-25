package com.example.ui.screens.admin

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.utils.CompatBase64
import com.example.utils.VisualThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun LazyListScope.adminPaymentsTransactionsSection(
    state: AdminPanelState,
    themeColors: VisualThemePalette
) {
    val paymentsList = state.paymentsList

    // 4. Transactions Verification List
    item {
        Spacer(modifier = Modifier.height(16.dp))
        Text("💸 طلبات المعاملات وإثباتات دفع العملاء الواردة", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
        Text("مراقبة وتأكيد الدفع اليدوي بعد فحص الحساب ومطابقة رقم التحويل المرفق بالرسائل المصرفية لديهم:", fontSize = 11.sp, color = themeColors.textSecondary)
        Spacer(modifier = Modifier.height(6.dp))
    }

    if (paymentsList.isEmpty()) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    Text("⚠️ لا توجد أي معاملات دفع مسجلة بالمنصة حتى الآن.", fontSize = 11.sp, color = Color.Gray)
                }
            }
        }
    } else {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                paymentsList.forEach { payment ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                        border = BorderStroke(
                            1.dp,
                            when (payment.status) {
                                "COMPLETED" -> Color(0xFF10B981).copy(alpha = 0.5f)
                                "PROCESSING" -> Color(0xFF3B82F6).copy(alpha = 0.5f)
                                "FAILED" -> Color.Red.copy(alpha = 0.5f)
                                else -> Color.Gray.copy(alpha = 0.3f)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("المبلغ: ${payment.amount} ريال يمني 🇾🇪", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)

                                Box(
                                    modifier = Modifier
                                        .background(
                                            when (payment.status) {
                                                "COMPLETED" -> Color(0xFF10B981).copy(alpha = 0.2f)
                                                "PROCESSING" -> Color(0xFF3B82F6).copy(alpha = 0.2f)
                                                "FAILED" -> Color.Red.copy(alpha = 0.2f)
                                                "REFUNDED" -> Color.Magenta.copy(alpha = 0.2f)
                                                else -> Color.Gray.copy(alpha = 0.2f)
                                            },
                                            RoundedCornerShape(4.dp)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    val statusText = when (payment.status) {
                                        "COMPLETED" -> "مكتمل ومؤكد ✅"
                                        "PROCESSING" -> "بانتظار التحقق ⏳"
                                        "FAILED" -> "مرفوض ❌"
                                        "REFUNDED" -> "تم الاسترداد 🔄"
                                        else -> "طلب معلق ⏳"
                                    }
                                    Text(
                                        statusText,
                                        color = when (payment.status) {
                                            "COMPLETED" -> Color(0xFF10B981)
                                            "PROCESSING" -> Color(0xFF3B82F6)
                                            "FAILED" -> Color.Red
                                            "REFUNDED" -> Color.Magenta
                                            else -> Color.Gray
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text("👤 العميل (معرف): ${payment.userId}", fontSize = 11.sp, color = themeColors.textSecondary)
                            Text("🛠️ فني الخدمة (معرف): ${payment.providerId}", fontSize = 11.sp, color = themeColors.textSecondary)
                            if (payment.bookingId.isNotEmpty()) {
                                Text("📅 رقم طلب الحجز: ${payment.bookingId}", fontSize = 11.sp, color = themeColors.accent)
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.05f))

                            Text("طريقة الدفع: ${if (payment.method == "mobileWallet") "محفظة جوال" else payment.method}", fontSize = 11.sp, color = Color.White)
                            if (payment.walletProvider.isNotEmpty()) {
                                Text("مزود المحفظة: ${payment.walletProvider} | رقم: ${payment.walletNumber}", fontSize = 11.sp, color = Color.LightGray)
                                Text("اسم المحول: ${payment.walletAccountName}", fontSize = 11.sp, color = Color.LightGray)
                            }
                            if (payment.transferId.isNotEmpty()) {
                                Text("رقم الحوالة/الإحالة: ${payment.transferId}", fontSize = 12.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)
                            }

                            if (payment.transferPhoto.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("📸 صورة إثبات التحويل المرفقة (اضغط للتكبير):", fontSize = 10.sp, color = Color.LightGray)
                                AdminPaymentProofThumbnail(
                                    photoSource = payment.transferPhoto,
                                    accentColor = themeColors.accent
                                )
                            }

                            if (payment.verificationNote.isNotEmpty()) {
                                Text("📝 ملاحظة التحقق: ${payment.verificationNote}", fontSize = 10.sp, color = Color.LightGray)
                            }

                            if (payment.status == "PROCESSING" || payment.status == "PENDING") {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.05f), modifier = Modifier.padding(vertical = 4.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            state.verifyingPaymentObj = payment
                                            state.adminVerifyPaymentNote = "تم التحقق ومطابقة الحوالة بنجاح"
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("قبول وتأكيد ✅", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }

                                    Button(
                                        onClick = {
                                            state.rejectingPaymentObj = payment
                                            state.adminRejectPaymentNote = "رقم التحويل غير صحيح أو الحوالة غير واردة بالحساب"
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("رفض المعاملة ❌", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else if (payment.status == "COMPLETED") {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.05f), modifier = Modifier.padding(vertical = 4.dp))
                                Button(
                                    onClick = {
                                        state.refundingPaymentObj = payment
                                        state.refundReasonInput = "تم إلغاء الخدمة أو بطلب من الفني والعميل"
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("🔄 بدء إجراءات استرداد المبلغ (Refund)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminPaymentProofThumbnail(
    photoSource: String,
    accentColor: Color
) {
    var showFullImage by remember(photoSource) { mutableStateOf(false) }
    val isRemoteOrLocalUri = photoSource.startsWith("http://", ignoreCase = true) ||
        photoSource.startsWith("https://", ignoreCase = true) ||
        photoSource.startsWith("content://", ignoreCase = true)
    val isDeadLocalFile = photoSource.startsWith("file://", ignoreCase = true) ||
        photoSource.startsWith("/data/", ignoreCase = true)

    val decodedBitmap by produceState<android.graphics.Bitmap?>(initialValue = null, photoSource) {
        value = if (!isRemoteOrLocalUri && !isDeadLocalFile) {
            withContext(Dispatchers.Default) {
                runCatching {
                    val b64 = if (photoSource.contains(",")) photoSource.substringAfter(",") else photoSource
                    val bytes = CompatBase64.decode(b64)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull()
            }
        } else null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, accentColor.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
            .clickable(enabled = !isDeadLocalFile) { showFullImage = true },
        contentAlignment = Alignment.Center
    ) {
        when {
            isRemoteOrLocalUri -> {
                AsyncImage(
                    model = photoSource,
                    contentDescription = "صورة إثبات التحويل المرفقة",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            decodedBitmap != null -> {
                val bmp = decodedBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "صورة إثبات التحويل المرفقة",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            isDeadLocalFile -> {
                Text("⚠️ مسار محلي قديم غير متاح للعرض عن بُعد", fontSize = 10.sp, color = Color(0xFFF59E0B))
            }
            else -> {
                Text("⏳ جاري تحميل معاينة الإيصال...", fontSize = 10.sp, color = Color.LightGray)
            }
        }
    }

    if (showFullImage) {
        Dialog(onDismissRequest = { showFullImage = false }) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isRemoteOrLocalUri) {
                        AsyncImage(
                            model = photoSource,
                            contentDescription = "معاينة كاملة لإثبات التحويل",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 460.dp)
                        )
                    } else {
                        val fullBmp = decodedBitmap
                        if (fullBmp != null) {
                            Image(
                                bitmap = fullBmp.asImageBitmap(),
                                contentDescription = "معاينة كاملة لإثبات التحويل",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 460.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { showFullImage = false }) {
                        Text("إغلاق", color = accentColor, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
