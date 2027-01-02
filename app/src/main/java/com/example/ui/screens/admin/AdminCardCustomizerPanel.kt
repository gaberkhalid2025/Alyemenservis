@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.ui.screens.admin

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.MainViewModel
import com.example.utils.PermissionGuard
import com.example.utils.RoleManager
import com.example.utils.VisualThemePalette

fun LazyListScope.adminCardCustomizerPanel(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    item {
        val adminRoleStr by viewModel.adminRole.collectAsStateWithLifecycle()
        val supervisorPermissions by viewModel.authViewModel.currentSupervisorPermissions.collectAsStateWithLifecycle()
        if (!PermissionGuard.hasPermission(
                role = RoleManager.fromRoleString(adminRoleStr),
                permission = "CARD_CUSTOMIZER",
                supervisorGrantedPermissions = supervisorPermissions
            )
        ) {
            PermissionGuard.UnauthorizedView()
            return@item
        }

        val canToggleBtns = PermissionGuard.canPerformAction(adminRoleStr, "CARD", "TOGGLE_ACTION_BTNS", supervisorPermissions)
        val canSaveSync = PermissionGuard.canPerformAction(adminRoleStr, "CARD", "SAVE_SYNC", supervisorPermissions)

        val settingsState by viewModel.settings.collectAsStateWithLifecycle()
        val context = LocalContext.current

        var btnWhatsAppEnabled by remember(settingsState.showWhatsappButton) { mutableStateOf(settingsState.showWhatsappButton) }
        var btnCallEnabled by remember(settingsState.showCallButton) { mutableStateOf(settingsState.showCallButton) }
        var btnMapEnabled by remember(settingsState.isMapFeatureEnabled) { mutableStateOf(settingsState.isMapFeatureEnabled) }
        var btnBookingEnabled by remember(settingsState.showBookButton) { mutableStateOf(settingsState.showBookButton) }

        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("🎛️ تخصيص أزرار البطاقات في الدليل (مباشر)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                Text("التحكم المباشر بأزرار التفاعل الظاهرة في بطاقات الخدمات والمتاجر والمنشآت:", fontSize = 11.sp, color = themeColors.textSecondary)

                Text("أزرار التفاعل الظاهرة بالبطاقة:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = btnWhatsAppEnabled, enabled = canToggleBtns, onCheckedChange = { btnWhatsAppEnabled = it }); Spacer(modifier = Modifier.width(8.dp)); Text("زر مراسلة واتساب 🟢", color = Color.White, fontSize = 11.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = btnCallEnabled, enabled = canToggleBtns, onCheckedChange = { btnCallEnabled = it }); Spacer(modifier = Modifier.width(8.dp)); Text("زر الاتصال المباشر 📞", color = Color.White, fontSize = 11.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = btnMapEnabled, enabled = canToggleBtns, onCheckedChange = { btnMapEnabled = it }); Spacer(modifier = Modifier.width(8.dp)); Text("زر الخريطة والموقع 🗺️", color = Color.White, fontSize = 11.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Switch(checked = btnBookingEnabled, enabled = canToggleBtns, onCheckedChange = { btnBookingEnabled = it }); Spacer(modifier = Modifier.width(8.dp)); Text("زر الحجز أو الطلب الفوري 📅", color = Color.White, fontSize = 11.sp) }
                }

                Button(
                    onClick = {
                        if (!canSaveSync) {
                            Toast.makeText(context, "ليس لديك صلاحية حفظ ومزامنة تخصيص البطائق", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val updated = settingsState.copy(
                            showWhatsappButton = btnWhatsAppEnabled,
                            showCallButton = btnCallEnabled,
                            isMapFeatureEnabled = btnMapEnabled,
                            showBookButton = btnBookingEnabled
                        )
                        viewModel.updateAdminSettings(updated)
                        Toast.makeText(context, "✨ تم حفظ وتفعيل إعدادات أزرار البطاقات في الدليل!", Toast.LENGTH_SHORT).show()
                    },
                    enabled = canSaveSync,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("حفظ ومزامنة أزرار البطاقات فورياً ⚡", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
