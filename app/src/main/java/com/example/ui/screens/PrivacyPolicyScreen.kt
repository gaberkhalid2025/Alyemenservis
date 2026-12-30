@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens
import com.example.ui.*

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.VisualThemePalette

@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit = {},
    themeColors: VisualThemePalette
) {
    val cardBg = themeColors.surface
    val textColor = themeColors.textPrimary
    val primaryColor = themeColors.primary
    val isEn = isEnglish()

    androidx.activity.compose.BackHandler(onBack = onBack)

    Scaffold(
        containerColor = themeColors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = { Text(tr("سياسة الخصوصية وحماية البيانات", "Privacy Policy & Data Protection")) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("رجوع", "Back"))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = themeColors.background,
                    titleContentColor = textColor,
                    navigationIconContentColor = textColor
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(32.dp)
                        )
                        Column {
                            Text(
                                tr("سياسة الخصوصية لتطبيق دليل خدمات اليمن", "Yemen Services Directory Privacy Policy"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Text(
                                tr("التزامنا التام بحماية وسرية بيانات المستخدمين والمهنيين", "Our commitment to protecting user and provider data privacy"),
                                style = MaterialTheme.typography.bodySmall,
                                color = textColor.copy(alpha = 0.7f)
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Text(
                        tr(
                            "نحن نلتزم بحماية بياناتك الشخصية وموقعك الجغرافي. يتم استخدام الموقع فقط لتسهيل الوصول إلى المزودين القريبين منك دون مشاركتها مع أطراف ثالثة إلا لغرض إتمام الخدمة.",
                            "We are committed to protecting your personal data and location. Location is used only to help connect you with nearby service providers and is not shared with third parties except as needed to fulfill your service request."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor,
                        lineHeight = 22.sp
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrivacyItem(
                        icon = Icons.Default.Check,
                        title = tr("1. البيانات التي نجمعها", "1. Data We Collect"),
                        desc = tr(
                            "الاسم ورقم الهاتف والموقع التقريبي لتسهيل ربطك بالفنيين والمتاجر القريبة منك.",
                            "Your name, phone number, and approximate location to connect you with nearby technicians and stores."
                        ),
                        textColor = textColor,
                        primaryColor = primaryColor
                    )
                    PrivacyItem(
                        icon = Icons.Default.Lock,
                        title = tr("2. سرية وحماية المدفوعات", "2. Payment Privacy & Protection"),
                        desc = tr(
                            "كافة عمليات التحويل والسندات المالية (عند تفعيلها) يتم التعامل معها بصورة مؤمنة ومحمية أثناء النقل والتخزين.",
                            "All payment transfers and receipts (when enabled) are protected during transmission and verification."
                        ),
                        textColor = textColor,
                        primaryColor = primaryColor
                    )
                    PrivacyItem(
                        icon = Icons.Default.Info,
                        title = tr("3. حذف الحساب والبيانات نهائياً", "3. Permanent Account & Data Deletion"),
                        desc = tr(
                            "يحق لك حذف حسابك وبياناتك في أي وقت من داخل الحساب الشخصي أو إعدادات مزود الخدمة عبر خيار «حذف الحساب نهائياً».",
                            "You may permanently delete your account and personal data at any time from your profile or provider settings using \"Delete Account Permanently\"."
                        ),
                        textColor = textColor,
                        primaryColor = primaryColor
                    )
                    // [إصلاح 10/10] وصف دقيق وشفاف لتشفير الرسائل (تشفير متماثل AES-256-GCM وليس E2EE غير متماثل)
                    PrivacyItem(
                        icon = Icons.Default.Lock,
                        title = tr("4. تشفير المحادثات", "4. Chat Encryption"),
                        desc = tr(
                            "تُشفَّر رسائل المحادثات بتقنية AES-256-GCM (تشفير القنوات والتخزين المحلي والسحابي)، وليس تشفيراً طرفياً غير متماثل (E2EE) بمفاتيح عامة/خاصة منفصلة لكل جهاز.",
                            "Chat messages use AES-256-GCM symmetric channel/storage encryption, not asymmetric end-to-end encryption (E2EE) with per-device key pairs."
                        ),
                        textColor = textColor,
                        primaryColor = primaryColor
                    )
                }
            }

            val context = androidx.compose.ui.platform.LocalContext.current
            val termsPrefs = remember { context.getSharedPreferences("yemen_services_terms", android.content.Context.MODE_PRIVATE) }
            var hasAgreed by remember {
                mutableStateOf(
                    termsPrefs.getBoolean("has_agreed_terms", false) &&
                        termsPrefs.getString("agreed_terms_version", "") == "2.0"
                )
            }

            var diagnosticsConsent by remember {
                mutableStateOf(com.example.utils.AnalyticsConsent.isEnabled(context))
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        tr("الإصدار: 2.0 • سياسة الخصوصية المحدثة", "Version 2.0 • Updated Privacy Policy"),
                        fontSize = 11.sp,
                        color = textColor.copy(alpha = 0.65f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                tr("تقارير الأعطال والتحليلات (اختياري)", "Crash Reports & Diagnostics (Optional)"),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor
                            )
                            Text(
                                tr("يساعدنا على تحسين الاستقرار وإصلاح الأخطاء تلقائياً", "Helps us improve stability and fix crashes automatically"),
                                fontSize = 11.sp,
                                color = textColor.copy(alpha = 0.7f)
                            )
                        }
                        Switch(
                            checked = diagnosticsConsent,
                            onCheckedChange = { enabled ->
                                diagnosticsConsent = enabled
                                com.example.utils.AnalyticsConsent.set(context, enabled)
                            },
                            modifier = Modifier.testTag("privacy_diagnostics_consent_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = hasAgreed,
                            onCheckedChange = { hasAgreed = it }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            tr("أوافق على جميع بنود سياسة الخصوصية والشروط", "I agree to all terms of the Privacy Policy"),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }

                    Button(
                        onClick = {
                            if (hasAgreed) {
                                termsPrefs.edit()
                                    .putBoolean("has_agreed_terms", true)
                                    .putString("agreed_terms_version", "2.0")
                                    .putLong("agreed_terms_at", System.currentTimeMillis())
                                    .apply()
                                context.getSharedPreferences("privacy_prefs", android.content.Context.MODE_PRIVATE)
                                    .edit()
                                    .putBoolean("privacy_agreed", true)
                                    .putString("privacy_version", "2.0")
                                    .apply()
                                onBack()
                            } else {
                                android.widget.Toast.makeText(
                                    context,
                                    trText("يرجى الموافقة على سياسة الخصوصية أولاً", "Please agree to the Privacy Policy first", isEn),
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        enabled = hasAgreed,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(tr("موافق ومتابعة", "Agree & Continue"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    primaryColor: Color = MaterialTheme.colorScheme.primary
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = primaryColor,
            modifier = Modifier.size(22.dp)
        )
        Column {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = textColor)
            Text(desc, fontSize = 13.sp, color = textColor.copy(alpha = 0.75f))
        }
    }
}
