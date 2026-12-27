package com.example.utils

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.AppDatabase
import com.example.data.local.toEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.Locale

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
                        .filter { it.status.uppercase(Locale.ROOT) in activeStatuses }

                    bookings.forEach { booking ->
                        try {
                            BookingReminderService.scheduleBookingReminders(appContext, booking)
                        } catch (e: Exception) {
                            SafeLog.warnHandled("BookingBootReceiver", e)
                        }
                    }
                    SafeLog.debug("BookingBootReceiver", "Rescheduled ${bookings.size} active booking reminders after $action")
                }
            } catch (e: Exception) {
                SafeLog.warnHandled("BookingBootReceiver", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
