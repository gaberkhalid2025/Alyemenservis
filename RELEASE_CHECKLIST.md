# 🚀 قائمة التحقق وضبط الجودة والإطلاق النهائي (Release Checklist)

تاريخ التحديث: **31 ديسمبر 2026**

## 1. ✅ الجاهزية البرمجية والأمان والتحقق المؤتمت (مكتملة)
- [x] محرك خرائط متوافق مع اليمن: **MapLibre GL** + مزودو خرائط متعددون (OSM / Esri / OpenFreeMap) + مسارات **Valhalla Offline** بدون الاعتماد على Leaflet، مع فرض `HTTPS` فقط لخوادم البلاطات المخصصة.
- [x] إصلاح الملاحة والاتجاهات: استبدال أيقونات الأسهم المتأثرة بـ RTL بمتجهات `maneuverVector` ثابتة، تحديث `BearingTracker` (`hasBearing`/`seed`)، إعادة تعيين محاور `CompassSensor` عبر `DisplayManager`، حساب `currentRouteBearing` في `NavigationScreen.kt`، ضبط `bearing: 0` في `map3d.html`، وعزل `#map { direction: ltr; }` في `nav3d.html` و`map.html`.
- [x] الثيم الافتراضي **الزيتوني الذهبي الفاخر (`OLIVE_GOLD_LUXURY`)** ضمن **29** ثيماً ديناميكياً مع إصلاح تباين `isBright` (`7.49:1` للنص فوق الذهبي)، وتحديث ألوان شاشة البداية والثيم الأساسي في `app/src/main/res/values/themes.xml` لتطابق الهوية الزيتونية الذهبية بدلاً من الألوان الزرقاء القديمة، وتحويل حوارات الأذونات (`MainActivity`) والمراجعات ولوحة المالك والتقييم والكتابة ومؤشر GNSS إلى `MaterialTheme.colorScheme` / `themeColors` مع أهداف لمس `48.dp`.
- [x] قواعد الأمان محدّثة وموسّعة (`firestore.rules` — **1463 سطر** و `storage.rules` — **354 سطر**).
- [x] معمارية مجانية بالكامل (**Firebase Spark Free** دون الحاجة للترقية إلى Blaze): خادم خلفي على **Appwrite Cloud Function** (`appwrite-function/src/main.js` — `alyemen-backend`، `node 22`) ورفع الوسائط عبر **ImageKit** + **Cloudflare Worker**.
- [x] تحصين بوابة الدفع والمكالمات الصوتية والأمان المحلي:
  - تعطيل الدفع افتراضياً على مستوى البناء (`IS_PAYMENT_ENABLED = false`) وفي نماذج الإعدادات والتشخيص، مع إبقاء التحكم والربط لاحقاً في لوحة الإدارة وإضافة تنبيه واضح في `AdminSectionPaymentsAndWallets` و`AdminPaymentPanel`.
  - إبقاء المكالمات الصوتية (Agora) متوقفة افتراضياً (`voiceCallsEnabled = false`، `disableVoiceCalls = true`، `showVoiceCallButton = false`) وجاهزة للتفعيل من الإدارة فور ربط الحزمة والمفتاح لاحقاً.
  - منع التشفير المزدوج لمفاتيح الدفع، واستخدام التشفير المرتبط بالجهاز داخل الخزنة المحلية.
  - التحقق من أمان روابط الدفع (`HTTPS` فقط وحظر العناوين الداخلية/المحلية)، وتقييد إرسال بيانات التاجر بمضيف الخادم المعتمد.
  - إزالة إنشاء حسابات تلقائياً من طرف العميل في `AdminSecurityManager` وتصفير مصفوفات مفاتيح PBKDF2 المؤقتة بعد الاشتقاق.
  - إخفاء تتبع الأخطاء الخام وزر النسخ في `CrashReportDialog` في نسخ الإصدار.
- [x] إصلاحات المراجعة الشاملة (10/10):
  - إزالة بصمات كلمات المرور الثابتة (`OWNER_PBKDF2_HASH` / `ADMIN_PBKDF2_HASH` / `DEFAULT_*_PBKDF2_HASH`) ومسار الدخول المحلي المسبق من `AdminSecurityManager` و`SecureAdminStorage`، وإلزام إغلاق أمني (`Fail-Closed`) ومنع تجاوز `Firebase Auth` لحسابي المالك والأدمن الأساسيين عبر تجزئة `Firestore`.
  - إضافة `ChatCryptoManager.clearSensitiveKeyCaches()` وتصفير ومسح مفاتيح التشفير المؤقتة من الذاكرة عند تسجيل الخروج وحذف الحساب وخروج الإدارة (`AuthViewModel` و`AdminAuthAndSystemDelegate`).
  - منع `ChatViewModel.openChannelById` من اختراع مشارك وهمي باستخدام `channelId` وإظهار خطأ واضح عند غياب الطرف الآخر.
  - تصحيح إيرادات `OwnerDashboardScreen` لتُحتسب فقط من الحالات المكتملة (`COMPLETED` / `PAID` / `CLOSED` / `DELIVERED`) بدلاً من `ACCEPTED` / `APPROVED` مع تحديث العنوان إلى «الإيرادات المكتملة».
  - استبدال `maxOf(uiState.stats.X, local)` في لوحات التحكم الست (`Technician`, `Store`, `Property`, `Medical`, `Mall`, `Restaurant`) باعتماد القائمة الحية فور تحميلها أو توفرها مع إضافة `uiState.isLoading` لمفاتيح `remember`.
  - توضيح نوع تشفير المحادثات بأمانة في `PRIVACY_POLICY.md` و`public/privacy-policy.html` و`PrivacyPolicyScreen.kt` (**AES-256-GCM** متماثل للقنوات والتخزين وليس **Asymmetric E2EE**).
- [x] تحسين الاستقرار وقواعد البيانات وتقليل حجم APK:
  - تفعيل تصدير مخطط Room (`exportSchema = true`) إلى `app/schemas/` مع التحقق من وجود الجدول قبل `PRAGMA table_info` وإبلاغ Crashlytics بأي فشل ترحيل وإعادة رميه عند تعديل الأعمدة.
  - تعطيل الاعتماد غير المستخدم `libs.logging.interceptor` في `app/build.gradle.kts`.
  - إضافة `dispose()`/`cancel()` مع `ownsScope` في `TypingPresenceController`.
  - إزالة `matchingPending!!` في `JoinStatusUseCase` واستبدال `AlertDialog.Builder` التقليدي بحوارات Material 3 Compose في `MainActivity`.
  - توحيد تنسيق الأرقام بـ `Locale.US`/`Locale.ROOT` (إصلاح `UrgentTimerComponent` و`AiAssistantEngine` و25 نداء `String.format` في 23 ملف `*TestRunner.kt`) وإزالة بقايا تعليقات `TODO` القديمة دون تعديل حقول النماذج.
  - توسيع `SafeLog` بدوال `warn`/`error` الآمنة وترحيل **272** نداء `Log.w/e` عبر **89** ملف Kotlin مع إزالة **35** استيراد `android.util.Log` غير مستخدم (تبقّت 9 نداءات فقط داخل الملف المحمي بعقود التحقق `SettingsPasswordRecoveryAndCleanupDelegate.kt`).
- [x] تنظيف الملفات المؤقتة والمتعطلة بموافقة المالك: حذف 5 ملفات مؤقتة سابقاً + حذف لقطة الشاشة المتبقية `public/assets/aistudio/Screenshot_________-_______Chrome_131feefa.jpg` (196.6 KB) وحذف ملف الاختبار المتعطل `app/src/androidTest/java/com/example/auth/UserAuthIntegrationTest.kt` (كان يستورد `io.mockk` غير المضافة في `androidTestImplementation`)، وإزالة رابط `https://example.com/download_app` الافتراضي من `AdminSettingsEntity`.
- [x] تجهيز صفحة سياسة الخصوصية وحذف الحساب المستقلة للويب (`public/privacy-policy.html`) بهوية التطبيق الزيتونية الذهبية مع دعم RTL العربي الكامل.
- [x] تحديث مسارات البناء الآلي (`.github/workflows/build.yml` و`build_apk.yml`) لبناء ورفع **AAB (`bundleRelease`)** بجانب APK، وتمرير بوابات العقود والأمان واختبارات الوحدة، وإصدار تحذير صريح (وخيار `require_release_signing`) عند غياب `KEYSTORE_BASE64`.
- [x] خيار **حذف الحساب والبيانات نهائياً** متاح داخل التطبيق ومتوافق مع متطلبات Google Play.
- [x] قواعد `.gitignore` للمفاتيح (`*.keystore`, `*.jks`) والأرشيفات والمخلفات المؤقتة مع السماح بتتبع `!.env.example`.

---

- [x] إصلاح وميض الثيم عند فتح التطبيق (**الذهبي ← الأخضر**) عبر `ThemeStartupCache` وحفظ الثيم السحابي والألوان المخصصة والفوتر محلياً وتطبيقها لحظياً من الإطار الأول في `AppState` و`MainActivity` و`RealtimeCoreListeners`.
- [x] ترقية `androidx.security:security-crypto` من `1.1.0-alpha06` إلى الإصدار المستقر **`1.1.0`**.
- [x] إصلاح التفاف النصوص العربية وتداخل الأزرار وتوحيد الألوان الثابتة مع الثيم المركزي وأهداف لمس `48.dp` في شاشات الخريطة، الإدارة، المتاجر، المطاعم، الحجوزات، الطلبات الفورية، المحادثات، العروض العاجلة، وصفحة التواصل.
- [x] توسيع اختبارات الواجهة الآلية (`ThemeStartupCacheAndUiTest.kt` مع Robolectric و`fontScale = 1.5f`) وتوثيق **App Check / Crashlytics / Play Store** في `docs/PLAY_STORE_APP_CHECK_GUIDE.md`.

## 2. 🌐 خطوات النشر السحابي ومتجر Google Play (قبل الرفع مباشرة)
- [ ] **اختبار QA يدوي على هاتف أندرويد فعلي** (التأكد من ثبات الثيم عند الإغلاق وإعادة الفتح، عدم التفاف الأزرار مع الخط الكبير، الملاحة والتكبير بالنقر المزدوج والبطاقة بالضغط المطول، وبقية الشاشات).
- [x] **نشر آخر نسخة من `firestore.rules` و `firestore.indexes.json`** لمشروع `al-yemen-services` (نجح مسار النشر #18 ✅ ضمن باقة Spark Free).
- [ ] **تفعيل App Check (Play Integrity)** من Firebase Console وربطه ببصمة `SHA-1` و`SHA-256` لشهادة التوقيع النهائية وتقييد مفتاح Firebase API في Google Cloud Console (الخطوات كاملة في `docs/PLAY_STORE_APP_CHECK_GUIDE.md`).
- [ ] **استضافة `public/privacy-policy.html` على رابط HTTPS عام** (مثل GitHub Pages أو Cloudflare Pages مجاناً) وإدخاله في Google Play Console.
- [ ] **توقيع نسخة الإصدار النهائي (`Release Signed AAB`)** بإضافة الأسرار الأربعة (`KEYSTORE_BASE64`, `RELEASE_KEY_ALIAS`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_PASSWORD`) في GitHub Secrets فقط (ممنوع مشاركة كلمات السر خارج Secrets).
- [ ] **استكمال نموذج أمان البيانات (Data Safety)** وتصريح `FOREGROUND_SERVICE_DATA_SYNC` والاختبار المغلق (Closed Testing) في Google Play Console.

---

## 3. ⏸️ ملاحظات وخطوات اختيارية لاحقة
- [x] **تقسيم الملفات الكبيرة الآمنة فقط**: تم تقسيم `RealValhallaNavigator.kt` (`1045 → 641`) + `ValhallaPlaceSearchHelper.kt` (`455`)، و`ValhallaTileDownloader.kt` (`881 → 477`) + `ValhallaConfigBuilder.kt` (`462`)، و`OfflineTileInterceptor.kt` (`824 → 456`) + `OfflineTileFallbackHelper.kt` (`456`)؛ لينخفض عدد الملفات `>= 1000` سطر إلى **0**، والملفات `>= 800` إلى **6**، والملفات `>= 500` إلى **11** ملفاً تُركت دون مساس لتفادي أي خطر كسر أو مخالفة عقود `verify_contracts.mjs`.
- [ ] **عند الرغبة مستقبلاً بتفعيل الدفع الإلكتروني أو مكالمات Agora**: اربط بوابة دفع عبر وسيط خادمي (Appwrite Function دون الحاجة لترقية Blaze) أو فعّل مكتبة Agora ومفتاحها ثم فعّل الخيار من لوحة الإدارة مع تحديث `IS_PAYMENT_ENABLED`.
- [x] **ترقية `security-crypto` إلى الإصدار المستقر `1.1.0`**؛ وتبقى مراجعة بقية الألوان الثابتة `Color(0x...)` القديمة وتفعيل `abortOnError = true` تدريجياً في `lint` بعد تنظيف التحذيرات القديمة.
- [ ] **ملاحظة**: ملف `functions/index.js` (بصيغة v1) متروك كما هو لعدم استخدام Firebase Cloud Functions / باقة Blaze حالياً.
