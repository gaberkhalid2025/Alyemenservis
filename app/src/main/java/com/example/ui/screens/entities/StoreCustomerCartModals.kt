package com.example.ui.screens.entities

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BookingEntity
import com.example.data.ProductEntity
import com.example.data.SpecialOfferEntity
import com.example.data.StoreEntity
import com.example.ui.MainViewModel
import com.example.ui.components.SmartAsyncImage
import com.example.ui.helpers.AppPreferenceHelper
import com.example.ui.isEnglish
import com.example.ui.tr
import com.example.ui.trText
import com.example.utils.BookingStatus
import com.example.utils.VisualThemePalette
import com.example.utils.safeStartActivity

internal fun formatYemenWhatsAppPhone(rawPhone: String): String {
    val clean = AppPreferenceHelper.normalizePhoneNumber(rawPhone)
    return if (clean.startsWith("967")) clean else "967$clean"
}

@Composable
fun CartCheckoutModal(
    cartItems: List<Pair<ProductEntity, Int>>,
    store: StoreEntity,
    viewModel: MainViewModel,
    activeOffers: List<SpecialOfferEntity> = emptyList(),
    onDismiss: () -> Unit,
    onOrderPlaced: () -> Unit
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    val savedPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val savedName by viewModel.currentUserName.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    var customerPhoneInput by remember(savedPhone) { mutableStateOf(savedPhone) }
    var customerNameInput by remember(savedName) { mutableStateOf(savedName) }
    var notesInput by remember { mutableStateOf("") }
    var couponInput by remember { mutableStateOf("") }
    var appliedOffer by remember { mutableStateOf<SpecialOfferEntity?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var showGuestRegisterDialog by remember { mutableStateOf(false) }

    val subtotal = cartItems.sumOf { (p, q) -> p.price * q }
    val discountAmount = appliedOffer?.let { offer ->
        subtotal * (offer.discountPercent.coerceIn(0, 95) / 100.0)
    } ?: 0.0
    val total = (subtotal - discountAmount).coerceAtLeast(0.0)
    val summaryText = cartItems.joinToString(" + ") { (p, q) -> "${p.name} × $q" }
    val currencyLabel = tr("ريال يمني", "YER")

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            val count = cartItems.sumOf { it.second }
            Text(tr("إتمام طلب السلة ($count أصناف) 🛒", "Checkout Cart ($count items) 🛒"), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(summaryText, fontSize = 11.5.sp)
                if (appliedOffer != null && discountAmount > 0) {
                    Text(
                        tr("الإجمالي قبل الخصم: ${com.example.utils.formatCurrencyYer(subtotal, currencyLabel)}", "Subtotal: ${com.example.utils.formatCurrencyYer(subtotal, currencyLabel)}"),
                        fontSize = 11.sp,
                        textDecoration = TextDecoration.LineThrough,
                        color = Color.Gray
                    )
                    Text(
                        tr("بعد خصم (${appliedOffer?.discountPercent}% - ${appliedOffer?.couponCode}): ${com.example.utils.formatCurrencyYer(total, currencyLabel)}", "After discount (${appliedOffer?.discountPercent}% - ${appliedOffer?.couponCode}): ${com.example.utils.formatCurrencyYer(total, currencyLabel)}"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF10B981)
                    )
                } else {
                    Text(tr("الإجمالي: ${com.example.utils.formatCurrencyYer(total, currencyLabel)}", "Total: ${com.example.utils.formatCurrencyYer(total, currencyLabel)}"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                }
                if (activeOffers.any { it.couponCode.isNotBlank() && it.isEnabled }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = couponInput,
                            onValueChange = { couponInput = it },
                            label = { Text(tr("كود خصم (اختياري)", "Coupon code (optional)"), fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val match = activeOffers.firstOrNull {
                                    it.isEnabled && it.couponCode.isNotBlank() && it.couponCode.equals(couponInput.trim(), ignoreCase = true)
                                }
                                appliedOffer = match
                                Toast.makeText(
                                    context,
                                    if (match != null) trText("تم تطبيق خصم ${match.discountPercent}% ✅", "${match.discountPercent}% discount applied ✅", isEn)
                                    else trText("كود الخصم غير صحيح أو منتهي", "Invalid or expired coupon code", isEn),
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(tr("تطبيق", "Apply"), fontSize = 11.sp)
                        }
                    }
                }
                OutlinedTextField(value = customerNameInput, onValueChange = { customerNameInput = it }, label = { Text(tr("اسمك الكريم", "Your Name")) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = customerPhoneInput,
                    onValueChange = { customerPhoneInput = it },
                    label = { Text(tr("رقم هاتفك للتواصل", "Contact Phone")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = notesInput, onValueChange = { notesInput = it }, label = { Text(tr("العنوان والملاحظات", "Address & Notes")) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val waNum = formatYemenWhatsAppPhone(store.phone)
                        if (waNum.isNotBlank()) {
                            val itemsLines = cartItems.joinToString("\n") { (p, q) -> "• ${p.name} × $q (${com.example.utils.formatCurrencyYer(p.price * q)})" }
                            val couponNote = appliedOffer?.let { "\n${trText("كوبون", "Coupon", isEn)}: ${it.couponCode} (-${it.discountPercent}%)" }.orEmpty()
                            val msg = trText(
                                "مرحباً ${store.name}، أرغب في طلب:\n$itemsLines$couponNote\nالإجمالي النهائي: ${com.example.utils.formatCurrencyYer(total, currencyLabel)}\n${if (customerNameInput.isNotBlank()) "العميل: $customerNameInput\n" else ""}${if (notesInput.isNotBlank()) "العنوان/ملاحظات: $notesInput" else ""}",
                                "Hello ${store.name}, I would like to order:\n$itemsLines$couponNote\nFinal Total: ${com.example.utils.formatCurrencyYer(total, currencyLabel)}\n${if (customerNameInput.isNotBlank()) "Customer: $customerNameInput\n" else ""}${if (notesInput.isNotBlank()) "Address/Notes: $notesInput" else ""}",
                                isEn
                            )
                            context.safeStartActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waNum?text=${Uri.encode(msg)}")),
                                trText("تعذر فتح واتساب", "Could not open WhatsApp", isEn)
                            )
                        }
                        onOrderPlaced()
                    },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) {
                    Text(tr("واتساب 💬", "WhatsApp 💬"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Button(
                    onClick = {
                        if (com.example.utils.AuthSessionHelper.isGuest(currentUserId, requireFirebaseUser = true)) {
                            Toast.makeText(context, trText("يرجى تسجيل الدخول أو إنشاء حساب لإتمام الطلب", "Please sign in or register to place an order", isEn), Toast.LENGTH_SHORT).show()
                            showGuestRegisterDialog = true
                        } else if (customerPhoneInput.isBlank()) {
                            Toast.makeText(context, trText("يرجى إدخال رقم هاتفك أولاً", "Please enter your phone number first", isEn), Toast.LENGTH_SHORT).show()
                        } else if (!isSubmitting) {
                            isSubmitting = true
                            val couponTag = appliedOffer?.let { " | ${trText("كوبون", "Coupon", isEn)}: ${it.couponCode} (-${it.discountPercent}%)" }.orEmpty()
                            val detailsCombined = (notesInput.trim() + couponTag).trim()
                            val booking = BookingEntity(
                                customerName = customerNameInput.trim().ifBlank { trText("عميل المتجر", "Store Customer", isEn) },
                                customerPhone = customerPhoneInput.trim(),
                                customerArea = notesInput.trim().ifBlank { store.localNeighborhood.ifBlank { store.cityId } },
                                serviceType = summaryText,
                                serviceDetails = detailsCombined,
                                providerId = store.id,
                                providerName = store.name,
                                providerPhone = store.phone,
                                category = store.categoryId.ifBlank { "STORE" },
                                totalAmount = total,
                                price = total,
                                status = BookingStatus.PENDING.code
                            )
                            viewModel.bookingViewModel.createBooking(booking) { success ->
                                isSubmitting = false
                                if (success) {
                                    Toast.makeText(context, trText("تم تسجيل طلبك وإرساله للمتجر بنجاح ✅", "Your order was sent to the store ✅", isEn), Toast.LENGTH_SHORT).show()
                                    onOrderPlaced()
                                } else {
                                    Toast.makeText(context, trText("تعذر إرسال الطلب، يرجى التحقق من الاتصال", "Failed to send order, check your connection", isEn), Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F2B48))
                ) {
                    Text(if (isSubmitting) tr("جاري الإرسال...", "Sending...") else tr("تأكيد الطلب ✅", "Confirm Order ✅"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!isSubmitting) onDismiss() }, enabled = !isSubmitting) {
                Text(tr("إلغاء", "Cancel"))
            }
        }
    )

    if (showGuestRegisterDialog) {
        com.example.ui.screens.register.GuestRegistrationDialog(
            viewModel = viewModel,
            themeColors = com.example.utils.resolveThemePalette(viewModel.settings.value),
            onDismiss = { showGuestRegisterDialog = false },
            onRegisterCompleted = { regName, regPhone, _, _ ->
                if (regName.isNotBlank()) customerNameInput = regName
                if (regPhone.isNotBlank()) customerPhoneInput = regPhone
                showGuestRegisterDialog = false
            }
        )
    }
}

@Composable
fun QuickProductOrderModal(
    product: ProductEntity,
    store: StoreEntity,
    viewModel: MainViewModel,
    activeOffers: List<SpecialOfferEntity> = emptyList(),
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    val savedPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val savedName by viewModel.currentUserName.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    var customerPhoneInput by remember(savedPhone) { mutableStateOf(savedPhone) }
    var customerNameInput by remember(savedName) { mutableStateOf(savedName) }
    var notesInput by remember { mutableStateOf("") }
    var couponInput by remember { mutableStateOf("") }
    var appliedOffer by remember { mutableStateOf<SpecialOfferEntity?>(null) }
    var quantity by remember { mutableIntStateOf(1) }
    var isSubmitting by remember { mutableStateOf(false) }
    var showGuestRegisterDialog by remember { mutableStateOf(false) }

    val subtotal = product.price * quantity
    val discountAmount = appliedOffer?.let { subtotal * (it.discountPercent.coerceIn(0, 95) / 100.0) } ?: 0.0
    val finalTotal = (subtotal - discountAmount).coerceAtLeast(0.0)
    val currencyLabel = tr("ريال يمني", "YER")

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = Color(0xFF10B981))
                Text(tr("طلب سلعة: ${product.name}", "Order Item: ${product.name}"), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!product.isAvailable) {
                    Text(tr("⚠️ هذا الصنف غير متوفر حالياً لدى المتجر", "⚠️ This item is currently unavailable"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
                }
                if (appliedOffer != null && discountAmount > 0) {
                    Text(
                        text = tr("السعر قبل الخصم: ${com.example.utils.formatCurrencyYer(subtotal, currencyLabel)}", "Subtotal: ${com.example.utils.formatCurrencyYer(subtotal, currencyLabel)}"),
                        fontSize = 11.sp,
                        textDecoration = TextDecoration.LineThrough,
                        color = Color.Gray
                    )
                    Text(
                        text = tr("بعد خصم ${appliedOffer?.discountPercent}%: ${com.example.utils.formatCurrencyYer(finalTotal, currencyLabel)}", "After ${appliedOffer?.discountPercent}% off: ${com.example.utils.formatCurrencyYer(finalTotal, currencyLabel)}"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF10B981)
                    )
                } else {
                    Text(
                        text = tr("السعر الإجمالي: ${com.example.utils.formatCurrencyYer(finalTotal, currencyLabel)}", "Total Price: ${com.example.utils.formatCurrencyYer(finalTotal, currencyLabel)}"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF10B981)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(tr("الكمية:", "Quantity:"), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    IconButton(onClick = { if (quantity > 1) quantity-- }, modifier = Modifier.size(48.dp)) {
                        Text("-", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("$quantity", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { quantity++ }, modifier = Modifier.size(48.dp)) {
                        Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (activeOffers.any { it.couponCode.isNotBlank() && it.isEnabled }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = couponInput,
                            onValueChange = { couponInput = it },
                            label = { Text(tr("كود خصم", "Coupon code"), fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val match = activeOffers.firstOrNull {
                                    it.isEnabled && it.couponCode.isNotBlank() && it.couponCode.equals(couponInput.trim(), ignoreCase = true)
                                }
                                appliedOffer = match
                                Toast.makeText(
                                    context,
                                    if (match != null) trText("تم تطبيق خصم ${match.discountPercent}% ✅", "${match.discountPercent}% discount applied ✅", isEn)
                                    else trText("كود الخصم غير صحيح", "Invalid coupon code", isEn),
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(tr("تطبيق", "Apply"), fontSize = 11.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = customerNameInput,
                    onValueChange = { customerNameInput = it },
                    label = { Text(tr("اسمك الكريم", "Your Name")) },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = customerPhoneInput,
                    onValueChange = { customerPhoneInput = it },
                    label = { Text(tr("رقم هاتفك للتواصل", "Contact Phone")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text(tr("ملاحظات إضافية أو العنوان", "Address or Notes")) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val waNum = formatYemenWhatsAppPhone(store.phone)
                        val couponNote = appliedOffer?.let { "• ${trText("كوبون خصم", "Coupon", isEn)}: ${it.couponCode} (-${it.discountPercent}%)\n" }.orEmpty()
                        val message = trText(
                            "مرحباً ${store.name}، أرغب في طلب:\n• السلعة: ${product.name}\n• الكمية: $quantity\n$couponNote• الإجمالي: ${com.example.utils.formatCurrencyYer(finalTotal, currencyLabel)}\n${if (customerNameInput.isNotBlank()) "• العميل: $customerNameInput\n" else ""}${if (notesInput.isNotBlank()) "• ملاحظات: $notesInput\n" else ""}\nتم الإرسال عبر دليل خدمات اليمن 🇾🇪",
                            "Hello ${store.name}, I would like to order:\n• Item: ${product.name}\n• Quantity: $quantity\n$couponNote• Total: ${com.example.utils.formatCurrencyYer(finalTotal, currencyLabel)}\n${if (customerNameInput.isNotBlank()) "• Customer: $customerNameInput\n" else ""}${if (notesInput.isNotBlank()) "• Notes: $notesInput\n" else ""}\nSent via Yemen Services Directory",
                            isEn
                        )
                        val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waNum?text=${Uri.encode(message)}"))
                        context.safeStartActivity(waIntent, trText("تعذر فتح تطبيق الواتساب", "Could not open WhatsApp", isEn))
                        onDismiss()
                    },
                    enabled = product.isAvailable && !isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) {
                    Text(tr("واتساب 💬", "WhatsApp 💬"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }

                Button(
                    onClick = {
                        if (com.example.utils.AuthSessionHelper.isGuest(currentUserId, requireFirebaseUser = true)) {
                            Toast.makeText(context, trText("يرجى تسجيل الدخول أو إنشاء حساب لإتمام الطلب", "Please sign in or register to place an order", isEn), Toast.LENGTH_SHORT).show()
                            showGuestRegisterDialog = true
                        } else if (customerPhoneInput.isBlank()) {
                            Toast.makeText(context, trText("يرجى إدخال رقم هاتفك أولاً", "Please enter your phone number first", isEn), Toast.LENGTH_SHORT).show()
                        } else if (!isSubmitting) {
                            isSubmitting = true
                            val couponTag = appliedOffer?.let { " | ${trText("كوبون", "Coupon", isEn)}: ${it.couponCode} (-${it.discountPercent}%)" }.orEmpty()
                            val detailsCombined = (notesInput.trim() + couponTag).trim()
                            val booking = BookingEntity(
                                customerName = customerNameInput.trim().ifBlank { trText("عميل المتجر", "Store Customer", isEn) },
                                customerPhone = customerPhoneInput.trim(),
                                customerArea = notesInput.trim().ifBlank { store.localNeighborhood.ifBlank { store.cityId } },
                                serviceType = "${product.name} × $quantity",
                                serviceDetails = detailsCombined,
                                providerId = store.id,
                                providerName = store.name,
                                providerPhone = store.phone,
                                category = store.categoryId.ifBlank { "STORE" },
                                totalAmount = finalTotal,
                                price = finalTotal,
                                status = BookingStatus.PENDING.code
                            )
                            viewModel.bookingViewModel.createBooking(booking) { success ->
                                isSubmitting = false
                                if (success) {
                                    Toast.makeText(context, trText("تم تسجيل طلبك وإرساله للمتجر بنجاح ✅", "Your order was sent to the store ✅", isEn), Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                } else {
                                    Toast.makeText(context, trText("تعذر إرسال الطلب، يرجى التحقق من الاتصال", "Failed to send order, check your connection", isEn), Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    enabled = product.isAvailable && !isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F2B48))
                ) {
                    Text(if (isSubmitting) tr("جاري الإرسال...", "Sending...") else tr("تأكيد الطلب 🛒", "Confirm Order 🛒"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!isSubmitting) onDismiss() }, enabled = !isSubmitting) {
                Text(tr("إلغاء", "Cancel"))
            }
        }
    )

    if (showGuestRegisterDialog) {
        com.example.ui.screens.register.GuestRegistrationDialog(
            viewModel = viewModel,
            themeColors = com.example.utils.resolveThemePalette(viewModel.settings.value),
            onDismiss = { showGuestRegisterDialog = false },
            onRegisterCompleted = { regName, regPhone, _, _ ->
                if (regName.isNotBlank()) customerNameInput = regName
                if (regPhone.isNotBlank()) customerPhoneInput = regPhone
                showGuestRegisterDialog = false
            }
        )
    }
}
