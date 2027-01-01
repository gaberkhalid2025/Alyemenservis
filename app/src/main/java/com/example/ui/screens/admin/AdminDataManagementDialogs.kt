package com.example.ui.screens.admin

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.MainViewModel
import com.example.utils.VisualThemePalette

@Composable
internal fun AdminDataManagementEditDialog(
    editingEntity: Any,
    editName: String,
    onEditNameChange: (String) -> Unit,
    editPhone: String,
    onEditPhoneChange: (String) -> Unit,
    editLogoUrl: String,
    onEditLogoUrlChange: (String) -> Unit,
    editCoverUrl: String,
    onEditCoverUrlChange: (String) -> Unit,
    editPriceOrSalary: String,
    onEditPriceOrSalaryChange: (String) -> Unit,
    editServicesOrProducts: String,
    onEditServicesOrProductsChange: (String) -> Unit,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("✏️ تعديل بيانات وصور وأسعار العنصر", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent) },
        text = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = editName,
                    onValueChange = onEditNameChange,
                    label = { Text("الاسم / العنوان") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editPhone,
                    onValueChange = onEditPhoneChange,
                    label = { Text("رقم الهاتف / الشركة") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editLogoUrl,
                    onValueChange = onEditLogoUrlChange,
                    label = { Text("رابط الصورة الشخصية / اللوجو") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editCoverUrl,
                    onValueChange = onEditCoverUrlChange,
                    label = { Text("رابط صورة الغلاف (Cover URL)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editPriceOrSalary,
                    onValueChange = onEditPriceOrSalaryChange,
                    label = { Text("الأسعار / ساعات العمل / الراتب") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = editServicesOrProducts,
                    onValueChange = onEditServicesOrProductsChange,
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
                    val now = System.currentTimeMillis()
                    var bumpCollection = ""
                    val task = when (editingEntity) {
                        is StoreEntity -> {
                            bumpCollection = "stores"
                            viewModel.db.collection("stores").document(editingEntity.id).update(
                                mapOf(
                                    "name" to editName.trim(),
                                    "phone" to editPhone.trim(),
                                    "logoImage" to editLogoUrl.trim(),
                                    "coverImage" to editCoverUrl.trim(),
                                    "workingHours" to editPriceOrSalary.trim(),
                                    "description" to editServicesOrProducts.trim(),
                                    "updatedAt" to now
                                )
                            )
                        }
                        is PropertyEntity -> {
                            val prc = editPriceOrSalary.trim().toDoubleOrNull()
                            if (editPriceOrSalary.isNotBlank() && prc == null) {
                                Toast.makeText(context, "يرجى إدخال سعر رقمي صحيح", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            bumpCollection = "properties"
                            val updatedImages = listOfNotNull(
                                editLogoUrl.trim().ifBlank { null },
                                editCoverUrl.trim().ifBlank { null }
                            )
                            viewModel.db.collection("properties").document(editingEntity.id).update(
                                mapOf(
                                    "title" to editName.trim(),
                                    "phone" to editPhone.trim(),
                                    "price" to (prc ?: editingEntity.price),
                                    "images" to updatedImages,
                                    "description" to editServicesOrProducts.trim(),
                                    "updatedAt" to now
                                )
                            )
                        }
                        is JobEntity -> {
                            bumpCollection = "jobs"
                            viewModel.db.collection("jobs").document(editingEntity.id).update(
                                mapOf(
                                    "title" to editName.trim(),
                                    "companyName" to editPhone.trim(),
                                    "salary" to editPriceOrSalary.trim(),
                                    "description" to editServicesOrProducts.trim(),
                                    "updatedAt" to now
                                )
                            )
                        }
                        is ProviderEntity -> {
                            bumpCollection = "providers"
                            viewModel.db.collection("providers").document(editingEntity.id).update(
                                mapOf(
                                    "name" to editName.trim(),
                                    "phone" to editPhone.trim(),
                                    "profileImage" to editLogoUrl.trim(),
                                    "coverImage" to editCoverUrl.trim(),
                                    "profession" to editPriceOrSalary.trim(),
                                    "area" to editServicesOrProducts.trim(),
                                    "updatedAt" to now
                                )
                            )
                        }
                        else -> null
                    }
                    if (task != null) {
                        task.addOnSuccessListener {
                            if (bumpCollection.isNotBlank()) {
                                com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(viewModel.db, bumpCollection)
                            }
                            Toast.makeText(context, "✅ تم حفظ التعديلات والمزامنة الفورية سحابياً!", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }.addOnFailureListener { err ->
                            Toast.makeText(context, "❌ تعذر حفظ التعديلات: ${err.localizedMessage ?: "خطأ في الصلاحيات أو الشبكة"}", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("حفظ التعديلات", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = Color.White, maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
internal fun AdminDataManagementAddDialog(
    selectedSection: String,
    newName: String,
    onNewNameChange: (String) -> Unit,
    newPhone: String,
    onNewPhoneChange: (String) -> Unit,
    newCity: String,
    onNewCityChange: (String) -> Unit,
    newLogoUrl: String,
    onNewLogoUrlChange: (String) -> Unit,
    newCoverUrl: String,
    onNewCoverUrlChange: (String) -> Unit,
    newPriceOrSalary: String,
    onNewPriceOrSalaryChange: (String) -> Unit,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("➕ إضافة عنصر جديد إلى $selectedSection", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent) },
        text = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = onNewNameChange,
                    label = { Text("الاسم / العنوان") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPhone,
                    onValueChange = onNewPhoneChange,
                    label = { Text("رقم الهاتف للتواصل") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newCity,
                    onValueChange = onNewCityChange,
                    label = { Text("المدينة والمحافظة") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newLogoUrl,
                    onValueChange = onNewLogoUrlChange,
                    label = { Text("رابط الصورة الشخصية / الشعار") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newCoverUrl,
                    onValueChange = onNewCoverUrlChange,
                    label = { Text("رابط صورة الغلاف") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPriceOrSalary,
                    onValueChange = onNewPriceOrSalaryChange,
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
                    val now = System.currentTimeMillis()
                    val bumpCollection = when (selectedSection) {
                        "العقارات" -> "properties"
                        "إعلانات الوظائف" -> "jobs"
                        "الفنيين والمهن" -> "providers"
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
                            isApproved = true,
                            updatedAt = now
                        )
                        viewModel.db.collection("properties").document(newId).set(newProp)
                    } else if (selectedSection == "إعلانات الوظائف") {
                        val newJob = JobEntity(
                            id = newId,
                            title = newName.trim(),
                            companyName = newPhone.trim(),
                            cityId = newCity.trim(),
                            salary = newPriceOrSalary.trim(),
                            isApproved = true,
                            isActive = true,
                            updatedAt = now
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
                            subscriptionStatus = "APPROVED",
                            isVerified = true,
                            isApproved = true,
                            updatedAt = now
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
                            isActive = true,
                            isApproved = true,
                            isVerified = true,
                            updatedAt = now
                        )
                        viewModel.db.collection("stores").document(newId).set(newStore)
                    }
                    task.addOnSuccessListener {
                        com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(viewModel.db, bumpCollection)
                        Toast.makeText(context, "✅ تمت إضافة العنصر بنجاح والمزامنة الفورية!", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }.addOnFailureListener { err ->
                        Toast.makeText(context, "❌ فشل حفظ العنصر: ${err.localizedMessage ?: "خطأ في الصلاحيات أو الشبكة"}", Toast.LENGTH_SHORT).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("إضافة ومزامنة", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = Color.White, maxLines = 1, softWrap = false)
            }
        }
    )
}
