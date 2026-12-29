# 🛠️ دليل المطور (Developer Architecture & Guidelines)

تحديث: **29 ديسمبر 2026** | إجمالي كود المصدر (`app/src/main/java`): **774 ملف Kotlin** (**187,907 سطر**) | الاختبارات (`app/src/test/java`): **72 ملف `*Test.kt`** (**76 ملف Kotlin**، **78** ملف `TEST-*.xml`، **456 حالة `@Test`**).

---

## 📁 هيكلية المستودع والتطبيق

```text
./
├── app/                          # تطبيق Android (Kotlin + Jetpack Compose + M3)
│   └── src/main/java/com/example/
│       ├── MainActivity.kt       # نقطة الدخول (768 سطر)
│       ├── data/                 # نماذج البيانات، التخزين المحلي، والمستودعات والمزامنة
│       │   ├── local/
│       │   ├── models/
│       │   ├── repositories/
│       │   └── sync/
│       ├── di/                   # التهيئة وحقن التبعيات
│       ├── domain/               # الكيانات وحالات الاستخدام (Clean Architecture)
│       │   ├── entities/
│       │   └── usecases/
│       ├── security/             # التشفير وحماية المدخلات والمفاتيح
│       ├── sync/                 # المزامنة الشبكية مع Firestore
│       ├── ui/
│       │   ├── categories/
│       │   ├── components/       # مكونات مشتركة (مثل ProductAttachmentsSection / SpecialOffersSection)
│       │   ├── delegates/        # تفويضات MainViewModel
│       │   ├── dialogs/
│       │   ├── helpers/
│       │   ├── screens/          # الشاشات (admin, bookings, chat, entities, home, map, profile, register...)
│       │   ├── theme/            # الثيمات (AppThemesCatalog + Part1/Part2)
│       │   └── viewmodels/       # ViewModels وتفويضات الإدارة والإعدادات
│       └── utils/                # الأدوات المساعدة (Map/Valhalla, ImageKit, Sync المحلي, testrunners)
├── appwrite-function/            # خادم Appwrite Cloud Function (node 22 — alyemen-backend)
│   ├── src/main.js               # 170 سطر
│   └── test/main.test.js         # 11 اختبار وحدة
├── functions/index.js            # Firebase Functions (1698 سطر)
├── cloudflare-worker/imagekit-worker.js # Cloudflare Worker المساعد (379 سطر)
├── scripts/verify_contracts.mjs  # فحص العقود بين الطبقات (9 عقود)
├── test/functions.security.test.js # اختبارات أمان Cloud Functions (8 اختبارات)
├── test/firestore.rules.test.js  # اختبارات محاكي قواعد Firestore (30 اختباراً)
├── firestore.rules               # قواعد حماية Firestore (1463 سطر)
├── storage.rules                 # قواعد حماية Storage (354 سطر)
├── .github/workflows/            # مسارات CI/CD (verify_before_apk, build_apk, build, deploy_firebase, deploy_worker, keep_alive_appwrite)
└── docs/                         # BETA_TESTERS.md, TEST_PLAN.md, FUTURE_IMPROVEMENTS.md
```

---

## ⚡ قواعد البناء والأداء والعمل الآمن
- **Offline-First وتوفير البيانات**: التخزين المؤقت المحلي (Room + SharedPreferences + Firestore Cache) لتقليل القراءات وحماية حصة Spark المجانية.
- **الحد المستهدف للملفات**: تجنّب إنشاء ملفات جديدة أكبر من 500 سطر؛ الملفات `>=500` سطر حالياً: **13** (`>=800`: **9**، `>=1000`: **1**).
- **الملفات المحمية بعقود `verify_contracts.mjs`**: يجب الحفاظ على التوافق التام عند تعديل أي من `AdminRequestsPanel.kt`, `AdminSectionPasswordResetAndRoles.kt`, `AppPreferenceHelper.kt`, `AuthViewModel.kt`, `JobSeekerForm.kt`, `JoinStatusUseCase.kt`, `ProviderEntity.kt`, `ProviderForm.kt`, `SettingsPasswordRecoveryAndCleanupDelegate.kt`, `UnifiedRegistrationForm.kt`.
- **الخرائط**: MapLibre GL JS + OpenStreetMap / Esri / OpenFreeMap + Valhalla Offline دون تكاليف Google Maps API. ممنوع حذف ملفات `assets/maplibre-gl.*` و `map.html`/`map3d.html`/`nav3d.html`/`MAPLIBRE_LICENSE.txt`.
- **رفع الصور**: عبر **ImageKit** (`https://ik.imagekit.io/alyemenservices`) من خلال `ImageUploadClient.kt` و `ImageKitUrl.kt`.
- **الملفات المكررة ظاهرياً لكنها مكملة**: راجع `AGENTS.md` قبل أي حذف (ثنائي `SyncManager.kt`، ملفات الإشعارات الثلاثة، `VoiceManager` مقابل `AgoraVoiceManager`).

---

## 🧪 أوامر التحقق قبل أي دمج أو إصدار

```bash
npm run test:contracts
npm run test:appwrite
npm run test:functions
npm run test:rules
./gradlew :app:testDebugUnitTest --continue --no-daemon
```
