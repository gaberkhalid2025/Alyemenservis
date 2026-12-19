package com.example.ui.screens.entities

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Intent
import android.net.Uri
import com.example.utils.safeStartActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import com.example.ui.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.data.repositories.DashboardExtensionsRepositoryImpl
import com.example.data.repositories.GalleryRepositoryImpl
import com.example.data.repositories.MedicalRepository
import com.example.data.repositories.ProductsRepositoryImpl
import com.example.domain.entities.DoctorItem
import com.example.domain.entities.GalleryAlbumEntity
import com.example.domain.entities.ProductItemEntity
import com.example.ui.components.SmartAsyncImage
import com.example.ui.helpers.AppPreferenceHelper
import com.example.utils.VisualThemePalette
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun EmptyStateBox(msg: String, themeColors: VisualThemePalette) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
            .background(themeColors.surface.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = msg, color = themeColors.textSecondary, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun ProfileTabContent(
    selectedTab: Int,
    entityType: ProfileEntityType,
    provider: ProviderEntity?,
    store: StoreEntity?,
    property: PropertyEntity?,
    job: JobEntity?,
    products: List<ProductEntity>,
    entityReviews: List<RatingEntity>,
    entityDescription: String,
    themeColors: VisualThemePalette,
    isOwner: Boolean = false,
    onAddReviewClick: () -> Unit,
    onRequestBooking: () -> Unit = {},
    onOpenMapClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    val entityId = provider?.id ?: store?.id ?: property?.id ?: job?.id ?: ""
    val entityPhone = provider?.phone ?: store?.phone ?: property?.phone ?: job?.phone ?: ""
    val workingHours = store?.workingHours?.ifBlank { tr("9:00 ص – 10:00 م", "9:00 AM – 10:00 PM") }
        ?: tr("8:00 ص – 10:00 م", "8:00 AM – 10:00 PM")

    val galleryAlbums by remember(entityId, context) {
        GalleryRepositoryImpl(context.applicationContext).getOwnerGallery(entityId)
    }.collectAsStateWithLifecycle(initialValue = emptyList<GalleryAlbumEntity>())

    val ownerProducts by remember(entityId, context) {
        ProductsRepositoryImpl(context.applicationContext).getOwnerProducts(entityId)
    }.collectAsStateWithLifecycle(initialValue = emptyList<ProductItemEntity>())

    val specialOffers by remember(entityId) {
        DashboardExtensionsRepositoryImpl().getSpecialOffers(entityId)
    }.collectAsStateWithLifecycle(initialValue = emptyList<SpecialOfferEntity>())

    val doctors by remember(entityId, context) {
        MedicalRepository(
            FirebaseFirestore.getInstance(),
            LocalAppCacheManager(context.applicationContext)
        ).getDoctors(entityId)
    }.collectAsStateWithLifecycle(initialValue = emptyList<DoctorItem>())

    val mergedProducts = remember(products, ownerProducts, entityId) {
        val fromGlobal = products.filter { it.storeId == entityId }
        val existingIds = fromGlobal.map { it.id }.toSet()
        val extra = ownerProducts.filter { it.id !in existingIds }.map { p ->
            ProductEntity(
                id = p.id,
                storeId = p.ownerId,
                name = p.title,
                price = p.priceYer,
                oldPrice = p.oldPriceYer,
                description = p.description,
                imageUrl = p.imageUrl,
                category = p.category,
                isAvailable = p.isAvailable,
                isOffer = p.isOffer || p.discountPercent > 0,
                discountPercent = p.discountPercent
            )
        }
        fromGlobal + extra
    }

    val mergedGalleryUrls = remember(provider, property, galleryAlbums) {
        val base = provider?.workPhotosBase64.orEmpty() + property?.images.orEmpty()
        val albumUrls = galleryAlbums.flatMap { album -> album.imageUrls }
        (base + albumUrls).filter { it.isNotBlank() }.distinct()
    }

    @Composable
    fun ReviewsSection() {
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
    fun InfoCard(title: String, lines: List<String>) {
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

    val noMoreDetailsMsg = tr("لا توجد تفاصيل إضافية لهذا التبويب.", "No additional details for this tab.")

    when (entityType) {
        ProfileEntityType.TECHNICIAN -> {
            when (selectedTab) {
                0 -> {
                    val customServices = mergedProducts
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val servicesList = provider?.profession?.split("،", ",", "-")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
                        InfoCard(
                            title = tr("🛠️ الخدمات التخصصية المعتمدة", "🛠️ Specialized Services"),
                            lines = if (servicesList.isNotEmpty()) {
                                servicesList.map { "• $it" }
                            } else {
                                listOf(
                                    "• ${provider?.specialization?.ifBlank { tr("خدمات صيانة وتركيبات متكاملة", "Full maintenance and installation services") } ?: tr("خدمات صيانة وتركيبات متكاملة", "Full maintenance and installation services")}",
                                    tr("• فحص وتشخيص الأعطال بدقة عالية", "• Accurate fault inspection and diagnosis"),
                                    tr("• ضمان جودة التنفيذ والالتزام بالمواعيد", "• Quality workmanship and on-time service")
                                )
                            }
                        )
                        if (customServices.isNotEmpty()) {
                            customServices.forEach { prod ->
                                ProfileProductCard(product = prod, themeColors = themeColors, onClick = onRequestBooking)
                            }
                        }
                    }
                }
                1 -> ReviewsSection()
                2 -> {
                    if (mergedGalleryUrls.isEmpty()) {
                        EmptyStateBox(tr("لا توجد صور سابقة أعمال مرفوعة حالياً في المعرض.", "No previous work photos uploaded yet."), themeColors)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(mergedGalleryUrls) { photo ->
                                Card(modifier = Modifier.size(135.dp), shape = RoundedCornerShape(12.dp)) {
                                    SmartAsyncImage(model = photo, contentDescription = tr("عمل سابق", "Previous work"), modifier = Modifier.fillMaxSize())
                                }
                            }
                        }
                    }
                }
                3 -> {
                    val areaStr = listOfNotNull(
                        provider?.area?.takeIf { it.isNotBlank() }?.let { localizeCityName(it, isEn) },
                        provider?.localNeighborhood?.takeIf { it.isNotBlank() }
                    ).joinToString(" - ").ifBlank { tr("اليمن", "Yemen") }
                    InfoCard(
                        title = tr("👤 النبذة المهنية والخبرات", "👤 Professional Summary & Experience"),
                        lines = listOf(
                            provider?.specialization?.ifBlank { entityDescription } ?: entityDescription,
                            tr("📍 مناطق التغطية: $areaStr", "📍 Coverage Areas: $areaStr")
                        )
                    )
                }
                4 -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, themeColors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("⏰ أوقات العمل والجاهزية الميدانية", "⏰ Working Hours & Availability"), fontWeight = FontWeight.Bold, color = themeColors.accent, fontSize = 13.5.sp)
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (provider?.isAvailable == true) Color(0xFF10B981).copy(alpha = 0.2f) else Color(0xFFEF4444).copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (provider?.isAvailable == true) tr("🟢 متاح الآن لاستقبال الطلبات", "🟢 Available for requests") else tr("🔴 مشغول حالياً", "🔴 Currently busy"),
                                    color = if (provider?.isAvailable == true) Color(0xFF10B981) else Color(0xFFEF4444),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(tr("• ساعات الدوام المسجلة: $workingHours", "• Working hours: $workingHours"), color = themeColors.textPrimary, fontSize = 12.sp)
                        }
                    }
                }
                else -> EmptyStateBox(noMoreDetailsMsg, themeColors)
            }
        }

        ProfileEntityType.STORE, ProfileEntityType.RESTAURANT -> {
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
                                InfoCard(
                                    title = "🏷️ ${offer.title.ifBlank { tr("عرض خاص", "Special Offer") }}",
                                    lines = listOfNotNull(
                                        offer.description.takeIf { it.isNotBlank() },
                                        offer.discountPercent.takeIf { it > 0 }?.let { tr("نسبة الخصم: $it%", "Discount: $it%") },
                                        offer.couponCode.takeIf { it.isNotBlank() }?.let { tr("كود الكوبون: $it", "Coupon code: $it") }
                                    )
                                )
                            }
                            productOffers.forEach { prod ->
                                ProfileProductCard(product = prod, themeColors = themeColors)
                            }
                        }
                    }
                }
                2 -> ReviewsSection()
                3 -> {
                    val cityDisplay = localizeCityName(store?.cityId?.ifBlank { "صنعاء" } ?: "صنعاء", isEn)
                    val hoodDisplay = store?.localNeighborhood?.ifBlank { tr("جميع الأحياء", "All Districts") } ?: tr("جميع الأحياء", "All Districts")
                    InfoCard(
                        title = if (entityType == ProfileEntityType.RESTAURANT) tr("🛵 التوصيل ومناطق التغطية", "🛵 Delivery & Coverage Areas") else tr("🚚 سياسة التوصيل والضمان", "🚚 Delivery & Warranty Policy"),
                        lines = listOf(
                            tr("• المنطقة الرئيسية: $cityDisplay - $hoodDisplay", "• Main Area: $cityDisplay - $hoodDisplay"),
                            tr("• توصيل سريع ومنسق مع العميل فور تأكيد الطلب", "• Fast delivery coordinated after order confirmation"),
                            tr("• إمكانية الاستلام المباشر أو التوصيل للعنوان", "• Store pickup or direct delivery available")
                        )
                    )
                }
                4 -> {
                    if (entityType == ProfileEntityType.RESTAURANT) {
                        InfoCard(
                            title = tr("⏰ أوقات العمل", "⏰ Working Hours"),
                            lines = listOf(
                                tr("• ساعات العمل: $workingHours", "• Hours: $workingHours"),
                                if (store?.isActive != false) tr("🟢 مفتوح ويستقبل الطلبات الآن", "🟢 Open and accepting orders") else tr("🔴 مغلق مؤقتاً", "🔴 Temporarily closed")
                            )
                        )
                    } else {
                        InfoCard(
                            title = tr("💳 طرق الدفع المعتمدة", "💳 Accepted Payment Methods"),
                            lines = listOf(
                                tr("• الدفع نقداً عند الاستلام", "• Cash on delivery"),
                                tr("• المحافظ الإلكترونية المعتمدة والتحويل البنكي حسب الاتفاق مع المتجر", "• Local e-wallets & bank transfers as agreed with the store")
                            )
                        )
                    }
                }
                5 -> {
                    val cityDisplay = localizeCityName(store?.cityId.orEmpty(), isEn)
                    InfoCard(
                        title = if (entityType == ProfileEntityType.RESTAURANT) tr("🏪 عن المطعم", "🏪 About the Restaurant") else tr("🏬 عن المتجر", "🏬 About the Store"),
                        lines = listOf(
                            entityDescription,
                            tr("📍 العنوان: $cityDisplay - ${store?.localNeighborhood.orEmpty()}", "📍 Address: $cityDisplay - ${store?.localNeighborhood.orEmpty()}"),
                            tr("⏰ ساعات الدوام: $workingHours", "⏰ Working hours: $workingHours")
                        )
                    )
                }
                else -> EmptyStateBox(noMoreDetailsMsg, themeColors)
            }
        }

        ProfileEntityType.MEDICAL -> {
            when (selectedTab) {
                0 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        InfoCard(
                            title = tr("🩺 العيادات والتخصصات المتوفرة", "🩺 Available Clinics & Specialties"),
                            lines = listOf(entityDescription)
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
                                InfoCard(
                                    title = tr("👨‍⚕️ د. ${doc.name}", "👨‍⚕️ Dr. ${doc.name}"),
                                    lines = listOfNotNull(
                                        doc.specialty.takeIf { it.isNotBlank() }?.let { tr("التخصص: $it", "Specialty: $it") },
                                        doc.workingHours.takeIf { it.isNotBlank() }?.let { tr("أوقات الدوام: $it", "Hours: $it") }
                                    )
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
                        InfoCard(
                            title = tr("🔬 المختبر والأشعة والتشخيص", "🔬 Lab, Radiology & Diagnostics"),
                            lines = listOf(tr("تتوفر خدمات المختبر والفحوصات الطبية — تواصل مع المركز للاستفسار عن التفاصيل والأسعار.", "Lab and diagnostic services are available — contact the center for details and pricing."))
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
                    InfoCard(
                        title = tr("🚨 الطوارئ وأوقات العمل", "🚨 Emergency & Working Hours"),
                        lines = listOf(
                            tr("• ساعات الدوام: $workingHours", "• Hours: $workingHours"),
                            if (store?.isActive != false && provider?.isAvailable != false) tr("🟢 المركز متاح لاستقبال الحالات والمراجعين", "🟢 Open for patients and visitors") else tr("⚪ خارج ساعات العمل حالياً", "⚪ Currently closed")
                        )
                    )
                }
                5 -> ReviewsSection()
                6 -> {
                    val locCity = localizeCityName(store?.cityId ?: provider?.area ?: "اليمن", isEn)
                    InfoCard(
                        title = tr("🏥 عن المركز الطبي", "🏥 About the Medical Center"),
                        lines = listOf(
                            entityDescription,
                            tr("📍 الموقع: $locCity - ${store?.localNeighborhood ?: provider?.localNeighborhood ?: ""}", "📍 Location: $locCity - ${store?.localNeighborhood ?: provider?.localNeighborhood ?: ""}"),
                            if (!store?.medicalLicenseNo.isNullOrBlank()) tr("📜 رقم الترخيص الطبي: ${store?.medicalLicenseNo}", "📜 Medical License: ${store?.medicalLicenseNo}") else ""
                        )
                    )
                }
                else -> EmptyStateBox(noMoreDetailsMsg, themeColors)
            }
        }

        ProfileEntityType.REAL_ESTATE -> {
            when (selectedTab) {
                0 -> {
                    InfoCard(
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
                        )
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
                    val propCity = property?.cityId?.takeIf { it.isNotBlank() }?.let { localizeCityName(com.example.domain.YemenCities.getCityNameById(it), isEn) } ?: tr("اليمن", "Yemen")
                    InfoCard(
                        title = tr("🗺️ الموقع على الخريطة", "🗺️ Map Location"),
                        lines = listOf(
                            tr("• المدينة: $propCity", "• City: $propCity"),
                            tr("• الحي / المنطقة: ${property?.localNeighborhood?.ifBlank { tr("غير محدد", "Unspecified") } ?: tr("غير محدد", "Unspecified")}", "• District: ${property?.localNeighborhood?.ifBlank { tr("غير محدد", "Unspecified") } ?: tr("غير محدد", "Unspecified")}"),
                            if (property != null && com.example.utils.LandmarkAddress.isValid(property.latitude, property.longitude)) {
                                tr("📍 الإحداثيات: ${property.latitude}, ${property.longitude}", "📍 Coordinates: ${property.latitude}, ${property.longitude}")
                            } else {
                                tr("📍 يرجى التواصل مع المعلن لتحديد الموقع الدقيق للمعاينة", "📍 Contact the advertiser for exact viewing directions")
                            }
                        )
                    )
                }
                3 -> {
                    if (mergedProducts.isEmpty()) {
                        InfoCard(
                            title = tr("🏢 العقارات والوحدات الإضافية", "🏢 Additional Properties & Units"),
                            lines = listOf(tr("تواصل مع المكتب العقاري لطلب قائمة العقارات والوحدات المتاحة والمعاينة الميدانية.", "Contact the real estate office for more available units and viewings."))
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

        ProfileEntityType.JOB -> {
            when (selectedTab) {
                0 -> InfoCard(tr("📋 وصف الوظيفة", "📋 Job Description"), listOf(job?.description?.ifBlank { entityDescription } ?: entityDescription))
                1 -> InfoCard(tr("🎓 المتطلبات والمؤهلات", "🎓 Requirements & Qualifications"), listOf(job?.requirements?.ifBlank { tr("الالتزام والخبرة المناسبة في مجال العمل.", "Commitment and relevant experience in the field.") } ?: tr("الالتزام والخبرة المناسبة في مجال العمل.", "Commitment and relevant experience in the field.")))
                2 -> InfoCard(tr("💼 المزايا والراتب", "💼 Benefits & Salary"), listOf(tr("💰 الراتب / الحوافز: ${job?.salary?.ifBlank { tr("يُحدد بعد المقابلة", "Discussed after interview") } ?: tr("يُحدد بعد المقابلة", "Discussed after interview")}", "💰 Salary / Benefits: ${job?.salary?.ifBlank { tr("يُحدد بعد المقابلة", "Discussed after interview") } ?: tr("يُحدد بعد المقابلة", "Discussed after interview")}")))
                3 -> InfoCard(tr("🏢 معلومات الشركة", "🏢 Company Information"), listOf(tr("• المنشأة: ${job?.companyName?.ifBlank { tr("شركة معلنة", "Hiring Company") } ?: tr("شركة معلنة", "Hiring Company")}", "• Company: ${job?.companyName?.ifBlank { tr("شركة معلنة", "Hiring Company") } ?: tr("شركة معلنة", "Hiring Company")}"), tr("• الموقع: ${job?.address?.ifBlank { localizeCityName(job.cityId, isEn) } ?: tr("اليمن", "Yemen")}", "• Location: ${job?.address?.ifBlank { localizeCityName(job.cityId, isEn) } ?: tr("اليمن", "Yemen")}")))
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

        ProfileEntityType.GENERAL -> {
            when (selectedTab) {
                0 -> {
                    if (mergedProducts.isEmpty()) {
                        InfoCard(tr("🛠️ الخدمات", "🛠️ Services"), listOf(entityDescription))
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            mergedProducts.forEach { ProfileProductCard(product = it, themeColors = themeColors) }
                        }
                    }
                }
                1 -> ReviewsSection()
                2 -> InfoCard(tr("ℹ️ عن المنشأة", "ℹ️ About"), listOf(entityDescription))
                3 -> InfoCard(tr("⏰ أوقات العمل", "⏰ Working Hours"), listOf(tr("ساعات الدوام: $workingHours", "Hours: $workingHours")))
                else -> EmptyStateBox(noMoreDetailsMsg, themeColors)
            }
        }
    }
}

