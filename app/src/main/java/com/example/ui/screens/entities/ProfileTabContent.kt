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

    val noMoreDetailsMsg = tr("لا توجد تفاصيل إضافية لهذا التبويب.", "No additional details for this tab.")

    when (entityType) {
        ProfileEntityType.TECHNICIAN -> {
            when (selectedTab) {
                0 -> {
                    val customServices = mergedProducts
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val servicesList = provider?.profession?.split("،", ",", "-")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
                        ProfileInfoCard(
                            title = tr("🛠️ الخدمات التخصصية المعتمدة", "🛠️ Specialized Services"),
                            lines = if (servicesList.isNotEmpty()) {
                                servicesList.map { "• $it" }
                            } else {
                                listOf(
                                    "• ${provider?.specialization?.ifBlank { tr("خدمات صيانة وتركيبات متكاملة", "Full maintenance and installation services") } ?: tr("خدمات صيانة وتركيبات متكاملة", "Full maintenance and installation services")}",
                                    tr("• فحص وتشخيص الأعطال بدقة عالية", "• Accurate fault inspection and diagnosis"),
                                    tr("• ضمان جودة التنفيذ والالتزام بالمواعيد", "• Quality workmanship and on-time service")
                                )
                            },
                            themeColors = themeColors
                        )
                        if (customServices.isNotEmpty()) {
                            customServices.forEach { prod ->
                                ProfileProductCard(product = prod, themeColors = themeColors, onClick = onRequestBooking)
                            }
                        }
                    }
                }
                1 -> ProfileReviewsSection(entityReviews, themeColors, isOwner, onAddReviewClick)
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
                    ProfileInfoCard(
                        title = tr("👤 النبذة المهنية والخبرات", "👤 Professional Summary & Experience"),
                        lines = listOf(
                            provider?.specialization?.ifBlank { entityDescription } ?: entityDescription,
                            tr("📍 مناطق التغطية: $areaStr", "📍 Coverage Areas: $areaStr")
                        ),
                        themeColors = themeColors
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

        ProfileEntityType.STORE, ProfileEntityType.RESTAURANT -> ProfileStoreRestaurantTabs(
            selectedTab = selectedTab,
            entityType = entityType,
            store = store,
            mergedProducts = mergedProducts,
            specialOffers = specialOffers,
            entityReviews = entityReviews,
            entityDescription = entityDescription,
            workingHours = workingHours,
            isEn = isEn,
            isOwner = isOwner,
            noMoreDetailsMsg = noMoreDetailsMsg,
            themeColors = themeColors,
            onAddReviewClick = onAddReviewClick
        )

        ProfileEntityType.MEDICAL -> ProfileMedicalTabs(
            selectedTab = selectedTab,
            provider = provider,
            store = store,
            mergedProducts = mergedProducts,
            doctors = doctors,
            entityReviews = entityReviews,
            entityDescription = entityDescription,
            workingHours = workingHours,
            isEn = isEn,
            isOwner = isOwner,
            noMoreDetailsMsg = noMoreDetailsMsg,
            themeColors = themeColors,
            onAddReviewClick = onAddReviewClick,
            onRequestBooking = onRequestBooking
        )

        ProfileEntityType.REAL_ESTATE -> ProfileRealEstateTabs(
            selectedTab = selectedTab,
            property = property,
            mergedProducts = mergedProducts,
            mergedGalleryUrls = mergedGalleryUrls,
            entityDescription = entityDescription,
            entityPhone = entityPhone,
            isEn = isEn,
            noMoreDetailsMsg = noMoreDetailsMsg,
            themeColors = themeColors,
            context = context,
            onRequestBooking = onRequestBooking
        )

        ProfileEntityType.JOB -> ProfileJobTabs(
            selectedTab = selectedTab,
            job = job,
            entityDescription = entityDescription,
            entityPhone = entityPhone,
            isEn = isEn,
            noMoreDetailsMsg = noMoreDetailsMsg,
            themeColors = themeColors,
            context = context
        )

        ProfileEntityType.GENERAL -> ProfileGeneralTabs(
            selectedTab = selectedTab,
            mergedProducts = mergedProducts,
            entityReviews = entityReviews,
            entityDescription = entityDescription,
            workingHours = workingHours,
            isOwner = isOwner,
            noMoreDetailsMsg = noMoreDetailsMsg,
            themeColors = themeColors,
            onAddReviewClick = onAddReviewClick
        )
    }
}

