package com.example.ui.screens.register

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.MainViewModel
import com.example.ui.*
import com.example.utils.VisualThemePalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal fun getPasswordResetSecurePrefs(context: Context): android.content.SharedPreferences {
    val prefsName = "yemen_service_secure_prefs"
    fun createEncrypted(): android.content.SharedPreferences {
        val masterKey = androidx.security.crypto.MasterKey.Builder(context)
            .setKeyScheme(androidx.security.crypto.MasterKey.KeyScheme.AES256_GCM)
            .build()
        return androidx.security.crypto.EncryptedSharedPreferences.create(
            context,
            prefsName,
            masterKey,
            androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    return try {
        createEncrypted()
    } catch (e: Exception) {
        try {
            context.deleteSharedPreferences(prefsName)
            createEncrypted()
        } catch (e2: Exception) {
            context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        }
    }
}

@Composable
internal fun PasswordResetNewPasswordBox(
    context: Context,
    newPassword: String,
    isPasswordVisible: Boolean,
    themeColors: VisualThemePalette,
    clipboardScope: CoroutineScope,
    onToggleVisibility: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.4f)),
        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("كلمة المرور الجديدة:", fontSize = 10.sp, color = Color.Gray)
                Text(
                    text = if (isPasswordVisible) newPassword else "••••••••",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = if (isPasswordVisible) 1.sp else 4.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleVisibility) {
                    Icon(
                        imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "إظهار",
                        tint = themeColors.accent
                    )
                }
                IconButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("New Password", newPassword).apply {
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                description.extras = android.os.PersistableBundle().apply {
                                    putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
                                }
                            }
                        }
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "📋 تم نسخ كلمة المرور (سيتم مسح الحافظة تلقائياً بعد 45 ثانية)", Toast.LENGTH_SHORT).show()
                        clipboardScope.launch {
                            kotlinx.coroutines.delay(45_000L)
                            try {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                                    clipboard.clearPrimaryClip()
                                } else {
                                    clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
                                }
                            } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("PasswordResetWaitingComponents", ignoredErr) }
                        }
                    }
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "نسخ", tint = themeColors.accent)
                }
            }
        }
    }
}

@Composable
internal fun PasswordResetPendingContent(
    cleanPhone: String,
    accountType: String,
    themeColors: VisualThemePalette,
    onShowManualEntry: () -> Unit
) {
    Text(
        text = "⏳ طلبك قيد المتابعة لدى الإدارة",
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = themeColors.accent,
        textAlign = TextAlign.Center
    )
    Text(
        text = "تم إشعار إدارة المنصة بطلب إعادة تعيين كلمة المرور لرقمك ($cleanPhone).\nسيقوم المشرف بمراجعة الحساب وتعيين كلمة مرور جديدة وإرسالها لك مباشرة عبر الوسيلة المختارة.",
        fontSize = 12.sp,
        color = Color.LightGray,
        textAlign = TextAlign.Center,
        lineHeight = 18.sp
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("📞 رقم الهاتف: $cleanPhone", fontSize = 11.sp, color = Color.White)
            Text("👤 نوع الحساب: $accountType", fontSize = 11.sp, color = Color.White)
            Text("🛡️ حالة الطلب: بانتظار المشرف ⌛", fontSize = 11.sp, color = themeColors.accent)
        }
    }

    LinearProgressIndicator(
        modifier = Modifier.fillMaxWidth(),
        color = themeColors.accent,
        trackColor = Color.DarkGray
    )

    Button(
        onClick = onShowManualEntry,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) {
        Text(
            text = "لدي كلمة المرور الجديدة — تسجيل الدخول",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun PasswordResetQuickContactCard(
    context: Context,
    viewModel: MainViewModel,
    cleanPhone: String,
    supportWhatsapp: String,
    themeColors: VisualThemePalette
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "💬 وسائل التواصل المباشر مع إدارة المنصة:",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val normalizedSupport = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(supportWhatsapp)
                        val adminPhone = if (normalizedSupport.length >= 9) "967$normalizedSupport" else "967777000000"
                        val msg = "مرحباً إدارة دليل خدمات اليمن، أطلب تسريع إعادة تعيين كلمة المرور لحسابي المسجل: $cleanPhone"
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$adminPhone?text=${Uri.encode(msg)}"))
                        val launched = com.example.utils.SosDispatcher.safeStart(context, intent)
                        if (!launched) {
                            Toast.makeText(context, "❌ تعذر فتح تطبيق واتساب على جهازك", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("واتساب", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }

                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/yemenservices_support"))
                        val launched = com.example.utils.SosDispatcher.safeStart(context, intent)
                        if (!launched) {
                            Toast.makeText(context, "❌ تعذر فتح تطبيق تيليجرام على جهازك", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("تيليجرام", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }

                Button(
                    onClick = { viewModel.openSupportChat() },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("محادثة", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
