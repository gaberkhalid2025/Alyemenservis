package com.example.ui.screens.bookings

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.data.BookingEntity
import com.example.data.ChatChannelEntity
import com.example.domain.isAdmin
import com.example.ui.*
import com.example.utils.VisualThemePalette

/**
 * 📅 BookingsScreenLayout
 * الشاشة الرئيسية لنظام الحجوزات، نظيفة ومنفصلة تماماً عن نظام الطلبات العاجلة.
 */
@Composable
fun BookingsScreenLayout(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = LocalContext.current

    val bookings by viewModel.bookings.collectAsStateWithLifecycle()
    val currentUserPhone by viewModel.currentUserPhone.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    val currentUserName by viewModel.currentUserName.collectAsStateWithLifecycle()
    val adminRole by viewModel.adminRole.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val joinRequestPhone by viewModel.joinRequestPhone.collectAsStateWithLifecycle()
    val paymentWallets by viewModel.paymentWallets.collectAsStateWithLifecycle()
    val settingsState by viewModel.settings.collectAsStateWithLifecycle()

    var isCreatingNewBooking by remember { mutableStateOf(false) }
    var selectedBookingForStatus by remember { mutableStateOf<BookingEntity?>(null) }
    var selectedBookingForPayment by remember { mutableStateOf<BookingEntity?>(null) }

    val isAdmin = adminRole.isAdmin()
    val isEn = isEnglish()

    // Filter relevant bookings for the user or admin
    val relevantBookings = remember(bookings, currentUserPhone, currentUserId, isAdmin, joinRequestPhone) {
        if (isAdmin) {
            bookings.sortedByDescending { it.createdAt }
        } else {
            val phoneClean = currentUserPhone.filter { it.isDigit() }.takeLast(9)
            val joinPhoneClean = joinRequestPhone.filter { it.isDigit() }.takeLast(9)
            val uid = currentUserId.trim()
            bookings.filter { bk ->
                val bClientP = bk.clientPhone.filter { it.isDigit() }.takeLast(9)
                val bCustP = bk.customerPhone.filter { it.isDigit() }.takeLast(9)
                val bProvP = bk.providerPhone.filter { it.isDigit() }.takeLast(9)

                (phoneClean.isNotEmpty() && (bClientP == phoneClean || bCustP == phoneClean || bProvP == phoneClean)) ||
                (joinPhoneClean.isNotEmpty() && (bClientP == joinPhoneClean || bCustP == joinPhoneClean || bProvP == joinPhoneClean)) ||
                (uid.isNotEmpty() && (bk.clientId.trim() == uid || bk.providerId.trim() == uid))
            }.sortedByDescending { it.createdAt }
        }
    }

    val activeStatusBooking = selectedBookingForStatus?.let { target ->
        relevantBookings.find { it.id == target.id } ?: target
    }

    if (activeStatusBooking != null) {
        BookingStatusScreen(
            booking = activeStatusBooking,
            themeColors = themeColors,
            onBack = { selectedBookingForStatus = null }
        )
        return
    }

    AnimatedContent(
        targetState = isCreatingNewBooking,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "BookingScreenAnimation"
    ) { creating ->
        if (creating) {
            BookingFormScreen(
                themeColors = themeColors,
                onBack = { isCreatingNewBooking = false },
                onBookingCreated = { newBooking ->
                    viewModel.createBooking(newBooking) { success ->
                        if (success) {
                            Toast.makeText(context, trText("تم حفظ الحجز وتأكيده بنجاح!", "Booking saved and confirmed!", isEn), Toast.LENGTH_SHORT).show()
                        }
                    }
                    isCreatingNewBooking = false
                }
            )
        } else {
            BookingListScreen(
                bookings = relevantBookings,
                themeColors = themeColors,
                currentUserId = currentUserId.ifBlank { currentUserPhone },
                isAdmin = isAdmin,
                isProvider = viewModel.isProviderUser,
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refreshData(showNotification = true) },
                isPaymentFeatureEnabled = com.example.BuildConfig.IS_PAYMENT_ENABLED && settingsState.isPaymentEnabled,
                onTrackStatusClick = { booking -> selectedBookingForStatus = booking },
                onSubmitPaymentClick = { booking -> selectedBookingForPayment = booking },
                onBackClick = { viewModel.navigateTo("USER_BROWSE") },
                onCreateNewBookingClick = { isCreatingNewBooking = true },
                onUpdateBooking = { updatedBooking ->
                    viewModel.updateBookingImpl(updatedBooking)
                },
                onStatusChange = { booking, newStatus ->
                    viewModel.updateBookingStatus(booking.id, newStatus)
                },
                onCancelBooking = { booking, reason, password ->
                    val cancelledByStr = if (isAdmin) "ADMIN" else if (viewModel.isProviderUser) "PROVIDER" else "USER"
                    viewModel.attemptCancelBookingImpl(
                        bookingId = booking.id,
                        input = password,
                        reason = reason,
                        cancelledByParam = cancelledByStr
                    ) { success, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                },
                onDeleteBooking = { booking ->
                    viewModel.deleteBookingImpl(booking.id)
                },
                onOpenChatClick = { booking ->
                    // توجيه المحادثة من بطاقة الحجز بشكل دقيق مع تمرير مرجع الحجز والأطراف الصحيحة
                    val cleanUserP = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(currentUserPhone)
                    val cleanBookingCustP = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(booking.effectiveCustomerPhone)
                    val isCurrentClient = (currentUserId.isNotBlank() && (booking.customerId == currentUserId || booking.clientId == currentUserId)) ||
                        (cleanUserP.isNotBlank() && cleanUserP == cleanBookingCustP)
                    val targetUserId = if (isCurrentClient) booking.providerId.ifBlank { booking.providerPhone } else booking.clientId.ifBlank { booking.customerId.ifBlank { booking.customerPhone } }
                    val targetUserName = if (isCurrentClient) booking.providerName.ifBlank { trText("مقدم الخدمة", "Service Provider", isEn) } else booking.customerName.ifBlank { booking.clientName.ifBlank { trText("العميل", "Customer", isEn) } }

                    viewModel.openDirectChat(
                        targetUserId = targetUserId.ifBlank { "support" },
                        targetUserName = targetUserName,
                        relatedEntityId = booking.id,
                        relatedEntityType = "BOOKING"
                    )
                }
            )
        }
    }

    val paymentBooking = selectedBookingForPayment
    if (paymentBooking != null) {
        com.example.ui.dialogs.UserSubmitPaymentProofDialog(
            booking = paymentBooking,
            viewModel = viewModel,
            paymentWallets = paymentWallets,
            settingsState = settingsState,
            themeColors = themeColors,
            onDismiss = { selectedBookingForPayment = null }
        )
    }
}
