package com.example.ui.screens.chat.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.models.ChatMessage
import com.example.utils.AudioPlayerManager
import com.example.utils.ChatIcons
import com.example.utils.OfflineYemenGazetteer

@Composable
internal fun ChatBubbleAudioPlayer(message: ChatMessage) {
    val context = LocalContext.current
    val currentPlayingId by AudioPlayerManager.currentPlayingId.collectAsStateWithLifecycle()
    val isAudioPlaying by AudioPlayerManager.isPlaying.collectAsStateWithLifecycle()
    val liveProgress by AudioPlayerManager.playbackProgress.collectAsStateWithLifecycle()
    val playbackSpeed by AudioPlayerManager.playbackSpeed.collectAsStateWithLifecycle()
    val isThisAudioActive = currentPlayingId == message.id && isAudioPlaying

    // Amplitudes for waveform visualization
    val defaultWaveform = remember {
        listOf(25, 45, 60, 30, 75, 90, 65, 40, 80, 50, 70, 95, 85, 60, 45, 75, 90, 55, 35, 65, 80, 50, 30, 60)
    }
    val waveformBars = remember(message.audioWaveform) {
        if (message.audioWaveform.isNotEmpty()) {
            val raw = message.audioWaveform
            if (raw.size >= 24) raw.take(24)
            else {
                val padded = raw.toMutableList()
                while (padded.size < 24) padded.add(40)
                padded
            }
        } else {
            defaultWaveform
        }
    }

    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                if (isThisAudioActive) {
                    AudioPlayerManager.pause()
                } else if (currentPlayingId == message.id) {
                    AudioPlayerManager.resume()
                } else {
                    val source = message.mediaUrl.ifBlank { message.attachment?.url.orEmpty() }
                    AudioPlayerManager.play(message.id, source, context)
                }
            },
            modifier = Modifier.size(48.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .background(if (isThisAudioActive) scheme.primary else Color.White.copy(alpha = 0.2f), CircleShape)
            ) {
                Icon(
                    imageVector = if (isThisAudioActive) ChatIcons.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isThisAudioActive) "إيقاف مؤقت" else "تشغيل التسجيل",
                    tint = if (isThisAudioActive) scheme.onPrimary else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            val progress = if (currentPlayingId == message.id) liveProgress else 0f
            val activeBarColor = if (isThisAudioActive) scheme.primary else scheme.tertiary
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val barWidth = 3.dp.toPx()
                    val barSpacing = 2.5.dp.toPx()
                    val totalWidth = waveformBars.size * (barWidth + barSpacing)
                    val startX = (size.width - totalWidth).coerceAtLeast(0f) / 2f

                    waveformBars.forEachIndexed { index, amp ->
                        val barHeight = ((amp / 100f) * size.height).coerceAtLeast(4.dp.toPx())
                        val x = startX + index * (barWidth + barSpacing)
                        val y = (size.height - barHeight) / 2f
                        val barProgressFraction = index.toFloat() / waveformBars.size.toFloat()
                        val barColor = if (barProgressFraction <= progress) {
                            activeBarColor
                        } else {
                            Color.White.copy(alpha = 0.3f)
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message.message.ifBlank { "تسجيل صوتي 🎤" },
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal
                )
                Surface(
                    onClick = { AudioPlayerManager.cyclePlaybackSpeed() },
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        text = if (playbackSpeed == 1.0f) "1x" else "${playbackSpeed}x",
                        color = scheme.primary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
}

@Composable
internal fun ChatBubbleLocationCard(
    message: ChatMessage,
    onOpenLocationInApp: ((lat: Double, lng: Double, label: String, startNavigation: Boolean) -> Unit)?
) {
    val context = LocalContext.current
    val parsedCoords = remember(message.mediaUrl, message.message) {
        OfflineYemenGazetteer.parseCoordinates(message.mediaUrl)
            ?: OfflineYemenGazetteer.parseCoordinates(message.message)
    }
    val locationLabel = remember(message.mediaUrl, message.message) {
        OfflineYemenGazetteer.extractLocationLabel(message.mediaUrl)
            ?: message.message.removePrefix("📍").trim().ifBlank { "موقع جغرافي مباشر" }
    }
    val isLiveLocation = message.message.contains("مباشر") || message.mediaUrl.contains("live=1")
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isLiveLocation) scheme.primary.copy(alpha = 0.7f) else scheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clickable {
                if (parsedCoords != null && onOpenLocationInApp != null) {
                    onOpenLocationInApp(parsedCoords.first, parsedCoords.second, locationLabel, false)
                } else {
                    Toast.makeText(context, "تعذر استخراج إحداثيات الموقع", Toast.LENGTH_SHORT).show()
                }
            }
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(scheme.primaryContainer, scheme.surface)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isLiveLocation) {
                    Surface(
                        color = scheme.primary.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    ) {
                        Text(
                            "🟢 موقع حي مباشر",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "موقع جغرافي",
                        tint = scheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = locationLabel,
                        color = scheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (parsedCoords != null) {
                        Text(
                            text = OfflineYemenGazetteer.formatCoordinates(parsedCoords.first, parsedCoords.second),
                            color = scheme.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                    } else {
                        Text(
                            text = "اضغط لعرض الموقع على خريطة التطبيق",
                            color = scheme.primary,
                            fontSize = 10.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🗺️ عرض على خريطة التطبيق",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.primary
                )
                if (parsedCoords != null && onOpenLocationInApp != null) {
                    Surface(
                        color = scheme.primary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, scheme.primary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                onOpenLocationInApp(parsedCoords.first, parsedCoords.second, locationLabel, true)
                            }
                    ) {
                        Text(
                            text = "🧭 ملاحة التوصيل الآن",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Text(
                        text = "خريطة التطبيق 🧭",
                        fontSize = 10.sp,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun ChatBubbleVideoCard(message: ChatMessage) {
    if (message.mediaUrl.isNotBlank()) {
        val context = LocalContext.current
        val scheme = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(Uri.parse(message.mediaUrl), "video/*")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "تشغيل الفيديو عبر").apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                    } catch (e: Exception) {
                        Toast.makeText(context, "تعذر تشغيل الفيديو: لا يوجد مشغل مناسب", Toast.LENGTH_SHORT).show()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "تشغيل الفيديو",
                    tint = scheme.onPrimary,
                    modifier = Modifier
                        .size(48.dp)
                        .background(scheme.primary, CircleShape)
                        .padding(8.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "اضغط لتشغيل الفيديو 🎥",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
internal fun ChatBubbleFileCard(message: ChatMessage) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val fileUrl = message.mediaUrl.ifBlank { message.attachment?.url.orEmpty() }
    val fileName = message.message.ifBlank { message.attachment?.fileName?.ifBlank { "ملف مرفق" } ?: "ملف مرفق" }
    Surface(
        color = scheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
            .clickable {
                if (fileUrl.isBlank()) {
                    Toast.makeText(context, "رابط الملف غير متاح حالياً", Toast.LENGTH_SHORT).show()
                } else {
                    try {
                        val mime = when {
                            fileName.endsWith(".pdf", true) -> "application/pdf"
                            fileName.endsWith(".doc", true) || fileName.endsWith(".docx", true) -> "application/msword"
                            else -> "*/*"
                        }
                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(Uri.parse(fileUrl), mime)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(viewIntent, "فتح الملف باستخدام").apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                    } catch (e: Exception) {
                        Toast.makeText(context, "تعذر فتح الملف على هذا الجهاز", Toast.LENGTH_SHORT).show()
                    }
                }
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("📎", fontSize = 18.sp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = fileName,
                    color = scheme.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (fileUrl.isNotBlank()) "اضغط للفتح أو التحميل 📥" else "جاري التحضير...",
                    color = scheme.onSurfaceVariant,
                    fontSize = 10.sp
                )
            }
        }
    }
}
