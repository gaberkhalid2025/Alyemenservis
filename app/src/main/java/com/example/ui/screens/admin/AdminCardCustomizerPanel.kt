@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.ui.screens.admin

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import com.example.data.AdminSettingsEntity
import com.google.firebase.firestore.SetOptions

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

        val canSetShape = PermissionGuard.canPerformAction(adminRoleStr, "CARD", "SET_SHAPE", supervisorPermissions)
        val canSetSize = PermissionGuard.canPerformAction(adminRoleStr, "CARD", "SET_SIZE", supervisorPermissions)
        val canToggleBtns = PermissionGuard.canPerformAction(adminRoleStr, "CARD", "TOGGLE_ACTION_BTNS", supervisorPermissions)
        val canSaveSync = PermissionGuard.canPerformAction(adminRoleStr, "CARD", "SAVE_SYNC", supervisorPermissions)

        val settingsState by viewModel.settings.collectAsStateWithLifecycle()
        val context = LocalContext.current

        var selectedCardSection by remember { mutableStateOf("SERVICES") }
        var perSectionConfig by remember { mutableStateOf<Map<String, Map<String, Any>>>(emptyMap()) }

        var cardShape by remember { mutableStateOf("ROUNDED") }
        var cardSize by remember { mutableStateOf("NORMAL") }
        var btnWhatsAppEnabled by remember { mutableStateOf(settingsState.showWhatsappButton) }
        var btnCallEnabled by remember { mutableStateOf(settingsState.showCallButton) }
        var btnMapEnabled by remember { mutableStateOf(settingsState.isMapFeatureEnabled) }
        var btnBookingEnabled by remember { mutableStateOf(settingsState.showBookButton) }

        fun applySectionConfig(sec: String, sectionsMap: Map<String, Map<String, Any>>) {
            val cfg = sectionsMap[sec]
            if (cfg != null) {
                cardShape = cfg["shape"]?.toString() ?: "ROUNDED"
                cardSize = cfg["size"]?.toString() ?: "NORMAL"
                btnWhatsAppEnabled = (cfg["whatsapp"] as? Boolean) ?: settingsState.showWhatsappButton
                btnCallEnabled = (cfg["call"] as? Boolean) ?: settingsState.showCallButton
                btnMapEnabled = (cfg["map"] as? Boolean) ?: settingsState.isMapFeatureEnabled
                btnBookingEnabled = (cfg["booking"] as? Boolean) ?: settingsState.showBookButton
            } else {
                cardShape = "ROUNDED"
                cardSize = "NORMAL"
                btnWhatsAppEnabled = settingsState.showWhatsappButton
                btnCallEnabled = settingsState.showCallButton
                btnMapEnabled = settingsState.isMapFeatureEnabled
                btnBookingEnabled = settingsState.showBookButton
            }
        }

        LaunchedEffect(Unit) {
            viewModel.db.collection("settings").document("card_customizer").get()
                .addOnSuccessListener { doc ->
                    if (doc != null && doc.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val rawSections = doc.get("sections") as? Map<String, Map<String, Any>>
                        if (rawSections != null) {
                            perSectionConfig = rawSections
                            applySectionConfig(selectedCardSection, rawSections)
                        }
                    }
                }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF78350F).copy(alpha = 0.25f)),
            border = BorderStroke(1.dp, Color(0xFFF59E0B)),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Text(
                text = "⚠️ ملاحظة: تخصيصات البطائق لكل قسم تُحفظ حالياً كمسودة فقط ولم تُربط بعد بشاشات العرض الرئيسية.",
                fontSize = 11.5.sp,
                color = Color(0xFFFCD34D),
                modifier = Modifier.padding(10.dp)
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("🎛️ تخصيص أزرار وأشكال وألوان البطائق (فوري)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                Text("التحكم الكامل بأشكال، أحجام، ألوان، وأزرار بطائق (الخدمات، العقارات، المتاجر، المطاعم، الطب، الوظائف):", fontSize = 11.sp, color = themeColors.textSecondary)

                Text("اختر القسم المستهدف:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("SERVICES" to "🔧 الخدمات", "STORES" to "🏪 المتاجر", "RESTAURANTS" to "🍔 المطاعم", "MEDICAL" to "🏥 الطب", "PROPERTIES" to "🏠 العقارات", "JOBS" to "💼 الوظائف")) { (sec, label) ->
                        FilterChip(
                            selected = selectedCardSection == sec,
                            onClick = {
                                selectedCardSection = sec
                                applySectionConfig(sec, perSectionConfig)
                            },
                            label = { Text(label, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = themeColors.accent, selectedLabelColor = Color.Black)
                        )
                    }
                }

                Text("شكل وحواف البطاقة:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ROUNDED" to "زوايا دائرية 🔲", "PILL" to "كبسولة 💊", "SQUARE" to "مربع حاد ⬛").forEach { (shape, label) ->
                        FilterChip(
                            selected = cardShape == shape,
                            enabled = canSetShape,
                            onClick = { if (canSetShape) cardShape = shape },
                            label = { Text(label, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = themeColors.accent, selectedLabelColor = Color.Black)
                        )
                    }
                }

                Text("حجم البطاقة وكثافة العناصر:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("COMPACT" to "مضغوط ⚡", "NORMAL" to "عادي 📐", "LARGE" to "كبير بارز 🌟").forEach { (sz, label) ->
                        FilterChip(
                            selected = cardSize == sz,
                            enabled = canSetSize,
                            onClick = { if (canSetSize) cardSize = sz },
                            label = { Text(label, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = themeColors.accent, selectedLabelColor = Color.Black)
                        )
                    }
                }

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

                        val sectionPayload = mapOf<String, Any>(
                            "shape" to cardShape,
                            "size" to cardSize,
                            "whatsapp" to btnWhatsAppEnabled,
                            "call" to btnCallEnabled,
                            "map" to btnMapEnabled,
                            "booking" to btnBookingEnabled,
                            "updatedAt" to System.currentTimeMillis()
                        )
                        val updatedSections = perSectionConfig.toMutableMap().apply { put(selectedCardSection, sectionPayload) }
                        perSectionConfig = updatedSections

                        viewModel.db.collection("settings").document("card_customizer")
                            .set(mapOf("sections" to updatedSections, "updatedAt" to System.currentTimeMillis()), SetOptions.merge())
                            .addOnSuccessListener {
                                Toast.makeText(context, "✨ تم حفظ ومزامنة تخصيص البطائق ($selectedCardSection) سحابياً!", Toast.LENGTH_SHORT).show()
                            }
                            .addOnFailureListener { err ->
                                Toast.makeText(context, "تم تحديث الإعدادات العامة، تعذر حفظ تخصيص القسم: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                    },
                    enabled = canSaveSync,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("حفظ ومزامنة تخصيص البطائق فورياً ⚡", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
