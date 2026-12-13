package com.example.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * ✨ م2: موحد لتنسيق التواريخ (thread-safe ومتوافق مع API 24+)
 * يعتمد على ThreadLocal<SimpleDateFormat> بدون أي اعتماد على java.time
 */
object DateFormatter {

    private val LOCALE_AR = Locale.forLanguageTag("ar-YE")
    private val UTC_TZ: TimeZone = TimeZone.getTimeZone("UTC")

    private val threadLocalFormatters = object : ThreadLocal<MutableMap<String, SimpleDateFormat>>() {
        override fun initialValue(): MutableMap<String, SimpleDateFormat> = HashMap()
    }

    private fun getFormatter(
        pattern: String,
        locale: Locale = LOCALE_AR,
        utc: Boolean = false
    ): SimpleDateFormat {
        val tz = if (utc) UTC_TZ else TimeZone.getDefault()
        val cacheKey = "$pattern|${locale.toLanguageTag()}|${tz.id}"
        val map = threadLocalFormatters.get() ?: HashMap<String, SimpleDateFormat>().also {
            threadLocalFormatters.set(it)
        }
        return map.getOrPut(cacheKey) {
            SimpleDateFormat(pattern, locale).apply {
                timeZone = tz
                isLenient = false
            }
        }
    }

    // ============ دوال التنسيق ============

    /** 2026/01/15 - 03:30 م */
    fun formatDisplay(timestamp: Long): String =
        getFormatter("yyyy/MM/dd - hh:mm a", LOCALE_AR).format(Date(timestamp))

    /** 2026/01/15 */
    fun formatShort(timestamp: Long): String =
        getFormatter("yyyy/MM/dd", LOCALE_AR).format(Date(timestamp))

    /** 2026/01/15 */
    fun formatDate(timestamp: Long): String = formatShort(timestamp)

    /** 2026-01-15 */
    fun formatDateDash(timestamp: Long): String =
        getFormatter("yyyy-MM-dd", LOCALE_AR).format(Date(timestamp))

    /** 03:30 م */
    fun formatTime(timestamp: Long): String =
        getFormatter("hh:mm a", LOCALE_AR).format(Date(timestamp))

    /** 15:30 (24-hour) */
    fun formatTime24(timestamp: Long): String =
        getFormatter("HH:mm", LOCALE_AR).format(Date(timestamp))

    /** 2026-01-15 15:30:45 */
    fun formatDateTime(timestamp: Long): String =
        getFormatter("yyyy-MM-dd HH:mm:ss", LOCALE_AR).format(Date(timestamp))

    /** 2026-01-15T15:30:45 */
    fun formatIso(timestamp: Long): String =
        getFormatter("yyyy-MM-dd'T'HH:mm:ss", LOCALE_AR).format(Date(timestamp))

    /** الأربعاء، 15 يناير 2026 - 03:30 م */
    fun formatFull(timestamp: Long): String =
        getFormatter("EEEE، d MMMM yyyy - hh:mm a", LOCALE_AR).format(Date(timestamp))

    /** 2026-01-15 (ASCII Locale.US) */
    fun formatDateDashUs(timestamp: Long): String =
        getFormatter("yyyy-MM-dd", Locale.US).format(Date(timestamp))

    /** 20260115 (ASCII Locale.US for prefs/counters) */
    fun formatDateKeyUs(timestamp: Long): String =
        getFormatter("yyyyMMdd", Locale.US).format(Date(timestamp))

    /** 2026-01-15T15:30:45Z (UTC ISO-8601) */
    fun formatIsoUtc(timestamp: Long): String =
        getFormatter("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US, utc = true).format(Date(timestamp))

    /** تنسيق مخصص */
    fun formatCustom(timestamp: Long, pattern: String): String {
        return try {
            getFormatter(pattern, LOCALE_AR).format(Date(timestamp))
        } catch (e: Exception) {
            ""
        }
    }

    /** تحليل تاريخ مخصص آمن */
    fun parseCustom(text: String, pattern: String): Long? {
        return try {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return null
            getFormatter(pattern, Locale.US).parse(trimmed)?.time
        } catch (e: Exception) {
            null
        }
    }
}
