package com.example.ui.screens.admin

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import com.example.ui.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import com.example.data.*
import com.example.data.models.*
import com.example.ui.MainViewModel
import com.example.utils.PermissionGuard
import com.example.utils.VisualThemePalette
import com.example.ui.screens.admin.components.*

@Composable
fun AdminDataManagementScreenContent(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val adminRoleStr by viewModel.adminRole.collectAsStateWithLifecycle()
    val supervisorPermissions by viewModel.authViewModel.currentSupervisorPermissions.collectAsStateWithLifecycle()
    if (!PermissionGuard.hasPermission(adminRoleStr, "DM_VIEW_COLLECTIONS", supervisorPermissions)) {
        PermissionGuard.UnauthorizedView()
        return
    }

    val stores by viewModel.stores.collectAsStateWithLifecycle()
    val properties by viewModel.properties.collectAsStateWithLifecycle()
    val jobs by viewModel.jobs.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()

    var selectedSection by remember { mutableStateOf("المحلات والمتاجر") }
    val sectionTabs = listOf(
        "المحلات والمتاجر",
        "المطاعم والكافيهات",
        "المراكز الطبية",
        "العقارات",
        "إعلانات الوظائف",
        "الفنيين والمهن"
    )

    // Dialog لتعديل الكيان (الصور، الأسعار، الخدمات، الاسم، الهاتف)
    var editingEntity by remember { mutableStateOf<Any?>(null) }
    var editName by remember { mutableStateOf("") }
    var editPhone by remember { mutableStateOf("") }
    var editLogoUrl by remember { mutableStateOf("") }
    var editCoverUrl by remember { mutableStateOf("") }
    var editPriceOrSalary by remember { mutableStateOf("") }
    var editCity by remember { mutableStateOf("") }
    var editServicesOrProducts by remember { mutableStateOf("") }

    // Dialog لإضافة عنصر جديد
    var showAddDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var newLogoUrl by remember { mutableStateOf("") }
    var newCoverUrl by remember { mutableStateOf("") }
    var newPriceOrSalary by remember { mutableStateOf("") }
    var newCity by remember { mutableStateOf("صنعاء") }
    var newServicesOrProducts by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📋 إدارة وتهيئة بيانات الأقسام الشاملة", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (!PermissionGuard.hasPermission(adminRoleStr, "DM_SYNC_INDEX", supervisorPermissions)) {
                            Toast.makeText(context, "🔒 ليس لديك صلاحية مزامنة الأقسام والفهارس", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        viewModel.viewModelScope.launch {
                            try {
                                CategorySeeder.sync170Categories()
                                Toast.makeText(context, "✅ تمت مزامنة الـ 170 قسماً بنجاح!", Toast.LENGTH_LONG).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, "❌ فشلت المزامنة: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD700)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("🔄 مزامنة الـ 170", color = Color.Black, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val addPerm = when (selectedSection) {
                            "المطاعم والكافيهات" -> "ADD_RESTAURANT"
                            "المراكز الطبية" -> "ADD_MEDICAL"
                            "العقارات" -> "ADD_PROPERTY"
                            "إعلانات الوظائف" -> "ADD_JOB"
                            "الفنيين والمهن" -> "ADD_PROVIDER"
                            else -> "ADD_STORE"
                        }
                        if (!PermissionGuard.hasPermission(adminRoleStr, addPerm, supervisorPermissions)) {
                            Toast.makeText(context, "🔒 ليس لديك صلاحية إضافة عناصر إلى $selectedSection", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        newName = ""
                        newPhone = ""
                        newLogoUrl = ""
                        newCoverUrl = ""
                        newPriceOrSalary = ""
                        newServicesOrProducts = ""
                        showAddDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("+ إضافة عنصر جديد", color = Color.Black, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // شريط الأقسام السريع
        AdminFilterChips(
            categories = sectionTabs,
            selectedCategory = selectedSection,
            onSelectCategory = { selectedSection = it },
            themeColors = themeColors
        )

        // عرض العناصر وتعديلها أو التوصية بها أو حذفها
        AdminDataManagementSectionList(
            selectedSection = selectedSection,
            stores = stores,
            properties = properties,
            jobs = jobs,
            providers = providers,
            adminRoleStr = adminRoleStr,
            supervisorPermissions = supervisorPermissions,
            viewModel = viewModel,
            themeColors = themeColors,
            onEditStore = { store ->
                editingEntity = store
                editName = store.name
                editPhone = store.phone
                editLogoUrl = store.logoImage
                editCoverUrl = store.coverImage
                editPriceOrSalary = store.workingHours
                editCity = store.cityId
                editServicesOrProducts = store.description
            },
            onEditProperty = { prop ->
                editingEntity = prop
                editName = prop.title
                editPhone = prop.phone
                editLogoUrl = prop.images.firstOrNull() ?: ""
                editCoverUrl = prop.images.getOrNull(1) ?: ""
                editPriceOrSalary = prop.price.toString()
                editCity = prop.cityId
                editServicesOrProducts = prop.description
            },
            onEditJob = { job ->
                editingEntity = job
                editName = job.title
                editPhone = job.companyName
                editLogoUrl = ""
                editCoverUrl = ""
                editPriceOrSalary = job.salary
                editCity = job.cityId
                editServicesOrProducts = job.description
            },
            onEditProvider = { prov ->
                editingEntity = prov
                editName = prov.name
                editPhone = prov.phone
                editLogoUrl = prov.profileImage
                editCoverUrl = prov.coverImage
                editPriceOrSalary = prov.profession
                editCity = prov.cityId
                editServicesOrProducts = prov.area
            }
        )
    }

    editingEntity?.let { currentEntity ->
        AdminDataManagementEditDialog(
            editingEntity = currentEntity,
            editName = editName,
            onEditNameChange = { editName = it },
            editPhone = editPhone,
            onEditPhoneChange = { editPhone = it },
            editLogoUrl = editLogoUrl,
            onEditLogoUrlChange = { editLogoUrl = it },
            editCoverUrl = editCoverUrl,
            onEditCoverUrlChange = { editCoverUrl = it },
            editPriceOrSalary = editPriceOrSalary,
            onEditPriceOrSalaryChange = { editPriceOrSalary = it },
            editServicesOrProducts = editServicesOrProducts,
            onEditServicesOrProductsChange = { editServicesOrProducts = it },
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { editingEntity = null }
        )
    }

    if (showAddDialog) {
        AdminDataManagementAddDialog(
            selectedSection = selectedSection,
            newName = newName,
            onNewNameChange = { newName = it },
            newPhone = newPhone,
            onNewPhoneChange = { newPhone = it },
            newCity = newCity,
            onNewCityChange = { newCity = it },
            newLogoUrl = newLogoUrl,
            onNewLogoUrlChange = { newLogoUrl = it },
            newCoverUrl = newCoverUrl,
            onNewCoverUrlChange = { newCoverUrl = it },
            newPriceOrSalary = newPriceOrSalary,
            onNewPriceOrSalaryChange = { newPriceOrSalary = it },
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { showAddDialog = false }
        )
    }
}


@Composable
fun AdminDataManagementScreen(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier
) = AdminDataManagementScreenContent(viewModel, themeColors, modifier)
