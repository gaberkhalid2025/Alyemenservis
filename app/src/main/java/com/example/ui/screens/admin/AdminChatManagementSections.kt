package com.example.ui.screens.admin

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AdminSettingsEntity
import com.example.data.models.ChatChannel
import com.example.ui.*
import com.example.utils.VisualThemePalette
import com.example.utils.safeStartActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AdminChatPermissionsCard(
    settingsState: AdminSettingsEntity,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("🛡️ صلاحيات وأطراف الاتصال بالدردشة:", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🚹 تفعيل الشات بين العميل ومقدم الخدمة (الفني)", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.allowChatUserToProvider,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(allowChatUserToProvider = active))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🛠️ تفعيل الشات بين الفني والأدمن/المشرف مباشرة", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.allowChatProviderToAdmin,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(allowChatProviderToAdmin = active))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("👤 تفعيل الشات المباشر بين العميل والادارة (الدعم)", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.allowChatUserToAdmin,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(allowChatUserToAdmin = active))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🕵️ نظام الفحص المسبق (موافقة الادارة قبل إرسال الرسالة)", fontSize = 11.sp, color = Color.Yellow)
                Switch(
                    checked = settingsState.approveChatsBeforeProvider,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(approveChatsBeforeProvider = active))
                    }
                )
            }
        }
    }
}

@Composable
internal fun AdminChatDisableCard(
    settingsState: AdminSettingsEntity,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.2f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("🛑 تعطيل الخدمة وبث الطوارئ التلقائي:", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🛑 إيقاف الشات الفوري بالكامل (عن الكل)", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.disableChatAll,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(disableChatAll = active))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("👤 إيقاف الشات عن الزائرين والعملاء فقط", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.disableChatUsers,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(disableChatUsers = active))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🛠️ إيقاف الشات عن الفنيين ومزودي الخدمة", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.disableChatProviders,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(disableChatProviders = active))
                    }
                )
            }

            var announcementText by remember(settingsState.chatDisabledAnnouncement) { mutableStateOf(settingsState.chatDisabledAnnouncement) }
            OutlinedTextField(
                value = announcementText,
                onValueChange = {
                    announcementText = it
                    viewModel.saveCustomSettingsState(settingsState.copy(chatDisabledAnnouncement = it))
                },
                label = { Text("رسالة بث الطوارئ والتعطيل في غرف الشات") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
            )
        }
    }
}

@Composable
internal fun AdminChatAppearanceAndVoiceCard(
    settingsState: AdminSettingsEntity,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("🎨 مظهر وصوتيات شاشة ومقاس الشات الفوري:", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🎙️ تفعيل الإدخال الصوتي (Speech-to-Text)", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.allowVoiceInput,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(allowVoiceInput = active))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🔊 تفعيل نطق الرسائل وقراءتها آلياً (TTS)", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.allowTextToSpeech,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(allowTextToSpeech = active))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🎙️ طلب الانضمام: تفعيل الإدخال الصوتي", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.allowVoiceInputJoinForm,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(allowVoiceInputJoinForm = active))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🔊 طلب الانضمام: تفعيل النطق الصوتي (TTS)", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.allowTextToSpeechJoinForm,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(allowTextToSpeechJoinForm = active))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🎙️ المساعد الذكي: تفعيل الإدخال الصوتي", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.allowVoiceInputAssistant,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(allowVoiceInputAssistant = active))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🔊 المساعد الذكي: تفعيل النطق الصوتي (TTS)", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.allowTextToSpeechAssistant,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(allowTextToSpeechAssistant = active))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🎙️ استمارة الحجز: تفعيل الإدخال الصوتي", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.allowVoiceInputBookingForm,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(allowVoiceInputBookingForm = active))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🔊 استمارة الحجز: تفعيل النطق الصوتي (TTS)", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.allowTextToSpeechBookingForm,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(allowTextToSpeechBookingForm = active))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("🙈 إخفاء أيقونة الشات بالكامل من التطبيق", fontSize = 11.sp, color = Color.White)
                Switch(
                    checked = settingsState.chatHidden,
                    onCheckedChange = { active ->
                        viewModel.saveCustomSettingsState(settingsState.copy(chatHidden = active))
                    }
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = settingsState.chatSize.toString(),
                    onValueChange = { newVal ->
                        newVal.toIntOrNull()?.let {
                            viewModel.saveCustomSettingsState(settingsState.copy(chatSize = it))
                        }
                    },
                    label = { Text("حجم الأيقونة (dp)") },
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                OutlinedTextField(
                    value = settingsState.chatFontSizeSp.toString(),
                    onValueChange = { newVal ->
                        newVal.toIntOrNull()?.let {
                            viewModel.saveCustomSettingsState(settingsState.copy(chatFontSizeSp = it))
                        }
                    },
                    label = { Text("حجم خط الشات (sp)") },
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )
            }

            OutlinedTextField(
                value = settingsState.chatBackgroundHex,
                onValueChange = { newVal ->
                    viewModel.saveCustomSettingsState(settingsState.copy(chatBackgroundHex = newVal))
                },
                label = { Text("كود لون خلفية شاشة الشات (Hex)") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
            )
        }
    }
}

@Composable
internal fun AdminChatExportRow(
    context: Context,
    chatChannels: List<ChatChannel>,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val exportScope = rememberCoroutineScope()
    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { viewModel.wipeOldChatChannels(30) },
            colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.8f)),
            modifier = Modifier.weight(1.5f).heightIn(min = 48.dp)
        ) {
            Text("🧹 تنظيف الأرشيف (+30 يوم)", fontSize = 10.sp, color = Color.White)
        }
        Button(
            onClick = {
                if (chatChannels.isEmpty()) {
                    Toast.makeText(context, "لا توجد محادثات لتصديرها حالياً", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                exportScope.launch(Dispatchers.IO) {
                    try {
                        fun esc(v: Any?): String = "\"${(v?.toString() ?: "").replace("\"", "\"\"")}\""
                        val csv = buildString {
                            append('\uFEFF')
                            appendLine("ChannelID,Title,Type,UserName,TargetPhone,LastMessage,Blocked,LastMessageTime")
                            chatChannels.forEach { ch ->
                                appendLine(
                                    "${esc(ch.id)},${esc(ch.title)},${esc(ch.channelType)},${esc(ch.userName)}," +
                                        "${esc(ch.targetPhone)},${esc(ch.lastMessage)},${ch.isBlocked},${ch.lastMessageTime}"
                                )
                            }
                        }
                        val dir = java.io.File(context.cacheDir, "exports").apply { mkdirs() }
                        val file = java.io.File(dir, "chats_export_${System.currentTimeMillis()}.csv")
                        file.writeText(csv, Charsets.UTF_8)
                        val uri = androidx.core.content.FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        withContext(Dispatchers.Main) {
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                putExtra(android.content.Intent.EXTRA_SUBJECT, "سجل قنوات المحادثات (CSV)")
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.safeStartActivity(
                                android.content.Intent.createChooser(intent, "مشاركة سجل المحادثات CSV"),
                                "لا يوجد تطبيق متاح لمشاركة ملف CSV"
                            )
                        }
                    } catch (_: Exception) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "تعذر تصدير سجل المحادثات", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
        ) {
            Text("تصدير CSV 📁", fontSize = 11.sp, color = Color.White)
        }
    }
}
