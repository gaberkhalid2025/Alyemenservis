package com.example.ui

import android.app.DatePickerDialog
import com.example.ui.*
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BookingEntity
import java.util.Calendar
import java.util.Locale

// BookingValidation moved to CreateBookingHelpers.kt (same package com.example.ui)

/**
 * 📝 CreateBookingScreen
 * شاشة إنشاء وحجز موعد خدمة جديد مع التحقق الكامل من الحقول وتعيين كلمة مرور سرية.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateBookingScreen(
    providerId: String = "",
    providerName: String = "",
    preselectedService: String = "",
    onBack: () -> Unit,
    onBookingCreated: (BookingEntity) -> Unit
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    BackHandler(onBack = onBack)

    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var selectedCity by remember { mutableStateOf("صنعاء") }
    var customerArea by remember { mutableStateOf("") }
    var serviceType by remember { mutableStateOf(preselectedService.ifEmpty { "صيانة عامة" }) }
    var selectedDate by remember { mutableStateOf("") }
    var selectedTime by remember { mutableStateOf("") }
    var serviceDetails by remember { mutableStateOf("") }
    var bookingPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var agreeToTerms by remember { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showCityDropdown by remember { mutableStateOf(false) }
    var showServiceDropdown by remember { mutableStateOf(false) }

    val yemeniCities = com.example.domain.YemenCities.list

    val bookingDepartments = bookingDepartmentsList
    fun displayDeptLabel(dept: String): String = displayBookingDeptLabel(dept, isEn)
    fun displaySubCategoryLabel(cat: String): String = displayBookingSubCategoryLabel(cat, isEn)

    var selectedDepartment by remember { mutableStateOf("خدمات وفنيين") }
    var showDepartmentDropdown by remember { mutableStateOf(false) }

    val currentSubCategories = remember(selectedDepartment) {
        getBookingSubCategories(selectedDepartment)
    }

    LaunchedEffect(selectedDepartment) {
        if (preselectedService.isEmpty() && !currentSubCategories.contains(serviceType)) {
            serviceType = currentSubCategories.firstOrNull() ?: "صيانة عامة"
        }
    }

    val calendar = Calendar.getInstance()
    val datePickerDialog = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            selectedDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    )

    val timePickerDialog = TimePickerDialog(
        context,
        { _, hourOfDay, minute ->
            val period = if (hourOfDay < 12) trText("صباحاً", "AM", isEn) else trText("مساءً", "PM", isEn)
            val hourFormatted = if (hourOfDay % 12 == 0) 12 else hourOfDay % 12
            selectedTime = String.format(Locale.US, "\u200E%02d:%02d %s", hourFormatted, minute, period)
        },
        calendar.get(Calendar.HOUR_OF_DAY),
        calendar.get(Calendar.MINUTE),
        false
    )

    Scaffold(
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = tr("طلب حجز جديد", "New Booking Request"),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("رجوع", "Back"),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Info
            BookingHeaderInfoCard(providerName = providerName)

            // Customer Name
            OutlinedTextField(
                value = customerName,
                onValueChange = { customerName = it; errorMessage = null },
                label = { Text(tr("الاسم الثلاثي بالكامل *", "Full Name *")) },
                placeholder = { Text(tr("مثال: أحمد محمد علي", "Example: Ahmed Mohammed Ali")) },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            // Phone
            OutlinedTextField(
                value = customerPhone,
                onValueChange = {
                    if (it.length <= 9) customerPhone = it
                    errorMessage = null
                },
                label = { Text(tr("رقم الهاتف اليمني (9 أرقام) *", "Yemeni Phone (9 digits) *")) },
                placeholder = { Text(tr("77XXXXXXX أو 73XXXXXXX", "77XXXXXXX or 73XXXXXXX")) },
                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            // City & Area
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // City Dropdown
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = localizeCityName(selectedCity, isEn),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(tr("المدينة *", "City *")) },
                        trailingIcon = {
                            IconButton(onClick = { showCityDropdown = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = tr("اختيار المدينة", "Select city"))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().clickable { showCityDropdown = true },
                        shape = RoundedCornerShape(14.dp)
                    )

                    DropdownMenu(
                        expanded = showCityDropdown,
                        onDismissRequest = { showCityDropdown = false }
                    ) {
                        yemeniCities.forEach { city ->
                            DropdownMenuItem(
                                text = { Text(localizeCityName(city, isEn)) },
                                onClick = {
                                    selectedCity = city
                                    showCityDropdown = false
                                }
                            )
                        }
                    }
                }

                // Area / District
                OutlinedTextField(
                    value = customerArea,
                    onValueChange = { customerArea = it; errorMessage = null },
                    label = { Text(tr("الحي والشارع *", "Area & Street *")) },
                    placeholder = { Text(tr("مثال: شارع الستين", "Example: 60th Street")) },
                    modifier = Modifier.weight(1.2f),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            // Service & Department Selection
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = displayDeptLabel(selectedDepartment),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(tr("القسم الرئيسي *", "Main Section *")) },
                        trailingIcon = {
                            IconButton(onClick = { showDepartmentDropdown = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = tr("اختيار القسم", "Select section"))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().clickable { showDepartmentDropdown = true },
                        shape = RoundedCornerShape(14.dp)
                    )

                    DropdownMenu(
                        expanded = showDepartmentDropdown,
                        onDismissRequest = { showDepartmentDropdown = false }
                    ) {
                        bookingDepartments.forEach { dept ->
                            DropdownMenuItem(
                                text = { Text(displayDeptLabel(dept), fontWeight = FontWeight.Bold) },
                                onClick = {
                                    selectedDepartment = dept
                                    showDepartmentDropdown = false
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1.2f)) {
                    OutlinedTextField(
                        value = if (currentSubCategories.contains(serviceType)) displaySubCategoryLabel(serviceType) else serviceType,
                        onValueChange = { serviceType = it },
                        label = { Text(tr("نوع الخدمة الفرعية *", "Service Type *")) },
                        trailingIcon = {
                            IconButton(onClick = { showServiceDropdown = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = tr("اختيار نوع الخدمة", "Select service type"))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().clickable { showServiceDropdown = true },
                        shape = RoundedCornerShape(14.dp)
                    )

                    DropdownMenu(
                        expanded = showServiceDropdown,
                        onDismissRequest = { showServiceDropdown = false }
                    ) {
                        currentSubCategories.forEach { service ->
                            DropdownMenuItem(
                                text = { Text(displaySubCategoryLabel(service)) },
                                onClick = {
                                    serviceType = service
                                    showServiceDropdown = false
                                }
                            )
                        }
                    }
                }
            }

            // Date & Time Picker Buttons
            Text(
                text = tr("📅 تحديد موعد الحجز (التاريخ والوقت) *", "📅 Select Booking Date & Time *"),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            BookingDateAndTimeRow(
                selectedDate = selectedDate,
                selectedTime = selectedTime,
                onPickDate = { datePickerDialog.show() },
                onPickTime = { timePickerDialog.show() }
            )

            // Additional Details
            OutlinedTextField(
                value = serviceDetails,
                onValueChange = { serviceDetails = it },
                label = { Text(tr("تفاصيل وملاحظات إضافية (اختياري)", "Additional Details & Notes (Optional)")) },
                placeholder = { Text(tr("اكتب أي تفاصيل إضافية لمساعدة الفني...", "Write any extra details to help the provider...")) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
                maxLines = 3,
                shape = RoundedCornerShape(14.dp)
            )

            // Secret Password (4 Digits)
            OutlinedTextField(
                value = bookingPassword,
                onValueChange = {
                    if (it.length <= 4) bookingPassword = it
                    errorMessage = null
                },
                label = { Text(tr("الرمز السري للحجز (4 أرقام) *", "Booking Secret PIN (4 digits) *")) },
                placeholder = { Text(tr("مثال: 1234", "Example: 1234")) },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            Text(
                text = tr(
                    "💡 احفظ هذا الرمز السري؛ ستحتاجه لتعديل الحجز أو إلغائه لاحقاً بأمان.",
                    "💡 Save this PIN — you will need it to modify or cancel this booking safely."
                ),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            // Terms & Conditions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = agreeToTerms,
                    onCheckedChange = { agreeToTerms = it },
                    colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = tr(
                        "أوافق على شروط وأحكام الخدمة وسياسة الإلغاء (حتى 8 ساعات قبل الموعد)",
                        "I agree to the terms of service and cancellation policy (up to 8 hours before the appointment)"
                    ),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clickable { agreeToTerms = !agreeToTerms }
                )
            }

            // Error display
            BookingErrorBanner(errorMessage = errorMessage)

            Spacer(modifier = Modifier.height(10.dp))

            // Submit Button
            Button(
                onClick = {
                    val fullAddress = "$selectedCity - $customerArea".trim()
                    val validationErrors = BookingValidation.validateBookingFields(
                        customerName,
                        customerPhone,
                        fullAddress,
                        bookingPassword,
                        isEn = isEn
                    )

                    if (validationErrors.isNotEmpty()) {
                        errorMessage = validationErrors.first()
                        return@Button
                    }

                    if (selectedDate.isEmpty() || selectedTime.isEmpty()) {
                        errorMessage = trText("يرجى تحديد التاريخ والوقت المناسب للحجز", "Please select a date and time for your booking", isEn)
                        return@Button
                    }

                    if (!agreeToTerms) {
                        errorMessage = trText("يرجى الموافقة على شروط الخدمة للمتابعة", "Please agree to the terms of service to continue", isEn)
                        return@Button
                    }

                    // NOTE: Currently synchronous. If async operation is added later,
                    // wrap in viewModelScope.launch { ... } and move isSubmitting = false inside finally.
                    isSubmitting = true
                    val randomCode = (1000..9999).random()
                    val bookingNumber = "BK-${System.currentTimeMillis().toString().takeLast(6)}-$randomCode"

                    val newBooking = BookingEntity(
                        id = java.util.UUID.randomUUID().toString(),
                        bookingNumber = bookingNumber,
                        customerName = customerName.trim(),
                        clientName = customerName.trim(),
                        customerPhone = customerPhone.trim(),
                        clientPhone = customerPhone.trim(),
                        customerArea = fullAddress,
                        clientAddress = fullAddress,
                        serviceType = serviceType,
                        providerId = providerId,
                        providerName = providerName.ifEmpty { "فني متخصص" },
                        dateString = selectedDate,
                        date = selectedDate,
                        timeString = selectedTime,
                        time = selectedTime,
                        serviceDetails = serviceDetails.trim(),
                        pinCode = com.example.utils.SecureHasher.hashPin(bookingPassword.trim()),
                        status = "PENDING",
                        createdAt = System.currentTimeMillis()
                    )

                    isSubmitting = false
                    Toast.makeText(context, trText("تم إرسال طلب الحجز بنجاح!", "Booking request sent successfully!", isEn), Toast.LENGTH_LONG).show()
                    onBookingCreated(newBooking)
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(tr("تأكيد وإرسال طلب الحجز", "Confirm & Send Booking"), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}
