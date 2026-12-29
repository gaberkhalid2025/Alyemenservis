# 🚀 قائمة التحقق وضبط الجودة والإطلاق النهائي (Release Checklist)

تاريخ التحديث: **29 ديسمبر 2026**

## 1. ✅ الجاهزية البرمجية والأمان والتحقق المؤتمت (مكتملة)
- [x] محرك خرائط متوافق مع اليمن: **MapLibre GL** + مزودو خرائط متعددون (OSM / Esri / OpenFreeMap) + مسارات **Valhalla Offline** بدون الاعتماد على Leaflet، مع فرض `HTTPS` فقط لخوادم البلاطات المخصصة.
- [x] إصلاح الملاحة والاتجاهات: استبدال أيقونات الأسهم المتأثرة بـ RTL بمتجهات `maneuverVector` ثابتة، تحديث `BearingTracker` (`hasBearing`/`seed`)، إعادة تعيين محاور `CompassSensor` عبر `DisplayManager`، حساب `currentRouteBearing` في `NavigationScreen.kt`، ضبط `bearing: 0` في `map3d.html`، وعزل `#map { direction: ltr; }` في `nav3d.html` و`map.html`.
- [x] الثيم الافتراضي **الزيتوني الذهبي الفاخر (`OLIVE_GOLD_LUXURY`)** ضمن **29** ثيماً ديناميكياً مع إصلاح تباين `isBright` (`7.49:1` للنص فوق الذهبي)، وتحويل حوارات الأذونات (`MainActivity`) والمراجعات ولوحة المالك والتقييم والكتابة ومؤشر GNSS إلى `MaterialTheme.colorScheme` / `themeColors` مع أهداف لمس `48.dp`.
- [x] قواعد الأمان محدّثة وموسّعة (`firestore.rules` — **1463 سطر** و `storage.rules` — **354 سطر**).
- [x] خادم خلفي على **Appwrite Cloud Function** (`appwrite-function/src/main.js` — `alyemen-backend`، `node 22`) ورفع الوسائط عبر **ImageKit**.
- [x] تحصين بوابة الدفع والأمان المحلي:
  - تعطيل الدفع افتراضياً على مستوى البناء (`IS_PAYMENT_ENABLED = false`) وفي نماذج الإعدادات والتشخيص.
  - منع التشفير المزدوج لمفاتيح الدفع، واستخدام التشفير المرتبط بالجهاز داخل الخزنة المحلية.
  - التحقق من أمان روابط الدفع (`HTTPS` فقط وحظر العناوين الداخلية/المحلية)، وتقييد إرسال بيانات التاجر بمضيف الخادم المعتمد.
  - إزالة إنشاء حسابات تلقائياً من طرف العميل في `AdminSecurityManager` وتصفير مصفوفات مفاتيح PBKDF2 المؤقتة بعد الاشتقاق.
  - إخفاء تتبع الأخطاء الخام وزر النسخ في `CrashReportDialog` في نسخ الإصدار.
- [x] تحسين الاستقرار وقواعد البيانات:
  - تفعيل تصدير مخطط Room (`exportSchema = true`) إلى `app/schemas/` مع التحقق من وجود الجدول قبل `PRAGMA table_info` وإبلاغ Crashlytics بأي فشل ترحيل وإعادة رميه عند تعديل الأعمدة.
  - إضافة `dispose()`/`cancel()` مع `ownsScope` في `TypingPresenceController`.
  - إزالة `matchingPending!!` في `JoinStatusUseCase` واستبدال `AlertDialog.Builder` التقليدي بحوارات Material 3 Compose في `MainActivity`.
  - توحيد تنسيق الأرقام بـ `Locale.US` وتوجيه السجلات عبر `SafeLog` وإزالة بقايا تعليقات `TODO` القديمة دون تعديل حقول النماذج.
- [x] تنظيف الملفات المؤقتة المتبقية (5 ملفات) من `public/assets/aistudio/` وإزالة رابط `https://example.com/download_app` الافتراضي من `AdminSettingsEntity`.
- [x] خيار **حذف الحساب والبيانات نهائياً** متاح داخل التطبيق ومتوافق مع متطلبات Google Play.
- [x] قواعد `.gitignore` للمفاتيح (`*.keystore`, `*.jks`) والأرشيفات والمخلفات المؤقتة.

---

## 2. 🌐 خطوات النشر السحابي ومتجر Google Play (قبل الرفع مباشرة)
- [ ] **اختبار QA يدوي على هاتف أندرويد فعلي** (المصادقة، استعادة كلمة المرور، رفع صور الغلاف والمنتجات وحفظ الإعدادات لأصحاب المتاجر/العيادات/المطاعم، الإشعارات، الثيم الزيتوني الذهبي، وتجربة الملاحة والبوصلة والـ GPS ميدانياً).
- [ ] **التحقق من نشر آخر نسخة من `firestore.rules` و `firestore.indexes.json`** لمشروع `al-yemen-services`.
- [ ] **تفعيل App Check (Play Integrity)** من Firebase Console وربطه ببصمة `SHA-256` لشهادة التوقيع النهائية.
- [ ] **نشر رابط سياسة الخصوصية وحذف الحساب على الويب (`https://...`)** استناداً إلى `PRIVACY_POLICY.md` وإدخاله في Google Play Console.
- [ ] **توقيع نسخة الإصدار النهائي (`Release Signed AAB / APK`)** باستخدام `Release Keystore` خارج المستودع (لم يُلمس التوقيع بناءً على طلب المالك).
- [ ] **استكمال نموذج أمان البيانات (Data Safety)** وتصريحات الصلاحيات والاختبار المغلق في Google Play Console.

---

## 3. ⏸️ ملاحظات وخطوات اختيارية لاحقة
- [x] **تقسيم الملفات الكبيرة الآمنة فقط**: تم تقسيم `AppNavigator.kt` (`383` سطر) و`AdminSectionPasswordResetAndRoles.kt` (`379` سطر) و`ChatLocalDataSource.kt` (`483` سطر) و`NavigationScreen.kt` (`993` سطر) و`MapScreenContent.kt` (`981` سطر)؛ يتبقى **13** ملفاً `>= 500` سطر (منها **1** فقط `>= 1000` وهو `RealValhallaNavigator.kt`) تركت دون مساس لتفادي أي خطر كسر.
- [ ] **نقل معالجة الدفع الإلكتروني إلى وسيط خادمي (Cloud Function / Appwrite)** قبل تفعيل `IS_PAYMENT_ENABLED = true` أو باقة Blaze أو مكالمات Agora SDK.
- [ ] **ترقية `functions/index.js` من v1 إلى v2** عند تنسيق إعادة نشر Firebase Functions.
- [ ] **حسم مصير ملف الاختبار المكرر `app/src/androidTest/java/com/example/auth/UserAuthIntegrationTest.kt`** واستكمال ترحيل بقية الألوان الثابتة تدريجياً إلى توكنات `MaterialTheme`.
