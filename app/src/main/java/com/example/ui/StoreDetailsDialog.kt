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
import com.example.ui.MainViewModel
import com.example.ui.ProductAttachmentsSection
import com.example.ui.ProductListItemCard
import com.example.ui.SpecialOffersSection
import com.example.ui.components.ReviewInput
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

    val isOwnerOrAdmin = remember(adminRole, currentUserId, store) {
        AdminSecurityManager.isStaffRole(adminRole) || store.ownerId == currentUserId || store.phone == currentUserId
    }

    val storeProducts = remember(products, store.id) {
        products.filter { it.storeId == store.id && !it.isDeleted && it.isAvailable }
    }
    val storeReviews = remember(ratings, store.id) {
        ratings.filter { it.targetId == store.id && it.targetType == "STORE" && it.isApproved }
    }

    // Dynamic Categories Tabs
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

    var userRatingInput by remember { mutableStateOf(5f) }
    var userCommentInput by remember { mutableStateOf("") }

    // Cover & Logo Image Pickers for Owner/Admin
    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val base64 = com.example.utils.compressAndResizeImageUri(context, it, 800, 70)
                if (base64.isNotEmpty()) {
                    viewModel.saveStore(store.copy(coverImage = base64))
                    android.widget.Toast.makeText(context, "📸 تم تحديث صورة الغلاف بنجاح!", android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "فشل تحميل الصورة", android.widget.Toast.LENGTH_SHORT).show()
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
                    android.widget.Toast.makeText(context, "🖼️ تم تحديث صورة الشعار بنجاح!", android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "فشل تحميل الصورة", android.widget.Toast.LENGTH_SHORT).show()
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
                        .background(Brush.horizontalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))))
                ) {
                    val coverBitmap = rememberBase64Bitmap(store.coverImage)
                    if (coverBitmap != null) {
                        Image(
                            bitmap = coverBitmap,
                            contentDescription = "Cover",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else if (store.coverImage.startsWith("http")) {
                        com.example.ui.components.SmartAsyncImage(
                            model = store.coverImage,
                            contentDescription = "Cover",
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
                            Text("🏙️ ${store.name}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Black.copy(alpha = 0.65f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("📸 تغيير الغلاف", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Spacer(modifier = Modifier.width(10.dp))
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                // 2. Logo Avatar & Business Details (Seamless clean layout without empty spaces)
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
                                    contentDescription = "Logo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else if (store.logoImage.startsWith("http")) {
                                com.example.ui.components.SmartAsyncImage(
                                    model = store.logoImage,
                                    contentDescription = "Logo",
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
                                        .padding(4.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Logo", tint = Color.Black, modifier = Modifier.size(12.dp))
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = store.name,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (store.isVerified) {
                                    Text("✔️ معتمد", fontSize = 10.sp, color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = "👤 المالك: ${store.ownerName.ifEmpty { "إدارة المركز" }}",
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
                                Text("⭐ ${store.rating} (${store.numReviews} تقييم)", fontSize = 11.sp, color = Color(0xFFFFD700), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Surface(
                            color = themeColors.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.2f)),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("📍 ${store.localNeighborhood.ifEmpty { "اليمن" }}", fontSize = 11.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Surface(
                            color = themeColors.surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.2f)),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("🕒 ${store.workingHours.ifEmpty { "24 ساعة" }}", fontSize = 10.sp, color = Color.LightGray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // 3. World-Class Direct Contact Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                if (store.phone.isNotBlank()) {
                                    com.example.utils.SosDispatcher.safeStart(context, com.example.utils.SosDispatcher.dialIntent(store.phone))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Icon(Icons.Default.Call, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("اتصال", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                runCatching {
                                    val cleanPhone = store.phone.replace("+", "").replace(" ", "")
                                    val u = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$cleanPhone"))
                                    context.startActivity(u)
                                }.onFailure {
                                    Toast.makeText(context, "تعذر فتح تطبيق واتساب", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Text("💬 واتساب", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                runCatching {
                                    val shareIntent = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, "🏪 تفضل بزيارة صفحة ${store.name} على دليل خدمات اليمن!\n📞 للتواصل: ${store.phone}\n📍 ${store.localNeighborhood}")
                                        type = "text/plain"
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "مشاركة المتجر"))
                                }.onFailure {
                                    Toast.makeText(context, "تعذر فتح قائمة المشاركة", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            Icon(Icons.Default.Share, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("مشاركة", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
