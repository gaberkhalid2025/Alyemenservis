package com.example.ui.screens.admin

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.*
import com.example.utils.VisualThemePalette

fun LazyListScope.adminSectionCustomization(
    activeSubTab: String,
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    when (activeSubTab) {
        "CUSTOM_TABS" -> adminCustomTabsPanel(viewModel, themeColors, state.customTabsListState)
        "GOLDEN_ICONS" -> adminGoldenIconsPanel(viewModel, themeColors)
        "CARD_CUSTOMIZER" -> adminCardCustomizerPanel(viewModel, themeColors)
        "NEW_SECTION_CREATOR" -> adminSectionCreatorPanel(viewModel, themeColors)
        "REG_FORMS_MANAGER" -> adminRegistrationFormsManagerPanel(viewModel, themeColors)
        "COLORS" -> {
            val settingsState = state.settingsState
            val context = state.context

            item {
                Text("🎨 القسم العاشر: التحكم المتقدم والألوان ونماذج الشروط والخط", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                Spacer(modifier = Modifier.height(4.dp))
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("تخصيص لوحة الألوان اليمينة الفاخرة للهيئات بالتفصيل (Hex Color):", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)

                        OutlinedTextField(
                            value = state.editPrimaryHex,
                            onValueChange = { state.editPrimaryHex = it },
                            label = { Text("اللون الرئيسي للبرنامج (Primary Color)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                        OutlinedTextField(
                            value = state.editSecondaryHex,
                            onValueChange = { state.editSecondaryHex = it },
                            label = { Text("اللون الثانوي للبرنامج (Secondary Color)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                        OutlinedTextField(
                            value = state.editCardBgHex,
                            onValueChange = { state.editCardBgHex = it },
                            label = { Text("لون خلفية كروت الفنيين (Card Background Hex)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                        OutlinedTextField(
                            value = state.editProviderNameHex,
                            onValueChange = { state.editProviderNameHex = it },
                            label = { Text("لون اسم مقدم الخدمة (Provider Name Color)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                        OutlinedTextField(
                            value = state.editLocationHex,
                            onValueChange = { state.editLocationHex = it },
                            label = { Text("لون خط المكان والموقع الجغرافي للشارع") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                        OutlinedTextField(
                            value = state.editRatingHex,
                            onValueChange = { state.editRatingHex = it },
                            label = { Text("لون نجمة وأرقام التقاييم والنسب الفنية") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                        OutlinedTextField(
                            value = state.editVipBadgeHex,
                            onValueChange = { state.editVipBadgeHex = it },
                            label = { Text("لون شارة VIP الذهبية المحيطة") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                        OutlinedTextField(
                            value = state.editVerifiedHex,
                            onValueChange = { state.editVerifiedHex = it },
                            label = { Text("لون الشارة الزرقاء الموثقة للدعم") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                        OutlinedTextField(
                            value = state.editRecommendedHex,
                            onValueChange = { state.editRecommendedHex = it },
                            label = { Text("لون نجمة وشريحة التوصية (Recommended Badge)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("تخصيص نمط الخطوط العربية بالدليل (RTL typography):", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        val fontOptions = listOf("cairo", "tajawal", "ibm_plex", "system")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            fontOptions.forEach { font ->
                                val isSel = state.editFontSelected == font
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSel) themeColors.accent else themeColors.surface)
                                        .clickable { state.editFontSelected = font }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(font.uppercase(), fontSize = 10.sp, color = if (isSel) themeColors.scheme.onTertiary else themeColors.textPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("تعديل أحجام وإحداثيات أيقونات الدردشة العائمة بالدعم:", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)

                        Text("1. حجم أيقونة شات المساعدة المباشرة: ${state.editChatIconSize.toInt()}dp", fontSize = 11.sp, color = Color.White)
                        Slider(value = state.editChatIconSize, onValueChange = { state.editChatIconSize = it }, valueRange = 35f..90f)

                        Text("• إحداثي الإزاحة الأفقي (X-Offset): ${state.editChatIconX.toInt()}", fontSize = 10.sp, color = themeColors.textSecondary)
                        Slider(value = state.editChatIconX, onValueChange = { state.editChatIconX = it }, valueRange = 10f..120f)

                        Text("• إحداثي الإزاحة الرأسي (Y-Offset): ${state.editChatIconY.toInt()}", fontSize = 10.sp, color = themeColors.textSecondary)
                        Slider(value = state.editChatIconY, onValueChange = { state.editChatIconY = it }, valueRange = 30f..180f)

                        Spacer(modifier = Modifier.height(6.dp))

                        Text("2. حجم أيقونة المساعد الصوتي الذكي (البوت): ${state.editAssistantIconSize.toInt()}dp", fontSize = 11.sp, color = Color.White)
                        Slider(value = state.editAssistantIconSize, onValueChange = { state.editAssistantIconSize = it }, valueRange = 35f..90f)

                        Text("• إحداثي البوت الأفقي (X-Offset): ${state.editAssistantIconX.toInt()}", fontSize = 10.sp, color = themeColors.textSecondary)
                        Slider(value = state.editAssistantIconX, onValueChange = { state.editAssistantIconX = it }, valueRange = 10f..120f)

                        Text("• إحداثي البوت الرأسي (Y-Offset): ${state.editAssistantIconY.toInt()}", fontSize = 10.sp, color = themeColors.textSecondary)
                        Slider(value = state.editAssistantIconY, onValueChange = { state.editAssistantIconY = it }, valueRange = 30f..180f)
                    }
                }
            }

            adminCustomizationRequirementsAndCardSettings(state, themeColors)

            item {
                Button(
                    onClick = {
                        val upToDateSettings = settingsState.copy(
                            customPrimaryHex = state.editPrimaryHex,
                            customSecondaryHex = state.editSecondaryHex,
                            cardBackgroundHex = state.editCardBgHex,
                            providerNameColorHex = state.editProviderNameHex,
                            locationColorHex = state.editLocationHex,
                            ratingColorHex = state.editRatingHex,
                            vipBadgeColorHex = state.editVipBadgeHex,
                            verifiedBadgeColorHex = state.editVerifiedHex,
                            recommendedBadgeColorHex = state.editRecommendedHex,
                            activeFontFamily = state.editFontSelected,
                            chatSize = state.editChatIconSize.toInt(),
                            chatXOffset = state.editChatIconX.toInt(),
                            chatYOffset = state.editChatIconY.toInt(),
                            assistantSize = state.editAssistantIconSize.toInt(),
                            assistantXOffset = state.editAssistantIconX.toInt(),
                            assistantYOffset = state.editAssistantIconY.toInt(),
                            registrationRequirements = state.requirementsListState.joinToString(","),
                            coverHeight = state.editCoverHeight.toInt(),
                            avatarSize = state.editAvatarSize.toInt(),
                            elementSpacing = state.editElementSpacing.toInt(),
                            cardPadding = state.editCardPadding.toInt(),
                            showVipBadge = state.editShowVipBadge,
                            showVerifiedBadge = state.editShowVerifiedBadge,
                            showRecommendedBadge = state.editShowRecommendedBadge,
                            showCallButton = state.editShowCallButton,
                            showWhatsappButton = state.editShowWhatsappButton,
                            showDetailsButton = state.editShowDetailsButton,
                            showBookButton = state.editShowBookButton,
                            callButtonColorHex = state.editCallButtonColorHex,
                            whatsappButtonColorHex = state.editWhatsappButtonColorHex,
                            detailsButtonColorHex = state.editDetailsButtonColorHex,
                            bookButtonColorHex = state.editBookButtonColorHex,
                            showLoyaltyBanner = state.editShowLoyaltyBanner,
                            maxWorkPhotos = state.editMaxWorkPhotos.toInt()
                        )
                        viewModel.updateBackdoorSettings(
                            appName = upToDateSettings.appName,
                            welcomeMsg = upToDateSettings.welcomeMessage,
                            footerMsg = upToDateSettings.footerMessage,
                            themeId = upToDateSettings.activeThemeId,
                            supportPhone = upToDateSettings.supportPhone,
                            supportEmail = upToDateSettings.supportEmail,
                            supportWhatsapp = upToDateSettings.supportWhatsapp,
                            isMaintenance = upToDateSettings.isMaintenanceActive,
                            hiddenFooter = upToDateSettings.hidePromoFooter,
                            botHidden = upToDateSettings.assistantHidden,
                            botSize = upToDateSettings.assistantSize,
                            chatHidden = upToDateSettings.chatHidden,
                            chatSize = upToDateSettings.chatSize,
                            radiusKm = upToDateSettings.maxSearchRadiusKm,
                            isSpeech = upToDateSettings.isSpeechSearchEnabled,
                            isDataSaver = false,
                            imgQuality = 90
                        )
                        viewModel.saveCustomSettingsState(upToDateSettings)
                        Toast.makeText(context, "تم حفظ وضبط وتعميم مظهر الدليل والأزرار والبطاقات بنجاح! 🎉", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("💾 حفظ وحقن جميع تخصيصات المظهر بالدليل الصريح والكامل", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}
