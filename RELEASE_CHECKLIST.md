# 🚀 قائمة التحقق وضبط الجودة والإطلاق النهائي (Release Checklist)

تاريخ التحديث: **25 ديسمبر 2026**

## 1. ✅ الجاهزية البرمجية والأمان والتحقق المؤتمت (مكتملة)
- [x] محرك خرائط متوافق مع اليمن: **MapLibre GL** + مزودو خرائط متعددون (OSM / Esri / OpenFreeMap) + مسارات **Valhalla Offline** بدون الاعتماد على Leaflet، مع فرض `HTTPS` فقط لخوادم البلاطات المخصصة.
- [x] إصلاح الملاحة والاتجاهات: استبدال أيقونات الأسهم المتأثرة بـ RTL بمتجهات `maneuverVector` ثابتة، تحديث `BearingTracker` (`hasBearing`/`seed`)، إعادة تعيين محاور `CompassSensor` عبر `DisplayManager`، حساب `currentRouteBearing` في `NavigationScreen.kt`، ضبط `bearing: 0` في `map3d.html`، وعزل `#map { direction: ltr; }` في `nav3d.html` و`map.html`.
- [x] الثيم الافتراضي الجديد **الزيتوني الذهبي الفاخر (`OLIVE_GOLD_LUXURY`)** ضمن **29** ثيماً قابلة للتبديل الديناميكي مع ربط الشريط العلوي والسفلي والرئيسية والأقسام والحوارات وحفظ مواضع الأيقونات.
- [x] قواعد الأمان محدّثة وموسّعة (`firestore.rules` — **1372 سطر** وتشمل `galleries`, `doctors`, `special_offers`, `malls`, `ratings`، و `storage.rules` — **326 سطر**).
- [x] خادم خلفي على **Appwrite Cloud Function** (`appwrite-function/src/main.js` — **170 سطر**، `alyemen-backend`، `node 22`) ورفع الوسائط عبر **ImageKit** (`https://ik.imagekit.io/alyemenservices`).
- [x] التحقق المستمر قبل بناء APK عبر `.github/workflows/verify_before_apk.yml`:
  - `node scripts/verify_contracts.mjs`: **9/9** ناجح (`0` فشل).
  - `./gradlew :app:compileDebugKotlin --no-daemon`: **BUILD SUCCESSFUL**.
  - `node --test appwrite-function/test/main.test.js`: **8/8** ناجح (خط الأساس).
  - `firebase emulators:exec --only firestore "node --test test/firestore.rules.test.js"`: **26/26** ناجح (خط الأساس).
  - اختبارات Compose/Robolectric المستهدفة: **13/13** ناجح (`7+4+2`، من إجمالي **71** ملف `*Test.kt` / **452** `@Test`).
- [x] إتمام مراحل التقسيم الآمنة **1–7** (**31** ملفاً مقسّماً): تقليص الملفات `>=500` سطر من **86 → 71 → 66 → 35** (`>=800`: **13**، `>=1000`: **4**، إجمالي **738** ملف Kotlin / **185,516** سطر).
- [x] تنظيف **33** ملفاً مرفقاً مؤقتاً من `public/assets/aistudio/` (المجلد فارغ الآن).
- [x] تعطيل الدفع الإلكتروني افتراضياً (`isPaymentEnabled = false`) مع بقاء التحكم من لوحة الأدمن.
- [x] خيار **حذف الحساب والبيانات نهائياً** متاح داخل التطبيق ومتوافق مع متطلبات Google Play.
- [x] قواعد `.gitignore` للمفاتيح (`*.keystore`, `*.jks`) والأرشيفات المؤقتة.

---

## 2. 🌐 خطوات النشر السحابي ومتجر Google Play (قبل الرفع مباشرة)
- [ ] **اختبار QA يدوي على هاتف أندرويد فعلي** (المصادقة، استعادة كلمة المرور، رفع صور الغلاف والمنتجات وحفظ الإعدادات لأصحاب المتاجر/العيادات/المطاعم، الإشعارات، الثيم الزيتوني الذهبي، وتجربة الملاحة والبوصلة والـ GPS ميدانياً).
- [ ] **التحقق من نشر آخر نسخة من `firestore.rules` و `firestore.indexes.json`** لمشروع `al-yemen-services`.
- [ ] **تفعيل App Check (Play Integrity)** من Firebase Console وربطه ببصمة `SHA-256` لشهادة التوقيع النهائية.
- [ ] **نشر رابط سياسة الخصوصية وحذف الحساب على الويب (`https://...`)** استناداً إلى `PRIVACY_POLICY.md` وإدخاله في Google Play Console.
- [ ] **توقيع نسخة الإصدار النهائي (`Release Signed AAB / APK`)** باستخدام `Release Keystore` خارج المستودع.
- [ ] **استكمال نموذج أمان البيانات (Data Safety)** وتصريحات الصلاحيات والاختبار المغلق في Google Play Console.

---

## 3. ⏸️ ملاحظات وخطوات اختيارية لاحقة
- [ ] **مواصلة تقسيم الملفات الأربع المتبقية `>= 1000` سطر** (`NavigationScreen.kt`, `MapScreenContent.kt`, `RealValhallaNavigator.kt`, `AppNavigator.kt`).
- [ ] **تفعيل باقة Blaze أو الدفع الإلكتروني أو مكالمات Agora SDK** عند الحاجة التشغيلية والتعاقدية.
- [ ] **تحديث تشفير المحادثات إلى E2EE غير متماثل** وترحيل الكاش الكبير من `SharedPreferences` إلى `Room` في إصدار مستقبلي.
