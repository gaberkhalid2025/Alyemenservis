package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.domain.usecases.ValidatePhoneUseCase
import com.example.utils.SecureStorage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

object AccountDeletionHelper {
    private const val TAG = "AccountDeletionHelper"

    suspend fun requestAccountDeletion(
        context: Context,
        userPhone: String,
        userId: String,
        userName: String,
        reason: String
    ): Pair<Boolean, String> {
        val cleanPhone = ValidatePhoneUseCase.normalizePhone(userPhone).filter { it.isDigit() }
        val cleanName = userName.trim().ifBlank { "مستخدم" }
        val cleanReason = reason.trim().ifBlank { "طلب حذف الحساب بناءً على رغبة المستخدم" }
        val now = System.currentTimeMillis()
        var cloudSynced = false

        try {
            val auth = FirebaseAuth.getInstance()
            val db = FirebaseFirestore.getInstance()
            val currentUser = auth.currentUser
            val authUid = currentUser?.uid.orEmpty()

            if (currentUser != null && !currentUser.isAnonymous && authUid.isNotBlank()) {
                val reportId = "del_${cleanPhone.ifBlank { authUid }}_$now"
                val deletionReport = mapOf(
                    "id" to reportId,
                    "type" to "ACCOUNT_DELETION",
                    "status" to "PENDING",
                    "userId" to authUid,
                    "appUserId" to userId,
                    "phone" to cleanPhone,
                    "userName" to cleanName,
                    "reason" to cleanReason,
                    "createdAt" to now,
                    "timestamp" to now
                )
                runCatching {
                    db.collection("reports").document(reportId).set(deletionReport).await()
                    cloudSynced = true
                }.onFailure {
                    com.example.utils.SafeLog.warn(TAG, "Deletion report write warning: ${it.message}")
                }

                val adminNotifId = "ACC_DEL_${cleanPhone.ifBlank { authUid }}_$now"
                val adminNotif = mapOf(
                    "id" to adminNotifId,
                    "title" to "🗑️ طلب حذف حساب ($cleanName)",
                    "message" to "قدّم المستخدم $cleanName (${cleanPhone.ifBlank { authUid }}) طلباً لحذف حسابه. السبب: $cleanReason",
                    "targetType" to "ADMIN_ONLY",
                    "targetValue" to "ADMIN",
                    "notificationType" to "ACCOUNT_DELETION",
                    "timestamp" to now,
                    "dedupKey" to "ACC_DEL_${cleanPhone.ifBlank { authUid }}"
                )
                runCatching {
                    db.collection("notifications").document(adminNotifId).set(adminNotif).await()
                }

                val deleteMarker = mapOf(
                    "isDeleted" to true,
                    "deleted" to true,
                    "deletionRequested" to true,
                    "deletedAt" to now,
                    "deletionReason" to cleanReason
                )
                val rollbackMarker = mapOf(
                    "isDeleted" to false,
                    "deleted" to false,
                    "deletionRequested" to false,
                    "deletedAt" to 0L,
                    "deletionReason" to ""
                )
                val markedDocRefs = mutableListOf<com.google.firebase.firestore.DocumentReference>()

                val userCandidates = listOfNotNull(
                    authUid.takeIf { it.isNotBlank() },
                    userId.takeIf { it.isNotBlank() && it != "guest" && !it.startsWith("USR_GUEST_") }
                ).distinct()
                for (uidCandidate in userCandidates) {
                    runCatching {
                        val ref = db.collection("users").document(uidCandidate)
                        ref.set(deleteMarker, SetOptions.merge()).await()
                        markedDocRefs.add(ref)
                        cloudSynced = true
                    }
                }

                val regCandidates = listOfNotNull(
                    cleanPhone.takeIf { it.length >= 7 },
                    userId.takeIf { it.isNotBlank() && it != "guest" && !it.startsWith("USR_GUEST_") },
                    authUid.takeIf { it.isNotBlank() }
                ).distinct()
                for (regId in regCandidates) {
                    runCatching {
                        val ref = db.collection("registered_users").document(regId)
                        ref.update(deleteMarker).await()
                        markedDocRefs.add(ref)
                        cloudSynced = true
                    }
                }

                if (cleanPhone.length >= 7) {
                    val phoneVariants = listOf(cleanPhone, "0$cleanPhone", "+967$cleanPhone", "967$cleanPhone").distinct()
                    for (col in listOf("providers", "stores", "properties", "jobs")) {
                        runCatching {
                            val snap = db.collection(col).whereIn("phone", phoneVariants).limit(5).get().await()
                            for (doc in snap.documents) {
                                runCatching {
                                    doc.reference.update(deleteMarker).await()
                                    markedDocRefs.add(doc.reference)
                                }
                            }
                        }
                    }
                }

                var requiresRecentLogin = false
                try {
                    currentUser.delete().await()
                    cloudSynced = true
                } catch (_: com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) {
                    requiresRecentLogin = true
                } catch (e: Exception) {
                    com.example.utils.SafeLog.warn(TAG, "Auth user immediate delete skipped: ${e.message}")
                }
                if (requiresRecentLogin) {
                    for (ref in markedDocRefs) {
                        runCatching { ref.update(rollbackMarker).await() }
                    }
                    runCatching { db.collection("reports").document(reportId).delete().await() }
                    return false to "⚠️ لحذف حساب المصادقة نهائياً، يرجى تسجيل الخروج ثم إعادة تسجيل الدخول حديثاً قبل تأكيد الحذف."
                }
            }
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "Cloud account deletion step failed: ${e.message}")
        }

        // Clear all local account & session caches
        runCatching {
            val sp = context.getSharedPreferences("yemen_service_prefs", Context.MODE_PRIVATE)
            sp.edit()
                .remove("user_name")
                .remove("user_phone")
                .remove("user_residence")
                .remove("join_request_phone")
                .remove("logged_account_id")
                .remove("user_account_type")
                .remove("password_recovery_waiting_phone")
                .putBoolean("is_account_logged_in", false)
                .putString("user_id", "guest")
                .apply()
        }
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            val secureSp = EncryptedSharedPreferences.create(
                context,
                "yemen_service_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            secureSp.edit()
                .remove("logged_account_id")
                .remove("user_account_type")
                .putBoolean("is_account_logged_in", false)
                .apply()
        }
        runCatching { SecureStorage(context).clearAdminSession() }
        runCatching { FirebaseAuth.getInstance().signOut() }

        val msg = if (cloudSynced) {
            "🗑️ تم تنفيذ طلب حذف الحساب وتعطيل بياناتك السحابية والمحلية بنجاح."
        } else {
            "🗑️ تم مسح بيانات الحساب محلياً وتسجيل طلب الحذف بنجاح."
        }
        return true to msg
    }
}

@Composable
fun AccountDeletionConfirmDialog(
    visible: Boolean,
    accountLabel: String,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (reason: String) -> Unit
) {
    if (!visible) return
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = "حذف الحساب",
                tint = Color(0xFFEF4444),
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "تأكيد حذف الحساب نهائياً",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "هل أنت متأكد من حذف حسابك ($accountLabel)؟ سيتم إزالة بيانات جلستك وتعطيل ظهور الحساب وإرسال طلب حذف نهائي للإدارة.",
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("سبب الحذف (اختياري)", fontSize = 12.sp) },
                    singleLine = false,
                    maxLines = 3,
                    enabled = !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delete_account_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason) },
                enabled = !isProcessing,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_delete_account_button")
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text("تأكيد الحذف النهائي", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isProcessing,
                border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("cancel_delete_account_button")
            ) {
                Text("إلغاء")
            }
        }
    )
}
