package com.example.ui.screens.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.MainViewModel
import com.example.ui.addNotification
import com.example.ui.adminResolvePasswordResetWithTemp
import com.example.ui.helpers.AppPreferenceHelper
import com.example.ui.theme.EmeraldGreen
import com.example.utils.VisualThemePalette

@Composable
internal fun PasswordRecoveryRequestCard(
    req: Map<String, Any>,
    viewModel: MainViewModel,
    context: Context,
    themeColors: VisualThemePalette
) {
    val reqPhone = (req["phone"] as? String) ?: ""
    val reqName = (req["name"] as? String) ?: "مستخدم"
    val reqType = (req["accountType"] as? String) ?: "حساب"
    val reqStatus = (req["status"] as? String) ?: "PENDING"
    var issuedTempPass by remember(req["id"]) { mutableStateOf("") }
    var isIssuing by remember(req["id"]) { mutableStateOf(false) }
    var errorMessage by remember(req["id"]) { mutableStateOf("") }

    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        border = BorderStroke(1.dp, if (reqStatus == "RESOLVED" || issuedTempPass.isNotBlank()) EmeraldGreen else MaterialTheme.colorScheme.error)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("👤 $reqName", fontWeight = FontWeight.Bold, color = themeColors.textPrimary, fontSize = 13.sp)
                Surface(
                    color = if (reqStatus == "RESOLVED" || issuedTempPass.isNotBlank()) EmeraldGreen else MaterialTheme.colorScheme.error,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        if (reqStatus == "RESOLVED" || issuedTempPass.isNotBlank()) "تم التعيين والحل ✅" else "بانتظار التعيين ⌛",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("📱 الهاتف: $reqPhone", color = themeColors.textSecondary, fontSize = 11.sp)
                Text("النوع: $reqType", color = themeColors.accent, fontSize = 11.sp)
            }

            Button(
                enabled = !isIssuing,
                onClick = {
                    isIssuing = true
                    errorMessage = ""
                    viewModel.adminResolvePasswordResetWithTemp(context, reqPhone) { success, tempOrErr ->
                        isIssuing = false
                        if (success && tempOrErr.isNotBlank()) {
                            issuedTempPass = tempOrErr
                            Toast.makeText(context, "✅ تم إصدار كلمة مرور مؤقتة من الخادم لـ $reqName", Toast.LENGTH_LONG).show()
                        } else {
                            errorMessage = tempOrErr.ifBlank { "❌ تعذر اعتماد كلمة المرور من الخادم." }
                            Toast.makeText(context, errorMessage, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                if (isIssuing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("جاري إصدار كلمة مؤقتة من الخادم...", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                } else {
                    Text("اعتماد وإصدار كلمة مرور مؤقتة 🔑", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }

            if (errorMessage.isNotBlank()) {
                Text(errorMessage, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
            }

            if (issuedTempPass.isNotBlank()) {
                Surface(
                    color = EmeraldGreen.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, EmeraldGreen),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "🔐 كلمة المرور المؤقتة الصادرة من الخادم (تُعرض مرة واحدة):",
                            fontSize = 10.5.sp,
                            color = EmeraldGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = issuedTempPass,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.textPrimary
                            )
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("TempPassword", issuedTempPass))
                                    Toast.makeText(context, "📋 تم نسخ كلمة المرور المؤقتة", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Text("نسخ 📋", fontSize = 10.sp)
                            }
                        }
                    }
                }
            }

            Text("خيارات إرسال الكلمة المؤقتة للمستخدم:", fontSize = 10.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val cleanReqPhone = AppPreferenceHelper.normalizePhoneNumber(reqPhone)
                val tempBody = if (issuedTempPass.isNotBlank()) {
                    "\nكلمة المرور المؤقتة (للاستخدام لمرة واحدة): $issuedTempPass\nيرجى تسجيل الدخول بها ثم تغييرها فوراً من الإعدادات."
                } else {
                    ""
                }

                Button(
                    onClick = {
                        if (issuedTempPass.isBlank()) {
                            Toast.makeText(context, "اضغط أولاً على «اعتماد وإصدار كلمة مرور مؤقتة» للحصول عليها من الخادم", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val text = "مرحباً $reqName، تمت معالجة طلب استعادة كلمة المرور لحسابك في دليل اليمن.$tempBody"
                        val url = "https://wa.me/967$cleanReqPhone?text=${Uri.encode(text)}"
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        } catch (e: Exception) {
                            Toast.makeText(context, "فشل فتح واتساب", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("إرسال واتساب", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                Button(
                    onClick = {
                        if (issuedTempPass.isBlank()) {
                            Toast.makeText(context, "اضغط أولاً على «اعتماد وإصدار كلمة مرور مؤقتة» للحصول عليها من الخادم", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val text = "مرحباً $reqName، تمت معالجة طلب استعادة كلمة المرور لحسابك في دليل اليمن.$tempBody"
                        val url = "https://t.me/share/url?url=https://yemen-services.app&text=${Uri.encode(text)}"
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        } catch (e: Exception) {
                            Toast.makeText(context, "فشل فتح تيليجرام", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0088CC)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("تيليجرام", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                Button(
                    onClick = {
                        if (issuedTempPass.isBlank()) {
                            Toast.makeText(context, "اضغط أولاً على «اعتماد وإصدار كلمة مرور مؤقتة» للحصول عليها من الخادم", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val text = "تمت معالجة طلب استعادة كلمة المرور لحسابك في دليل اليمن.$tempBody"
                        try {
                            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$reqPhone")).apply {
                                putExtra("sms_body", text)
                            }
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "فشل فتح الرسائل SMS", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.weight(0.85f).heightIn(min = 48.dp)
                ) {
                    Text("SMS", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                Button(
                    onClick = {
                        val targetPhone = cleanReqPhone.ifBlank { reqPhone.trim() }
                        viewModel.addNotification(
                            title = "🔑 تحديث طلب استعادة الحساب",
                            message = "تمت معالجة طلب استعادة كلمة المرور لحسابك. يرجى التواصل مع الإدارة عبر الدعم لاستلام كلمة المرور المؤقتة.",
                            targetType = "USER",
                            targetValue = targetPhone,
                            targetAudience = "SPECIFIC_USERS",
                            targetUserIds = listOf(targetPhone),
                            notificationType = "PASSWORD_RESET"
                        )
                        Toast.makeText(context, "🔔 تم حفظ إشعار التحديث لـ $reqName (يصل عند تسجيل الدخول داخل التطبيق)", Toast.LENGTH_LONG).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.weight(1.15f).heightIn(min = 48.dp)
                ) {
                    Text("إشعار فوري", fontSize = 10.sp, color = Color.Black, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
