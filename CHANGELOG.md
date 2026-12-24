# CHANGELOG - سجل التغييرات الهندسية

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
