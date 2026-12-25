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
            AdminJobApplicantsList(
                filteredApplicants = filteredApplicants,
                adminRole = adminRole,
                supervisorPermissions = supervisorPermissions,
                viewModel = viewModel,
                themeColors = themeColors
            )
        }
    }

    // Add Job Dialog
    if (showAddJobDialog) {
        AdminAddJobDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { showAddJobDialog = false }
        )
    }
}
