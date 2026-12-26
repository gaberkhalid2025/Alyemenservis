package com.example

import android.app.Application
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.launch
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@HiltAndroidApp
class MyApplication : Application(), ImageLoaderFactory {

    private val applicationScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
    )

    override fun newImageLoader(): ImageLoader {
        val okHttpClient = OkHttpClient.Builder()
            .dns(com.example.utils.ResilientImageDns)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        return ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }

    companion object {
        @Volatile
        var instance: MyApplication? = null
            private set
        @Volatile
        private var firebaseAnalytics: FirebaseAnalytics? = null
        @Volatile
        private var isCrashlyticsReady = false
        @Volatile
        internal var isAppCheckInstalled = false

        @JvmStatic
        fun logFirebaseEvent(name: String, params: Bundle) {
            try {
                firebaseAnalytics?.logEvent(name, params)
            } catch (e: Exception) {
                Log.w("MyApplication", "logFirebaseEvent warning: ${e.message}")
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        try {
            com.example.utils.CrashReporter.install(this)
        } catch (t: Throwable) {
            com.example.utils.SafeLog.warnHandled("MyApplication", t)
        }

        // ===================== الخطوة 1: تهيئة Firebase بأمان =====================
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
            com.example.utils.SafeLog.debug("MyApplication", "✅ Firebase initialized successfully")

            // H4: تهيئة App Check داخل Application قبل أي وصول إلى Firestore أو WorkManager أو FCM
            try {
                val appCheck = com.google.firebase.appcheck.FirebaseAppCheck.getInstance()
                val factory = if (BuildConfig.DEBUG) {
                    runCatching {
                        val cls = Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory")
                        cls.getMethod("getInstance").invoke(null) as com.google.firebase.appcheck.AppCheckProviderFactory
                    }.getOrNull()
                } else {
                    com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory.getInstance()
                }
                if (factory != null) {
                    appCheck.installAppCheckProviderFactory(factory)
                    isAppCheckInstalled = true
                    com.example.utils.SafeLog.debug("MyApplication", "✅ Firebase App Check installed in Application")
                }
            } catch (acEx: Throwable) {
                Log.w("MyApplication", "⚠️ App Check init warning: ${acEx.message}")
            }

            // القراءة العامة متاحة عبر قواعد الأمان، وتسجيل الدخول يتم عبر الحسابات الموثقة فقط (بدون جلسات مجهولة)
            try {
                val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
                val existingUser = auth.currentUser
                if (existingUser != null) {
                    if (existingUser.isAnonymous) {
                        auth.signOut()
                        com.example.utils.SafeLog.debug("MyApplication", "Cleared legacy anonymous session")
                    } else {
                        com.example.utils.SafeLog.debug("MyApplication", "✅ Authenticated session active")
                    }
                }
            } catch (authEx: Throwable) {
                Log.w("MyApplication", "⚠️ Auth session check skipped: ${authEx.message}")
            }
        } catch (e: Throwable) {
            Log.e("MyApplication", "❌ Firebase initialization failed: ${e.message}", e)
        }

        // ===================== تهيئة Firestore الموحدة =====================
        try {
            val firestore = FirebaseFirestore.getInstance()
            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder()
                        .setSizeBytes(40 * 1024 * 1024L) // Spark-friendly 40MB cache limit
                        .build()
                )
                .build()
            firestore.firestoreSettings = settings
            com.example.utils.SafeLog.debug("MyApplication", "✅ FirebaseFirestore settings initialized successfully")
        } catch (e: Throwable) {
            // تجاهل بأمان — قد تكون إعدادات Firestore مهيأة مسبقاً
            try {
                Log.w("MyApplication", "⚠️ Firestore settings already initialized: ${e.message}")
            } catch (logErr: Throwable) {
                com.example.utils.SafeLog.warnHandled("MyApplication", logErr)
            }
        }

        // ===================== تهيئة قاعدة البيانات المدمجة (Seed DB) بدون قراءة سحابية =====================
        try {
            com.example.data.sync.SeedDatabaseManager.seedIfEmptyAsync(this)
        } catch (e: Throwable) {
            Log.w("MyApplication", "⚠️ SeedDatabaseManager init skipped: ${e.message}")
        }
        try {
            applicationScope.launch {
                try {
                    com.example.data.repositories.CatalogRepository.getInstance(this@MyApplication).seedAllFromAssetsIfEmpty()
                } catch (e: Throwable) {
                    Log.w("MyApplication", "⚠️ CatalogRepository seed skipped: ${e.message}")
                }
            }
        } catch (e: Throwable) {
            Log.w("MyApplication", "⚠️ CatalogRepository seed launch skipped: ${e.message}")
        }

        // ===================== الخطوة 2: تهيئة Analytics بأمان =====================
        try {
            firebaseAnalytics = FirebaseAnalytics.getInstance(this)
            com.example.utils.SafeLog.debug("MyApplication", "✅ FirebaseAnalytics initialized successfully")
        } catch (e: Throwable) {
            Log.e("MyApplication", "❌ FirebaseAnalytics initialization failed: ${e.message}", e)
        }

        // ===================== الخطوة 3: تهيئة Crashlytics بأمان (مع تأخير) =====================
        initializeCrashlyticsSafely()

        // ===================== الخطوة 4: تهيئة قنوات الإشعارات الموحدة =====================
        try {
            com.example.utils.NotificationChannels.createAll(this)
            com.example.utils.SafeLog.debug("MyApplication", "✅ Unified notification channels created successfully")
        } catch (e: Throwable) {
            Log.e("MyApplication", "❌ Failed to create notification channels: ${e.message}")
        }

        try {
            com.example.utils.NotificationHelper.createNotificationChannels(this)
            com.example.utils.SafeLog.debug("MyApplication", "✅ Admin notification channels created successfully")
        } catch (e: Throwable) {
            Log.e("MyApplication", "❌ Failed to create admin notification channels: ${e.message}")
        }

        try {
            com.example.utils.ChatNotificationHelper.createNotificationChannels(this)
            com.example.utils.SafeLog.debug("MyApplication", "✅ Chat notification channels created successfully")
        } catch (e: Throwable) {
            Log.e("MyApplication", "❌ Failed to create chat notification channels: ${e.message}")
        }

        // ===================== الخطوة 5: جدولة المزامنة الدورية في الخلفية =====================
        try {
            com.example.sync.PeriodicSyncScheduler(this).schedulePeriodicSync()
            com.example.utils.SafeLog.debug("MyApplication", "✅ Background periodic sync scheduled successfully")
        } catch (e: Throwable) {
            Log.e("MyApplication", "❌ Failed to schedule periodic sync: ${e.message}")
        }

        // ===================== الخطوة 6: جدولة معالجة طابور الأوفلاين بالخلفية =====================
        applicationScope.launch {
            try {
                val qManager = dagger.hilt.android.EntryPointAccessors.fromApplication(
                    this@MyApplication,
                    com.example.utils.QueueWorkerEntryPoint::class.java
                ).offlineQueueManager()
                if (qManager.getQueueSize() > 0) {
                    val hasSos = qManager.getPendingRequests().any { it.type == "SOS" }
                    qManager.scheduleSyncWhenOnline(hasSos)
                }
            } catch (e: Throwable) {
                Log.e("MyApplication", "❌ Failed to schedule offline queue sync: ${e.message}")
            }
        }
    }

    /**
     * تهيئة Crashlytics بأمان مع:
     * 1. تأخير 3 ثوانٍ لضمان اكتمال تهيئة Firebase
     * 2. try-catch شامل لمنع إغلاق التطبيق
     * 3. حفظ حالة التهيئة لمنع المحاولات المتكررة الفاشلة
     */
    private fun initializeCrashlyticsSafely() {
        if (isCrashlyticsReady) {
            com.example.utils.SafeLog.debug("MyApplication", "✅ Crashlytics already initialized")
            return
        }

        try {
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    val crashlytics = FirebaseCrashlytics.getInstance()
                    // 🚨 M-10: التحقق من موافقة المستخدم الإحصائية والتشخيصية للامتثال لسياسات الخصوصية
                    val prefs = getSharedPreferences("yemen_service_prefs", android.content.Context.MODE_PRIVATE)
                    val isConsentGranted = prefs.getBoolean("user_diagnostics_consent", false)
                    crashlytics.setCrashlyticsCollectionEnabled(isConsentGranted)
                    try {
                        firebaseAnalytics?.setAnalyticsCollectionEnabled(isConsentGranted)
                    } catch (t: Throwable) {
                        com.example.utils.SafeLog.warnHandled("MyApplication", t)
                    }
                    isCrashlyticsReady = true
                    com.example.utils.SafeLog.debug("MyApplication", "✅ Firebase Crashlytics initialized successfully (Consent=$isConsentGranted)")

                    try {
                        crashlytics.log("Crashlytics initialized successfully")
                    } catch (t: Throwable) {
                        com.example.utils.SafeLog.warnHandled("MyApplication", t)
                    }
                } catch (e: Throwable) {
                    Log.e("MyApplication", "❌ Firebase Crashlytics initialization failed: ${e.message}")
                    tryAlternativeCrashlyticsInit()
                }
            }, 3000)
        } catch (e: Throwable) {
            Log.e("MyApplication", "❌ Failed to schedule Crashlytics init: ${e.message}")
        }
    }

    /**
     * محاولة بديلة لتهيئة Crashlytics (كحل أخير)
     */
    private fun tryAlternativeCrashlyticsInit() {
        try {
            val crashlytics = FirebaseCrashlytics.getInstance()
            val prefs = getSharedPreferences("yemen_service_prefs", android.content.Context.MODE_PRIVATE)
            val isConsentGranted = prefs.getBoolean("user_diagnostics_consent", false)
            crashlytics.setCrashlyticsCollectionEnabled(isConsentGranted)
            try {
                firebaseAnalytics?.setAnalyticsCollectionEnabled(isConsentGranted)
            } catch (t: Throwable) {
                com.example.utils.SafeLog.warnHandled("MyApplication", t)
            }
            isCrashlyticsReady = true
            com.example.utils.SafeLog.debug("MyApplication", "✅ Firebase Crashlytics initialized (alternative method, Consent=$isConsentGranted)")
        } catch (e: Throwable) {
            Log.e("MyApplication", "❌ Firebase Crashlytics alternative initialization failed: ${e.message}")
            // التطبيق يستمر في العمل بدون Crashlytics
        }
    }

    /**
     * دالة آمنة لتسجيل الاستثناءات في Crashlytics
     */
    fun recordExceptionSafely(throwable: Throwable) {
        try {
            val prefs = getSharedPreferences("yemen_service_prefs", android.content.Context.MODE_PRIVATE)
            if (!prefs.getBoolean("user_diagnostics_consent", false)) return
            FirebaseCrashlytics.getInstance().recordException(throwable)
            isCrashlyticsReady = true
        } catch (e: Throwable) {
            Log.e("MyApplication", "Crashlytics not ready: ${throwable.message}")
        }
    }
}
