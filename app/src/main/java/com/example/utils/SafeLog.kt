package com.example.utils

import android.util.Log
import com.example.BuildConfig

/**
 * Safe logging helper for production and JVM unit test environments.
 * - Never leaks raw exception messages from caught fallback blocks.
 * - Suppresses debug logs outside debug builds.
 * - Guards against unmocked android.util.Log calls in plain JVM unit tests.
 */
object SafeLog {
    fun warnHandled(tag: String, err: Throwable) {
        if (err.javaClass.simpleName == "CancellationException") return
        try {
            Log.w(tag, "Handled ${err.javaClass.simpleName}")
        } catch (_: Throwable) {
            // Ignored when android.util.Log is unavailable in plain JVM tests
        }
    }

    fun debug(tag: String, message: String) {
        if (!BuildConfig.DEBUG) return
        try {
            Log.d(tag, message)
        } catch (_: Throwable) {
            // Ignored when android.util.Log is unavailable in plain JVM tests
        }
    }

    fun warn(tag: String, message: String, err: Throwable? = null) {
        try {
            if (BuildConfig.DEBUG) {
                if (err != null) Log.w(tag, message, err) else Log.w(tag, message)
            } else if (err != null && err.javaClass.simpleName != "CancellationException") {
                Log.w(tag, "Handled ${err.javaClass.simpleName}")
            }
        } catch (_: Throwable) {
            // Ignored when android.util.Log is unavailable in plain JVM tests
        }
    }

    fun warn(tag: String, err: Throwable) = warnHandled(tag, err)

    fun error(tag: String, message: String, err: Throwable? = null) {
        try {
            if (BuildConfig.DEBUG) {
                if (err != null) Log.e(tag, message, err) else Log.e(tag, message)
            } else {
                Log.e(tag, "Handled ${err?.javaClass?.simpleName ?: "error"}")
            }
        } catch (_: Throwable) {
            // Ignored when android.util.Log is unavailable in plain JVM tests
        }
    }
}
