package com.example.ui.screens.admin

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.*
import com.example.ui.theme.OnColorDark
import com.example.ui.theme.OnColorLight
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusNeutralDark
import com.example.ui.theme.StatusOrange
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.utils.SecureHasher
import com.example.utils.VisualThemePalette
import com.example.utils.getAreaCoords
import com.example.utils.getDistance
import com.example.utils.getProviderCoords

@Composable
internal fun AdminOperationsAndBookingDialogs(
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = state.context

    // 3. Delete reservation confirmation Dialog
    state.showDeleteBookingConfirmId?.let { bId ->
        AlertDialog(
            onDismissRequest = { state.showDeleteBookingConfirmId = null },
            containerColor = themeColors.surface,
            title = { Text("⚠️ هل تقصد حذف الحجز نهائياً؟", color = themeColors.textPrimary) },
            text = { Text("حذف هذا الحجز سيزيله من جدول حجوزات الدعم والمتابعة مباشرة.", color = themeColors.textSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteBooking(bId)
                        state.showDeleteBookingConfirmId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("نعم، امسح تماماً", color = OnColorLight)
                }
            },
            dismissButton = {
                Button(onClick = { state.showDeleteBookingConfirmId = null }, colors = ButtonDefaults.buttonColors(containerColor = StatusNeutralDark), modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("تراجع", color = OnColorLight, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    // Booking Rejection Reason Dialog
    state.showRejectionReasonDialogId?.let { bId ->
        AlertDialog(
            onDismissRequest = { state.showRejectionReasonDialogId = null },
            containerColor = themeColors.surface,
            title = { Text("❌ رفض طلب الحجز", color = themeColors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("الرجاء توضيح سبب رفض طلب الحجز ليتم إرساله للعميل مباشرة في التنبيهات:", color = themeColors.textPrimary, fontSize = 11.sp)
                    OutlinedTextField(
                        value = state.bookingRejectionReasonInput,
                        onValueChange = { state.bookingRejectionReasonInput = it },
                        label = { Text("سبب الرفض (مثال: جدول الأعمال ممتلئ، الموقع خارج التغطية)", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (state.bookingRejectionReasonInput.trim().isEmpty()) {
                            Toast.makeText(context, "الرجاء كتابة سبب الرفض لتنبيه العميل به", Toast.LENGTH_SHORT).show()
                        } else {
                            viewModel.updateBookingStatus(bId, "REJECTED", state.bookingRejectionReasonInput)
                            state.showRejectionReasonDialogId = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("تأكيد الرفض وإرسال السبب", color = OnColorLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Button(
                    onClick = { state.showRejectionReasonDialogId = null },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusNeutralDark),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("إلغاء", color = OnColorLight, fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    // 4. Delete targeted notifications confirmation Dialog
    state.showDeleteNotifConfirmId?.let { nId ->
        AlertDialog(
            onDismissRequest = { state.showDeleteNotifConfirmId = null },
            containerColor = themeColors.surface,
            title = { Text("⚠️ تأكيد حذف الإشعار الموجه", color = themeColors.textPrimary) },
            text = { Text("هذا الإشعار سيوضع كمنشور تالف وسيتم محوه من قاعدة بيانات الهواتف المحلية والمخزن.", color = themeColors.textSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteNotification(nId)
                        state.showDeleteNotifConfirmId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("نعم، احذف الذكرى", color = OnColorLight)
                }
            },
            dismissButton = {
                Button(onClick = { state.showDeleteNotifConfirmId = null }, colors = ButtonDefaults.buttonColors(containerColor = StatusNeutralDark), modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("تراجع", color = OnColorLight, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    // 5. Active Chat Channel logs visualizer dialog and direct replies
    state.showActiveChatChannelObj?.let { ch ->
        Dialog(onDismissRequest = { state.showActiveChatChannelObj = null }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                border = BorderStroke(1.dp, themeColors.accent)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val partnerName = if (ch.isProvider) "مقدم الخدمة: ${ch.userName}" else "مستخدم الدليل: ${ch.userName}"
                    Text("💬 مراقبة الشات: $partnerName", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .background(themeColors.background.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ch.messages, key = { it.id }) { msg ->
                                val alignment = if (msg.senderId == "admin") Alignment.End else Alignment.Start
                                val bubbleBg = if (msg.senderId == "admin") themeColors.primary else StatusNeutralDark.copy(alpha = 0.85f)
                                Column(horizontalAlignment = alignment, modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(bubbleBg)
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(msg.message, fontSize = 11.sp, color = OnColorLight)
                                    }
                                    Text(msg.senderName, fontSize = 9.sp, color = themeColors.textSecondary)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.adminChatReplyInput,
                        onValueChange = { state.adminChatReplyInput = it },
                        label = { Text("اكتب رد المشرف الصريح والكامل هنا...") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (state.adminChatReplyInput.trim().isNotEmpty()) {
                                    viewModel.replyToChatChannel(ch.id, "admin", state.adminChatReplyInput.trim(), "مشرف الدعم")
                                    val updatedCh = viewModel.chatChannels.value.find { it.id == ch.id }
                                    if (updatedCh != null) {
                                        state.showActiveChatChannelObj = updatedCh
                                    }
                                    state.adminChatReplyInput = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("إرسال الرد الموثق", color = OnColorLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                viewModel.toggleBlockChatChannel(ch.id)
                                val updatedCh = viewModel.chatChannels.value.find { it.id == ch.id }
                                if (updatedCh != null) {
                                    state.showActiveChatChannelObj = updatedCh
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusOrange),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(if (ch.isBlocked) "إلغاء الحظر" else "حظر الطرفين", color = OnColorLight, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    // 6. Delete communication log dialog
    state.showDeleteChatConfirmId?.let { chId ->
        AlertDialog(
            onDismissRequest = { state.showDeleteChatConfirmId = null },
            containerColor = themeColors.surface,
            title = { Text("⚠️ هل أنت متأكد من مسح ملفات السجل صراحة؟", color = themeColors.textPrimary) },
            text = { Text("سيتم اقتطاع وحذف قنوات الشات من قاعدة الداتا فوراً دون أي إمكانية استرجاع.", color = themeColors.textSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteChatChannel(chId)
                        state.showDeleteChatConfirmId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("حذف ذيل المحادثة كاملة", color = OnColorLight)
                }
            },
            dismissButton = {
                Button(onClick = { state.showDeleteChatConfirmId = null }, colors = ButtonDefaults.buttonColors(containerColor = StatusNeutralDark), modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("إلغاء", color = OnColorLight, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    // 8. Editing Booking Dialog Control
    state.editingBookingObj?.let { booking ->
        var editCustName by rememberSaveable(booking.id) { mutableStateOf(booking.customerName) }
        var editCustPhone by rememberSaveable(booking.id) { mutableStateOf(booking.customerPhone) }
        var editCustArea by rememberSaveable(booking.id) { mutableStateOf(booking.customerArea) }
        var editCustService by rememberSaveable(booking.id) { mutableStateOf(booking.serviceType) }
        var editCustDate by rememberSaveable(booking.id) { mutableStateOf(booking.date.ifBlank { booking.dateString }) }
        var editCustTime by rememberSaveable(booking.id) { mutableStateOf(booking.time.ifBlank { booking.timeString }) }
        var editCustStatus by rememberSaveable(booking.id) {
            mutableStateOf(if (booking.status == "APPROVED") "ACCEPTED" else booking.status)
        }
        var editCustPassword by rememberSaveable(booking.id) {
            mutableStateOf(if (booking.pinCode.isNotBlank()) "••••" else "")
        }

        Dialog(onDismissRequest = { state.editingBookingObj = null }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                border = BorderStroke(1.dp, themeColors.accent),
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("✏️ تعديل بيانات استمارة الحجز", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)

                    OutlinedTextField(
                        value = editCustName,
                        onValueChange = { editCustName = it },
                        label = { Text("الاسم") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = editCustPhone,
                        onValueChange = { editCustPhone = it },
                        label = { Text("الهاتف") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = editCustArea,
                        onValueChange = { editCustArea = it },
                        label = { Text("مكان الإقامة والحي") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = editCustService,
                        onValueChange = { editCustService = it },
                        label = { Text("نوع الخدمة المطلوبة") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = editCustDate,
                        onValueChange = { editCustDate = it },
                        label = { Text("التاريخ") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = editCustTime,
                        onValueChange = { editCustTime = it },
                        label = { Text("الوقت أو الساعة") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = editCustPassword,
                        onValueChange = { editCustPassword = it },
                        label = { Text("🔑 رمز المرور السري (تغيير/إعادة تعيين)") },
                        placeholder = { Text("اتركه فارغاً للإبقاء على الرمز الحالي", color = themeColors.textSecondary, fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    Text("حدد حالة الحجز:", color = themeColors.textSecondary, fontSize = 11.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val statuses = listOf("PENDING", "ACCEPTED", "IN_PROGRESS", "COMPLETED", "REJECTED")
                        statuses.forEach { st ->
                            val isSel = editCustStatus == st || (st == "ACCEPTED" && editCustStatus == "APPROVED")
                            val color = when (st) {
                                "PENDING" -> StatusWarning
                                "ACCEPTED" -> StatusSuccess
                                "IN_PROGRESS" -> StatusInfo
                                "COMPLETED" -> StatusSuccess
                                else -> StatusError
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSel) color else themeColors.background.copy(alpha = 0.5f))
                                    .border(1.dp, if (isSel) OnColorLight else color.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .clickable { editCustStatus = st }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when (st) {
                                        "PENDING" -> "تعليق"
                                        "ACCEPTED" -> "قبول"
                                        "IN_PROGRESS" -> "عمل"
                                        "COMPLETED" -> "تم"
                                        else -> "رفض"
                                    },
                                    color = if (isSel) OnColorLight else color,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (editCustName.trim().isNotEmpty() && editCustPhone.trim().isNotEmpty()) {
                                    val updatedB = booking.copy(
                                        customerName = editCustName.trim(),
                                        customerPhone = editCustPhone.trim(),
                                        customerArea = editCustArea.trim(),
                                        serviceType = editCustService.trim(),
                                        date = editCustDate.trim(),
                                        time = editCustTime.trim(),
                                        dateString = editCustDate.trim(),
                                        timeString = editCustTime.trim(),
                                        status = editCustStatus,
                                        pinCode = if (editCustPassword.trim() == "••••" || editCustPassword.trim().contains(":")) booking.pinCode else if (editCustPassword.trim().isNotBlank()) SecureHasher.hashPin(editCustPassword.trim()) else booking.pinCode
                                    )
                                    viewModel.updateBooking(updatedB)
                                    state.editingBookingObj = null
                                } else {
                                    viewModel.triggerNotification("⚠️ يجب ملء الاسم والهاتف بالحد الأدنى!")
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("💾 حفظ ونشر", color = OnColorDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { state.editingBookingObj = null },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusNeutralDark),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("إلغاء الأمر", color = OnColorLight, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    // 8.5 Redirect Booking Dialog Control
    state.redirectingBookingObj?.let { booking ->
        AdminBookingRedirectDialog(
            booking = booking,
            state = state,
            viewModel = viewModel,
            themeColors = themeColors
        )
    }
}
