package com.example.ui.screens.admin

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.ui.adminResolvePasswordReset
import com.example.ui.helpers.AppPreferenceHelper
import com.example.ui.theme.EmeraldGreen
import com.example.utils.SecurityCryptoUtils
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
    var newPassInput by remember(req["id"]) { mutableStateOf("") }

    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        border = BorderStroke(1.dp, if (reqStatus == "RESOLVED") EmeraldGreen else MaterialTheme.colorScheme.error)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("👤 $reqName", fontWeight = FontWeight.Bold, color = themeColors.textPrimary, fontSize = 13.sp)
                Surface(
                    color = if (reqStatus == "RESOLVED") EmeraldGreen else MaterialTheme.colorScheme.error,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        if (reqStatus == "RESOLVED") "تم التعيين والحل ✅" else "بانتظار التعيين ⌛",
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

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newPassInput,
                    onValueChange = { newPassInput = it },
                    label = { Text("كلمة المرور الجديدة", fontSize = 10.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )
                Button(
                    onClick = { newPassInput = SecurityCryptoUtils.generateStrongTempPassword(10) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("توليد 🎲", fontSize = 10.sp, color = Color.White)
                }
                Button(
                    onClick = {
                        if (newPassInput.isNotBlank()) {
                            viewModel.adminResolvePasswordReset(context, reqPhone, newPassInput) { success ->
                                if (success) {
                                    Toast.makeText(context, "✅ تم اعتماد وتحديث كلمة المرور لـ $reqName", Toast.LENGTH_LONG).show()
                                } else {
                                    Toast.makeText(context, "❌ تعذر اعتماد كلمة المرور لـ $reqName. تحقق من توثيق بريد الإدارة والاتصال بالإنترنت.", Toast.LENGTH_LONG).show()
                                }
                            }
                        } else {
                            Toast.makeText(context, "الرجاء إدخال أو توليد كلمة المرور", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("اعتماد 💾", fontSize = 10.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }

            Text("خيارات إشعار المستخدم بحالة الطلب:", fontSize = 10.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val cleanReqPhone = AppPreferenceHelper.normalizePhoneNumber(reqPhone)
                Button(
                    onClick = {
                        val tempNote = if (newPassInput.isNotBlank()) {
                            "\nكلمة المرور المؤقتة: $newPassInput\nيرجى تسجيل الدخول بها ثم تغييرها فوراً من الإعدادات."
                        } else {
                            ""
                        }
                        val text = "مرحباً $reqName، تمت معالجة طلب استعادة كلمة المرور لحسابك في دليل اليمن.$tempNote"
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
                        val text = "مرحباً $reqName، تمت معالجة طلب استعادة كلمة المرور لحسابك في دليل اليمن. يرجى فتح التطبيق وتفعيلها بأمان."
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
                        val text = "تمت معالجة طلب استعادة كلمة المرور لحسابك في دليل اليمن. يرجى فتح التطبيق لتفعيلها بأمان."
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
                            message = "تمت معالجة طلب استعادة كلمة المرور لحسابك. يرجى التواصل مع الإدارة عبر الدعم أو الدخول بكلمة المرور المعتمدة.",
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
