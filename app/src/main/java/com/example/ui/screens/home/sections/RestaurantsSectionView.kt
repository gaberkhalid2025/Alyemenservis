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
import androidx.compose.ui.graphics.Brush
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
import com.example.ui.screens.home.extensions.isRestaurantOrCafe
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.OnColorDark
import com.example.ui.theme.OnColorLight
import com.example.ui.theme.StatusOrange
import com.example.ui.theme.StatusPriceSky
import com.example.ui.theme.StatusRatingBg
import com.example.ui.theme.StatusRatingFg
import com.example.ui.theme.StatusRose
import com.example.ui.theme.StatusSky
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusTeal
import com.example.ui.theme.StatusVipGold
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TajawalFontFamily
import com.example.utils.VisualThemePalette

/**
 * 🍔 RestaurantsSectionView - عرض المطاعم والكافيهات بالبطاقة الفاخرة والمكتملة
 */
@Composable
fun RestaurantsSectionView(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onStoreClick: (StoreEntity) -> Unit,
    onCreateRestaurantClick: () -> Unit
) {
    val context = LocalContext.current
    val allStores by viewModel.stores.collectAsStateWithLifecycle()
    val allProducts by viewModel.products.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()
    val isAdminUser = adminRole.isAdmin()
    val isEn = isEnglish()

    val restaurantsList = remember(allStores, currentUserId, currentUserPhone, adminRole) {
        val cleanPhone = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(currentUserPhone)
        allStores.filter { store ->
            val ownerPhoneMatch = cleanPhone.isNotEmpty() && (
                com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(store.ownerId) == cleanPhone ||
                com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(store.phone) == cleanPhone
            )
            store.isRestaurantOrCafe() && !store.isDeleted && (store.isApproved || store.ownerId == currentUserId || ownerPhoneMatch || isAdminUser)
        }
    }

    data class SubCategoryItem(val label: String, val labelEn: String, val key: String?, val icon: String = "")

    val subCategories = remember {
        listOf(
            SubCategoryItem("الكل", "All", null, "🔍"),
            SubCategoryItem("مطاعم وشعبي", "Restaurants & Traditional", "مطاعم", "🍖"),
            SubCategoryItem("كافيهات ومقاهي", "Cafes & Coffee", "كافيه", "☕"),
            SubCategoryItem("وجبات سريعة", "Fast Food", "وجبات", "🍕"),
            SubCategoryItem("حلويات ومخابز", "Sweets & Bakeries", "حلويات", "🍰"),
            SubCategoryItem("عصائر وبوفيهات", "Juices & Buffets", "عصائر", "🧃"),
            SubCategoryItem("مأكولات بحرية", "Seafood", "بحرية", "🍣")
        )
    }
    
    var selectedSubCat by remember { mutableStateOf(subCategories[0]) }

    val filteredList = remember(restaurantsList, selectedSubCat) {
        val key = selectedSubCat.key
        if (key == null) restaurantsList
        else {
            restaurantsList.filter { 
                it.name.contains(key, ignoreCase = true) || 
                it.description.contains(key, ignoreCase = true) || 
                it.categoryId.contains(key, ignoreCase = true)
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // رأس القسم وزر إضافة مطعم
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = tr("🍽️ المطاعم والكافيهات الشهيرة:", "🍽️ Popular Restaurants & Cafes:"),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CairoFontFamily,
                    color = themeColors.textPrimary
                )
                Text(
                    text = tr("تصفح أشهر المطاعم والوجبات والكافيهات والمخابز في اليمن", "Browse popular restaurants, cafes, and bakeries across Yemen"),
                    fontSize = 10.5.sp,
                    fontFamily = TajawalFontFamily,
                    color = themeColors.textSecondary,
                    maxLines = 1
                )
            }
            Button(
                onClick = onCreateRestaurantClick,
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = themeColors.scheme.onTertiary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(tr("إضافة مطعم", "Add Restaurant"), fontSize = 11.sp, color = themeColors.scheme.onTertiary, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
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
                val isSelected = selectedSubCat == subCat
                Surface(
                    onClick = { selectedSubCat = subCat },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) themeColors.accent else themeColors.surface,
                    border = BorderStroke(1.dp, if (isSelected) themeColors.accent else themeColors.border),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(
                            text = "${subCat.icon} ${if (isEn) subCat.labelEn else subCat.label}",
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) themeColors.scheme.onTertiary else themeColors.textPrimary
                        )
                    }
                }
            }
        }

        if (filteredList.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                border = BorderStroke(1.dp, themeColors.border),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) {
                Text(
                    text = tr("لا توجد مطاعم أو كافيهات مسجلة في هذا القسم حالياً.", "No restaurants or cafes are listed in this category yet."),
                    fontSize = 12.sp,
                    color = themeColors.textSecondary,
                    modifier = Modifier.padding(24.dp),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            // قائمة بطاقات المطاعم الفاخرة المكتملة
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                filteredList.forEach { store ->
                    Card(
                        onClick = { onStoreClick(store) },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                        border = BorderStroke(1.dp, themeColors.border),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // صورة الطبق / الغلاف مع تدرج داكن وشارات
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                            ) {
                                val cover = store.coverImage.ifBlank { store.logoImage }
                                if (cover.isNotBlank()) {
                                    SmartAsyncImage(
                                        model = cover,
                                        contentDescription = store.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Brush.linearGradient(listOf(StatusRose, StatusOrange))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("🍲", fontSize = 48.sp)
                                    }
                                }

                                // تدرج داكن للقراءة
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, themeColors.surface.copy(alpha = 0.92f))
                                            )
                                        )
                                )

                                // شارة التوصيل (20-35 دقيقة)
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = OnColorDark.copy(alpha = 0.72f),
                                    border = BorderStroke(0.6.dp, OnColorLight.copy(alpha = 0.2f)),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.AccessTime, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(12.dp))
                                        Text(tr("20-35 دقيقة", "20-35 min"), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                                    }
                                }

                                // شارة التقييم وVIP
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (store.isVip) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = StatusVipGold.copy(alpha = 0.25f),
                                            border = BorderStroke(0.8.dp, StatusVipGold)
                                        ) {
                                            Text(
                                                text = "⭐ VIP",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = StatusVipGold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = StatusRatingBg
                                    ) {
                                        Text(
                                            text = if (store.rating > 0f && store.numReviews > 0) "⭐ ${String.format(java.util.Locale.US, "%.1f", store.rating)}" else tr("جديد ✨", "New ✨"),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = StatusRatingFg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            // بيانات وتفاصيل المطعم
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val minMealPrice = remember(allProducts, store.id) {
                                    allProducts.filter { it.storeId == store.id && !it.isDeleted && it.isAvailable && it.price > 0.0 }
                                        .minOfOrNull { it.price }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = store.name,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = CairoFontFamily,
                                        color = themeColors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (minMealPrice != null) "${tr("تبدأ من", "From")} ${com.example.utils.formatCurrencyYer(minMealPrice)}" else tr("أسعار تنافسية", "Competitive prices"),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StatusPriceSky
                                    )
                                }

                                // شارات المأكولات والميزات
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = themeColors.textPrimary.copy(alpha = 0.08f)
                                    ) {
                                        Text(
                                            text = tr("مأكولات طازجة", "Fresh Food"),
                                            fontSize = 9.5.sp,
                                            color = themeColors.textSecondary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = StatusSuccess.copy(alpha = 0.15f)
                                    ) {
                                        Text(
                                            text = tr("توصيل سريع", "Fast Delivery"),
                                            fontSize = 9.5.sp,
                                            color = StatusSuccess,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                // الموقع وساعات العمل
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "📍 ${if (store.cityId.isBlank()) tr("اليمن", "Yemen") else localizeCityName(store.cityId, isEn)} - ${store.localNeighborhood.ifBlank { tr("وسط المدينة", "City Center") }}",
                                        fontSize = 11.sp,
                                        color = themeColors.textSecondary
                                    )
                                    if (store.workingHours.isNotBlank()) {
                                        Text(
                                            text = "⏱️ ${store.workingHours}",
                                            fontSize = 10.sp,
                                            color = themeColors.textSecondary
                                        )
                                    }
                                }

                                HorizontalDivider(color = themeColors.border.copy(alpha = 0.5f), thickness = 0.8.dp)

                                // أزرار التفاعل المباشر
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { onStoreClick(store) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusRose),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(tr("اطلب وجبتك / تصفح القائمة", "Order / View Menu"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                                    }

                                    if (store.phone.isNotBlank()) {
                                        IconButton(
                                            onClick = {
                                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${store.phone}"))
                                                context.safeStartActivity(intent, trText("تعذر فتح تطبيق الاتصال", "Unable to open phone app", isEn))
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .background(StatusSuccess, RoundedCornerShape(12.dp))
                                        ) {
                                            Icon(Icons.Default.Phone, contentDescription = tr("اتصال", "Call"), tint = OnColorLight, modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    if (com.example.utils.LandmarkAddress.isValid(store.latitude, store.longitude)) {
                                        IconButton(
                                            onClick = {
                                                viewModel.openInAppMap(store.latitude, store.longitude, store.name, startNavigation = false)
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .background(StatusTeal, RoundedCornerShape(12.dp))
                                        ) {
                                            Icon(Icons.Default.LocationOn, contentDescription = tr("موقع على الخريطة", "View on map"), tint = OnColorLight, modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            viewModel.openOrCreateChatChannel(
                                                targetId = store.id,
                                                targetType = "RESTAURANT",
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
                                            .background(StatusSky, RoundedCornerShape(12.dp))
                                    ) {
                                        Icon(Icons.Default.Chat, contentDescription = tr("محادثة", "Chat"), tint = OnColorLight, modifier = Modifier.size(18.dp))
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
