package com.example.ui.screens.about

import androidx.compose.material.icons.automirrored.filled.Send

import android.content.Intent
import com.example.ui.*
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AdminSettingsEntity
import com.example.utils.VisualThemePalette

/**
 * 🌟 شاشة معلومات عن التطبيق والدعم الفني المطورة
 * تعرض هوية التطبيق، الخدمات المتاحة، وسائل التواصل والدعم، وروابط التحميل
 */
@Composable
fun AboutContentRenderer(
    settingsState: AdminSettingsEntity,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier,
    onOpenPrivacyPolicy: (() -> Unit)? = null,
    onOpenTermsOfService: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    val defaultTitle = tr("دليل الخدمات الشامل في اليمن", "Yemen Services Guide")
    val appTitle = if (isEn && (settingsState.appName.isBlank() || settingsState.appName.contains("دليل الخدمات"))) {
        "Yemen Services Guide"
    } else {
        settingsState.appName.ifBlank { defaultTitle }
    }
    val appVersion = settingsState.appVersion.ifBlank { com.example.BuildConfig.VERSION_NAME }
    val supportPhone = settingsState.supportPhone.trim()
    val supportWhatsapp = settingsState.supportWhatsapp.trim()
    val supportEmail = settingsState.supportEmail.trim()
    val isConnected = androidx.compose.runtime.remember(context) {
        try { com.example.NetworkUtils.isNetworkAvailable(context) } catch (_: Exception) { false }
    }

    val openUrl = { url: String ->
        if (url.isNotBlank()) {
            try {
                val trimmedUrl = url.trim()
                val finalUrl = when {
                    trimmedUrl.startsWith("http://", ignoreCase = true) -> "https://" + trimmedUrl.substring(7)
                    trimmedUrl.startsWith("https://", ignoreCase = true) -> trimmedUrl
                    else -> "https://$trimmedUrl"
                }
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn("AboutContentRenderer", "Failed to open URL: $url", e)
                android.widget.Toast.makeText(context, trText("تعذر فتح الرابط على هذا الجهاز", "Unable to open link on this device", isEn), android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val openWhatsapp = { phone: String ->
        val cleanNorm = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(phone)
        val waDigits = when {
            cleanNorm.length == 9 && cleanNorm.startsWith("7") -> "967$cleanNorm"
            cleanNorm.length == 10 && cleanNorm.startsWith("07") -> "967${cleanNorm.drop(1)}"
            else -> phone.replace("+", "").replace(" ", "").replace("-", "").filter { it.isDigit() }
        }
        val url = "https://wa.me/$waDigits"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn("AboutContentRenderer", "Failed to open WhatsApp", e)
            android.widget.Toast.makeText(context, trText("تطبيق واتساب أو المتصفح غير متاح", "WhatsApp or browser unavailable", isEn), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val openDialer = { phone: String ->
        val uri = Uri.parse("tel:${phone.trim()}")
        val intent = Intent(Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn("AboutContentRenderer", "Failed to open Dialer", e)
            android.widget.Toast.makeText(context, trText("تعذر فتح تطبيق الاتصال", "Unable to open phone app", isEn), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val openEmail = { email: String ->
        val uri = Uri.parse("mailto:${email.trim()}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn("AboutContentRenderer", "Failed to open Email", e)
            android.widget.Toast.makeText(context, trText("لا يوجد تطبيق بريد إلكتروني مثبت", "No email app installed", isEn), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (isEn) LayoutDirection.Ltr else LayoutDirection.Rtl) {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        val layoutTokens = androidx.compose.runtime.remember(settingsState.aboutLayoutOrder) {
            val raw = settingsState.aboutLayoutOrder
                .split(",")
                .map { it.trim().uppercase() }
                .filter { it.isNotEmpty() }
            if (raw.isEmpty()) listOf("COVER", "TITLE", "ABOUT_CARD", "CONTACTS", "SOCIALS", "DOWNLOAD_BTN")
            else raw
        }

        val renderSection: @Composable (String) -> Unit = { token ->
            when (token) {
                "COVER" -> {
                    val coverVal = settingsState.aboutCoverContent.trim()
                    if (coverVal.isNotBlank()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            when (settingsState.aboutCoverType.uppercase()) {
                                "IMAGE" -> {
                                    coil.compose.AsyncImage(
                                        model = coverVal,
                                        contentDescription = tr("غلاف صفحة عن التطبيق", "About page cover"),
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(160.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                    )
                                }
                                "VIDEO" -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .clickable { openUrl(coverVal) }
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(tr("🎬 فيديو تعريفي عن المنصة", "🎬 Platform Intro Video"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(tr("مشاهدة ↗", "Watch ↗"), color = themeColors.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                                else -> {
                                    Text(
                                        text = coverVal,
                                        color = Color.White,
                                        fontSize = 12.5.sp,
                                        lineHeight = 19.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                "LOGO", "TITLE" -> {
                    // Rendered inside the Hero Brand Card once on TITLE (or LOGO if TITLE absent)
                    val shouldRenderHere = token == "TITLE" || !layoutTokens.contains("TITLE")
                    if (shouldRenderHere) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(6.dp, RoundedCornerShape(20.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .shadow(8.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFFD97706), Color(0xFFB45309))
                                            )
                                        )
                                        .border(2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = "🇾🇪", fontSize = 38.sp)
                                }
                                Text(
                                    text = appTitle,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = themeColors.accent.copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = tr("الإصدار: $appVersion • مرخص وموثق ✅", "Version: $appVersion • Verified ✅"),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = themeColors.accent,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                "ANNOUNCEMENT" -> {
                    val annText = settingsState.bannerContent.trim()
                    if (annText.isNotBlank()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.accent.copy(alpha = 0.14f)),
                            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "📢 $annText",
                                color = Color.White,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(12.dp)
                            )
                        }
                    }
                }
                "ABOUT_CARD" -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = tr("📖 نبذة عن المنصة", "📖 About the Platform"),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.accent
                            )
                            Text(
                                text = settingsState.aboutCustomInfo.ifBlank {
                                    settingsState.bannerContent.ifEmpty { tr("المنصة الذكية الأولى في اليمن لربط العملاء بالمهنيين، المحلات التجارية، المراكز الطبية، والمطاعم مباشرة.", "The smart platform in Yemen connecting customers directly with technicians, stores, medical centers, and restaurants.") }
                                },
                                fontSize = 12.sp,
                                color = Color.LightGray,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            }
        }

        layoutTokens.filter { it in setOf("COVER", "LOGO", "TITLE", "ANNOUNCEMENT", "ABOUT_CARD") }.forEach { token ->
            renderSection(token)
        }

        // 2. Features Grid Card
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(tr("مميزات وخدمات التطبيق 🚀", "App Features & Services 🚀"), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                }

                val features = listOf(
                    tr("🔧 فنيون ومهنيون معتمدون في جميع المحافظات والمدن اليمنية", "🔧 Verified technicians across all Yemeni governorates"),
                    tr("🛍️ دليل المتاجر، المطاعم، والكافيهات مع أرقام التواصل وساعات العمل", "🛍️ Directory of stores, restaurants & cafes with contact info and hours"),
                    tr("🏥 المراكز الطبية والعيادات التخصصية والصيدليات المناوبة", "🏥 Medical centers, specialty clinics, and pharmacies"),
                    tr("🏢 عروض العقارات والشقق والأراضي المباشرة بدون وسيط", "🏢 Direct real estate listings for apartments, villas & land"),
                    tr("💼 إعلانات الوظائف والفرص الوظيفية المباشرة", "💼 Direct job postings and career opportunities"),
                    tr("⚡ مساعد ذكي فوري AI لتلبية طلباتك والبحث عن أي خدمة", "⚡ Smart AI assistant to find and request services quickly"),
                    tr("🔒 نظام تشفير وحماية متقدم لكافة بياناتك واتصالاتك", "🔒 Security controls protecting your account and communications")
                )

                features.forEach { feature ->
                    Text(
                        text = feature,
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.9f),
                        lineHeight = 18.sp
                    )
                }
            }
        }

        AboutSupportContactCard(
            supportWhatsapp = supportWhatsapp,
            supportPhone = supportPhone,
            supportEmail = supportEmail,
            themeColors = themeColors,
            openWhatsapp = openWhatsapp,
            openDialer = openDialer,
            openEmail = openEmail
        )

        AboutSocialChannelsCard(
            settingsState = settingsState,
            themeColors = themeColors,
            openUrl = openUrl
        )

        AboutSecurityAndLegalCards(
            settingsState = settingsState,
            themeColors = themeColors,
            isConnected = isConnected,
            openUrl = openUrl,
            onOpenPrivacyPolicy = onOpenPrivacyPolicy,
            onOpenTermsOfService = onOpenTermsOfService
        )

        Text(
            text = tr("جميع الحقوق محفوظة © ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} - $appTitle", "All rights reserved © ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} - $appTitle"),
            color = Color.Gray,
            fontSize = 10.5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )
    }
}
}
