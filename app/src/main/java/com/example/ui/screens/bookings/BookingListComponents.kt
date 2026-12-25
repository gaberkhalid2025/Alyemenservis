package com.example.ui.screens.bookings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BookingEntity
import com.example.ui.tr
import com.example.ui.trText
import com.example.utils.VisualThemePalette

@Composable
internal fun BookingListHeaderRow(
    context: Context,
    isEn: Boolean,
    totalCount: Int,
    activeCount: Int,
    filteredBookings: List<BookingEntity>,
    themeColors: VisualThemePalette,
    onAccentColor: Color,
    onCreateNewBookingClick: () -> Unit
) {
    var showExportMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(themeColors.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = null,
                    tint = themeColors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = tr("سجل حجوزاتي", "My Bookings"),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = themeColors.textPrimary
                )
                Text(
                    text = tr("الإجمالي: $totalCount حجز  •  الحالية: $activeCount", "Total: $totalCount bookings  •  Active: $activeCount"),
                    fontSize = 11.sp,
                    color = themeColors.textSecondary
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box {
                OutlinedButton(
                    onClick = { showExportMenu = true },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = themeColors.accent),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("bookings_export_btn")
                ) {
                    Icon(Icons.Default.Share, contentDescription = tr("تصدير التقرير", "Export report"), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(tr("تصدير", "Export"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                DropdownMenu(
                    expanded = showExportMenu,
                    onDismissRequest = { showExportMenu = false },
                    containerColor = themeColors.surface
                ) {
                    DropdownMenuItem(
                        text = { Text(tr("📄 تصدير مستند PDF", "📄 Export PDF"), color = themeColors.textPrimary) },
                        onClick = {
                            showExportMenu = false
                            val result = com.example.utils.BookingExportHelper.exportBookingsToPdf(context, filteredBookings)
                            result.onSuccess { file ->
                                com.example.utils.BookingExportHelper.shareExportedFile(context, file, trText("تقرير PDF للحجوزات", "Bookings PDF Report", isEn))
                                Toast.makeText(context, trText("تم تجهيز تقرير PDF بنجاح", "PDF report ready", isEn), Toast.LENGTH_SHORT).show()
                            }.onFailure {
                                Toast.makeText(context, trText("فشل تصدير PDF", "PDF export failed", isEn), Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("📊 تصدير ملف Excel (XLS)", "📊 Export Excel (XLS)"), color = themeColors.textPrimary) },
                        onClick = {
                            showExportMenu = false
                            val result = com.example.utils.BookingExportHelper.exportBookingsToExcel(context, filteredBookings)
                            result.onSuccess { file ->
                                com.example.utils.BookingExportHelper.shareExportedFile(context, file, trText("تقرير Excel للحجوزات", "Bookings Excel Report", isEn))
                                Toast.makeText(context, trText("تم تجهيز ملف Excel بنجاح", "Excel file ready", isEn), Toast.LENGTH_SHORT).show()
                            }.onFailure {
                                Toast.makeText(context, trText("فشل تصدير Excel", "Excel export failed", isEn), Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(tr("📝 تصدير ملف CSV", "📝 Export CSV"), color = themeColors.textPrimary) },
                        onClick = {
                            showExportMenu = false
                            val result = com.example.utils.BookingExportHelper.exportBookingsToCsv(context, filteredBookings)
                            result.onSuccess { file ->
                                com.example.utils.BookingExportHelper.shareExportedFile(context, file, trText("تقرير CSV للحجوزات", "Bookings CSV Report", isEn))
                                Toast.makeText(context, trText("تم تجهيز ملف CSV بنجاح", "CSV file ready", isEn), Toast.LENGTH_SHORT).show()
                            }.onFailure {
                                Toast.makeText(context, trText("فشل تصدير CSV", "CSV export failed", isEn), Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }

            Button(
                onClick = onCreateNewBookingClick,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = themeColors.accent,
                    contentColor = onAccentColor
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .testTag("bookings_new_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(tr("حجز جديد", "New Booking"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun BookingFilterTabs(
    selectedTabFilter: String,
    totalCount: Int,
    activeCount: Int,
    completedCount: Int,
    cancelledCount: Int,
    themeColors: VisualThemePalette,
    onSelectTab: (String) -> Unit
) {
    val selectedTabIndex = when (selectedTabFilter) {
        "ACTIVE" -> 1
        "COMPLETED" -> 2
        "CANCELLED" -> 3
        else -> 0
    }
    ScrollableTabRow(
        selectedTabIndex = selectedTabIndex,
        containerColor = themeColors.surface,
        contentColor = themeColors.accent,
        edgePadding = 12.dp,
        indicator = { tabPositions ->
            if (selectedTabIndex < tabPositions.size) {
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                    height = 3.dp,
                    color = themeColors.accent
                )
            }
        },
        divider = {
            HorizontalDivider(color = themeColors.border, thickness = 1.dp)
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .testTag("bookings_filter_tabs")
    ) {
        Tab(
            selected = selectedTabFilter == "ALL",
            onClick = { onSelectTab("ALL") },
            selectedContentColor = themeColors.accent,
            unselectedContentColor = themeColors.textSecondary,
            text = { Text(tr("الكل ($totalCount)", "All ($totalCount)"), fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        )
        Tab(
            selected = selectedTabFilter == "ACTIVE",
            onClick = { onSelectTab("ACTIVE") },
            selectedContentColor = themeColors.accent,
            unselectedContentColor = themeColors.textSecondary,
            text = { Text(tr("الحالية ($activeCount)", "Active ($activeCount)"), fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        )
        Tab(
            selected = selectedTabFilter == "COMPLETED",
            onClick = { onSelectTab("COMPLETED") },
            selectedContentColor = themeColors.accent,
            unselectedContentColor = themeColors.textSecondary,
            text = { Text(tr("المكتملة ($completedCount)", "Completed ($completedCount)"), fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        )
        Tab(
            selected = selectedTabFilter == "CANCELLED",
            onClick = { onSelectTab("CANCELLED") },
            selectedContentColor = themeColors.accent,
            unselectedContentColor = themeColors.textSecondary,
            text = { Text(tr("الملغاة ($cancelledCount)", "Cancelled ($cancelledCount)"), fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        )
    }
}

@Composable
internal fun BookingEmptyState(
    searchQuery: String,
    themeColors: VisualThemePalette,
    onAccentColor: Color,
    onCreateNewBookingClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(themeColors.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = null,
                    tint = themeColors.accent,
                    modifier = Modifier.size(44.dp)
                )
            }
            Text(
                text = if (searchQuery.isNotBlank()) tr("لا توجد نتائج مطابقة لبحثك", "No matching results") else tr("لا توجد حجوزات مسجلة في هذا التبويب", "No bookings in this tab"),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = themeColors.textPrimary
            )
            Text(
                text = tr("يمكنك حجز موعد جديد مع الفنيين والمحلات والمراكز بسهولة", "Easily book appointments with technicians, stores, and centers"),
                fontSize = 12.sp,
                color = themeColors.textSecondary
            )
            Button(
                onClick = onCreateNewBookingClick,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = themeColors.accent,
                    contentColor = onAccentColor
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("empty_create_booking_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(tr("إنشاء طلب حجز جديد", "Create New Booking"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
internal fun BookingDeleteConfirmDialog(
    booking: BookingEntity,
    context: Context,
    isEn: Boolean,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit,
    onConfirmDelete: (BookingEntity) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = themeColors.surface,
        title = {
            Text(
                tr("تأكيد حذف الحجز النهائي", "Confirm Permanent Deletion"),
                fontWeight = FontWeight.Bold,
                color = themeColors.textPrimary
            )
        },
        text = {
            Text(
                tr("هل أنت متأكد من رغبتك في حذف الحجز رقم (${booking.bookingCode}) بشكل نهائي؟", "Are you sure you want to permanently delete booking (${booking.bookingCode})?"),
                color = themeColors.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmDelete(booking)
                    Toast.makeText(context, trText("تم حذف الحجز بنجاح", "Booking deleted", isEn), Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFEF4444),
                    contentColor = Color.White
                )
            ) {
                Text(tr("حذف نهائي", "Delete"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = themeColors.textSecondary)
            ) {
                Text(tr("إلغاء", "Cancel"))
            }
        }
    )
}
