package com.example

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.*
import com.example.ui.theme.*
import com.example.utils.*

@Composable
fun StoreListItemCard(
    store: StoreEntity,
    themeColors: VisualThemePalette,
    onClick: () -> Unit,
    viewModel: MainViewModel,
    onChatClick: (() -> Unit)? = null
) {
    val settingsState = viewModel.settings.collectAsStateWithLifecycle().value ?: AdminSettingsEntity()
    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()
    val isAdmin = AdminSecurityManager.isStaffRole(adminRole)
    val context = LocalContext.current
    val isEn = isEnglish()

    var showAdminQuickEditDialog by remember { mutableStateOf(false) }
    var editStoreName by remember(store) { mutableStateOf(store.name) }
    var editStoreLogo by remember(store) { mutableStateOf(store.logoImage) }
    var editStoreCover by remember(store) { mutableStateOf(store.coverImage) }
    var editStorePhone by remember(store) { mutableStateOf(store.phone) }
    var editStoreHours by remember(store) { mutableStateOf(store.workingHours) }

    val logoBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, key1 = store.logoImage) {
        value = if (store.logoImage.isNotEmpty() && !store.logoImage.startsWith("http") && !store.logoImage.startsWith("content")) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                ImageUtils.decodeBase64BitmapSafely(store.logoImage, maxDimensionPx = 360)?.asImageBitmap()
            }
        } else null
    }

    val coverBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, key1 = store.coverImage) {
        value = if (store.coverImage.isNotEmpty() && !store.coverImage.startsWith("http") && !store.coverImage.startsWith("content")) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                ImageUtils.decodeBase64BitmapSafely(store.coverImage, maxDimensionPx = 720)?.asImageBitmap()
            }
        } else null
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = (settingsState.cardMarginHorizontal * 0.6f).dp, vertical = (settingsState.cardMarginVertical * 0.6f).dp)
            .clickable { onClick() }
            .border(
                1.dp,
                if (store.isPinned) themeColors.accent else themeColors.accent.copy(alpha = 0.12f),
                RoundedCornerShape(8.dp)
            )
    ) {
        Column {
            // Header Cover Image Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(69.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                themeColors.primary,
                                themeColors.secondary
                            )
                        )
                    )
            ) {
                val loadedCover = coverBitmap
                if (loadedCover != null) {
                    androidx.compose.foundation.Image(
                        bitmap = loadedCover,
                        contentDescription = tr("غلاف المركز", "Store Cover"),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else if (store.coverImage.isNotEmpty()) {
                    com.example.ui.components.SmartAsyncImage(
                        model = store.coverImage,
                        contentDescription = tr("غلاف المركز", "Store Cover"),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        fallbackEmoji = "🏪"
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(themeColors.primary.copy(alpha = 0.6f), themeColors.secondary)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = store.name,
                            color = themeColors.scheme.onSecondary.copy(alpha = 0.55f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                }

                if (store.isPinned) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .background(themeColors.accent, RoundedCornerShape(bottomEnd = 12.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(tr("📌 مثبت في الصدارة", "📌 Pinned"), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = themeColors.scheme.onTertiary)
                    }
                }

                if (!store.isActive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .background(StatusError, RoundedCornerShape(bottomStart = 12.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(tr("قيد المراجعة والتحقق", "Under Review"), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                    }
                }

                if (isAdmin) {
                    IconButton(
                        onClick = { showAdminQuickEditDialog = true },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(48.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .background(StatusOverlayDark.copy(alpha = 0.72f), CircleShape)
                        ) {
                            Text("✏️", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Core Profile Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Logo/Avatar Container
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(themeColors.background)
                        .border(1.dp, themeColors.accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val loadedLogo = logoBitmap
                    if (loadedLogo != null) {
                        androidx.compose.foundation.Image(
                            bitmap = loadedLogo,
                            contentDescription = tr("شعار المركز", "Store Logo"),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else if (store.logoImage.isNotEmpty()) {
                        com.example.ui.components.SmartAsyncImage(
                            model = store.logoImage,
                            contentDescription = tr("شعار المركز", "Store Logo"),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            fallbackEmoji = "🏪"
                        )
                    } else {
                        val categoryIcon = when {
                            store.categoryId.contains("medical") || store.name.contains("طبي") || store.name.contains("عيادة") -> "🏥"
                            store.categoryId.contains("restaurant") || store.name.contains("مطعم") || store.name.contains("كافيه") -> "🍔"
                            store.categoryId.contains("realestate") || store.name.contains("عقار") || store.name.contains("مقاولات") -> "🏢"
                            else -> "🏪"
                        }
                        Text(categoryIcon, fontSize = 16.sp)
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(store.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        if (store.isVip && settingsState.showVipBadge) {
                            Box(
                                modifier = Modifier
                                    .background(StatusAmberDark, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text("🏆 VIP", fontSize = 8.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.width(3.dp))
                        }
                        if (store.isVerified && settingsState.showVerifiedBadge) {
                            Box(
                                modifier = Modifier
                                    .background(StatusInfo, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(tr("✅ موثق", "✅ Verified"), fontSize = 8.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (store.description.isNotEmpty()) {
                        Text(store.description, fontSize = 10.sp, color = themeColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "🕒 ${store.workingHours.ifEmpty { tr("09:00 ص - 10:00 م", "09:00 AM - 10:00 PM") }}",
                            fontSize = 9.sp,
                            color = themeColors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (store.localNeighborhood.isNotEmpty()) {
                            Text(
                                text = "📍 ${store.localNeighborhood}",
                                fontSize = 9.sp,
                                color = themeColors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("⭐", fontSize = 11.sp)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(String.format(java.util.Locale.US, "%.1f", store.rating), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                    }
                    Text(tr("(${store.numReviews} تقييم)", "(${store.numReviews} reviews)"), fontSize = 8.sp, color = themeColors.textSecondary)
                }
            }

            HorizontalDivider(color = themeColors.border.copy(alpha = 0.25f), modifier = Modifier.padding(horizontal = 10.dp))

            // Communication & Action Buttons Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Direct Dial
                if (settingsState.showCallButton) {
                    Button(
                        onClick = {
                            if (store.phone.isNotBlank()) {
                                SosDispatcher.safeStart(context, SosDispatcher.dialIntent(store.phone))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(tr("📞 اتصال", "📞 Call"), fontSize = 10.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                    }
                }

                // Instant Chat
                if (settingsState.showInstantChatButton) {
                    Button(
                        onClick = {
                            if (onChatClick != null) {
                                onChatClick()
                            } else {
                                viewModel.openOrCreateChatChannel(
                                    targetId = store.id,
                                    targetType = "STORE",
                                    targetName = store.name,
                                    targetPhone = store.phone,
                                    onCreated = {
                                        viewModel.triggerNotification(
                                            trText("💬 تم فتح المحادثة الفورية مع متجر ${store.name}", "💬 Instant chat opened with ${store.name}", isEn)
                                        )
                                    }
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary.copy(alpha = 0.2f)),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.3f))
                    ) {
                        Text(tr("📩 محادثة", "📩 Chat"), fontSize = 10.sp, color = themeColors.textPrimary, fontWeight = FontWeight.Bold)
                    }
                }

                // Map View (In-App)
                if (LandmarkAddress.isValid(store.latitude, store.longitude)) {
                    Button(
                        onClick = { viewModel.openInAppMap(store.latitude, store.longitude, store.name, startNavigation = false) },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusTeal),
                        modifier = Modifier.weight(0.95f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(tr("🗺️ الموقع", "🗺️ Map"), fontSize = 10.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                    }
                }

                // Voice Call (In-App) - Controlled strictly by Admin toggle & engine linkage
                if (AgoraVoiceManager.isVoiceCallAvailableToUsers(settingsState)) {
                    Button(
                        onClick = {
                            viewModel.startVoiceCall(store.name, trText("مركز تجاري / متجر", "Commercial Center / Store", isEn))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusInfoStrong),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(tr("🎙️ مكالمة", "🎙️ Call"), fontSize = 10.sp, color = OnColorLight, fontWeight = FontWeight.Bold)
                    }
                }

                // Details
                Button(
                    onClick = onClick,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(0.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(tr("🔍 التفاصيل", "🔍 Details"), fontSize = 10.sp, color = themeColors.scheme.onTertiary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Admin Quick Edit Modal for Store Card
    if (showAdminQuickEditDialog) {
        Dialog(onDismissRequest = { showAdminQuickEditDialog = false }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, themeColors.accent),
                modifier = Modifier.padding(12.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(tr("⚙️ تعديل وتنسيق بطاقة المركز/المتجر", "⚙️ Edit Store / Center Card"), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)

                    OutlinedTextField(
                        value = editStoreName,
                        onValueChange = { editStoreName = it },
                        label = { Text(tr("اسم المتجر / المركز", "Store / Center Name"), color = themeColors.textSecondary) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = editStoreLogo,
                        onValueChange = { editStoreLogo = it },
                        label = { Text(tr("رابط الشعار / الصورة الشخصية (URL / Base64)", "Logo URL / Base64"), color = themeColors.textSecondary) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = editStoreCover,
                        onValueChange = { editStoreCover = it },
                        label = { Text(tr("رابط صورة الغلاف العلوي (URL / Base64)", "Cover Image URL / Base64"), color = themeColors.textSecondary) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = editStorePhone,
                        onValueChange = { editStorePhone = it },
                        label = { Text(tr("رقم الهاتف / الجوال", "Phone Number"), color = themeColors.textSecondary) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = editStoreHours,
                        onValueChange = { editStoreHours = it },
                        label = { Text(tr("ساعات العمل والدوام", "Working Hours"), color = themeColors.textSecondary) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showAdminQuickEditDialog = false },
                            border = BorderStroke(1.dp, themeColors.border),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(tr("إلغاء", "Cancel"), color = themeColors.textPrimary, maxLines = 1, softWrap = false)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val cleanName = editStoreName.trim()
                                if (cleanName.isBlank()) {
                                    viewModel.triggerNotification(trText("⚠️ اسم المتجر مطلوب", "⚠️ Store name is required", isEn))
                                    return@Button
                                }
                                viewModel.saveStore(
                                    store.copy(
                                        name = cleanName,
                                        logoImage = editStoreLogo.trim(),
                                        coverImage = editStoreCover.trim(),
                                        phone = editStorePhone.trim(),
                                        workingHours = editStoreHours.trim()
                                    )
                                )
                                showAdminQuickEditDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(tr("حفظ التعديلات", "Save Changes"), color = themeColors.scheme.onTertiary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
