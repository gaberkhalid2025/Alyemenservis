package com.example.ui.screens.admin

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.data.JobApplicationEntity
import com.example.data.JobEntity
import com.example.ui.MainViewModel
import com.example.ui.screens.admin.components.AdminEntityCard
import com.example.utils.PermissionGuard
import com.example.utils.RoleManager
import com.example.utils.VisualThemePalette

/**
 * 💼 Admin Panel: Jobs & Applicants Management (إدارة الوظائف والمتقدمين)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminJobsPanel(
    onBack: () -> Unit = {},
    viewModel: MainViewModel = hiltViewModel(),
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier,
    initialTab: String = "JOBS"
) {
    val context = LocalContext.current
    val adminRoleStr by viewModel.adminRole.collectAsStateWithLifecycle()
    val supervisorPermissions by viewModel.authViewModel.currentSupervisorPermissions.collectAsStateWithLifecycle()
    val adminRole = RoleManager.fromRoleString(adminRoleStr)
    val canAccessJobs = PermissionGuard.hasPermission(adminRole, PermissionGuard.PERMISSION_JOBS, supervisorPermissions)
    val canAccessApplicants = canAccessJobs || PermissionGuard.hasPermission(adminRole, "APPLICANTS", supervisorPermissions)
    if (!canAccessJobs && !canAccessApplicants) {
        PermissionGuard.UnauthorizedView()
        return
    }

    val allJobs by viewModel.jobs.collectAsStateWithLifecycle()
    val allApplicants by viewModel.jobApplications.collectAsStateWithLifecycle()

    var activeTab by remember(initialTab, canAccessJobs, canAccessApplicants) {
        val wantApplicants = initialTab == "APPLICANTS"
        val resolved = when {
            wantApplicants && canAccessApplicants -> "المتقدمين للوظائف"
            !wantApplicants && canAccessJobs -> "إعلانات الوظائف"
            canAccessJobs -> "إعلانات الوظائف"
            else -> "المتقدمين للوظائف"
        }
        mutableStateOf(resolved)
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("الكل") }
    var showAddJobDialog by remember { mutableStateOf(false) }

    val filteredJobs = remember(allJobs, searchQuery, selectedFilter) {
        allJobs.filter { job ->
            val matchesSearch = searchQuery.isBlank() ||
                    job.title.contains(searchQuery, ignoreCase = true) ||
                    job.companyName.contains(searchQuery, ignoreCase = true) ||
                    job.cityId.contains(searchQuery, ignoreCase = true) ||
                    job.phone.contains(searchQuery)

            val matchesFilter = when (selectedFilter) {
                "نشط" -> job.isActive && !job.isBlocked
                "مميز VIP" -> job.isVip
                "محظور" -> job.isBlocked
                else -> true
            }

            matchesSearch && matchesFilter
        }
    }

    val filteredApplicants = remember(allApplicants, searchQuery) {
        allApplicants.filter { app ->
            searchQuery.isBlank() ||
                    app.applicantName.contains(searchQuery, ignoreCase = true) ||
                    app.jobTitle.contains(searchQuery, ignoreCase = true) ||
                    app.applicantPhone.contains(searchQuery)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Main Control Card
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeTab == "إعلانات الوظائف") "💼 إعلانات الوظائف (${allJobs.size})" else "📋 طلبات المتقدمين (${allApplicants.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = themeColors.textPrimary
                    )

                    if (activeTab == "إعلانات الوظائف") {
                        Button(
                            onClick = {
                                if (PermissionGuard.hasPermission(adminRole, "ADD_JOB", supervisorPermissions) ||
                                    PermissionGuard.hasPermission(adminRole, "JOB_EDIT", supervisorPermissions)
                                ) {
                                    showAddJobDialog = true
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية إضافة وظيفة", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إضافة وظيفة ➕", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Sub-tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (canAccessJobs) activeTab = "إعلانات الوظائف"
                            else Toast.makeText(context, "🔒 ليس لديك صلاحية إدارة الوظائف", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (activeTab == "إعلانات الوظائف") themeColors.accent else themeColors.textPrimary.copy(alpha = 0.08f)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(
                            "💼 الوظائف المعروضة (${allJobs.size})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (activeTab == "إعلانات الوظائف") Color.Black else themeColors.textPrimary
                        )
                    }

                    Button(
                        onClick = {
                            if (canAccessApplicants) activeTab = "المتقدمين للوظائف"
                            else Toast.makeText(context, "🔒 ليس لديك صلاحية إدارة المتقدمين", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (activeTab == "المتقدمين للوظائف") themeColors.accent else themeColors.textPrimary.copy(alpha = 0.08f)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(
                            "📋 المتقدمين (${allApplicants.size})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (activeTab == "المتقدمين للوظائف") Color.Black else themeColors.textPrimary
                        )
                    }
                }

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (activeTab == "إعلانات الوظائف") "بحث بعنوان الوظيفة، الشركة، المدينة، الهاتف..." else "بحث باسم المتقدم، المسمى الوظيفي، الهاتف...",
                            fontSize = 11.5.sp,
                            color = themeColors.textSecondary
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Clear, contentDescription = "مسح", tint = themeColors.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary,
                        focusedBorderColor = themeColors.accent,
                        unfocusedBorderColor = themeColors.textSecondary.copy(alpha = 0.25f)
                    )
                )

                // Filter Chips for Jobs
                if (activeTab == "إعلانات الوظائف") {
                    val filters = listOf("الكل", "نشط", "مميز VIP", "محظور")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filters, key = { it }) { f ->
                            val isSelected = selectedFilter == f
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedFilter = f },
                                label = { Text(f, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = themeColors.accent,
                                    selectedLabelColor = Color.Black,
                                    containerColor = themeColors.textPrimary.copy(alpha = 0.05f),
                                    labelColor = themeColors.textPrimary
                                )
                            )
                        }
                    }
                }
            }
        }

        // Content Section
        if (activeTab == "إعلانات الوظائف") {
            if (filteredJobs.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("لا توجد إعلانات وظائف مطابقة 💼", color = themeColors.textSecondary, fontSize = 13.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredJobs, key = { it.id }) { job ->
                        AdminEntityCard(
                            title = job.title.ifBlank { "إعلان وظيفة" },
                            subtitle = "🏢 ${job.companyName.ifBlank { "جهة غير محددة" }} • 📍 ${job.cityId} • 📱 ${job.phone}",
                            details = "💰 الراتب: ${job.salary.ifBlank { "يحدد بعد المقابلة" }} • ⏱️ نوع الدوام: ${job.jobType.ifBlank { "دوام كامل" }}",
                            statusText = if (job.isBlocked) "🚫 محظور" else if (job.isVip) "⭐ VIP" else if (job.isActive) "نشط ✅" else "معلق ⏸️",
                            statusColor = if (job.isBlocked) Color(0xFFEF4444) else if (job.isVip) Color(0xFFF59E0B) else Color(0xFF10B981),
                            isVip = job.isVip,
                            isBlocked = job.isBlocked,
                            themeColors = themeColors,
                            actions = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val permKey = if (job.isVip) "JOB_REVOKE_VIP" else "JOB_GRANT_VIP"
                                            if (PermissionGuard.hasPermission(adminRole, permKey, supervisorPermissions)) {
                                                viewModel.adminViewModel.setJobVip(job.id, !job.isVip)
                                                Toast.makeText(context, if (job.isVip) "تم إلغاء تمييز الوظيفة" else "تم تمييز الوظيفة بنجاح ⭐", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "🔒 ليس لديك صلاحية تعديل تمييز الوظائف", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, if (job.isVip) Color(0xFFF59E0B) else themeColors.textSecondary.copy(alpha = 0.35f)),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            if (job.isVip) "إلغاء VIP" else "تمييز VIP ⭐",
                                            fontSize = 10.5.sp,
                                            color = if (job.isVip) Color(0xFFF59E0B) else themeColors.textPrimary
                                        )
                                    }

                                    if (job.phone.isNotBlank()) {
                                        IconButton(
                                            onClick = {
                                                try {
                                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${job.phone}"))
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
                                            if (PermissionGuard.hasPermission(adminRole, "JOB_DELETE", supervisorPermissions)) {
                                                viewModel.adminViewModel.deleteJobPermanently(job.id)
                                                Toast.makeText(context, "🗑️ تم حذف الإعلان الوظيفي", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "🔒 ليس لديك صلاحية حذف الوظائف", Toast.LENGTH_SHORT).show()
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
        } else {
            // Applicants Tab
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
    }

    // Add Job Dialog
    if (showAddJobDialog) {
        var jobTitleInput by remember { mutableStateOf("") }
        var jobCompanyInput by remember { mutableStateOf("") }
        var jobPhoneInput by remember { mutableStateOf("") }
        var jobCityInput by remember { mutableStateOf("صنعاء") }
        var jobSalaryInput by remember { mutableStateOf("") }
        var jobDescInput by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddJobDialog = false },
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
                        showAddJobDialog = false
                        Toast.makeText(context, "تمت إضافة الوظيفة بنجاح 🎉", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                ) {
                    Text("إضافة وحفظ ➕", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddJobDialog = false }) { Text("إلغاء", color = themeColors.textSecondary) }
            },
            containerColor = themeColors.surface
        )
    }
}
