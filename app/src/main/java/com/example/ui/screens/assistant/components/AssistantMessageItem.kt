package com.example.ui.screens.assistant.components

import androidx.compose.foundation.BorderStroke
import com.example.ui.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.VoiceManager
import com.example.data.*
import com.example.ui.MainViewModel
import com.example.ui.ProviderCard
import com.example.ui.screens.assistant.AssistantMessage
import com.example.ui.screens.entities.PropertyCard
import com.example.ui.screens.entities.StoreItemCard
import com.example.utils.VisualThemePalette

/**
 * 💬 AssistantMessageItem
 * Message card rendering user and assistant text, action buttons, TTS button, and suggested provider cards.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AssistantMessageItem(
    msg: AssistantMessage,
    themeColors: VisualThemePalette,
    viewModel: MainViewModel,
    onRequestQuickService: () -> Unit,
    onNavigateToMap: () -> Unit,
    onChatOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    onRetryQuery: (() -> Unit)? = null,
    onUseLocalGuide: (() -> Unit)? = null
) {
    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
    var reactionState by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Boolean?>(null) }
    var isSpeakingThis by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    DisposableEffect(msg.id) {
        onDispose {
            if (isSpeakingThis) {
                runCatching { VoiceManager.stop() }
                isSpeakingThis = false
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        msg.isUser -> themeColors.primary
                        msg.isError -> Color(0xFFEF4444).copy(alpha = 0.10f)
                        else -> themeColors.surface
                    }
                ),
                shape = RoundedCornerShape(
                    topStart = 12.dp,
                    topEnd = 12.dp,
                    bottomStart = if (msg.isUser) 12.dp else 2.dp,
                    bottomEnd = if (msg.isUser) 2.dp else 12.dp
                ),
                border = BorderStroke(
                    1.dp,
                    when {
                        msg.isUser -> themeColors.primary
                        msg.isError -> Color(0xFFEF4444).copy(alpha = 0.55f)
                        else -> themeColors.border
                    }
                ),
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (!msg.isUser && msg.safetyLevel.equals("HIGH", ignoreCase = true)) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFEF4444).copy(alpha = 0.16f)),
                            border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "🚨 تنبيه أمان عالٍ — لا تحاول الإصلاح يدوياً",
                                    color = Color(0xFFEF4444),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!msg.safetyWarning.isNullOrBlank()) {
                                    Text(
                                        text = msg.safetyWarning,
                                        color = themeColors.textPrimary,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = msg.text,
                        fontSize = 12.sp,
                        color = if (msg.isUser) themeColors.scheme.onPrimary else themeColors.textPrimary,
                        lineHeight = 18.sp
                    )

                    if (msg.isError && !msg.isUser && (onRetryQuery != null || onUseLocalGuide != null)) {
                        Spacer(modifier = Modifier.height(8.dp))
                        androidx.compose.foundation.layout.FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (onRetryQuery != null) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(themeColors.accent.copy(alpha = 0.18f))
                                        .border(0.8.dp, themeColors.accent, RoundedCornerShape(8.dp))
                                        .clickable { onRetryQuery() }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("🔄 إعادة المحاولة", fontSize = 10.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (onUseLocalGuide != null) {
                                val guideTint = MaterialTheme.colorScheme.tertiary
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(guideTint.copy(alpha = 0.16f))
                                        .border(0.8.dp, guideTint, RoundedCornerShape(8.dp))
                                        .clickable { onUseLocalGuide() }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("📖 عرض الدليل المحلي", fontSize = 10.sp, color = guideTint, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if (!msg.isUser && !msg.isError) {
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = themeColors.border)
                        Spacer(modifier = Modifier.height(6.dp))

                        // Upgraded Interactive Buttons Row under every reply
                        androidx.compose.foundation.layout.FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // 1. Request Now
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFEF4444).copy(alpha = 0.15f))
                                    .border(0.8.dp, Color(0xFFEF4444).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                    .clickable { onRequestQuickService() }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("⚡ اطلب الآن", fontSize = 9.sp, color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                            }

                            // 2. Show on Map
                            // عرض الموقع على الخريطة الداخلية دون تغيير إحداثيات GPS الفعلية للمستخدم
                            val scheme = MaterialTheme.colorScheme
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(scheme.tertiary.copy(alpha = 0.14f))
                                    .border(0.8.dp, scheme.tertiary.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                    .clickable {
                                        val firstEntity = msg.matchedEntities.orEmpty().filterNotNull().firstOrNull()
                                        when (firstEntity) {
                                            is ProviderEntity -> {
                                                if (com.example.utils.LandmarkAddress.isValid(firstEntity.latitude, firstEntity.longitude)) {
                                                    viewModel.openInAppMap(
                                                        latitude = firstEntity.latitude,
                                                        longitude = firstEntity.longitude,
                                                        label = firstEntity.name,
                                                        startNavigation = false
                                                    )
                                                } else {
                                                    viewModel.selectedProvider = firstEntity
                                                }
                                            }
                                            is StoreEntity -> {
                                                if (com.example.utils.LandmarkAddress.isValid(firstEntity.latitude, firstEntity.longitude)) {
                                                    viewModel.openInAppMap(
                                                        latitude = firstEntity.latitude,
                                                        longitude = firstEntity.longitude,
                                                        label = firstEntity.name,
                                                        startNavigation = false
                                                    )
                                                } else {
                                                    viewModel.selectedStore = firstEntity
                                                }
                                            }
                                            is PropertyEntity -> {
                                                if (com.example.utils.LandmarkAddress.isValid(firstEntity.latitude, firstEntity.longitude)) {
                                                    viewModel.openInAppMap(
                                                        latitude = firstEntity.latitude,
                                                        longitude = firstEntity.longitude,
                                                        label = firstEntity.title,
                                                        startNavigation = false
                                                    )
                                                } else {
                                                    viewModel.selectedProperty = firstEntity
                                                }
                                            }
                                        }
                                        onNavigateToMap()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("📍 الخريطة", fontSize = 9.sp, color = scheme.tertiary, fontWeight = FontWeight.Bold)
                            }

                            // 3. Direct Chat (توجيه المحادثة للكيان المطابق أو الدعم الفني كملجأ أخير)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF3B82F6).copy(alpha = 0.15f))
                                    .border(0.8.dp, Color(0xFF3B82F6).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                    .clickable {
                                        val firstEntity = msg.matchedEntities.orEmpty()
                                            .filterNotNull()
                                            .firstOrNull()
                                        if (firstEntity != null) {
                                            when (firstEntity) {
                                                is ProviderEntity -> viewModel.openDirectChat(
                                                    targetUserId = firstEntity.id,
                                                    targetUserName = firstEntity.name,
                                                    relatedEntityId = firstEntity.id,
                                                    relatedEntityType = "PROVIDER"
                                                )
                                                is StoreEntity -> {
                                                    val resolvedStoreType = when {
                                                        firstEntity.sectionId.equals("restaurants", ignoreCase = true) -> "RESTAURANT"
                                                        firstEntity.sectionId.equals("medical", ignoreCase = true) -> "MEDICAL"
                                                        firstEntity.sectionId.equals("malls", ignoreCase = true) ||
                                                            firstEntity.categoryId.equals("malls", ignoreCase = true) ||
                                                            firstEntity.providerType.equals("MALL", ignoreCase = true) -> "MALL"
                                                        else -> "STORE"
                                                    }
                                                    viewModel.openDirectChat(
                                                        targetUserId = firstEntity.id,
                                                        targetUserName = firstEntity.name,
                                                        relatedEntityId = firstEntity.id,
                                                        relatedEntityType = resolvedStoreType
                                                    )
                                                }
                                                is PropertyEntity -> viewModel.openDirectChat(
                                                    targetUserId = firstEntity.id,
                                                    targetUserName = firstEntity.title,
                                                    relatedEntityId = firstEntity.id,
                                                    relatedEntityType = "PROPERTY"
                                                )
                                                else -> onChatOpen("support_channel_id")
                                            }
                                        } else {
                                            onChatOpen("support_channel_id")
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("💬 دردش", fontSize = 9.sp, color = Color(0xFF3B82F6), fontWeight = FontWeight.Bold)
                            }

                            // 4. Copy Reply Text
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF8B5CF6).copy(alpha = 0.15f))
                                    .border(0.8.dp, Color(0xFF8B5CF6).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                    .clickable {
                                        try {
                                            clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(msg.text))
                                        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AssistantMessageItem", ignoredErr) }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("📋 نسخ", fontSize = 9.sp, color = Color(0xFF8B5CF6), fontWeight = FontWeight.Bold)
                            }

                            // 5. Thumbs Up
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (reactionState == true) scheme.tertiary.copy(alpha = 0.28f) else scheme.surfaceVariant)
                                    .clickable { reactionState = if (reactionState == true) null else true }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("👍", fontSize = 10.sp)
                            }

                            // 6. Thumbs Down
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (reactionState == false) scheme.error.copy(alpha = 0.28f) else scheme.surfaceVariant)
                                    .clickable { reactionState = if (reactionState == false) null else false }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text("👎", fontSize = 10.sp)
                            }

                            // 7. TTS Voice Audio Play/Stop Button
                            val msgContext = androidx.compose.ui.platform.LocalContext.current
                            IconButton(
                                onClick = {
                                    try {
                                        if (isSpeakingThis) {
                                            VoiceManager.stop()
                                            isSpeakingThis = false
                                        } else {
                                            VoiceManager.init(msgContext)
                                            VoiceManager.isSpeakingCallback = { active ->
                                                isSpeakingThis = active
                                            }
                                            isSpeakingThis = true
                                            VoiceManager.speak(msg.text, utteranceId = "msg_${msg.id}")
                                        }
                                    } catch (_: Exception) {
                                        isSpeakingThis = false
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSpeakingThis) Icons.Default.Close else Icons.Default.PlayArrow,
                                    contentDescription = if (isSpeakingThis) "إيقاف القراءة الصوتية" else "استماع",
                                    tint = if (isSpeakingThis) Color(0xFFEF4444) else themeColors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        val safeEntities = msg.matchedEntities.orEmpty().filterNotNull()
        if (safeEntities.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "👇 عثرت لك على النتائج التالية لطلبك:",
                fontSize = 11.sp,
                color = themeColors.accent,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                safeEntities.forEach { entity ->
                    when (entity) {
                        is ProviderEntity -> {
                            ProviderCard(
                                provider = entity,
                                themeColors = themeColors,
                                viewModel = viewModel,
                                onChatOpen = onChatOpen
                            )
                        }
                        is StoreEntity -> {
                            StoreItemCard(
                                store = entity,
                                themeColors = themeColors,
                                onClick = {
                                    viewModel.selectedStore = entity
                                    viewModel.navigateToScreen(AppScreens.STORE_DETAILS)
                                },
                                onChatClick = { onChatOpen(entity.id) },
                                onRequestServiceClick = {
                                    viewModel.selectedStore = entity
                                    viewModel.navigateToScreen(AppScreens.QUICK_SERVICE_REQUEST)
                                }
                            )
                        }
                        is PropertyEntity -> {
                            PropertyCard(
                                property = entity,
                                themeColors = themeColors,
                                onClick = {
                                    viewModel.selectedProperty = entity
                                    viewModel.navigateToScreen(AppScreens.PROPERTY_DETAILS)
                                },
                                onChatClick = { onChatOpen(entity.id) },
                                onRequestInspectionClick = {
                                    viewModel.selectedProperty = entity
                                    viewModel.navigateToScreen(AppScreens.QUICK_SERVICE_REQUEST)
                                }
                            )
                        }
                        is JobEntity -> {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.openBrowserTab("الوظائف")
                                        viewModel.navigateToScreen(AppScreens.USER_BROWSE)
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "💼 ${entity.title}",
                                        color = themeColors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "${entity.companyName.ifBlank { "فرصة وظيفية" }} • ${entity.jobType}",
                                        color = themeColors.accent,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = "📍 ${entity.address.ifBlank { entity.cityId.ifBlank { "اليمن" } }} | 💰 ${entity.salary.ifBlank { "يحدد عند المقابلة" }}",
                                        color = themeColors.textSecondary,
                                        fontSize = 10.5.sp
                                    )
                                    if (entity.phone.isNotBlank()) {
                                        Text(
                                            text = "💬 تواصل الآن مع المعلن",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .padding(top = 4.dp)
                                                .heightIn(min = 48.dp)
                                                .clickable { onChatOpen(entity.ownerId.ifBlank { entity.phone }) }
                                                .padding(vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
