# 🧪 التقرير الهندسي الشامل المحدّث — تطبيق دليل خدمات اليمن (`AlYemenServices`)

تاريخ التحديث: **29 ديسمبر 2026**
- عدد ملفات الكود المصدري (`app/src/main/java`): **774 ملف Kotlin** (**187,907** سطر).
- عدد ملفات الاختبار (`app/src/test/java`): **72 ملف `*Test.kt`** (إجمالي **76 ملف Kotlin**، **78** ملف `TEST-*.xml`، **456 حالة اختبار**).
- الملفات الكبيرة المتبقية `>= 500` سطر: **13** ملفاً إجمالاً (**4** بين 500–799 | **8** بين 800–999 | **1** `>= 1000` سطر وهو `RealValhallaNavigator.kt` — **معفاة من التقسيم للحفاظ على استقرار العقود والأنظمة الحساسة**).

---

## 1. ملخص الأنظمة الأساسية والحالة الهندسية

| النظام | الحالة | أبرز المكونات والملفات المعتمدة |
|---|---|---|
| **الخرائط والملاحة 3D** | ✅ محدّث ومصلح | `NavigationScreen.kt` (993 سطر بعد التقسيم الآمن + وحدات `NavigationPoiAndGeoHelpers` و`NavigationViewportAndSheets` و`NavigationGuidanceOverlaysAndMenu`)، `MapScreenContent.kt` (981 سطر + وحدات `MapScreenMenusAndOverlays` و`MapScreenBrowseAndPreviewHost`)، `NavigationRouteHelpers.kt` و`NavigationHudMirror.kt`، `BearingTracker.kt`، `CompassSensor.kt` (`DisplayManager`)، `map3d.html`/`nav3d.html`/`map.html`، `RealValhallaNavigator.kt` (1045 سطر) |
| **الثيمات والهوية البصرية** | ✅ محدّث ومصلح التباين | ثيم **الزيتوني الذهبي الفاخر (`OLIVE_GOLD_LUXURY`)** كافتراضي ضمن **29** ثيماً مع خفض عتبة `isBright` إلى `0.22` (تباين `#1A1408` فوق `#D89A34` = **`7.49:1`**)، وتنظيف نصوص وحقول الواجهات وشاشات الإدارة والمالك والملاحة مع أهداف لمس `48.dp` |
| **التنقل والتوجيه الرئيسي** | ✅ مقسّم نمطياً | `AppNavigator.kt` (383 سطر — تم تقسيمه بأمان من 1002 إلى 4 ملفات عبر `AppNavigatorOwnerRoutes.kt` و`AppNavigatorChromeAndHelpers.kt` و`AppNavigatorSecondaryRoutes.kt`) |
| **المحادثات والتواجد** | ✅ مستقر وموحّد الثيم | `ChatScreen.kt`، `ChatRepository.kt` (مفوّض عبر `ChatChannelDelegate` و`ChatMessageDelegate`)، `ChatLocalDataSource.kt` (483 سطر بعد استخراج `ChatLocalCacheMaintenance.kt`)، `ChatBubbleItem.kt`، `ChatBubbleMediaContent.kt`، `ChatBubbleOverlays.kt`، `ChatAudioRecorderBar.kt`، `ChatCryptoManager.kt`، `ChatPresenceManager.kt` |
| **الحجوزات والمواعيد** | ✅ مستقر | `BookingRepository.kt`، `BookingCardItem.kt` + `BookingCardActions.kt`، `BookingStateMachine.kt`، `BookingSecurityHelper.kt`، وتفضيل الحقول القياسية `customerPhone`/`date`/`time` |
| **الطلبات العاجلة والمزايدة** | ✅ مستقر | `RequestServiceScreen.kt`، `OfferSelectionScreen.kt`، `InstantRequestViewModel.kt` |
| **التسجيل والاستعادة** | ✅ مستقر | `UnifiedRegistrationForm.kt` (896 سطر — محمي بالعقود)، `RegistrationRepositoryImpl.kt`، `MainViewModelAuthDelegates.kt`، `SettingsPasswordRecoveryAndCleanupDelegate.kt` (720 سطر — محمي بالعقود) |
| **حذف الحساب والخصوصية** | ✅ مفعّل | `AccountDeletionDialog.kt`، `ClientPersonalAccountDashboard.kt`، `UnifiedSettingsSection.kt`، `PrivacyPolicyScreen.kt`، `PRIVACY_POLICY.md` |
| **لوحات التحكم والإدارة** | ✅ مستقر ومنظّم | `AdminPanelLayout.kt` (منسّق)، `AdminSectionPasswordResetAndRoles.kt` (379 سطر بعد استخراج `AdminPasswordRecoveryRequestCard.kt`)، `AdminViewModel.kt` (859 سطر عبر Delegates)، `AdminRequestsPanel.kt` (896 سطر — محمي بالعقود) |
| **القواعد السحابية والخوادم** | ✅ جاهز ومختبر | `firestore.rules` (1463 سطر)، `storage.rules` (354 سطر)، `functions/index.js` (1698 سطر)، `appwrite-function/src/main.js` (170 سطر، `node 22`)، `cloudflare-worker/imagekit-worker.js` (379 سطر)، رفع الصور عبر **ImageKit** |
| **التحقق المستمر (CI)** | ✅ مؤمّن بدون مفاتيح مُضمَّنة | اشتراط `secrets.FIREBASE_API_KEY` في workflows، مع تشغيل العقود الـ 9 واختبارات Appwrite (11) وCloud Functions (8) وFirestore (30) وAndroid (456) |

---

## 2. نتائج التحقق المؤتمت (آخر تشغيل موثّق — 29 ديسمبر 2026)

- **العقود بين الطبقات (`node scripts/verify_contracts.mjs`)**: **`9/9`** ناجح (`0` فشل).
- **بناء Kotlin (`./gradlew :app:compileDebugKotlin --no-daemon`)**: **`BUILD SUCCESSFUL`**.
- **الاختبارات الكاملة (`./gradlew :app:testDebugUnitTest --no-daemon`)**: **`456/456`** ناجح عبر **`78`** ملف `TEST-*.xml` (`0` فشل، `0` أخطاء، `0` متخطى).
- **اختبارات خادم Appwrite (`node --test appwrite-function/test/main.test.js`)**: **`11/11`** ناجح (`0` فشل).
- **اختبارات أمان Cloud Functions (`node --test test/functions.security.test.js`)**: **`8/8`** ناجح (`0` فشل).
- **اختبارات قواعد Firestore على المحاكي الفعلي (`npm run test:rules`)**: **`30/30`** ناجح (`0` فشل).
- **الفحص المرجعي على 100 مرحلة ([`PROJECT_100_STAGE_AUDIT.md`](PROJECT_100_STAGE_AUDIT.md))**: محدّث ليعكس تعطيل الدفع افتراضياً (`IS_PAYMENT_ENABLED = false`) وتقليص الملفات الكبيرة وتشديد قواعد `firestore.rules` و`functions/index.js`.

> ملاحظة صدق هندسي: جميع النتائج أعلاه ناتجة عن البناء والاختبارات المؤتمتة في بيئة JVM ومحاكي Firestore واختبارات الخادم؛ ولا يزال النشر النهائي على المتجر يتطلب: (1) توفير سر `FIREBASE_API_KEY` ومفاتيح توقيع الإصدار `Release Keystore / SIGNATURE_HASH`، و(2) نشر القواعد والفهارس وتفعيل App Check (Play Integrity) على المشروع الحي، و(3) إجراء فحص QA يدوي على هاتف أندرويد حقيقي وإكمال بيانات Google Play Console.

---

## 3. مراحل التقسيم الآمنة المنجزة

- **دفعات التقسيم السابقة (1–7)**: قلّصت الملفات `>= 500` سطر حتى استقرّت عند **16** ملفاً (`>= 1000`: **4**).
- **الدفعة الآمنة الأخيرة (29 ديسمبر 2026)**: تقسيم **5** ملفات منخفضة المخاطر بنسبة أمان 100% دون تعديل أي عقد أو منطق حساس أو آلة حالة:
  1. `AppNavigator.kt` (**1002 → 383 سطر**) عبر `AppNavigatorOwnerRoutes.kt` و`AppNavigatorChromeAndHelpers.kt` و`AppNavigatorSecondaryRoutes.kt`.
  2. `AdminSectionPasswordResetAndRoles.kt` (**533 → 379 سطر**) عبر `AdminPasswordRecoveryRequestCard.kt`.
  3. `ChatLocalDataSource.kt` (**527 → 483 سطر**) عبر `ChatLocalCacheMaintenance.kt`.
  4. `NavigationScreen.kt` (**1307 → 993 سطر**) عبر `NavigationPoiAndGeoHelpers.kt` و`NavigationViewportAndSheets.kt` و`NavigationGuidanceOverlaysAndMenu.kt`.
  5. `MapScreenContent.kt` (**1267 → 981 سطر**) عبر `MapScreenMenusAndOverlays.kt` و`MapScreenBrowseAndPreviewHost.kt`.
- النتيجة النهائية في `app/src/main/java`: **13** ملفاً فقط `>= 500` سطر (`>= 800`: **9**، `>= 1000`: **1** فقط).

---

## 4. الملفات الكبيرة المتبقية والبنود المؤجلة للنشر

1. **`RealValhallaNavigator.kt`** (1045 سطر) — محرك الملاحة الأساسي؛ محفوظ دون تجزئة تفادياً لأي كسر.
2. **ملفات محمية بعقود أو عالية الحساسية (`800–896` سطر)**: `UnifiedRegistrationForm.kt` (896)، `AdminRequestsPanel.kt` (896)، `MapLibreMapView.kt` (886)، `ValhallaTileDownloader.kt` (881)، `AdminViewModel.kt` (859)، `OfflineTileInterceptor.kt` (824).
3. **ملفات متوسطة الكبر (`500–799` سطر)**: `MainActivity.kt` (768 — محمي بقواعد `AGENTS.md`)، `SettingsPasswordRecoveryAndCleanupDelegate.kt` (720 — محمي بالعقود)، `SecurityCryptoUtils.kt` (599 — نواة التشفير)، `MainViewModel.kt` (502 — واجهة تفويض).
4. ⏸️ **بنود ما بعد الإطلاق الأولي**: تفعيل الدفع الإلكتروني (`IS_PAYMENT_ENABLED = false` حالياً)، المكالمات الصوتية (`Agora SDK`)، توقيع `Release Keystore / AAB` + `SIGNATURE_HASH`، وتفعيل App Check (Play Integrity) في Firebase Console.
5. ℹ️ **ملاحظة ترحيل سحابي للثيم**: وثائق `settings/main_settings` القديمة التي تحفظ `activeThemeId = "EMERALD_YEMEN"` يمكن تبديلها مباشرة إلى **«الزيتوني الذهبي الفاخر»** من أيقونة الألوان لتُزامَن سحابياً، بينما يتجاوز `AppFooterBar` القيمة الافتراضية القديمة `#115E59` تلقائياً.
