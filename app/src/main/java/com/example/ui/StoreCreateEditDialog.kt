package com.example

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.example.utils.*
import com.example.ui.*

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.*
import com.example.ui.*
import com.example.ui.MainViewModel
import com.example.utils.*
import kotlinx.coroutines.launch

// --------------------------------------------------------
// STORE CREATE/EDIT DIALOG
// --------------------------------------------------------
@Composable
fun StoreCreateEditDialog(
    store: StoreEntity?, // Null if creating
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit,
    sectionId: String = "stores"
) {
    val cities by viewModel.cities.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()
    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserName by viewModel.currentUserName.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var name by remember { mutableStateOf(store?.name ?: "") }
    var description by remember { mutableStateOf(store?.description ?: "") }
    var phone by remember { mutableStateOf(store?.phone ?: currentUserPhone) }
    var neighborhood by remember { mutableStateOf(store?.localNeighborhood ?: "") }
    var selectedCityId by remember { mutableStateOf(store?.cityId ?: cities.firstOrNull()?.id ?: "") }
    val availableCategories = remember(categories, sectionId) {
        val filtered = categories.filter { it.parentId == sectionId && !it.isMainCategory }
        if (filtered.isNotEmpty()) filtered else defaultCategoriesForSection(sectionId)
    }

    var selectedCatId by remember { mutableStateOf(store?.categoryId ?: availableCategories.firstOrNull()?.id ?: "") }
    var workingHours by remember { mutableStateOf(store?.workingHours ?: "9:00 AM - 10:00 PM") }
    
    // Passwords (never pre-fill stored passwordHash)
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    // Admin limit
    var customMaxPhotosInput by remember { mutableStateOf(if (store != null) store.maxImages.toString() else "5") }

    // Cover & Logo Image Pickers
    var logoImageBase64 by remember { mutableStateOf(store?.logoImage ?: "") }
    var coverImageBase64 by remember { mutableStateOf(store?.coverImage ?: "") }

    val logoImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val base64 = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.example.utils.compressAndResizeImageUri(context, uri, 800, 70)
                    }
                    if (base64.isNotEmpty()) {
                        logoImageBase64 = base64
                    }
                } catch (e: Exception) {
                    com.example.utils.SafeLog.warn("StoreCreateEdit", "Logo image pick failed: ${e.message}")
                }
            }
        }
    }

    val coverImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val base64 = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.example.utils.compressAndResizeImageUri(context, uri, 800, 70)
                    }
                    if (base64.isNotEmpty()) {
                        coverImageBase64 = base64
                    }
                } catch (e: Exception) {
                    com.example.utils.SafeLog.warn("StoreCreateEdit", "Cover image pick failed: ${e.message}")
                }
            }
        }
    }

    // PDF files
    var pdfUriText by remember { mutableStateOf(store?.pdfFileUri ?: "") }
    var pdfBase64Text by remember { mutableStateOf(store?.pdfFileBase64 ?: "") }
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val encoded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                            ChatValidationUtils.readStreamBounded(stream, 700_000L)
                        }
                        if (bytes == null) null else android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    }
                    if (encoded == null) {
                        android.widget.Toast.makeText(context, "⚠️ حجم ملف PDF كبير جداً أو تعذرت قراءته (الحد الأقصى 700 كيلوبايت)", android.widget.Toast.LENGTH_LONG).show()
                    } else {
                        pdfUriText = uri.toString()
                        pdfBase64Text = encoded
                    }
                } catch (e: Exception) {
                    android.widget.Toast.makeText(context, "تعذر قراءة الملف المحدد", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Images
    var storePhotosList by remember { mutableStateOf<List<String>>(store?.images ?: emptyList()) }
    
    val currentMaxPhotos = if (store != null && store.maxImages > 0) store.maxImages else settingsState.maxStorePhotos
    val isUnlimited = currentMaxPhotos >= 999

    val storePhotosUriPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            coroutineScope.launch {
                val converted = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        val base64 = com.example.utils.compressAndResizeImageUri(context, uri, 800, 70)
                        if (base64.isNotEmpty()) "data:image/jpeg;base64,$base64" else null
                    }
                }
                val combined = if (isUnlimited) {
                    storePhotosList + converted
                } else {
                    (storePhotosList + converted).take(currentMaxPhotos)
                }
                storePhotosList = combined
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.background),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .heightIn(max = 650.dp)
                .border(2.dp, themeColors.accent, RoundedCornerShape(16.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (store == null) "🏪 تسجيل وإضافة متجر جديد" else "🏪 تعديل بيانات المتجر",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.accent
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.Red)
                    }
                }

                // Show Admin Terms
                Card(
                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = settingsState.storesRegistrationTerms,
                        fontSize = 10.sp,
                        color = themeColors.accent,
                        modifier = Modifier.padding(8.dp),
                        lineHeight = 14.sp
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم المتجر التجاري", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth().testTag("store_name_field"),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary
                    )
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف السلع والخدمات المعروضة بالتفصيل", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth().height(100.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary
                    )
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم هاتف المالك للتواصل (مثال: 777123456)", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary
                    )
                )

                OutlinedTextField(
                    value = neighborhood,
                    onValueChange = { neighborhood = it },
                    label = { Text("الحي السكني أو الشارع الرئيسي", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary
                    )
                )

                OutlinedTextField(
                    value = workingHours,
                    onValueChange = { workingHours = it },
                    label = { Text("ساعات العمل اليومية (مثال: 8:00 ص - 10:00 م)", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary
                    )
                )

                // Passwords with confirmation
                Text(
                    if (store == null) "🔑 كلمة المرور لحساب المالك والمشرف:" else "🔑 تغيير كلمة المرور (اختياري):",
                    fontSize = 11.sp,
                    color = themeColors.textSecondary
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = {
                        Text(
                            if (store == null) "كلمة المرور الخاصة بك" else "كلمة مرور جديدة (اتركها فارغة للإبقاء على الحالية)",
                            fontSize = 11.sp
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary
                    )
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("تأكيد كلمة المرور الخاصة بك", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary
                    )
                )

                // Forgot Password link
                if (store != null || phone.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            if (password.isNotBlank() && !SecureHasher.isHashFormat(password)) {
                                viewModel.requestPasswordRecoveryForStore(name.ifEmpty { "المتجر" }, phone, password)
                            } else {
                                android.widget.Toast.makeText(context, "الرجاء إدخال كلمة مرور جديدة أولاً لإرسال طلب استعادتها", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("🔑 نسيت كلمة المرور؟ أرسل طلب للأدمن لاسترجاعها فوراً", fontSize = 9.sp, color = Color.Red, fontWeight = FontWeight.Bold)
                    }
                }

                // Dropdowns
                Text("المحافظة اليمنية:", fontSize = 11.sp, color = themeColors.textSecondary)
                Box {
                    var expanded by remember { mutableStateOf(false) }
                    val currentCityName = cities.find { it.id == selectedCityId }?.nameAr ?: "اختر المحافظة"
                    Button(
                        onClick = { expanded = true },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(currentCityName, color = Color.White)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        cities.forEach { city ->
                            DropdownMenuItem(
                                text = { Text(city.nameAr) },
                                onClick = { selectedCityId = city.id; expanded = false }
                            )
                        }
                    }
                }

                Text("فئة الأنشطة التجارية:", fontSize = 11.sp, color = themeColors.textSecondary)
                Box {
                    var expanded by remember { mutableStateOf(false) }
                    val currentCatName = availableCategories.find { it.id == selectedCatId }?.name ?: "اختر الفئة"
                    Button(
                        onClick = { expanded = true },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(currentCatName, color = Color.White)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        availableCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text("${cat.icon} ${cat.name}") },
                                onClick = { selectedCatId = cat.id; expanded = false }
                            )
                        }
                    }
                }

                StoreGalleryAndMediaSection(
                    showStoresPhotosOption = settingsState.showStoresPhotosOption,
                    isUnlimited = isUnlimited,
                    currentMaxPhotos = currentMaxPhotos,
                    storePhotosList = storePhotosList,
                    onRemovePhoto = { index ->
                        storePhotosList = storePhotosList.filterIndexed { idx, _ -> idx != index }
                    },
                    onAddPhotosClick = {
                        storePhotosUriPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    adminRole = adminRole,
                    customMaxPhotosInput = customMaxPhotosInput,
                    onCustomMaxPhotosChange = { customMaxPhotosInput = it },
                    logoImageBase64 = logoImageBase64,
                    onPickLogoClick = {
                        logoImagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    coverImageBase64 = coverImageBase64,
                    onPickCoverClick = {
                        coverImagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    pdfUriText = pdfUriText,
                    onPickPdfClick = { pdfPickerLauncher.launch("application/pdf") },
                    themeColors = themeColors
                )

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        if (name.trim().isEmpty()) {
                            android.widget.Toast.makeText(context, "❌ يرجى إدخال اسم المتجر/المحل التجاري أولاً!", android.widget.Toast.LENGTH_LONG).show()
                            return@Button
                        }
                        if (phone.trim().isEmpty()) {
                            android.widget.Toast.makeText(context, "❌ يرجى إدخال رقم هاتف للتواصل!", android.widget.Toast.LENGTH_LONG).show()
                            return@Button
                        }
                        val cleanPhone = phone.trim().replace(" ", "").replace("+", "")
                        val isValidYemeniPhone = cleanPhone.length == 9 && (
                            cleanPhone.startsWith("77") || 
                            cleanPhone.startsWith("73") || 
                            cleanPhone.startsWith("71") || 
                            cleanPhone.startsWith("70") || 
                            cleanPhone.startsWith("78")
                        )
                        if (!isValidYemeniPhone) {
                            android.widget.Toast.makeText(context, "❌ رقم الهاتف المدخل غير صحيح! يجب أن يبدأ بـ (77، 73، 71، 70، 78) ويتكون من 9 أرقام.", android.widget.Toast.LENGTH_LONG).show()
                            return@Button
                        }
                        if (!AdminSecurityManager.isStaffRole(adminRole) && neighborhood.trim().isEmpty()) {
                            android.widget.Toast.makeText(context, "❌ يرجى تحديد الحي أو الحارة السكنية لتسهيل الوصول!", android.widget.Toast.LENGTH_LONG).show()
                            return@Button
                        }
                        if (store == null && password.trim().isEmpty()) {
                            android.widget.Toast.makeText(context, "❌ يرجى تعيين كلمة مرور لحماية متجرك وإمكانية تعديله مستقبلاً!", android.widget.Toast.LENGTH_LONG).show()
                            return@Button
                        }
                        if (password.isNotEmpty() && password != confirmPassword) {
                            android.widget.Toast.makeText(context, "❌ كلمتا المرور غير متطابقتين!", android.widget.Toast.LENGTH_LONG).show()
                            return@Button
                        }
                        val resolvedPasswordInput = if (password.isNotBlank()) password else (store?.passwordHash ?: "")
                        val baseStore = store ?: StoreEntity(
                            ownerId = currentUserId,
                            ownerName = currentUserName.ifEmpty { "تاجر يمني" },
                            isActive = AdminSecurityManager.isStaffRole(adminRole),
                            isApproved = AdminSecurityManager.isStaffRole(adminRole)
                        )
                        val newStore = baseStore.copy(
                            id = store?.id ?: "",
                            sectionId = store?.sectionId ?: sectionId,
                            name = name,
                            description = description,
                            ownerId = baseStore.ownerId.ifBlank { currentUserId },
                            ownerName = baseStore.ownerName.ifBlank { currentUserName.ifEmpty { "تاجر يمني" } },
                            phone = phone,
                            categoryId = selectedCatId,
                            cityId = selectedCityId,
                            localNeighborhood = neighborhood.ifEmpty { "إدارة التطبيق" },
                            workingHours = workingHours,
                            logoImage = logoImageBase64,
                            coverImage = coverImageBase64,
                            isActive = if (AdminSecurityManager.isStaffRole(adminRole)) true else (store?.isActive ?: false),
                            isApproved = if (AdminSecurityManager.isStaffRole(adminRole)) true else (store?.isApproved ?: false),
                            passwordHash = resolvedPasswordInput,
                            maxImages = customMaxPhotosInput.toIntOrNull() ?: (store?.maxImages ?: 5),
                            pdfFileUri = pdfUriText,
                            pdfFileBase64 = pdfBase64Text,
                            pdfStatus = if (pdfBase64Text.isNotEmpty()) (store?.pdfStatus ?: "PENDING") else baseStore.pdfStatus,
                            images = storePhotosList
                        )
                        viewModel.saveStore(newStore)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("إرسال الطلب للمراجعة والتحقق", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
