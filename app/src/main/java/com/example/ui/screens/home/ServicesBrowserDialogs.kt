package com.example.ui.screens.home

import android.content.Context
import com.example.ui.*
import android.content.Intent
import android.net.Uri
import com.example.utils.safeStartActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.CityEntity
import com.example.data.JobEntity
import com.example.data.PropertyEntity
import com.example.data.StoreEntity
import com.example.ui.screens.home.extensions.isMedicalCenter
import com.example.ui.screens.home.extensions.isRestaurantOrCafe
import com.example.ui.MainViewModel
import com.example.ui.theme.OnColorDark
import com.example.ui.theme.OnColorLight
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.utils.VisualThemePalette

/**
 * 🛠️ ServicesBrowserDialogs - النوافذ الحوارية لتفاصيل المتاجر والعقارات والتصفية المتقدمة
 */

@Composable
fun FilterPanelDialog(
    cities: List<CityEntity>,
    selectedCityId: String,
    onSelectCity: (String) -> Unit,
    isVipOnly: Boolean,
    onToggleVip: (Boolean) -> Unit,
    isAvailableOnly: Boolean,
    onToggleAvailable: (Boolean) -> Unit,
    radiusKm: Int,
    onRadiusChange: (Int) -> Unit,
    neighborhood: String,
    onNeighborhoodChange: (String) -> Unit,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, themeColors.accent),
            modifier = Modifier.fillMaxWidth().padding(8.dp)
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
                    Text(tr("⚙️ تصفية النتائج المتقدمة", "⚙️ Advanced Filters"), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = tr("إغلاق", "Close"), tint = StatusError)
                    }
                }

                // Neighborhood Input
                OutlinedTextField(
                    value = neighborhood,
                    onValueChange = onNeighborhoodChange,
                    label = { Text(tr("الحي / الشارع السكني", "Neighborhood / Street"), fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeColors.textPrimary,
                        unfocusedTextColor = themeColors.textPrimary,
                        focusedBorderColor = themeColors.accent,
                        unfocusedBorderColor = themeColors.border
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Switches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tr("⭐ الفنيون المميزون فقط (VIP)", "⭐ VIP Providers Only"), fontSize = 11.sp, color = themeColors.textPrimary)
                    Switch(
                        checked = isVipOnly,
                        onCheckedChange = onToggleVip,
                        colors = SwitchDefaults.colors(checkedThumbColor = themeColors.accent)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tr("🟢 المتاحون للعمل الآن فقط", "🟢 Available Now Only"), fontSize = 11.sp, color = themeColors.textPrimary)
                    Switch(
                        checked = isAvailableOnly,
                        onCheckedChange = onToggleAvailable,
                        colors = SwitchDefaults.colors(checkedThumbColor = themeColors.accent)
                    )
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(tr("تطبيق الفلاتر ✅", "Apply Filters ✅"), color = OnColorDark, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun StoreQuickDetailsDialog(
    store: StoreEntity,
    context: Context,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit,
    onOpenDetails: () -> Unit = {}
) {
    val isEn = isEnglish()
    val isRest = store.isRestaurantOrCafe()
    val isMed = store.isMedicalCenter()
    val typeIcon = when {
        isMed -> "🏥"
        isRest -> "🍽️"
        else -> "🏪"
    }
    val typeTitle = when {
        isMed -> trText("مركز طبي / عيادة", "Medical Center / Clinic", isEn)
        isRest -> trText("مطعم / كافيه", "Restaurant / Cafe", isEn)
        else -> trText("متجر تجاري", "Commercial Store", isEn)
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, themeColors.accent),
            modifier = Modifier.fillMaxWidth().padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("$typeIcon ${store.name}", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = tr("إغلاق", "Close"), tint = StatusError)
                    }
                }

                if (store.coverImage.isNotEmpty()) {
                    com.example.ui.components.SmartAsyncImage(
                        model = store.coverImage,
                        contentDescription = store.name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop,
                        fallbackEmoji = typeIcon
                    )
                }

                Text(tr("نوع المنشأة: $typeTitle", "Business Type: $typeTitle"), fontSize = 11.5.sp, color = themeColors.accent, fontWeight = FontWeight.SemiBold)
                if (store.ownerName.isNotEmpty()) {
                    Text(tr("المالك / المدير: ${store.ownerName}", "Owner / Manager: ${store.ownerName}"), fontSize = 11.5.sp, color = themeColors.textPrimary)
                }
                Text(tr("الموقع: ${localizeCityName(store.cityId, isEn)} - ${store.localNeighborhood}", "Location: ${localizeCityName(store.cityId, isEn)} - ${store.localNeighborhood}"), fontSize = 11.sp, color = themeColors.textSecondary)
                if (store.workingHours.isNotEmpty()) {
                    Text(tr("أوقات العمل: ${store.workingHours}", "Hours: ${store.workingHours}"), fontSize = 10.5.sp, color = themeColors.textSecondary)
                }
                if (store.description.isNotEmpty()) {
                    Text(store.description, fontSize = 10.5.sp, color = themeColors.textSecondary)
                }

                Button(
                    onClick = onOpenDetails,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = OnColorDark)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(tr("🛒 عرض صفحة المتجر والمنتجات بالكامل", "🛒 View Full Store & Products"), color = OnColorDark, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }

                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${store.phone}"))
                        context.safeStartActivity(intent, trText("تعذر فتح تطبيق الاتصال", "Unable to open phone app", isEn))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Phone, contentDescription = null, tint = OnColorLight)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(tr("اتصال مباشر (${store.phone})", "Direct Call (${store.phone})"), color = OnColorLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun PropertyQuickDetailsDialog(
    property: PropertyEntity,
    context: Context,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    val isEn = isEnglish()
    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, themeColors.accent),
            modifier = Modifier.fillMaxWidth().padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🏡 ${property.title}", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = tr("إغلاق", "Close"), tint = StatusError)
                    }
                }

                if (property.images.isNotEmpty()) {
                    com.example.ui.components.SmartAsyncImage(
                        model = property.images.first(),
                        contentDescription = property.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop,
                        fallbackEmoji = "🏡"
                    )
                }

                Text(tr("السعر: ${com.example.utils.formatCurrencyWithUnit(property.price, property.currency)}", "Price: ${com.example.utils.formatCurrencyWithUnit(property.price, property.currency)}"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                val contractLabel = if (property.type.equals("sale", ignoreCase = true) || property.type.contains("بيع")) {
                    trText("بيع / تمليك", "For Sale", isEn)
                } else {
                    trText("إيجار", "For Rent", isEn)
                }
                Text(tr("النوع: ${property.propertyType} ($contractLabel)", "Type: ${property.propertyType} ($contractLabel)"), fontSize = 11.sp, color = themeColors.textPrimary)
                Text(tr("الموقع: ${localizeCityName(property.cityId, isEn)} - ${property.localNeighborhood}", "Location: ${localizeCityName(property.cityId, isEn)} - ${property.localNeighborhood}"), fontSize = 11.sp, color = themeColors.textSecondary)

                if (property.phone.isNotBlank()) {
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${property.phone}"))
                            context.safeStartActivity(intent, trText("تعذر فتح تطبيق الاتصال", "Unable to open phone app", isEn))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = OnColorLight)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(tr("اتصال بصاحب العقار (${property.phone})", "Call Owner (${property.phone})"), color = OnColorLight, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun JobQuickDetailsDialog(
    job: JobEntity,
    context: Context,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit,
    onApply: () -> Unit = {}
) {
    val isEn = isEnglish()
    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, themeColors.accent),
            modifier = Modifier.fillMaxWidth().padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("💼 ${job.title}", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = tr("إغلاق", "Close"), tint = StatusError)
                    }
                }

                Text(tr("جهة العمل: ${job.companyName}", "Company: ${job.companyName}"), fontSize = 11.5.sp, color = themeColors.textPrimary, fontWeight = FontWeight.Bold)
                Text(tr("الراتب المتوقع: ${job.salary}", "Expected Salary: ${job.salary}"), fontSize = 11.sp, color = themeColors.accent)
                Text(tr("الموقع والنوع: ${localizeCityName(job.cityId, isEn)} - ${job.jobType}", "Location & Type: ${localizeCityName(job.cityId, isEn)} - ${job.jobType}"), fontSize = 11.sp, color = themeColors.textSecondary)
                if (job.description.isNotEmpty()) {
                    Text(tr("تفاصيل الوظيفة:\n${job.description}", "Job Details:\n${job.description}"), fontSize = 10.5.sp, color = themeColors.textSecondary)
                }

                Button(
                    onClick = {
                        onApply()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = OnColorDark)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(tr("التقديم على هذه الوظيفة 📩", "Apply for This Job 📩"), color = OnColorDark, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                }

                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${job.phone}"))
                        context.safeStartActivity(intent, trText("تعذر فتح تطبيق الاتصال", "Unable to open phone app", isEn))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Phone, contentDescription = null, tint = OnColorLight)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(tr("اتصال مباشر (${job.phone})", "Direct Call (${job.phone})"), color = OnColorLight, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                }
            }
        }
    }
}
