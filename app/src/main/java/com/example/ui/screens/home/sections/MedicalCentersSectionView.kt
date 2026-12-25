package com.example.ui.screens.home.sections

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Intent
import android.net.Uri
import com.example.utils.safeStartActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StoreEntity
import com.example.domain.isAdmin
import com.example.ui.MainViewModel
import com.example.ui.isEnglish
import com.example.ui.localizeCityName
import com.example.ui.navigateToScreen
import com.example.ui.openOrCreateChatChannel
import com.example.ui.tr
import com.example.ui.trText
import com.example.ui.components.SmartAsyncImage
import com.example.ui.screens.home.extensions.isMedicalCenter
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.TajawalFontFamily
import com.example.utils.VisualThemePalette

/**
 * 🏥 MedicalCentersSectionView - عرض المراكز الطبية والعيادات بالبطاقة الطبية المعتمدة
 */
@Composable
fun MedicalCentersSectionView(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onStoreClick: (StoreEntity) -> Unit,
    onCreateMedicalClick: () -> Unit
) {
    val context = LocalContext.current
    val allStores by viewModel.stores.collectAsStateWithLifecycle()
    val allProducts by viewModel.products.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()
    val isAdminUser = adminRole.isAdmin()
    val isEn = isEnglish()

    val medicalList = remember(allStores, currentUserId, currentUserPhone, adminRole) {
        val cleanPhone = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(currentUserPhone)
        allStores.filter { store ->
            val ownerPhoneMatch = cleanPhone.isNotEmpty() && (
                com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(store.ownerId) == cleanPhone ||
                com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(store.phone) == cleanPhone
            )
            store.isMedicalCenter() && !store.isDeleted && (store.isApproved || store.ownerId == currentUserId || ownerPhoneMatch || isAdminUser)
        }
    }
    var selectedSubCategory by remember { mutableStateOf("الكل") }

    val subCategories = remember {
        listOf(
            "الكل",
            "🏥 مستشفيات ومجمعات",
            "🩺 عيادات تخصصية",
            "💊 صيدليات ومستلزمات",
            "🔬 مختبرات وأشعة",
            "🦷 مراكز أسنان وبصريات"
        )
    }
    val subCategoryLabelsEn = remember {
        mapOf(
            "الكل" to "All",
            "🏥 مستشفيات ومجمعات" to "🏥 Hospitals & Complexes",
            "🩺 عيادات تخصصية" to "🩺 Specialty Clinics",
            "💊 صيدليات ومستلزمات" to "💊 Pharmacies & Supplies",
            "🔬 مختبرات وأشعة" to "🔬 Labs & Radiology",
            "🦷 مراكز أسنان وبصريات" to "🦷 Dental & Optical"
        )
    }

    val filteredList = remember(medicalList, selectedSubCategory) {
        if (selectedSubCategory == "الكل") medicalList
        else {
            val key = selectedSubCategory.substringAfter(" ").trim()
            val keywords = key.split(" ").filter { it.length > 2 }
            medicalList.filter { store ->
                keywords.any { k -> 
                    store.name.contains(k, ignoreCase = true) || 
                    store.description.contains(k, ignoreCase = true) || 
                    store.categoryId.contains(k, ignoreCase = true)
                }
            }
        }
    }

    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // رأس القسم وزر إضافة مركز
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = tr("🏥 المراكز والمجمعات الطبية المعتمدة:", "🏥 Verified Medical Centers:"),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CairoFontFamily,
                    color = scheme.onBackground
                )
                Text(
                    text = tr("تصفح المستشفيات والعيادات والمختبرات والصيدليات مع حجز المواعيد", "Browse hospitals, clinics, labs, pharmacies & book appointments"),
                    fontSize = 10.5.sp,
                    fontFamily = TajawalFontFamily,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Button(
                onClick = onCreateMedicalClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(tr("إضافة مركز", "Add Center"), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }

        // شريط التصنيفات الفرعية
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            subCategories.forEach { subCat ->
                val isSelected = selectedSubCategory == subCat
                Surface(
                    onClick = { selectedSubCategory = subCat },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) scheme.primary else scheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (isSelected) scheme.primary else scheme.outlineVariant),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = if (isEn) subCategoryLabelsEn[subCat] ?: subCat else subCat,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) scheme.onPrimary else scheme.onSurface
                        )
                    }
                }
            }
        }

        if (filteredList.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = scheme.surface),
                border = BorderStroke(1.dp, scheme.outlineVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Text(
                    text = tr("لا توجد مراكز طبية أو عيادات مسجلة في هذا القسم حالياً.", "No medical centers or clinics are listed in this category yet."),
                    fontSize = 12.sp,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            // قائمة بطاقات المراكز والعيادات الطبية الفاخرة
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                filteredList.forEach { store ->
                    Card(
                        onClick = { onStoreClick(store) },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = scheme.surface),
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // الصف العلوي: الشعار والاسم وشارة متاح اليوم
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(scheme.primaryContainer.copy(alpha = 0.6f))
                                            .border(1.2.dp, scheme.primary, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val logo = store.logoImage.ifBlank { store.coverImage }
                                        if (logo.isNotBlank()) {
                                            SmartAsyncImage(
                                                model = logo,
                                                contentDescription = store.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text("🩺", fontSize = 24.sp)
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = store.name,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = CairoFontFamily,
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (store.isVerified) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = scheme.tertiary
                                                ) {
                                                    Text(
                                                        text = tr("معتمد ✓", "Verified ✓"),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = scheme.onTertiary,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = store.description.ifBlank { tr("استشارات طبية ورعاية صحية متكاملة", "Medical consultations and comprehensive healthcare") },
                                            fontSize = 11.sp,
                                            color = scheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = scheme.tertiary.copy(alpha = 0.15f),
                                    border = BorderStroke(0.8.dp, scheme.tertiary.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = tr("متاح اليوم ✓", "Available Today ✓"),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = scheme.tertiary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            // الموقع وساعات العمل ورقم الترخيص
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "📍 ${if (store.cityId.isBlank()) tr("اليمن", "Yemen") else localizeCityName(store.cityId, isEn)} - ${store.localNeighborhood.ifBlank { tr("وسط المدينة", "City Center") }}",
                                    fontSize = 11.sp,
                                    color = scheme.onSurfaceVariant
                                )
                                if (store.workingHours.isNotBlank()) {
                                    Text(
                                        text = "⏱️ ${store.workingHours}",
                                        fontSize = 10.5.sp,
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (store.medicalLicenseNo.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = scheme.surfaceVariant
                                ) {
                                    Text(
                                        text = "${tr("📜 ترخيص طبي معتمد:", "📜 Medical License:")} ${store.medicalLicenseNo}",
                                        fontSize = 10.sp,
                                        color = scheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f), thickness = 0.8.dp)

                            // رسوم الكشفية وأزرار الحجز والتواصل
                            val minConsultFee = remember(allProducts, store.id) {
                                allProducts.filter { it.storeId == store.id && !it.isDeleted && it.isAvailable && it.price > 0.0 }
                                    .minOfOrNull { it.price }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                    Text(tr("رسوم الكشفية", "Consultation Fee"), fontSize = 9.sp, color = scheme.onSurfaceVariant)
                                    Text(
                                        text = if (minConsultFee != null) "${tr("من", "From")} ${com.example.utils.formatCurrencyYer(minConsultFee)}" else tr("حسب العيادة والتخصص", "By clinic & specialty"),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = scheme.tertiary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            viewModel.selectedStore = store
                                            viewModel.selectedProvider = null
                                            viewModel.selectedProperty = null
                                            viewModel.selectedJob = null
                                            viewModel.navigateToScreen(com.example.ui.AppScreens.CREATE_BOOKING)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = scheme.primary,
                                            contentColor = scheme.onPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(tr("حجز موعد", "Book Appointment"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }

                                    if (store.phone.isNotBlank()) {
                                        IconButton(
                                            onClick = {
                                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${store.phone}"))
                                                context.safeStartActivity(intent, trText("تعذر فتح تطبيق الاتصال", "Unable to open phone app", isEn))
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .background(scheme.tertiary, RoundedCornerShape(12.dp))
                                        ) {
                                            Icon(Icons.Default.Phone, contentDescription = tr("اتصال", "Call"), tint = scheme.onTertiary, modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    if (com.example.utils.LandmarkAddress.isValid(store.latitude, store.longitude)) {
                                        IconButton(
                                            onClick = {
                                                viewModel.openInAppMap(store.latitude, store.longitude, store.name, startNavigation = false)
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .background(scheme.secondaryContainer, RoundedCornerShape(12.dp))
                                        ) {
                                            Icon(Icons.Default.LocationOn, contentDescription = tr("موقع على الخريطة", "View on map"), tint = scheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            viewModel.openOrCreateChatChannel(
                                                targetId = store.id,
                                                targetType = "MEDICAL",
                                                targetName = store.name,
                                                targetPhone = store.phone,
                                                onCreated = { channel ->
                                                    if (channel != null) {
                                                        viewModel.targetChatChannelId = channel.id
                                                        viewModel.targetChatUserId = store.phone.ifBlank { store.id }
                                                        viewModel.targetChatUserName = store.name
                                                        viewModel.navigateToScreen(com.example.ui.AppScreens.CHAT_DIRECT)
                                                    }
                                                }
                                            )
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .background(scheme.primaryContainer, RoundedCornerShape(12.dp))
                                    ) {
                                        Icon(Icons.Default.Chat, contentDescription = tr("محادثة", "Chat"), tint = scheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
