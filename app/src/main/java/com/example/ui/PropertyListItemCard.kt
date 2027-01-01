package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.*
import com.example.ui.theme.*
import com.example.utils.*

@Composable
fun PropertyListItemCard(
    prop: PropertyEntity,
    themeColors: VisualThemePalette,
    onClick: () -> Unit,
    viewModel: MainViewModel,
    onChatClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()
    val firstImage = remember(prop.images) { prop.images.firstOrNull { it.isNotBlank() }.orEmpty() }

    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .border(
                1.dp,
                if (prop.isPinned) themeColors.accent else themeColors.accent.copy(alpha = 0.08f),
                RoundedCornerShape(8.dp)
            )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(themeColors.surface)
            ) {
                if (firstImage.isNotBlank()) {
                    com.example.ui.components.SmartAsyncImage(
                        model = firstImage,
                        contentDescription = prop.title,
                        modifier = Modifier.fillMaxSize(),
                        fallbackEmoji = "🏠"
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(themeColors.primary.copy(alpha = 0.1f))
                    ) {
                        Text(
                            tr("🏠 لا توجد صور مرفقة", "🏠 No photos attached"),
                            modifier = Modifier.align(Alignment.Center),
                            color = themeColors.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                // Type Badge (Rent/Sale)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(if (prop.type == "rent") StatusSky else StatusSuccessGreen, RoundedCornerShape(bottomStart = 8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (prop.type == "rent") tr("للإيجار", "For Rent") else tr("للبيع", "For Sale"),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnColorLight
                    )
                }

                if (prop.isPinned) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .background(themeColors.accent, RoundedCornerShape(bottomEnd = 8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(tr("📌 متميز", "📌 Featured"), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = themeColors.scheme.onTertiary)
                    }
                }

                if (!prop.isActive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .background(StatusError)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(tr("قيد التحقق", "Under Review"), fontSize = 8.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                    }
                }
            }

            Column(modifier = Modifier.padding(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(prop.title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    if (prop.isVip && settingsState.showVipBadge) {
                        Box(
                            modifier = Modifier
                                .background(StatusAmberDark, RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text("🏆 VIP", fontSize = 8.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    if (prop.isVerified) {
                        Box(
                            modifier = Modifier
                                .background(StatusInfo, RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(tr("✅ موثق", "✅ Verified"), fontSize = 8.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    if (prop.isRecommended) {
                        Box(
                            modifier = Modifier
                                .background(StatusPink, RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(tr("💖 موصى به", "💖 Recommended"), fontSize = 8.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(prop.description, fontSize = 10.sp, color = themeColors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(tr("سعر الطلب:", "Asking Price:"), fontSize = 8.sp, color = themeColors.textSecondary)
                        Text("🔽 ${prop.price} ${prop.currency}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = StatusSuccess)
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .background(themeColors.secondary.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = tr("📍 الحي: ${prop.localNeighborhood}", "📍 Area: ${prop.localNeighborhood}"),
                                fontSize = 9.sp,
                                color = themeColors.scheme.onSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                HorizontalDivider(color = themeColors.border.copy(alpha = 0.35f), modifier = Modifier.padding(top = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (settingsState.showCallButton) {
                        Button(
                            onClick = {
                                if (prop.phone.isNotBlank()) {
                                    SosDispatcher.safeStart(context, SosDispatcher.dialIntent(prop.phone))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text(tr("📞 اتصال", "📞 Call"), fontSize = 10.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (settingsState.showInstantChatButton) {
                        Button(
                            onClick = {
                                if (onChatClick != null) {
                                    onChatClick()
                                } else {
                                    val targetUid = prop.ownerId.ifBlank { prop.phone.ifBlank { prop.id } }
                                    viewModel.openDirectChat(
                                        targetUserId = targetUid,
                                        targetUserName = prop.title,
                                        relatedEntityId = prop.id,
                                        relatedEntityType = "PROPERTY"
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSky),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text(tr("💬 محادثة", "💬 Chat"), fontSize = 10.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (AgoraVoiceManager.isVoiceCallAvailableToUsers(settingsState)) {
                        Button(
                            onClick = {
                                viewModel.startVoiceCall(prop.title, trText("صاحب العقار HD", "Property Owner HD", isEn))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusInfoStrong),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text(tr("🎙️ صوتية", "🎙️ Voice"), fontSize = 10.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
