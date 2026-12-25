package com.example.ui.screens.bookings

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.InstantRequestEntity
import com.example.ui.*
import com.example.utils.VisualThemePalette

@Composable
fun SubmitOfferDialog(
    request: InstantRequestEntity,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    var price by rememberSaveable { mutableStateOf("") }
    var time by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val isEn = isEnglish()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("تقديم عرض سعر", "Submit Quote"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(tr("الطلب: ${request.serviceTitle}", "Request: ${request.serviceTitle}"), color = themeColors.textSecondary, fontSize = 12.sp)
                OutlinedTextField(
                    value = price,
                    onValueChange = { input -> if (input.all { it.isDigit() || it == '.' }) price = input },
                    label = { Text(tr("السعر المقترح (ريال) *", "Proposed Price (YER) *")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = LocalTextStyle.current.copy(color = Color.White)
                )
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text(tr("وقت الوصول / التوصيل المتوقع (دقائق)", "Estimated Arrival / Delivery (minutes)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = LocalTextStyle.current.copy(color = Color.White)
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(tr("ملاحظات إضافية للعميل", "Additional Notes for Customer")) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    textStyle = LocalTextStyle.current.copy(color = Color.White)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val priceVal = price.toDoubleOrNull()
                    if (priceVal == null || priceVal <= 0.0) {
                        Toast.makeText(context, trText("الرجاء إدخال سعر صحيح أكبر من صفر", "Please enter a valid price greater than zero", isEn), Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val arrivalText = time.trim().let { raw ->
                        when {
                            raw.isBlank() -> "خلال 30 دقيقة"
                            raw.contains("دقيق") || raw.contains("ساع") || raw.contains("min", true) || raw.contains("hr", true) -> raw
                            else -> "$raw دقيقة"
                        }
                    }
                    isSubmitting = true
                    viewModel.submitOfferForRequest(
                        requestId = request.id,
                        requestCode = request.requestCode,
                        technicianId = viewModel.currentUserId.value,
                        technicianName = viewModel.currentUserName.value,
                        technicianPhone = viewModel.currentUserPhone.value,
                        technicianAvatar = "",
                        technicianRating = 5.0f,
                        price = priceVal,
                        estimatedArrivalTime = arrivalText,
                        estimatedDuration = "ساعتان",
                        notes = notes.trim(),
                        onResult = { ok, msg ->
                            isSubmitting = false
                            if (ok) {
                                Toast.makeText(context, trText("✅ تم تقديم عرضك بنجاح للعميل", "✅ Quote submitted to the customer", isEn), Toast.LENGTH_SHORT).show()
                                onDismiss()
                            } else {
                                Toast.makeText(context, "❌ ${msg.ifBlank { trText("تعذر تقديم العرض", "Could not submit quote", isEn) }}", Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                },
                enabled = !isSubmitting && price.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
            ) {
                if (isSubmitting) CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(16.dp))
                else Text(tr("إرسال العرض 📤", "Send Quote 📤"), color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("إلغاء", "Cancel"), color = Color.Gray) }
        },
        containerColor = themeColors.surface
    )
}
