package com.example.ui.screens.entities

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.domain.entities.DoctorItem
import com.example.ui.*
import com.example.utils.VisualThemePalette

@Composable
internal fun ProfileReviewsSection(
    entityReviews: List<RatingEntity>,
    themeColors: VisualThemePalette,
    isOwner: Boolean,
    onAddReviewClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(tr("التقييمات وآراء العملاء ⭐", "Customer Reviews ⭐"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
            if (!isOwner) {
                Button(
                    onClick = onAddReviewClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFA000)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(tr("أضف تقييمك ⭐", "Add Review ⭐"), fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (entityReviews.isEmpty()) {
            EmptyStateBox(tr("لا توجد تقييمات مسجلة بعد. كن أول من يكتب تقييماً!", "No reviews yet. Be the first to leave a review!"), themeColors)
        } else {
            entityReviews.forEach { review ->
                ProfileReviewCard(review = review, themeColors = themeColors)
            }
        }
    }
}

@Composable
internal fun ProfileInfoCard(
    title: String,
    lines: List<String>,
    themeColors: VisualThemePalette
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, themeColors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = themeColors.accent, fontSize = 13.5.sp)
            lines.filter { it.isNotBlank() }.forEach { line ->
                Text(text = line, color = themeColors.textPrimary, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
internal fun ProfileStoreRestaurantTabs(
    selectedTab: Int,
    entityType: ProfileEntityType,
    store: StoreEntity?,
    mergedProducts: List<ProductEntity>,
    specialOffers: List<SpecialOfferEntity>,
    entityReviews: List<RatingEntity>,
    entityDescription: String,
    workingHours: String,
    isEn: Boolean,
    isOwner: Boolean,
    noMoreDetailsMsg: String,
    themeColors: VisualThemePalette,
    onAddReviewClick: () -> Unit
) {
    when (selectedTab) {
        0 -> {
            if (mergedProducts.isEmpty()) {
                EmptyStateBox(tr("لا توجد أصناف مدرجة في القائمة حالياً.", "No items listed yet."), themeColors)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    mergedProducts.forEach { prod ->
                        ProfileProductCard(product = prod, themeColors = themeColors)
                    }
                }
            }
        }
        1 -> {
            val activeOffers = specialOffers.filter { it.isEnabled }
            val productOffers = mergedProducts.filter { it.isOffer || it.discountPercent > 0 }
            if (activeOffers.isEmpty() && productOffers.isEmpty()) {
                EmptyStateBox(tr("لا توجد عروض أو خصومات نشطة حالياً.", "No active offers or discounts right now."), themeColors)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeOffers.forEach { offer ->
                        ProfileInfoCard(
                            title = "🏷️ ${offer.title.ifBlank { tr("عرض خاص", "Special Offer") }}",
                            lines = listOfNotNull(
                                offer.description.takeIf { it.isNotBlank() },
                                offer.discountPercent.takeIf { it > 0 }?.let { tr("نسبة الخصم: $it%", "Discount: $it%") },
                                offer.couponCode.takeIf { it.isNotBlank() }?.let { tr("كود الكوبون: $it", "Coupon code: $it") }
                            ),
                            themeColors = themeColors
                        )
                    }
                    productOffers.forEach { prod ->
                        ProfileProductCard(product = prod, themeColors = themeColors)
                    }
                }
            }
        }
        2 -> ProfileReviewsSection(entityReviews, themeColors, isOwner, onAddReviewClick)
        3 -> {
            val cityDisplay = localizeCityName(store?.cityId?.ifBlank { "صنعاء" } ?: "صنعاء", isEn)
            val hoodDisplay = store?.localNeighborhood?.ifBlank { tr("جميع الأحياء", "All Districts") } ?: tr("جميع الأحياء", "All Districts")
            ProfileInfoCard(
                title = if (entityType == ProfileEntityType.RESTAURANT) tr("🛵 التوصيل ومناطق التغطية", "🛵 Delivery & Coverage Areas") else tr("🚚 سياسة التوصيل والضمان", "🚚 Delivery & Warranty Policy"),
                lines = listOf(
                    tr("• المنطقة الرئيسية: $cityDisplay - $hoodDisplay", "• Main Area: $cityDisplay - $hoodDisplay"),
                    tr("• توصيل سريع ومنسق مع العميل فور تأكيد الطلب", "• Fast delivery coordinated after order confirmation"),
                    tr("• إمكانية الاستلام المباشر أو التوصيل للعنوان", "• Store pickup or direct delivery available")
                ),
                themeColors = themeColors
            )
        }
        4 -> {
            if (entityType == ProfileEntityType.RESTAURANT) {
                ProfileInfoCard(
                    title = tr("⏰ أوقات العمل", "⏰ Working Hours"),
                    lines = listOf(
                        tr("• ساعات العمل: $workingHours", "• Hours: $workingHours"),
                        if (store?.isActive != false) tr("🟢 مفتوح ويستقبل الطلبات الآن", "🟢 Open and accepting orders") else tr("🔴 مغلق مؤقتاً", "🔴 Temporarily closed")
                    ),
                    themeColors = themeColors
                )
            } else {
                ProfileInfoCard(
                    title = tr("💳 طرق الدفع المعتمدة", "💳 Accepted Payment Methods"),
                    lines = listOf(
                        tr("• الدفع نقداً عند الاستلام", "• Cash on delivery"),
                        tr("• المحافظ الإلكترونية المعتمدة والتحويل البنكي حسب الاتفاق مع المتجر", "• Local e-wallets & bank transfers as agreed with the store")
                    ),
                    themeColors = themeColors
                )
            }
        }
        5 -> {
            val cityDisplay = localizeCityName(store?.cityId.orEmpty(), isEn)
            ProfileInfoCard(
                title = if (entityType == ProfileEntityType.RESTAURANT) tr("🏪 عن المطعم", "🏪 About the Restaurant") else tr("🏬 عن المتجر", "🏬 About the Store"),
                lines = listOf(
                    entityDescription,
                    tr("📍 العنوان: $cityDisplay - ${store?.localNeighborhood.orEmpty()}", "📍 Address: $cityDisplay - ${store?.localNeighborhood.orEmpty()}"),
                    tr("⏰ ساعات الدوام: $workingHours", "⏰ Working hours: $workingHours")
                ),
                themeColors = themeColors
            )
        }
        else -> EmptyStateBox(noMoreDetailsMsg, themeColors)
    }
}

@Composable
internal fun ProfileMedicalTabs(
    selectedTab: Int,
    provider: ProviderEntity?,
    store: StoreEntity?,
    mergedProducts: List<ProductEntity>,
    doctors: List<DoctorItem>,
    entityReviews: List<RatingEntity>,
    entityDescription: String,
    workingHours: String,
    isEn: Boolean,
    isOwner: Boolean,
    noMoreDetailsMsg: String,
    themeColors: VisualThemePalette,
    onAddReviewClick: () -> Unit,
    onRequestBooking: () -> Unit
) {
    when (selectedTab) {
        0 -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ProfileInfoCard(
                    title = tr("🩺 العيادات والتخصصات المتوفرة", "🩺 Available Clinics & Specialties"),
                    lines = listOf(entityDescription),
                    themeColors = themeColors
                )
                if (mergedProducts.isEmpty()) {
                    EmptyStateBox(tr("لم تتم إضافة قائمة فحوصات أو خدمات طبية بعد.", "No medical tests or services listed yet."), themeColors)
                } else {
                    mergedProducts.forEach { prod ->
                        ProfileProductCard(product = prod, themeColors = themeColors)
                    }
                }
            }
        }
        1 -> {
            if (doctors.isEmpty()) {
                EmptyStateBox(tr("لم يتم تسجيل أطباء في هذا المركز بعد.", "No doctors registered at this center yet."), themeColors)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    doctors.forEach { doc ->
                        ProfileInfoCard(
                            title = tr("👨‍⚕️ د. ${doc.name}", "👨‍⚕️ Dr. ${doc.name}"),
                            lines = listOfNotNull(
                                doc.specialty.takeIf { it.isNotBlank() }?.let { tr("التخصص: $it", "Specialty: $it") },
                                doc.workingHours.takeIf { it.isNotBlank() }?.let { tr("أوقات الدوام: $it", "Hours: $it") }
                            ),
                            themeColors = themeColors
                        )
                    }
                }
            }
        }
        2 -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(tr("📅 حجز موعد طبي مباشر", "📅 Book a Medical Appointment"), fontWeight = FontWeight.Bold, color = themeColors.accent, fontSize = 14.sp)
                    Text(
                        tr("يمكنك تحديد الموعد والعيادة المناسبة مباشرة والتواصل الفوري مع المركز.", "Choose your preferred clinic and time and connect directly with the center."),
                        color = themeColors.textSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onRequestBooking,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(tr("تأكيد حجز موعد الآن 🩺", "Book Appointment Now 🩺"), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        3 -> {
            val labServices = mergedProducts.filter {
                it.name.contains("مختبر") || it.name.contains("أشعة") || it.name.contains("فحص") || it.category.contains("lab", ignoreCase = true)
            }
            if (labServices.isEmpty()) {
                ProfileInfoCard(
                    title = tr("🔬 المختبر والأشعة والتشخيص", "🔬 Lab, Radiology & Diagnostics"),
                    lines = listOf(tr("تتوفر خدمات المختبر والفحوصات الطبية — تواصل مع المركز للاستفسار عن التفاصيل والأسعار.", "Lab and diagnostic services are available — contact the center for details and pricing.")),
                    themeColors = themeColors
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    labServices.forEach { prod ->
                        ProfileProductCard(product = prod, themeColors = themeColors)
                    }
                }
            }
        }
        4 -> {
            ProfileInfoCard(
                title = tr("🚨 الطوارئ وأوقات العمل", "🚨 Emergency & Working Hours"),
                lines = listOf(
                    tr("• ساعات الدوام: $workingHours", "• Hours: $workingHours"),
                    if (store?.isActive != false && provider?.isAvailable != false) tr("🟢 المركز متاح لاستقبال الحالات والمراجعين", "🟢 Open for patients and visitors") else tr("⚪ خارج ساعات العمل حالياً", "⚪ Currently closed")
                ),
                themeColors = themeColors
            )
        }
        5 -> ProfileReviewsSection(entityReviews, themeColors, isOwner, onAddReviewClick)
        6 -> {
            val locCity = localizeCityName(store?.cityId ?: provider?.area ?: "اليمن", isEn)
            ProfileInfoCard(
                title = tr("🏥 عن المركز الطبي", "🏥 About the Medical Center"),
                lines = listOf(
                    entityDescription,
                    tr("📍 الموقع: $locCity - ${store?.localNeighborhood ?: provider?.localNeighborhood ?: ""}", "📍 Location: $locCity - ${store?.localNeighborhood ?: provider?.localNeighborhood ?: ""}"),
                    if (!store?.medicalLicenseNo.isNullOrBlank()) tr("📜 رقم الترخيص الطبي: ${store?.medicalLicenseNo}", "📜 Medical License: ${store?.medicalLicenseNo}") else ""
                ),
                themeColors = themeColors
            )
        }
        else -> EmptyStateBox(noMoreDetailsMsg, themeColors)
    }
}
