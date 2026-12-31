package com.example.ui.screens.dashboard.components

import androidx.compose.foundation.background
import com.example.ui.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.utils.VisualThemePalette

@Composable
fun UnifiedBookingsSection(
    bookingId: String,
    clientName: String,
    clientPhone: String,
    serviceTitle: String,
    dateString: String,
    timeString: String,
    status: String,
    rejectionReason: String = "",
    themeColors: VisualThemePalette,
    onAcceptClick: (() -> Unit)? = null,
    onRejectClick: ((reason: String) -> Unit)? = null,
    onStartProgressClick: (() -> Unit)? = null,
    onCompleteClick: (() -> Unit)? = null,
    onChatClick: (() -> Unit)? = null,
    onUpdateOrderStatus: ((newStatus: String) -> Unit)? = null
) {
    val isEn = isEnglish()
    var showRejectDialog by remember { mutableStateOf(false) }
    var rejectReasonInput by remember { mutableStateOf("") }

    val statusColor = when (status.uppercase()) {
        "APPROVED", "ACCEPTED" -> StatusSuccess
        "REJECTED", "CANCELLED" -> StatusError
        "IN_PROGRESS", "IN_PREPARATION" -> StatusInfo
        "COMPLETED", "READY", "DELIVERED" -> StatusSuccess
        else -> StatusWarning
    }

    val statusLabel = when (status.uppercase()) {
        "APPROVED", "ACCEPTED" -> tr("مقبول ✅", "Accepted ✅")
        "REJECTED" -> tr("مرفوض ❌", "Rejected ❌")
        "CANCELLED" -> tr("ملغى 🚫", "Cancelled 🚫")
        "IN_PROGRESS" -> tr("قيد التنفيذ ⚙️", "In Progress ⚙️")
        "IN_PREPARATION" -> tr("قيد التجهيز 🛒", "Preparing 🛒")
        "READY" -> tr("جاهز للتسليم 🎁", "Ready 🎁")
        "DELIVERED" -> tr("تم التسليم 🚚", "Delivered 🚚")
        "COMPLETED" -> tr("مكتمل 🏁", "Completed 🏁")
        else -> tr("قيد الانتظار ⏳", "Pending ⏳")
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, themeColors.border.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "👤 ${clientName.ifBlank { tr("عميل", "Client") }}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.textPrimary
                )
                Surface(
                    color = statusColor.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (serviceTitle.isNotBlank()) {
                Text(text = tr("🛠️ الخدمة/الطلب: $serviceTitle", "🛠️ Service/Order: $serviceTitle"), fontSize = 12.sp, color = themeColors.textSecondary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (clientPhone.isNotBlank()) {
                    Text(text = "📞 $clientPhone", fontSize = 11.sp, color = themeColors.accent)
                }
                if (dateString.isNotBlank() || timeString.isNotBlank()) {
                    Text(text = "📅 $dateString $timeString", fontSize = 11.sp, color = themeColors.textSecondary)
                }
            }

            if (rejectionReason.isNotBlank()) {
                Text(text = tr("سبب الرفض: $rejectionReason", "Rejection reason: $rejectionReason"), fontSize = 11.sp, color = StatusError)
            }

            val isPending = status == com.example.utils.BookingStatus.PENDING.code
            val isAccepted = status == "APPROVED" || status == com.example.utils.BookingStatus.ACCEPTED.code
            val isInProgress = status == com.example.utils.BookingStatus.IN_PROGRESS.code

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPending) {
                    if (onAcceptClick != null) {
                        Button(
                            onClick = onAcceptClick,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(tr("قبول ✅", "Accept ✅"), fontSize = 12.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (onRejectClick != null) {
                        Button(
                            onClick = { showRejectDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(tr("رفض ❌", "Reject ❌"), fontSize = 12.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (isAccepted) {
                    if (onStartProgressClick != null) {
                        Button(
                            onClick = onStartProgressClick,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusInfo),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(tr("بدء التنفيذ ⚙️", "Start ⚙️"), fontSize = 12.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (isInProgress || isAccepted) {
                    if (onCompleteClick != null) {
                        Button(
                            onClick = onCompleteClick,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(tr("إكمال الخدمة 🏁", "Complete 🏁"), fontSize = 12.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Custom order status options for stores / restaurants / medical
                if (onUpdateOrderStatus != null) {
                    if (isPending) {
                        Button(
                            onClick = { onUpdateOrderStatus("IN_PREPARATION") },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusInfo),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(tr("قيد التجهيز 🛒", "Preparing 🛒"), fontSize = 11.sp, color = OnColorLight)
                        }
                    } else if (status == "IN_PREPARATION") {
                        Button(
                            onClick = { onUpdateOrderStatus("READY") },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusWarning),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(tr("جاهز للتسليم 🎁", "Ready 🎁"), fontSize = 11.sp, color = OnColorDark, fontWeight = FontWeight.Bold)
                        }
                    } else if (status == "READY") {
                        Button(
                            onClick = { onUpdateOrderStatus("DELIVERED") },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(tr("تم التسليم 🚚", "Delivered 🚚"), fontSize = 11.sp, color = OnColorLight)
                        }
                    }
                }

                if (onChatClick != null) {
                    IconButton(
                        onClick = onChatClick,
                        modifier = Modifier
                            .size(48.dp)
                            .background(themeColors.accent.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                    ) {
                        Text(text = "💬", fontSize = 16.sp)
                    }
                }
            }
        }
    }

    if (showRejectDialog && onRejectClick != null) {
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            title = { Text(tr("سبب رفض الحجز", "Rejection Reason"), fontSize = 14.sp, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = rejectReasonInput,
                    onValueChange = { rejectReasonInput = it },
                    label = { Text(tr("يرجى كتابة سبب الرفض لإبلاغ العميل...", "Write reason for rejection to inform the client...")) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRejectClick(rejectReasonInput.trim().ifBlank { trText("غير متاح في الوقت الحالي", "Currently unavailable", isEn) })
                        showRejectDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("إرسال الرفض ❌", "Send Rejection ❌"), color = OnColorLight)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRejectDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("إلغاء", "Cancel"), color = themeColors.textPrimary, maxLines = 1, softWrap = false)
                }
            }
        )
    }
}
