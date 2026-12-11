package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.VisualThemePalette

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

                            Text("👤 العميل (معرف): ${payment.userId}", fontSize = 11.sp, color = Color.LightGray)
                            Text("🛠️ فني الخدمة (معرف): ${payment.providerId}", fontSize = 11.sp, color = Color.LightGray)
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
                                Text("📸 صورة إثبات التحويل المرفقة:", fontSize = 10.sp, color = Color.LightGray)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(100.dp)
                                        .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (payment.transferPhoto.startsWith("http")) {
                                        Text("🔗 رابط الصورة: ${payment.transferPhoto.take(35)}...", fontSize = 10.sp, color = themeColors.accent)
                                    } else {
                                        Text("🖼️ صورة مشفرة Base64 جاهزة للتحقق", fontSize = 11.sp, color = Color.White)
                                    }
                                }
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
