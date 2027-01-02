package com.example.ui.screens.dashboard

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import com.example.ui.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UnifiedBusinessAccount
import com.example.ui.MainViewModel
import com.example.ui.screens.dashboard.components.UnifiedEmptyState
import com.example.ui.screens.dashboard.components.UnifiedLoadingIndicator
import com.example.ui.screens.dashboard.viewmodels.JobPosterDashboardViewModel
import com.example.utils.VisualThemePalette
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobPosterDashboard(
    account: UnifiedBusinessAccount,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onBackClick: () -> Unit,
    jobViewModel: JobPosterDashboardViewModel = hiltViewModel()
) {
    BackHandler { onBackClick() }

    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(account.id, account.phone) {
        jobViewModel.initialize(account.id, account.phone, account.cityId, account.neighborhood)
    }

    val uiState by jobViewModel.uiState.collectAsStateWithLifecycle()
    val jobs by jobViewModel.jobs.collectAsStateWithLifecycle()
    val allApplications by viewModel.adminViewModel.jobApplications.collectAsStateWithLifecycle()
    val myJobIds = remember(jobs) { jobs.map { it.id }.filter { it.isNotBlank() }.toSet() }
    LaunchedEffect(myJobIds) {
        if (myJobIds.isEmpty()) return@LaunchedEffect
        val db = viewModel.adminViewModel.db
        val fetched = mutableListOf<com.example.data.JobApplicationEntity>()
        myJobIds.chunked(10).forEach { chunk ->
            runCatching {
                val snap = db.collection("job_applications")
                    .whereIn("jobId", chunk)
                    .limit(50)
                    .get()
                    .await()
                snap.documents.mapNotNull { doc ->
                    runCatching { doc.toObject(com.example.data.JobApplicationEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                }
            }.onSuccess { fetched.addAll(it) }
        }
        if (fetched.isNotEmpty()) {
            val current = viewModel.adminViewModel._jobApplications.value
            viewModel.adminViewModel._jobApplications.value =
                (current.filterNot { c -> fetched.any { it.id == c.id } } + fetched).distinctBy { it.id }
        }
    }
    val myApplications = remember(allApplications, myJobIds, account.name) {
        allApplications.filter { app ->
            app.jobId in myJobIds ||
                (app.jobId.isBlank() && account.name.isNotBlank() &&
                    app.companyName.equals(account.name, ignoreCase = true))
        }
    }

    var showPostJobDialog by remember { mutableStateOf(false) }
    var editingJobId by remember { mutableStateOf<String?>(null) }
    var titleInput by remember { mutableStateOf("") }
    var companyInput by remember { mutableStateOf(account.name) }
    var salaryInput by remember { mutableStateOf("") }
    var reqsInput by remember { mutableStateOf("") }

    val tabs = listOf(
        "الوظائف المنشورة 💼",
        "المتقدمين 📄",
        "إعدادات المعلن ⚙️",
        "الإحصائيات 📊"
    )

    LaunchedEffect(jobViewModel) {
        jobViewModel.eventFlow.collect { event ->
            when (event) {
                is DashboardEvent.ShowToast -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                else -> {}
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Column {
                        Text(text = "لوحة تحكم معلن الوظائف 💼", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                        Text(text = account.name, fontSize = 11.sp, color = themeColors.textSecondary)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = themeColors.textPrimary)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.logout(context) },
                        modifier = Modifier.size(48.dp).testTag("job_dashboard_logout_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "تسجيل الخروج",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = themeColors.surface)
            )
        },
        containerColor = themeColors.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            ScrollableTabRow(
                selectedTabIndex = activeTab,
                containerColor = themeColors.surface,
                contentColor = themeColors.accent,
                edgePadding = 12.dp
            ) {
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = activeTab == index,
                        onClick = { activeTab = index },
                        text = {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (activeTab == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (activeTab == index) themeColors.accent else themeColors.textSecondary
                            )
                        }
                    )
                }
            }

            if (uiState.isLoading) {
                UnifiedLoadingIndicator(themeColors = themeColors)
            } else {
                when (activeTab) {
                    0 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "💼 الشواغر المنشورة (${jobs.size})",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = themeColors.textPrimary,
                                    maxLines = 2,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        editingJobId = null
                                        titleInput = ""
                                        companyInput = account.name
                                        salaryInput = ""
                                        reqsInput = ""
                                        showPostJobDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        "نشر وظيفة 💼",
                                        fontSize = 12.sp,
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            if (jobs.isEmpty()) {
                                UnifiedEmptyState(
                                    title = "لا توجد وظائف معلنة حالياً",
                                    description = "انشر شواغر وظائف لمؤسستك أو شركتك لاستقبال طلبات التوظيف.",
                                    iconText = "💼",
                                    actionLabel = "نشر وظيفة 💼",
                                    onActionClick = { showPostJobDialog = true },
                                    themeColors = themeColors
                                )
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                ) {
                                    items(jobs, key = { it.id }) { job ->
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(text = job.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                                                    Text(text = "الشركة: ${job.companyName}", fontSize = 11.sp, color = themeColors.textSecondary)
                                                    Text(text = "الراتب: ${job.salary.ifBlank { "يحدد عند المقابلة" }}", fontSize = 11.sp, color = themeColors.accent)
                                                    Text(text = "المتقدمين: ${job.applicantsCount} متقدم 📄", fontSize = 11.sp, color = Color(0xFF10B981))
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = {
                                                            editingJobId = job.id
                                                            titleInput = job.title
                                                            companyInput = job.companyName.ifBlank { account.name }
                                                            salaryInput = job.salary
                                                            reqsInput = job.requirements
                                                            showPostJobDialog = true
                                                        },
                                                        modifier = Modifier.size(48.dp)
                                                    ) {
                                                        Text("✏️", fontSize = 15.sp)
                                                    }
                                                    IconButton(
                                                        onClick = { jobViewModel.deleteJob(job.id) },
                                                        modifier = Modifier.size(48.dp)
                                                    ) {
                                                        Text("🗑️", fontSize = 16.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        if (myApplications.isEmpty()) {
                            UnifiedEmptyState(
                                title = "لا يوجد متقدمين جدد",
                                description = "تظهر طلبات التقديم وسير المتقدمين هنا فور إرسالها من الباحثين عن عمل.",
                                iconText = "📄",
                                themeColors = themeColors
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item {
                                    Text(
                                        text = "📄 طلبات التقديم الواردة (${myApplications.size})",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = themeColors.textPrimary
                                    )
                                }
                                items(myApplications, key = { it.id }) { app ->
                                    val statusColor = when (app.status.uppercase()) {
                                        "ACCEPTED" -> Color(0xFF10B981)
                                        "REJECTED" -> Color(0xFFEF4444)
                                        else -> Color(0xFFF59E0B)
                                    }
                                    val statusText = when (app.status.uppercase()) {
                                        "ACCEPTED" -> "مقبول ✅"
                                        "REJECTED" -> "مرفوض ❌"
                                        else -> "قيد المراجعة ⏳"
                                    }
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, themeColors.border)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(app.applicantName.ifBlank { "متقدم" }, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                                                    Text("الوظيفة: ${app.jobTitle}", fontSize = 11.5.sp, color = themeColors.accent)
                                                }
                                                Surface(color = statusColor.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                                    Text(statusText, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = statusColor, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                                }
                                            }
                                            if (app.applicantQuals.isNotBlank()) {
                                                Text("المؤهلات: ${app.applicantQuals}", fontSize = 11.5.sp, color = themeColors.textSecondary)
                                            }
                                            if (app.applicantPhone.isNotBlank()) {
                                                Text("الهاتف: ${app.applicantPhone}", fontSize = 11.sp, color = themeColors.textSecondary)
                                            }
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (app.status.uppercase() == "PENDING") {
                                                    Button(
                                                        onClick = { viewModel.adminViewModel.acceptJobApplication(app.id) },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                        contentPadding = PaddingValues(horizontal = 6.dp)
                                                    ) {
                                                        Text("قبول ✅", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                                    }
                                                    Button(
                                                        onClick = { viewModel.adminViewModel.rejectJobApplication(app.id, "تم الاعتذار عن الطلب") },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                        contentPadding = PaddingValues(horizontal = 6.dp)
                                                    ) {
                                                        Text("رفض ❌", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                                    }
                                                }
                                                if (app.applicantPhone.isNotBlank()) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            com.example.utils.SosDispatcher.safeStart(
                                                                context,
                                                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${app.applicantPhone.trim()}"))
                                                            )
                                                        },
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                        contentPadding = PaddingValues(horizontal = 6.dp)
                                                    ) {
                                                        Text("اتصال 📞", fontSize = 11.sp, color = themeColors.accent, maxLines = 1, softWrap = false)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        TabProfileEdit(
                            name = account.name,
                            phone = account.phone,
                            cityArea = account.neighborhood.ifBlank { account.cityId },
                            description = account.description,
                            workingHours = account.workingHours,
                            photoUrl = account.logoImage,
                            coverUrl = account.coverImage,
                            isAvailable = account.isActive,
                            rating = account.rating.toDouble(),
                            reviewCount = account.numReviews,
                            latitude = account.latitude,
                            longitude = account.longitude,
                            themeColors = themeColors,
                            onChangePhoto = { url ->
                                jobViewModel.updateProfile(
                                    name = account.name,
                                    cityArea = account.neighborhood.ifBlank { account.cityId },
                                    description = account.description,
                                    workingHours = account.workingHours,
                                    isAvailable = account.isActive,
                                    photoUrl = url
                                )
                            },
                            onChangeCover = { url ->
                                jobViewModel.updateProfile(
                                    name = account.name,
                                    cityArea = account.neighborhood.ifBlank { account.cityId },
                                    description = account.description,
                                    workingHours = account.workingHours,
                                    isAvailable = account.isActive,
                                    coverUrl = url
                                )
                            },
                            onSaveLocation = { lat, lng ->
                                jobViewModel.updateProfile(
                                    name = account.name,
                                    cityArea = account.neighborhood.ifBlank { account.cityId },
                                    description = account.description,
                                    workingHours = account.workingHours,
                                    isAvailable = account.isActive,
                                    latitude = lat,
                                    longitude = lng
                                )
                            },
                            onSaveProfileWithLocation = { name, editedPhone, city, desc, hours, available, lat, lng ->
                                jobViewModel.updateProfile(
                                    name = name,
                                    cityArea = city,
                                    description = desc,
                                    workingHours = hours,
                                    isAvailable = available,
                                    phone = editedPhone,
                                    latitude = lat,
                                    longitude = lng
                                )
                            },
                            onSaveProfile = { name, editedPhone, city, desc, hours, available ->
                                jobViewModel.updateProfile(name, city, desc, hours, available, phone = editedPhone)
                            },
                            onChangePassword = { oldP, newP ->
                                jobViewModel.changePassword(oldP, newP)
                            }
                        )
                    }
                    3 -> {
                        TabStatisticsGrowth(
                            stats = uiState.stats,
                            themeColors = themeColors
                        )
                    }
                }
            }
        }
    }

    if (showPostJobDialog) {
        val isEditing = editingJobId != null
        AlertDialog(
            onDismissRequest = {
                showPostJobDialog = false
                editingJobId = null
            },
            title = { Text(if (isEditing) "تعديل بيانات الوظيفة ✏️" else "نشر شاغر وظيفي جديد", fontSize = 14.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("المسمى الوظيفي") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = companyInput,
                        onValueChange = { companyInput = it },
                        label = { Text("اسم الشركة / المنشأة") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = salaryInput,
                        onValueChange = { salaryInput = it },
                        label = { Text("الراتب المتوقع") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reqsInput,
                        onValueChange = { reqsInput = it },
                        label = { Text("الشروط والمؤهلات المطلوبة") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (titleInput.isNotBlank()) {
                            val targetEditId = editingJobId
                            if (targetEditId != null) {
                                jobViewModel.editJob(targetEditId, titleInput, companyInput, salaryInput, reqsInput)
                            } else {
                                jobViewModel.postJob(titleInput, companyInput, salaryInput, reqsInput)
                            }
                            editingJobId = null
                            titleInput = ""
                            salaryInput = ""
                            reqsInput = ""
                            showPostJobDialog = false
                        } else {
                            Toast.makeText(context, "يرجى كتابة المسمى الوظيفي", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                ) {
                    Text(if (isEditing) "حفظ التعديل" else "نشر الوظيفة", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPostJobDialog = false
                    editingJobId = null
                }) {
                    Text("إلغاء", maxLines = 1, softWrap = false)
                }
            }
        )
    }
}
