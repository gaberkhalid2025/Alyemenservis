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
                        Text("🏠 لا توجد صور مرفقة", modifier = Modifier.align(Alignment.Center), color = Color.Gray, fontSize = 11.sp)
                    }
                }

                // Type Badge (Rent/Sale)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(if (prop.type == "rent") Color(0xFF0284C7) else Color(0xFF16A34A), RoundedCornerShape(bottomStart = 8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (prop.type == "rent") "للإيجار" else "للبيع",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                if (prop.isPinned) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .background(themeColors.accent, RoundedCornerShape(bottomEnd = 8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("📌 متميز", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                    }
                }

                if (!prop.isActive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .background(Color.Red)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("قيد التحقق", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            Column(modifier = Modifier.padding(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(prop.title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    if (prop.isVip) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFD97706), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text("🏆 VIP", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    if (prop.isVerified) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xFF3B82F6), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text("✅ موثق", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    if (prop.isRecommended) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFEC4899), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text("💖 موصى به", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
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
                        Text("سعر الطلب:", fontSize = 8.sp, color = themeColors.textSecondary)
                        Text("🔽 ${prop.price} ${prop.currency}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "📍 الحي: ${prop.localNeighborhood}",
                                fontSize = 9.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color.Gray.copy(alpha = 0.2f), modifier = Modifier.padding(top = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (settingsState.showCallButton) {
                        Button(
                            onClick = {
                                if (prop.phone.isNotBlank()) {
                                    com.example.utils.SosDispatcher.safeStart(context, com.example.utils.SosDispatcher.dialIntent(prop.phone))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text("📞 اتصال", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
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
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        Text("💬 محادثة", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    if (com.example.utils.AgoraVoiceManager.isVoiceCallAvailableToUsers(settingsState)) {
                        Button(
                            onClick = {
                                viewModel.startVoiceCall(prop.title, "صاحب العقار HD")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text("🎙️ صوتية", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
