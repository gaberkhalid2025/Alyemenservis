package com.example.ui.screens.entities

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.domain.YemenCities
import com.example.ui.*
import com.example.ui.components.SmartAsyncImage
import com.example.ui.helpers.AppPreferenceHelper
import com.example.utils.LandmarkAddress
import com.example.utils.VisualThemePalette
import com.example.utils.safeStartActivity

@Composable
internal fun ProfileRealEstateTabs(
    selectedTab: Int,
    property: PropertyEntity?,
    mergedProducts: List<ProductEntity>,
    mergedGalleryUrls: List<String>,
    entityDescription: String,
    entityPhone: String,
    isEn: Boolean,
    noMoreDetailsMsg: String,
    themeColors: VisualThemePalette,
    context: Context,
    onRequestBooking: () -> Unit
) {
    when (selectedTab) {
        0 -> {
            ProfileInfoCard(
                title = tr("📐 تفاصيل ومواصفات العقار", "📐 Property Details & Specs"),
                lines = listOfNotNull(
                    entityDescription,
                    property?.let { p ->
                        if (p.price > 0) tr("💰 السعر: ${p.price.toInt()} ${p.currency}", "💰 Price: ${p.price.toInt()} ${p.currency}") else null
                    },
                    property?.type?.takeIf { it.isNotBlank() }?.let {
                        val offerType = if (it == "rent") tr("إيجار", "Rent") else tr("بيع / تمليك", "Sale")
                        tr("📄 نوع العرض: $offerType", "📄 Offer Type: $offerType")
                    },
                    property?.propertyType?.takeIf { it.isNotBlank() }?.let { typeCode ->
                        val typeLabel = when (typeCode.lowercase()) {
                            "apartment" -> tr("شقة", "Apartment")
                            "house", "villa" -> tr("بيت / فيلا", "House / Villa")
                            "land" -> tr("أرض", "Land")
                            "shop", "commercial" -> tr("محل / تجاري", "Shop / Commercial")
                            else -> typeCode
                        }
                        tr("🏠 نوع العقار: $typeLabel", "🏠 Property Type: $typeLabel")
                    },
                    property?.localNeighborhood?.takeIf { it.isNotBlank() }?.let { tr("📍 الحي / المنطقة: $it", "📍 District: $it") },
                    property?.cityId?.takeIf { it.isNotBlank() }?.let { tr("🏙️ المدينة: ${localizeCityName(it, isEn)}", "🏙️ City: ${localizeCityName(it, isEn)}") }
                ),
                themeColors = themeColors
            )
        }
        1 -> {
            if (mergedGalleryUrls.isEmpty()) {
                EmptyStateBox(tr("لا توجد صور مضافة لهذا العقار حالياً.", "No photos added for this property yet."), themeColors)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(mergedGalleryUrls) { img ->
                        Card(modifier = Modifier.size(145.dp), shape = RoundedCornerShape(12.dp)) {
                            SmartAsyncImage(model = img, contentDescription = tr("صورة العقار", "Property photo"), modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
        2 -> {
            val propCity = property?.cityId?.takeIf { it.isNotBlank() }?.let { localizeCityName(YemenCities.getCityNameById(it), isEn) } ?: tr("اليمن", "Yemen")
            ProfileInfoCard(
                title = tr("🗺️ الموقع على الخريطة", "🗺️ Map Location"),
                lines = listOf(
                    tr("• المدينة: $propCity", "• City: $propCity"),
                    tr("• الحي / المنطقة: ${property?.localNeighborhood?.ifBlank { tr("غير محدد", "Unspecified") } ?: tr("غير محدد", "Unspecified")}", "• District: ${property?.localNeighborhood?.ifBlank { tr("غير محدد", "Unspecified") } ?: tr("غير محدد", "Unspecified")}"),
                    if (property != null && LandmarkAddress.isValid(property.latitude, property.longitude)) {
                        tr("📍 الإحداثيات: ${property.latitude}, ${property.longitude}", "📍 Coordinates: ${property.latitude}, ${property.longitude}")
                    } else {
                        tr("📍 يرجى التواصل مع المعلن لتحديد الموقع الدقيق للمعاينة", "📍 Contact the advertiser for exact viewing directions")
                    }
                ),
                themeColors = themeColors
            )
        }
        3 -> {
            if (mergedProducts.isEmpty()) {
                ProfileInfoCard(
                    title = tr("🏢 العقارات والوحدات الإضافية", "🏢 Additional Properties & Units"),
                    lines = listOf(tr("تواصل مع المكتب العقاري لطلب قائمة العقارات والوحدات المتاحة والمعاينة الميدانية.", "Contact the real estate office for more available units and viewings.")),
                    themeColors = themeColors
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    mergedProducts.forEach { prod ->
                        ProfileProductCard(product = prod, themeColors = themeColors)
                    }
                }
            }
        }
        4 -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("📞 التواصل وطلب المعاينة", "📞 Contact & Request Viewing"), fontWeight = FontWeight.Bold, color = themeColors.accent, fontSize = 14.sp)
                    if (entityPhone.isNotBlank()) {
                        Text(tr("رقم المعلن: $entityPhone", "Advertiser phone: $entityPhone"), color = themeColors.textPrimary, fontSize = 12.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onRequestBooking,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(tr("طلب معاينة 👁️", "Request Viewing 👁️"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        if (entityPhone.isNotBlank()) {
                            Button(
                                onClick = {
                                    context.safeStartActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:$entityPhone")),
                                        trText("تعذر فتح تطبيق الاتصال", "Could not open phone app", isEn)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(tr("اتصال 📞", "Call 📞"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
        else -> EmptyStateBox(noMoreDetailsMsg, themeColors)
    }
}

@Composable
internal fun ProfileJobTabs(
    selectedTab: Int,
    job: JobEntity?,
    entityDescription: String,
    entityPhone: String,
    isEn: Boolean,
    noMoreDetailsMsg: String,
    themeColors: VisualThemePalette,
    context: Context
) {
    when (selectedTab) {
        0 -> ProfileInfoCard(tr("📋 وصف الوظيفة", "📋 Job Description"), listOf(job?.description?.ifBlank { entityDescription } ?: entityDescription), themeColors)
        1 -> ProfileInfoCard(tr("🎓 المتطلبات والمؤهلات", "🎓 Requirements & Qualifications"), listOf(job?.requirements?.ifBlank { tr("الالتزام والخبرة المناسبة في مجال العمل.", "Commitment and relevant experience in the field.") } ?: tr("الالتزام والخبرة المناسبة في مجال العمل.", "Commitment and relevant experience in the field.")), themeColors)
        2 -> ProfileInfoCard(tr("💼 المزايا والراتب", "💼 Benefits & Salary"), listOf(tr("💰 الراتب / الحوافز: ${job?.salary?.ifBlank { tr("يُحدد بعد المقابلة", "Discussed after interview") } ?: tr("يُحدد بعد المقابلة", "Discussed after interview")}", "💰 Salary / Benefits: ${job?.salary?.ifBlank { tr("يُحدد بعد المقابلة", "Discussed after interview") } ?: tr("يُحدد بعد المقابلة", "Discussed after interview")}")), themeColors)
        3 -> ProfileInfoCard(tr("🏢 معلومات الشركة", "🏢 Company Information"), listOf(tr("• المنشأة: ${job?.companyName?.ifBlank { tr("شركة معلنة", "Hiring Company") } ?: tr("شركة معلنة", "Hiring Company")}", "• Company: ${job?.companyName?.ifBlank { tr("شركة معلنة", "Hiring Company") } ?: tr("شركة معلنة", "Hiring Company")}"), tr("• الموقع: ${job?.address?.ifBlank { localizeCityName(job.cityId, isEn) } ?: tr("اليمن", "Yemen")}", "• Location: ${job?.address?.ifBlank { localizeCityName(job.cityId, isEn) } ?: tr("اليمن", "Yemen")}")), themeColors)
        4 -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, themeColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("⚡ طريقة التقديم", "⚡ How to Apply"), fontWeight = FontWeight.Bold, color = themeColors.accent, fontSize = 14.sp)
                    Text(tr("أرسل سيرتك الذاتية أو تواصل مباشرة مع صاحب العمل.", "Send your CV or contact the employer directly."), color = themeColors.textSecondary, fontSize = 12.sp)
                    val cleanPhone = AppPreferenceHelper.normalizePhoneNumber(entityPhone)
                    if (cleanPhone.isNotBlank()) {
                        Button(
                            onClick = {
                                val waNum = if (cleanPhone.startsWith("967")) cleanPhone else "967$cleanPhone"
                                context.safeStartActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waNum")),
                                    trText("تعذر فتح تطبيق واتساب", "Could not open WhatsApp", isEn)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF06B6D4)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(tr("تقديم عبر واتساب 📄", "Apply via WhatsApp 📄"), color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        else -> EmptyStateBox(noMoreDetailsMsg, themeColors)
    }
}

@Composable
internal fun ProfileGeneralTabs(
    selectedTab: Int,
    mergedProducts: List<ProductEntity>,
    entityReviews: List<RatingEntity>,
    entityDescription: String,
    workingHours: String,
    isOwner: Boolean,
    noMoreDetailsMsg: String,
    themeColors: VisualThemePalette,
    onAddReviewClick: () -> Unit
) {
    when (selectedTab) {
        0 -> {
            if (mergedProducts.isEmpty()) {
                ProfileInfoCard(tr("🛠️ الخدمات", "🛠️ Services"), listOf(entityDescription), themeColors)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    mergedProducts.forEach { ProfileProductCard(product = it, themeColors = themeColors) }
                }
            }
        }
        1 -> ProfileReviewsSection(entityReviews, themeColors, isOwner, onAddReviewClick)
        2 -> ProfileInfoCard(tr("ℹ️ عن المنشأة", "ℹ️ About"), listOf(entityDescription), themeColors)
        3 -> ProfileInfoCard(tr("⏰ أوقات العمل", "⏰ Working Hours"), listOf(tr("ساعات الدوام: $workingHours", "Hours: $workingHours")), themeColors)
        else -> EmptyStateBox(noMoreDetailsMsg, themeColors)
    }
}
