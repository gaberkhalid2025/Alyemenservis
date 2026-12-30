package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.admin.components.AdminEntityCard
import com.example.ui.viewmodels.AdminViewModel
import com.example.utils.VisualThemePalette
import kotlinx.coroutines.launch

@Composable
internal fun GeneratedPasswordSuccessDialog(
    targetName: String,
    plainPass: String,
    themeColors: VisualThemePalette,
    snackbarHostState: SnackbarHostState,
    scope: kotlinx.coroutines.CoroutineScope,
    onDismiss: () -> Unit
) {
    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = themeColors.surface,
        title = {
            Text(
                "🔑 كلمة المرور الجديدة للحساب",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "المستخدم: $targetName",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "تم حفظ كلمة المرور كبصمة مشفرة (Hash) في قاعدة البيانات بأمان. تظهر كلمة المرور الأصلية هذه المرة فقط ولن يمكن استرجاعها لاحقاً:",
                    color = themeColors.textSecondary,
                    fontSize = 12.sp
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = plainPass,
                            color = themeColors.accent,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = {
                                clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(plainPass))
                                scope.launch { snackbarHostState.showSnackbar("📋 تم نسخ كلمة المرور إلى الحافظة") }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("نسخ للحافظة 📋", fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
            ) {
                Text("تم وحفظ", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
fun UserItem(
    userMap: Map<String, Any>,
    index: Int,
    adminViewModel: AdminViewModel,
    scope: kotlinx.coroutines.CoroutineScope,
    snackbarHostState: SnackbarHostState,
    themeColors: VisualThemePalette,
    onResetPassword: (Map<String, Any>) -> Unit,
    onResetInput: () -> Unit
) {
    val userId = userMap["id"] as? String ?: ""
    val name = userMap["name"] as? String ?: "مستخدم"
    val phone = userMap["phone"] as? String ?: ""
    val city = userMap["city"] as? String ?: "صنعاء"
    val role = userMap["role"] as? String ?: "CLIENT"
    val isBlocked = userMap["isBlocked"] as? Boolean ?: false

    AdminEntityCard(
        title = name,
        subtitle = "📱 $phone • 📍 $city • 👤 $role",
        statusText = if (isBlocked) "محظور" else "نشط",
        statusColor = if (isBlocked) Color(0xFFEF5350) else Color(0xFF10B981),
        isBlocked = isBlocked,
        themeColors = themeColors,
        actions = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isBlocked) {
                                adminViewModel.unblockUser(userId) { success ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (success) "تم إلغاء حظر المستخدم" else "تعذر إلغاء حظر المستخدم"
                                        )
                                    }
                                }
                            } else {
                                adminViewModel.blockUser(userId) { success ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (success) "تم حظر المستخدم" else "تعذر حظر المستخدم"
                                        )
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isBlocked) Color(0xFF10B981) else Color(0xFFEF5350)),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(if (isBlocked) "إلغاء الحظر" else "حظر 🚫", fontSize = 10.5.sp, color = if (isBlocked) Color(0xFF10B981) else Color(0xFFEF5350))
                    }

                    OutlinedButton(
                        onClick = {
                            onResetPassword(userMap)
                            onResetInput()
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF3B82F6)),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("تغيير السر 🔑", fontSize = 10.5.sp, color = Color(0xFF3B82F6), fontWeight = FontWeight.Bold)
                    }

                    IconButton(
                        onClick = {
                            adminViewModel.deleteUser(userId) { success ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (success) "🗑️ تم حذف حساب المستخدم" else "تعذر حذف حساب المستخدم"
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color(0xFFEF5350).copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف المستخدم", tint = Color(0xFFEF5350), modifier = Modifier.size(20.dp))
                    }
                }

                val context = androidx.compose.ui.platform.LocalContext.current
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cleanPhone = phone.replace("+", "").replace(" ", "").trim()
                            val msg = android.net.Uri.encode("مرحباً $name، تواصل من إدارة تطبيق دليل خدمات اليمن:")
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/$cleanPhone?text=$msg"))
                            try { context.startActivity(intent) } catch (e: Exception) { com.example.utils.SafeLog.warn("AdminUserManager", "WhatsApp launch failed: ${e.message}") }
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF25D366)),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("واتساب 💬", color = Color(0xFF25D366), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            val cleanPhone = phone.replace("+", "").replace(" ", "").trim()
                            val msg = android.net.Uri.encode("مرحباً $name، تواصل من إدارة تطبيق دليل خدمات اليمن:")
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://t.me/share/url?url=$cleanPhone&text=$msg"))
                            try { context.startActivity(intent) } catch (e: Exception) { com.example.utils.SafeLog.warn("AdminUserManager", "Telegram launch failed: ${e.message}") }
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF0088CC)),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("تيليجرام ✈️", color = Color(0xFF0088CC), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    )
}

@Composable
fun PasswordResetDialog(
    userMap: Map<String, Any>,
    newPasswordInput: String,
    onPasswordChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
    snackbarHostState: SnackbarHostState,
    scope: kotlinx.coroutines.CoroutineScope
) {
    val name = userMap["name"] as? String ?: "المستخدم"
    val phone = userMap["phone"] as? String ?: ""
    val userId = userMap["id"] as? String ?: phone

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface,
        title = { Text("🔑 تعيين كلمة مرور جديدة", color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("إعادة تعيين كلمة المرور للحساب: $name ($phone)", color = Color.Gray, fontSize = 12.sp)
                OutlinedTextField(
                    value = newPasswordInput,
                    onValueChange = onPasswordChange,
                    placeholder = { Text("اكتب كلمة المرور الجديدة...", color = Color.DarkGray) },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, unfocusedTextColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPasswordInput.trim().length >= 4) {
                        onSave(userId, phone, name, newPasswordInput.trim())
                    } else {
                        scope.launch { snackbarHostState.showSnackbar("⚠️ كلمة المرور يجب أن لا تقل عن 4 رموز") }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
            ) {
                Text("حفظ وإرسال 🔑", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = Color.Gray) }
        }
    )
}
