package com.example

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.example.utils.*
import com.example.ui.*
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.*
import com.example.ui.*
import com.example.ui.theme.*
import com.example.utils.*

// --------------------------------------------------------
// STORE DETAILS DIALOG
// --------------------------------------------------------
@Composable
fun StoreDetailsDialog(
    store: StoreEntity,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit,
    onOrderProductClick: (ProductEntity) -> Unit
) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    val ratings by viewModel.ratings.collectAsStateWithLifecycle()
    val customReviews by remember(store.id) {
        DataManager.getRatingReviews(store.id)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserName by viewModel.currentUserName.collectAsStateWithLifecycle()
    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isEn = isEnglish()

    val isOwnerOrAdmin = remember(adminRole, currentUserId, store) {
        AdminSecurityManager.isStaffRole(adminRole) || store.ownerId == currentUserId || store.phone == currentUserId
    }

    val storeProducts = remember(products, store.id) {
        products.filter { it.storeId == store.id && !it.isDeleted && it.isAvailable }
    }
    val storeReviews = remember(ratings, store.id) {
        ratings.filter { it.targetId == store.id && it.targetType == "STORE" && it.isApproved }
    }

    // Dynamic Categories Tabs (canonical filter keys kept consistent for filtering)
    val productCategories = remember(storeProducts) {
        val cats = storeProducts.map { it.category }.filter { it.isNotBlank() }.distinct().toMutableList()
        val defaultTabs = mutableListOf("الكل", "خدمات", "عروض")
        cats.forEach { c -> if (!defaultTabs.contains(c)) defaultTabs.add(c) }
        defaultTabs
    }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var showEditStoreDialog by remember { mutableStateOf(false) }
    var showBulkPriceDialog by remember { mutableStateOf(false) }
    var showAddProductDialog by remember { mutableStateOf(false) }

    // Cover & Logo Image Pickers for Owner/Admin
    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val base64 = com.example.utils.compressAndResizeImageUri(context, it, 800, 70)
                if (base64.isNotEmpty()) {
                    viewModel.saveStore(store.copy(coverImage = base64))
                    Toast.makeText(
                        context,
                        trText("📸 تم تحديث صورة الغلاف بنجاح!", "📸 Cover image updated successfully!", isEn),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (_: Exception) {
                Toast.makeText(
                    context,
                    trText("فشل تحميل الصورة", "Failed to load image", isEn),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val base64 = com.example.utils.compressAndResizeImageUri(context, it, 800, 70)
                if (base64.isNotEmpty()) {
                    viewModel.saveStore(store.copy(logoImage = base64))
                    Toast.makeText(
                        context,
                        trText("🖼️ تم تحديث صورة الشعار بنجاح!", "🖼️ Logo image updated successfully!", isEn),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (_: Exception) {
                Toast.makeText(
                    context,
                    trText("فشل تحميل الصورة", "Failed to load image", isEn),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = themeColors.background,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                // 1. Cover Image Banner
                val hasCover = store.coverImage.isNotEmpty()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (hasCover) 140.dp else 90.dp)
                        .background(Brush.horizontalGradient(listOf(StatusCoverStart, StatusChipDarkContainer)))
                ) {
                    val coverBitmap = rememberBase64Bitmap(store.coverImage)
                    if (coverBitmap != null) {
                        Image(
                            bitmap = coverBitmap,
                            contentDescription = tr("صورة غلاف المتجر", "Store cover image"),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else if (store.coverImage.startsWith("http")) {
                        com.example.ui.components.SmartAsyncImage(
                            model = store.coverImage,
                            contentDescription = tr("صورة غلاف المتجر", "Store cover image"),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            fallbackEmoji = "🏪"
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Text(
                                text = "🏙️ ${store.name}",
                                color = OnColorLight,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Top Action Buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isOwnerOrAdmin) {
                            Button(
                                onClick = { coverPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                colors = ButtonDefaults.buttonColors(containerColor = Black.copy(alpha = 0.65f)),
                                modifier = Modifier.heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(tr("📸 تغيير الغلاف", "📸 Change Cover"), color = OnColorLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Spacer(modifier = Modifier.width(10.dp))
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .background(Black.copy(alpha = 0.65f), CircleShape)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = tr("إغلاق", "Close"), tint = OnColorLight, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                // 2. Logo Avatar & Business Details
                Column(
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Logo Avatar Box
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(themeColors.surface)
                                .border(3.dp, themeColors.accent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            val logoBitmap = rememberBase64Bitmap(store.logoImage)
                            if (logoBitmap != null) {
                                Image(
                                    bitmap = logoBitmap,
                                    contentDescription = tr("شعار المتجر", "Store logo"),
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else if (store.logoImage.startsWith("http")) {
                                com.example.ui.components.SmartAsyncImage(
                                    model = store.logoImage,
                                    contentDescription = tr("شعار المتجر", "Store logo"),
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    fallbackEmoji = "🏪"
                                )
                            } else {
                                Text(
                                    text = if (store.categoryId.contains("rest") || store.name.contains("مطعم") || store.name.contains("كافيه")) "🍔" else "🏪",
                                    fontSize = 32.sp
                                )
                            }

                            if (isOwnerOrAdmin) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .minimumInteractiveComponentSize()
                                        .background(themeColors.accent, CircleShape)
                                        .clickable { logoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                                        .padding(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = tr("تعديل الشعار", "Edit Logo"),
                                        tint = themeColors.scheme.onTertiary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = store.name,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = themeColors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (store.isVerified) {
                                    Text(tr("✔️ معتمد", "✔️ Verified"), fontSize = 10.sp, color = StatusSuccess, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = "👤 ${tr("المالك:", "Owner:")} ${store.ownerName.ifEmpty { tr("إدارة المركز", "Center Management") }}",
                                fontSize = 11.sp,
                                color = themeColors.textSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Basic Badges (Rating, Neighborhood, Hours)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = themeColors.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.2f)),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "⭐ ${store.rating} (${store.numReviews} ${tr("تقييم", "reviews")})",
                                    fontSize = 11.sp,
                                    color = StatusAmberDark,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            color = themeColors.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.2f)),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "📍 ${store.localNeighborhood.ifEmpty { tr("اليمن", "Yemen") }}",
                                    fontSize = 11.sp,
                                    color = themeColors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            color = themeColors.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.2f)),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "🕒 ${store.workingHours.ifEmpty { tr("24 ساعة", "24 Hours") }}",
                                    fontSize = 10.sp,
                                    color = themeColors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // 3. Direct Contact Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                if (store.phone.isNotBlank()) {
                                    SosDispatcher.safeStart(context, SosDispatcher.dialIntent(store.phone))
                                } else {
                                    Toast.makeText(
                                        context,
                                        trText("رقم الهاتف غير متوفر", "Phone number unavailable", isEn),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccessGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr("اتصال", "Call"), color = OnColorLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                val cleanPhone = store.phone.replace("+", "").replace(" ", "")
                                if (cleanPhone.isBlank()) {
                                    Toast.makeText(
                                        context,
                                        trText("رقم الواتساب غير متوفر", "WhatsApp number unavailable", isEn),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    runCatching {
                                        val u = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$cleanPhone"))
                                        context.startActivity(u)
                                    }.onFailure {
                                        Toast.makeText(
                                            context,
                                            trText("تعذر فتح تطبيق واتساب", "Could not open WhatsApp", isEn),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusTealBright),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp)
                        ) {
                            Text(tr("💬 واتساب", "💬 WhatsApp"), color = OnColorLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                runCatching {
                                    val shareBody = if (isEn) {
                                        "🏪 Visit ${store.name} on Yemen Services Directory!\n📞 Contact: ${store.phone}\n📍 ${store.localNeighborhood}"
                                    } else {
                                        "🏪 تفضل بزيارة صفحة ${store.name} على دليل خدمات اليمن!\n📞 للتواصل: ${store.phone}\n📍 ${store.localNeighborhood}"
                                    }
                                    val shareIntent = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, shareBody)
                                        type = "text/plain"
                                    }
                                    context.startActivity(
                                        Intent.createChooser(
                                            shareIntent,
                                            trText("مشاركة المتجر", "Share Store", isEn)
                                        )
                                    )
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        trText("تعذر فتح قائمة المشاركة", "Could not open share sheet", isEn),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusInfo),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr("مشاركة", "Share"), color = OnColorLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    StoreDetailsOwnerAndMediaSection(
                        store = store,
                        storeProducts = storeProducts,
                        isOwnerOrAdmin = isOwnerOrAdmin,
                        adminRole = adminRole,
                        themeColors = themeColors,
                        viewModel = viewModel,
                        showEditStoreDialog = showEditStoreDialog,
                        onShowEditStoreDialogChange = { showEditStoreDialog = it },
                        showBulkPriceDialog = showBulkPriceDialog,
                        onShowBulkPriceDialogChange = { showBulkPriceDialog = it },
                        showAddProductDialog = showAddProductDialog,
                        onShowAddProductDialogChange = { showAddProductDialog = it },
                        onDismissStore = onDismiss
                    )

                    StoreDetailsProductsAndReviewsSection(
                        store = store,
                        storeProducts = storeProducts,
                        productCategories = productCategories,
                        selectedTabIndex = selectedTabIndex,
                        onTabSelected = { selectedTabIndex = it },
                        isOwnerOrAdmin = isOwnerOrAdmin,
                        onShowAddProduct = { showAddProductDialog = true },
                        onShowBulkPrice = { showBulkPriceDialog = true },
                        onOrderProductClick = onOrderProductClick,
                        customReviews = customReviews,
                        storeReviews = storeReviews,
                        currentUserId = currentUserId,
                        currentUserName = currentUserName,
                        themeColors = themeColors,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}
