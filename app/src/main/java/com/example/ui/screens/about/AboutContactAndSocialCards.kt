package com.example.ui.screens.about

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AdminSettingsEntity
import com.example.ui.theme.*
import com.example.ui.tr
import com.example.utils.VisualThemePalette

@Composable
internal fun AboutSupportContactCard(
    supportWhatsapp: String,
    supportPhone: String,
    supportEmail: String,
    themeColors: VisualThemePalette,
    openWhatsapp: (String) -> Unit,
    openDialer: (String) -> Unit,
    openEmail: (String) -> Unit
) {
    if (supportWhatsapp.isNotBlank() || supportPhone.isNotBlank() || supportEmail.isNotBlank()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr("📞 اتصل وتواصل مع إدارة التطبيق والدعم الفني:", "📞 Contact App Management & Support:"),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.textPrimary
                )

                if (supportWhatsapp.isNotBlank() || supportPhone.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (supportWhatsapp.isNotBlank()) {
                            Button(
                                onClick = { openWhatsapp(supportWhatsapp) },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess, contentColor = OnColorLight),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(tr("💬 واتساب الدعم", "💬 WhatsApp"), fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        if (supportPhone.isNotBlank()) {
                            Button(
                                onClick = { openDialer(supportPhone) },
                                colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary, contentColor = themeColors.scheme.onPrimary),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(tr("📞 اتصال مباشر", "📞 Direct Call"), fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                if (supportEmail.isNotBlank()) {
                    OutlinedButton(
                        onClick = { openEmail(supportEmail) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, themeColors.border),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, tint = themeColors.textSecondary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(tr("📧 مراسلة عبر البريد: $supportEmail", "📧 Email Support: $supportEmail"), color = themeColors.textSecondary, fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
internal fun AboutSocialChannelsCard(
    settingsState: AdminSettingsEntity,
    themeColors: VisualThemePalette,
    openUrl: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Share, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(tr("🌐 تابعنا عبر المنصات وموقعنا الرسمي:", "🌐 Follow Us & Official Website:"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!settingsState.hideTelegram && settingsState.telegramUrl.isNotBlank()) {
                    AboutSocialLinkRow(
                        emoji = "✈️",
                        title = tr("قناة تيليجرام الرسمية (Telegram)", "Official Telegram Channel"),
                        actionText = tr("انضمام ↗", "Join ↗"),
                        accentColor = SocialTelegram,
                        actionColor = StatusPriceSky,
                        themeColors = themeColors,
                        onClick = { openUrl(settingsState.telegramUrl) }
                    )
                }

                if (!settingsState.hideWebsite && settingsState.websiteUrl.isNotBlank()) {
                    AboutSocialLinkRow(
                        emoji = "🌐",
                        title = tr("الموقع الإلكتروني الرسمي للمنصة", "Official Platform Website"),
                        actionText = tr("زيارة ↗", "Visit ↗"),
                        accentColor = StatusSuccessDeep,
                        actionColor = StatusSuccessMint,
                        themeColors = themeColors,
                        onClick = { openUrl(settingsState.websiteUrl) }
                    )
                }

                if (!settingsState.hideFacebook && settingsState.facebookUrl.isNotBlank()) {
                    AboutSocialLinkRow(
                        emoji = "📘",
                        title = tr("صفحة فيسبوك الرسمية (Facebook)", "Official Facebook Page"),
                        actionText = tr("متابعة ↗", "Follow ↗"),
                        accentColor = SocialFacebook,
                        actionColor = StatusInfoLight,
                        themeColors = themeColors,
                        onClick = { openUrl(settingsState.facebookUrl) }
                    )
                }

                if (!settingsState.hideTwitter && settingsState.twitterUrl.isNotBlank()) {
                    AboutSocialLinkRow(
                        emoji = "𝕏",
                        title = tr("حساب إكس / تويتر الرسمي (Twitter/X)", "Official X / Twitter Account"),
                        actionText = tr("متابعة ↗", "Follow ↗"),
                        accentColor = SocialTwitter,
                        actionColor = StatusPriceSky,
                        themeColors = themeColors,
                        boldEmoji = true,
                        onClick = { openUrl(settingsState.twitterUrl) }
                    )
                }

                if (!settingsState.hideInstagram && settingsState.instagramUrl.isNotBlank()) {
                    AboutSocialLinkRow(
                        emoji = "📸",
                        title = tr("حساب انستغرام الرسمي (Instagram)", "Official Instagram Account"),
                        actionText = tr("متابعة ↗", "Follow ↗"),
                        accentColor = SocialInstagram,
                        actionColor = StatusPinkLight,
                        themeColors = themeColors,
                        onClick = { openUrl(settingsState.instagramUrl) }
                    )
                }

                if (!settingsState.hideYoutube && settingsState.youtubeUrl.isNotBlank()) {
                    AboutSocialLinkRow(
                        emoji = "▶️",
                        title = tr("قناة يوتيوب الرسمية (YouTube)", "Official YouTube Channel"),
                        actionText = tr("اشتراك ↗", "Subscribe ↗"),
                        accentColor = SocialYoutube,
                        actionColor = StatusErrorLight,
                        themeColors = themeColors,
                        onClick = { openUrl(settingsState.youtubeUrl) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutSocialLinkRow(
    emoji: String,
    title: String,
    actionText: String,
    accentColor: Color,
    actionColor: Color,
    themeColors: VisualThemePalette,
    boldEmoji: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accentColor.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(emoji, fontSize = 16.sp, fontWeight = if (boldEmoji) FontWeight.Bold else FontWeight.Normal)
                Text(title, color = themeColors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(actionText, color = actionColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun AboutSecurityAndLegalCards(
    settingsState: AdminSettingsEntity,
    themeColors: VisualThemePalette,
    isConnected: Boolean,
    openUrl: (String) -> Unit,
    onOpenPrivacyPolicy: (() -> Unit)?,
    onOpenTermsOfService: (() -> Unit)?
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, themeColors.border.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, contentDescription = null, tint = StatusInfo, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(tr("معلومات النظام والأمان 🛡️", "System & Security Info 🛡️"), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = StatusInfo)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(tr("مستوى التشفير والحماية:", "Encryption & Protection:"), fontSize = 11.5.sp, color = themeColors.textSecondary)
                Text(
                    tr("نقل مشفّر TLS • تخزين محلي محمي", "TLS in transit • Protected storage"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = StatusSuccess
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(tr("الخوادم وقواعد البيانات:", "Backend & Database:"), fontSize = 11.5.sp, color = themeColors.textSecondary)
                Text("Firebase Cloud Firestore", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(tr("حالة المزامنة والاتصال:", "Connection & Sync Status:"), fontSize = 11.5.sp, color = themeColors.textSecondary)
                Text(
                    text = if (isConnected) tr("متصل ومحدث آنياً 🟢", "Connected & Synced 🟢") else tr("وضع العمل المحلي (أوفلاين) 🟡", "Offline Local Mode 🟡"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isConnected) StatusSuccess else StatusWarning
                )
            }
        }
    }

    val validDownloadUrl = settingsState.appDownloadUrl.trim()
    val isPlayCompliantStoreUrl = validDownloadUrl.isNotBlank() &&
        !validDownloadUrl.contains("example.com", ignoreCase = true) &&
        !validDownloadUrl.substringBefore("?").endsWith(".apk", ignoreCase = true) &&
        (validDownloadUrl.startsWith("https://", ignoreCase = true) || validDownloadUrl.startsWith("market://", ignoreCase = true))
    if (isPlayCompliantStoreUrl) {
        Button(
            onClick = { openUrl(validDownloadUrl) },
            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Share,
                contentDescription = null,
                tint = themeColors.scheme.onTertiary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = tr("🌐 فتح صفحة التطبيق الرسمية والتحديثات", "🌐 Open Official App Page & Updates"),
                color = themeColors.scheme.onTertiary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    }

    if (onOpenPrivacyPolicy != null || onOpenTermsOfService != null) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, themeColors.border.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr("📜 الشروط والسياسات القانونية:", "📜 Legal Policies & Terms:"),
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
                            border = BorderStroke(1.dp, StatusInfo.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = StatusInfo, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("سياسة الخصوصية", "Privacy Policy"), color = themeColors.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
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
                            Text(tr("شروط الاستخدام", "Terms of Use"), color = themeColors.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
