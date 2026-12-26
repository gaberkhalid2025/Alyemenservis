package com.example.ui.screens.bookings

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BookingEntity
import com.example.utils.DateFormatter
import com.example.utils.VisualThemePalette
import java.util.Calendar
import java.util.TimeZone

internal data class CalendarDayInfo(
    val dayNumber: Int,
    val dateString: String,
    val isHoliday: Boolean,
    val holidayName: String?
)

@Composable
internal fun CalendarMonthSelectorCard(
    currentMonthYearLabel: String,
    calendarMonthOffset: Int,
    themeColors: VisualThemePalette,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPreviousMonth,
                enabled = calendarMonthOffset > 0
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "الشهر السابق", tint = if (calendarMonthOffset > 0) Color.White else Color.DarkGray)
            }

            Text(
                text = currentMonthYearLabel,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = Color.White
            )

            IconButton(
                onClick = onNextMonth,
                enabled = calendarMonthOffset < 6
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "الشهر القادم", tint = if (calendarMonthOffset < 6) Color.White else Color.DarkGray)
            }
        }
    }
}

@Composable
internal fun CalendarDaysGridCard(
    daysInMonth: List<CalendarDayInfo>,
    selectedDateString: String,
    themeColors: VisualThemePalette,
    onSelectDate: (String) -> Unit
) {
    val context = LocalContext.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            val todayStr = remember { DateFormatter.formatDateDash(System.currentTimeMillis()) }
            val max30Str = remember {
                val c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Aden"))
                c.add(Calendar.DAY_OF_YEAR, 30)
                DateFormatter.formatDateDash(c.timeInMillis)
            }
            val chunkedDays = daysInMonth.chunked(7)
            chunkedDays.forEach { rowDays ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    rowDays.forEach { dayInfo ->
                        if (dayInfo.dayNumber == 0) {
                            Spacer(modifier = Modifier.weight(1f).heightIn(min = 48.dp))
                        } else {
                            val isSelected = dayInfo.dateString == selectedDateString
                            val isPast = dayInfo.dateString < todayStr
                            val isBeyond30 = dayInfo.dateString > max30Str

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isSelected -> themeColors.accent
                                            isPast || isBeyond30 -> Color.Gray.copy(alpha = 0.2f)
                                            dayInfo.isHoliday -> MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
                                            else -> themeColors.surface.copy(alpha = 0.7f)
                                        }
                                    )
                                    .clickable {
                                        if (isPast) {
                                            Toast.makeText(context, "لا يمكن حجز موعد في تاريخ سابق", Toast.LENGTH_SHORT).show()
                                        } else if (isBeyond30) {
                                            Toast.makeText(context, "لا يمكن الحجز لأكثر من 30 يوماً مقدماً", Toast.LENGTH_SHORT).show()
                                        } else {
                                            onSelectDate(dayInfo.dateString)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${dayInfo.dayNumber}",
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        color = when {
                                            isSelected -> themeColors.scheme.onTertiary
                                            dayInfo.isHoliday -> MaterialTheme.colorScheme.error
                                            else -> themeColors.textPrimary
                                        }
                                    )
                                    if (dayInfo.isHoliday) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) themeColors.scheme.onTertiary else MaterialTheme.colorScheme.error)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (rowDays.size < 7) {
                        for (k in 0 until (7 - rowDays.size)) {
                            Spacer(modifier = Modifier.weight(1f).heightIn(min = 48.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CalendarHolidayBanner(selectedHolidayName: String?) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFEF4444).copy(alpha = 0.15f)),
        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFEF4444))
            Column {
                Text("تنبيه: اليوم المحدد عطلة غير متاحة", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFFEF4444))
                Text(selectedHolidayName ?: "إجازة رسمية", fontSize = 11.sp, color = Color.White)
            }
        }
    }
}

@Composable
internal fun BookingConfirmedPinDialog(
    bookedEntity: BookingEntity,
    rawPin: String,
    themeColors: VisualThemePalette,
    onContinue: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onContinue,
        containerColor = themeColors.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981))
                Text("تم تأكيد الحجز بنجاح", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "رقم الحجز: #${bookedEntity.bookingNumber}\nالتاريخ: ${bookedEntity.date} الساعة ${bookedEntity.time}",
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp
                )
                Surface(
                    color = themeColors.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("رمز التأكيد السري (PIN)", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        Text(rawPin, color = themeColors.accent, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                        Text("احتفظ بهذا الرمز لتسليمه للفني عند إتمام الخدمة", color = Color(0xFFCBD5E1), fontSize = 10.5.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onContinue,
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("حسناً، متابعة", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    try {
                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("booking_pin", rawPin))
                        Toast.makeText(context, "تم نسخ رمز PIN: $rawPin", Toast.LENGTH_SHORT).show()
                    } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("BookingCalendarComponents", ignoredErr) }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("نسخ الرمز", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    )
}
