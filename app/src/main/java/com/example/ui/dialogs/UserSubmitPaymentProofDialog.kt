@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.dialogs




import android.content.Intent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import okhttp3.MediaType.Companion.toMediaType

import com.example.*

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.*
import com.example.utils.*
import com.example.ui.MainViewModel
import com.example.ui.components.*
import com.example.ui.dialogs.*
import com.example.ui.screens.home.*
import com.example.ui.screens.map.*
import com.example.ui.screens.bookings.*
import com.example.ui.screens.admin.*
import com.example.ui.screens.assistant.*
import com.example.ui.screens.register.*
import com.example.ui.screens.status.*
import com.example.ui.screens.about.*
import com.example.ui.screens.chat.*
import com.example.ui.screens.notifications.*
import com.example.ui.screens.dashboard.*
import com.example.ui.*
import com.example.ui.theme.*
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@Composable
fun UserSubmitPaymentProofDialog(
    booking: com.example.data.BookingEntity,
    viewModel: MainViewModel,
    paymentWallets: List<com.example.data.PaymentWalletEntity>,
    settingsState: com.example.data.AdminSettingsEntity,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    val scope = rememberCoroutineScope()
    val activeDepositWallets = remember(paymentWallets) {
        paymentWallets.filter {
            it.status == "active" && it.isVisibleToUsers && (it.walletType == "DEPOSIT" || it.walletType == "BOTH")
        }
    }
    var selectedWallet by remember(activeDepositWallets) {
        mutableStateOf(activeDepositWallets.firstOrNull())
    }
    var transferIdInput by remember { mutableStateOf("") }
    var accountNameInput by remember { mutableStateOf("") }
    var photoInput by remember { mutableStateOf("") }
    var showConfirmSubmitDialog by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }

    BackHandler(enabled = true, onBack = onDismiss)

    val requiredAmount = when {
        booking.totalAmount > 0.0 -> booking.totalAmount
        booking.advancePayment > 0.0 -> booking.advancePayment
        booking.price > 0.0 -> booking.price
        else -> 0.0
    }

    val proofPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    val bitmap = context.contentResolver.openInputStream(uri)?.use {
                        android.graphics.BitmapFactory.decodeStream(it)
                    }
                    if (bitmap != null) {
                        val compressedBytes = com.example.utils.FirebaseStorageUploader.compressBitmapToBytes(
                            bitmap = bitmap,
                            maxDimension = 800,
                            maxSizeBytes = 300 * 1024L
                        )
                        val tempFile = java.io.File(context.cacheDir, "proof_${System.currentTimeMillis()}.webp")
                        java.io.FileOutputStream(tempFile).use { it.write(compressedBytes) }
                        withContext(kotlinx.coroutines.Dispatchers.Main) {
                            photoInput = Uri.fromFile(tempFile).toString()
                            viewModel.triggerNotification(
                                trText("📸 تم اختيار وضغط صورة الإثبات بنجاح!", "📸 Proof image selected and compressed!", isEn)
                            )
                        }
                    } else {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            photoInput = uri.toString()
                        }
                    }
                } catch (e: Exception) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        photoInput = uri.toString()
                    }
                }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    tr("💳 سداد رسوم الحجز والخدمة بالمنصة", "💳 Pay Booking & Service Fees"),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.accent
                )

                val amountLabel = remember(requiredAmount) {
                    if (requiredAmount % 1.0 == 0.0) requiredAmount.toInt().toString()
                    else String.format(java.util.Locale.US, "%.2f", requiredAmount)
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = themeColors.accent.copy(alpha = 0.15f)),
                    border = BorderStroke(1.dp, themeColors.accent),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            tr("💰 المبلغ المطلوب سداده:", "💰 Amount Due:"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.textPrimary
                        )
                        Text(
                            tr("$amountLabel ريال يمني", "$amountLabel YER"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = themeColors.accent
                        )
                    }
                }

                Text(
                    tr(
                        "يرجى اختيار أحد الحسابات / المحافظ التالية والتحويل إليها بقيمة المبلغ المطلوب:",
                        "Please select one of the accounts/wallets below and transfer the due amount:"
                    ),
                    fontSize = 11.sp,
                    color = themeColors.textSecondary
                )

                if (activeDepositWallets.isEmpty()) {
                    Text(
                        tr(
                            "⚠️ عذراً، لا توجد محافظ إيداع مفعلة حالياً بالمنصة للتسديد. يرجى مراجعة المشرفين.",
                            "⚠️ Sorry, no deposit wallets are currently active. Please contact support."
                        ),
                        fontSize = 11.sp,
                        color = StatusError
                    )
                } else {
                    Text(
                        tr("المحافظ والحسابات المتاحة للتحويل:", "Available Wallets & Accounts:"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.textPrimary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeDepositWallets.forEach { wallet ->
                            val isSel = selectedWallet?.id == wallet.id
                            val name = when (wallet.provider) {
                                "jeeb" -> tr("جيب 📱", "Jeeb 📱")
                                "alKarimi" -> tr("الكريمي 🏦", "Al-Kuraimi 🏦")
                                "jawaly" -> tr("جوالي 📲", "Jawali 📲")
                                "floosi" -> tr("فلوسي 💳", "Floosi 💳")
                                "cashExchange" -> tr("حوالة 💸", "Remittance 💸")
                                "foreignCurrency" -> tr("عملات 🌐", "Currency 🌐")
                                "yemenMobile" -> tr("يمن كاش 🇾🇪", "Yemen Cash 🇾🇪")
                                else -> wallet.accountNameAr.ifBlank { wallet.accountName }.take(12)
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .background(
                                        if (isSel) themeColors.accent else themeColors.secondary,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .border(0.8.dp, if (isSel) Color.Transparent else themeColors.border, RoundedCornerShape(8.dp))
                                    .clickable { selectedWallet = wallet }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    name,
                                    color = if (isSel) themeColors.scheme.onTertiary else themeColors.scheme.onSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                selectedWallet?.let { wallet ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = themeColors.background.copy(alpha = 0.65f)),
                        border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                tr("رقم الحساب/المحفظة للتحويل: ${wallet.walletNumber}", "Transfer Account/Wallet No.: ${wallet.walletNumber}"),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.accent
                            )
                            Text(
                                tr("اسم صاحب الحساب المستلم: ${wallet.accountNameAr}", "Recipient Name: ${wallet.accountNameAr}"),
                                fontSize = 11.sp,
                                color = themeColors.textPrimary
                            )
                            if (wallet.description.isNotEmpty()) {
                                Text(
                                    tr("تعليمات: ${wallet.description}", "Instructions: ${wallet.description}"),
                                    fontSize = 10.sp,
                                    color = themeColors.textSecondary
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = themeColors.border.copy(alpha = 0.3f))
                Text(
                    tr("يرجى تعبئة بيانات التحويل بعد إرسال المبلغ المالي:", "Please enter the transfer details after sending the payment:"),
                    fontSize = 11.sp,
                    color = themeColors.textSecondary
                )

                OutlinedTextField(
                    value = transferIdInput,
                    onValueChange = { transferIdInput = it },
                    label = { Text(tr("رقم الحوالة المرجعي / رقم العملية (الـ ID)", "Transfer Reference / Transaction ID"), fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                OutlinedTextField(
                    value = accountNameInput,
                    onValueChange = { accountNameInput = it },
                    label = { Text(tr("اسم المرسل الكامل (صاحب المحفظة المحوِلة)", "Sender Full Name (Wallet Holder)"), fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                Button(
                    onClick = {
                        proofPickerLauncher.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (photoInput.isNotEmpty()) StatusSuccess else themeColors.primary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(
                        if (photoInput.isNotEmpty()) {
                            tr("✅ تم اختيار صورة الإثبات (اضغط لتغييرها)", "✅ Proof image selected (tap to change)")
                        } else {
                            tr("📷 رفع صورة الإثبات أو لقطة الشاشة من الهاتف", "📷 Upload payment screenshot or receipt")
                        },
                        color = if (photoInput.isNotEmpty()) OnColorLight else themeColors.scheme.onPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (photoInput.isNotBlank()) {
                    SmartAsyncImage(
                        model = photoInput,
                        contentDescription = tr("معاينة صورة إثبات السداد", "Payment proof preview"),
                        contentScale = ContentScale.Crop,
                        fallbackEmoji = "🧾",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, themeColors.accent.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (transferIdInput.isBlank() || accountNameInput.isBlank()) {
                                viewModel.triggerNotification(
                                    trText("❌ يرجى ملء رقم الحوالة واسم مرسل الحوالة كاملاً", "❌ Please fill in transfer ID and sender full name", isEn)
                                )
                                return@Button
                            }
                            if (settingsState.requirePaymentProofImage && photoInput.isBlank()) {
                                viewModel.triggerNotification(
                                    trText("❌ الإدارة تتطلب إرفاق صورة الإثبات أو لقطة الشاشة للتحقق!", "❌ Payment proof screenshot is required for verification!", isEn)
                                )
                                return@Button
                            }
                            if (selectedWallet == null) {
                                viewModel.triggerNotification(
                                    trText("❌ يرجى اختيار المحفظة / الحساب المحول إليه", "❌ Please select the destination wallet/account", isEn)
                                )
                                return@Button
                            }
                            showConfirmSubmitDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(tr("إرسال إثبات التحويل 📤", "Submit Payment Proof 📤"), color = themeColors.scheme.onTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.dp, themeColors.border),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(tr("إلغاء", "Cancel"), color = themeColors.textPrimary, fontSize = 11.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }

    if (showConfirmSubmitDialog) {
        val wallet = selectedWallet
        AlertDialog(
            onDismissRequest = { showConfirmSubmitDialog = false },
            title = { Text(tr("تأكيد إرسال إثبات السداد", "Confirm Payment Proof Submission"), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("هل أنت متأكد من صحة بيانات التحويل؟", "Are you sure the transfer details are accurate?"))
                    Text(
                        tr("• المبلغ: ${requiredAmount.toInt()} ريال يمني", "• Amount: ${requiredAmount.toInt()} YER"),
                        fontWeight = FontWeight.Bold,
                        color = themeColors.accent
                    )
                    if (wallet != null) {
                        Text(tr("• المحفظة: ${wallet.provider} (${wallet.walletNumber.ifEmpty { wallet.bankAccountNumber }})", "• Wallet: ${wallet.provider} (${wallet.walletNumber.ifEmpty { wallet.bankAccountNumber }})"))
                    }
                    Text(tr("• رقم الحوالة: $transferIdInput", "• Transfer ID: $transferIdInput"))
                    Text(tr("• اسم المرسل: $accountNameInput", "• Sender Name: $accountNameInput"))
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSubmitting,
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        if (isSubmitting) return@Button
                        val currentWallet = selectedWallet ?: return@Button
                        isSubmitting = true
                        val paymentId = "pay_" + UUID.randomUUID().toString().take(12)
                        scope.launch {
                            var resolvedPhoto = ""
                            if (photoInput.isNotBlank()) {
                                resolvedPhoto = if (
                                    photoInput.startsWith("https://", ignoreCase = true) ||
                                    photoInput.startsWith("http://", ignoreCase = true) ||
                                    photoInput.startsWith("data:image", ignoreCase = true)
                                ) {
                                    photoInput
                                } else {
                                    val parsedUri = runCatching { Uri.parse(photoInput) }.getOrNull()
                                    val storageUrl = if (parsedUri != null) {
                                        kotlinx.coroutines.withTimeoutOrNull(18_000L) {
                                            FirebaseStorageUploader.uploadImageUri(
                                                context = context,
                                                uri = parsedUri,
                                                storagePath = "payment_proofs/$paymentId/proof.webp",
                                                maxDimension = 800,
                                                maxSizeBytes = 300 * 1024L,
                                                userType = "USER"
                                            ).getOrNull()
                                        }
                                    } else null

                                    if (!storageUrl.isNullOrBlank()) {
                                        storageUrl
                                    } else {
                                        // Fallback مضغوط (< 90 KB) عبر Base64 عند تعذر الرفع السحابي حتى لا يُحفظ مسار محلي ميت
                                        val compactBytes = if (parsedUri != null) {
                                            FirebaseStorageUploader.compressImageToBytes(
                                                context = context,
                                                imageUri = parsedUri,
                                                maxDimension = 640,
                                                maxSizeBytes = 90 * 1024L
                                            )
                                        } else null
                                        if (compactBytes != null && compactBytes.size <= 110 * 1024) {
                                            "data:image/webp;base64," + CompatBase64.encodeNoWrap(compactBytes)
                                        } else ""
                                    }
                                }
                            }

                            if (settingsState.requirePaymentProofImage && resolvedPhoto.isBlank()) {
                                isSubmitting = false
                                viewModel.triggerNotification(
                                    trText("❌ تعذر رفع صورة الإثبات حالياً، يرجى التحقق من الإنترنت والمحاولة مرة أخرى.", "❌ Failed to upload proof image. Check internet and try again.", isEn)
                                )
                                return@launch
                            }

                            val walletNum = currentWallet.walletNumber.ifBlank { currentWallet.bankAccountNumber }
                            val payment = PaymentEntity(
                                id = paymentId,
                                userId = booking.customerPhone,
                                providerId = booking.providerId,
                                bookingId = booking.id,
                                type = "service",
                                method = "mobileWallet",
                                status = "PROCESSING",
                                amount = requiredAmount,
                                advanceAmount = if (booking.advancePayment > 0.0) booking.advancePayment else 0.0,
                                remainingAmount = if (booking.totalAmount > requiredAmount) booking.totalAmount - requiredAmount else 0.0,
                                commission = 0.0,
                                providerShare = requiredAmount,
                                currency = "YER",
                                isLinkedToBooking = true,
                                transferId = transferIdInput.trim(),
                                transferPhoto = resolvedPhoto,
                                walletProvider = currentWallet.provider,
                                walletNumber = walletNum,
                                walletAccountName = accountNameInput.trim(),
                                verificationNote = trText("بانتظار مراجعة وتأكيد الإدارة", "Awaiting admin review & confirmation", isEn)
                            )
                            viewModel.paymentManagementViewModel.createPayment(payment)
                            viewModel.addNotification(
                                title = trText("💳 إثبات سداد جديد بانتظار المراجعة", "💳 New Payment Proof Pending Review", isEn),
                                message = trText(
                                    "أرسل ${accountNameInput.trim()} حوالة بقيمة ${requiredAmount.toInt()} ريال للحجز #${booking.bookingNumber.ifBlank { booking.id.take(8) }} (مرجع: ${transferIdInput.trim()}).",
                                    "${accountNameInput.trim()} sent a transfer of ${requiredAmount.toInt()} YER for booking #${booking.bookingNumber.ifBlank { booking.id.take(8) }} (Ref: ${transferIdInput.trim()}).",
                                    isEn
                                ),
                                targetType = "ADMIN_ONLY",
                                targetValue = "ADMIN",
                                targetAudience = "ADMIN_ONLY",
                                notificationType = "ADMIN"
                            )
                            viewModel.triggerNotification(
                                trText("✅ تم إرسال إثبات التحويل بنجاح! جاري مراجعته من الإدارة.", "✅ Payment proof submitted! Admin review is in progress.", isEn)
                            )
                            isSubmitting = false
                            showConfirmSubmitDialog = false
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                ) {
                    Text(
                        if (isSubmitting) tr("جاري الرفع والإرسال...", "Uploading & Submitting...") else tr("تأكيد وإرسال", "Confirm & Submit"),
                        color = themeColors.scheme.onTertiary,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmSubmitDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("تراجع", "Back"), color = themeColors.textPrimary, maxLines = 1, softWrap = false)
                }
            }
        )
    }
}
