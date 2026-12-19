package com.example.utils

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 🛡️ QuotaGuard
 * Circuit breaker for Firebase Spark free-tier limits.
 * When Firestore returns RESOURCE_EXHAUSTED, non-critical cloud sync pauses cleanly
 * so the app keeps serving local Room/Seed/Map/Offline data without failing.
 */
object QuotaGuard {
    private const val DEFAULT_COOLDOWN_MS = 30 * 60 * 1000L // 30 minutes

    @Volatile
    private var exhaustedUntilMs: Long = 0L

    private val _isExhaustedFlow = MutableStateFlow(false)
    val isExhaustedFlow: StateFlow<Boolean> = _isExhaustedFlow.asStateFlow()

    fun isExhausted(nowMs: Long = System.currentTimeMillis()): Boolean {
        val active = nowMs < exhaustedUntilMs
        if (!active && _isExhaustedFlow.value) {
            _isExhaustedFlow.value = false
        }
        return active
    }

    fun markExhausted(cooldownMs: Long = DEFAULT_COOLDOWN_MS, nowMs: Long = System.currentTimeMillis()) {
        exhaustedUntilMs = nowMs + cooldownMs.coerceAtLeast(1_000L)
        _isExhaustedFlow.value = true
    }

    fun reset() {
        exhaustedUntilMs = 0L
        _isExhaustedFlow.value = false
    }

    fun remainingCooldownSeconds(nowMs: Long = System.currentTimeMillis()): Long {
        val diff = exhaustedUntilMs - nowMs
        return if (diff > 0L) (diff / 1000L) else 0L
    }
}
