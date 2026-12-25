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
internal fun ProfileAddProductDialog(
    entityId: String,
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
            var prodTitle by remember { mutableStateOf("") }
            var prodPrice by remember { mutableStateOf("") }
            var prodCategory by remember { mutableStateOf("") }
            var prodDiscount by remember { mutableStateOf("") }
            var prodDesc by remember { mutableStateOf("") }
            var prodImageUrl by remember { mutableStateOf("") }
            var isUploadingProdImg by remember { mutableStateOf(false) }
            val prodScope = rememberCoroutineScope()

            val prodImagePicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia()
            ) { uri: android.net.Uri? ->
                if (uri != null) {
                    prodScope.launch {
                        isUploadingProdImg = true
                        val path = "products/${entityId}/${System.currentTimeMillis()}.webp"
                        val result = com.example.utils.FirebaseStorageUploader.uploadImageToStorage(context, uri, path)
                        isUploadingProdImg = false
                        result.onSuccess { url ->
                            prodImageUrl = url
                            Toast.makeText(context, "تم رفع صورة الصنف بنجاح ✅", Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            Toast.makeText(context, "فشل رفع الصورة: ${err.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("➕ إضافة منتج / صنف / سلعة جديدة", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)

                OutlinedTextField(
                    value = prodTitle,
                    onValueChange = { prodTitle = it },
                    label = { Text("اسم الصنف أو السلعة") },
                    singleLine = true,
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
                        value = prodPrice,
                        onValueChange = { prodPrice = it },
                        label = { Text("السعر (ر.ي)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedLabelColor = themeColors.accent,
                            unfocusedLabelColor = themeColors.textSecondary
                        )
                    )
                    OutlinedTextField(
                        value = prodDiscount,
                        onValueChange = { prodDiscount = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("خصم % (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedLabelColor = themeColors.accent,
                            unfocusedLabelColor = themeColors.textSecondary
                        )
                    )
                }

                OutlinedTextField(
                    value = prodCategory,
                    onValueChange = { prodCategory = it },
                    label = { Text("القسم / التصنيف (مثال: مشروبات، وجبات، أجهزة)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary,
                        focusedLabelColor = themeColors.accent,
                        unfocusedLabelColor = themeColors.textSecondary
                    )
                )

                OutlinedTextField(
                    value = prodDesc,
                    onValueChange = { prodDesc = it },
                    label = { Text("الوصف والمواصفات") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary,
                        focusedLabelColor = themeColors.accent,
                        unfocusedLabelColor = themeColors.textSecondary
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = prodImageUrl,
                        onValueChange = { prodImageUrl = it },
                        label = { Text("رابط الصورة (اختياري)", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedLabelColor = themeColors.accent,
                            unfocusedLabelColor = themeColors.textSecondary
                        )
                    )
                    Button(
                        onClick = { prodImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !isUploadingProdImg,
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(54.dp)
                    ) {
                        if (isUploadingProdImg) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black)
                        } else {
                            Text("صورة 📷", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (isUploadingProdImg) {
                                Toast.makeText(context, "يرجى الانتظار حتى يكتمل رفع الصورة", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val cleanTitle = prodTitle.trim()
                            val parsedPrice = prodPrice.trim().toDoubleOrNull()
                            if (cleanTitle.isBlank()) {
                                Toast.makeText(context, "يرجى كتابة اسم الصنف", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (parsedPrice == null || parsedPrice < 0.0) {
                                Toast.makeText(context, "يرجى إدخال سعر صحيح بالريال", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val discountPct = (prodDiscount.trim().toIntOrNull() ?: 0).coerceIn(0, 99)
                            val oldPriceVal = if (discountPct in 1..99 && parsedPrice > 0.0) {
                                kotlin.math.round(parsedPrice / (1.0 - discountPct / 100.0))
                            } else 0.0
                            val cleanCat = prodCategory.trim().ifBlank { "عام" }
                            val docId = "prod_${java.util.UUID.randomUUID().toString().take(8)}_${System.currentTimeMillis()}"
                            val productPayload = hashMapOf(
                                "id" to docId,
                                "ownerId" to entityId,
                                "storeId" to entityId,
                                "name" to cleanTitle,
                                "title" to cleanTitle,
                                "category" to cleanCat,
                                "subCategory" to cleanCat,
                                "price" to parsedPrice,
                                "priceYer" to parsedPrice.toInt(),
                                "oldPrice" to oldPriceVal,
                                "oldPriceYer" to oldPriceVal,
                                "discountPercent" to discountPct,
                                "isOffer" to (discountPct > 0),
                                "description" to prodDesc.trim(),
                                "imageUrl" to prodImageUrl.trim(),
                                "isAvailable" to true,
                                "isDeleted" to false,
                                "createdAt" to System.currentTimeMillis()
                            )
                            try {
                                viewModel.db.collection("products").document(docId).set(productPayload)
                                    .addOnSuccessListener {
                                        val localEntity = ProductEntity(
                                            id = docId,
                                            storeId = entityId,
                                            name = cleanTitle,
                                            description = prodDesc.trim(),
                                            category = cleanCat,
                                            price = parsedPrice,
                                            oldPrice = oldPriceVal,
                                            discountPercent = discountPct,
                                            isOffer = discountPct > 0,
                                            imageUrl = prodImageUrl.trim(),
                                            isAvailable = true
                                        )
                                        viewModel._products.value = (listOf(localEntity) + viewModel._products.value).distinctBy { it.id }
                                        Toast.makeText(context, "📦 تم إضافة الصنف بنجاح!", Toast.LENGTH_SHORT).show()
                                    }
                                    .addOnFailureListener { e ->
                                        Toast.makeText(context, "فشل حفظ الصنف: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                    }
                                onDismiss()
                            } catch (e: Exception) {
                                Toast.makeText(context, "حدث خطأ: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("إضافة الصنف ➕", fontWeight = FontWeight.Bold, color = Color.White)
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

@Composable
internal fun ProfileDeleteEntityConfirmDialog(
    collectionName: String,
    entityId: String,
    context: Context,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("⚠️ تأكيد حذف النشاط", fontWeight = FontWeight.Bold) },
        text = { Text("هل أنت متأكد من رغبتك في حذف هذا النشاط؟ سيتم إخفاؤه من قائمة الدليل والتطبيق، مع إمكانية استعادته لاحقاً من لوحة تحكم الأدمن.") },
        confirmButton = {
            Button(
                onClick = {
                    try {
                        viewModel.db.collection(collectionName).document(entityId).update("isDeleted", true)
                            .addOnSuccessListener {
                                Toast.makeText(context, "🗑️ تم حذف النشاط وإخفاؤه بنجاح", Toast.LENGTH_LONG).show()
                                viewModel.navigateToScreen(AppScreens.USER_BROWSE)
                            }
                            .addOnFailureListener { e ->
                                Toast.makeText(context, "فشل حذف النشاط: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                            }
                        onDismiss()
                    } catch (e: Exception) {
                        Toast.makeText(context, "حدث خطأ: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
            ) {
                Text("نعم، حذف النشاط", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("تراجع", maxLines = 1, softWrap = false)
            }
        }
    )
}
