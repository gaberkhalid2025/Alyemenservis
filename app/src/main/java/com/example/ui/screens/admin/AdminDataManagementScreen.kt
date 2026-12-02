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
        when (selectedSection) {
            "المحلات والمتاجر" -> {
                val list = stores.filter { it.sectionId != "restaurants" && it.sectionId != "medical" }
                if (list.isEmpty()) {
                    Text("لا توجد متاجر مضافة حالياً.", fontSize = 11.sp, color = Color.Gray)
                } else {
                    list.forEach { store ->
                        AdminSectionEntityCard(
                            title = store.name,
                            phone = store.phone,
                            location = "${store.cityId} - ${store.localNeighborhood}",
                            logoUrl = store.logoImage,
                            coverUrl = store.coverImage,
                            priceOrDetails = "ساعات العمل: ${store.workingHours}",
                            isRecommended = store.isVerified,
                            onToggleRecommend = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "STORE_VERIFY", supervisorPermissions)) {
                                    val newRec = !store.isVerified
                                    viewModel.db.collection("stores").document(store.id).update("isVerified", newRec)
                                        .addOnSuccessListener { Toast.makeText(context, if (newRec) "⭐ تم تمييز المتجر والتوصية به!" else "تم إلغاء التوصية", Toast.LENGTH_SHORT).show() }
                                        .addOnFailureListener { Toast.makeText(context, "❌ تعذر تحديث الحالة", Toast.LENGTH_SHORT).show() }
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية توثيق المتاجر", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onEdit = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "STORE_EDIT", supervisorPermissions)) {
                                    editingEntity = store
                                    editName = store.name
                                    editPhone = store.phone
                                    editLogoUrl = store.logoImage
                                    editCoverUrl = store.coverImage
                                    editPriceOrSalary = store.workingHours
                                    editCity = store.cityId
                                    editServicesOrProducts = store.description
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية تعديل المتاجر", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDelete = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "STORE_DELETE", supervisorPermissions)) {
                                    viewModel.db.collection("stores").document(store.id).delete()
                                        .addOnSuccessListener { Toast.makeText(context, "🗑️ تم حذف المتجر بنجاح!", Toast.LENGTH_SHORT).show() }
                                        .addOnFailureListener { Toast.makeText(context, "❌ فشل حذف المتجر", Toast.LENGTH_SHORT).show() }
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية حذف المتاجر", Toast.LENGTH_SHORT).show()
                                }
                            },
                            themeColors = themeColors
                        )
                    }
                }
            }

            "المطاعم والكافيهات" -> {
                val list = stores.filter { it.sectionId == "restaurants" }
                if (list.isEmpty()) {
                    Text("لا توجد مطاعم مضافة حالياً.", fontSize = 11.sp, color = Color.Gray)
                } else {
                    list.forEach { rest ->
                        AdminSectionEntityCard(
                            title = rest.name,
                            phone = rest.phone,
                            location = "${rest.cityId} - ${rest.localNeighborhood}",
                            logoUrl = rest.logoImage,
                            coverUrl = rest.coverImage,
                            priceOrDetails = "المنتجات/الأطعمة: ${rest.description.take(40)}",
                            isRecommended = rest.isVerified,
                            onToggleRecommend = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "REST_VERIFY", supervisorPermissions)) {
                                    val newRec = !rest.isVerified
                                    viewModel.db.collection("stores").document(rest.id).update("isVerified", newRec)
                                        .addOnSuccessListener { Toast.makeText(context, if (newRec) "⭐ تم تمييز المطعم والتوصية به!" else "تم إلغاء التوصية", Toast.LENGTH_SHORT).show() }
                                        .addOnFailureListener { Toast.makeText(context, "❌ تعذر تحديث الحالة", Toast.LENGTH_SHORT).show() }
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية توثيق المطاعم", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onEdit = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "REST_EDIT", supervisorPermissions)) {
                                    editingEntity = rest
                                    editName = rest.name
                                    editPhone = rest.phone
                                    editLogoUrl = rest.logoImage
                                    editCoverUrl = rest.coverImage
                                    editPriceOrSalary = rest.workingHours
                                    editCity = rest.cityId
                                    editServicesOrProducts = rest.description
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية تعديل المطاعم", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDelete = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "REST_DELETE", supervisorPermissions)) {
                                    viewModel.db.collection("stores").document(rest.id).delete()
                                        .addOnSuccessListener { Toast.makeText(context, "🗑️ تم حذف المطعم بنجاح!", Toast.LENGTH_SHORT).show() }
                                        .addOnFailureListener { Toast.makeText(context, "❌ فشل حذف المطعم", Toast.LENGTH_SHORT).show() }
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية حذف المطاعم", Toast.LENGTH_SHORT).show()
                                }
                            },
                            themeColors = themeColors
                        )
                    }
                }
            }

            "المراكز الطبية" -> {
                val list = stores.filter { it.sectionId == "medical" }
                if (list.isEmpty()) {
                    Text("لا توجد مراكز طبية مضافة حالياً.", fontSize = 11.sp, color = Color.Gray)
                } else {
                    list.forEach { med ->
                        AdminSectionEntityCard(
                            title = med.name,
                            phone = med.phone,
                            location = "${med.cityId} - ${med.localNeighborhood}",
                            logoUrl = med.logoImage,
                            coverUrl = med.coverImage,
                            priceOrDetails = "الخدمات الطبية: ${med.description.take(40)}",
                            isRecommended = med.isVerified,
                            onToggleRecommend = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "MED_VERIFY", supervisorPermissions)) {
                                    val newRec = !med.isVerified
                                    viewModel.db.collection("stores").document(med.id).update("isVerified", newRec)
                                        .addOnSuccessListener { Toast.makeText(context, if (newRec) "⭐ تم تمييز المركز الطبي والتوصية به!" else "تم إلغاء التوصية", Toast.LENGTH_SHORT).show() }
                                        .addOnFailureListener { Toast.makeText(context, "❌ تعذر تحديث الحالة", Toast.LENGTH_SHORT).show() }
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية توثيق المراكز الطبية", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onEdit = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "MED_EDIT", supervisorPermissions)) {
                                    editingEntity = med
                                    editName = med.name
                                    editPhone = med.phone
                                    editLogoUrl = med.logoImage
                                    editCoverUrl = med.coverImage
                                    editPriceOrSalary = med.workingHours
                                    editCity = med.cityId
                                    editServicesOrProducts = med.description
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية تعديل المراكز الطبية", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDelete = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "MED_DELETE", supervisorPermissions)) {
                                    viewModel.db.collection("stores").document(med.id).delete()
                                        .addOnSuccessListener { Toast.makeText(context, "🗑️ تم حذف المركز الطبي بنجاح!", Toast.LENGTH_SHORT).show() }
                                        .addOnFailureListener { Toast.makeText(context, "❌ فشل حذف المركز الطبي", Toast.LENGTH_SHORT).show() }
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية حذف المراكز الطبية", Toast.LENGTH_SHORT).show()
                                }
                            },
                            themeColors = themeColors
                        )
                    }
                }
            }

            "العقارات" -> {
                if (properties.isEmpty()) {
                    Text("لا توجد عقارات مضافة حالياً.", fontSize = 11.sp, color = Color.Gray)
                } else {
                    properties.forEach { prop ->
                        AdminSectionEntityCard(
                            title = prop.title,
                            phone = prop.phone,
                            location = "${prop.cityId} - ${prop.localNeighborhood}",
                            logoUrl = prop.images.firstOrNull() ?: "",
                            coverUrl = prop.images.getOrNull(1) ?: "",
                            priceOrDetails = "السعر: ${prop.price} ريال",
                            isRecommended = prop.isRecommended,
                            onToggleRecommend = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "PROP_RECOMMEND", supervisorPermissions)) {
                                    val newRec = !prop.isRecommended
                                    viewModel.db.collection("properties").document(prop.id).update("isRecommended", newRec)
                                        .addOnSuccessListener { Toast.makeText(context, if (newRec) "⭐ تم تمييز العقار والتوصية به!" else "تم إلغاء التوصية", Toast.LENGTH_SHORT).show() }
                                        .addOnFailureListener { Toast.makeText(context, "❌ تعذر تحديث الحالة", Toast.LENGTH_SHORT).show() }
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية توصية العقارات", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onEdit = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "PROP_EDIT", supervisorPermissions)) {
                                    editingEntity = prop
                                    editName = prop.title
                                    editPhone = prop.phone
                                    editLogoUrl = prop.images.firstOrNull() ?: ""
                                    editCoverUrl = prop.images.getOrNull(1) ?: ""
                                    editPriceOrSalary = prop.price.toString()
                                    editCity = prop.cityId
                                    editServicesOrProducts = prop.description
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية تعديل العقارات", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDelete = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "PROP_DELETE", supervisorPermissions)) {
                                    viewModel.db.collection("properties").document(prop.id).delete()
                                        .addOnSuccessListener { Toast.makeText(context, "🗑️ تم حذف العقار بنجاح!", Toast.LENGTH_SHORT).show() }
                                        .addOnFailureListener { Toast.makeText(context, "❌ فشل حذف العقار", Toast.LENGTH_SHORT).show() }
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية حذف العقارات", Toast.LENGTH_SHORT).show()
                                }
                            },
                            themeColors = themeColors
                        )
                    }
                }
            }

            "إعلانات الوظائف" -> {
                if (jobs.isEmpty()) {
                    Text("لا توجد وظائف مضافة حالياً.", fontSize = 11.sp, color = Color.Gray)
                } else {
                    jobs.forEach { job ->
                        AdminSectionEntityCard(
                            title = job.title,
                            phone = job.companyName,
                            location = "المدينة: ${job.cityId}",
                            logoUrl = "",
                            coverUrl = "",
                            priceOrDetails = "الراتب: ${job.salary}",
                            isRecommended = job.isVip,
                            onToggleRecommend = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "JOB_GRANT_VIP", supervisorPermissions)) {
                                    val newRec = !job.isVip
                                    viewModel.db.collection("jobs").document(job.id).update("isVip", newRec)
                                        .addOnSuccessListener { Toast.makeText(context, if (newRec) "⭐ تم تمييز الوظيفة والتوصية بها!" else "تم إلغاء التوصية", Toast.LENGTH_SHORT).show() }
                                        .addOnFailureListener { Toast.makeText(context, "❌ تعذر تحديث الحالة", Toast.LENGTH_SHORT).show() }
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية تمييز الوظائف", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onEdit = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "JOB_EDIT", supervisorPermissions)) {
                                    editingEntity = job
                                    editName = job.title
                                    editPhone = job.companyName
                                    editLogoUrl = ""
                                    editCoverUrl = ""
                                    editPriceOrSalary = job.salary
                                    editCity = job.cityId
                                    editServicesOrProducts = job.description
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية تعديل الوظائف", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDelete = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "JOB_DELETE", supervisorPermissions)) {
                                    viewModel.db.collection("jobs").document(job.id).delete()
                                        .addOnSuccessListener { Toast.makeText(context, "🗑️ تم حذف إعلان الوظيفة بنجاح!", Toast.LENGTH_SHORT).show() }
                                        .addOnFailureListener { Toast.makeText(context, "❌ فشل حذف الوظيفة", Toast.LENGTH_SHORT).show() }
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية حذف الوظائف", Toast.LENGTH_SHORT).show()
                                }
                            },
                            themeColors = themeColors
                        )
                    }
                }
            }

            "الفنيين والمهن" -> {
                if (providers.isEmpty()) {
                    Text("لا يوجد فنيين مسجلين حالياً.", fontSize = 11.sp, color = Color.Gray)
                } else {
                    providers.forEach { prov ->
                        AdminSectionEntityCard(
                            title = prov.name,
                            phone = "${prov.phone} • ${prov.profession}",
                            location = "📍 ${prov.cityId} - ${prov.area}",
                            logoUrl = prov.profileImage,
                            coverUrl = prov.coverImage,
                            priceOrDetails = "التقييم: ⭐ ${prov.rating} (${prov.numReviews})",
                            isRecommended = prov.isVerified,
                            onToggleRecommend = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "PROV_VERIFY", supervisorPermissions)) {
                                    val newRec = !prov.isVerified
                                    viewModel.db.collection("providers").document(prov.id).update("isVerified", newRec)
                                        .addOnSuccessListener { Toast.makeText(context, if (newRec) "⭐ تم توثيق الفني والتوصية به!" else "تم إلغاء التوصية", Toast.LENGTH_SHORT).show() }
                                        .addOnFailureListener { Toast.makeText(context, "❌ تعذر تحديث الحالة", Toast.LENGTH_SHORT).show() }
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية توثيق الفنيين", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onEdit = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "PROV_EDIT", supervisorPermissions)) {
                                    editingEntity = prov
                                    editName = prov.name
                                    editPhone = prov.phone
                                    editLogoUrl = prov.profileImage
                                    editCoverUrl = prov.coverImage
                                    editPriceOrSalary = prov.profession
                                    editCity = prov.cityId
                                    editServicesOrProducts = prov.area
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية تعديل الفنيين", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDelete = {
                                if (PermissionGuard.hasPermission(adminRoleStr, "PROV_DELETE", supervisorPermissions)) {
                                    viewModel.db.collection("providers").document(prov.id).delete()
                                        .addOnSuccessListener { Toast.makeText(context, "🗑️ تم حذف الفني بنجاح!", Toast.LENGTH_SHORT).show() }
                                        .addOnFailureListener { Toast.makeText(context, "❌ فشل حذف الفني", Toast.LENGTH_SHORT).show() }
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية حذف الفنيين", Toast.LENGTH_SHORT).show()
                                }
                            },
                            themeColors = themeColors
                        )
                    }
                }
            }
        }
    }

    // نافذة تعديل بيانات الكيان (الصور، الأسعار، الخدمات، التوصية)
    if (editingEntity != null) {
        AlertDialog(
            onDismissRequest = { editingEntity = null },
            title = { Text("✏️ تعديل بيانات وصور وأسعار العنصر", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent) },
            text = {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("الاسم / العنوان") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editPhone,
                        onValueChange = { editPhone = it },
                        label = { Text("رقم الهاتف / الشركة") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editLogoUrl,
                        onValueChange = { editLogoUrl = it },
                        label = { Text("رابط الصورة الشخصية / اللوجو") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editCoverUrl,
                        onValueChange = { editCoverUrl = it },
                        label = { Text("رابط صورة الغلاف (Cover URL)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editPriceOrSalary,
                        onValueChange = { editPriceOrSalary = it },
                        label = { Text("الأسعار / ساعات العمل / الراتب") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editServicesOrProducts,
                        onValueChange = { editServicesOrProducts = it },
                        label = { Text("الخدمات / المنتجات / الوصف") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editName.isBlank()) {
                            Toast.makeText(context, "يرجى كتابة الاسم أو العنوان", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val ent = editingEntity
                        val task = when (ent) {
                            is StoreEntity -> {
                                viewModel.db.collection("stores").document(ent.id).update(
                                    mapOf(
                                        "name" to editName.trim(),
                                        "phone" to editPhone.trim(),
                                        "logoImage" to editLogoUrl.trim(),
                                        "coverImage" to editCoverUrl.trim(),
                                        "workingHours" to editPriceOrSalary.trim(),
                                        "description" to editServicesOrProducts.trim()
                                    )
                                )
                            }
                            is PropertyEntity -> {
                                val prc = editPriceOrSalary.trim().toDoubleOrNull()
                                if (editPriceOrSalary.isNotBlank() && prc == null) {
                                    Toast.makeText(context, "يرجى إدخال سعر رقمي صحيح", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                val updatedImages = listOfNotNull(
                                    editLogoUrl.trim().ifBlank { null },
                                    editCoverUrl.trim().ifBlank { null }
                                )
                                viewModel.db.collection("properties").document(ent.id).update(
                                    mapOf(
                                        "title" to editName.trim(),
                                        "phone" to editPhone.trim(),
                                        "price" to (prc ?: ent.price),
                                        "images" to updatedImages,
                                        "description" to editServicesOrProducts.trim()
                                    )
                                )
                            }
                            is JobEntity -> {
                                viewModel.db.collection("jobs").document(ent.id).update(
                                    mapOf(
                                        "title" to editName.trim(),
                                        "companyName" to editPhone.trim(),
                                        "salary" to editPriceOrSalary.trim(),
                                        "description" to editServicesOrProducts.trim()
                                    )
                                )
                            }
                            is ProviderEntity -> {
                                viewModel.db.collection("providers").document(ent.id).update(
                                    mapOf(
                                        "name" to editName.trim(),
                                        "phone" to editPhone.trim(),
                                        "profileImage" to editLogoUrl.trim(),
                                        "coverImage" to editCoverUrl.trim(),
                                        "profession" to editPriceOrSalary.trim(),
                                        "area" to editServicesOrProducts.trim()
                                    )
                                )
                            }
                            else -> null
                        }
                        task?.addOnSuccessListener {
                            Toast.makeText(context, "✅ تم حفظ التعديلات والمزامنة الفورية سحابياً!", Toast.LENGTH_SHORT).show()
                        }?.addOnFailureListener { err ->
                            Toast.makeText(context, "❌ تعذر حفظ التعديلات: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                        editingEntity = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("حفظ التعديلات", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingEntity = null }) {
                    Text("إلغاء", color = Color.White)
                }
            }
        )
    }

    // نافذة إضافة عنصر جديد
    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("➕ إضافة عنصر جديد إلى $selectedSection", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent) },
            text = {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("الاسم / العنوان") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPhone,
                        onValueChange = { newPhone = it },
                        label = { Text("رقم الهاتف للتواصل") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newCity,
                        onValueChange = { newCity = it },
                        label = { Text("المدينة والمحافظة") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newLogoUrl,
                        onValueChange = { newLogoUrl = it },
                        label = { Text("رابط الصورة الشخصية / الشعار") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newCoverUrl,
                        onValueChange = { newCoverUrl = it },
                        label = { Text("رابط صورة الغلاف") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPriceOrSalary,
                        onValueChange = { newPriceOrSalary = it },
                        label = { Text("الأسعار / المنتجات والخدمات") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newName.isBlank()) {
                            Toast.makeText(context, "يرجى إدخال الاسم أو العنوان أولاً", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val newId = when (selectedSection) {
                            "العقارات" -> com.example.utils.EntityIdGenerator.generatePropertyId()
                            "إعلانات الوظائف" -> com.example.utils.EntityIdGenerator.generateJobId()
                            "المطاعم والكافيهات" -> com.example.utils.EntityIdGenerator.generate("REST")
                            "المراكز الطبية" -> com.example.utils.EntityIdGenerator.generate("MED")
                            else -> com.example.utils.EntityIdGenerator.generateStoreId()
                        }
                        val targetSection = when (selectedSection) {
                            "المطاعم والكافيهات" -> "restaurants"
                            "المراكز الطبية" -> "medical"
                            else -> "stores"
                        }
                        val task = if (selectedSection == "العقارات") {
                            val newProp = PropertyEntity(
                                id = newId,
                                title = newName.trim(),
                                phone = newPhone.trim(),
                                cityId = newCity.trim(),
                                price = newPriceOrSalary.trim().toDoubleOrNull() ?: 100000.0,
                                images = listOfNotNull(newLogoUrl.trim().ifBlank { null }, newCoverUrl.trim().ifBlank { null }),
                                isApproved = true
                            )
                            viewModel.db.collection("properties").document(newId).set(newProp)
                        } else if (selectedSection == "إعلانات الوظائف") {
                            val newJob = JobEntity(
                                id = newId,
                                title = newName.trim(),
                                companyName = newPhone.trim(),
                                cityId = newCity.trim(),
                                salary = newPriceOrSalary.trim(),
                                isActive = true
                            )
                            viewModel.db.collection("jobs").document(newId).set(newJob)
                        } else if (selectedSection == "الفنيين والمهن") {
                            val newProv = ProviderEntity(
                                id = newId,
                                name = newName.trim(),
                                phone = newPhone.trim(),
                                cityId = newCity.trim(),
                                profession = newPriceOrSalary.trim().ifBlank { "فني متخصص" },
                                profileImage = newLogoUrl.trim(),
                                coverImage = newCoverUrl.trim(),
                                isVerified = true
                            )
                            viewModel.db.collection("providers").document(newId).set(newProv)
                        } else {
                            val newStore = StoreEntity(
                                id = newId,
                                name = newName.trim(),
                                phone = newPhone.trim(),
                                cityId = newCity.trim(),
                                sectionId = targetSection,
                                logoImage = newLogoUrl.trim(),
                                coverImage = newCoverUrl.trim(),
                                workingHours = newPriceOrSalary.trim(),
                                isVerified = true
                            )
                            viewModel.db.collection("stores").document(newId).set(newStore)
                        }
                        task.addOnSuccessListener {
                            Toast.makeText(context, "✅ تمت إضافة العنصر بنجاح والمزامنة الفورية!", Toast.LENGTH_SHORT).show()
                        }.addOnFailureListener { err ->
                            Toast.makeText(context, "❌ فشل حفظ العنصر: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                        showAddDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("إضافة ومزامنة", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("إلغاء", color = Color.White)
                }
            }
        )
    }
}


@Composable
fun AdminDataManagementScreen(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier
) = AdminDataManagementScreenContent(viewModel, themeColors, modifier)
