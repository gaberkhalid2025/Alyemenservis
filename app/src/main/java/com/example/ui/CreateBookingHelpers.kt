package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object BookingValidation {
    fun validateBookingFields(
        name: String,
        phone: String,
        address: String,
        password: String,
        isEn: Boolean = false
    ): List<String> {
        val missing = mutableListOf<String>()
        val cleanName = name.trim()
        val cleanPhone = phone.trim().replace(" ", "").replace("+", "")
        val cleanAddr = address.trim()
        val cleanPass = password.trim()

        if (cleanName.isEmpty()) missing.add(if (isEn) "Full name" else "الاسم الثلاثي بالكامل")
        val isValidYemeniPhone = cleanPhone.length == 9 && (
            cleanPhone.startsWith("77") ||
            cleanPhone.startsWith("73") ||
            cleanPhone.startsWith("71") ||
            cleanPhone.startsWith("70") ||
            cleanPhone.startsWith("78")
        )
        if (cleanPhone.isEmpty()) {
            missing.add(if (isEn) "Yemeni phone number" else "رقم الهاتف اليمني")
        } else if (!isValidYemeniPhone) {
            missing.add(
                if (isEn) "Invalid Yemeni phone number (9 digits starting with 77, 73, 71, 70, or 78)"
                else "رقم الهاتف اليمني غير صحيح (يجب أن يتكون من 9 أرقام ويبدأ بـ 77، 73، 71، 70، 78)"
            )
        }
        if (cleanAddr.isEmpty()) missing.add(if (isEn) "Address or neighborhood" else "العنوان أو مكان السكن والحي")
        if (cleanPass.isEmpty()) missing.add(if (isEn) "Booking PIN to save and manage your booking" else "كلمة المرور لحفظ الحجز والتعرف على الحساب")

        return missing
    }
}

internal val bookingDepartmentsList = listOf(
    "خدمات وفنيين",
    "محلات ومراكز تجارية",
    "مطاعم وكافيهات",
    "مراكز وعيادات طبية",
    "عقارات وشقق"
)

internal fun getBookingSubCategories(dept: String): List<String> = when (dept) {
    "خدمات وفنيين" -> listOf("صيانة عامة", "صيانة كهرباء", "سباكة ومياه", "تكييف وتبريد", "صيانة هواتف", "صيانة إلكترونيات", "أعمال جبس ودهان", "تنظيف ونظافة")
    "محلات ومراكز تجارية" -> listOf("تسوق مواد غذائية", "طلب قطع غيار", "أدوات ومواد بناء", "أجهزة كهربائية ومنزلية", "ملابس ومستلزمات")
    "مطاعم وكافيهات" -> listOf("حجز طاولة وضيافة", "طلب وجبات مسبقة", "بوفيه ومناسبات", "مشروبات ومخبوزات")
    "مراكز وعيادات طبية" -> listOf("كشف طبي عام", "عيادة أسنان", "فحص مختبري وتحاليل", "علاج طبيعي وتمريض", "استشارة طبية متخصصة")
    "عقارات وشقق" -> listOf("معاينة شقة للإيجار", "معاينة عقار للبيع", "حجز شقة مفروشة", "معاينة أراضي ومحلات")
    else -> listOf("صيانة عامة")
}

internal fun displayBookingDeptLabel(dept: String, isEn: Boolean): String = when (dept) {
    "خدمات وفنيين" -> trText("خدمات وفنيين", "Services & Technicians", isEn)
    "محلات ومراكز تجارية" -> trText("محلات ومراكز تجارية", "Stores & Shops", isEn)
    "مطاعم وكافيهات" -> trText("مطاعم وكافيهات", "Restaurants & Cafes", isEn)
    "مراكز وعيادات طبية" -> trText("مراكز وعيادات طبية", "Medical Centers & Clinics", isEn)
    "عقارات وشقق" -> trText("عقارات وشقق", "Real Estate & Apartments", isEn)
    else -> localizeServiceName(dept, isEn)
}

internal fun displayBookingSubCategoryLabel(cat: String, isEn: Boolean): String = when (cat) {
    "صيانة عامة" -> trText("صيانة عامة", "General Maintenance", isEn)
    "صيانة كهرباء" -> trText("صيانة كهرباء", "Electrical Maintenance", isEn)
    "سباكة ومياه" -> trText("سباكة ومياه", "Plumbing & Water", isEn)
    "تكييف وتبريد" -> trText("تكييف وتبريد", "AC & Cooling", isEn)
    "صيانة هواتف" -> trText("صيانة هواتف", "Phone Repair", isEn)
    "صيانة إلكترونيات" -> trText("صيانة إلكترونيات", "Electronics Repair", isEn)
    "أعمال جبس ودهان" -> trText("أعمال جبس ودهان", "Gypsum & Painting", isEn)
    "تنظيف ونظافة" -> trText("تنظيف ونظافة", "Cleaning Services", isEn)
    "تسوق مواد غذائية" -> trText("تسوق مواد غذائية", "Grocery Shopping", isEn)
    "طلب قطع غيار" -> trText("طلب قطع غيار", "Spare Parts Order", isEn)
    "أدوات ومواد بناء" -> trText("أدوات ومواد بناء", "Building Materials & Tools", isEn)
    "أجهزة كهربائية ومنزلية" -> trText("أجهزة كهربائية ومنزلية", "Home Appliances", isEn)
    "ملابس ومستلزمات" -> trText("ملابس ومستلزمات", "Clothing & Supplies", isEn)
    "حجز طاولة وضيافة" -> trText("حجز طاولة وضيافة", "Table Reservation", isEn)
    "طلب وجبات مسبقة" -> trText("طلب وجبات مسبقة", "Pre-order Meals", isEn)
    "بوفيه ومناسبات" -> trText("بوفيه ومناسبات", "Buffet & Catering", isEn)
    "مشروبات ومخبوزات" -> trText("مشروبات ومخبوزات", "Drinks & Bakery", isEn)
    "كشف طبي عام" -> trText("كشف طبي عام", "General Checkup", isEn)
    "عيادة أسنان" -> trText("عيادة أسنان", "Dental Clinic", isEn)
    "فحص مختبري وتحاليل" -> trText("فحص مختبري وتحاليل", "Lab Tests & Analysis", isEn)
    "علاج طبيعي وتمريض" -> trText("علاج طبيعي وتمريض", "Physiotherapy & Nursing", isEn)
    "استشارة طبية متخصصة" -> trText("استشارة طبية متخصصة", "Specialist Consultation", isEn)
    "معاينة شقة للإيجار" -> trText("معاينة شقة للإيجار", "Apartment Viewing (Rent)", isEn)
    "معاينة عقار للبيع" -> trText("معاينة عقار للبيع", "Property Viewing (Sale)", isEn)
    "حجز شقة مفروشة" -> trText("حجز شقة مفروشة", "Furnished Apartment", isEn)
    "معاينة أراضي ومحلات" -> trText("معاينة أراضي ومحلات", "Land & Shop Viewing", isEn)
    else -> localizeServiceName(cat, isEn)
}

@Composable
internal fun BookingHeaderInfoCard(providerName: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                    text = if (providerName.isNotBlank()) tr("حجز موعد مع: $providerName", "Book with: $providerName") else tr("حجز موعد خدمة فنية مباشرة", "Book a Direct Service Appointment"),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = tr("أدخل بياناتك بدقة لتأكيد وتوثيق الحجز", "Enter your details accurately to confirm your booking"),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun BookingDateAndTimeRow(
    selectedDate: String,
    selectedTime: String,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit
) {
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
                        text = if (selectedDate.isNotEmpty()) com.example.utils.BookingUtils.formatBookingDate(selectedDate) else tr("اختر التاريخ", "Pick date"),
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
                        text = selectedTime.ifEmpty { tr("اختر الوقت", "Pick time") },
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
internal fun BookingErrorBanner(errorMessage: String?) {
    AnimatedVisibility(visible = errorMessage != null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFEF4444).copy(alpha = 0.12f))
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFFEF4444))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = errorMessage ?: "", color = Color(0xFFEF4444), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
