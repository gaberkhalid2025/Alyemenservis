package com.example.ui.screens.bookings

import android.app.DatePickerDialog
import com.example.ui.*
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AdminSettingsEntity
import com.example.data.BookingEntity
import com.example.utils.BookingUtils
import com.example.utils.VisualThemePalette
import com.example.utils.resolveThemePalette
import java.util.Calendar
import java.util.Locale

/**
 * 📝 BookingFormScreen
 * استمارة تقديم طلب حجز موعد جديد
 */
@Composable
fun BookingFormScreen(
    providerId: String = "",
    providerName: String = "",
    providerPhone: String = "",
    preselectedCategory: String = "",
    themeColors: VisualThemePalette = resolveThemePalette(AdminSettingsEntity()),
    onBack: () -> Unit,
    onBookingCreated: (BookingEntity) -> Unit
) {
    androidx.activity.compose.BackHandler(onBack = onBack)
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val isEn = isEnglish()

    var fullName by rememberSaveable { mutableStateOf("") }
    var clientPhone by rememberSaveable { mutableStateOf("") }
    var selectedCity by rememberSaveable { mutableStateOf("صنعاء") }
    var fullAddress by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(preselectedCategory.ifEmpty { "صيانة عامة" }) }
    var selectedDate by rememberSaveable { mutableStateOf("") }
    var selectedTime by rememberSaveable { mutableStateOf("") }
    var serviceDetails by rememberSaveable { mutableStateOf("") }
    var agreeToTerms by rememberSaveable { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }

    var createdBookingResult by remember { mutableStateOf<BookingEntity?>(null) }
    var lastCreatedRawPass by remember { mutableStateOf("") }
    var showSuccessDialog by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showCityDropdown by remember { mutableStateOf(false) }
    var showCategoryDropdown by remember { mutableStateOf(false) }

    val yemeniCities = bookingYemeniCities

    var selectedDepartment by rememberSaveable { mutableStateOf("خدمات وفنيين") }
    var showDeptDropdown by remember { mutableStateOf(false) }

    val currentSubCategories = remember(selectedDepartment) {
        getBookingSubCategories(selectedDepartment)
    }

    LaunchedEffect(selectedDepartment) {
        if (preselectedCategory.isEmpty()) {
            category = currentSubCategories.firstOrNull() ?: "صيانة عامة"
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
    ).apply {
        datePicker.minDate = System.currentTimeMillis() - 1000
    }

    val timePickerDialog = TimePickerDialog(
        context,
        { _, hourOfDay, minute ->
            val period = if (hourOfDay < 12) trText("صباحاً", "AM", isEn) else trText("مساءً", "PM", isEn)
            val hourFormatted = if (hourOfDay % 12 == 0) 12 else hourOfDay % 12
            selectedTime = String.format(Locale.US, "%02d:%02d %s", hourFormatted, minute, period)
        },
        calendar.get(Calendar.HOUR_OF_DAY),
        calendar.get(Calendar.MINUTE),
        false
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColors.background)
    ) {
        Surface(
            color = themeColors.surface,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = tr("رجوع", "Back"),
                        tint = themeColors.textPrimary
                    )
                }
                Text(
                    text = tr("طلب حجز موعد جديد", "New Appointment Booking"),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.textPrimary
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Service Info Header
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (providerName.isNotBlank()) tr("حجز مع: $providerName", "Booking with: $providerName") else tr("حجز موعد خدمة", "Service Appointment"),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = tr("يرجى تعبئة كافة الحقول الإلزامية لتأكيد الحجز", "Please fill in all required fields to confirm your booking"),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 1. Full Name (Mandatory)
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; errorMessage = null },
                label = { Text(tr("الاسم الثلاثي بالكامل *", "Full Name *")) },
                placeholder = { Text(tr("مثال: عبدالله محمد صالح", "e.g. Abdullah Mohammed")) },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            // 2. Phone Number (Mandatory)
            OutlinedTextField(
                value = clientPhone,
                onValueChange = {
                    if (it.length <= 9) clientPhone = it
                    errorMessage = null
                },
                label = { Text(tr("رقم الهاتف اليمني (9 أرقام) *", "Yemeni Phone Number (9 digits) *")) },
                placeholder = { Text(tr("77XXXXXXX أو 73XXXXXXX", "77XXXXXXX or 73XXXXXXX")) },
                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            // 3. Address (Mandatory)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = localizeCityName(selectedCity, isEn),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(tr("المدينة *", "City *")) },
                        trailingIcon = {
                            IconButton(onClick = { showCityDropdown = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = tr("اختيار المدينة", "Select City"))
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

                OutlinedTextField(
                    value = fullAddress,
                    onValueChange = { fullAddress = it; errorMessage = null },
                    label = { Text(tr("الحي والشارع بالتفصيل *", "District & Street *")) },
                    placeholder = { Text(tr("الشارع والحي والمنزل", "Street, district, building")) },
                    modifier = Modifier.weight(1.3f),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            // Category & Department Selection
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = bookingDepartmentLabel(selectedDepartment, isEn),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(tr("القسم الرئيسي *", "Main Section *")) },
                        trailingIcon = {
                            IconButton(onClick = { showDeptDropdown = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = tr("اختيار القسم", "Select Section"))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().clickable { showDeptDropdown = true },
                        shape = RoundedCornerShape(14.dp)
                    )

                    DropdownMenu(
                        expanded = showDeptDropdown,
                        onDismissRequest = { showDeptDropdown = false }
                    ) {
                        bookingDepartments.forEach { dept ->
                            DropdownMenuItem(
                                text = { Text(bookingDepartmentLabel(dept, isEn), fontWeight = FontWeight.Bold) },
                                onClick = {
                                    selectedDepartment = dept
                                    showDeptDropdown = false
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1.2f)) {
                    OutlinedTextField(
                        value = bookingSubCategoryLabel(category, isEn),
                        onValueChange = { category = it },
                        label = { Text(tr("نوع الخدمة الفرعية *", "Service Type *")) },
                        trailingIcon = {
                            IconButton(onClick = { showCategoryDropdown = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = tr("اختيار نوع الخدمة", "Select Service Type"))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().clickable { showCategoryDropdown = true },
                        shape = RoundedCornerShape(14.dp)
                    )

                    DropdownMenu(
                        expanded = showCategoryDropdown,
                        onDismissRequest = { showCategoryDropdown = false }
                    ) {
                        currentSubCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(bookingSubCategoryLabel(cat, isEn)) },
                                onClick = {
                                    category = cat
                                    showCategoryDropdown = false
                                }
                            )
                        }
                    }
                }
            }

            // 4. Date and Time Selection (تحديد التاريخ والوقت بوضوح تام)
            BookingDateTimePickerRow(
                selectedDate = selectedDate,
                selectedTime = selectedTime,
                onPickDate = { datePickerDialog.show() },
                onPickTime = { timePickerDialog.show() }
            )

            // Optional Notes
            OutlinedTextField(
                value = serviceDetails,
                onValueChange = { serviceDetails = it },
                label = { Text(tr("ملاحظات إضافية (اختياري)", "Additional Notes (Optional)")) },
                placeholder = { Text(tr("أي تفاصيل إضافية تريد إبلاغ الفني بها...", "Any extra details for the provider...")) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
                maxLines = 3,
                shape = RoundedCornerShape(14.dp)
            )

            // (Secret Password removed to condense the form)

            // Terms
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = agreeToTerms,
                    onCheckedChange = { agreeToTerms = it }
                )
                Text(
                    text = tr("أوافق على سياسة الإلغاء والتعديل (قبل 8 ساعات من الموعد على الأقل)", "I agree to the cancellation policy (at least 8 hours before the appointment)"),
                    fontSize = 12.sp,
                    modifier = Modifier.clickable { agreeToTerms = !agreeToTerms }
                )
            }

            // Error display
            AnimatedVisibility(visible = errorMessage != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = errorMessage ?: "",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Submit Button
            Button(
                onClick = {
                    if (fullName.trim().isEmpty()) {
                        errorMessage = trText("الاسم الثلاثي بالكامل مطلوب", "Full name is required", isEn)
                        return@Button
                    }
                    val cleanPhone = clientPhone.trim()
                    if (cleanPhone.length < 9) {
                        errorMessage = trText("يرجى إدخال رقم هاتف يمني صحيح من 9 أرقام", "Please enter a valid 9-digit Yemeni phone number", isEn)
                        return@Button
                    }
                    if (fullAddress.trim().isEmpty()) {
                        errorMessage = trText("عنوان السكن الكامل والحي مطلوب", "Street and district address is required", isEn)
                        return@Button
                    }
                    if (selectedDate.isEmpty() || selectedTime.isEmpty()) {
                        errorMessage = trText("يرجى تحديد تاريخ ووقت الموعد", "Please select appointment date and time", isEn)
                        return@Button
                    }
                    if (!agreeToTerms) {
                        errorMessage = trText("يرجى الموافقة على الشروط للمتابعة", "Please agree to the policy to continue", isEn)
                        return@Button
                    }

                    isSubmitting = true
                    val generatedCode = BookingUtils.generateBookingCode("BK")
                    val generatedPass = BookingUtils.generateBookingPassword(4)
                    val completeAddressStr = "$selectedCity - ${fullAddress.trim()}"
                    val scheduledTs = BookingUtils.parseScheduledTimestamp(selectedDate, selectedTime)

                    val newBooking = BookingEntity(
                        id = java.util.UUID.randomUUID().toString(),
                        bookingCode = generatedCode,
                        bookingNumber = generatedCode,
                        pinCode = com.example.utils.SecureHasher.hashPin(generatedPass),
                        fullName = fullName.trim(),
                        customerName = fullName.trim(),
                        clientName = fullName.trim(),
                        clientPhone = cleanPhone,
                        customerPhone = cleanPhone,
                        fullAddress = completeAddressStr,
                        customerArea = completeAddressStr,
                        clientAddress = completeAddressStr,
                        category = category,
                        serviceType = category,
                        providerId = providerId,
                        providerName = providerName.ifEmpty { trText("مقدم خدمة معتمد", "Verified Service Provider", isEn) },
                        providerPhone = providerPhone,
                        date = selectedDate,
                        dateString = selectedDate,
                        time = selectedTime,
                        timeString = selectedTime,
                        scheduledAt = scheduledTs,
                        serviceDetails = serviceDetails.trim(),
                        status = "PENDING",
                        createdAt = System.currentTimeMillis()
                    )

                    isSubmitting = false
                    lastCreatedRawPass = generatedPass
                    createdBookingResult = newBooking
                    showSuccessDialog = true
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = themeColors.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(tr("تأكيد وتوثيق طلب الحجز", "Confirm & Submit Booking"), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Success Dialog showing code and password
    val bk = createdBookingResult
    if (showSuccessDialog && bk != null) {
        BookingCreatedSuccessDialog(
            booking = bk,
            rawPin = lastCreatedRawPass,
            isEn = isEn,
            onConfirm = {
                showSuccessDialog = false
                onBookingCreated(bk)
            }
        )
    }
}
