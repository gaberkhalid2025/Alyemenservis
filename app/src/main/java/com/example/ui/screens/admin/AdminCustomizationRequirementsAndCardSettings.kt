package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.VisualThemePalette

internal fun LazyListScope.adminCustomizationRequirementsAndCardSettings(
    state: AdminPanelState,
    themeColors: VisualThemePalette
) {
    item {
        Spacer(modifier = Modifier.height(6.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("📋 إدارة شروط ونموذج تسجيل الفنيين بالمنصة:", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = state.requirementItemInput,
                        onValueChange = { state.requirementItemInput = it },
                        label = { Text("اسم الشرط (مثال: فيش جنائي)") },
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("إلزامي؟", fontSize = 9.sp, color = themeColors.textPrimary)
                        Switch(
                            checked = state.isNewRequirementMandatory,
                            onCheckedChange = { state.isNewRequirementMandatory = it },
                            modifier = Modifier.scale(0.8f)
                        )
                    }
                    Button(
                        onClick = {
                            if (state.requirementItemInput.trim().isNotEmpty()) {
                                val suffix = if (state.isNewRequirementMandatory) "|Mandatory" else "|Optional"
                                state.requirementsListState = state.requirementsListState + "${state.requirementItemInput.trim()}$suffix"
                                state.requirementItemInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        modifier = Modifier.align(Alignment.CenterVertically)
                    ) {
                        Text("أضف", color = Color.Black)
                    }
                }

                state.requirementsListState.forEachIndexed { idx, reqItem ->
                    val parts = reqItem.split("|")
                    val reqName = parts.getOrNull(0) ?: reqItem
                    val isMand = parts.getOrNull(1)?.lowercase() != "optional"
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${idx + 1}. $reqName", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (isMand) "إلزامي (مطلوب لإنشاء الحساب) 🔴" else "اختياري (غير معرقل للتسجيل) 🟢",
                                color = if (isMand) Color.Red.copy(alpha = 0.8f) else Color.Green,
                                fontSize = 10.sp
                            )
                        }

                        var isEditingItem by remember { mutableStateOf(false) }
                        var editItemValue by remember(reqName) { mutableStateOf(reqName) }
                        var editItemMandatory by remember(isMand) { mutableStateOf(isMand) }

                        if (isEditingItem) {
                            AlertDialog(
                                onDismissRequest = { isEditingItem = false },
                                title = { Text("📝 تعديل الشرط أو المرفق") },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = editItemValue,
                                            onValueChange = { editItemValue = it },
                                            label = { Text("اسم الشرط أو المستند") },
                                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("شرط إلزامي للجميع؟")
                                            Switch(checked = editItemMandatory, onCheckedChange = { editItemMandatory = it })
                                        }
                                    }
                                },
                                confirmButton = {
                                    Button(onClick = {
                                        if (editItemValue.trim().isNotEmpty()) {
                                            val updatedList = state.requirementsListState.toMutableList()
                                            val suff = if (editItemMandatory) "|Mandatory" else "|Optional"
                                            updatedList[idx] = "${editItemValue.trim()}$suff"
                                            state.requirementsListState = updatedList
                                            isEditingItem = false
                                        }
                                    }, colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)) {
                                        Text("حفظ التعديل")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { isEditingItem = false }) {
                                        Text("إلغاء", maxLines = 1, softWrap = false)
                                    }
                                }
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { isEditingItem = true }) {
                                Icon(imageVector = Icons.Default.Edit, contentDescription = "تعديل", tint = themeColors.accent, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    state.requirementsListState = state.requirementsListState.filterIndexed { pIdx, _ -> pIdx != idx }
                                }
                            ) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "حذف الالتزام", tint = Color.Red, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    item { Spacer(modifier = Modifier.height(8.dp)) }

    item {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("📏 تخصيص مقاسات وأبعاد كروت الفنيين:", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)

                Text("• ارتفاع صورة غلاف الكرت (0 للإخفاء): ${state.editCoverHeight.toInt()}dp", fontSize = 11.sp, color = Color.White)
                Slider(value = state.editCoverHeight, onValueChange = { state.editCoverHeight = it }, valueRange = 0f..250f)

                Text("• حجم الصورة الشخصية (Avatar Size): ${state.editAvatarSize.toInt()}dp", fontSize = 11.sp, color = Color.White)
                Slider(value = state.editAvatarSize, onValueChange = { state.editAvatarSize = it }, valueRange = 30f..100f)

                Text("• الهامش والتباعد الداخلي للكرت (Padding): ${state.editCardPadding.toInt()}dp", fontSize = 11.sp, color = themeColors.textPrimary)
                Slider(value = state.editCardPadding, onValueChange = { state.editCardPadding = it }, valueRange = 4f..24f)

                Text("• المسافات بين عناصر الكرت (Spacing): ${state.editElementSpacing.toInt()}dp", fontSize = 11.sp, color = Color.White)
                Slider(value = state.editElementSpacing, onValueChange = { state.editElementSpacing = it }, valueRange = 2f..16f)
            }
        }
    }

    item {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.2f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🛡️ إظهار وإخفاء شارات التميز والتوثيق بالفنيين:", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("🏆 شارة VIP الذهبية والدرع المحيط بالكرت", fontSize = 11.sp, color = Color.White)
                    Switch(checked = state.editShowVipBadge, onCheckedChange = { state.editShowVipBadge = it })
                }

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("🔵 شارة التوثيق الزرقاء المعتمدة", fontSize = 11.sp, color = themeColors.textPrimary)
                    Switch(checked = state.editShowVerifiedBadge, onCheckedChange = { state.editShowVerifiedBadge = it })
                }

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("🟢 شارة نجمة التوصية (موصى به)", fontSize = 11.sp, color = Color.White)
                    Switch(checked = state.editShowRecommendedBadge, onCheckedChange = { state.editShowRecommendedBadge = it })
                }
            }
        }
    }

    item {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🤖 إعدادات المساعد الذكي وسوابق الأعمال الفنية:", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("🎁 تفعيل نقاط الولاء والمشاركة للمساعد الذكي", fontSize = 11.sp, color = Color.White)
                    Switch(checked = state.editShowLoyaltyBanner, onCheckedChange = { state.editShowLoyaltyBanner = it })
                }

                Text("📂 أقصى حد لصور سابقة الأعمال التي يرفعها مقدم الخدمة: ${state.editMaxWorkPhotos.toInt()}", fontSize = 11.sp, color = themeColors.textPrimary)
                Slider(
                    value = state.editMaxWorkPhotos,
                    onValueChange = { state.editMaxWorkPhotos = it },
                    valueRange = 1f..5f,
                    steps = 3
                )
            }
        }
    }

    item {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("📞 التحكم الفائق بأزرار الاتصال والتواصل في الكروت:", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("📞 تفعيل زر الاتصال الهاتفي المباشر", fontSize = 11.sp, color = Color.White)
                        Switch(checked = state.editShowCallButton, onCheckedChange = { state.editShowCallButton = it })
                    }
                    if (state.editShowCallButton) {
                        OutlinedTextField(
                            value = state.editCallButtonColorHex,
                            onValueChange = { state.editCallButtonColorHex = it },
                            label = { Text("لون زر الاتصال (Hex)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("💬 تفعيل زر المحادثة السريعة واتساب", fontSize = 11.sp, color = Color.White)
                        Switch(checked = state.editShowWhatsappButton, onCheckedChange = { state.editShowWhatsappButton = it })
                    }
                    if (state.editShowWhatsappButton) {
                        OutlinedTextField(
                            value = state.editWhatsappButtonColorHex,
                            onValueChange = { state.editWhatsappButtonColorHex = it },
                            label = { Text("لون زر واتساب (Hex)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("🔍 تفعيل زر عرض التفاصيل والتقييمات", fontSize = 11.sp, color = Color.White)
                        Switch(checked = state.editShowDetailsButton, onCheckedChange = { state.editShowDetailsButton = it })
                    }
                    if (state.editShowDetailsButton) {
                        OutlinedTextField(
                            value = state.editDetailsButtonColorHex,
                            onValueChange = { state.editDetailsButtonColorHex = it },
                            label = { Text("لون زر التفاصيل (Hex)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("📅 تفعيل زر طلب الحجز المباشر", fontSize = 11.sp, color = Color.White)
                        Switch(checked = state.editShowBookButton, onCheckedChange = { state.editShowBookButton = it })
                    }
                    if (state.editShowBookButton) {
                        OutlinedTextField(
                            value = state.editBookButtonColorHex,
                            onValueChange = { state.editBookButtonColorHex = it },
                            label = { Text("لون زر الحجز المباشر (Hex)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                        )
                    }
                }
            }
        }
    }
}
