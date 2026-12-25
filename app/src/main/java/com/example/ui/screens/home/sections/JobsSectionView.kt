package com.example.ui.screens.home.sections

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.BorderStroke
import com.example.ui.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.JobEntity
import com.example.ui.MainViewModel
import com.example.utils.VisualThemePalette

/**
 * 💼 JobsSectionView - عرض إعلانات الوظائف والفرص المتاحة فقط
 */
@Composable
fun JobsSectionView(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onJobClick: (JobEntity) -> Unit,
    onCreateJobClick: () -> Unit
) {
    val jobsList by viewModel.jobs.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()
    val isAdminUser = adminRole == "ADMIN" || adminRole == "SUPER_ADMIN" || adminRole == "MAIN_ADMIN" || adminRole == "OWNER"
    val isEn = isEnglish()
    val normalizedUserPhone = remember(currentUserPhone) { com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(currentUserPhone) }
    val activeJobs = remember(jobsList, currentUserId, normalizedUserPhone, isAdminUser) {
        jobsList.filter { job ->
            val jobPhoneNorm = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(job.phone)
            val isOwner = (currentUserId.isNotBlank() && job.ownerId == currentUserId) ||
                (normalizedUserPhone.isNotBlank() && jobPhoneNorm == normalizedUserPhone)
            !job.isDeleted && !job.isBlocked && (job.isApproved || job.isActive || isOwner || isAdminUser)
        }
    }
    data class SubCategoryItem(val label: String, val labelEn: String, val key: String?, val icon: String = "")

    val subCategories = remember {
        listOf(
            SubCategoryItem("الكل", "All", null, "🔍"),
            SubCategoryItem("وظائف إدارية", "Admin & Office", "إدارية", "📊"),
            SubCategoryItem("هندسة وتقنية", "Engineering & Tech", "تقنية", "💻"),
            SubCategoryItem("تسويق ومبيعات", "Marketing & Sales", "تسويق", "📢"),
            SubCategoryItem("تدريس وتعليم", "Teaching & Education", "تعليم", "👨‍🏫"),
            SubCategoryItem("حراسة وخدمات", "Security & Services", "خدمات", "🛡️"),
            SubCategoryItem("مهن وحرف", "Trades & Crafts", "مهن", "🛠️")
        )
    }
    
    var selectedSubCat by remember { mutableStateOf(subCategories[0]) }

    val filteredList = remember(activeJobs, selectedSubCat) {
        val key = selectedSubCat.key
        if (key == null) activeJobs
        else {
            activeJobs.filter { 
                it.title.contains(key, ignoreCase = true) || 
                it.companyName.contains(key, ignoreCase = true) || 
                it.jobType.contains(key, ignoreCase = true) ||
                it.description.contains(key, ignoreCase = true)
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(tr("💼 إعلانات الوظائـف الشاغرة:", "💼 Open Job Listings:"), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(tr("تصفح أحدث فرص العمل والوظائف الشاغرة باليمن", "Browse the latest job opportunities across Yemen"), fontSize = 10.sp, color = Color.Gray, maxLines = 1)
            }
            Button(
                onClick = onCreateJobClick,
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = themeColors.scheme.onTertiary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(tr("نشر وظيفة", "Post Job"), fontSize = 11.sp, color = themeColors.scheme.onTertiary, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            subCategories.forEach { subCat ->
                val isSelected = selectedSubCat == subCat
                Surface(
                    onClick = { selectedSubCat = subCat },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) themeColors.accent else themeColors.surface,
                    border = BorderStroke(1.dp, if (isSelected) themeColors.accent else themeColors.border),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            "${subCat.icon} ${if (isEn) subCat.labelEn else subCat.label}",
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) themeColors.scheme.onTertiary else themeColors.textPrimary
                        )
                    }
                }
            }
        }

        if (filteredList.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = themeColors.surface), border = BorderStroke(1.dp, themeColors.border), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(tr("لا توجد إعلانات وظائف معروضة في هذا القسم حالياً.", "No job listings are available in this category yet."), fontSize = 11.sp, color = themeColors.textSecondary, modifier = Modifier.padding(16.dp), textAlign = TextAlign.Center)
            }
        } else {
            filteredList.forEach { job ->
                Card(
                    onClick = { 
                        onJobClick(job)
                    },
                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, themeColors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = themeColors.secondary,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("👨‍💼", fontSize = 22.sp)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(job.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("🏢 ${job.companyName} - 📍 ${localizeCityName(job.cityId, isEn)}", fontSize = 10.5.sp, color = themeColors.textSecondary)
                            if (job.salary.isNotEmpty()) {
                                Text("${tr("💰 الراتب:", "💰 Salary:")} ${job.salary}", fontSize = 10.sp, color = themeColors.accent)
                            }
                        }
                        Surface(
                            color = themeColors.accent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                tr("تقديم ←", "Apply →"),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
