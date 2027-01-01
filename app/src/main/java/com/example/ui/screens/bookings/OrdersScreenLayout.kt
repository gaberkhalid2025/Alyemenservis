@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.ui.screens.bookings

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OrderEntity
import com.example.data.models.OrderStatus
import com.example.ui.*
import com.example.ui.helpers.AppPreferenceHelper
import com.example.utils.VisualThemePalette

@Composable
fun OrdersScreenLayout(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onRequestQuickService: () -> Unit = {}
) {
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val instantRequests by viewModel.instantRequests.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val isEn = isEnglish()

    var customPhoneInput by remember { mutableStateOf("") }
    var guestVerifyInput by remember { mutableStateOf("") }
    val isLoggedInByPhone = currentUserPhone.isNotBlank()
    val fbUid = remember {
        runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }
            .getOrNull()?.takeIf { !it.isAnonymous }?.uid.orEmpty()
    }
    val hasValidGuestSessionId = currentUserId.isNotBlank() && !currentUserId.equals("guest", ignoreCase = true)
    val activePhone = remember(currentUserPhone, customPhoneInput) {
        currentUserPhone.ifEmpty { customPhoneInput }
    }
    val cleanActivePhone = remember(activePhone) {
        AppPreferenceHelper.normalizePhoneNumber(activePhone)
    }

    var selectedTab by remember { mutableIntStateOf(0) }

    val myInstantRequests = remember(instantRequests, cleanActivePhone, currentUserId, fbUid, guestVerifyInput, isLoggedInByPhone) {
        val verifyTrim = guestVerifyInput.trim()
        instantRequests.filter { req ->
            val ownedBySession = (hasValidGuestSessionId && req.userId == currentUserId) ||
                (fbUid.isNotBlank() && req.userId == fbUid)
            val reqPhoneClean = AppPreferenceHelper.normalizePhoneNumber(req.userPhone)
            val phoneMatches = cleanActivePhone.length >= 7 && reqPhoneClean == cleanActivePhone
            val guestVerified = isLoggedInByPhone || (
                verifyTrim.length >= 3 && (
                    req.requestCode.equals(verifyTrim, ignoreCase = true) ||
                        req.id.endsWith(verifyTrim, ignoreCase = true) ||
                        (req.userName.isNotBlank() && req.userName.trim().equals(verifyTrim, ignoreCase = true))
                    )
                )
            ownedBySession || (phoneMatches && guestVerified)
        }.sortedByDescending { it.createdAt }
    }

    val myOrders = remember(orders, cleanActivePhone, activePhone, guestVerifyInput, isLoggedInByPhone) {
        if (cleanActivePhone.length < 7 && activePhone.isBlank()) {
            emptyList()
        } else {
            val verifyTrim = guestVerifyInput.trim()
            orders.filter { order ->
                val orderPhoneClean = AppPreferenceHelper.normalizePhoneNumber(order.customerPhone)
                val phoneMatches = (cleanActivePhone.length >= 7 && orderPhoneClean == cleanActivePhone) ||
                    (isLoggedInByPhone && order.customerPhone.trim() == activePhone.trim())
                val guestVerified = isLoggedInByPhone || (
                    verifyTrim.length >= 3 && (
                        order.id.endsWith(verifyTrim, ignoreCase = true) ||
                            (order.customerName.isNotBlank() && order.customerName.trim().equals(verifyTrim, ignoreCase = true))
                        )
                    )
                phoneMatches && guestVerified
            }.sortedByDescending { it.timestamp }
        }
    }

    var selectedOrderForDeletion by remember { mutableStateOf<OrderEntity?>(null) }
    var deletionCodeInput by remember { mutableStateOf("") }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColors.background)
            .padding(12.dp)
    ) {
        // Top Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(themeColors.primary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (selectedTab == 0) "⚡" else "🛍️", fontSize = 16.sp)
                }
                Column {
                    Text(
                        text = tr("📋 مركز متابعة طلباتي وضمان الخدمة", "📋 My Orders & Service Tracking"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.textPrimary
                    )
                    Text(
                        text = tr("تتبع الطلبات الفورية العاجلة ومشتريات المتاجر والمطاعم", "Track urgent service requests and store/restaurant orders"),
                        fontSize = 10.sp,
                        color = themeColors.textSecondary
                    )
                }
            }

            if (selectedTab == 1 && myOrders.isNotEmpty()) {
                Button(
                    onClick = { showDeleteAllConfirm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = tr("حذف الكل", "Delete All"), modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(tr("حذف الكل 🗑️", "Delete All 🗑️"), fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Navigation Tabs
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = themeColors.surface,
            contentColor = themeColors.accent,
            modifier = Modifier.padding(bottom = 8.dp).clip(RoundedCornerShape(10.dp))
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = {
                    Text(
                        tr("⚡ طلبات الخدمات العاجلة (${myInstantRequests.size})", "⚡ Urgent Requests (${myInstantRequests.size})"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selectedTab == 0) themeColors.accent else Color.LightGray
                    )
                }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = {
                    Text(
                        tr("🛍️ مشتريات المتاجر (${myOrders.size})", "🛍️ Store Orders (${myOrders.size})"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selectedTab == 1) themeColors.accent else Color.LightGray
                    )
                }
            )
        }

        // Prompt for phone entry if empty
        if (currentUserPhone.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.2f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = tr("🔐 استعراض آمن لطلباتك", "🔐 Secure Order Lookup"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.accent,
                        textAlign = TextAlign.Center
                    )
                    OutlinedTextField(
                        value = customPhoneInput,
                        onValueChange = { customPhoneInput = it },
                        placeholder = { Text(tr("رقم هاتفك (مثال: 777123456)", "Your phone (e.g. 777123456)"), color = themeColors.textSecondary, fontSize = 11.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = tr("الهاتف", "Phone"), tint = themeColors.accent, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(color = themeColors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedBorderColor = themeColors.accent,
                            unfocusedBorderColor = themeColors.border.copy(alpha = 0.5f),
                            focusedContainerColor = themeColors.surface,
                            unfocusedContainerColor = themeColors.surface
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = guestVerifyInput,
                        onValueChange = { guestVerifyInput = it },
                        placeholder = { Text(tr("رمز التحقق (آخر 6 أحرف من الطلب أو اسمك المسجل)", "Verification code (last 6 chars of order or your name)"), color = themeColors.textSecondary, fontSize = 10.5.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(color = themeColors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedBorderColor = themeColors.accent,
                            unfocusedBorderColor = themeColors.border.copy(alpha = 0.5f),
                            focusedContainerColor = themeColors.surface,
                            unfocusedContainerColor = themeColors.surface
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }
        }

        if (selectedTab == 0) {
            if (myInstantRequests.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text("⚡", fontSize = 52.sp)
                        Text(
                            text = if (activePhone.isBlank()) tr("يرجى كتابة رقم هاتفك أعلى الشاشة لعرض طلباتك", "Enter your phone number above to view your requests") else tr("لا توجد طلبات خدمات عاجلة مسجلة لهذا الرقم", "No urgent requests found for this phone number"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = themeColors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = tr("يمكنك إطلاق طلب فوري للحصول على عروض أسعار ومزايدات مباشرة من الفنيين والمزودين خلال دقائق", "Submit an instant request to receive quotes directly from technicians within minutes"),
                            fontSize = 11.sp,
                            color = themeColors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRequestQuickService,
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent, contentColor = themeColors.scheme.onTertiary),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(tr("⚡ اطلب خدمتك الآن (المزاد العكسي)", "⚡ Request Service Now"), fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(myInstantRequests, key = { it.id }) { req ->
                        InstantRequestOrderCard(req = req, viewModel = viewModel, themeColors = themeColors)
                    }
                }
            }
        } else {
            val newCount = remember(myOrders) { myOrders.count { it.status == OrderStatus.PENDING.code || it.status.isEmpty() } }
            val inProgressCount = remember(myOrders) { myOrders.count { it.status == OrderStatus.PROCESSING.code } }
            val completedCount = remember(myOrders) { myOrders.count { it.status == OrderStatus.COMPLETED.code } }
            val cancelledCount = remember(myOrders) { myOrders.count { it.status == OrderStatus.CANCELLED.code } }

            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = themeColors.surface.copy(alpha = 0.8f)),
                border = BorderStroke(0.6.dp, themeColors.accent.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🔴 $newCount", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
                        Text(tr("جديدة", "New"), fontSize = 9.sp, color = Color.LightGray)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🟡 $inProgressCount", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF59E0B))
                        Text(tr("قيد التجهيز", "In Progress"), fontSize = 9.sp, color = Color.LightGray)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🟢 $completedCount", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF10B981))
                        Text(tr("مكتملة", "Completed"), fontSize = 9.sp, color = Color.LightGray)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("⚫ $cancelledCount", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                        Text(tr("ملغية", "Cancelled"), fontSize = 9.sp, color = Color.LightGray)
                    }
                }
            }

            if (activePhone.isBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🛍️", fontSize = 48.sp)
                        Text(tr("اكتب رقم هاتفك أعلاه لعرض طلباتك", "Enter your phone number above to view your orders"), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Gray)
                    }
                }
            } else if (myOrders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("📭", fontSize = 48.sp)
                        Text(tr("لا توجد أي طلبات شراء مسجلة لهذا الرقم", "No store orders found for this phone number"), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Gray)
                        Text(tr("تأكد من رقم الهاتف أو اطلب سلعاً من المتاجر والمطاعم", "Check your phone number or order from stores & restaurants"), fontSize = 11.sp, color = Color.Gray)
                    }
                }
            } else {
                var orderPageLimit by remember { mutableIntStateOf(20) }
                val paginatedOrders = remember(myOrders, orderPageLimit) {
                    myOrders.take(orderPageLimit)
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(paginatedOrders, key = { it.id }) { order ->
                        StoreOrderCard(
                            order = order,
                            themeColors = themeColors,
                            onRequestDelete = {
                                selectedOrderForDeletion = it
                                deletionCodeInput = ""
                            }
                        )
                    }

                    if (myOrders.size > paginatedOrders.size) {
                        item {
                            Button(
                                onClick = { orderPageLimit += 20 },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface)
                            ) {
                                Text(tr("تحميل المزيد من الطلبات (${paginatedOrders.size} من ${myOrders.size})", "Load More Orders (${paginatedOrders.size} of ${myOrders.size})"), color = themeColors.accent, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    val orderToDelete = selectedOrderForDeletion
    if (orderToDelete != null) {
        OrderDeletionDialog(
            order = orderToDelete,
            deletionCodeInput = deletionCodeInput,
            onDeletionCodeChange = { deletionCodeInput = it },
            themeColors = themeColors,
            onConfirmDelete = { orderId ->
                viewModel.deleteOrder(orderId)
                selectedOrderForDeletion = null
            },
            onDismiss = { selectedOrderForDeletion = null }
        )
    }

    if (showDeleteAllConfirm) {
        DeleteAllOrdersDialog(
            activePhone = activePhone,
            themeColors = themeColors,
            onConfirmDeleteAll = {
                viewModel.deleteAllOrders(activePhone)
                showDeleteAllConfirm = false
            },
            onDismiss = { showDeleteAllConfirm = false }
        )
    }
}
