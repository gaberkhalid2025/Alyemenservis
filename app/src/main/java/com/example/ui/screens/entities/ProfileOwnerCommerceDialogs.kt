package com.example.ui.screens.entities

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.*
import com.example.ui.*
import com.example.utils.VisualThemePalette
import kotlinx.coroutines.launch

@Composable
internal fun ProfilePriceOfferDialog(
    entityId: String,
    provider: ProviderEntity?,
    store: StoreEntity?,
    property: PropertyEntity?,
    job: JobEntity? = null,
    context: Context,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            var editPrice by remember {
                mutableStateOf(
                    job?.salary?.takeIf { it.isNotBlank() }
                        ?: (provider?.previewPrice ?: property?.price ?: 0.0).toString()
                )
            }
            var editOffer by remember {
                mutableStateOf(
                    provider?.specialOffersJson?.takeIf { it.isNotBlank() }
                        ?: store?.specialOffersJson?.takeIf { it.isNotBlank() }
                        ?: ""
                )
            }
            var editDiscount by remember { mutableStateOf("15") }
            var editCouponCode by remember { mutableStateOf("") }

            Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (job != null) "💰 تحديث الراتب وعرض التوظيف" else "🏷️ إدارة الأسعار والعروض الترويجية",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.accent
                )

                if (job != null) {
                    OutlinedTextField(
                        value = editPrice,
                        onValueChange = { editPrice = it },
                        label = { Text("الراتب أو النطاق المالي (مثال: 150,000 ر.ي)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedLabelColor = themeColors.accent,
                            unfocusedLabelColor = themeColors.textSecondary
                        )
                    )
                } else if (store == null) {
                    OutlinedTextField(
                        value = editPrice,
                        onValueChange = { editPrice = it },
                        label = { Text("السعر الأساسي / رسوم المعاينة والكشفية (ريال يمني)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedLabelColor = themeColors.accent,
                            unfocusedLabelColor = themeColors.textSecondary
                        )
                    )
                } else {
                    Text(
                        text = "💡 لتعديل أسعار المنتجات الفردية افتح لوحة إدارة المتجر؛ وهنا يمكنك نشر عرض ترويجي أو كوبون خصم فوري.",
                        fontSize = 11.sp,
                        color = themeColors.textSecondary
                    )
                }

                if (job == null) {
                    OutlinedTextField(
                        value = editOffer,
                        onValueChange = { editOffer = it },
                        label = { Text("تفاصيل العرض الترويجي والخصومات (اتركه فارغاً لحفظ السعر فقط)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedLabelColor = themeColors.accent,
                            unfocusedLabelColor = themeColors.textSecondary
                        )
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editDiscount,
                            onValueChange = { editDiscount = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("نسبة الخصم %") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = themeColors.textPrimary,
                                unfocusedTextColor = themeColors.textPrimary,
                                focusedLabelColor = themeColors.accent,
                                unfocusedLabelColor = themeColors.textSecondary
                            )
                        )
                        OutlinedTextField(
                            value = editCouponCode,
                            onValueChange = { editCouponCode = it.uppercase().take(16) },
                            label = { Text("كود الكوبون (اختياري)") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = themeColors.textPrimary,
                                unfocusedTextColor = themeColors.textPrimary,
                                focusedLabelColor = themeColors.accent,
                                unfocusedLabelColor = themeColors.textSecondary
                            )
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (job != null) {
                                val salaryStr = editPrice.trim()
                                if (salaryStr.isBlank()) {
                                    Toast.makeText(context, "يرجى كتابة الراتب المتوقع", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                viewModel.updateJobEntity(job.copy(salary = salaryStr))
                                onDismiss()
                                return@Button
                            }
                            val parsedPrice = editPrice.trim().toDoubleOrNull()
                            if (store == null && editPrice.isNotBlank() && (parsedPrice == null || parsedPrice < 0.0)) {
                                Toast.makeText(context, "يرجى إدخال سعر صحيح", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val pVal = parsedPrice ?: 0.0
                            val trimmedOffer = editOffer.trim()
                            val discPct = (editDiscount.trim().toIntOrNull() ?: 15).coerceIn(1, 99)
                            val coupon = editCouponCode.trim().uppercase()
                            if (provider != null) {
                                val updated = provider.copy(
                                    previewPrice = pVal,
                                    specialOffersJson = trimmedOffer.ifBlank { provider.specialOffersJson }
                                )
                                viewModel.updateProviderEntity(updated)
                            } else if (store != null) {
                                val updated = store.copy(
                                    specialOffersJson = trimmedOffer.ifBlank { store.specialOffersJson }
                                )
                                viewModel.updateStoreEntity(updated)
                            } else if (property != null) {
                                val updated = property.copy(price = pVal)
                                viewModel.updatePropertyEntity(updated)
                            }
                            if (trimmedOffer.isNotBlank()) {
                                val offerId = "offer_${entityId}"
                                val offerPayload = hashMapOf(
                                    "id" to offerId,
                                    "ownerId" to entityId,
                                    "storeId" to entityId,
                                    "providerId" to entityId,
                                    "title" to "عرض خاص - ${provider?.name ?: store?.name ?: property?.title ?: ""}".trim(),
                                    "description" to trimmedOffer,
                                    "discountPercent" to discPct,
                                    "couponCode" to coupon,
                                    "isActive" to true,
                                    "isEnabled" to true,
                                    "updatedAt" to System.currentTimeMillis()
                                )
                                viewModel.db.collection("special_offers").document(offerId)
                                    .set(offerPayload)
                                    .addOnSuccessListener {
                                        Toast.makeText(context, "🏷️ تم تحديث السعر والعرض الترويجي بنجاح!", Toast.LENGTH_SHORT).show()
                                    }
                                    .addOnFailureListener { e ->
                                        Toast.makeText(context, "فشل حفظ العرض: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                    }
                            }
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("حفظ وتحديث 🏷️", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("إلغاء", color = themeColors.textPrimary, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
