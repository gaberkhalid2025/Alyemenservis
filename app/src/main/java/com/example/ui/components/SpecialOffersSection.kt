package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.VisualThemePalette

@Composable
fun SpecialOffersSection(
    offersJson: String,
    onOffersChanged: (String) -> Unit,
    isEditable: Boolean,
    themeColors: VisualThemePalette
) {
    val context = LocalContext.current
    var offersList by remember(offersJson) { mutableStateOf(com.example.data.SpecialOfferEntity.parseList(offersJson)) }
    var showAddDialog by remember { mutableStateOf(false) }

    var titleInput by remember { mutableStateOf("") }
    var descInput by remember { mutableStateOf("") }
    var percentInput by remember { mutableStateOf("15") }
    var originalPriceInput by remember { mutableStateOf("10000") }
    var offerPriceInput by remember { mutableStateOf("8500") }
    var expiryInput by remember { mutableStateOf("2026-12-31") }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "🔥 العروض والتخفيضات الحصرية",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.accent,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1
                )
                if (isEditable) {
                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Add, null, tint = themeColors.scheme.onTertiary, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "+ إضافة عرض جديد",
                            color = themeColors.scheme.onTertiary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (offersList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("لا توجد عروض أو تخفيضات مضافة حالياً 🏷️", fontSize = 11.sp, color = themeColors.textSecondary)
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(offersList, key = { it.id }) { offer ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = themeColors.secondary),
                            border = BorderStroke(1.dp, themeColors.border),
                            modifier = Modifier.width(220.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = Color(0xFFDC2626),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            "خصم ${offer.discountPercent}%",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (isEditable) {
                                        IconButton(
                                            onClick = {
                                                val updated = offersList.filter { it.id != offer.id }
                                                offersList = updated
                                                onOffersChanged(com.example.data.SpecialOfferEntity.serializeList(updated))
                                                Toast.makeText(context, "تم حذف العرض 🗑️", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "حذف العرض", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }

                                Text(
                                    offer.title.ifEmpty { "عرض خاص محدود" },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = themeColors.textPrimary
                                )

                                if (offer.description.isNotEmpty()) {
                                    Text(
                                        offer.description,
                                        fontSize = 10.sp,
                                        color = themeColors.textSecondary,
                                        maxLines = 2
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (offer.originalPrice > 0) {
                                        Text(
                                            "${offer.originalPrice.toInt()} ر.ي",
                                            fontSize = 10.sp,
                                            color = themeColors.textSecondary,
                                            style = androidx.compose.ui.text.TextStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)
                                        )
                                    }
                                    Text(
                                        "${offer.offerPrice.toInt()} ر.ي",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = themeColors.accent
                                    )
                                }

                                if (offer.expiryDate.isNotEmpty()) {
                                    Text(
                                        "⏳ ينتهي في: ${offer.expiryDate}",
                                        fontSize = 9.sp,
                                        color = themeColors.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { showAddDialog = false }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                border = BorderStroke(1.dp, themeColors.accent),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "🏷️ إضافة عرض أو تخفيض جديد",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.accent
                        )
                        IconButton(
                            onClick = { showAddDialog = false },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = "إغلاق", tint = themeColors.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Title with Preset Chips
                    Text("اسم العرض أو عنوان التخفيض:", fontSize = 10.sp, color = themeColors.textSecondary)
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        placeholder = { Text("مثال: خصم الصيف 20%", fontSize = 11.sp, color = themeColors.textSecondary) },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = androidx.compose.ui.text.TextStyle(color = themeColors.textPrimary, fontSize = 11.sp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedBorderColor = themeColors.accent,
                            unfocusedBorderColor = themeColors.border
                        )
                    )

                    // Quick Preset Title Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("خصم خاص 🔥", "تخفيض الموسم 🏷️", "عرض محدود ⏳", "اشتري 1 واحصل على 1 🎁").forEach { preset ->
                            val isSelPreset = titleInput == preset
                            Surface(
                                onClick = { titleInput = preset },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelPreset) themeColors.accent else themeColors.secondary,
                                border = BorderStroke(0.6.dp, if (isSelPreset) themeColors.accent else themeColors.border),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    preset,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = if (isSelPreset) themeColors.scheme.onTertiary else themeColors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Discount Percentage Selector Chips
                    Text("حدد نسبة الخصم %:", fontSize = 10.sp, color = themeColors.textSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("10", "20", "30", "50").forEach { pct ->
                            val isSel = percentInput == pct
                            Surface(
                                onClick = {
                                    percentInput = pct
                                    val orig = originalPriceInput.toDoubleOrNull() ?: 10000.0
                                    val dis = pct.toDoubleOrNull() ?: 10.0
                                    offerPriceInput = (orig * (1 - dis / 100)).toInt().toString()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSel) Color(0xFFDC2626) else themeColors.secondary,
                                border = BorderStroke(0.6.dp, if (isSel) Color.Transparent else themeColors.border),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                                    Text(
                                        "%$pct",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        color = if (isSel) Color.White else themeColors.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Prices & Calculation Row
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = originalPriceInput,
                            onValueChange = {
                                originalPriceInput = it
                                val orig = it.toDoubleOrNull() ?: 0.0
                                val dis = percentInput.toDoubleOrNull() ?: 0.0
                                if (orig > 0) {
                                    offerPriceInput = (orig * (1 - dis / 100)).toInt().toString()
                                }
                            },
                            label = { Text("السعر الأصلي (ر.ي)", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f),
                            textStyle = androidx.compose.ui.text.TextStyle(color = themeColors.textPrimary, fontSize = 11.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = themeColors.textPrimary,
                                unfocusedTextColor = themeColors.textPrimary,
                                focusedBorderColor = themeColors.accent,
                                unfocusedBorderColor = themeColors.border
                            )
                        )

                        OutlinedTextField(
                            value = offerPriceInput,
                            onValueChange = { offerPriceInput = it },
                            label = { Text("السعر بعد الخصم (ر.ي)", fontSize = 10.sp) },
                            modifier = Modifier.weight(1f),
                            textStyle = androidx.compose.ui.text.TextStyle(color = themeColors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = themeColors.accent,
                                unfocusedTextColor = themeColors.accent,
                                focusedBorderColor = themeColors.accent,
                                unfocusedBorderColor = themeColors.border
                            )
                        )
                    }

                    // Details
                    OutlinedTextField(
                        value = descInput,
                        onValueChange = { descInput = it },
                        label = { Text("ملاحظات وشروط العرض (اختياري)", fontSize = 10.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = androidx.compose.ui.text.TextStyle(color = themeColors.textPrimary, fontSize = 11.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedBorderColor = themeColors.accent,
                            unfocusedBorderColor = themeColors.border
                        )
                    )

                    // Expiry Presets
                    Text("مدة العرض / تاريخ الانتهاء:", fontSize = 10.sp, color = themeColors.textSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("اليوم فقط ⏳", "3 أيام 📅", "أسبوع كامل 🗓️", "حتى نفاد الكمية 📦").forEach { expPreset ->
                            val isSelExp = expiryInput == expPreset
                            Surface(
                                onClick = { expiryInput = expPreset },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelExp) themeColors.accent else themeColors.secondary,
                                border = BorderStroke(0.6.dp, if (isSelExp) themeColors.accent else themeColors.border),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    expPreset,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = if (isSelExp) themeColors.scheme.onTertiary else themeColors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Action buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showAddDialog = false },
                            border = BorderStroke(1.dp, themeColors.border),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("إلغاء", color = themeColors.textPrimary, fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }

                        Button(
                            onClick = {
                                val newOffer = com.example.data.SpecialOfferEntity(
                                    id = java.util.UUID.randomUUID().toString(),
                                    title = titleInput.ifBlank { "عرض خاص" },
                                    description = descInput,
                                    discountPercent = percentInput.toIntOrNull() ?: 10,
                                    originalPrice = originalPriceInput.toDoubleOrNull() ?: 0.0,
                                    offerPrice = offerPriceInput.toDoubleOrNull() ?: 0.0,
                                    expiryDate = expiryInput.ifBlank { "حتى نفاد الكمية" }
                                )
                                val updated = offersList + newOffer
                                offersList = updated
                                onOffersChanged(com.example.data.SpecialOfferEntity.serializeList(updated))
                                showAddDialog = false
                                Toast.makeText(context, "✅ تم نشر العرض بنجاح في التطبيق!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                            modifier = Modifier.weight(1.5f).heightIn(min = 48.dp)
                        ) {
                            Text("حفظ ونشر العرض 🚀", color = themeColors.scheme.onTertiary, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
