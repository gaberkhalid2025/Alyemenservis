package com.example.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.toEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * 🔄 BookingBootReceiver
 * يعيد جدولة تذكيرات الحجوزات القادمة (24 ساعة / 1 ساعة) تلقائياً بعد إعادة تشغيل الجهاز أو تحديث التطبيق.
 */
class BookingBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeout(8_500L) {
                    val activeStatuses = setOf("PENDING", "ACCEPTED", "APPROVED", "CONFIRMED")
                    val bookings = AppDatabase.getInstance(appContext)
                        .bookingDao()
                        .getAllBookingsList()
                        .map { it.toEntity() }
                        .filter { it.status.uppercase() in activeStatuses }

                    bookings.forEach { booking ->
                        try {
                            BookingReminderService.scheduleBookingReminders(appContext, booking)
                        } catch (e: Exception) {
                            Log.w("BookingBootReceiver", "Failed rescheduling booking ${booking.id}: ${e.message}")
                        }
                    }
                    com.example.utils.SafeLog.debug("BookingBootReceiver", "Rescheduled ${bookings.size} active booking reminders after $action")
                }
            } catch (e: Exception) {
                Log.e("BookingBootReceiver", "Error restoring booking reminders", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
