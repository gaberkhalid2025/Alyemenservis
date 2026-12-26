@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens.register.forms

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.YemenCities
import com.example.ui.isEnglish
import com.example.ui.localizeCityName
import com.example.ui.tr
import com.example.ui.trText
import com.example.utils.VisualThemePalette

/**
 * 📝 UnifiedRegistrationForm - استمارة التسجيل الموحدة والمخصصة بالكامل لكل فئة من الفئات الـ 8
 * مطابقة 100% لكافة الحقول والشروط المطلوبة وبدون أي حقل بريد إلكتروني.
 */
@Composable
fun UnifiedRegistrationForm(
    role: String,
    themeColors: VisualThemePalette,
    submissionResetSignal: Int = 0,
    externalError: String? = null,
    onRegistrationSuccess: (Map<String, String>) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val isEn = isEnglish()
    val normalizedRole = role.uppercase()

    // الحقول الأساسية المشتركة
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("صنعاء") }
    var address by remember { mutableStateOf("") }

    // 📍 الموقع الجغرافي والإحداثيات
    var gpsCoords by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf(15.3694) }
    var longitude by remember { mutableStateOf(44.1910) }
    var isLocating by remember { mutableStateOf(false) }
    var locationDetected by remember { mutableStateOf(false) }
    var locationErrorText by remember { mutableStateOf<String?>(null) }

    var showMapPicker by remember { mutableStateOf(false) }
    var showManualCoords by remember { mutableStateOf(false) }

    fun applyPickedCoordinates(lat: Double, lng: Double, summary: String = "") {
        latitude = lat
        longitude = lng
        gpsCoords = "${String.format(java.util.Locale.US, "%.5f", lat)},${String.format(java.util.Locale.US, "%.5f", lng)}"
        locationDetected = true
        locationErrorText = null
        if (summary.isNotBlank() && address.isBlank()) {
            address = summary
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun fetchDeviceLocation() {
        isLocating = true
        locationErrorText = null
        try {
            val locationManager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager
            if (locationManager == null) {
                locationErrorText = trText("خدمة الموقع غير متاحة في هذا الجهاز — حدد موقعك من الخريطة", "Location service unavailable — pick your location on the map", isEn)
                isLocating = false
                return
            }
            var bestLoc: android.location.Location? = null
            val providers = locationManager.getProviders(true)
            for (p in providers) {
                val l = locationManager.getLastKnownLocation(p) ?: continue
                if (bestLoc == null || l.accuracy < bestLoc.accuracy) {
                    bestLoc = l
                }
            }
            val nowMs = System.currentTimeMillis()
            if (bestLoc != null && (nowMs - bestLoc.time) <= 10 * 60 * 1000L) {
                applyPickedCoordinates(bestLoc.latitude, bestLoc.longitude)
                isLocating = false
                return
            }
            val activeProvider = when {
                locationManager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ->
                    android.location.LocationManager.GPS_PROVIDER
                locationManager.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER) ->
                    android.location.LocationManager.NETWORK_PROVIDER
                else -> null
            }
            if (activeProvider != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                locationManager.getCurrentLocation(
                    activeProvider,
                    null,
                    context.mainExecutor
                ) { fresh ->
                    isLocating = false
                    if (fresh != null) {
                        applyPickedCoordinates(fresh.latitude, fresh.longitude)
                    } else if (bestLoc != null) {
                        applyPickedCoordinates(bestLoc.latitude, bestLoc.longitude)
                        locationErrorText = trText("تم استخدام آخر موقع معروف — يمكنك تعديله من الخريطة", "Using last known location — you can adjust it on the map", isEn)
                    } else {
                        locationErrorText = trText("تعذر التقاط إشارة GPS حالياً — يرجى التحديد من الخريطة أو إدخال الإحداثيات", "Could not get GPS signal — please pick on the map or enter coordinates", isEn)
                    }
                }
            } else if (bestLoc != null) {
                applyPickedCoordinates(bestLoc.latitude, bestLoc.longitude)
                locationErrorText = trText("تم استخدام آخر موقع محفوظ — يُنصح بتأكيده عبر الخريطة", "Using last saved location — please confirm on the map", isEn)
                isLocating = false
            } else {
                isLocating = false
                locationErrorText = trText("لم تتوفر إشارة GPS بعد — استخدم زر الخريطة لتحديد موقعك بدقة", "No GPS signal yet — use the map button to pin your location", isEn)
            }
        } catch (e: Exception) {
            isLocating = false
            locationErrorText = trText("تعذر جلب الموقع: ${e.message}", "Failed to get location: ${e.message}", isEn)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fine = permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fine || coarse) {
            fetchDeviceLocation()
        } else {
            isLocating = false
            locationErrorText = trText("يرجى منح إذن الموقع لتحديد إحداثياتك بدقة على الخريطة", "Please grant location permission to pin your coordinates", isEn)
        }
    }

    // حقول إضافية مخصصة حسب الفئة
    var specialization by remember { mutableStateOf("") } // المهنة / التخصص / نوع النشاط / التخصصات
    var experienceYears by remember { mutableStateOf("") } // سنوات الخبرة
    var entityName by remember { mutableStateOf("") } // اسم المتجر / المطعم / المركز / المكتب / الشركة
    var workingHours by remember { mutableStateOf("") } // ساعات العمل
    var notesOrDescription by remember { mutableStateOf("") } // نبذة / وصف
    var extraOption1 by remember { mutableStateOf(false) } // هل يوفر توصيل؟ / هل يوفر طوارئ؟
    var cvUrlOrQualification by remember { mutableStateOf("") } // المؤهل العلمي أو رابط السيرة الذاتية

    // الصور والشعارات (اختيارية)
    var imageUri by remember { mutableStateOf("") }
    var idCardUri by remember { mutableStateOf("") }

    // التحكم في إظهار كلمات المرور
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var agreedToTerms by remember { mutableStateOf(false) }

    // حالات التنبيه والأخطاء
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    LaunchedEffect(submissionResetSignal) {
        if (submissionResetSignal > 0) {
            isSubmitting = false
            if (!externalError.isNullOrBlank()) {
                errorMessage = externalError
            }
        }
    }

    LaunchedEffect(isSubmitting) {
        if (isSubmitting) {
            kotlinx.coroutines.delay(45_000L)
            isSubmitting = false
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) imageUri = uri.toString()
    }

    val idCardPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) idCardUri = uri.toString()
    }

    val cities = YemenCities.MAIN_CITIES
    var expandedCity by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 🎯 رأس الاستمارة
            val headerTitle = when (normalizedRole) {
                "CLIENT" -> tr("استمارة تسجيل العميل (مستخدم عادي)", "Customer Registration Form")
                "PROVIDER", "TECHNICIAN" -> tr("استمارة انضمام الفني / مقدم الخدمة", "Technician / Service Provider Form")
                "JOB_SEEKER" -> tr("استمارة المتقدم للوظائف (باحث عن عمل)", "Job Seeker Registration Form")
                "STORE" -> tr("استمارة انضمام المتجر / المحل", "Store / Shop Registration Form")
                "MALL" -> tr("استمارة انضمام مول / مركز تجاري", "Mall / Shopping Center Form")
                "RESTAURANT" -> tr("استمارة انضمام المطعم / الكافيه", "Restaurant / Cafe Form")
                "MEDICAL" -> tr("استمارة انضمام المركز الطبي / الصيدلية", "Medical Center / Pharmacy Form")
                "PROPERTY" -> tr("استمارة انضمام المكتب العقاري / العقارات", "Real Estate Office Form")
                "JOB", "JOB_POSTER" -> tr("استمارة تسجيل معلن الوظائف (شركة / منشأة)", "Employer / Job Poster Form")
                else -> tr("استمارة التسجيل والانضمام", "Registration Form")
            }

            Text(
                text = headerTitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = themeColors.accent
            )

            Text(
                text = tr("جميع الحقول بعلامة (*) إجبارية وسيتم مراجعتها من قِبل الإدارة.", "All fields marked (*) are required and will be reviewed by admins."),
                fontSize = 11.sp,
                color = themeColors.textSecondary
            )

            HorizontalDivider(color = themeColors.border.copy(alpha = 0.35f), thickness = 1.dp)

            if (errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFEF4444).copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, Color(0xFFEF4444)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "⚠️ $errorMessage",
                        color = Color(0xFFEF4444),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // 📸 مربع تحميل الشعار أو الصورة (إذا كانت مدعومة لهذه الفئة)
            if (normalizedRole in listOf("PROVIDER", "TECHNICIAN", "STORE", "MALL", "RESTAURANT", "MEDICAL", "PROPERTY", "JOB", "JOB_POSTER")) {
                val photoLabel = when (normalizedRole) {
                    "PROVIDER", "TECHNICIAN" -> tr("الصورة الشخصية (اختياري)", "Profile Photo (optional)")
                    "STORE" -> tr("شعار المتجر (اختياري)", "Store Logo (optional)")
                    "MALL" -> tr("شعار المول التجاري (اختياري)", "Mall Logo (optional)")
                    "RESTAURANT" -> tr("شعار المطعم (اختياري)", "Restaurant Logo (optional)")
                    "MEDICAL" -> tr("شعار المركز / الصيدلية (اختياري)", "Center / Pharmacy Logo (optional)")
                    "PROPERTY" -> tr("شعار المكتب العقاري (اختياري)", "Office Logo (optional)")
                    "JOB", "JOB_POSTER" -> tr("شعار الشركة (اختياري)", "Company Logo (optional)")
                    else -> tr("صورة الحساب / الشعار (اختياري)", "Account Photo / Logo (optional)")
                }

                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = themeColors.secondary),
                    border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (imageUri.isNotBlank()) {
                                AsyncImage(
                                    model = Uri.parse(imageUri),
                                    contentDescription = photoLabel,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = themeColors.accent.copy(alpha = 0.2f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.AddAPhoto, contentDescription = null, tint = themeColors.accent)
                                    }
                                }
                            }
                            Column {
                                Text(photoLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                                Text(if (imageUri.isNotBlank()) tr("تم اختيار الصورة بنجاح ✅", "Photo selected ✅") else tr("انقر للاختيار من المعرض", "Tap to pick from gallery"), fontSize = 10.sp, color = themeColors.textSecondary)
                            }
                        }
                        Button(
                            onClick = { imagePickerLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent, contentColor = themeColors.scheme.onTertiary),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(if (imageUri.isNotBlank()) tr("تغيير 🔄", "Change 🔄") else tr("اختيار 📷", "Choose 📷"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 1️⃣ حقل الاسم الأساسي
            val nameFieldLabel = when (normalizedRole) {
                "STORE", "MALL", "RESTAURANT", "PROPERTY" -> tr("الاسم الثلاثي للمالك *", "Owner Full Name *")
                "MEDICAL" -> tr("الاسم الثلاثي للمدير *", "Director Full Name *")
                "JOB", "JOB_POSTER" -> tr("الاسم الثلاثي للمسؤول *", "Contact Person Name *")
                else -> tr("الاسم الثلاثي *", "Full Name *")
            }
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text(nameFieldLabel, fontSize = 12.sp) },
                placeholder = { Text(tr("مثال: محمد علي الأحمدي", "e.g. Mohammed Ali Al-Ahmadi"), fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 2️⃣ حقل اسم المنشأة / المتجر / المركز / الشركة (للفئات التجارية)
            if (normalizedRole in listOf("STORE", "MALL", "RESTAURANT", "MEDICAL", "PROPERTY", "JOB", "JOB_POSTER")) {
                val entityLabel = when (normalizedRole) {
                    "STORE" -> tr("اسم المتجر *", "Store Name *")
                    "MALL" -> tr("اسم المول / المركز التجاري *", "Mall / Center Name *")
                    "RESTAURANT" -> tr("اسم المطعم / الكافيه *", "Restaurant / Cafe Name *")
                    "MEDICAL" -> tr("اسم المركز / الصيدلية *", "Medical Center / Pharmacy Name *")
                    "PROPERTY" -> tr("اسم المكتب العقاري *", "Real Estate Office Name *")
                    "JOB", "JOB_POSTER" -> tr("اسم الشركة *", "Company Name *")
                    else -> tr("اسم المنشأة *", "Business Name *")
                }
                OutlinedTextField(
                    value = entityName,
                    onValueChange = { entityName = it },
                    label = { Text(entityLabel, fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 3️⃣ حقل رقم الهاتف
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(tr("رقم الهاتف *", "Phone Number *"), fontSize = 12.sp) },
                placeholder = { Text(tr("77XXXXXXX أو 73XXXXXXX (9 أرقام)", "77XXXXXXX or 73XXXXXXX (9 digits)"), fontSize = 11.sp) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 4️⃣ حقل كلمة المرور
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(tr("كلمة المرور *", "Password *"), fontSize = 12.sp) },
                placeholder = { Text(tr("7 خانات على الأقل (حروف وأرقام)", "Min 7 chars (letters & digits)"), fontSize = 11.sp) },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = if (passwordVisible) tr("إخفاء كلمة المرور", "Hide password") else tr("إظهار كلمة المرور", "Show password"),
                            tint = themeColors.accent
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 5️⃣ حقل تأكيد كلمة المرور
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = { Text(tr("تأكيد كلمة المرور *", "Confirm Password *"), fontSize = 12.sp) },
                placeholder = { Text(tr("إعادة كتابة كلمة المرور", "Re-enter password"), fontSize = 11.sp) },
                visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                        Icon(
                            imageVector = if (confirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = if (confirmPasswordVisible) tr("إخفاء تأكيد كلمة المرور", "Hide confirm password") else tr("إظهار تأكيد كلمة المرور", "Show confirm password"),
                            tint = themeColors.accent
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 6️⃣ حقل التخصص / النشاط / المجال
            if (normalizedRole in listOf("PROVIDER", "TECHNICIAN", "JOB_SEEKER", "STORE", "MALL", "RESTAURANT", "MEDICAL", "PROPERTY", "JOB", "JOB_POSTER")) {
                val specLabel = when (normalizedRole) {
                    "PROVIDER", "TECHNICIAN" -> tr("المهنة والتخصص *", "Profession & Specialty *")
                    "JOB_SEEKER" -> tr("المجال المطلوب *", "Desired Field *")
                    "STORE" -> tr("نوع النشاط *", "Business Type *")
                    "MALL" -> tr("تصنيف المركز التجاري *", "Mall Category *")
                    "RESTAURANT" -> tr("نوع المأكولات *", "Cuisine Type *")
                    "MEDICAL" -> tr("التخصصات الطبيّة *", "Medical Specialties *")
                    "PROPERTY" -> tr("أنواع العقارات *", "Property Types *")
                    "JOB", "JOB_POSTER" -> tr("مجال الشركة *", "Company Sector *")
                    else -> tr("التخصص والنشاط *", "Specialty / Activity *")
                }
                val specPlaceholder = when (normalizedRole) {
                    "PROVIDER", "TECHNICIAN" -> tr("مثال: كهربائي منازل، سباك", "e.g. Electrician, Plumber")
                    "JOB_SEEKER" -> tr("مثال: محاسبة، تسويق، إدارة", "e.g. Accounting, Marketing")
                    "STORE" -> tr("مثال: إلكترونيات، مواد غذائية", "e.g. Electronics, Groceries")
                    "MALL" -> tr("مثال: مول تسوق متكامل، أزياء وعطور ومطاعم", "e.g. Shopping mall, fashion & dining")
                    "RESTAURANT" -> tr("مثال: مأكولات شعبية، وجبات سريعة", "e.g. Yemeni food, fast food")
                    "MEDICAL" -> tr("مثال: باطنية، أسنان، صيدلية", "e.g. Dental, Internal, Pharmacy")
                    "PROPERTY" -> tr("مثال: شقق تمليك، أراضي، إيجارات", "e.g. Apartments, Land, Rentals")
                    "JOB", "JOB_POSTER" -> tr("مثال: تقنية معلومات، مقاولات", "e.g. IT, Construction")
                    else -> tr("أدخل التخصص أو النشاط", "Enter specialty or activity")
                }
                OutlinedTextField(
                    value = specialization,
                    onValueChange = { specialization = it },
                    label = { Text(specLabel, fontSize = 12.sp) },
                    placeholder = { Text(specPlaceholder, fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 7️⃣ حقل سنوات الخبرة
            if (normalizedRole in listOf("PROVIDER", "TECHNICIAN", "JOB_SEEKER")) {
                OutlinedTextField(
                    value = experienceYears,
                    onValueChange = { experienceYears = it },
                    label = { Text(tr("سنوات الخبرة *", "Years of Experience *"), fontSize = 12.sp) },
                    placeholder = { Text(tr("مثال: 3 سنوات", "e.g. 3 years"), fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 8️⃣ حقل ساعات العمل
            if (normalizedRole in listOf("RESTAURANT", "STORE", "MALL")) {
                val hoursLabel = if (normalizedRole == "RESTAURANT") tr("ساعات العمل *", "Working Hours *") else tr("ساعات العمل (اختياري)", "Working Hours (optional)")
                OutlinedTextField(
                    value = workingHours,
                    onValueChange = { workingHours = it },
                    label = { Text(hoursLabel, fontSize = 12.sp) },
                    placeholder = { Text(tr("مثال: 8:00 ص - 12:00 م", "e.g. 8:00 AM - 12:00 PM"), fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 9️⃣ المدينة (Dropdown)
            ExposedDropdownMenuBox(
                expanded = expandedCity,
                onExpandedChange = { expandedCity = !expandedCity },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = localizeCityName(city, isEn),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(tr("المدينة / المحافظة *", "City / Governorate *"), fontSize = 12.sp) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedCity) },
                    singleLine = true,
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = expandedCity,
                    onDismissRequest = { expandedCity = false }
                ) {
                    cities.forEach { c ->
                        DropdownMenuItem(
                            text = { Text(localizeCityName(c, isEn)) },
                            onClick = {
                                city = c
                                if (!locationDetected) {
                                    val cityCoords = com.example.ui.screens.map.utils.OfflineMapManager.getCityCoordinates(c)
                                    latitude = cityCoords.latitude
                                    longitude = cityCoords.longitude
                                }
                                expandedCity = false
                            }
                        )
                    }
                }
            }

            // 🔟 الحي / العنوان
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(tr("الحي والعنوان *", "District & Address *"), fontSize = 12.sp) },
                placeholder = { Text(tr("مثال: شارع الستين - بجوار جولة عصر", "e.g. 60th St - near Asr roundabout"), fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // 📍 منتقي وتحديد الموقع الجغرافي التفاعلي (GPS Picker)
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = themeColors.background),
                border = BorderStroke(1.dp, if (locationDetected) Color(0xFF10B981) else themeColors.accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = if (locationDetected) Color(0xFF10B981) else themeColors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    tr("تحديد الموقع الجغرافي (GPS) *", "Set GPS Location *"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    if (locationDetected) tr("تم تثبيت الإحداثيات بنجاح ✅", "Coordinates saved ✅") else tr("انقر لتحديد موقعك بدقة على الخريطة", "Tap to pin your exact location"),
                                    fontSize = 10.sp,
                                    color = if (locationDetected) Color(0xFF10B981) else Color.LightGray
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val hasFine = androidx.core.content.ContextCompat.checkSelfPermission(
                                    context,
                                    android.Manifest.permission.ACCESS_FINE_LOCATION
                                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                val hasCoarse = androidx.core.content.ContextCompat.checkSelfPermission(
                                    context,
                                    android.Manifest.permission.ACCESS_COARSE_LOCATION
                                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                if (hasFine || hasCoarse) {
                                    fetchDeviceLocation()
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            android.Manifest.permission.ACCESS_FINE_LOCATION,
                                            android.Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (locationDetected) Color(0xFF10B981) else themeColors.accent,
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            enabled = !isLocating
                        ) {
                            if (isLocating) {
                                CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text(
                                    if (locationDetected) tr("تحديث الموقع 🔄", "Update 🔄") else tr("تحديد موقعي الآن 📍", "Locate Me 📍"),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showMapPicker = true },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.55f)),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(tr("🗺️ اختيار من الخريطة", "🗺️ Pick on Map"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                        }
                        OutlinedButton(
                            onClick = { showManualCoords = true },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(tr("🔢 إحداثيات يدوياً", "🔢 Manual Coords"), fontSize = 11.sp, color = Color.White)
                        }
                    }

                    if (locationDetected && gpsCoords.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF10B981).copy(alpha = 0.15f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(tr("📍 الإحداثيات:", "📍 Coords:"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                            Text(gpsCoords, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Medium)
                        }
                    }

                    if (locationErrorText != null) {
                        Text("⚠️ $locationErrorText", fontSize = 10.5.sp, color = Color(0xFFFBBF24))
                    }
                }
            }

            // 1️⃣1️⃣ خيارات إضافية خاصة (توصيل / طوارئ)
            if (normalizedRole == "RESTAURANT") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr("خدمة التوصيل للمنازل (اختياري)", "Home Delivery (optional)"), fontSize = 12.sp, color = Color.White)
                    Switch(
                        checked = extraOption1,
                        onCheckedChange = { extraOption1 = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = themeColors.accent)
                    )
                }
            }

            if (normalizedRole == "MEDICAL") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr("خدمة الطوارئ 24 ساعة (اختياري)", "24/7 Emergency Service (optional)"), fontSize = 12.sp, color = Color.White)
                    Switch(
                        checked = extraOption1,
                        onCheckedChange = { extraOption1 = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = themeColors.accent)
                    )
                }
            }

            // 1️⃣2️⃣ حقل المؤهل العلمي والسيرة الذاتية للباحث عن عمل + حقل الوصف الإضافي
            if (normalizedRole == "JOB_SEEKER") {
                OutlinedTextField(
                    value = cvUrlOrQualification,
                    onValueChange = { cvUrlOrQualification = it },
                    label = { Text(tr("المؤهل العلمي / التخصص الأكاديمي *", "Qualification / Degree *"), fontSize = 12.sp) },
                    placeholder = { Text(tr("مثال: بكالوريوس هندسة كهربائية أو دبلوم صيانة", "e.g. B.Sc. Electrical Engineering"), fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (normalizedRole in listOf("JOB_SEEKER", "PROVIDER", "TECHNICIAN", "STORE", "MALL", "RESTAURANT", "MEDICAL", "PROPERTY", "JOB", "JOB_POSTER")) {
                val notesLabel = when (normalizedRole) {
                    "PROVIDER", "TECHNICIAN" -> tr("نبذة عن الخدمات (اختياري)", "About your services (optional)")
                    "JOB_SEEKER" -> tr("رابط السيرة الذاتية أو نبذة عن مهاراتك (اختياري)", "CV link or skills summary (optional)")
                    "STORE" -> tr("وصف مختصر للمتجر (اختياري)", "Short store description (optional)")
                    "MALL" -> tr("وصف المول والأقسام والطوابق المتاحة (اختياري)", "Mall description & sections (optional)")
                    "RESTAURANT" -> tr("وصف مختصر للمطعم (اختياري)", "Short restaurant description (optional)")
                    "MEDICAL" -> tr("وصف المركز الطبي والتجهيزات (اختياري)", "Center description & equipment (optional)")
                    "PROPERTY" -> tr("نبذة عن المكتب العقاري (اختياري)", "About your office (optional)")
                    "JOB", "JOB_POSTER" -> tr("نبذة عن الشركة ومزايا العمل (اختياري)", "About company & benefits (optional)")
                    else -> tr("ملاحظات إضافية (اختياري)", "Additional notes (optional)")
                }
                OutlinedTextField(
                    value = notesOrDescription,
                    onValueChange = { notesOrDescription = it },
                    label = { Text(notesLabel, fontSize = 12.sp) },
                    placeholder = { Text(tr("أدخل تفاصيل إضافية هنا...", "Enter additional details here..."), fontSize = 11.sp) },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 1️⃣3️⃣ بطاقة الهوية أو السجل التجاري / الترخيص لجميع الفئات التجارية والمهنية
            if (normalizedRole in listOf("PROVIDER", "TECHNICIAN", "STORE", "MALL", "RESTAURANT", "MEDICAL", "PROPERTY", "JOB", "JOB_POSTER")) {
                val docTitle = when (normalizedRole) {
                    "PROVIDER", "TECHNICIAN" -> tr("صورة البطاقة الشخصية / رخصة المهنة (اختياري)", "ID Card / Trade License (optional)")
                    "MEDICAL" -> tr("ترخيص المزاولة / السجل التجاري (اختياري)", "Medical License / Reg (optional)")
                    else -> tr("السجل التجاري / البطاقة الشخصية للمالك (اختياري)", "Commercial Reg / Owner ID (optional)")
                }
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = themeColors.background),
                    border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(docTitle, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(if (idCardUri.isNotBlank()) tr("تم إرفاق المستند بنجاح ✅", "Document attached ✅") else tr("لزيادة موثوقية حسابك وتسريع الاعتماد", "Helps verify your account faster"), fontSize = 10.sp, color = Color.Gray)
                        }
                        Button(
                            onClick = { idCardPickerLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent, contentColor = Color.Black),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(if (idCardUri.isNotBlank()) tr("تغيير 🔄", "Change 🔄") else tr("إرفاق 📄", "Attach 📄"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 1️⃣4️⃣ الموافقة على الشروط (مع الإصدار والنص التفصيلي)
            com.example.ui.screens.register.components.RegistrationTermsCheckbox(
                checked = agreedToTerms,
                onCheckedChange = { agreedToTerms = it },
                themeColors = themeColors
            )

            // 🚀 زر الإرسال
            Button(
                onClick = {
                    val cleanPhone = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(phone)
                    val yemenPhoneRegex = Regex("^(77|73|71|70|78)\\d{7}$")
                    val cleanPass = password.trim()
                    
                    if (fullName.trim().isBlank()) {
                        errorMessage = trText("يرجى تعبئة الاسم الثلاثي كاملاً", "Please enter your full name", isEn)
                        return@Button
                    }
                    if (normalizedRole in listOf("STORE", "MALL", "RESTAURANT", "MEDICAL", "PROPERTY", "JOB", "JOB_POSTER") && entityName.trim().isBlank()) {
                        errorMessage = trText("يرجى إدخال اسم المنشأة أو المحل", "Please enter the business or store name", isEn)
                        return@Button
                    }
                    if (cleanPhone.length != 9 || !yemenPhoneRegex.matches(cleanPhone)) {
                        errorMessage = trText("رقم الهاتف غير صحيح. يجب أن يتكون من 9 أرقام ويبدأ بـ (77, 78, 73, 71, 70)", "Invalid phone. Must be 9 digits starting with 77, 78, 73, 71, or 70", isEn)
                        return@Button
                    }
                    if (cleanPass.length < 7 || !cleanPass.any { it.isLetter() } || !cleanPass.any { it.isDigit() }) {
                        errorMessage = trText("يجب أن تتكون كلمة المرور من 7 خانات على الأقل وتحتوي حروفاً وأرقاماً", "Password must be at least 7 characters with letters and digits", isEn)
                        return@Button
                    }
                    if (cleanPass != confirmPassword.trim()) {
                        errorMessage = trText("كلمتا المرور غير متطابقتين", "Passwords do not match", isEn)
                        return@Button
                    }
                    if (city.isBlank()) {
                        errorMessage = trText("يرجى تحديد المدينة أو المحافظة", "Please select a city or governorate", isEn)
                        return@Button
                    }
                    if (address.trim().isBlank()) {
                        errorMessage = trText("يرجى إدخال الحي والعنوان التفصيلي", "Please enter district and address", isEn)
                        return@Button
                    }
                    if (normalizedRole in listOf("PROVIDER", "TECHNICIAN", "JOB_SEEKER") && specialization.trim().isBlank()) {
                        errorMessage = trText("يرجى إدخال المهنة أو التخصص المطلوب", "Please enter your profession or specialty", isEn)
                        return@Button
                    }
                    if (normalizedRole in listOf("PROVIDER", "TECHNICIAN", "STORE", "MALL", "RESTAURANT", "MEDICAL", "PROPERTY") && (!locationDetected || gpsCoords.isBlank())) {
                        errorMessage = trText("يرجى تحديد الموقع الجغرافي (GPS) أو اختياره من الخريطة لضمان ظهورك للعملاء القريبين", "Please set your GPS location or pick it on the map", isEn)
                        return@Button
                    }
                    if (!agreedToTerms) {
                        errorMessage = trText("يرجى قراءة الشروط والأحكام والموافقة عليها للمتابعة", "Please agree to the Terms & Conditions to continue", isEn)
                        return@Button
                    }

                    val resolvedGps = if (gpsCoords.isNotBlank()) gpsCoords else if (locationDetected) "$latitude,$longitude" else ""
                    val metadataJson = org.json.JSONObject().apply {
                        put("description", notesOrDescription.trim())
                        put("qualification", cvUrlOrQualification.trim())
                        put("experienceYears", experienceYears.trim())
                        put("workingHours", workingHours.trim())
                        put("hasDelivery", extraOption1 && normalizedRole == "RESTAURANT")
                        put("hasEmergency", extraOption1 && normalizedRole == "MEDICAL")
                    }.toString()

                    isSubmitting = true
                    errorMessage = null

                    val resultData: Map<String, String> = mapOf(
                        "role" to normalizedRole,
                        "fullName" to fullName.trim(),
                        "entityName" to entityName.ifBlank { fullName }.trim(),
                        "phone" to cleanPhone,
                        "password" to cleanPass,
                        "confirmPassword" to confirmPassword.trim(),
                        "city" to city.trim(),
                        "address" to address.trim(),
                        "gpsCoords" to resolvedGps,
                        "latitude" to latitude.toString(),
                        "longitude" to longitude.toString(),
                        "craftType" to specialization.trim(),
                        "specialization" to specialization.trim(),
                        "experienceYears" to experienceYears.trim(),
                        "workingHours" to workingHours.trim(),
                        "description" to notesOrDescription.trim(),
                        "cvUrlOrQualification" to cvUrlOrQualification.trim(),
                        "hasDelivery" to extraOption1.toString(),
                        "hasEmergency" to extraOption1.toString(),
                        "productAttachmentsJson" to metadataJson,
                        "imageUri" to imageUri,
                        "idCardUri" to idCardUri
                    )

                    onRegistrationSuccess(resultData)
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                    Text(tr("إرسال طلب التسجيل للأدمن 🚀", "Submit Registration Request 🚀"), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showMapPicker) {
        com.example.ui.components.InteractiveMapLocationPickerDialog(
            initialLat = latitude,
            initialLng = longitude,
            hasGps = locationDetected,
            gpsLat = latitude,
            gpsLng = longitude,
            title = tr("📍 حدد موقع النشاط / السكن على الخريطة", "📍 Pin Location on Map"),
            onDismiss = { showMapPicker = false },
            onLocationPicked = { picked ->
                applyPickedCoordinates(picked.latitude, picked.longitude, picked.landmarkName.ifBlank { picked.label })
                showMapPicker = false
            }
        )
    }

    if (showManualCoords) {
        com.example.ui.components.ManualCoordinateDialog(
            initialLat = if (locationDetected) latitude else 0.0,
            initialLng = if (locationDetected) longitude else 0.0,
            gpsLat = latitude,
            gpsLng = longitude,
            hasGps = locationDetected,
            onDismiss = { showManualCoords = false },
            onConfirm = { lat, lng, summary ->
                applyPickedCoordinates(lat, lng, summary)
                showManualCoords = false
            }
        )
    }
}
