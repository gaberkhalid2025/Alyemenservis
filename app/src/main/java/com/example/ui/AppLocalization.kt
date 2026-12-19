package com.example.ui

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.example.utils.*
import com.example.ui.*

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppStrings(
    // Top & Bottom Navigation
    val home: String = "الرئيسية",
    val maps: String = "الخرائط",
    val join: String = "الانضمام",
    val alerts: String = "الإشعارات",
    val chats: String = "المحادثات",
    val aboutApp: String = "عن التطبيق",
    val bookings: String = "الحجوزات",
    val adminPanel: String = "الإدارة",
    val languageName: String = "العربية",
    val settings: String = "الإعدادات",

    // Admin Portal
    val adminTitle: String = "بوابة مسؤولي المنصة الموثقة",
    val adminSubtitle: String = "الرجاء إدخال اسم المستخدم وكلمة المرور للدخول لوحة الإشراف والتحكم",
    val username: String = "اسم المستخدم",
    val password: String = "كلمة المرور",
    val rememberMe: String = "تذكرني وحفظ تسجيل الدخول",
    val adminLoginBtn: String = "تسجيل دخول المشرف",
    val loginSuccess: String = "تم تسجيل الدخول بنجاح",
    val invalidCredentials: String = "اسم المستخدم أو كلمة المرور غير صحيحة",

    // Common Buttons & Labels
    val searchPlaceholder: String = "بحث عن خدمة، مركز تجاري، أو عقار...",
    val categories: String = "الأقسام الرئيسية",
    val providers: String = "مقدمو الخدمات",
    val stores: String = "المراكز التجارية",
    val realEstate: String = "العقارات",
    val restaurants: String = "المطاعم",
    val medical: String = "المراكز الطبية",
    val jobs: String = "الوظائف",
    val city: String = "المدينة",
    val filter: String = "تصفية",
    val all: String = "الكل",
    val available: String = "متاح 🟢",
    val busy: String = "مشغول 🟡",
    val distance: String = "المسافة",
    val km: String = "كم",
    val send: String = "إرسال",
    val cancel: String = "إلغاء",
    val save: String = "حفظ",
    val delete: String = "حذف",
    val edit: String = "تعديل",
    val add: String = "إضافة",
    val refresh: String = "تحديث",
    val confirm: String = "تأكيد",
    val back: String = "رجوع",
    val retry: String = "إعادة المحاولة",
    val statusSent: String = "تم الإرسال ✓",
    val statusDelivered: String = "تم الوصول ✓✓",
    val statusRead: String = "تمت القراءة ✓✓",
    val typeMessage: String = "اكتب رسالتك هنا...",
    val selectCity: String = "اختر المحافظة / المدينة",
    val noData: String = "لا توجد بيانات حالياً",
    val loading: String = "جاري التحميل...",
    val errorOccurred: String = "حدث خطأ ما، يرجى المحاولة لاحقاً",
    val changeLanguage: String = "تغيير اللغة",
    val arabic: String = "العربية",
    val english: String = "English"
)

val ArStrings = AppStrings(
    home = "الرئيسية",
    maps = "الخرائط",
    join = "الانضمام",
    alerts = "الإشعارات",
    chats = "المحادثات",
    aboutApp = "عن التطبيق",
    bookings = "الحجوزات",
    adminPanel = "الإدارة",
    languageName = "العربية",
    settings = "الإعدادات",

    adminTitle = "بوابة مسؤولي المنصة الموثقة",
    adminSubtitle = "الرجاء إدخال اسم المستخدم وكلمة المرور للدخول لوحة الإشراف والتحكم",
    username = "اسم المستخدم",
    password = "كلمة المرور",
    rememberMe = "تذكرني وحفظ تسجيل الدخول",
    adminLoginBtn = "تسجيل دخول المشرف",
    loginSuccess = "تم تسجيل الدخول بنجاح",
    invalidCredentials = "اسم المستخدم أو كلمة المرور غير صحيحة",

    searchPlaceholder = "بحث عن خدمة، مركز تجاري، أو عقار...",
    categories = "الأقسام الرئيسية",
    providers = "مقدمو الخدمات",
    stores = "المراكز التجارية",
    realEstate = "العقارات",
    restaurants = "المطاعم",
    medical = "المراكز الطبية",
    jobs = "الوظائف",
    city = "المدينة",
    filter = "تصفية",
    all = "الكل",
    available = "متاح 🟢",
    busy = "مشغول 🟡",
    distance = "المسافة",
    km = "كم",
    send = "إرسال",
    cancel = "إلغاء",
    save = "حفظ",
    delete = "حذف",
    edit = "تعديل",
    add = "إضافة",
    refresh = "تحديث",
    confirm = "تأكيد",
    back = "رجوع",
    retry = "إعادة المحاولة",
    statusSent = "تم الإرسال ✓",
    statusDelivered = "تم الوصول ✓✓",
    statusRead = "تمت القراءة ✓✓",
    typeMessage = "اكتب رسالتك هنا...",
    selectCity = "اختر المحافظة / المدينة",
    noData = "لا توجد بيانات حالياً",
    loading = "جاري التحميل...",
    errorOccurred = "حدث خطأ ما، يرجى المحاولة لاحقاً",
    changeLanguage = "تغيير اللغة",
    arabic = "العربية",
    english = "English"
)

val EnStrings = AppStrings(
    home = "Home",
    maps = "Maps",
    join = "Join",
    alerts = "Alerts",
    chats = "Chats",
    aboutApp = "About",
    bookings = "Bookings",
    adminPanel = "Admin",
    languageName = "English",
    settings = "Settings",

    adminTitle = "Authenticated Admin Portal",
    adminSubtitle = "Please enter username and password to access dashboard controls",
    username = "Username",
    password = "Password",
    rememberMe = "Remember me & keep logged in",
    adminLoginBtn = "Admin Login",
    loginSuccess = "Logged in successfully",
    invalidCredentials = "Invalid username or password",

    searchPlaceholder = "Search for service, mall, or real estate...",
    categories = "Main Categories",
    providers = "Service Providers",
    stores = "Malls & Stores",
    realEstate = "Real Estate",
    restaurants = "Restaurants",
    medical = "Medical Centers",
    jobs = "Jobs",
    city = "City",
    filter = "Filter",
    all = "All",
    available = "Available 🟢",
    busy = "Busy 🟡",
    distance = "Distance",
    km = "km",
    send = "Send",
    cancel = "Cancel",
    save = "Save",
    delete = "Delete",
    edit = "Edit",
    add = "Add",
    refresh = "Refresh",
    confirm = "Confirm",
    back = "Back",
    retry = "Retry",
    statusSent = "Sent ✓",
    statusDelivered = "Delivered ✓✓",
    statusRead = "Read ✓✓",
    typeMessage = "Type a message...",
    selectCity = "Select City",
    noData = "No data available",
    loading = "Loading...",
    errorOccurred = "An error occurred, please try again later",
    changeLanguage = "Change Language",
    arabic = "Arabic",
    english = "English"
)

val LocalAppStrings = staticCompositionLocalOf { ArStrings }

val appStrings: AppStrings
    @Composable
    @ReadOnlyComposable
    get() = LocalAppStrings.current

@Composable
@ReadOnlyComposable
fun isEnglish(): Boolean =
    LocalAppStrings.current === EnStrings ||
        LocalAppStrings.current.languageName.equals("English", ignoreCase = true)

@Composable
@ReadOnlyComposable
fun tr(ar: String, en: String): String = if (isEnglish()) en else ar

fun trText(ar: String, en: String, isEn: Boolean): String = if (isEn) en else ar

fun localizeCityName(name: String, isEn: Boolean): String {
    if (!isEn) return name
    val trimmed = name.trim()
    return when (trimmed) {
        "", "الكل", "كل المدن" -> "All"
        "🇾🇪 كل المدن والمحافظات", "كل المدن والمحافظات" -> "🇾🇪 All Cities & Governorates"
        "صنعاء", "أمانة العاصمة" -> "Sana'a"
        "عدن" -> "Aden"
        "تعز" -> "Taiz"
        "الحديدة" -> "Al Hudaydah"
        "إب" -> "Ibb"
        "حضرموت" -> "Hadhramaut"
        "المكلا" -> "Al Mukalla"
        "سيئون" -> "Seiyun"
        "مأرب" -> "Marib"
        "ذمار" -> "Dhamar"
        "حجة" -> "Hajjah"
        "صعدة" -> "Saada"
        "أبين" -> "Abyan"
        "لحج" -> "Lahj"
        "شبوة" -> "Shabwah"
        "المهرة" -> "Al Mahrah"
        "عمران" -> "Amran"
        "البيضاء" -> "Al Bayda"
        "الضالع" -> "Al Dhale"
        "ريمة" -> "Raymah"
        "المحويت" -> "Al Mahwit"
        "سقطرى" -> "Socotra"
        "الجوف" -> "Al Jawf"
        else -> trimmed
    }
}

fun localizeBrowserTab(tab: String, isEn: Boolean): String {
    if (!isEn) return tab
    return when (tab.trim()) {
        "الرئيسية" -> "Home"
        "المحلات والمتاجر", "المحلات" -> "Stores & Shops"
        "المطاعم والكافيهات", "المطاعم" -> "Restaurants & Cafes"
        "المراكز الطبية", "المراكز" -> "Medical Centers"
        "العقارات" -> "Real Estate"
        "إعلانات الوظائف", "الوظائف" -> "Jobs"
        "المفضلة" -> "Favorites"
        "الفنيون والخدمات", "الفنيين" -> "Technicians"
        "التوصيل" -> "Delivery"
        "الخدمات المنزلية" -> "Home Services"
        else -> tab
    }
}

fun localizeServiceName(name: String, isEn: Boolean): String {
    if (!isEn) return name
    return when (name.trim()) {
        "التوصيل" -> "Delivery"
        "الخدمات المنزلية" -> "Home Services"
        "سباكة", "سباك" -> "Plumbing"
        "كهرباء", "كهربائي" -> "Electrical"
        "تكييف", "تكييف وتبريد" -> "AC & Cooling"
        "دهانات", "دهان" -> "Painting"
        "نجارة", "نجار" -> "Carpentry"
        "ألمنيوم", "حدادة" -> "Metalwork & Aluminum"
        "صيانة جوالات", "صيانة أجهزة" -> "Electronics Repair"
        "نظافة", "تنظيف" -> "Cleaning"
        else -> localizeBrowserTab(name, true)
    }
}

/**
 * LocaleManager: Centralized Localization System
 * Synchronizes selected language locally (SharedPreferences) and remotely (Firestore).
 * Uses cache-first + 24h TTL fetch for app_translations to minimize Firebase Spark free-tier reads.
 */
object LocaleManager {
    private const val PREFS_NAME = "yemen_service_prefs"
    private const val KEY_LANG = "app_language"
    private const val KEY_TRANS_SYNC_MS = "app_translations_last_sync_ms"
    private const val KEY_TRANS_CACHE_JSON = "app_translations_cache_json"
    private const val TRANS_TTL_MS = 24L * 60L * 60L * 1000L

    private val _currentLang = MutableStateFlow("ar")
    val currentLang: StateFlow<String> = _currentLang.asStateFlow()

    private val _dynamicTranslations = MutableStateFlow<Map<String, String>>(emptyMap())
    val dynamicTranslations: StateFlow<Map<String, String>> = _dynamicTranslations.asStateFlow()

    @Volatile
    private var translationsFetchedThisProcess = false

    fun init(context: Context) {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedLang = sp.getString(KEY_LANG, "ar") ?: "ar"
        _currentLang.value = if (savedLang == "en") "en" else "ar"

        // Hydrate cached dynamic translations immediately (0 Firestore reads)
        val cachedJson = sp.getString(KEY_TRANS_CACHE_JSON, null)
        if (!cachedJson.isNullOrBlank() && _dynamicTranslations.value.isEmpty()) {
            try {
                val obj = org.json.JSONObject(cachedJson)
                val map = mutableMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k, "")
                    if (v.isNotEmpty()) map[k] = v
                }
                if (map.isNotEmpty()) _dynamicTranslations.value = map
            } catch (_: Exception) {}
        }

        fetchFirestoreTranslationsWithTtl(context, sp)
    }

    fun setLanguage(context: Context, langCode: String) {
        val cleanCode = if (langCode == "en") "en" else "ar"
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevLang = sp.getString(KEY_LANG, "ar") ?: "ar"
        _currentLang.value = cleanCode
        sp.edit().putString(KEY_LANG, cleanCode).apply()

        try {
            val locale = java.util.Locale(cleanCode)
            java.util.Locale.setDefault(locale)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                val localeManager = context.getSystemService(android.app.LocaleManager::class.java)
                val currentTags = localeManager?.applicationLocales?.toLanguageTags().orEmpty()
                if (!currentTags.startsWith(cleanCode)) {
                    localeManager?.applicationLocales = android.os.LocaleList(locale)
                }
            }
            val res = context.resources
            val config = res.configuration
            config.setLocale(locale)
            @Suppress("DEPRECATION")
            res.updateConfiguration(config, res.displayMetrics)
        } catch (e: Throwable) {
            android.util.Log.e("AppLocalization", "Failed to apply system app locale: ${e.message}", e)
        }

        // Sync with Firestore only when changed by an authenticated non-guest user (Spark quota protection)
        if (cleanCode != prevLang) {
            try {
                val fbUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                val userId = sp.getString("user_id", "guest") ?: "guest"
                if (fbUser != null && !fbUser.isAnonymous && userId.isNotEmpty() && userId != "guest" && !userId.startsWith("USR_GUEST_")) {
                    val decId = try { com.example.utils.SecurityCryptoUtils.decrypt(userId) } catch (e: Exception) { userId }
                    if (decId.isNotBlank() && decId != "guest" && !decId.startsWith("USR_GUEST_")) {
                        FirebaseFirestore.getInstance()
                            .collection("registered_users").document(decId)
                            .update("preferredLanguage", cleanCode)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("AppLocalization", "Failed to sync language to Firestore: ${e.message}", e)
            }
        }
    }

    fun toggleLanguage(context: Context): String {
        val newLang = if (_currentLang.value == "ar") "en" else "ar"
        setLanguage(context, newLang)
        return newLang
    }

    fun getString(key: String, fallback: String): String {
        val customMap = _dynamicTranslations.value
        val lang = _currentLang.value
        val fullKey = "${lang}_$key"
        return customMap[fullKey] ?: customMap[key] ?: fallback
    }

    private fun fetchFirestoreTranslationsWithTtl(context: Context, sp: android.content.SharedPreferences, force: Boolean = false) {
        if (!force && translationsFetchedThisProcess) return
        val lastSyncMs = sp.getLong(KEY_TRANS_SYNC_MS, 0L)
        val nowMs = System.currentTimeMillis()
        if (!force && lastSyncMs > 0L && (nowMs - lastSyncMs) < TRANS_TTL_MS) {
            translationsFetchedThisProcess = true
            return
        }
        translationsFetchedThisProcess = true
        try {
            val docRef = FirebaseFirestore.getInstance().collection("settings").document("app_translations")
            // Cache-first read (0 network reads on Spark)
            docRef.get(com.google.firebase.firestore.Source.CACHE).addOnSuccessListener { snap ->
                applyTranslationsSnapshot(snap, sp, persistTimestamp = false)
            }
            // One-time server refresh max once per 24h instead of permanent live listener
            docRef.get(com.google.firebase.firestore.Source.SERVER).addOnSuccessListener { snap ->
                applyTranslationsSnapshot(snap, sp, persistTimestamp = true)
            }.addOnFailureListener { error ->
                android.util.Log.w("AppLocalization", "Translations TTL refresh skipped: ${error.message}")
            }
        } catch (e: Exception) {
            android.util.Log.e("AppLocalization", "Failed to fetch translations: ${e.message}", e)
        }
    }

    private fun applyTranslationsSnapshot(
        snapshot: com.google.firebase.firestore.DocumentSnapshot?,
        sp: android.content.SharedPreferences,
        persistTimestamp: Boolean
    ) {
        if (persistTimestamp) {
            sp.edit().putLong(KEY_TRANS_SYNC_MS, System.currentTimeMillis()).apply()
        }
        if (snapshot != null && snapshot.exists()) {
            val data = snapshot.data
            if (data != null) {
                val map = mutableMapOf<String, String>()
                val json = org.json.JSONObject()
                data.forEach { (k, v) ->
                    if (v is String) {
                        map[k] = v
                        json.put(k, v)
                    }
                }
                if (map.isNotEmpty()) {
                    _dynamicTranslations.value = map
                    sp.edit().putString(KEY_TRANS_CACHE_JSON, json.toString()).apply()
                }
            }
        }
    }

    fun updateFirestoreTranslations(translationsMap: Map<String, String>, onComplete: (Boolean) -> Unit) {
        try {
            val db = FirebaseFirestore.getInstance()
            db.collection("settings").document("app_translations")
                .set(translationsMap, com.google.firebase.firestore.SetOptions.merge())
                .addOnSuccessListener { onComplete(true) }
                .addOnFailureListener { onComplete(false) }
        } catch (e: Exception) {
            onComplete(false)
        }
    }

    fun close() {
        translationsFetchedThisProcess = false
    }

    fun stopListening() = close()
}

/**
 * LocalizationProvider composable wrapper ensuring:
 * 1. Correct LocalLayoutDirection (RTL for "ar", LTR for "en")
 * 2. Instant Recomposition across all screens on language change
 */
@Composable
fun LocalizationProvider(
    langCode: String,
    content: @Composable () -> Unit
) {
    val dynamicMap: Map<String, String> by LocaleManager.dynamicTranslations.collectAsStateWithLifecycle()
    val layoutDirection = if (langCode == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
    val baseStrings = if (langCode == "en") EnStrings else ArStrings

    val effectiveStrings = remember(baseStrings, dynamicMap, langCode) {
        if (dynamicMap.isEmpty()) {
            baseStrings
        } else {
            fun getDyn(key: String, fallback: String): String {
                return dynamicMap["${langCode}_$key"] ?: dynamicMap[key] ?: fallback
            }
            // NOTE: Manual mapping chosen over reflection for Compose performance.
            // Reflection in remember{} blocks causes unnecessary recompositions.
            // If adding new strings, add them to AppStrings + both ArStrings/EnStrings + this copy block.
            baseStrings.copy(
                home = getDyn("home", baseStrings.home),
                maps = getDyn("maps", baseStrings.maps),
                join = getDyn("join", baseStrings.join),
                alerts = getDyn("alerts", baseStrings.alerts),
                chats = getDyn("chats", baseStrings.chats),
                aboutApp = getDyn("aboutApp", baseStrings.aboutApp),
                bookings = getDyn("bookings", baseStrings.bookings),
                adminPanel = getDyn("adminPanel", baseStrings.adminPanel),
                languageName = getDyn("languageName", baseStrings.languageName),
                settings = getDyn("settings", baseStrings.settings),
                adminTitle = getDyn("adminTitle", baseStrings.adminTitle),
                adminSubtitle = getDyn("adminSubtitle", baseStrings.adminSubtitle),
                username = getDyn("username", baseStrings.username),
                password = getDyn("password", baseStrings.password),
                rememberMe = getDyn("rememberMe", baseStrings.rememberMe),
                adminLoginBtn = getDyn("adminLoginBtn", baseStrings.adminLoginBtn),
                loginSuccess = getDyn("loginSuccess", baseStrings.loginSuccess),
                invalidCredentials = getDyn("invalidCredentials", baseStrings.invalidCredentials),
                searchPlaceholder = getDyn("searchPlaceholder", baseStrings.searchPlaceholder),
                categories = getDyn("categories", baseStrings.categories),
                providers = getDyn("providers", baseStrings.providers),
                stores = getDyn("stores", baseStrings.stores),
                realEstate = getDyn("realEstate", baseStrings.realEstate),
                restaurants = getDyn("restaurants", baseStrings.restaurants),
                medical = getDyn("medical", baseStrings.medical),
                jobs = getDyn("jobs", baseStrings.jobs),
                city = getDyn("city", baseStrings.city),
                filter = getDyn("filter", baseStrings.filter),
                all = getDyn("all", baseStrings.all),
                available = getDyn("available", baseStrings.available),
                busy = getDyn("busy", baseStrings.busy),
                distance = getDyn("distance", baseStrings.distance),
                km = getDyn("km", baseStrings.km),
                send = getDyn("send", baseStrings.send),
                cancel = getDyn("cancel", baseStrings.cancel),
                save = getDyn("save", baseStrings.save),
                delete = getDyn("delete", baseStrings.delete),
                edit = getDyn("edit", baseStrings.edit),
                add = getDyn("add", baseStrings.add),
                refresh = getDyn("refresh", baseStrings.refresh),
                confirm = getDyn("confirm", baseStrings.confirm),
                back = getDyn("back", baseStrings.back),
                retry = getDyn("retry", baseStrings.retry),
                statusSent = getDyn("statusSent", baseStrings.statusSent),
                statusDelivered = getDyn("statusDelivered", baseStrings.statusDelivered),
                statusRead = getDyn("statusRead", baseStrings.statusRead),
                typeMessage = getDyn("typeMessage", baseStrings.typeMessage),
                selectCity = getDyn("selectCity", baseStrings.selectCity),
                noData = getDyn("noData", baseStrings.noData),
                loading = getDyn("loading", baseStrings.loading),
                errorOccurred = getDyn("errorOccurred", baseStrings.errorOccurred),
                changeLanguage = getDyn("changeLanguage", baseStrings.changeLanguage),
                arabic = getDyn("arabic", baseStrings.arabic),
                english = getDyn("english", baseStrings.english)
            )
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalAppStrings provides effectiveStrings
    ) {
        content()
    }
}

