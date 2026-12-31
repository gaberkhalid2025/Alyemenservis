package com.example.ui.dialogs

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Context
import com.example.ui.*
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.ReportEntity
import com.example.ui.MainViewModel
import com.example.ui.theme.*
import com.example.utils.VisualThemePalette
import java.util.UUID

/**
 * 🚨 نظام تقديم البلاغات والشكاوى
 * يتيح للعملاء والمستخدمين رفع شكوى مدعومة بالأدلة ومتابعة حالتها
 */
@Composable
fun SubmitReportDialog(
    targetId: String,
    targetName: String,
    targetType: String,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    val currentUserName by viewModel.currentUserName.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()

    var reporterName by remember(currentUserName) { mutableStateOf(currentUserName) }
    var reporterPhone by remember(currentUserPhone) { mutableStateOf(currentUserPhone) }
    var selectedReason by remember { mutableStateOf("سلوك غير لائق أو إخلال بالمواعيد") }
    var explanation by remember { mutableStateOf("") }
    var isSubmitted by remember { mutableStateOf(false) }

    val reportReasons = remember(isEn) {
        listOf(
            "سلوك غير لائق أو إخلال بالمواعيد" to trText("سلوك غير لائق أو إخلال بالمواعيد", "Inappropriate behavior or missed schedule", isEn),
            "عدم مطابقة الخدمة أو البضاعة للمواصفات" to trText("عدم مطابقة الخدمة أو البضاعة للمواصفات", "Service or goods do not match description", isEn),
            "أسعار مبالغ فيها أو احتيال" to trText("أسعار مبالغ فيها أو احتيال", "Overpricing or fraud", isEn),
            "معلومات وهمية أو حساب منتحل" to trText("معلومات وهمية أو حساب منتحل", "Fake details or impersonated account", isEn),
            "أخرى" to trText("أخرى", "Other", isEn)
        )
    }

    BackHandler { onDismiss() }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            border = BorderStroke(1.dp, StatusError.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = StatusError, modifier = Modifier.size(20.dp))
                        Text(
                            text = tr("تقديم بلاغ / شكوى رسمية", "Submit Formal Report / Complaint"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = StatusError
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = tr("إغلاق", "Close"), tint = themeColors.textSecondary)
                    }
                }

                if (!isSubmitted) {
                    Text(
                        text = tr("البلاغ موجه ضد: $targetName ($targetType)", "Report against: $targetName ($targetType)"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = themeColors.accent
                    )

                    OutlinedTextField(
                        value = reporterName,
                        onValueChange = { reporterName = it },
                        label = { Text(tr("اسم مقدم الشكوى", "Reporter Name"), fontSize = 10.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = reporterPhone,
                        onValueChange = { reporterPhone = it },
                        label = { Text(tr("رقم هاتفك للتواصل ومتابعة الشكوى", "Your Phone Number for Follow-up"), fontSize = 10.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Text(tr("سبب البلاغ:", "Report Reason:"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)

                    // Reasons Dropdown / Selection
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        reportReasons.forEach { (canonicalReason, reasonLabel) ->
                            val isSel = selectedReason == canonicalReason
                            Surface(
                                color = if (isSel) StatusError.copy(alpha = 0.16f) else themeColors.background.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, if (isSel) StatusError else themeColors.border.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { selectedReason = canonicalReason }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSel,
                                        onClick = { selectedReason = canonicalReason },
                                        colors = RadioButtonDefaults.colors(selectedColor = StatusError)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(reasonLabel, fontSize = 11.sp, color = themeColors.textPrimary)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = explanation,
                        onValueChange = { explanation = it },
                        label = { Text(tr("تفاصيل الشرح وما حدث بدقة", "Detailed explanation of what happened"), fontSize = 10.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )

                    Button(
                        onClick = {
                            val cleanExplanation = explanation.trim()
                            if (cleanExplanation.isNotBlank()) {
                                val reportObj = ReportEntity(
                                    id = "rep_${UUID.randomUUID().toString().take(8)}",
                                    targetId = targetId,
                                    targetName = targetName,
                                    targetType = targetType,
                                    providerId = targetId,
                                    providerName = targetName,
                                    reporterName = reporterName.trim().ifEmpty { trText("عميل", "Client", isEn) },
                                    reporterPhone = reporterPhone.trim(),
                                    reason = selectedReason,
                                    explanation = cleanExplanation,
                                    content = "[$selectedReason] $cleanExplanation",
                                    status = "PENDING",
                                    timestamp = System.currentTimeMillis()
                                )
                                viewModel.submitReport(reportObj) {
                                    isSubmitted = true
                                }
                            } else {
                                Toast.makeText(
                                    context,
                                    trText("⚠️ يرجى كتابة تفاصيل الشكوى", "⚠️ Please enter complaint details", isEn),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(tr("رفع الشكوى للإدارة الآن 🚨", "Submit Report to Admin 🚨"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(44.dp))
                        Text(
                            tr("تم تسجيل البلاغ وسريان التحقيق الرسمي!", "Report registered and formal review started!"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = themeColors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            tr(
                                "تم تحويل البلاغ إلى قسم الرقابة والجودة لاتخاذ الإجراء القانوني اللازم وحماية حقوقك.",
                                "Your report has been forwarded to Quality & Compliance for review and action."
                            ),
                            fontSize = 11.sp,
                            color = themeColors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onDismiss,
                            border = BorderStroke(1.dp, themeColors.border),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(tr("إغلاق", "Close"), color = themeColors.textPrimary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
