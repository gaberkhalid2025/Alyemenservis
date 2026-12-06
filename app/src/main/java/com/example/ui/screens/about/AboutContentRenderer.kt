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
    val appTitle = settingsState.appName.ifBlank { "دليل الخدمات الشامل في اليمن" }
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
                android.util.Log.w("AboutContentRenderer", "Failed to open URL: $url", e)
                android.widget.Toast.makeText(context, "تعذر فتح الرابط على هذا الجهاز", android.widget.Toast.LENGTH_SHORT).show()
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
            android.util.Log.w("AboutContentRenderer", "Failed to open WhatsApp", e)
            android.widget.Toast.makeText(context, "تطبيق واتساب أو المتصفح غير متاح", android.widget.Toast.LENGTH_SHORT).show()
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
            android.util.Log.w("AboutContentRenderer", "Failed to open Dialer", e)
            android.widget.Toast.makeText(context, "تعذر فتح تطبيق الاتصال", android.widget.Toast.LENGTH_SHORT).show()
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
            android.util.Log.w("AboutContentRenderer", "Failed to open Email", e)
            android.widget.Toast.makeText(context, "لا يوجد تطبيق بريد إلكتروني مثبت", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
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
                                        contentDescription = "غلاف صفحة عن التطبيق",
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
                                        Text("🎬 فيديو تعريفي عن المنصة", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("مشاهدة ↗", color = themeColors.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
                                        text = "الإصدار: $appVersion • مرخص وموثق ✅",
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
                                text = "📖 نبذة عن المنصة",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.accent
                            )
                            Text(
                                text = settingsState.aboutCustomInfo.ifBlank {
                                    settingsState.bannerContent.ifEmpty { "المنصة الذكية الأولى في اليمن لربط العملاء بالمهنيين، المحلات التجارية، المراكز الطبية، والمطاعم مباشرة." }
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
                    Text("مميزات وخدمات التطبيق 🚀", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                }

                val features = listOf(
                    "🔧 فنيون ومهنيون معتمدون في جميع المحافظات والمدن اليمنية",
                    "🛍️ دليل المتاجر، المطاعم، والكافيهات مع أرقام التواصل وساعات العمل",
                    "🏥 المراكز الطبية والعيادات التخصصية والصيدليات المناوبة",
                    "🏢 عروض العقارات والشقق والأراضي المباشرة بدون وسيط",
                    "💼 إعلانات الوظائف والفرص الوظيفية المباشرة",
                    "⚡ مساعد ذكي فوري AI لتلبية طلباتك والبحث عن أي خدمة",
                    "🔒 نظام تشفير وحماية متقدم لكافة بياناتك واتصالاتك"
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

        // 3. Quick Contact Actions (WhatsApp & Phone & Email)
        if (supportWhatsapp.isNotBlank() || supportPhone.isNotBlank() || supportEmail.isNotBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "📞 اتصل وتواصل مع إدارة التطبيق والدعم الفني:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    if (supportWhatsapp.isNotBlank() || supportPhone.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (supportWhatsapp.isNotBlank()) {
                                Button(
                                    onClick = { openWhatsapp(supportWhatsapp) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("💬 واتساب الدعم", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                }
                            }

                            if (supportPhone.isNotBlank()) {
                                Button(
                                    onClick = { openDialer(supportPhone) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Phone,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("📞 اتصال مباشر", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                }
                            }
                        }
                    }

                    if (supportEmail.isNotBlank()) {
                        OutlinedButton(
                            onClick = { openEmail(supportEmail) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("📧 مراسلة عبر البريد: $supportEmail", color = Color.LightGray, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // 4. Social Media Channels Card
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = Color(0xFF60A5FA), modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("🌐 تابعنا عبر المنصات وموقعنا الرسمي:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF60A5FA))
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Telegram
                    if (!settingsState.hideTelegram && settingsState.telegramUrl.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0088CC).copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, Color(0xFF0088CC).copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { openUrl(settingsState.telegramUrl) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("✈️", fontSize = 16.sp)
                                    Text("قناة تيليجرام الرسمية (Telegram)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Text("انضمام ↗", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Website
                    if (!settingsState.hideWebsite && settingsState.websiteUrl.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF059669).copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, Color(0xFF059669).copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { openUrl(settingsState.websiteUrl) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("🌐", fontSize = 16.sp)
                                    Text("الموقع الإلكتروني الرسمي للمنصة", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Text("زيارة ↗", color = Color(0xFF34D399), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Facebook
                    if (!settingsState.hideFacebook && settingsState.facebookUrl.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1877F2).copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, Color(0xFF1877F2).copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { openUrl(settingsState.facebookUrl) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("📘", fontSize = 16.sp)
                                    Text("صفحة فيسبوك الرسمية (Facebook)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Text("متابعة ↗", color = Color(0xFF60A5FA), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Twitter / X
                    if (!settingsState.hideTwitter && settingsState.twitterUrl.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1DA1F2).copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, Color(0xFF1DA1F2).copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { openUrl(settingsState.twitterUrl) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("𝕏", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Text("حساب إكس / تويتر الرسمي (Twitter/X)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Text("متابعة ↗", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Instagram
                    if (!settingsState.hideInstagram && settingsState.instagramUrl.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFE1306C).copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, Color(0xFFE1306C).copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { openUrl(settingsState.instagramUrl) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("📸", fontSize = 16.sp)
                                    Text("حساب انستغرام الرسمي (Instagram)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Text("متابعة ↗", color = Color(0xFFF472B6), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // YouTube
                    if (!settingsState.hideYoutube && settingsState.youtubeUrl.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFF0000).copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, Color(0xFFFF0000).copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { openUrl(settingsState.youtubeUrl) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("▶️", fontSize = 16.sp)
                                    Text("قناة يوتيوب الرسمية (YouTube)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Text("اشتراك ↗", color = Color(0xFFF87171), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 5. Technical & Security Info Card
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFF60A5FA), modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("معلومات النظام والأمان 🛡️", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF60A5FA))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("مستوى التشفير والحماية:", fontSize = 11.5.sp, color = Color.LightGray)
                    Text("AES-256 Cloud End-to-End", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("الخوادم وقواعد البيانات:", fontSize = 11.5.sp, color = Color.LightGray)
                    Text("Google Cloud & Firestore Enterprise", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("حالة المزامنة والاتصال:", fontSize = 11.5.sp, color = Color.LightGray)
                    Text(
                        text = if (isConnected) "متصل ومحدث آنياً 🟢" else "وضع العمل المحلي (أوفلاين) 🟡",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isConnected) Color(0xFF10B981) else Color(0xFFF59E0B)
                    )
                }
            }
        }

        // 6. App Download & Update Button (only when configured)
        if (settingsState.appDownloadUrl.isNotBlank()) {
            Button(
                onClick = { openUrl(settingsState.appDownloadUrl) },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "📥 تحميل وتحديث التطبيق المباشر (APK)",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }

        // 6.5 Legal Policies (Privacy & Terms)
        if (onOpenPrivacyPolicy != null || onOpenTermsOfService != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "📜 الشروط والسياسات القانونية:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.accent
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (onOpenPrivacyPolicy != null) {
                            OutlinedButton(
                                onClick = onOpenPrivacyPolicy,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFF60A5FA), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("سياسة الخصوصية", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (onOpenTermsOfService != null) {
                            OutlinedButton(
                                onClick = onOpenTermsOfService,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("شروط الاستخدام", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "جميع الحقوق محفوظة © ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} - ${appTitle}",
            color = Color.Gray,
            fontSize = 10.5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )
    }
}
}
