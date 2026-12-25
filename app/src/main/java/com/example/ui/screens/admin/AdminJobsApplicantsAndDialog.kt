package com.example.ui.screens.admin

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.JobApplicationEntity
import com.example.data.JobEntity
import com.example.data.models.AdminRole
import com.example.ui.MainViewModel
import com.example.ui.screens.admin.components.AdminEntityCard
import com.example.utils.PermissionGuard
import com.example.utils.VisualThemePalette

@Composable
internal fun AdminJobApplicantsList(
    filteredApplicants: List<JobApplicationEntity>,
    adminRole: AdminRole,
    supervisorPermissions: List<String>,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = LocalContext.current
    if (filteredApplicants.isEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("لا يوجد متقدمين للوظائف حالياً 📋", color = themeColors.textSecondary, fontSize = 13.sp)
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredApplicants, key = { it.id }) { app ->
                AdminEntityCard(
                    title = "👤 ${app.applicantName}",
                    subtitle = "💼 الوظيفة: ${app.jobTitle} • 📱 ${app.applicantPhone}",
                    details = "🎓 المؤهل والخبرة: ${app.applicantQuals.ifBlank { "مقدم عبر التطبيق" }} • 📅 الحالة: ${app.status}",
                    statusText = when (app.status) {
                        "ACCEPTED" -> "مقبول ✅"
                        "REJECTED" -> "مرفوض ❌"
                        else -> "قيد المراجعة ⏳"
                    },
                    statusColor = when (app.status) {
                        "ACCEPTED" -> Color(0xFF10B981)
                        "REJECTED" -> Color(0xFFEF4444)
                        else -> Color(0xFFF59E0B)
                    },
                    themeColors = themeColors,
                    actions = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    if (PermissionGuard.hasPermission(adminRole, "APP_ACCEPT", supervisorPermissions)) {
                                        viewModel.adminViewModel.updateJobApplicationStatus(app.id, "ACCEPTED")
                                        Toast.makeText(context, "تم قبول طلب المتقدم ✅", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "🔒 ليس لديك صلاحية قبول المتقدمين", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("قبول ✅", fontSize = 10.5.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = {
                                    if (PermissionGuard.hasPermission(adminRole, "APP_REJECT", supervisorPermissions)) {
                                        viewModel.adminViewModel.updateJobApplicationStatus(app.id, "REJECTED")
                                        Toast.makeText(context, "تم رفض طلب المتقدم ❌", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "🔒 ليس لديك صلاحية رفض المتقدمين", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("رفض ❌", fontSize = 10.5.sp, color = Color(0xFFEF4444))
                            }

                            if (app.applicantPhone.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        try {
                                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${app.applicantPhone}"))
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "تعذر فتح تطبيق الاتصال", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(Color(0xFF10B981).copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = "اتصال", tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (PermissionGuard.hasPermission(adminRole, "APP_DELETE", supervisorPermissions)) {
                                        viewModel.adminViewModel.deleteJobApplication(app.id)
                                        Toast.makeText(context, "🗑️ تم حذف طلب المتقدم", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "🔒 ليس لديك صلاحية حذف طلبات التقديم", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(Color(0xFFEF5350).copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = Color(0xFFEF5350), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
internal fun AdminAddJobDialog(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var jobTitleInput by remember { mutableStateOf("") }
    var jobCompanyInput by remember { mutableStateOf("") }
    var jobPhoneInput by remember { mutableStateOf("") }
    var jobCityInput by remember { mutableStateOf("صنعاء") }
    var jobSalaryInput by remember { mutableStateOf("") }
    var jobDescInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("➕ إضافة إعلان وظيفة جديد", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = themeColors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = jobTitleInput, onValueChange = { jobTitleInput = it }, label = { Text("المسمى الوظيفي") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = jobCompanyInput, onValueChange = { jobCompanyInput = it }, label = { Text("اسم الشركة / المنشأة") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = jobPhoneInput,
                    onValueChange = { jobPhoneInput = it },
                    label = { Text("رقم الهاتف للتقديم") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = jobCityInput, onValueChange = { jobCityInput = it }, label = { Text("المدينة") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = jobSalaryInput, onValueChange = { jobSalaryInput = it }, label = { Text("الراتب المتوقع (اختياري)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = jobDescInput, onValueChange = { jobDescInput = it }, label = { Text("شروط ومتطلبات الوظيفة") }, modifier = Modifier.fillMaxWidth().height(70.dp))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (jobTitleInput.isBlank()) {
                        Toast.makeText(context, "يرجى كتابة المسمى الوظيفي", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val cleanPhone = jobPhoneInput.filter { it.isDigit() }
                    if (jobPhoneInput.isNotBlank() && cleanPhone.length < 9) {
                        Toast.makeText(context, "يرجى إدخال رقم هاتف صحيح (9 أرقام على الأقل)", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val newJob = JobEntity(
                        id = com.example.utils.EntityIdGenerator.generateJobId(),
                        title = jobTitleInput.trim(),
                        companyName = jobCompanyInput.trim(),
                        phone = jobPhoneInput.trim(),
                        cityId = jobCityInput.trim(),
                        salary = jobSalaryInput.trim(),
                        description = jobDescInput.trim(),
                        isApproved = true,
                        isActive = true
                    )
                    viewModel.adminViewModel.saveJob(newJob)
                    onDismiss()
                    Toast.makeText(context, "تمت إضافة الوظيفة بنجاح 🎉", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
            ) {
                Text("إضافة وحفظ ➕", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = themeColors.textSecondary) }
        },
        containerColor = themeColors.surface
    )
}
