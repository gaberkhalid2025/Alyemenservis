package com.example.ui.screens.admin

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.*
import com.example.utils.VisualThemePalette

@Composable
internal fun AdminSecurityAndSupervisorDialogs(
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = state.context

    // 7. Wipe confirming AlertDialog with obscured password verification
    if (state.showWipeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { state.showWipeConfirmDialog = false },
            containerColor = themeColors.surface,
            title = { Text("🚨 تأكيد الهوية الأمنية للمصفي", color = Color.Red, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "هذه العملية فائقة الخطورة وذات تصفية كلية فورية للمركز الفني بالمنصة والدليل اليمني. الرجاء كتابة الرمز السري للأدمن لإكمال المسح المخصص:",
                        color = themeColors.textSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = state.wipeInputPassword,
                        onValueChange = { state.wipeInputPassword = it },
                        label = { Text("كلمة مرور الأدمن") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel.verifyAdminOrOwnerPassword(state.wipeInputPassword)) {
                            val selectedCols = mutableListOf<String>()
                            if (state.wipeProvidersChecked) selectedCols.add("providers")
                            if (state.wipeBookingsChecked) selectedCols.add("bookings")
                            if (state.wipeChatsChecked) selectedCols.add("chat_channels")
                            if (state.wipeNotifsChecked) selectedCols.add("notifications")
                            if (state.wipeReportsChecked) selectedCols.add("reports")
                            if (state.wipeCategoriesChecked) selectedCols.add("categories")
                            if (state.wipePendingChecked) selectedCols.add("pending_providers")
                            if (state.wipeBannersChecked) selectedCols.add("banners")
                            if (state.wipeSupervisorsChecked) selectedCols.add("supervisors")
                            if (state.wipeCitiesChecked) selectedCols.add("cities")
                            if (state.wipeThemesChecked) selectedCols.add("color_themes")

                            val success = viewModel.wipeSelectedDatabaseData(state.wipeInputPassword, selectedCols)
                            if (success) {
                                state.showWipeConfirmDialog = false
                                state.wipeInputPassword = ""
                                Toast.makeText(context, "💥 تم تصفية الفئات المحددة وإعادتها للصفر بنجاح!", Toast.LENGTH_LONG).show()
                            }
                        } else {
                            Toast.makeText(context, "❌ كلمة مرور الأدمن غير صحيحة! تم منع التطهير.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text("تأكيد مسح وتطهير النظام العظيم", color = Color.White)
                }
            },
            dismissButton = {
                Button(
                    onClick = {
                        state.showWipeConfirmDialog = false
                        state.wipeInputPassword = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Gray)
                ) {
                    Text("إلغاء عملية التطهير")
                }
            }
        )
    }

    // 9. Editing Supervisor Dialog Control
    state.editingSupervisorObj?.let { supervisor ->
        var editSupName by rememberSaveable(supervisor.id) { mutableStateOf(supervisor.name) }
        var editSupRole by rememberSaveable(supervisor.id) { mutableStateOf(supervisor.role) }
        var editSupPasscode by rememberSaveable(supervisor.id) { mutableStateOf("") }
        var editSupPermissions by remember(supervisor.id) { mutableStateOf(supervisor.permissions) }

        Dialog(onDismissRequest = { state.editingSupervisorObj = null }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                border = BorderStroke(1.dp, themeColors.accent),
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f).padding(8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("✏️ تعديل صلاحيات وبيانات المشرف", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)

                    OutlinedTextField(
                        value = editSupName,
                        onValueChange = { editSupName = it },
                        label = { Text("اسم المشرف الثلاثي") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = editSupPasscode,
                        onValueChange = { editSupPasscode = it },
                        label = { Text("رمز دخول جديد (اختياري)") },
                        placeholder = { Text("اتركه فارغاً للإبقاء على الرمز الحالي", fontSize = 11.sp, color = Color.Gray) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    Text("اختر الأدوار والصلاحيات الأمنية للمشرف (يمكنك اختيار صلاحية واحدة أو أكثر):", color = themeColors.textSecondary, fontSize = 11.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val roles = listOf("ADMIN", "AUDITOR", "SUPPORT", "OPERATIONS")
                        roles.forEach { rl ->
                            val isSel = editSupRole.split(",").contains(rl)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSel) themeColors.accent else themeColors.surface)
                                    .clickable {
                                        val currentSelected = editSupRole.split(",").filter { it.isNotEmpty() }.toMutableList()
                                        if (currentSelected.contains(rl)) {
                                            currentSelected.remove(rl)
                                        } else {
                                            currentSelected.add(rl)
                                        }
                                        if (currentSelected.isEmpty()) {
                                            currentSelected.add("SUPPORT")
                                        }
                                        editSupRole = currentSelected.joinToString(",")
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when (rl) {
                                        "ADMIN" -> "مدير 👑"
                                        "AUDITOR" -> "مدقق 🔍"
                                        "OPERATIONS" -> "ميداني 🚗"
                                        else -> "دعم 📞"
                                    },
                                    color = if (isSel) themeColors.scheme.onTertiary else themeColors.textPrimary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    AdminPermissionsSelectorView(
                        themeColors = themeColors,
                        selectedPermissions = editSupPermissions,
                        onPermissionsChanged = { editSupPermissions = it }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (editSupName.trim().isNotEmpty()) {
                                    viewModel.editSupervisor(
                                        id = supervisor.id,
                                        name = editSupName.trim(),
                                        role = editSupRole,
                                        passcode = editSupPasscode.trim(),
                                        permissions = editSupPermissions
                                    )
                                    state.editingSupervisorObj = null
                                } else {
                                    viewModel.triggerNotification("⚠️ يرجى كتابة اسم المشرف بالكامل")
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("💾 حفظ التعديل والصلاحيات", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { state.editingSupervisorObj = null },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Gray),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("إلغاء", color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    // 10. Password Recovery Notification Action Dialog
    state.selectedRecoveryNotif?.let { notif ->
        var phoneExtract by remember(notif.id) {
            mutableStateOf(
                try {
                    val phoneRegex = Regex("(?:هاتف:|الرقم:|الهاتف:)?\\s*([0-9]{9,10})")
                    phoneRegex.find(notif.message)?.groupValues?.getOrNull(1) ?: ""
                } catch (_: Exception) {
                    ""
                }
            )
        }
        val nameExtract = remember(notif.id) {
            try {
                when {
                    notif.message.contains("المتجر") ->
                        notif.message.split("المتجر").getOrNull(1)?.substringBefore("(")?.trim() ?: "المستخدم"
                    notif.message.contains("الحساب:") ->
                        notif.message.split("الحساب:").getOrNull(1)?.substringBefore("(")?.trim() ?: "المستخدم"
                    else -> "المستخدم"
                }
            } catch (_: Exception) {
                "المستخدم"
            }
        }

        var notifyActionChoice by remember(notif.id) { mutableStateOf("DIRECT_PASSWORD") }
        var issuedTempPass by remember(notif.id) { mutableStateOf("") }
        var isIssuing by remember(notif.id) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { state.selectedRecoveryNotif = null },
            containerColor = themeColors.surface,
            title = { Text("🔓 إدارة استعادة كلمة المرور للحساب", color = themeColors.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("تفاصيل الطلب: ${notif.message}", fontSize = 11.sp, color = Color.White)

                    OutlinedTextField(
                        value = phoneExtract,
                        onValueChange = { phoneExtract = it },
                        label = { Text("رقم الهاتف المستهدف") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    Text("اختر الإجراء الإداري للرد والإشعار (يُصدر الخادم كلمة مرور مؤقتة تلقائياً):", fontSize = 11.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)

                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { notifyActionChoice = "DIRECT_PASSWORD" }) {
                        RadioButton(selected = notifyActionChoice == "DIRECT_PASSWORD", onClick = { notifyActionChoice = "DIRECT_PASSWORD" })
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("إصدار كلمة مرور مؤقتة من الخادم وإشعار المستخدم", fontSize = 10.sp, color = Color.White)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { notifyActionChoice = "VERIFICATION_WHATSAPP" }) {
                        RadioButton(selected = notifyActionChoice == "VERIFICATION_WHATSAPP", onClick = { notifyActionChoice = "VERIFICATION_WHATSAPP" })
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("طلب التحقق عبر الواتس / التليجرام أو المحادثة الفورية", fontSize = 10.sp, color = Color.White)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { notifyActionChoice = "INSTANT_CHAT" }) {
                        RadioButton(selected = notifyActionChoice == "INSTANT_CHAT", onClick = { notifyActionChoice = "INSTANT_CHAT" })
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("فتح محادثة فورية مباشرة مع المستخدم لإثبات الهوية", fontSize = 10.sp, color = Color.White)
                    }

                    if (issuedTempPass.isNotBlank()) {
                        Surface(
                            color = Color(0xFF10B981).copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFF10B981)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("🔐 كلمة المرور المؤقتة الصادرة من الخادم:", fontSize = 10.5.sp, color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
                                Text(issuedTempPass, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (issuedTempPass.isBlank()) {
                    Button(
                        enabled = !isIssuing,
                        onClick = {
                            if (phoneExtract.isNotBlank()) {
                                isIssuing = true
                                viewModel.adminResetAccountPassword(
                                    phone = phoneExtract,
                                    newPassword = "",
                                    notifyAction = notifyActionChoice,
                                    customerName = nameExtract
                                ) { ok, tempOrErr ->
                                    isIssuing = false
                                    if (ok && tempOrErr.isNotBlank()) {
                                        issuedTempPass = tempOrErr
                                        if (notifyActionChoice == "INSTANT_CHAT") {
                                            viewModel.getOrCreateChatChannel(
                                                providerId = "admin",
                                                providerName = "الإدارة والدعم",
                                                customerId = phoneExtract,
                                                customerName = nameExtract
                                            )
                                        }
                                        Toast.makeText(context, "✅ تم إصدار كلمة المرور المؤقتة من الخادم!", Toast.LENGTH_LONG).show()
                                    } else {
                                        Toast.makeText(context, tempOrErr.ifBlank { "❌ تعذر إصدار كلمة المرور من الخادم" }, Toast.LENGTH_LONG).show()
                                    }
                                }
                            } else {
                                Toast.makeText(context, "الرجاء التأكد من رقم الهاتف", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                    ) {
                        Text(if (isIssuing) "جاري الإصدار..." else "تنفيذ الإجراء وإرسال 🚀", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                } else {
                    Button(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("TempPassword", issuedTempPass))
                            Toast.makeText(context, "📋 تم نسخ الكلمة المؤقتة", Toast.LENGTH_SHORT).show()
                            state.selectedRecoveryNotif = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                    ) {
                        Text("نسخ وإغلاق 📋", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            },
            dismissButton = {
                Button(
                    onClick = { state.selectedRecoveryNotif = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Gray)
                ) {
                    Text(if (issuedTempPass.isNotBlank()) "إغلاق" else "إلغاء", color = Color.White, fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
            }
        )
    }
}
