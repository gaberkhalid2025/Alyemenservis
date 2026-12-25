package com.example.ui.screens.home.sections

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PropertyEntity
import com.example.domain.isAdmin
import com.example.ui.MainViewModel
import com.example.ui.isEnglish
import com.example.ui.localizeCityName
import com.example.ui.navigateToScreen
import com.example.ui.openOrCreateChatChannel
import com.example.ui.tr
import com.example.ui.components.SmartAsyncImage
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.TajawalFontFamily
import com.example.utils.VisualThemePalette
import java.util.Locale

/**
 * 🏠 PropertiesSectionView - عرض العقارات والشقق المخصصة بالبطاقة العقارية الفاخرة
 */
@Composable
fun PropertiesSectionView(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onPropertyClick: (PropertyEntity) -> Unit,
    onCreatePropertyClick: () -> Unit
) {
    val properties by viewModel.properties.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()
    val isAdminUser = adminRole.isAdmin()
    val isEn = isEnglish()

    val activeProperties = remember(properties, currentUserId, currentUserPhone, adminRole) {
        val cleanPhone = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(currentUserPhone)
        properties.filter { prop ->
            val ownerPhoneMatch = cleanPhone.isNotEmpty() && (
                com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(prop.ownerId) == cleanPhone ||
                com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(prop.phone) == cleanPhone
            )
            !prop.isDeleted && (prop.isApproved || prop.ownerId == currentUserId || ownerPhoneMatch || isAdminUser)
        }
    }
    var selectedSubCategory by remember { mutableStateOf("الكل") }

    val subCategories = remember {
        listOf(
            "الكل",
            "🏢 شقق للإيجار",
            "🏠 فلل للبيع",
            "🏞️ أراضي واستثمارات",
            "🏬 مكاتب ومحلات",
            "🏘️ عماير وأبراج"
        )
    }
    val subCategoryLabelsEn = remember {
        mapOf(
            "الكل" to "All",
            "🏢 شقق للإيجار" to "🏢 Apartments for Rent",
            "🏠 فلل للبيع" to "🏠 Villas for Sale",
            "🏞️ أراضي واستثمارات" to "🏞️ Land & Investment",
            "🏬 مكاتب ومحلات" to "🏬 Offices & Shops",
            "🏘️ عماير وأبراج" to "🏘️ Buildings & Towers"
        )
    }

    val filteredList = remember(activeProperties, selectedSubCategory) {
        if (selectedSubCategory == "الكل") activeProperties
        else {
            val key = selectedSubCategory.substringAfter(" ").trim()
            val keywords = key.split(" ").filter { it.length > 2 }
            activeProperties.filter { prop ->
                keywords.any { k ->
                    prop.title.contains(k, ignoreCase = true) || 
                    prop.propertyType.contains(k, ignoreCase = true) || 
                    prop.type.contains(k, ignoreCase = true) ||
                    prop.description.contains(k, ignoreCase = true)
                }
            }
        }
    }

    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // رأس القسم وزر إضافة عقار
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = tr("🏢 العقارات والفرص السكنية والاستثمارية:", "🏢 Real Estate & Investments:"),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CairoFontFamily,
                    color = scheme.onBackground
                )
                Text(
                    text = tr("تصفح الشقق والفلل والأراضي والمحلات المتاحة للإيجار والبيع باليمن", "Browse apartments, villas, land, and shops for rent or sale in Yemen"),
                    fontSize = 10.5.sp,
                    fontFamily = TajawalFontFamily,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Button(
                onClick = onCreatePropertyClick,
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
                Text(tr("إضافة عقار", "Add Property"), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
                    text = tr("لا توجد عقارات معروضة في هذا القسم حالياً.", "No properties are listed in this category yet."),
                    fontSize = 12.sp,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            // قائمة بطاقات العقارات الفاخرة
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                filteredList.forEach { property ->
                    Card(
                        onClick = { onPropertyClick(property) },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = scheme.surface),
                        border = BorderStroke(1.dp, scheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // صورة العقار مع شارة الإيجار/البيع وتدرج القراءة
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(145.dp)
                            ) {
                                val firstImage = property.images.firstOrNull() ?: ""
                                if (firstImage.isNotBlank()) {
                                    SmartAsyncImage(
                                        model = firstImage,
                                        contentDescription = property.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Brush.linearGradient(listOf(scheme.primaryContainer, scheme.secondaryContainer))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("🏡", fontSize = 48.sp)
                                    }
                                }

                                // تدرج داكن للقراءة
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, scheme.surface.copy(alpha = 0.92f))
                                            )
                                        )
                                )

                                // شارة الإيجار أو البيع
                                val isSale = property.type.equals("sale", ignoreCase = true) || property.type.contains("بيع")
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isSale) scheme.primary else scheme.tertiary,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = if (isSale) tr("للبيع 🏷️", "For Sale 🏷️") else tr("للإيجار 🔑", "For Rent 🔑"),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSale) scheme.onPrimary else scheme.onTertiary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }

                                // المدينة والحي
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = "📍 ${if (property.cityId.isBlank()) tr("اليمن", "Yemen") else localizeCityName(property.cityId, isEn)}",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            // بيانات وتفاصيل العقار
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = property.title.ifBlank { tr("عقار مميز في موقع استراتيجي", "Featured property in a prime location") },
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CairoFontFamily,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                // مواصفات: المساحة والغرف والحي
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (property.area > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = scheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = "📐 ${property.area} ${tr("م²", "m²")}",
                                                fontSize = 10.sp,
                                                color = scheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    if (property.rooms > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = scheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = "🚪 ${property.rooms} ${tr("غرف", "rooms")}",
                                                fontSize = 10.sp,
                                                color = scheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = property.localNeighborhood.ifBlank { tr("وسط المدينة", "City Center") },
                                        fontSize = 10.5.sp,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f), thickness = 0.8.dp)

                                // السعر وأزرار المعاينة والمحادثة
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(tr("السعر المطلوب", "Asking Price"), fontSize = 8.5.sp, color = scheme.onSurfaceVariant)
                                        Text(
                                            text = "${String.format(Locale.US, "%,.0f", property.price)} ${property.currency.ifBlank { tr("ر.ي", "YER") }}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = scheme.tertiary
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onPropertyClick(property) },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = scheme.primary,
                                                contentColor = scheme.onPrimary
                                            ),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(tr("تفاصيل العقار", "Property Details"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }

                                        if (com.example.utils.LandmarkAddress.isValid(property.latitude, property.longitude)) {
                                            IconButton(
                                                onClick = {
                                                    viewModel.openInAppMap(property.latitude, property.longitude, property.title, startNavigation = false)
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
                                                    targetId = property.id,
                                                    targetType = "REAL_ESTATE",
                                                    targetName = property.title,
                                                    targetPhone = property.phone,
                                                    onCreated = { channel ->
                                                        if (channel != null) {
                                                            viewModel.targetChatChannelId = channel.id
                                                            viewModel.targetChatUserId = property.phone.ifBlank { property.id }
                                                            viewModel.targetChatUserName = property.title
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
}
