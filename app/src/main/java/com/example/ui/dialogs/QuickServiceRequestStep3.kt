package com.example.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.VisualThemePalette

@Composable
internal fun Step3ContactAndSubmit(
    phone: String,
    onPhoneChange: (String) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    pin: String,
    onPinChange: (String) -> Unit,
    selectedSection: String,
    selectedSpecialty: String,
    selectedCity: String,
    neighborhood: String,
    hasExactCoords: Boolean,
    hasAttachment: Boolean,
    deliveryMethod: String,
    serviceTitle: String,
    urgencyTime: String,
    themeColors: VisualThemePalette
) {
    val sectionArabic = when (selectedSection) {
        "SERVICES" -> "الخدمات والفنيين"
        "STORES" -> "المتاجر والسلع والمحلات"
        "RESTAURANTS" -> "المطاعم والكافيهات"
        "MEDICAL" -> "المراكز الطبية والصيدليات"
        "PROPERTIES" -> "العقارات والشقق والأراضي"
        else -> "عام"
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "3️⃣ بيانات التواصل ومراجعة الطلب:",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = themeColors.textPrimary
        )

        // Phone Input (Auto-filled)
        OutlinedTextField(
            value = phone,
            onValueChange = onPhoneChange,
            label = { Text("رقم الهاتف للتواصل واستلام العروض (9 أرقام) *") },
            placeholder = { Text("مثال: 771234567") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            leadingIcon = {
                Text("🇾🇪 +967", fontSize = 11.sp, color = themeColors.accent, modifier = Modifier.padding(start = 8.dp))
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = themeColors.textPrimary,
                unfocusedTextColor = themeColors.textPrimary,
                focusedBorderColor = themeColors.primary,
                unfocusedBorderColor = themeColors.border.copy(alpha = 0.45f),
                focusedContainerColor = themeColors.surface,
                unfocusedContainerColor = themeColors.surface
            )
        )

        // Name input
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("الاسم أو اللقب (اختياري)") },
            placeholder = { Text("مثال: أبو محمد") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = themeColors.textPrimary,
                unfocusedTextColor = themeColors.textPrimary,
                focusedBorderColor = themeColors.primary,
                unfocusedBorderColor = themeColors.border.copy(alpha = 0.45f),
                focusedContainerColor = themeColors.surface,
                unfocusedContainerColor = themeColors.surface
            )
        )

        // PIN (Optional)
        OutlinedTextField(
            value = pin,
            onValueChange = onPinChange,
            label = { Text("رمز PIN السري لمتابعة الطلب (اختياري - 4 أرقام)") },
            placeholder = { Text("إذا تركته فارغاً سيتم توليد رمز سري تلقائياً") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = themeColors.textPrimary,
                unfocusedTextColor = themeColors.textPrimary,
                focusedBorderColor = themeColors.primary,
                unfocusedBorderColor = themeColors.border.copy(alpha = 0.45f),
                focusedContainerColor = themeColors.surface,
                unfocusedContainerColor = themeColors.surface
            )
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Summary Review Card
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            border = BorderStroke(1.dp, themeColors.border.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📋", fontSize = 16.sp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ملخص طلبك قبل الإطلاق:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                }
                HorizontalDivider(color = themeColors.border.copy(alpha = 0.25f))
                Text("🏷️ القسم والتخصص: $sectionArabic — $selectedSpecialty", fontSize = 11.sp, color = themeColors.textPrimary)
                Text("📍 الموقع: $selectedCity ${if (neighborhood.isNotBlank()) "($neighborhood)" else ""}", fontSize = 11.sp, color = themeColors.textPrimary)
                if (hasExactCoords) {
                    Text("🛰️ الإحداثيات الدقيقة: مرفقة لتحديد أقرب مقدمي الخدمة", fontSize = 10.5.sp, color = themeColors.accent)
                }
                Text("📝 عنوان الطلب: ${serviceTitle.ifBlank { "طلب خدمة" }}", fontSize = 11.sp, color = themeColors.textPrimary)
                if (selectedSection != "SERVICES" && deliveryMethod.isNotBlank()) {
                    Text("🛵 طريقة الاستلام/المعاينة: $deliveryMethod", fontSize = 11.sp, color = themeColors.textSecondary)
                }
                if (hasAttachment) {
                    Text("📷 المرفقات: صورة توضيحية جاهزة للرفع", fontSize = 10.5.sp, color = themeColors.accent)
                }
                Text("⏱️ وقت التنفيذ: $urgencyTime", fontSize = 11.sp, color = themeColors.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun QuickServiceSuccessDialog(
    selectedCity: String,
    requestCode: String,
    secretPin: String?,
    themeColors: VisualThemePalette,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = themeColors.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🚀", fontSize = 24.sp)
                Text("تم إطلاق طلبك بنجاح!", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "تم توجيه طلبك فوراً للمزودين والمتخصصين في $selectedCity، وستصلك العروض والمزايدات مباشرة على حسابك.",
                    fontSize = 11.5.sp,
                    color = themeColors.textSecondary,
                    textAlign = TextAlign.Center
                )
                Surface(
                    color = themeColors.secondary,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, themeColors.accent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("كود متابعة الطلب:", fontSize = 10.sp, color = themeColors.textSecondary)
                        Text(
                            text = requestCode,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.accent
                        )
                        if (secretPin != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("الرمز السري (PIN):", fontSize = 10.sp, color = themeColors.textSecondary)
                                Text(secretPin, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.primary)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clip = ClipData.newPlainText("Request Code", "$requestCode (PIN: $secretPin)")
                                clipboard?.setPrimaryClip(clip)
                                Toast.makeText(context, "📋 تم نسخ كود الطلب للحافظة!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary, contentColor = themeColors.scheme.onPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("نسخ الكود للحافظة", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text("يمكنك متابعة العروض المقدمة من قسم 'طلباتي' في أي وقت.", fontSize = 10.sp, color = themeColors.textSecondary, textAlign = TextAlign.Center)
            }
        },
        confirmButton = {
            Button(
                onClick = onDone,
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent, contentColor = themeColors.scheme.onTertiary),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("الانتقال إلى طلباتي 📋", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    )
}
