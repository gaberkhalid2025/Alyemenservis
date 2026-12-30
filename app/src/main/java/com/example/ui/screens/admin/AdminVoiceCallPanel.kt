package com.example.ui.screens.admin

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.layout.*
import com.example.ui.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.MainViewModel
import com.example.utils.PermissionGuard
import com.example.utils.RoleManager
import com.example.utils.VisualThemePalette

/**
 * 🎙️ إدارة ميزة المكالمات الصوتية والاتصال السحابي (Voice Calls Admin Panel)
 * تتيح التحكم بمكتبات الاتصال الصوتي المستقبلية وحالة التفعيل لتوفير حجم الحزمة والبيانات
 */
@Composable
fun AdminVoiceCallPanel(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val adminRoleStr by viewModel.adminRole.collectAsStateWithLifecycle()
    val supervisorPermissions by viewModel.authViewModel.currentSupervisorPermissions.collectAsStateWithLifecycle()
    if (!PermissionGuard.hasPermission(
            role = RoleManager.fromRoleString(adminRoleStr),
            permission = "VOICE_CALLS_PANEL",
            supervisorGrantedPermissions = supervisorPermissions
        )
    ) {
        PermissionGuard.UnauthorizedView()
        return
    }

    val canToggleVoiceService = PermissionGuard.canPerformAction(adminRoleStr, "VOICE", "TOGGLE_SERVICE", supervisorPermissions)
    val canEditVoiceEngine = PermissionGuard.canPerformAction(adminRoleStr, "VOICE", "ENGINE_SETTINGS", supervisorPermissions)

    val cardBg = themeColors.surface
    val textColor = themeColors.textPrimary
    val primaryColor = themeColors.primary

    val currentSettingsState by viewModel.settings.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val db = remember { com.google.firebase.firestore.FirebaseFirestore.getInstance() }
    val isEngineLinked = remember { com.example.utils.AgoraVoiceManager.isEngineLinked() }
    val hasAgoraSdk = remember { com.example.utils.AgoraVoiceManager.hasAgoraRtcSdkAvailable() }
    val hasAgoraAppId = remember { com.example.utils.AgoraVoiceManager.AGORA_APP_ID.isNotBlank() }

    var voiceCallsEnabled by remember {
        mutableStateOf(currentSettingsState.voiceCallsEnabled && !currentSettingsState.disableVoiceCalls)
    }
    var highQualityAudio by remember { mutableStateOf(false) }
    var recordCallsEnabled by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        db.collection("settings").document("voice_calls").get()
            .addOnSuccessListener { doc ->
                if (doc != null && doc.exists()) {
                    val docEnabled = doc.getBoolean("voiceCallsEnabled") ?: false
                    val docDisabled = doc.getBoolean("disableVoiceCalls") ?: !docEnabled
                    voiceCallsEnabled = docEnabled && !docDisabled
                    highQualityAudio = doc.getBoolean("highQualityAudio") ?: false
                    recordCallsEnabled = doc.getBoolean("recordCallsEnabled") ?: false
                }
            }
    }

    fun persistVoiceSettings(enabled: Boolean, hq: Boolean, rec: Boolean) {
        isSaving = true
        val now = System.currentTimeMillis()
        val payload = mapOf(
            "voiceCallsEnabled" to enabled,
            "disableVoiceCalls" to !enabled,
            "showVoiceCallButton" to enabled,
            "highQualityAudio" to hq,
            "recordCallsEnabled" to rec,
            "updatedAt" to now
        )
        val mainSettingsPatch = mapOf(
            "voiceCallsEnabled" to enabled,
            "disableVoiceCalls" to !enabled,
            "showVoiceCallButton" to enabled
        )
        val currentSettings = viewModel.settings.value
        viewModel.settingsViewModel._settings.value = currentSettings.copy(
            voiceCallsEnabled = enabled,
            disableVoiceCalls = !enabled,
            showVoiceCallButton = enabled
        )
        db.collection("settings").document("voice_calls").set(payload)
            .addOnSuccessListener {
                db.collection("settings").document("main_settings")
                    .set(mainSettingsPatch, com.google.firebase.firestore.SetOptions.merge())
                isSaving = false
                android.widget.Toast.makeText(context, "تم حفظ إعدادات المكالمات الصوتية ✅", android.widget.Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                isSaving = false
                com.example.utils.SafeLog.warn("AdminVoiceCallPanel", "Save failed", e)
                android.widget.Toast.makeText(context, "تعذر حفظ الإعدادات، تحقق من الاتصال", android.widget.Toast.LENGTH_SHORT).show()
            }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text(
                        "إدارة ميزة المكالمات الصوتية",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Text(
                        "التحكم الإداري بربط وتفعيل الاتصال الصوتي المباشر (مخفي افتراضياً لتوفير الحجم)",
                        style = MaterialTheme.typography.bodySmall,
                        color = textColor.copy(alpha = 0.7f)
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = textColor.copy(alpha = 0.1f)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "تفعيل المكالمات الصوتية (مكتبة Agora)",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = textColor
                    )
                    Text(
                        "صلاحية إدارية لإتاحة أو إخفاء زر المكالمات الصوتية في البطاقات والمحادثات",
                        fontSize = 12.sp,
                        color = textColor.copy(alpha = 0.6f)
                    )
                }
                Switch(
                    checked = voiceCallsEnabled,
                    enabled = !isSaving && canToggleVoiceService,
                    onCheckedChange = { newVal ->
                        if (!canToggleVoiceService) {
                            android.widget.Toast.makeText(context, "ليس لديك صلاحية تفعيل أو تعطيل المكالمات الصوتية", android.widget.Toast.LENGTH_SHORT).show()
                            return@Switch
                        }
                        voiceCallsEnabled = newVal
                        persistVoiceSettings(newVal, highQualityAudio, recordCallsEnabled)
                    }
                )
            }

            if (voiceCallsEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("جودة الصوت العالية (HD Audio)", fontSize = 13.sp, color = textColor)
                    Switch(
                        checked = highQualityAudio,
                        enabled = !isSaving && canEditVoiceEngine,
                        onCheckedChange = { newHq ->
                            if (!canEditVoiceEngine) {
                                android.widget.Toast.makeText(context, "ليس لديك صلاحية تعديل إعدادات جودة الصوت", android.widget.Toast.LENGTH_SHORT).show()
                                return@Switch
                            }
                            highQualityAudio = newHq
                            persistVoiceSettings(voiceCallsEnabled, newHq, recordCallsEnabled)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val statusContainerColor = when {
                voiceCallsEnabled && isEngineLinked -> Color(0xFF10B981).copy(alpha = 0.15f)
                voiceCallsEnabled -> Color(0xFFF59E0B).copy(alpha = 0.15f)
                else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
            }
            val statusTintColor = when {
                voiceCallsEnabled && isEngineLinked -> Color(0xFF10B981)
                voiceCallsEnabled -> Color(0xFFF59E0B)
                else -> MaterialTheme.colorScheme.error
            }
            val statusText = when {
                voiceCallsEnabled && isEngineLinked ->
                    "المكالمات الصوتية مفعلة ومرتبطة بمحرك Agora وتظهر للمستخدمين."
                voiceCallsEnabled ->
                    "تم تفعيل الصلاحية في الإعدادات، لكن الزر يظل مخفياً عن المستخدمين تلقائياً لأن حزمة Agora (${if (hasAgoraSdk) "موجودة" else "غير مضافة لتوفير الحجم"}) أو AGORA_APP_ID (${if (hasAgoraAppId) "مربوط" else "غير مضاف"}) غير مكتمل في هذا البناء."
                else ->
                    "المكالمات الصوتية مخفية ومعطلة عن جميع المستخدمين حالياً للحفاظ على خفة وحجم التطبيق (~25MB في نسخة Release). يمكنك تفعيلها وربطها لاحقاً من هذه اللوحة."
            }

            Surface(
                color = statusContainerColor,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = statusTintColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (voiceCallsEnabled) textColor else MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}
