# CHANGELOG - سجل التغييرات الهندسية

## [التقسيم الآمن عالي الموثوقية وتحديث ملفات الجذر والتحقق الشامل] - 2026-12-29

### 1. تقسيم 5 ملفات كبيرة منخفضة المخاطر دون أي كسر:
- **`AppNavigator.kt` (`1002 → 383` سطر)**: استخراج مسارات المالك والشريط الجانبي والتنقل الثانوي إلى `AppNavigatorOwnerRoutes.kt` و`AppNavigatorChromeAndHelpers.kt` و`AppNavigatorSecondaryRoutes.kt`.
- **`AdminSectionPasswordResetAndRoles.kt` (`533 → 379` سطر)**: فصل بطاقة استعادة كلمة المرور `PasswordRecoveryRequestCard` إلى `AdminPasswordRecoveryRequestCard.kt` مع الإبقاء على `PasswordEntityCard` متوافقاً مع عقد `verify_contracts.mjs`.
- **`ChatLocalDataSource.kt` (`527 → 483` سطر)**: فصل الترحيل المحلي وتتبع التواجد وتنظيف الكاش إلى `ChatLocalCacheMaintenance.kt`.
- **`NavigationScreen.kt` (`1307 → 993` سطر)**: استخراج دوال الخريطة الساكنة وعناصر العرض والقوائم إلى `NavigationPoiAndGeoHelpers.kt` و`NavigationViewportAndSheets.kt` و`NavigationGuidanceOverlaysAndMenu.kt` دون المساس بحلقات الحالة أو `LaunchedEffect`.
- **`MapScreenContent.kt` (`1267 → 981` سطر)**: فصل القوائم الثانوية ومحتوى التصفح ومعاينة المسار إلى `MapScreenMenusAndOverlays.kt` و`MapScreenBrowseAndPreviewHost.kt`.
- **الحصيلة المعمارية**: تقليص الملفات `>= 500` سطر في `app/src/main/java` إلى **13** ملفاً فقط (`>= 800`: **9**، `>= 1000`: **1** فقط هو `RealValhallaNavigator.kt`) دون المساس بأي ملف محمي بعقود المشروع أو عالي الخطورة.

### 2. إصلاح وتحديث ملفات الجذر ومراجعة الإعدادات:
- **`package.json`**: إضافة أوامر `test:contracts` و`test:appwrite` و`test:functions` و`test:all` بجانب `test:rules`.
- **`.github/workflows/verify_before_apk.yml`**: تصحيح عنوان اختبارات محاكي Firestore من 29 إلى **30** سيناريو.
- **الوثائق التقنية والتدقيق (`PROJECT_100_STAGE_AUDIT.md`, `README.md`, `AUDIT_REPORT.md`, `DEVELOPER_GUIDE.md`, `RELEASE_CHECKLIST.md`, `SYNC_AUDIT_REPORT.md`, `TESTING_GUIDE.md`, `TESTING_PLAN.md`, `REGISTRATION_TEST_SCENARIOS.md`, `AGENTS.md`, `docs/FUTURE_IMPROVEMENTS.md`)**: تصحيح الادعاء غير الدقيق بشأن `IS_PAYMENT_ENABLED=true` (القيمة الفعلية `"false"` في `app/build.gradle.kts:35`)، وتحديث إحصائيات الكود (**774** ملف Kotlin / **187,907** سطر) وجميع نتائج الاختبارات الفعلية.

### 3. التحقق المؤتمت الكامل بعد التعديلات:
- **`node scripts/verify_contracts.mjs`**: **`9/9`** ناجح (`0` فشل).
- **`node --test appwrite-function/test/main.test.js`**: **`11/11`** ناجح (`0` فشل).
- **`node --test test/functions.security.test.js`**: **`8/8`** ناجح (`0` فشل).
- **`firebase emulators:exec --only firestore "node --test test/firestore.rules.test.js"`**: **`30/30`** ناجح (`0` فشل).
- **`./gradlew :app:testDebugUnitTest --no-daemon`**: **`456/456`** ناجح عبر **`78`** ملف `TEST-*.xml` (`0` فشل، `0` أخطاء، `0` متخطى).

---

## [الإصلاحات الشاملة للأمان والاستقرار والثيمات وإعادة الفحص على 100 مرحلة] - 2026-12-25

### 1. الحماية وسلاسل CI والاتساق البرمجي (صفر تسريبات أو أعطال `!!` في ملفات العمل):
- **إزالة المفاتيح الاحتياطية من GitHub Actions (`build.yml`, `build_apk.yml`, `verify_before_apk.yml`)**: إلزام القراءة من سر المستودع `secrets.FIREBASE_API_KEY` أو وجود `app/google-services.json` المحلي مع فشل مبكر واضح عند غيابهما (تراجع `HARDCODED_SECRET` في الإنتاج وCI من **`3`** إلى **`0`**).
- **استبدال جميع `!!` غير الآمنة في الملفات غير المحمية (`16` موضعاً)**: معالجة آمنة لقيم `null` في `AssistantTestRunner.kt` و`ImageUploadClient.kt` و`SearchTestRunner.kt` (المتبقي **`1`** فقط داخل `JoinStatusUseCase.kt` المحمي بعقود المشروع).
- **أداة `SafeLog.kt` ومعالجة كتل `catch` الفارغة وسجلات التشخيص**:
  - توجيه **`170`** كتلة `catch` فارغة عبر **`86`** ملفاً غير محمي إلى `SafeLog.warnHandled` (تراجع `EMPTY_CATCH` من **`151`** إلى **`14`** داخل الملفات المحمية فقط، مع الإبقاء التام على جميع `try/catch` التأسيسية).
  - تغليف **`25`** استدعاء `Log.d` في الملفات غير المحمية عبر `SafeLog.debug` المقيد بـ `BuildConfig.DEBUG` (تراجع `DEBUG_LOG` من **`47`** إلى **`23`** في الملفات المحمية فقط).

### 2. الثيمات الـ 29 والتباين ومنع التفاف الأزرار وتوحيد الحقول:
- **إغلاق تسرب `BW_THEME_TOGGLE` (`36 → 4`)**: تحديث **`20`** شاشة في لوحة الإدارة والمالك (`AdminBannersTab`, `AdminPanelAuthAndHeader`, `AdminManualAddTab`, `AdminMaintenanceScreen`, `OwnerBackdoor*`, إلخ) لاستخدام `themeColors.scheme.onTertiary` و`themeColors.textPrimary`.
- **تقليص الخلفيات الداكنة الثابتة (`235 → 16`) والنصوص الفاتحة الثابتة (`1,163 → 883`)**: تحويل مئات البطاقات والحوارات وحقول الإدخال (`OutlinedTextField`، `ConfirmationDialog`، `GnssPanelDialog`، `VoiceSearchDialog`، `CustomTileServerDialog`، `ServicesBrowserDialogs`، `StoreListItemCard`، `PropertyDetailsDialog`، `AdminAnalyticsPanel`، `RegistrationTestRenderers`، `ChatAudioRecorderBar`، `ChatBubbleOverlays`) إلى رموز `themeColors` و`MaterialTheme.colorScheme` مع إبقاء النصوص البيضاء فوق الأزرار والشارات الملونة فقط.
- **منع التفاف نصوص الأزرار (`104 → 6`)**: إضافة `maxLines = 1, softWrap = false` على **`88`** زر في **`60`** ملفاً (المتبقي في الملفات المحمية فقط).
- **تفضيل الحقول القياسية في الاستدعاءات الآمنة**: تحديث `AdminBookingsManagementTab` و`AdminOperationsAndBookingDialogs` واللوحات الست (`Mall`/`Medical`/`Property`/`Restaurant`/`Store`/`Technician`) لتفضيل `customerPhone` و`date`/`time` مع الإبقاء الكامل على الحقول القديمة في نماذج البيانات للتوافقية العكسية.

### 3. التحقق المؤتمت وتقرير الفحص المحدّث على 100 مرحلة:
- **`node scripts/verify_contracts.mjs`**: **`9/9`** ناجح (`0` فشل).
- **`node --test appwrite-function/test/main.test.js`**: **`8/8`** ناجح (`0` فشل).
- **`./gradlew :app:compileDebugKotlin --no-daemon`**: **`BUILD SUCCESSFUL`**.
- **`./gradlew :app:testDebugUnitTest --no-daemon`**: **`452/452`** ناجح عبر **`77`** ملف `TEST-*.xml` (`0` فشل، `0` أخطاء، `0` متخطى).
- **`PROJECT_100_STAGE_AUDIT.md`**: إعادة فحص **`867`** ملفاً (**`209,170`** سطر) عبر **`100` مرحلة** — الحرج **`7 → 2`** (حواران مقصودان غير قابلين للإغلاق)، المتوسط **`658 → 286`**، البسيط **`1,349 → 947`**.

---

## [إصلاح الملاحة والاتجاهات، الثيم الزيتوني الذهبي الافتراضي (29 ثيماً)، وإتمام التقسيم الآمن (مراحل 1–7)] - 2026-12-25

### 1. إصلاح الملاحة، الأسهم المعاكسة، وتوجيه البوصلة والخرائط:
- **`NavigationRouteHelpers.kt` و`NavigationHudMirror.kt`**: استبدال أيقونات `Icons.AutoMirrored.Filled.ArrowBack/ArrowForward` (التي تنعكس تلقائياً تحت العربية RTL) بمتجهات غير معكوسة عبر `maneuverVector(...)` مع استعادة استيراد `SnackbarHostState` والحفاظ على انعكاس شاشة الزجاج الأمامي (`scaleX`).
- **`BearingTracker.kt`**: إضافة `hasBearing` و`seed(bearing)` و`reset()` لمنع تنعيم أول اتجاه حقيقي مقابل الصفر الأعمى (`0f`).
- **`CompassSensor.kt`**: إضافة إعادة تعيين المحاور عبر `DisplayManager` (`Surface.ROTATION_0/90/180/270`) في وضعي الخريطة المسطحة و`cameraMode`.
- **`NavigationScreen.kt`** (1306 سطر): استبدال `initialRouteBearing` الثابت على `pts[0]` بـ `currentRouteBearing` يُحسب أمام موقع المستخدم الحالي بـ 10 أمتار على الأقل مع ترتيب أولوية `activeBearing` السليم.
- **`assets/map3d.html` و`nav3d.html` و`map.html`**: استبدال كل قيم `bearing: -20` بـ `0` لمحاذاة الشمال لأعلى، وعزل `#map { direction: ltr; }` مع إبقاء `direction: rtl;` للنصوص والعلامات وإزالة سهم `➔` الثابت من شارة الانطلاق.

### 2. الثيم الافتراضي الفاخر (`OLIVE_GOLD_LUXURY`) وتفاعل جميع الثيمات الـ 29:
- إضافة لوحة ألوان **الزيتوني الذهبي الفاخر** في `Color.kt` و`Theme.kt` وإدراجه كثيم أول وافتراضي في `AppThemesCatalogPart1.kt` (إجمالي **29** ثيماً مع بقاء `EMERALD_YEMEN` وجميع الثيمات السابقة دون حذف)، وتحديث القيم الافتراضية في `AdminSettingsEntity.kt` و`Helpers.kt` و`SettingsThemeAndColorSyncDelegate.kt`.
- إضافة ألوان تباين آمنة (`onPrimary`/`onSecondary`/`onTertiary`) في `AppThemesCatalog.kt` (`#1A1408` فوق الدرجات الذهبية/الفاتحة).
- ربط الشريط العلوي (`AppHeaderBar.kt`)، الشريط السفلي (`AppFooterBar.kt` مع تجاوز القيم القديمة الثابتة)، أيقونات `Luxury3DNavIcon` (`CustomComponents.kt`)، البانر (`BannerSliderView.kt`)، شريط البحث (`ServicesBrowserComponents.kt`)، شبكة الأقسام 4×2 (`CategoryGridSection.kt`)، الأزرار العائمة (`FloatingIconsOverlay.kt`)، نافذة اختيار الثيم (`ThemeSelectionDialog.kt`)، وعروض الأقسام الخمسة (`Providers`/`Stores`/`Restaurants`/`MedicalCenters`/`Properties`) و`ComingSoonServiceScreen.kt` و`ProviderCardDialogs.kt` و`ServicesBrowserLayout.kt` بألوان الثيم النشط مع **الحفاظ التام على مواضع الأيقونات**.

### 3. ملخص التقسيم الآمن (مراحل 1–7) والتحقق المؤتمت:
- إتمام **7 مراحل** تقسيم آمن (**31** ملفاً مقسّماً): إجمالي `app/src/main` أصبح **738** ملف Kotlin (**185,640** سطر) | الملفات `>=500`: **36** | `>=800`: **13** | `>=1000`: **4**.
- **`node scripts/verify_contracts.mjs`**: **9/9** ناجح (`0` فشل).
- **`./gradlew :app:compileDebugKotlin --no-daemon`**: **BUILD SUCCESSFUL**.
- **الاختبارات الكاملة (`./gradlew :app:testDebugUnitTest --no-daemon`)**: **452/452** ناجح عبر **77** ملف نتائج `TEST-*.xml` (`0` فشل، `0` أخطاء، `0` متخطى).

### 4. دفعة إصلاحات التباين (WCAG)، الثيمات، والوصولية (`48.dp`):
- **`AppThemesCatalog.kt`**: خفض عتبة `isBright` من `0.38` إلى `0.22` ليحصل الذهبي الزيتوني (`#D89A34`) على نص برونزي داكن `#1A1408` (تباين WCAG **`7.49:1`** بدلاً من الأبيض `2.44:1`).
- **`MapUi.kt`**: مواءمة المكونات المشتركة مع `MaterialTheme.colorScheme` وألوان الثيم الزيتوني الذهبي بدلاً من الأزرق الملكي الثابت.
- تحويل **37** ملفاً من أبرز الواجهات والحوارات وشاشات الخرائط والحجوزات والأقسام والمحادثات والمساعد والبحث الصوتي إلى `MaterialTheme.colorScheme` ورفع أهداف اللمس إلى **`48.dp`** (مع الحفاظ على اللون الأحمر الدلالي لأزرار الطوارئ وإنهاء الملاحة/الحذف).
- انخفاض الألوان القديمة الثابتة في المسح الموسّع من **`1,154`** (205 ملف) إلى **`874`** (194 ملف) — إزالة **`280`** موضعاً ثابتاً في الدفعات الأخيرة وحدها (مع بقاء ملفات تعريف الثيمات نفسها وبعض شاشات الفحص الإدارية ورسم الكانفاس عن قصد أو ضمن الملفات المحمية).

### 5. تنسيق الشريطين العلوي والسفلي، منع التفاف الكلمات عمودياً، وتقرير الفحص على 100 مرحلة:
- **الشريط العلوي والسفلي والأيقونات (دون تغيير أي موضع):** تحديث `CustomComponents.kt` (`Luxury3DNavIcon` بتحجيم موحّد `18–24dp` ومعامل `modifier` ودعم سطر واحد `softWrap = false`)، و`AppHeaderBar.kt` (منع التفاف «طلباتي» واسم المدينة وتوزيع متوازن `weight(1f)` للأيقونات الـ 5 داخل أهداف لمس `48.dp`)، و`AppFooterBar.kt` (`weight(1f)` لكل أيقونة ومنع التفاف النص الأوسط)، و`CategoryGridSection.kt` و`FloatingIconsOverlay.kt`.
- **إصلاح تسرب الألوان في الثيمات الفاتحة والأزرار (19 ملفاً إضافياً):** تحويل `ServicesBrowserComponents.kt` و`ServicesCategoryChips.kt` و`SpecialOffersSection.kt` و`PropertiesCatalogComponents.kt` و`FavoritesScreenLayout.kt` و`RestaurantsSectionView.kt` و`StoresSectionView.kt` و`JobsSectionView.kt` و`GenericSectionView.kt` و`ComingSoonServiceScreen.kt` و`StoreOrderCard.kt` و`StoreProductItemCard.kt` و`ReviewOffersDialog.kt` و`PropertyCreateEditDialog.kt` و`UserSubmitPaymentProofDialog.kt` و`SmartAssistantVoiceBanner.kt` و`ProductCard.kt` و`CrashReporter.kt` و4 شاشات إدارة (`AdminCategoriesAndCitiesTab.kt` و`AdminPaymentAndWalletDialogs.kt` و`AdminBookingsManagementTab.kt` و`AdminSystemSettingsScreen.kt`) إلى رموز `themeColors`/`MaterialTheme.colorScheme` (تراجع `BW_THEME_TOGGLE` من **66** إلى **36**).
- **فحص الأزرار والتوجيه الصوتي:** معالجة عدم استجابة البحث الصوتي في `ServicesBrowserLayout.kt` عند غياب `VoiceManager.onHear` بإشعار واضح وفتح البحث النصي؛ والتحقق من عدم وجود معالجات `onClick` ميتة (`BookingFormHelpersAndDialog.kt:163` و`CrashReporter.kt:67` حوارات مقصودة غير قابلة للإغلاق، و`ThemeSelectionDialog.kt:71` حاجز خلفية معطّل، و`ComingSoonServiceScreen.kt` مربوط فعلياً بـ `coming_soon_subscribers` في Firestore).
- **الفحص الهندسي على 100 مرحلة (`PROJECT_100_STAGE_AUDIT.md`):** فحص **845** ملفاً (**207,808** سطر) عبر **100 مرحلة** (بحد أقصى **9** ملفات في المرحلة) — النتائج: **7** حرجة (**3** مفاتيح Firebase احتياطية مُضمَّنة في `.github/workflows/*.yml`، **2** إيجابيات كاذبة XML namespace في `GpxWriter.kt`، **2** `onDismissRequest` مقصودين)، **658** متوسطة، **1,349** بسيطة.
- **التحقق المؤتمت بعد التعديلات:** `verify_contracts.mjs` **`9/9`** | `compileDebugKotlin` **`BUILD SUCCESSFUL`** | `testDebugUnitTest` **`452/452`** عبر **`77`** ملف `TEST-*.xml` (`0` فشل، `0` أخطاء، `0` متخطى).

---

## [التحقق متعدد الطبقات، خادم Appwrite/ImageKit، ودفعات التقسيم الآمنة 1–4] - 2026-12-24

### 1. الخادم والوسائط والتحقق المستمر (CI):
- دمج خادم **Appwrite Cloud Function** (`appwrite-function/src/main.js` — 170 سطر، `alyemen-backend`، `node 22`) مع رفع الوسائط عبر **ImageKit** (`https://ik.imagekit.io/alyemenservices`).
- توسيع `firestore.rules` (1372 سطر) لتغطية `galleries` و `doctors` و `special_offers` و `malls` و `ratings` مع فحوصات محاكي فعلي (`test/firestore.rules.test.js` — **26/26** ناجح).
- إضافة مسار تحقق شامل قبل بناء الـ APK في `.github/workflows/verify_before_apk.yml` يضم:
  - العقود بين الطبقات: `node scripts/verify_contracts.mjs` (**9/9** ناجح).
  - اختبارات خادم Appwrite: `node --test appwrite-function/test/main.test.js` (**8/8** ناجح).
  - اختبارات قواعد Firestore على المحاكي الفعلي (**26/26** ناجح).
  - اختبارات Android/Compose/Robolectric (إجمالي **71** ملف `*Test.kt` / **75** ملف Kotlin / **452** `@Test`).

### 2. دفعات تقسيم الملفات الكبيرة الآمنة (تقليص `>=500` سطر من 86 إلى 71):
- **الدفعة 1 (86 → 83):**
  - `AppThemesCatalog.kt` (158) + `AppThemesCatalogPart1.kt` (274) + `AppThemesCatalogPart2.kt` (274)
  - `ServicesBrowserComponents.kt` (234) + `ServicesFilterBottomSheet.kt` (312) + `ServicesCategoryChips.kt` (306)
  - `FavoritesScreenLayout.kt` (492) + `FavoriteItemCards.kt` (224)
- **الدفعة 2 (83 → 79، `>=800`: 17 → 15):**
  - `ProductAttachmentsSection.kt` (472) + `SpecialOffersSection.kt` (402)
  - `StoreCustomerCartModals.kt` (410) + `StoreProductItemCard.kt` (271)
  - `AdminSectionBackupAndDataClean.kt` (458) + `AdminSectionDataClean.kt` (246)
  - `ChatBubbleItem.kt` (406) + `ChatBubbleMediaContent.kt` (416) + `ChatBubbleOverlays.kt` (215)
- **الدفعة 3 (79 → 75):**
  - `BookingCardItem.kt` (343) + `BookingCardActions.kt` (356)
  - `ProfileTabContent.kt` (279) + `ProfileTabBusinessAndMedical.kt` (305) + `ProfileTabPropertyAndJob.kt` (232)
  - `StoreCreateEditDialog.kt` (488) + `StoreCreateEditMediaAndCategories.kt` (207)
  - `AdminPaymentPanel.kt` (443) + `AdminPaymentDialogs.kt` (311)
- **الدفعة 4 (75 → 71):**
  - `AdminStoresPropertiesPanel.kt` (478) + `AdminStoresPropertiesDialogs.kt` (176)
  - `MapScreenDialogsHost.kt` (282) + `MapScreenSosAndDownloadDialogs.kt` (220) + `MapScreenDestinationPickerDialog.kt` (229)
  - `AdminOperationsAndBookingDialogs.kt` (420) + `AdminBookingRedirectDialog.kt` (195)
  - `MedicalCentersScreen.kt` (278) + `MedicalCenterCard.kt` (345)
- نتيجة اختبارات Compose/Robolectric المستهدفة بعد الدفعة 4 (`CriticalScreensComposeTest`, `CriticalFlowsRegressionTest`, `NewTestRunnersVerificationTest`): **13/13** ناجح.

### 3. تنظيف المستودع وتحديث التوثيق:
- حذف **33** ملفاً مرفقاً مؤقتاً (27 صورة و6 ملفات نصية/سجلات) من `public/assets/aistudio/` بعد التأكد من عدم وجود أي مرجع برمجي إليها.
- تحديث ملفات التوثيق في الجذر و `docs/FUTURE_IMPROVEMENTS.md` بأحدث الأرقام والبنية الفعلية.

---

## [الإصلاح المعماري والتقسيم النمطي الشامل] - 2026-09-11

### 1. تقسيم وتفكيك لوحة الصلاحيات (`AdminRolesPermissionsPanel`):
- إنشاء حزمة مخصصة `com.example.ui.screens.admin.permissions`.
- إنشاء `AdminPermissionsViewModel`: إدارة حالات الفلترة، البحث، واختيار الصلاحيات والـ 38 مجالاً بشكل مستقل.
- إنشاء `AdminRoleSelectorSection`: اختيار الأدوار الإدارية (Owner, Admin, Supervisor, Auditor, Support, Operations).
- إنشاء `AdminPermissionsActionsSection`: شريط الأدوات، الإجراءات السريعة، وأدوات البحث والفلاتر.
- إنشاء `AdminPermissionsMatrixListSection`: عرض مصفوفة الـ 538 صلاحية مقسمة ومصنفة حسب مستويات الأمان.
- تحويل `AdminRolesPermissionsPanel.kt` إلى Composable موجه ومجمع (Router/Container) نظيف ومحدد المسؤوليات.

### 2. تقسيم وتفكيك `AdminViewModel`:
- استخراج إدارة المتاجر إلى `StoreManagementViewModel`.
- استخراج إدارة العقارات إلى `PropertyManagementViewModel`.
- استخراج إدارة الوظائف والتقديم إلى `JobManagementViewModel`.
- استخراج إدارة المحافظ والمعاملات المالية والدفعات إلى `PaymentManagementViewModel`.
- ربط النماذج الفرعية ضمن `MainViewModel` مع إبقاء التوافقية العكسية بدون كسر أي استدعاءات.

### 3. تفكيك وهيكلة `ChatViewModel`:
- إنشاء حزمة الإدارة المتخصصة `com.example.ui.screens.chat.managers`.
- إنشاء `ChatMessagesManager`: معالجة إرسال واسترجاع الرسائل والوسائط وحالات الإرسال.
- إنشاء `ChatTypingManager`: إدارة حالة الكتابة ومؤشرات جاري الكتابة مع المؤقتات.
- إنشاء `ChatPresenceManager`: تتبع حضور وحالة اتصال المستخدمين الآخرين.
- إنشاء `ChatEditManager`: إدارة تعديل وحذف والرد على الرسائل.
- ربط هذه المدراء داخل `ChatViewModel` لتقليل التعقيد البرمجي وتحسين القابلية للصيانة.

### 4. ربط وتفعيل الأدوات والذاكرة المؤقتة لتقليل استهلاك الإنترنت:
- تفعيل وتضمين `BookingCache` مع `BookingRepository` لتقليل قراءات الـ Firestore وتحسين تجربة الـ Offline-First.
- تأمين استمارات التسجيل في `RegistrationHelper` باستخدام `PasswordHasher` للتشفير والتحقق المحكم.
- وضع قيود استعلامية `.limit()` على مجموعات Firestore المستمعة دورياً مثل `registered_users` و `internal_wallets` و `wallet_transactions` لتوفير استهلاك بيانات الإنترنت وحماية الحصص الشهرية.
