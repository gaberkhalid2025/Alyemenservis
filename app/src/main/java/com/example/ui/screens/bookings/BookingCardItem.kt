package com.example.ui.screens.bookings

import androidx.compose.animation.AnimatedVisibility
import com.example.ui.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.AdminSettingsEntity
import com.example.data.BookingEntity
import com.example.utils.BookingStateMachine
import com.example.utils.BookingUtils
import com.example.utils.VisualThemePalette
import com.example.utils.resolveThemePalette

/**
 * 📦 BookingCardItem
 * Card displaying individual booking details with 8-hour countdown rule indicator,
 * masked password toggle, and quick action buttons.
 */
@Composable
fun BookingCardItem(
    booking: BookingEntity,
    themeColors: VisualThemePalette = resolveThemePalette(AdminSettingsEntity()),
    currentUserId: String = "",
    isAdmin: Boolean = false,
    isProvider: Boolean = false,
    onStatusChange: (BookingEntity, String) -> Unit = { _, _ -> },
    onEditClick: (BookingEntity) -> Unit,
    onCancelClick: (BookingEntity) -> Unit,
    onDeleteClick: (BookingEntity) -> Unit,
    onOpenChatClick: (BookingEntity) -> Unit,
    isPaymentFeatureEnabled: Boolean = false,
    onTrackStatusClick: ((BookingEntity) -> Unit)? = null,
    onSubmitPaymentClick: ((BookingEntity) -> Unit)? = null
) {
    var isPasswordVisible by remember { mutableStateOf(false) }
    var showPinVerifyDialog by remember { mutableStateOf(false) }
    var enteredPinText by remember { mutableStateOf("") }
    var verifiedPlainPin by remember { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current

    val isUserTheClient = remember(booking, currentUserId, isAdmin) {
        val normalizedCurrentUser = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(currentUserId)
        val normalizedClientPhone = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(booking.clientPhone)
        val normalizedCustomerPhone = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(booking.customerPhone)
        !isAdmin && currentUserId.isNotBlank() && (
            booking.customerId == currentUserId ||
            booking.clientId == currentUserId ||
            (normalizedCurrentUser.isNotBlank() && (normalizedClientPhone == normalizedCurrentUser || normalizedCustomerPhone == normalizedCurrentUser))
        )
    }
    val canViewSensitivePin = isUserTheClient || isAdmin

    val canModifyOrCancel = BookingUtils.canModifyOrCancelBooking(
        scheduledAtTimestamp = booking.scheduledAt,
        dateString = booking.date.ifBlank { booking.dateString },
        timeString = booking.time.ifBlank { booking.timeString }
    )

    val remainingTimeText = remember(booking.scheduledAt, booking.date, booking.time) {
        BookingUtils.formatRemainingCancellationTime(
            scheduledAtTimestamp = booking.scheduledAt,
            dateString = booking.date.ifBlank { booking.dateString },
            timeString = booking.time.ifBlank { booking.timeString }
        )
    }

    val isTerminalState = booking.status.uppercase() in listOf("COMPLETED", "PAID", "CLOSED", "CANCELLED", "REJECTED")

    val statusColor = remember(booking.status) {
        try {
            Color(android.graphics.Color.parseColor(BookingStateMachine.getStatusColor(booking.status)))
        } catch (e: Exception) {
            Color(0xFFF59E0B)
        }
    }

    val statusText = remember(booking.status) {
        BookingStateMachine.getStatusLabel(booking.status)
    }

    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("booking_card_${booking.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Booking Number & Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.15f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = booking.bookingNumber.ifBlank { booking.bookingCode.ifBlank { "حجز #${booking.id.take(6)}" } },
                    color = scheme.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            HorizontalDivider(color = scheme.outlineVariant, thickness = 0.8.dp)

            // Provider or Client Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (booking.providerPhoto.isNotBlank()) {
                    com.example.ui.components.SmartAsyncImage(
                        model = booking.providerPhoto,
                        contentDescription = "صورة",
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                        fallbackEmoji = "👤"
                    )
                } else {
                    Icon(Icons.Default.Person, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                val targetName = if (booking.providerName.isNotBlank()) "الفني: ${booking.providerName}" else "العميل: ${booking.customerName.ifBlank { booking.clientName }}"
                Text(
                    text = targetName,
                    color = scheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Service details
            val serviceInfo = booking.serviceType.ifBlank { booking.serviceDetails.ifBlank { booking.category } }
            if (serviceInfo.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Build, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Text(
                        text = serviceInfo,
                        color = scheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }

            // Date and Time
            val dateStr = booking.date.ifBlank { booking.dateString }
            val timeStr = booking.time.ifBlank { booking.timeString }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.DateRange, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = "$dateStr | $timeStr",
                    color = scheme.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Price display if amount > 0
            if (booking.totalAmount > 0) {
                val formattedAmount = java.text.NumberFormat.getNumberInstance(java.util.Locale.US).format(booking.totalAmount)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "سعر الخدمة: $formattedAmount ريال يمني",
                        color = scheme.tertiary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 8-Hour Rule Warning / Countdown Banner
            if (!isTerminalState) {
                val bannerTint = if (canModifyOrCancel) scheme.tertiary else scheme.error
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = bannerTint.copy(alpha = 0.14f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        bannerTint.copy(alpha = 0.42f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            if (canModifyOrCancel) Icons.Default.Info else Icons.Default.Lock,
                            contentDescription = null,
                            tint = bannerTint,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = remainingTimeText,
                            fontSize = 11.sp,
                            color = bannerTint,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Password / PIN Display (Masked toggle - strictly visible only to booking owner or admin)
            val pass = booking.effectivePin
            if (pass.isNotBlank() && !isTerminalState && canViewSensitivePin) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = scheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                            Text(
                                text = "رمز أمان الحجز (PIN):",
                                fontSize = 11.sp,
                                color = scheme.onSurfaceVariant
                            )
                            Text(
                                text = if (isPasswordVisible && verifiedPlainPin.isNotBlank()) {
                                    verifiedPlainPin
                                } else {
                                    "••••"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.primary
                            )
                        }

                        IconButton(
                            onClick = {
                                if (isPasswordVisible) {
                                    isPasswordVisible = false
                                    verifiedPlainPin = ""
                                } else {
                                    showPinVerifyDialog = true
                                    enteredPinText = ""
                                }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isPasswordVisible) Icons.Default.Close else Icons.Default.Check,
                                contentDescription = "تبديل الرؤية",
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Secure PIN Verification Dialog
            if (showPinVerifyDialog) {
                BookingPinVerifyDialog(
                    booking = booking,
                    context = context,
                    enteredPinText = enteredPinText,
                    onEnteredPinChange = { enteredPinText = it },
                    onVerified = { plainPin ->
                        verifiedPlainPin = plainPin
                        isPasswordVisible = true
                        showPinVerifyDialog = false
                    },
                    onDismiss = { showPinVerifyDialog = false }
                )
            }

            BookingCardActionButtons(
                booking = booking,
                isAdmin = isAdmin,
                isUserTheClient = isUserTheClient,
                isTerminalState = isTerminalState,
                canModifyOrCancel = canModifyOrCancel,
                isPaymentFeatureEnabled = isPaymentFeatureEnabled,
                onStatusChange = onStatusChange,
                onEditClick = onEditClick,
                onCancelClick = onCancelClick,
                onDeleteClick = onDeleteClick,
                onOpenChatClick = onOpenChatClick,
                onTrackStatusClick = onTrackStatusClick,
                onSubmitPaymentClick = onSubmitPaymentClick
            )
        }
    }
}
