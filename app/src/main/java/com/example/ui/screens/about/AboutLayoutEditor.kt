package com.example.ui.screens.about

import androidx.compose.foundation.BorderStroke
import com.example.ui.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AdminSettingsEntity
import com.example.ui.theme.*
import com.example.utils.VisualThemePalette

/**
 * 👑 لوحة تحكم كاملة للأدمن في شاشة "معلومات عن التطبيق"
 * تتيح التحكم في:
 * 1. أرقام الواتساب والهاتف والبريد الإلكتروني
 * 2. روابط التيليجرام، فيسبوك، تويتر/إكس، انستغرام، يوتيوب، والموقع الإلكتروني
 * 3. رابط تحميل وتحديث التطبيق (APK)
 * 4. إظهار أو إخفاء أي وسيلة تواصل
 * 5. ترتيب عناصر الشاشة والنص التعريفي المخصص
 */
@Composable
fun AboutLayoutEditor(
    settingsState: AdminSettingsEntity,
    themeColors: VisualThemePalette,
    viewModel: AboutViewModel,
    modifier: Modifier = Modifier
) {
    var isEditingAboutPanel by remember { mutableStateOf(false) }

    // Form states
    var whatsappTemp by remember(settingsState.supportWhatsapp) { mutableStateOf(settingsState.supportWhatsapp) }
    var phoneTemp by remember(settingsState.supportPhone) { mutableStateOf(settingsState.supportPhone) }
    var emailTemp by remember(settingsState.supportEmail) { mutableStateOf(settingsState.supportEmail) }

    var telegramTemp by remember(settingsState.telegramUrl) { mutableStateOf(settingsState.telegramUrl) }
    var twitterTemp by remember(settingsState.twitterUrl) { mutableStateOf(settingsState.twitterUrl) }
    var facebookTemp by remember(settingsState.facebookUrl) { mutableStateOf(settingsState.facebookUrl) }
    var websiteTemp by remember(settingsState.websiteUrl) { mutableStateOf(settingsState.websiteUrl) }
    var instagramTemp by remember(settingsState.instagramUrl) { mutableStateOf(settingsState.instagramUrl) }
    var youtubeTemp by remember(settingsState.youtubeUrl) { mutableStateOf(settingsState.youtubeUrl) }
    var downloadUrlTemp by remember(settingsState.appDownloadUrl) { mutableStateOf(settingsState.appDownloadUrl) }

    var appNameTemp by remember(settingsState.appName) { mutableStateOf(settingsState.appName) }
    var appVersionTemp by remember(settingsState.appVersion) { mutableStateOf(settingsState.appVersion) }
    var customTextTemp by remember(settingsState.aboutCustomInfo) { mutableStateOf(settingsState.aboutCustomInfo) }

    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, StatusVipGold),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("👑", fontSize = 16.sp)
                    Text(
                        text = tr("تحكم الإدارة الكامل في شاشة (عن التطبيق)", "Admin Full Control: About Screen"),
                        color = StatusVipGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                IconButton(
                    onClick = {
                        isEditingAboutPanel = !isEditingAboutPanel
                        viewModel.setEditingMode(isEditingAboutPanel)
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Text(if (isEditingAboutPanel) "🔽" else "⚙️", fontSize = 14.sp)
                }
            }

            if (isEditingAboutPanel) {
                HorizontalDivider(color = themeColors.border.copy(alpha = 0.35f))

                // Section A: Contact Info (WhatsApp, Phone, Email)
                Text(
                    text = tr("📞 أرقام التواصل وواتساب الدعم الفني:", "📞 Support Contact Numbers & WhatsApp:"),
                    color = StatusSuccess,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = whatsappTemp,
                    onValueChange = { whatsappTemp = it },
                    label = { Text(tr("رقم واتساب الدعم الفني (مثال: 967777000000+)", "Support WhatsApp (e.g. +967777000000)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = themeColors.textPrimary)
                )
                OutlinedTextField(
                    value = phoneTemp,
                    onValueChange = { phoneTemp = it },
                    label = { Text(tr("رقم الاتصال المباشر (مثال: 777000000)", "Direct Phone Number (e.g. 777000000)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = themeColors.textPrimary)
                )
                OutlinedTextField(
                    value = emailTemp,
                    onValueChange = { emailTemp = it },
                    label = { Text(tr("البريد الإلكتروني للدعم", "Support Email")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, color = themeColors.textPrimary)
                )
                Button(
                    onClick = {
                        viewModel.updateContactInfo(whatsappTemp, phoneTemp, emailTemp)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(tr("💾 حفظ أرقام ووسائل الدعم", "💾 Save Support Contacts"), color = OnColorLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(color = themeColors.border.copy(alpha = 0.35f))

                // Section B: Social Media & Website URLs + Visibility
                Text(
                    text = tr("🌐 روابط التواصل الاجتماعي والموقع الإلكتروني:", "🌐 Social Media & Website Links:"),
                    color = StatusInfo,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )

                // Telegram
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = telegramTemp,
                        onValueChange = { telegramTemp = it },
                        label = { Text(tr("رابط قناة / حساب تيليجرام (Telegram)", "Telegram Channel / Account URL")) },
                        modifier = Modifier.weight(1f),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = themeColors.textPrimary)
                    )
                    Checkbox(
                        checked = !settingsState.hideTelegram,
                        onCheckedChange = { isVisible -> viewModel.toggleSocialVisibility("TELEGRAM", !isVisible) }
                    )
                }

                // Website
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = websiteTemp,
                        onValueChange = { websiteTemp = it },
                        label = { Text(tr("رابط الموقع الإلكتروني (Website)", "Official Website URL")) },
                        modifier = Modifier.weight(1f),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = themeColors.textPrimary)
                    )
                    Checkbox(
                        checked = !settingsState.hideWebsite,
                        onCheckedChange = { isVisible -> viewModel.toggleSocialVisibility("WEBSITE", !isVisible) }
                    )
                }

                // Facebook
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = facebookTemp,
                        onValueChange = { facebookTemp = it },
                        label = { Text(tr("رابط صفحة فيسبوك (Facebook)", "Facebook Page URL")) },
                        modifier = Modifier.weight(1f),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = themeColors.textPrimary)
                    )
                    Checkbox(
                        checked = !settingsState.hideFacebook,
                        onCheckedChange = { isVisible -> viewModel.toggleSocialVisibility("FACEBOOK", !isVisible) }
                    )
                }

                // Twitter / X
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = twitterTemp,
                        onValueChange = { twitterTemp = it },
                        label = { Text(tr("رابط حساب تويتر / إكس (Twitter/X)", "X / Twitter URL")) },
                        modifier = Modifier.weight(1f),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = themeColors.textPrimary)
                    )
                    Checkbox(
                        checked = !settingsState.hideTwitter,
                        onCheckedChange = { isVisible -> viewModel.toggleSocialVisibility("TWITTER", !isVisible) }
                    )
                }

                // Instagram
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = instagramTemp,
                        onValueChange = { instagramTemp = it },
                        label = { Text(tr("رابط حساب انستغرام (Instagram)", "Instagram URL")) },
                        modifier = Modifier.weight(1f),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = themeColors.textPrimary)
                    )
                    Checkbox(
                        checked = !settingsState.hideInstagram,
                        onCheckedChange = { isVisible -> viewModel.toggleSocialVisibility("INSTAGRAM", !isVisible) }
                    )
                }

                // YouTube
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = youtubeTemp,
                        onValueChange = { youtubeTemp = it },
                        label = { Text(tr("رابط قناة يوتيوب (YouTube)", "YouTube Channel URL")) },
                        modifier = Modifier.weight(1f),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = themeColors.textPrimary)
                    )
                    Checkbox(
                        checked = !settingsState.hideYoutube,
                        onCheckedChange = { isVisible -> viewModel.toggleSocialVisibility("YOUTUBE", !isVisible) }
                    )
                }

                // Official Store / Web Share URL (Play-compliant)
                OutlinedTextField(
                    value = downloadUrlTemp,
                    onValueChange = { downloadUrlTemp = it },
                    label = { Text(tr("رابط التطبيق الرسمي على المتجر / صفحة التحميل الرسمية", "Official Store / App Page URL")) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = themeColors.textPrimary)
                )

                Button(
                    onClick = {
                        viewModel.updateSocialLinks(
                            telegram = telegramTemp,
                            twitter = twitterTemp,
                            facebook = facebookTemp,
                            website = websiteTemp,
                            instagram = instagramTemp,
                            youtube = youtubeTemp,
                            downloadUrl = downloadUrlTemp
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusInfo),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(tr("💾 حفظ روابط التواصل والموقع", "💾 Save Social & Website Links"), color = OnColorLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(color = themeColors.border.copy(alpha = 0.35f))

                // Section C: App Identity & Custom Description
                Text(
                    text = tr("📝 هوية التطبيق والنص التعريفي:", "📝 App Identity & Custom Bio:"),
                    color = themeColors.accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = appNameTemp,
                    onValueChange = { appNameTemp = it },
                    label = { Text(tr("اسم التطبيق المعروض", "Displayed App Name")) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = themeColors.textPrimary)
                )
                OutlinedTextField(
                    value = appVersionTemp,
                    onValueChange = { appVersionTemp = it },
                    label = { Text(tr("رقم وتسمية الإصدار (مثال: v2.5.0 Gold Edition)", "Version Label (e.g. v2.5.0 Gold Edition)")) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = themeColors.textPrimary)
                )
                OutlinedTextField(
                    value = customTextTemp,
                    onValueChange = { customTextTemp = it },
                    label = { Text(tr("النص التعريفي المخصص في شاشة عن التطبيق", "Custom About Screen Description")) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = themeColors.textPrimary)
                )
                Button(
                    onClick = {
                        viewModel.updateAppIdentityAndInfo(appNameTemp, appVersionTemp, customTextTemp)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusVipGold),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(tr("💾 حفظ النص وهوية التطبيق", "💾 Save App Identity & Text"), color = OnColorDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(color = themeColors.border.copy(alpha = 0.35f))

                // Section D: Layout Order
                Text(
                    text = tr("🔀 ترتيب ظهور العناصر في شاشة (عن التطبيق):", "🔀 About Screen Element Order:"),
                    color = themeColors.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )

                val keyLabels = mapOf(
                    "COVER" to tr("🖼️ غلاف التطبيق", "🖼️ App Cover"),
                    "LOGO" to tr("🔴 شعار WAM", "🔴 App Logo"),
                    "TITLE" to tr("🏷️ اسم وإصدار التطبيق", "🏷️ App Name & Version"),
                    "ANNOUNCEMENT" to tr("📢 إعلان المنصة", "📢 Platform Announcement"),
                    "ABOUT_CARD" to tr("ℹ️ كارت نبذة عن التطبيق", "ℹ️ About App Card"),
                    "DOWNLOAD_BTN" to tr("🌐 زر صفحة التطبيق الرسمية", "🌐 Official App Page Button"),
                    "CONTACTS" to tr("📞 أرقام وتثبيت الدعم (واتساب واتصال)", "📞 Support Contacts (WhatsApp & Call)"),
                    "SOCIALS" to tr("🌐 شبكات التواصل الاجتماعي", "🌐 Social Media Channels")
                )

                val currentList = remember(settingsState.aboutLayoutOrder) {
                    settingsState.aboutLayoutOrder
                        .split(",")
                        .map { it.trim().uppercase() }
                        .filter { it.isNotEmpty() }
                }

                currentList.forEachIndexed { index, k ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(themeColors.surface, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(keyLabels[k] ?: k, color = themeColors.textPrimary, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (index > 0) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(themeColors.primary)
                                        .clickable {
                                            viewModel.moveItem(index, moveUp = true)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Text(tr("⬆️ تقديم", "⬆️ Move Up"), color = themeColors.scheme.onPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (index < currentList.size - 1) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(themeColors.secondary)
                                        .clickable {
                                            viewModel.moveItem(index, moveUp = false)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Text(tr("⬇️ تأخير", "⬇️ Move Down"), color = themeColors.scheme.onSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
