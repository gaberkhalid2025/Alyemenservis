@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens.bookings

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.*

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.data.BookingEntity
import com.example.data.ProviderEntity
import com.example.ui.MainViewModel
import com.example.ui.createBooking
import com.example.utils.BookingReminderService
import com.example.utils.DateFormatter
import com.example.utils.HolidayManager
import com.example.utils.ScheduleManager
import com.example.utils.VisualThemePalette
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.util.*

/**
 * 📅 BookingCalendarScreen
 * شاشة تقويم وجدولة الحجوزات التفاعلية:
 * - تصفح الأيام والشهور العربية مع تلوين العطلات الرسمية وأيام الجمعة.
 * - اختيار الفترات الزمنية المتاحة (Time Slots) مع فحص فترات الراحة والتعارضات.
 * - دعم الحجوزات المتكررة (أسبوعي / شهري).
 * - تأكيد الحجز وإطلاق التنبيهات المسبقة (24h / 1h).
 */
@Composable
fun BookingCalendarScreen(
    provider: ProviderEntity,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    calendarViewModel: BookingCalendarViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onBookingSuccess: (BookingEntity) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val bookingsList by viewModel.bookings.collectAsStateWithLifecycle()
    val currentUserName by viewModel.currentUserName.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()

    androidx.activity.compose.BackHandler(enabled = true, onBack = onBack)

    val uiState by calendarViewModel.uiState.collectAsStateWithLifecycle()
    val calendarMonthOffset = uiState.calendarMonthOffset
    val selectedDateString = uiState.selectedDateString
    val selectedTimeSlot = uiState.selectedTimeSlot
    val recurrenceOption = uiState.recurrenceOption
    val clientNotes = uiState.clientNotes
    val clientAddress = uiState.clientAddress
    val isSubmitting = uiState.isSubmitting
    var confirmedBookingInfo by remember { mutableStateOf<Pair<BookingEntity, String>?>(null) }

    LaunchedEffect(isSubmitting) {
        if (isSubmitting) {
            delay(30_000L)
            if (calendarViewModel.uiState.value.isSubmitting) {
                calendarViewModel.setSubmitting(false)
                Toast.makeText(context, "انتهت مهلة الإرسال، يرجى التحقق من الاتصال والمحاولة مجدداً", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val calendar = remember(calendarMonthOffset) {
        Calendar.getInstance().apply {
            add(Calendar.MONTH, calendarMonthOffset)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }

    val currentMonthYearLabel = remember(calendarMonthOffset) {
        // ✨ م2-ج3: استخدام DateFormatter
        DateFormatter.formatCustom(calendar.timeInMillis, "MMMM yyyy")
    }

    // Days in current selected month
    val daysInMonth = remember(calendarMonthOffset) {
        val days = mutableListOf<CalendarDayInfo>()
        val tempCal = calendar.clone() as Calendar
        val maxDays = tempCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstDayOfWeek = tempCal.get(Calendar.DAY_OF_WEEK) // 1=Sunday, ..., 7=Saturday

        // Empty padding cells before first day
        val emptySlots = (firstDayOfWeek - Calendar.SUNDAY + 7) % 7
        for (i in 0 until emptySlots) {
            days.add(CalendarDayInfo(dayNumber = 0, dateString = "", isHoliday = false, holidayName = null))
        }

        for (d in 1..maxDays) {
            tempCal.set(Calendar.DAY_OF_MONTH, d)
            val dStr = DateFormatter.formatDateDash(tempCal.timeInMillis)
            val (isHol, holName) = HolidayManager.isDateHoliday(dStr, provider.id)
            days.add(CalendarDayInfo(dayNumber = d, dateString = dStr, isHoliday = isHol, holidayName = holName))
        }
        days
    }

    // Available Slots for selected day
    val availableSlots = remember(selectedDateString, provider.id, bookingsList) {
        ScheduleManager.generateAvailableSlots(selectedDateString, provider.id, bookingsList)
    }

    val (isSelectedDayHoliday, selectedHolidayName) = remember(selectedDateString, provider.id) {
        HolidayManager.isDateHoliday(selectedDateString, provider.id)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Column {
                        Text("جدولة موعد وحجز خدمة 📅", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                        Text(provider.name + " (${provider.profession.ifEmpty { "فني معتمد" }})", fontSize = 11.sp, color = themeColors.accent)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = themeColors.surface)
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = themeColors.surface
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Month Selector Bar
            item {
                CalendarMonthSelectorCard(
                    currentMonthYearLabel = currentMonthYearLabel,
                    calendarMonthOffset = calendarMonthOffset,
                    themeColors = themeColors,
                    onPreviousMonth = { calendarViewModel.previousMonth() },
                    onNextMonth = { calendarViewModel.nextMonth() }
                )
            }

            // Days of Week Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    val weekDays = listOf("أحد", "اثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت")
                    weekDays.forEach { wDay ->
                        Text(
                            text = wDay,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (wDay == "جمعة") Color(0xFFEF4444) else Color.LightGray,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Calendar Days Grid
            item {
                CalendarDaysGridCard(
                    daysInMonth = daysInMonth,
                    selectedDateString = selectedDateString,
                    themeColors = themeColors,
                    onSelectDate = { calendarViewModel.selectDate(it) }
                )
            }

            // Holiday Alert Banner if selected day is holiday
            if (isSelectedDayHoliday) {
                item {
                    CalendarHolidayBanner(selectedHolidayName = selectedHolidayName)
                }
            }

            // Time Slots Header & Grid
            item {
                Text(
                    text = "⏰ الأوقات والفترات المتاحة ليوم ($selectedDateString):",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            if (availableSlots.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isSelectedDayHoliday) "لا تتوفر فترات حجز في أيام العطلات والإجازات." else "لا تتوفر فترات متاحة في هذا اليوم، يرجى اختيار تاريخ آخر.",
                            fontSize = 12.sp,
                            color = Color.LightGray,
                            modifier = Modifier.padding(16.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                item {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableSlots, key = { it.timeString }) { slot ->
                            val isSelected = selectedTimeSlot?.timeString == slot.timeString
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        isSelected -> themeColors.accent
                                        slot.isAvailable -> themeColors.surface
                                        else -> themeColors.secondary.copy(alpha = 0.55f)
                                    }
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) themeColors.accent else if (slot.isAvailable) themeColors.border else MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .clickable(enabled = slot.isAvailable) {
                                        calendarViewModel.selectTimeSlot(slot)
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = slot.timeString,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = when {
                                            isSelected -> themeColors.scheme.onTertiary
                                            slot.isAvailable -> themeColors.textPrimary
                                            else -> themeColors.textSecondary
                                        }
                                    )
                                    slot.reasonIfNotAvailable?.let { r ->
                                        Text(r, fontSize = 9.sp, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recurrence Options
            item {
                Text(
                    text = "🔁 تكرار الموعد الدوري (اختياري):",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val recurrenceList = listOf("NONE" to "مرة واحدة 1️⃣", "WEEKLY" to "أسبوعياً 📅", "MONTHLY" to "شهرياً 🔄")
                    recurrenceList.forEach { (code, label) ->
                        val isSel = recurrenceOption == code
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSel) themeColors.accent.copy(alpha = 0.2f) else themeColors.surface)
                                .border(1.dp, if (isSel) themeColors.accent else themeColors.border, RoundedCornerShape(10.dp))
                                .clickable { calendarViewModel.setRecurrenceOption(code) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSel) themeColors.accent else themeColors.textSecondary
                            )
                        }
                    }
                }
            }

            // Client Input Fields
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = clientAddress,
                        onValueChange = { calendarViewModel.setClientAddress(it) },
                        label = { Text("عنوانك وموقع الخدمة (المدينة، الحي، الشارع)", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = clientNotes,
                        onValueChange = { calendarViewModel.setClientNotes(it) },
                        label = { Text("ملاحظات إضافية أو وصف المشكلة للفني", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }

            // Confirm Booking Button
            item {
                Button(
                    onClick = {
                        if (selectedTimeSlot == null) {
                            Toast.makeText(context, "الرجاء اختيار وقت محدد للموعد", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (isSelectedDayHoliday) {
                            Toast.makeText(context, "لا يمكن الحجز في يوم عطلة", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        calendarViewModel.setSubmitting(true)
                        val secureRandom = java.security.SecureRandom()
                        val rawGeneratedPass = "${1000 + secureRandom.nextInt(9000)}"
                        val newBooking = BookingEntity(
                            id = com.example.utils.EntityIdGenerator.generateBookingId(),
                            bookingNumber = "YEM-${10000 + secureRandom.nextInt(90000)}",
                            pinCode = com.example.utils.SecureHasher.hashPin(rawGeneratedPass),
                            clientId = currentUserPhone.ifEmpty { com.example.utils.EntityIdGenerator.generateUserId() },
                            clientName = currentUserName.ifEmpty { "عميل معتمد" },
                            clientPhone = currentUserPhone,
                            customerName = currentUserName.ifEmpty { "عميل معتمد" },
                            customerPhone = currentUserPhone,
                            customerArea = clientAddress.ifBlank { provider.area },
                            clientAddress = clientAddress.ifBlank { provider.area },
                            serviceType = provider.profession.ifEmpty { "خدمة صيانة ومعاينة" },
                            serviceDetails = clientNotes,
                            providerId = provider.id,
                            providerName = provider.name,
                            providerPhone = provider.phone,
                            category = provider.categoryId,
                            date = selectedDateString,
                            dateString = selectedDateString,
                            time = selectedTimeSlot?.timeString.orEmpty(),
                            timeString = selectedTimeSlot?.timeString.orEmpty(),
                            status = "PENDING",
                            isRecurring = recurrenceOption != "NONE",
                            recurrenceRule = recurrenceOption,
                            createdAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )

                        viewModel.createBooking(newBooking) { success ->
                            calendarViewModel.setSubmitting(false)
                            if (success) {
                                // Schedule local 24h & 1h notification reminders
                                BookingReminderService.scheduleBookingReminders(context, newBooking)
                                confirmedBookingInfo = Pair(newBooking, rawGeneratedPass)
                            } else {
                                Toast.makeText(context, "فشل إنشاء الحجز، يرجى المحاولة مرة أخرى", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    enabled = !isSubmitting && selectedTimeSlot != null && !isSelectedDayHoliday,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black)
                            Text("تأكيد وحجز الموعد 📅", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                        }
                    }
                }
            }
        }
    }

    confirmedBookingInfo?.let { (bookedEntity, rawPin) ->
        BookingConfirmedPinDialog(
            bookedEntity = bookedEntity,
            rawPin = rawPin,
            themeColors = themeColors,
            onContinue = {
                confirmedBookingInfo = null
                onBookingSuccess(bookedEntity)
            }
        )
    }
}
