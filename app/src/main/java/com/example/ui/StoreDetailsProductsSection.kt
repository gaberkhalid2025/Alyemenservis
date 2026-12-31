package com.example

import android.content.Intent
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.*
import com.example.ui.*
import com.example.ui.components.ReviewInput
import com.example.ui.theme.*
import com.example.utils.VisualThemePalette
import com.example.utils.safeStartActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun StoreDetailsOwnerAndMediaSection(
    store: StoreEntity,
    storeProducts: List<ProductEntity>,
    isOwnerOrAdmin: Boolean,
    adminRole: String,
    themeColors: VisualThemePalette,
    viewModel: MainViewModel,
    showEditStoreDialog: Boolean,
    onShowEditStoreDialogChange: (Boolean) -> Unit,
    showBulkPriceDialog: Boolean,
    onShowBulkPriceDialogChange: (Boolean) -> Unit,
    showAddProductDialog: Boolean,
    onShowAddProductDialogChange: (Boolean) -> Unit,
    onDismissStore: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEn = isEnglish()

    // 4. Owner & Admin Management Panel (If Authorized)
    if (isOwnerOrAdmin) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            border = BorderStroke(1.dp, themeColors.accent),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    tr("🛠️ لوحة إدارة المتجر والأسعار (المالك / الأدمن):", "🛠️ Store & Pricing Management (Owner / Admin):"),
                    color = themeColors.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { onShowEditStoreDialogChange(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSky),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp)
                    ) {
                        Text(tr("📝 البيانات", "📝 Details"), color = OnColorLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Button(
                        onClick = { onShowAddProductDialogChange(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp)
                    ) {
                        Text(tr("➕ إضافة منتج", "➕ Add Item"), color = OnColorLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Button(
                        onClick = { onShowBulkPriceDialogChange(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusWarning),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp)
                    ) {
                        Text(tr("📈 رفع الأسعار", "📈 Adjust Prices"), color = OnColorDark, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    if (com.example.utils.AdminSecurityManager.isStaffRole(adminRole)) {
                        IconButton(
                            onClick = {
                                viewModel.deleteStore(store.id)
                                onDismissStore()
                                android.widget.Toast.makeText(
                                    context,
                                    trText("🗑️ تم حذف وحظر المتجر!", "🗑️ Store deleted and blocked!", isEn),
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            },
                            modifier = Modifier
                                .background(StatusError.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                                .size(48.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = tr("حذف المتجر", "Delete Store"), tint = OnColorLight, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showEditStoreDialog) {
        StoreCreateEditDialog(
            store = store,
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { onShowEditStoreDialogChange(false) }
        )
    }

    if (showBulkPriceDialog) {
        BulkPriceAdjusterDialog(
            storeId = store.id,
            products = storeProducts,
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { onShowBulkPriceDialogChange(false) }
        )
    }

    if (showAddProductDialog) {
        QuickAddProductDialog(
            storeId = store.id,
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { onShowAddProductDialogChange(false) }
        )
    }

    HorizontalDivider(color = themeColors.accent.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 8.dp))

    Text(tr("📝 نبذة و وصف المتجر:", "📝 Store Overview & Description:"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
    Text(
        text = store.description.ifEmpty {
            tr(
                "متجر معتمد يمتلك أفضل المنتجات والسلع بأسعار منافسة.",
                "Verified store offering top products and services at competitive prices."
            )
        },
        fontSize = 11.sp,
        color = themeColors.textPrimary
    )

    Spacer(modifier = Modifier.height(10.dp))

    // Attachments & Special Offers
    val storeAtts = remember(store.productAttachmentsJson) {
        com.example.data.ProductAttachment.parseList(store.productAttachmentsJson)
    }
    ProductAttachmentsSection(
        attachments = storeAtts,
        onAttachmentsChanged = {},
        mode = "VISITOR_VIEW",
        themeColors = themeColors
    )

    SpecialOffersSection(
        offersJson = store.specialOffersJson,
        onOffersChanged = { newOffersJson ->
            viewModel.saveStore(store.copy(specialOffersJson = newOffersJson))
            android.widget.Toast.makeText(
                context,
                trText("🔥 تم حفظ التعديلات على العروض والتخفيضات!", "🔥 Special offers updated!", isEn),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        },
        isEditable = isOwnerOrAdmin,
        themeColors = themeColors
    )

    // Store Gallery Photos
    if (store.images.isNotEmpty()) {
        Text(
            tr("📸 معرض الصور والمنتجات (${store.images.size}):", "📸 Photos & Products Gallery (${store.images.size}):"),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = themeColors.accent
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().height(120.dp).padding(vertical = 6.dp)
        ) {
            items(store.images.size) { index ->
                val bMap = rememberBase64Bitmap(store.images[index])
                if (bMap != null) {
                    Image(
                        bitmap = bMap,
                        contentDescription = tr("صورة من معرض المتجر", "Store gallery image"),
                        modifier = Modifier.width(160.dp).fillMaxHeight().clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }
    }

    // PDF Catalog
    if (store.pdfFileBase64.isNotEmpty() && store.pdfStatus == "APPROVED") {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable {
                    scope.launch {
                        val resultUri = withContext(Dispatchers.IO) {
                            runCatching {
                                val cleanB64 = store.pdfFileBase64
                                    .substringAfter("base64,", store.pdfFileBase64)
                                    .trim()
                                val bytes = Base64.decode(cleanB64, Base64.DEFAULT)
                                require(bytes.isNotEmpty())
                                val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
                                val safeId = store.id.filter { it.isLetterOrDigit() || it == '_' }.ifBlank { "doc" }
                                val pdfFile = File(sharedDir, "store_catalog_$safeId.pdf")
                                pdfFile.writeBytes(bytes)
                                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
                            }.getOrNull()
                        }
                        if (resultUri != null) {
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(resultUri, "application/pdf")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.safeStartActivity(
                                Intent.createChooser(intent, trText("فتح قائمة الأسعار (PDF)", "Open Price Catalog (PDF)", isEn)),
                                trText("لا يوجد تطبيق عارض PDF مثبت على جهازك", "No PDF viewer app installed on your device", isEn)
                            )
                        } else {
                            android.widget.Toast.makeText(
                                context,
                                trText("تعذر فك تشفير ملف PDF أو الملف غير صالح", "Failed to decode PDF or file is invalid", isEn),
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
        ) {
            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("📄", fontSize = 24.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(tr("عرض قائمة أسعار السلع والخدمات (PDF)", "View Price Catalog (PDF)"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                    Text(tr("مستند رسمي معتمد وموثق من الإدارة للجمهور", "Official admin-verified document"), fontSize = 9.sp, color = themeColors.textSecondary)
                }
            }
        }
    }

    HorizontalDivider(color = themeColors.accent.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 10.dp))
}

@Composable
internal fun StoreDetailsProductsAndReviewsSection(
    store: StoreEntity,
    storeProducts: List<ProductEntity>,
    productCategories: List<String>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    isOwnerOrAdmin: Boolean,
    onShowAddProduct: () -> Unit,
    onShowBulkPrice: () -> Unit,
    onOrderProductClick: (ProductEntity) -> Unit,
    customReviews: List<RatingEntity>,
    storeReviews: List<RatingEntity>,
    currentUserId: String,
    currentUserName: String,
    themeColors: VisualThemePalette,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    val isMedical = store.categoryId.contains("طبي", true) || store.categoryId.contains("عياد", true) || store.categoryId.contains("medical", true) || store.name.contains("مستشفى", true) || store.name.contains("مركز طبي", true) || store.name.contains("عيادة", true)
    val isRestaurant = store.categoryId.contains("مطعم", true) || store.categoryId.contains("كافيه", true) || store.categoryId.contains("restaurant", true)

    val sectionTitle = when {
        isMedical -> tr(
            "🏥 الخدمات الطبية والأقسام الصحية للحجز (${storeProducts.size}):",
            "🏥 Medical Services & Departments (${storeProducts.size}):"
        )
        isRestaurant -> tr(
            "🍽️ الوجبات والأطباق المتاحة للطلب (${storeProducts.size}):",
            "🍽️ Meals & Dishes Available (${storeProducts.size}):"
        )
        else -> tr(
            "🛍️ السلع والمنتجات والخدمات (${storeProducts.size}):",
            "🛍️ Products & Services (${storeProducts.size}):"
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = sectionTitle,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = themeColors.accent,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (isOwnerOrAdmin) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = onShowAddProduct,
                    shape = RoundedCornerShape(8.dp),
                    color = StatusSuccess,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        val itemTypeLabel = when {
                            isMedical -> tr("خدمة", "Service")
                            isRestaurant -> tr("وجبة", "Dish")
                            else -> tr("سلعة/خدمة", "Item")
                        }
                        Text("${tr("➕ إضافة", "➕ Add")} $itemTypeLabel", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                    }
                }

                Surface(
                    onClick = onShowBulkPrice,
                    shape = RoundedCornerShape(8.dp),
                    color = StatusWarning,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(tr("📈 رفع/تعديل الأسعار", "📈 Adjust Prices"), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OnColorDark)
                    }
                }
            }
        }
    }

    if (productCategories.isNotEmpty()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = Color.Transparent,
            contentColor = themeColors.accent,
            edgePadding = 0.dp,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        ) {
            productCategories.forEachIndexed { index, catName ->
                val count = when (catName) {
                    "الكل" -> storeProducts.size
                    "خدمات" -> storeProducts.count { it.description.contains("خدمة") || it.name.contains("خدمة") }
                    "عروض" -> storeProducts.count { it.isOffer || it.discountPercent > 0 || it.oldPrice > it.price }
                    else -> storeProducts.count { it.category == catName }
                }
                val displayCatName = when (catName) {
                    "الكل" -> tr("الكل", "All")
                    "خدمات" -> tr("خدمات", "Services")
                    "عروض" -> tr("عروض", "Offers")
                    else -> catName
                }
                Tab(
                    selected = selectedTabIndex == index,
                    onClick = { onTabSelected(index) },
                    text = {
                        Text(
                            text = "$displayCatName ($count)",
                            fontSize = 11.sp,
                            fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Medium,
                            color = if (selectedTabIndex == index) themeColors.accent else themeColors.textSecondary
                        )
                    }
                )
            }
        }
    }

    // Filtered Products List
    val filteredProducts = remember(selectedTabIndex, storeProducts, productCategories) {
        if (selectedTabIndex >= productCategories.size) storeProducts
        else {
            val activeCat = productCategories[selectedTabIndex]
            when (activeCat) {
                "الكل" -> storeProducts
                "خدمات" -> storeProducts.filter { it.description.contains("خدمة") || it.name.contains("خدمة") }
                "عروض" -> storeProducts.filter { it.isOffer || it.discountPercent > 0 || it.oldPrice > it.price }
                else -> storeProducts.filter { it.category == activeCat }
            }
        }
    }

    if (filteredProducts.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isMedical) {
                    tr("لا توجد خدمات طبية مسجلة حالياً.", "No medical services listed yet.")
                } else {
                    tr("لا توجد منتجات متوفرة في هذا التبويب حالياً.", "No products available in this category yet.")
                },
                color = themeColors.textSecondary,
                fontSize = 11.sp
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            filteredProducts.forEach { product ->
                ProductListItemCard(
                    product = product,
                    isOwnerOrAdmin = isOwnerOrAdmin,
                    themeColors = themeColors,
                    viewModel = viewModel,
                    isMedical = isMedical,
                    isRestaurant = isRestaurant,
                    onOrderClick = { onOrderProductClick(product) }
                )
            }
        }
    }

    HorizontalDivider(color = themeColors.accent.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 12.dp))

    // 6. REVIEWS & RATINGS SECTION
    val totalReviewsCount = storeReviews.size + customReviews.size
    Text(
        tr("⭐ التقييمات وآراء العملاء ($totalReviewsCount):", "⭐ Customer Reviews & Ratings ($totalReviewsCount):"),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = themeColors.accent
    )

    // Custom real-time reviews
    customReviews.forEach { rev ->
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(rev.userName, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                    Row {
                        repeat(rev.rating.toInt()) { Text("⭐", fontSize = 9.sp) }
                    }
                }
                Text(rev.comment, fontSize = 10.sp, color = themeColors.textSecondary)
            }
        }
    }

    // Existing ratings
    storeReviews.forEach { rev ->
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(rev.userName, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                    Row {
                        repeat(rev.rating.toInt()) { Text("⭐", fontSize = 9.sp) }
                    }
                }
                Text(rev.comment, fontSize = 10.sp, color = themeColors.textSecondary)
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // 7. Interactive Review Input (Material 3 style)
    ReviewInput(
        onSubmit = { rating, comment ->
            val newRating = RatingEntity(
                id = java.util.UUID.randomUUID().toString(),
                targetId = store.id,
                targetType = "STORE",
                userId = currentUserId,
                userName = currentUserName.ifEmpty { trText("عميل التطبيق", "App Customer", isEn) },
                rating = rating.toFloat(),
                comment = comment,
                timestamp = System.currentTimeMillis()
            )
            DataManager.submitReview(
                shopId = store.id,
                ratingEntity = newRating,
                onSuccess = {
                    android.widget.Toast.makeText(
                        context,
                        trText("✅ تم إرسال تقييمك بنجاح!", "✅ Review submitted successfully!", isEn),
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                },
                onFailure = {
                    android.widget.Toast.makeText(
                        context,
                        trText("❌ فشل إرسال التقييم: ${it.localizedMessage}", "❌ Failed to submit review: ${it.localizedMessage}", isEn),
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }
    )
}
