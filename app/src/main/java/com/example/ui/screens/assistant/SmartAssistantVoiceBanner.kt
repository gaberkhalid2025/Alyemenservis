package com.example.ui.screens.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.VisualThemePalette
import com.example.utils.VoiceState
import com.example.utils.VoiceStatus

@Composable
internal fun AssistantVoiceBannerCard(
    voiceState: VoiceState,
    themeColors: VisualThemePalette,
    onStartVoiceSearch: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onCancelVoice: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clickable { onStartVoiceSearch() },
        colors = CardDefaults.cardColors(
            containerColor = when (voiceState.status) {
                VoiceStatus.LISTENING -> themeColors.accent.copy(alpha = 0.14f)
                VoiceStatus.ERROR, VoiceStatus.IDLE -> themeColors.surface
            }
        ),
        border = BorderStroke(
            1.dp,
            themeColors.accent.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (voiceState.status == VoiceStatus.LISTENING) "🔴" else "🎙️", fontSize = 18.sp)
                    Column {
                        Text(
                            text = when (voiceState.status) {
                                VoiceStatus.LISTENING -> "جاري الاستماع... تحدث الآن"
                                VoiceStatus.ERROR, VoiceStatus.IDLE -> "البحث الصوتي الذكي"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.accent
                        )
                        Text(
                            text = when {
                                voiceState.status == VoiceStatus.LISTENING && voiceState.partial.isNotBlank() -> voiceState.partial
                                voiceState.status == VoiceStatus.ERROR && !voiceState.message.isNullOrBlank() -> voiceState.message.orEmpty()
                                else -> "انقر للتحدث أو اكتب سؤالك أدناه مباشرة (دعم متعدد للهجات العربية)"
                            },
                            fontSize = 9.5.sp,
                            color = themeColors.textSecondary
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (voiceState.status == VoiceStatus.LISTENING) Color(0xFFEF4444) else themeColors.accent)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (voiceState.status == VoiceStatus.LISTENING) "إيقاف" else "تحدث الآن",
                        fontSize = 9.sp,
                        maxLines = 1,
                        softWrap = false,
                        color = if (voiceState.status == VoiceStatus.LISTENING) Color.White else themeColors.scheme.onTertiary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (voiceState.status == VoiceStatus.ERROR && voiceState.canOpenSettings) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onOpenVoiceSettings() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "⚙️ فتح إعدادات الصوت",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.accent
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onCancelVoice() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "✖️ إخفاء",
                            fontSize = 10.sp,
                            color = themeColors.textSecondary
                        )
                    }
                }
            }
        }
    }
}
