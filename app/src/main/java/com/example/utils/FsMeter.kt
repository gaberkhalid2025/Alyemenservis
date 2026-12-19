package com.example.utils

import com.example.BuildConfig
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * 📊 FsMeter
 * Lightweight Firestore read counter for monitoring Spark free-tier consumption per screen/tag.
 * Active in debug builds (or when explicitly enabled in unit tests).
 */
object FsMeter {
    private val counts = ConcurrentHashMap<String, AtomicInteger>()

    @Volatile
    var forceEnabledForTest: Boolean = false

    private fun isActive(): Boolean = BuildConfig.DEBUG || forceEnabledForTest

    fun add(tag: String, readCount: Int) {
        if (!isActive() || readCount <= 0) return
        val key = tag.trim().ifBlank { "unknown" }
        counts.computeIfAbsent(key) { AtomicInteger(0) }.addAndGet(readCount)
    }

    fun snapshot(): Map<String, Int> {
        return counts.mapValues { it.value.get() }
    }

    fun totalReads(): Int = counts.values.sumOf { it.get() }

    fun reset() {
        counts.clear()
    }
}
