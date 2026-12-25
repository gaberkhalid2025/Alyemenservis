package com.example.ui.screens.bookings

import android.widget.Toast
import com.example.ui.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AdminSettingsEntity
import com.example.data.BookingEntity
import com.example.ui.dialogs.BookingCancellationDialog
import com.example.utils.VisualThemePalette
import com.example.utils.resolveThemePalette

/**
 * 📋 BookingListScreen
 * شاشة "حجوزاتي" لإدارة وعرض الحجوزات العادية بتباين عالٍ بدون شريط علوي مكرر.
 */
@Composable
fun BookingListScreen(
    bookings: List<BookingEntity>,
    themeColors: VisualThemePalette = resolveThemePalette(AdminSettingsEntity()),
    currentUserId: String = "",
    isAdmin: Boolean = false,
    isProvider: Boolean = false,
    onBackClick: () -> Unit,
    onCreateNewBookingClick: () -> Unit,
    onUpdateBooking: (BookingEntity) -> Unit,
    onStatusChange: (BookingEntity, String) -> Unit = { _, _ -> },
    onCancelBooking: (BookingEntity, String, String) -> Unit, // booking, reason, password
    onDeleteBooking: (BookingEntity) -> Unit,
    onOpenChatClick: (BookingEntity) -> Unit,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    isPaymentFeatureEnabled: Boolean = false,
    onTrackStatusClick: ((BookingEntity) -> Unit)? = null,
    onSubmitPaymentClick: ((BookingEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    androidx.activity.compose.BackHandler(onBack = onBackClick)

    var selectedTabFilter by remember { mutableStateOf("ALL") } // ALL, ACTIVE, COMPLETED, CANCELLED
    var searchQuery by remember { mutableStateOf("") }

    var bookingToEdit by remember { mutableStateOf<BookingEntity?>(null) }
    var bookingToCancel by remember { mutableStateOf<BookingEntity?>(null) }
    var bookingToDelete by remember { mutableStateOf<BookingEntity?>(null) }

    val activeStatusSet = remember {
        setOf("PENDING", "UNDER_REVIEW", "ACCEPTED", "APPROVED", "IN_PROGRESS", "STARTED")
    }
    val completedStatusSet = remember {
        setOf("COMPLETED", "PAID", "CLOSED")
    }
    val cancelledStatusSet = remember {
        setOf("CANCELLED", "REJECTED")
    }

    val isAccentLight = remember(themeColors.accent) {
        androidx.core.graphics.ColorUtils.calculateLuminance(
            android.graphics.Color.argb(
                (themeColors.accent.alpha * 255).toInt(),
                (themeColors.accent.red * 255).toInt(),
                (themeColors.accent.green * 255).toInt(),
                (themeColors.accent.blue * 255).toInt()
            )
        ) > 0.45
    }
    val onAccentColor = if (isAccentLight) Color(0xFF0B1120) else Color.White

    // Pre-calculate tab counts efficiently with remember
    val totalCount = remember(bookings) { bookings.size }
    val activeCount = remember(bookings) { bookings.count { it.status.uppercase() in activeStatusSet } }
    val completedCount = remember(bookings) { bookings.count { it.status.uppercase() in completedStatusSet } }
    val cancelledCount = remember(bookings) { bookings.count { it.status.uppercase() in cancelledStatusSet } }

    // Filter bookings with derivedStateOf
    val filteredBookings by remember(bookings, selectedTabFilter, searchQuery) {
        derivedStateOf {
            val query = searchQuery.trim().lowercase()
            bookings.filter { bk ->
                val upperStatus = bk.status.uppercase()
                val matchesTab = when (selectedTabFilter) {
                    "ACTIVE" -> upperStatus in activeStatusSet
                    "COMPLETED" -> upperStatus in completedStatusSet
                    "CANCELLED" -> upperStatus in cancelledStatusSet
                    else -> true
                }

                val matchesQuery = query.isEmpty() ||
                    bk.bookingCode.lowercase().contains(query) ||
                    bk.bookingNumber.lowercase().contains(query) ||
                    bk.fullName.lowercase().contains(query) ||
                    bk.customerName.lowercase().contains(query) ||
                    bk.clientPhone.lowercase().contains(query) ||
                    bk.customerPhone.lowercase().contains(query) ||
                    bk.providerName.lowercase().contains(query)

                matchesTab && matchesQuery
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColors.background)
    ) {
        // Compact Inline Header Row (No duplicate Scaffold/TopAppBar)
        BookingListHeaderRow(
            context = context,
            isEn = isEn,
            totalCount = totalCount,
            activeCount = activeCount,
            filteredBookings = filteredBookings,
            themeColors = themeColors,
            onAccentColor = onAccentColor,
            onCreateNewBookingClick = onCreateNewBookingClick
        )

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    tr("بحث برقم الحجز، الاسم، أو الهاتف...", "Search by booking code, name, or phone..."),
                    color = themeColors.textSecondary.copy(alpha = 0.75f),
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null, tint = themeColors.accent)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = tr("مسح البحث", "Clear search"), tint = themeColors.textSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = themeColors.textPrimary,
                unfocusedTextColor = themeColors.textPrimary,
                focusedContainerColor = themeColors.surface,
                unfocusedContainerColor = themeColors.surface,
                focusedBorderColor = themeColors.accent,
                unfocusedBorderColor = themeColors.border,
                cursorColor = themeColors.accent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("bookings_search_input")
        )

        Spacer(modifier = Modifier.height(6.dp))

        // High-Contrast Filter Tabs
        BookingFilterTabs(
            selectedTabFilter = selectedTabFilter,
            totalCount = totalCount,
            activeCount = activeCount,
            completedCount = completedCount,
            cancelledCount = cancelledCount,
            themeColors = themeColors,
            onSelectTab = { selectedTabFilter = it }
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Booking List Content
        if (filteredBookings.isEmpty()) {
            BookingEmptyState(
                searchQuery = searchQuery,
                themeColors = themeColors,
                onAccentColor = onAccentColor,
                onCreateNewBookingClick = onCreateNewBookingClick
            )
        } else {
            var pageLimit by remember { mutableIntStateOf(20) }
            val paginatedList = remember(filteredBookings, pageLimit) {
                filteredBookings.take(pageLimit)
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp, top = 8.dp)
            ) {
                items(
                    items = paginatedList,
                    key = { it.id.ifBlank { it.bookingCode } }
                ) { bk ->
                    BookingCardItem(
                        booking = bk,
                        themeColors = themeColors,
                        currentUserId = currentUserId,
                        isAdmin = isAdmin,
                        isProvider = isProvider,
                        onStatusChange = onStatusChange,
                        onEditClick = { bookingToEdit = it },
                        onCancelClick = { bookingToCancel = it },
                        onDeleteClick = { bookingToDelete = it },
                        onOpenChatClick = { onOpenChatClick(it) },
                        isPaymentFeatureEnabled = isPaymentFeatureEnabled,
                        onTrackStatusClick = onTrackStatusClick,
                        onSubmitPaymentClick = onSubmitPaymentClick
                    )
                }

                if (filteredBookings.size > paginatedList.size) {
                    item {
                        Button(
                            onClick = { pageLimit += 20 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = themeColors.surface,
                                contentColor = themeColors.textPrimary
                            )
                        ) {
                            Text(
                                tr("تحميل المزيد من الحجوزات (${paginatedList.size} من ${filteredBookings.size})", "Load More Bookings (${paginatedList.size} of ${filteredBookings.size})"),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }

    // Edit Dialog
    val currentBookingToEdit = bookingToEdit
    if (currentBookingToEdit != null) {
        BookingEditDialog(
            booking = currentBookingToEdit,
            isAdmin = isAdmin,
            onDismiss = { bookingToEdit = null },
            onConfirmEdit = { updatedBooking, pass ->
                onUpdateBooking(updatedBooking)
                bookingToEdit = null
                Toast.makeText(context, trText("تم تحديث بيانات الحجز بنجاح", "Booking updated", isEn), Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Cancellation Dialog
    val bkCancel = bookingToCancel
    if (bkCancel != null) {
        val bk = bkCancel
        BookingCancellationDialog(
            booking = bk,
            onDismiss = { bookingToCancel = null },
            onConfirmCancel = { pass, reason ->
                onCancelBooking(bk, reason, pass)
                bookingToCancel = null
                Toast.makeText(context, trText("تم إرسال طلب إلغاء الحجز", "Cancellation request sent", isEn), Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Delete Confirmation Dialog
    val bkDelete = bookingToDelete
    if (bkDelete != null) {
        BookingDeleteConfirmDialog(
            booking = bkDelete,
            context = context,
            isEn = isEn,
            themeColors = themeColors,
            onDismiss = { bookingToDelete = null },
            onConfirmDelete = { bk ->
                onDeleteBooking(bk)
                bookingToDelete = null
            }
        )
    }
}
