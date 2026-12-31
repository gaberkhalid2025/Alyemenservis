package com.example

import com.example.utils.*
import com.example.ui.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.*
import com.example.ui.MainViewModel
import com.example.ui.isEnglish
import com.example.ui.tr
import com.example.ui.trText
import com.example.ui.theme.OnColorLight
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.utils.*

/**
 * 📈 Price Adjuster Modal for Store Owner / Admin (Supports All Items OR Single Selected Item)
 */
@Composable
fun BulkPriceAdjusterDialog(
    storeId: String,
    products: List<ProductEntity>,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    var targetScope by remember { mutableStateOf("SINGLE") } // "ALL" or "SINGLE"
    var selectedProductId by remember { mutableStateOf(products.firstOrNull()?.id ?: "") }
    var singleNewPriceInput by remember {
        mutableStateOf(products.find { it.id == (products.firstOrNull()?.id ?: "") }?.price?.toString() ?: "")
    }
    var percentInput by remember { mutableStateOf("10") }
    var actionType by remember { mutableStateOf("INCREASE") } // INCREASE or DECREASE
    var singleAdjustMode by remember { mutableStateOf("DIRECT") } // "DIRECT" (new price) or "PERCENT" (%)
    val context = LocalContext.current
    val isEn = isEnglish()

    val currentSelectedProduct = remember(selectedProductId, products) {
        products.find { it.id == selectedProductId }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, themeColors.accent),
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(tr("📈 رفع وتعديل الأسعار:", "📈 Adjust prices:"), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)

                // Scope selector: Single item vs All items
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = targetScope == "SINGLE",
                        onClick = {
                            targetScope = "SINGLE"
                            if (selectedProductId.isEmpty() && products.isNotEmpty()) {
                                selectedProductId = products.first().id
                                singleNewPriceInput = products.first().price.toString()
                            }
                        },
                        label = { Text(tr("🎯 سلعة/خدمة واحدة فقط", "🎯 Single item"), fontSize = 11.sp) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = targetScope == "ALL",
                        onClick = { targetScope = "ALL" },
                        label = { Text(tr("🌐 جميع السلع (${products.size})", "🌐 All items (${products.size})"), fontSize = 11.sp) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    )
                }

                if (targetScope == "SINGLE") {
                    if (products.isEmpty()) {
                        Text(tr("⚠️ لا توجد منتجات أو خدمات مضافة حالياً لتعديل سعرها.", "⚠️ No products or services available to update."), fontSize = 12.sp, color = StatusError)
                    } else {
                        // Product Picker
                        var expandedPicker by remember { mutableStateOf(false) }
                        Text(tr("اختر السلعة أو الخدمة المراد تعديل سعرها:", "Select the item to update:"), fontSize = 11.sp, color = themeColors.textSecondary)

                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedCard(
                                onClick = { expandedPicker = true },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.5f)),
                                colors = CardDefaults.outlinedCardColors(containerColor = themeColors.secondary.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = currentSelectedProduct?.name ?: tr("اختر منتج...", "Select product..."),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = themeColors.textPrimary
                                        )
                                        Text(
                                            text = tr(
                                                "السعر الحالي: ${currentSelectedProduct?.price ?: 0} ${currentSelectedProduct?.currency ?: "ريال"}",
                                                "Current price: ${currentSelectedProduct?.price ?: 0} ${currentSelectedProduct?.currency ?: "YER"}"
                                            ),
                                            fontSize = 10.sp,
                                            color = themeColors.accent
                                        )
                                    }
                                    Text("▼", color = themeColors.textPrimary, fontSize = 12.sp)
                                }
                            }

                            DropdownMenu(
                                expanded = expandedPicker,
                                onDismissRequest = { expandedPicker = false },
                                modifier = Modifier.background(themeColors.surface).fillMaxWidth(0.85f)
                            ) {
                                products.forEach { p ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(p.name, color = themeColors.textPrimary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                Text("${p.price} ${p.currency}", color = themeColors.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        },
                                        onClick = {
                                            selectedProductId = p.id
                                            singleNewPriceInput = p.price.toString()
                                            expandedPicker = false
                                        }
                                    )
                                }
                            }
                        }

                        // Single adjustment method: Direct Price or Percentage
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = singleAdjustMode == "DIRECT",
                                onClick = { singleAdjustMode = "DIRECT" },
                                label = { Text(tr("💰 إدخال السعر الجديد مباشرة", "💰 Direct price"), fontSize = 10.sp) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            )
                            FilterChip(
                                selected = singleAdjustMode == "PERCENT",
                                onClick = { singleAdjustMode = "PERCENT" },
                                label = { Text(tr("📊 نسبة مئوية (%)", "📊 Percentage (%)"), fontSize = 10.sp) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            )
                        }

                        if (singleAdjustMode == "DIRECT") {
                            OutlinedTextField(
                                value = singleNewPriceInput,
                                onValueChange = { singleNewPriceInput = it },
                                label = { Text(tr("السعر الجديد (${currentSelectedProduct?.currency ?: "ريال"})", "New price (${currentSelectedProduct?.currency ?: "YER"})"), color = themeColors.textSecondary) },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = themeColors.textPrimary,
                                    unfocusedTextColor = themeColors.textPrimary
                                )
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = actionType == "INCREASE",
                                    onClick = { actionType = "INCREASE" },
                                    label = { Text(tr("📈 رفع (+)", "📈 Increase (+)")) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                )
                                FilterChip(
                                    selected = actionType == "DECREASE",
                                    onClick = { actionType = "DECREASE" },
                                    label = { Text(tr("📉 تخفيض (-)", "📉 Decrease (-)")) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                )
                            }

                            OutlinedTextField(
                                value = percentInput,
                                onValueChange = { percentInput = it },
                                label = { Text(tr("النسبة المئوية (%)", "Percentage (%)"), color = themeColors.textSecondary) },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = themeColors.textPrimary,
                                    unfocusedTextColor = themeColors.textPrimary
                                )
                            )
                        }
                    }
                } else {
                    // ALL ITEMS
                    Text(
                        tr(
                            "سيتم تطبيق نسبة التعديل على جميع السلع والخدمات (${products.size} عنصر):",
                            "Apply percentage adjustment to all items (${products.size}):"
                        ),
                        fontSize = 11.sp,
                        color = themeColors.textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = actionType == "INCREASE",
                            onClick = { actionType = "INCREASE" },
                            label = { Text(tr("📈 رفع أسعار الجميع (+)", "📈 Increase all (+)")) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = actionType == "DECREASE",
                            onClick = { actionType = "DECREASE" },
                            label = { Text(tr("📉 تخفيض أسعار الجميع (-)", "📉 Decrease all (-)")) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        )
                    }

                    OutlinedTextField(
                        value = percentInput,
                        onValueChange = { percentInput = it },
                        label = { Text(tr("النسبة المئوية لجميع المنتجات (%)", "Percentage for all products (%)"), color = themeColors.textSecondary) },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(tr("إلغاء", "Cancel"), color = themeColors.textSecondary, maxLines = 1, softWrap = false)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (targetScope == "SINGLE") {
                                val prod = currentSelectedProduct ?: return@Button
                                val newPrice = if (singleAdjustMode == "DIRECT") {
                                    singleNewPriceInput.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
                                } else {
                                    val pct = percentInput.trim().toDoubleOrNull()
                                    if (pct == null || !pct.isFinite() || pct <= 0.0 || (actionType == "DECREASE" && pct >= 100.0)) {
                                        null
                                    } else {
                                        val factor = if (actionType == "INCREASE") (1.0 + pct / 100.0) else (1.0 - pct / 100.0)
                                        (prod.price * factor).let { Math.round(it * 10.0) / 10.0 }.coerceAtLeast(0.0)
                                    }
                                }
                                if (newPrice == null) {
                                    android.widget.Toast.makeText(
                                        context,
                                        trText("يرجى إدخال قيمة رقمية صالحة", "Please enter a valid number", isEn),
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                viewModel.saveProduct(prod.copy(price = newPrice))
                                android.widget.Toast.makeText(
                                    context,
                                    trText("✅ تم تحديث سعر '${prod.name}' إلى $newPrice ${prod.currency} بنجاح!", "✅ Updated '${prod.name}' to $newPrice ${prod.currency}", isEn),
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                                onDismiss()
                            } else {
                                if (products.isEmpty()) return@Button
                                val pct = percentInput.trim().toDoubleOrNull()
                                if (pct == null || !pct.isFinite() || pct <= 0.0 || (actionType == "DECREASE" && pct >= 100.0)) {
                                    android.widget.Toast.makeText(
                                        context,
                                        trText("يرجى إدخال نسبة مئوية صالحة (بين 0 و100 عند التخفيض)", "Please enter a valid percentage (0-100 for decrease)", isEn),
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                val factor = if (actionType == "INCREASE") (1.0 + pct / 100.0) else (1.0 - pct / 100.0)
                                products.forEach { p ->
                                    val newP = (p.price * factor).let { Math.round(it * 10.0) / 10.0 }.coerceAtLeast(0.0)
                                    viewModel.saveProduct(p.copy(price = newP))
                                }
                                android.widget.Toast.makeText(
                                    context,
                                    trText("✅ تم تحديث أسعار ${products.size} منتج وخدمة بنجاح!", "✅ Updated prices for ${products.size} items", isEn),
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                                onDismiss()
                            }
                        },
                        enabled = products.isNotEmpty(),
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                    ) {
                        Text(
                            if (targetScope == "SINGLE") tr("حفظ السعر المحدد", "Save price") else tr("تطبيق على جميع المنتجات", "Apply to all"),
                            color = themeColors.scheme.onTertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * ➕ Quick Add Product Modal for Store Owner / Admin
 */
@Composable
fun QuickAddProductDialog(
    storeId: String,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var priceStr by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("خدمات") }
    var isOffer by remember { mutableStateOf(false) }
    var productImageBase64 by remember { mutableStateOf("") }

    val context = LocalContext.current
    val isEn = isEnglish()

    val productImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                val base64 = com.example.utils.compressAndResizeImageUri(context, uri, 800, 70)
                if (base64.isNotEmpty()) {
                    productImageBase64 = base64
                    android.widget.Toast.makeText(context, trText("📷 تم اختيار ضغط صورة المنتج بنجاح!", "📷 Product image selected!", isEn), android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn("StoreProductModals", "Product image pick failed: ${e.message}")
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, themeColors.accent),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(tr("➕ إضافة منتج / سلعة جديدة للمتجر:", "➕ Add new product:"), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(tr("اسم المنتج / السلعة", "Product name"), color = themeColors.textSecondary) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text(tr("وصف السلعة / التفاصيل", "Description / details"), color = themeColors.textSecondary) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceStr,
                        onValueChange = { priceStr = it },
                        label = { Text(tr("السعر (YER)", "Price (YER)"), color = themeColors.textSecondary) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text(tr("التبويب / القسم", "Category"), color = themeColors.textSecondary) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { productImagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (productImageBase64.isNotEmpty()) StatusSuccess else themeColors.accent)
                    ) {
                        Text(
                            if (productImageBase64.isNotEmpty()) tr("تم اختيار صورة 📷", "Image selected 📷") else tr("رفع صورة المنتج 📷", "Upload image 📷"),
                            fontSize = 11.sp,
                            color = if (productImageBase64.isNotEmpty()) OnColorLight else themeColors.scheme.onTertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isOffer, onCheckedChange = { isOffer = it })
                        Text(tr("عرض خاص 🔥", "Special offer 🔥"), fontSize = 11.sp, color = themeColors.textPrimary)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(tr("إلغاء", "Cancel"), color = themeColors.textSecondary) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val cleanName = name.trim()
                            if (cleanName.isBlank()) {
                                android.widget.Toast.makeText(context, trText("يرجى إدخال اسم المنتج أولاً", "Please enter a product name first", isEn), android.widget.Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val parsedPrice = if (priceStr.isBlank()) 0.0 else priceStr.trim().toDoubleOrNull()
                            if (parsedPrice == null || !parsedPrice.isFinite() || parsedPrice < 0.0) {
                                android.widget.Toast.makeText(context, trText("يرجى إدخال سعر صالح (رقم غير سالب)", "Please enter a valid non-negative price", isEn), android.widget.Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val p = ProductEntity(
                                storeId = storeId,
                                name = cleanName,
                                description = desc.trim(),
                                price = parsedPrice,
                                category = category.trim().ifBlank { trText("خدمات", "Services", isEn) },
                                isOffer = isOffer,
                                imageUrl = if (productImageBase64.isNotEmpty()) "data:image/jpeg;base64,$productImageBase64" else ""
                            )
                            viewModel.saveProduct(p)
                            android.widget.Toast.makeText(context, trText("✅ تم إضافة المنتج بنجاح!", "✅ Product added successfully!", isEn), android.widget.Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                    ) {
                        Text(tr("حفظ السلعة", "Save product"), color = themeColors.scheme.onTertiary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
