package com.example.ui.screens.bookings

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BookingEntity
import com.example.ui.*
import com.example.utils.BookingUtils

internal val bookingYemeniCities = listOf("صنعاء", "عدن", "تعز", "إب", "حضرموت", "الحديدة", "ذمار", "مأرب")

internal val bookingDepartments = listOf(
    "خدمات وفنيين",
    "محلات ومراكز تجارية",
    "مطاعم وكافيهات",
    "مراكز وعيادات طبية",
    "عقارات وشقق"
)

internal fun getBookingSubCategories(dept: String): List<String> = when (dept) {
    "خدمات وفنيين" -> listOf("صيانة عامة", "كهرباء وطاقة شمسية", "سباكة ومياه", "تكييف وتبريد", "إلكترونيات وهواتف", "نجارة وأبواب", "أعمال دهان وديكور")
    "محلات ومراكز تجارية" -> listOf("تسوق مواد غذائية", "طلب قطع غيار", "أدوات ومواد بناء", "أجهزة كهربائية ومنزلية", "ملابس ومستلزمات")
    "مطاعم وكافيهات" -> listOf("حجز طاولة وضيافة", "طلب وجبات مسبقة", "بوفيه ومناسبات", "مشروبات ومخبوزات")
    "مراكز وعيادات طبية" -> listOf("كشف طبي عام", "عيادة أسنان", "فحص مختبري وتحاليل", "علاج طبيعي وتمريض", "استشارة طبية متخصصة")
    "عقارات وشقق" -> listOf("معاينة شقة للإيجار", "معاينة عقار للبيع", "حجز شقة مفروشة", "معاينة أراضي ومحلات")
    else -> listOf("صيانة عامة")
}

internal fun bookingDepartmentLabel(dept: String, isEn: Boolean): String = when (dept) {
    "خدمات وفنيين" -> trText("خدمات وفنيين", "Services & Technicians", isEn)
    "محلات ومراكز تجارية" -> trText("محلات ومراكز تجارية", "Stores & Shops", isEn)
    "مطاعم وكافيهات" -> trText("مطاعم وكافيهات", "Restaurants & Cafes", isEn)
    "مراكز وعيادات طبية" -> trText("مراكز وعيادات طبية", "Medical Centers & Clinics", isEn)
    "عقارات وشقق" -> trText("عقارات وشقق", "Real Estate & Apartments", isEn)
    else -> dept
}

internal fun bookingSubCategoryLabel(cat: String, isEn: Boolean): String = when (cat) {
    "صيانة عامة" -> trText("صيانة عامة", "General Maintenance", isEn)
    "كهرباء وطاقة شمسية" -> trText("كهرباء وطاقة شمسية", "Electrical & Solar", isEn)
    "سباكة ومياه" -> trText("سباكة ومياه", "Plumbing & Water", isEn)
    "تكييف وتبريد" -> trText("تكييف وتبريد", "AC & Cooling", isEn)
    "إلكترونيات وهواتف" -> trText("إلكترونيات وهواتف", "Electronics & Phones", isEn)
    "نجارة وأبواب" -> trText("نجارة وأبواب", "Carpentry & Doors", isEn)
    "أعمال دهان وديكور" -> trText("أعمال دهان وديكور", "Painting & Decor", isEn)
    "تسوق مواد غذائية" -> trText("تسوق مواد غذائية", "Grocery Shopping", isEn)
    "طلب قطع غيار" -> trText("طلب قطع غيار", "Spare Parts Order", isEn)
    "أدوات ومواد بناء" -> trText("أدوات ومواد بناء", "Building Materials", isEn)
    "أجهزة كهربائية ومنزلية" -> trText("أجهزة كهربائية ومنزلية", "Home Appliances", isEn)
    "ملابس ومستلزمات" -> trText("ملابس ومستلزمات", "Clothing & Essentials", isEn)
    "حجز طاولة وضيافة" -> trText("حجز طاولة وضيافة", "Table Reservation", isEn)
    "طلب وجبات مسبقة" -> trText("طلب وجبات مسبقة", "Pre-order Meals", isEn)
    "بوفيه ومناسبات" -> trText("بوفيه ومناسبات", "Buffet & Catering", isEn)
    "مشروبات ومخبوزات" -> trText("مشروبات ومخبوزات", "Drinks & Bakery", isEn)
    "كشف طبي عام" -> trText("كشف طبي عام", "General Consultation", isEn)
    "عيادة أسنان" -> trText("عيادة أسنان", "Dental Clinic", isEn)
    "فحص مختبري وتحاليل" -> trText("فحص مختبري وتحاليل", "Lab Tests", isEn)
    "علاج طبيعي وتمريض" -> trText("علاج طبيعي وتمريض", "Physiotherapy & Nursing", isEn)
    "استشارة طبية متخصصة" -> trText("استشارة طبية متخصصة", "Specialist Consultation", isEn)
    "معاينة شقة للإيجار" -> trText("معاينة شقة للإيجار", "Apartment Rental Viewing", isEn)
    "معاينة عقار للبيع" -> trText("معاينة عقار للبيع", "Property Sale Viewing", isEn)
    "حجز شقة مفروشة" -> trText("حجز شقة مفروشة", "Furnished Apartment Booking", isEn)
    "معاينة أراضي ومحلات" -> trText("معاينة أراضي ومحلات", "Land & Shop Viewing", isEn)
    else -> cat
}

@Composable
internal fun BookingDateTimePickerRow(
    selectedDate: String,
    selectedTime: String,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit
) {
    Text(
        text = tr("📅 تحديد موعد الحجز (التاريخ والوقت) *", "📅 Select Date & Time *"),
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedCard(
            onClick = onPickDate,
            modifier = Modifier.weight(1f).height(60.dp),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.outlinedCardColors(
                containerColor = if (selectedDate.isNotEmpty()) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface
            )
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(tr("التاريخ", "Date"), fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = if (selectedDate.isNotEmpty()) BookingUtils.formatBookingDate(selectedDate) else tr("اختر التاريخ", "Select Date"),
                        fontSize = 13.sp,
                        fontWeight = if (selectedDate.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                        color = if (selectedDate.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        OutlinedCard(
            onClick = onPickTime,
            modifier = Modifier.weight(1f).height(60.dp),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.outlinedCardColors(
                containerColor = if (selectedTime.isNotEmpty()) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface
            )
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(tr("الوقت", "Time"), fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = selectedTime.ifEmpty { tr("اختر الوقت", "Select Time") },
                        fontSize = 13.sp,
                        fontWeight = if (selectedTime.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                        color = if (selectedTime.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
internal fun BookingCreatedSuccessDialog(
    booking: BookingEntity,
    rawPin: String,
    isEn: Boolean,
    onConfirm: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onConfirm,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(tr("تم إنشاء الحجز بنجاح 🎉", "Booking Created Successfully 🎉"), fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    tr(
                        "تم توثيق طلب الحجز بنجاح. يرجى الاحتفاظ بالبيانات التالية لتتبع أو تعديل حجزك:",
                        "Your booking has been saved. Please keep these details to track or modify your booking:"
                    ),
                    fontSize = 13.sp
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tr("كود الحجز:", "Booking Code:"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            SelectionContainer {
                                Text(booking.bookingCode, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tr("كلمة السر الخاصة بالحجز:", "Booking PIN:"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            SelectionContainer {
                                Text(rawPin, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary, fontSize = 14.sp)
                            }
                        }
                    }
                }

                Text(
                    tr(
                        "⚠️ يمكنك التعديل أو الإلغاء فقط قبل 8 ساعات من موعد الحجز باستخدام رقم الهاتف وكلمة المرور.",
                        "⚠️ You can edit or cancel only at least 8 hours before the appointment using your phone number and PIN."
                    ),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val copyText = trText(
                        "كود الحجز: ${booking.bookingCode} | كلمة المرور: $rawPin",
                        "Booking Code: ${booking.bookingCode} | PIN: $rawPin",
                        isEn
                    )
                    clipboardManager.setText(AnnotatedString(copyText))
                    Toast.makeText(
                        context,
                        trText("تم نسخ بيانات الحجز للحافظة", "Booking details copied to clipboard", isEn),
                        Toast.LENGTH_SHORT
                    ).show()
                    onConfirm()
                }
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(tr("نسخ البيانات والانتقال لحجوزاتي", "Copy & Go to My Bookings"))
            }
        }
    )
}
