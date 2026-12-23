package com.example.ui.screens.admin

import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.MainViewModel
import com.example.ui.screens.admin.components.AdminSectionEntityCard
import com.example.utils.PermissionGuard
import com.example.utils.VisualThemePalette

@Composable
internal fun AdminDataManagementSectionList(
    selectedSection: String,
    stores: List<StoreEntity>,
    properties: List<PropertyEntity>,
    jobs: List<JobEntity>,
    providers: List<ProviderEntity>,
    adminRoleStr: String,
    supervisorPermissions: List<String>,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onEditStore: (StoreEntity) -> Unit,
    onEditProperty: (PropertyEntity) -> Unit,
    onEditJob: (JobEntity) -> Unit,
    onEditProvider: (ProviderEntity) -> Unit
) {
    val context = LocalContext.current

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
                                onEditStore(store)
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
                                onEditStore(rest)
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
                                onEditStore(med)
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
                                onEditProperty(prop)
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
                                viewModel.db.collection("jobs").document(job.id)
                                    .update(mapOf("isVip" to newRec, "updatedAt" to System.currentTimeMillis()))
                                    .addOnSuccessListener {
                                        com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(viewModel.db, "jobs")
                                        Toast.makeText(context, if (newRec) "⭐ تم تمييز الوظيفة والتوصية بها!" else "تم إلغاء التوصية", Toast.LENGTH_SHORT).show()
                                    }
                                    .addOnFailureListener { err -> Toast.makeText(context, "❌ تعذر تحديث الحالة: ${err.localizedMessage ?: "خطأ"}", Toast.LENGTH_SHORT).show() }
                            } else {
                                Toast.makeText(context, "🔒 ليس لديك صلاحية تمييز الوظائف", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onEdit = {
                            if (PermissionGuard.hasPermission(adminRoleStr, "JOB_EDIT", supervisorPermissions)) {
                                onEditJob(job)
                            } else {
                                Toast.makeText(context, "🔒 ليس لديك صلاحية تعديل الوظائف", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onDelete = {
                            if (PermissionGuard.hasPermission(adminRoleStr, "JOB_DELETE", supervisorPermissions)) {
                                viewModel.db.collection("jobs").document(job.id).delete()
                                    .addOnSuccessListener {
                                        com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(viewModel.db, "jobs", includeFullRefresh = true)
                                        Toast.makeText(context, "🗑️ تم حذف إعلان الوظيفة بنجاح!", Toast.LENGTH_SHORT).show()
                                    }
                                    .addOnFailureListener { err -> Toast.makeText(context, "❌ فشل حذف الوظيفة: ${err.localizedMessage ?: "خطأ"}", Toast.LENGTH_SHORT).show() }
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
                                onEditProvider(prov)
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
