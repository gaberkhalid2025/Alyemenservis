package com.example.ui.dialogs

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.JobApplicationEntity
import com.example.ui.MainViewModel
import com.example.ui.helpers.AppPreferenceHelper
import com.example.utils.VisualThemePalette
import java.util.UUID

/**
 * 💼 JobApplicationDialog
 * Unified, reusable Composable dialog for submitting Job Applications.
 * Checks Firestore admin settings (`enableJobsRegistration`) before displaying or allowing submissions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobApplicationDialog(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    jobTitle: String = "طلب انضمام لوظيفة",
    jobId: String = "",
    companyName: String = "",
    onDismiss: () -> Unit
) {
    val adminSettings by viewModel.settings.collectAsStateWithLifecycle()
    val isJobsEnabled = adminSettings.enableJobsRegistration
    val activeCity by viewModel.homeViewModel.selectedCityName.collectAsStateWithLifecycle()

    var applicantName by remember { mutableStateOf("") }
    var applicantPhone by remember { mutableStateOf("") }
    var applicantQualification by remember { mutableStateOf("") }
    var applicantExperience by remember { mutableStateOf("") }
    var selectedCity by remember(activeCity) { mutableStateOf(activeCity.trim()) }
    var notes by remember { mutableStateOf("") }

    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val scheme = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            color = scheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Work,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "استمارة الانضمام للوظائف",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = scheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))

                if (!isJobsEnabled) {
                    // Disabled by Admin via Firestore
                    Card(
                        colors = CardDefaults.cardColors(containerColor = scheme.surfaceVariant),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "⚠️ التقديم مغلق حالياً",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.tertiary
                            )
                            Text(
                                "تم إيقاف استقبال استمارات الوظائف مؤقتاً من قبل إدارة التطبيق. يمكنك المحاولة لاحقاً.",
                                fontSize = 12.sp,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.surfaceVariant, contentColor = scheme.onSurface),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("إغلاق")
                    }
                } else if (successMessage != null) {
                    // Success View
                    Card(
                        colors = CardDefaults.cardColors(containerColor = scheme.primaryContainer),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "✅ تم تقديم الطلب بنجاح!",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onPrimaryContainer
                            )
                            Text(
                                successMessage ?: "",
                                fontSize = 12.sp,
                                color = scheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("تم", fontWeight = FontWeight.Bold)
                    }
                } else {
                    // Form Content
                    Text(
                        text = "يرجى تعبئة بياناتك بدقة للتقديم على الفرصة الوظيفية ($jobTitle)",
                        fontSize = 11.5.sp,
                        color = scheme.onSurfaceVariant
                    )

                    errorMessage?.let { err ->
                        Text(
                            text = "⚠️ $err",
                            fontSize = 11.sp,
                            color = scheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = scheme.primary,
                        unfocusedBorderColor = scheme.outlineVariant,
                        focusedLabelColor = scheme.primary,
                        focusedTextColor = scheme.onSurface,
                        unfocusedTextColor = scheme.onSurface
                    )

                    OutlinedTextField(
                        value = applicantName,
                        onValueChange = { applicantName = it },
                        label = { Text("الاسم الكامل", fontSize = 12.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = applicantPhone,
                        onValueChange = { applicantPhone = it },
                        label = { Text("رقم الهاتف / الواتساب", fontSize = 12.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = applicantQualification,
                        onValueChange = { applicantQualification = it },
                        label = { Text("المؤهل العلمي / التخصص", fontSize = 12.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = applicantExperience,
                        onValueChange = { applicantExperience = it },
                        label = { Text("سنوات الخبرة / المهارات الرئيسية", fontSize = 12.sp) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظات إضافية / رابط السيرة الذاتية", fontSize = 12.sp) },
                        maxLines = 3,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = {
                            val cleanPhone = applicantPhone.filter { it.isDigit() }
                            if (applicantName.isBlank() || cleanPhone.length < 9) {
                                errorMessage = "يرجى إدخال الاسم الكامل ورقم هاتف صحيح (9 أرقام على الأقل)"
                                return@Button
                            }
                            val fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                            if (fbUser == null || fbUser.isAnonymous) {
                                errorMessage = "يرجى تسجيل الدخول بحسابك أولاً لإرسال طلب التوظيف"
                                return@Button
                            }
                            isSubmitting = true
                            errorMessage = null
                            try {
                                val normalizedPhone = AppPreferenceHelper.normalizePhoneNumber(applicantPhone.trim())
                                val qualsSummary = buildString {
                                    append(applicantQualification.trim().ifBlank { "غير محدد" })
                                    if (applicantExperience.isNotBlank()) append(" • الخبرة: ${applicantExperience.trim()}")
                                    if (selectedCity.isNotBlank()) append(" • المدينة: $selectedCity")
                                    if (notes.isNotBlank()) append(" • ملاحظات: ${notes.trim()}")
                                }
                                val application = JobApplicationEntity(
                                    id = "japp_${UUID.randomUUID().toString().take(8)}",
                                    jobId = jobId,
                                    jobTitle = jobTitle,
                                    companyName = companyName,
                                    applicantName = applicantName.trim(),
                                    applicantPhone = normalizedPhone.ifBlank { applicantPhone.trim() },
                                    applicantQuals = qualsSummary,
                                    status = "PENDING",
                                    createdAt = System.currentTimeMillis(),
                                    applicantId = fbUser.uid
                                )
                                viewModel.jobManagementViewModel.submitJobApplication(application) { ok, errMsg ->
                                    isSubmitting = false
                                    if (ok) {
                                        successMessage = "شكراً لك، تم إرسال طلب التوظيف إلى مسؤول التوظيف بنجاح!"
                                    } else {
                                        errorMessage = errMsg ?: "تعذر إرسال طلب التوظيف، يرجى المحاولة لاحقاً"
                                    }
                                }
                            } catch (e: Exception) {
                                isSubmitting = false
                                errorMessage = e.message ?: "فشلت العملية"
                            }
                        },
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = scheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                "إرسال طلب الانضمام 📩",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
