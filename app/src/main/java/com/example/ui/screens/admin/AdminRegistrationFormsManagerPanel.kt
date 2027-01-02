@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.ui.screens.admin

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import com.example.ui.MainViewModel
import com.example.utils.PermissionGuard
import com.example.utils.RoleManager
import com.example.utils.VisualThemePalette

fun LazyListScope.adminRegistrationFormsManagerPanel(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    item {
        val adminRoleStr by viewModel.adminRole.collectAsStateWithLifecycle()
        val supervisorPermissions by viewModel.authViewModel.currentSupervisorPermissions.collectAsStateWithLifecycle()
        if (!PermissionGuard.hasPermission(
                role = RoleManager.fromRoleString(adminRoleStr),
                permission = PermissionGuard.PERMISSION_REG_FORMS,
                supervisorGrantedPermissions = supervisorPermissions
            )
        ) {
            PermissionGuard.UnauthorizedView()
            return@item
        }

        val canEditTerms = PermissionGuard.canPerformAction(adminRoleStr, "FORM", "TERMS_EDIT", supervisorPermissions)
        val canAddField = PermissionGuard.canPerformAction(adminRoleStr, "FORM", "ADD_CUSTOM_FIELD", supervisorPermissions)
        val canSaveSync = PermissionGuard.canPerformAction(adminRoleStr, "FORM", "SAVE_SYNC", supervisorPermissions)

        val context = LocalContext.current

        var targetRegSection by remember { mutableStateOf("SERVICES") }
        var customFieldTitle by remember { mutableStateOf("") }
        var customFieldType by remember { mutableStateOf("TEXT") } // TEXT, PHONE, IMAGE, DROPDOWN
        var newTermText by remember { mutableStateOf("") }

        var registrationTermsMap by remember {
            mutableStateOf(
                mapOf(
                    "SERVICES" to listOf(
                        "الالتزام بالمواعيد المحددة مع العملاء والدقة في العمل",
                        "تقديم أسعار عادلة ومطابقة لما تم الاتفاق عليه",
                        "توفر المؤهل المهني أو الخبرة الكافية في التخصص",
                        "الحفاظ على خصوصية العميل وحسن التعامل والأمانة"
                    ),
                    "STORES" to listOf(
                        "صحة ودقة أسعار السلع والمنتجات المعروضة",
                        "الالتزام بسياسة الاستبدال والاسترجاع القانونية",
                        "تقديم عنوان دقيق ورقم هاتف نشط للتواصل"
                    ),
                    "RESTAURANTS" to listOf(
                        "الالتزام التام بمعايير النظافة والجودة الغذائية",
                        "تحديث قائمة الأسعار والوجبات المتاحة أولاً بأول",
                        "سرعة الاستجابة لطلبات التوصيل والحجوزات"
                    ),
                    "MEDICAL" to listOf(
                        "توفر التراخيص الطبية والمزاولة الرسمية المعتمدة",
                        "الالتزام بأوقات الكشف والمواعيد المحجوزة بدقة",
                        "توفير بيئة صحية وآمنة للمرضى والمراجعين"
                    ),
                    "PROPERTIES" to listOf(
                        "صحة بيانات الملكية وتفاصيل العقارات المعروضة",
                        "الشفافية في العمولات والأسعار دون مبالغة",
                        "تحديد الموقع الدقيق والمساحة بوضوح تام"
                    ),
                    "JOBS" to listOf(
                        "جدية العرض الوظيفي ومصداقية الرواتب المحددة",
                        "عدم طلب أي مبالغ مالية مسبقة من المتقدمين",
                        "توضيح متطبات الوظيفة وشروطها بكل شفافية"
                    )
                )
            )
        }

        var customFieldsMap by remember {
            mutableStateOf<Map<String, List<Map<String, String>>>>(emptyMap())
        }

        LaunchedEffect(Unit) {
            viewModel.db.collection("settings").document("registration_forms").get()
                .addOnSuccessListener { doc ->
                    if (doc != null && doc.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val rawTerms = doc.get("terms") as? Map<String, List<String>>
                        if (rawTerms != null) {
                            registrationTermsMap = registrationTermsMap.toMutableMap().apply {
                                rawTerms.forEach { (k, v) -> put(k, v) }
                            }
                        }
                        @Suppress("UNCHECKED_CAST")
                        val rawFields = doc.get("customFields") as? Map<String, List<Map<String, Any>>>
                        if (rawFields != null) {
                            customFieldsMap = rawFields.mapValues { (_, list) ->
                                list.map { entry ->
                                    mapOf(
                                        "title" to (entry["title"]?.toString().orEmpty()),
                                        "type" to (entry["type"]?.toString() ?: "TEXT")
                                    )
                                }.filter { it["title"].orEmpty().isNotBlank() }
                            }
                        }
                    }
                }
        }

        fun persistRegistrationForms(
            updatedTerms: Map<String, List<String>> = registrationTermsMap,
            updatedFields: Map<String, List<Map<String, String>>> = customFieldsMap,
            successMessage: String
        ) {
            val payload = mapOf(
                "terms" to updatedTerms,
                "customFields" to updatedFields,
                "updatedAt" to System.currentTimeMillis()
            )
            viewModel.db.collection("settings").document("registration_forms").set(payload)
                .addOnSuccessListener {
                    Toast.makeText(context, successMessage, Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener { err ->
                    Toast.makeText(context, "فشل المزامنة السحابية: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF78350F).copy(alpha = 0.25f)),
            border = BorderStroke(1.dp, Color(0xFFF59E0B)),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Text(
                text = "⚠️ ملاحظة: شروط التسجيل والحقول المخصصة تُحفظ حالياً كمسودة فقط ولم تُربط بعد بنماذج التسجيل الفعلية.",
                fontSize = 11.5.sp,
                color = Color(0xFFFCD34D),
                modifier = Modifier.padding(10.dp)
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("📋 تخصيص استمارات التسجيل وشروط الانضمام الشاملة", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                Text("إدارة وتعديل وحذف وإضافة شروط التسجيل والحقول المخصصة لكل قسم مع المزامنة الفورية:", fontSize = 11.sp, color = themeColors.textSecondary)

                Text("اختر القسم المستهدف:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("SERVICES" to "🔧 الفنيين", "STORES" to "🏪 المتاجر", "RESTAURANTS" to "🍔 المطاعم", "MEDICAL" to "🏥 الطب", "PROPERTIES" to "🏠 العقارات", "JOBS" to "💼 الوظائف")) { (sec, label) ->
                        FilterChip(
                            selected = targetRegSection == sec,
                            onClick = { targetRegSection = sec },
                            label = { Text(label, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = themeColors.accent, selectedLabelColor = Color.Black)
                        )
                    }
                }

                // Terms & Conditions Management Section
                HorizontalDivider(color = themeColors.accent.copy(alpha = 0.3f))
                Text("📜 شروط وقوانين التسجيل الحالية لقسم ($targetRegSection):", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)

                val currentTerms = registrationTermsMap[targetRegSection].orEmpty()
                if (currentTerms.isEmpty()) {
                    Text("لا توجد شروط حالياً لهذا القسم. يمكنك إضافة شروط أدناه.", fontSize = 10.sp, color = Color.Gray)
                } else {
                    currentTerms.forEachIndexed { index, term ->
                        var termDraft by remember(targetRegSection, index, term) { mutableStateOf(term) }
                        var isEditingThisTerm by remember(targetRegSection, index) { mutableStateOf(false) }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (isEditingThisTerm) {
                                    OutlinedTextField(
                                        value = termDraft,
                                        onValueChange = { termDraft = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                if (!canEditTerms || !canSaveSync) {
                                                    Toast.makeText(context, "ليس لديك صلاحية تعديل وحفظ الشروط", Toast.LENGTH_SHORT).show()
                                                    return@Button
                                                }
                                                val updatedList = currentTerms.toMutableList()
                                                updatedList[index] = termDraft.trim()
                                                val updatedMap = registrationTermsMap.toMutableMap().apply { put(targetRegSection, updatedList) }
                                                registrationTermsMap = updatedMap
                                                isEditingThisTerm = false
                                                persistRegistrationForms(
                                                    updatedTerms = updatedMap,
                                                    successMessage = "✅ تم حفظ التعديل ومزامنته سحابياً!"
                                                )
                                            },
                                            enabled = canEditTerms && canSaveSync,
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("💾 حفظ", fontSize = 11.sp, color = Color.White)
                                        }
                                        OutlinedButton(
                                            onClick = { isEditingThisTerm = false },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("إلغاء", fontSize = 11.sp, color = Color.White, maxLines = 1, softWrap = false)
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${index + 1}. $term", fontSize = 11.sp, color = Color.White, modifier = Modifier.weight(1f))
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            IconButton(
                                                onClick = {
                                                    if (canEditTerms) isEditingThisTerm = true
                                                    else Toast.makeText(context, "ليس لديك صلاحية تعديل الشروط", Toast.LENGTH_SHORT).show()
                                                },
                                                enabled = canEditTerms,
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Text("✏️", fontSize = 14.sp)
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (!canEditTerms || !canSaveSync) {
                                                        Toast.makeText(context, "ليس لديك صلاحية حذف الشروط", Toast.LENGTH_SHORT).show()
                                                        return@IconButton
                                                    }
                                                    val updatedList = currentTerms.toMutableList()
                                                    updatedList.removeAt(index)
                                                    val updatedMap = registrationTermsMap.toMutableMap().apply { put(targetRegSection, updatedList) }
                                                    registrationTermsMap = updatedMap
                                                    persistRegistrationForms(
                                                        updatedTerms = updatedMap,
                                                        successMessage = "🗑️ تم حذف الشرط ومزامنته!"
                                                    )
                                                },
                                                enabled = canEditTerms && canSaveSync,
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Text("🗑️", fontSize = 14.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Add New Term
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newTermText,
                        onValueChange = { newTermText = it },
                        enabled = canEditTerms,
                        label = { Text("إضافة شرط جديد لهذا القسم...") },
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )
                    Button(
                        onClick = {
                            if (!canEditTerms || !canSaveSync) {
                                Toast.makeText(context, "ليس لديك صلاحية إضافة شروط جديدة", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (newTermText.isNotBlank()) {
                                val updatedList = currentTerms.toMutableList().apply { add(newTermText.trim()) }
                                val updatedMap = registrationTermsMap.toMutableMap().apply { put(targetRegSection, updatedList) }
                                registrationTermsMap = updatedMap
                                newTermText = ""
                                persistRegistrationForms(
                                    updatedTerms = updatedMap,
                                    successMessage = "✅ تمت إضافة ومزامنة الشرط بنجاح!"
                                )
                            }
                        },
                        enabled = canEditTerms && canSaveSync,
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 52.dp)
                    ) {
                        Text("➕ إضافة", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }

                // Custom Fields Section
                HorizontalDivider(color = themeColors.accent.copy(alpha = 0.3f))
                Text("➕ الحقول المخصصة لاستمارة ($targetRegSection):", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)

                val currentCustomFields = customFieldsMap[targetRegSection].orEmpty()
                if (currentCustomFields.isNotEmpty()) {
                    currentCustomFields.forEachIndexed { idx, field ->
                        val fTitle = field["title"].orEmpty()
                        val fType = field["type"] ?: "TEXT"
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.35f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(fTitle, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text("النوع: $fType", fontSize = 10.sp, color = themeColors.textSecondary)
                                }
                                IconButton(
                                    onClick = {
                                        if (!canAddField || !canSaveSync) {
                                            Toast.makeText(context, "ليس لديك صلاحية حذف الحقول", Toast.LENGTH_SHORT).show()
                                            return@IconButton
                                        }
                                        val updatedFieldsList = currentCustomFields.toMutableList().apply { removeAt(idx) }
                                        val updatedFieldsMap = customFieldsMap.toMutableMap().apply { put(targetRegSection, updatedFieldsList) }
                                        customFieldsMap = updatedFieldsMap
                                        persistRegistrationForms(
                                            updatedFields = updatedFieldsMap,
                                            successMessage = "🗑️ تم حذف الحقل '$fTitle'"
                                        )
                                    },
                                    enabled = canAddField && canSaveSync,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "حذف الحقل", tint = Color(0xFFEF4444))
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = customFieldTitle,
                    onValueChange = { customFieldTitle = it },
                    enabled = canAddField,
                    label = { Text("عنوان الحقل الجديد الإضافي (مثال: رقم الرخصة المهنية، ساعات العمل)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                Text("نوع الحقل:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("TEXT" to "نص 📝", "PHONE" to "رقم هاتف 📞", "IMAGE" to "صورة / مستند 📷", "DROPDOWN" to "قائمة منسدلة 🔽").forEach { (t, lbl) ->
                        FilterChip(
                            selected = customFieldType == t,
                            enabled = canAddField,
                            onClick = { customFieldType = t },
                            label = { Text(lbl, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = themeColors.accent, selectedLabelColor = Color.Black)
                        )
                    }
                }

                Button(
                    onClick = {
                        if (!canAddField || !canSaveSync) {
                            Toast.makeText(context, "ليس لديك صلاحية إضافة وحفظ حقول الاستمارة", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val trimmedTitle = customFieldTitle.trim()
                        if (trimmedTitle.isNotBlank()) {
                            val updatedFieldsList = currentCustomFields.toMutableList().apply {
                                add(mapOf("title" to trimmedTitle, "type" to customFieldType))
                            }
                            val updatedFieldsMap = customFieldsMap.toMutableMap().apply { put(targetRegSection, updatedFieldsList) }
                            customFieldsMap = updatedFieldsMap
                            customFieldTitle = ""
                            persistRegistrationForms(
                                updatedFields = updatedFieldsMap,
                                successMessage = "✅ تم حفظ الحقل '$trimmedTitle' في Firestore لقسم $targetRegSection!"
                            )
                        } else {
                            Toast.makeText(context, "⚠️ يرجى إدخال عنوان الحقل", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = canAddField && canSaveSync,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("إضافة وحفظ الحقل بالاستمارة فورياً 📋", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
