# 🇾🇪 تطبيق دليل خدمات اليمن الشامل (AlYemenServices)

تطبيق أندرويد متكامل مبني بتقنيات **Kotlin** و **Jetpack Compose** و **Material Design 3** مع دعم العمل دون إنترنت (Offline-First)، والمزامنة السحابية عبر **Firebase (Spark)**، وخادم خلفي عبر **Appwrite Cloud Function**، ورفع وسائط عبر **ImageKit**.

---

## 🚀 الميزات الرئيسية

### 1. 🤖 المساعد الذكي اليمني (AI Assistant & Voice Engine)
- محرك ذكي يفهم اللهجة والمصطلحات اليمنية المتداولة (سباكة، ماطور ماء، مكيف، بنشر، شقق للإيجار، أطباء).
- دعم الإدخال بالأوامر الصوتية (Speech-to-Text) والنطق الآلي للإجابات (Text-to-Speech).
- إرشادات صيانة ذاتية سريعة وآمنة (DIY) مع إمكانية إنشاء طلب صيانة مباشر.

### 2. 🗺️ خريطة الخدمات والرادار الجغرافي (MapLibre GL / OSM / Valhalla)
- خريطة تفاعلية عبر **MapLibre GL** بدون الاعتماد على مفاتيح Google Maps المدفوعة.
- تحديد الموقع المباشر وعرض المسافة الدقيقة، مع أيقونات مميزة لكل فئة (فنيون، متاجر، مطاعم، مراكز طبية، عقارات).
- دعم الملاحة وتنزيل البيانات الجغرافية للعمل دون اتصال عبر **Valhalla** مع إصلاح انعكاس الأسهم في RTL (`NavigationRouteHelpers.kt` / `NavigationHudMirror.kt`) وتدوير البوصلة عبر `DisplayManager` وعزل `#map { direction: ltr; }` في `map.html` و`nav3d.html` وضبط `bearing: 0` في `map3d.html`.

### 3. 💬 نظام المحادثات الفورية المتطور (Realtime Chat & Media)
- مؤشر الكتابة المباشر (Typing Indicator)، الرد المقتبس (Quote Reply)، والتفاعلات السريعة.
- إرسال وتنزيل الصور والمستندات والرسائل الصوتية مع تشفير محلي والبحث داخل المحادثة.

### 4. 💼 لوحات تحكم متخصصة وموحدة الإدارة
- لوحات تحكم للفنيين، المتاجر، المطاعم، المراكز الطبية، المكاتب العقارية، ومعلني الوظائف.
- لوحة إدارة مركزية مقسّمة نمطياً (`AdminPanelLayout.kt` كمنسّق + ملفات `AdminSection*` و `Admin*Panel`).
- دعم حذف الحساب والبيانات من داخل التطبيق وفق سياسة Google Play.

### 5. 🎨 الثيم الافتراضي الفاخر والمرونة الكاملة (29 ثيماً)
- اعتماد ثيم **الزيتوني الذهبي الفاخر (`OLIVE_GOLD_LUXURY`)** كثيم أساسي افتراضي مع الحفاظ على مواقع الأيقونات وتفعيل التبديل الديناميكي الكامل عبر 29 ثيماً في الشريط العلوي والسفلي والرئيسية والأقسام والحوارات.

### 6. 🔔 مركز الإشعارات وتحسين استهلاك البيانات
- تصنيف الإشعارات (الكل، غير مقروءة، مقروءة) مع منع التكرار.
- استراتيجية Offline-First وتخزين مؤقت هجين (Room + SharedPreferences + Firestore Cache) لتوفير الباقة وحماية حصة Spark المجانية.

---

## 🛠️ البنية التقنية (Tech Stack)
- **اللغة والواجهة**: Kotlin 100% + Jetpack Compose + Material Design 3 (**774** ملف Kotlin في `app/src/main` / **187,907** سطر)
- **إدارة الحالة والبيانات**: Coroutines, StateFlow, Room Database, SharedPreferences, Firebase Firestore (`firestore.rules` — 1463 سطر، `storage.rules` — 354 سطر)
- **الخادم والوسائط**:
  - **Appwrite Cloud Function** (`appwrite-function/src/main.js` — `alyemen-backend`, `node 22`)
  - **ImageKit** (`https://ik.imagekit.io/alyemenservices`) لرفع وتقديم الصور المحسّنة
  - **Firebase Functions / Cloudflare Worker** (`functions/index.js` — 1698 سطر، `cloudflare-worker/imagekit-worker.js` — 379 سطر)
- **الصوت**: Android SpeechRecognizer & TextToSpeech API
- **الخرائط**: MapLibre GL JS + OpenStreetMap / Esri / OpenFreeMap + Valhalla Offline
- **تحميل الصور**: Coil Compose
- **الأتمتة (CI)**: `.github/workflows/verify_before_apk.yml` (+ `build_apk.yml`, `build.yml`, `deploy_firebase.yml`, `deploy_worker.yml`, `keep_alive_appwrite.yml`)

---

## ✅ أوامر التحقق والاختبار

```bash
# 1. التحقق من العقود بين الطبقات (9/9)
npm run test:contracts

# 2. اختبارات خادم Appwrite (11/11)
npm run test:appwrite

# 3. اختبارات أمان Cloud Functions (8/8)
npm run test:functions

# 4. اختبارات قواعد حماية Firestore على المحاكي الفعلي (30/30)
npm run test:rules

# 5. اختبارات Android و Compose/Robolectric الكاملة (78 ملف نتائج TEST-*.xml / 456 ناجح، 0 فشل، 0 أخطاء، 0 متخطى)
./gradlew :app:testDebugUnitTest --no-daemon
```

---

## 📚 روابط التوثيق

- [التقرير الهندسي الشامل](AUDIT_REPORT.md)
- [سجل التغييرات](CHANGELOG.md)
- [قواعد المشروع](AGENTS.md)
- [دليل المطور](DEVELOPER_GUIDE.md)
- [دليل اختبارات الوحدة](TESTING_GUIDE.md)
- [خطة وحالة الاختبارات](TESTING_PLAN.md)
- [قائمة التحقق قبل الإطلاق](RELEASE_CHECKLIST.md)
- [تقارير تدقيق المزامنة](SYNC_AUDIT_REPORT.md)
- [سيناريوهات التسجيل](REGISTRATION_TEST_SCENARIOS.md)
- [دليل المستخدم](USER_GUIDE.md)
- [سياسة الخصوصية وحذف البيانات](PRIVACY_POLICY.md)
- [التحسينات المستقبلية](docs/FUTURE_IMPROVEMENTS.md)
