# 🛠️ دليل المطور (Developer Architecture & Guidelines)

تحديث: **24 ديسمبر 2026** | إجمالي كود المصدر (`app/src/main`): **700 ملف Kotlin** (**183,860 سطر**) | الاختبارات (`app/src/test`): **71 ملف `*Test.kt`** (**452 حالة `@Test`**).

---

## 📁 هيكلية المستودع والتطبيق

```text
./
├── app/                          # تطبيق Android (Kotlin + Jetpack Compose + M3)
│   └── src/main/java/com/example/
│       ├── MainActivity.kt       # نقطة الدخول (735 سطر)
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
│   └── test/main.test.js         # 8 اختبارات وحدة
├── functions/index.js            # Firebase Functions (1557 سطر)
├── cloudflare-worker/            # Cloudflare Worker المساعد
├── scripts/verify_contracts.mjs  # فحص العقود بين الطبقات (9 عقود)
├── test/firestore.rules.test.js  # اختبارات محاكي قواعد Firestore (26 اختباراً)
├── firestore.rules               # قواعد حماية Firestore (1372 سطر)
├── storage.rules                 # قواعد حماية Storage (326 سطر)
├── .github/workflows/            # مسارات CI/CD (verify_before_apk, build_apk, build, deploy_firebase, deploy_worker, keep_alive_appwrite)
└── docs/                         # BETA_TESTERS.md, TEST_PLAN.md, FUTURE_IMPROVEMENTS.md
```

---

## ⚡ قواعد البناء والأداء والعمل الآمن
- **Offline-First وتوفير البيانات**: التخزين المؤقت المحلي (Room + SharedPreferences + Firestore Cache) لتقليل القراءات وحماية حصة Spark المجانية.
- **الحد المستهدف للملفات**: تجنّب إنشاء ملفات جديدة أكبر من 500 سطر؛ الملفات `>=500` سطر حالياً: **71** (`>=800`: **15**، `>=1000`: **4**).
- **الملفات المحمية بعقود `verify_contracts.mjs`**: يجب الحفاظ على التوافق التام عند تعديل أي من `AdminRequestsPanel.kt`, `AdminSectionPasswordResetAndRoles.kt`, `AppPreferenceHelper.kt`, `AuthViewModel.kt`, `JobSeekerForm.kt`, `JoinStatusUseCase.kt`, `ProviderEntity.kt`, `ProviderForm.kt`, `SettingsPasswordRecoveryAndCleanupDelegate.kt`, `UnifiedRegistrationForm.kt`.
- **الخرائط**: MapLibre GL JS + OpenStreetMap / Esri / OpenFreeMap + Valhalla Offline دون تكاليف Google Maps API. ممنوع حذف ملفات `assets/maplibre-gl.*` و `map.html`/`map3d.html`/`nav3d.html`/`MAPLIBRE_LICENSE.txt`.
- **رفع الصور**: عبر **ImageKit** (`https://ik.imagekit.io/alyemenservices`) من خلال `ImageUploadClient.kt` و `ImageKitUrl.kt`.
- **الملفات المكررة ظاهرياً لكنها مكملة**: راجع `AGENTS.md` قبل أي حذف (ثنائي `SyncManager.kt`، ملفات الإشعارات الثلاثة، `VoiceManager` مقابل `AgoraVoiceManager`).

---

## 🧪 أوامر التحقق قبل أي دمج أو إصدار

```bash
node scripts/verify_contracts.mjs
node --test appwrite-function/test/main.test.js
npm run test:rules
./gradlew :app:testDebugUnitTest --continue --no-daemon
```
