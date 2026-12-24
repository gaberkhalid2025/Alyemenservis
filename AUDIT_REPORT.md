# 🧪 التقرير الهندسي الشامل المحدّث — تطبيق دليل خدمات اليمن (`AlYemenServices`)

تاريخ التحديث: **24 ديسمبر 2026**
- عدد ملفات الكود المصدري (`app/src/main`): **700 ملف Kotlin** (**183,860 سطر**).
- عدد ملفات الاختبار (`app/src/test`): **71 ملف `*Test.kt`** (إجمالي **75 ملف Kotlin**، **452 حالة `@Test`**).
- الملفات الكبيرة المتبقية: **71** ملفاً `>= 500` سطر | **15** ملفاً `>= 800` سطر | **4** ملفات `>= 1000` سطر (انخفضت ملفات `>= 500` من 86 إلى 71 بعد دفعات التقسيم الآمنة 1–4).

---

## 1. ملخص الأنظمة الأساسية والحالة الهندسية

| النظام | الحالة | أبرز المكونات والملفات المعتمدة |
|---|---|---|
| **الخرائط والملاحة 3D** | ✅ محدّث ومستقر | `MapLibreMapView.kt` (880 سطر)، `MapScreenContent.kt` (1266 سطر)، `NavigationScreen.kt` (1301 سطر)، `RealValhallaNavigator.kt` (1044 سطر)، `OfflineTileInterceptor.kt` (825 سطر)، `ValhallaTileDownloader.kt` (881 سطر)، `MapScreenDialogsHost.kt` (282 سطر — مفصول عن حوارات SOS والوجهة) |
| **المحادثات والتواجد** | ✅ مستقر | `ChatScreen.kt` (801 سطر)، `ChatRepository.kt` (مفوّض عبر `ChatChannelDelegate` و `ChatMessageDelegate`)، `ChatBubbleItem.kt` (406 سطر)، `ChatBubbleMediaContent.kt` (416 سطر)، `ChatBubbleOverlays.kt` (215 سطر)، `ChatCryptoManager.kt`، `ChatPresenceManager.kt` |
| **الحجوزات والمواعيد** | ✅ مستقر | `BookingRepository.kt` (841 سطر)، `BookingCardItem.kt` (343 سطر) + `BookingCardActions.kt` (356 سطر)، `BookingStateMachine.kt`، `BookingSecurityHelper.kt` |
| **الطلبات العاجلة والمزايدة** | ✅ مستقر | `RequestServiceScreen.kt`، `OfferSelectionScreen.kt`، `InstantRequestViewModel.kt` |
| **التسجيل والاستعادة** | ✅ مستقر | `UnifiedRegistrationForm.kt` (896 سطر)، `RegistrationRepositoryImpl.kt` (794 سطر)، `MainViewModelAuthDelegates.kt` (898 سطر)، `SettingsPasswordRecoveryAndCleanupDelegate.kt` (720 سطر) |
| **حذف الحساب والخصوصية** | ✅ مفعّل | `AccountDeletionDialog.kt`، `ClientPersonalAccountDashboard.kt`، `UnifiedSettingsSection.kt`، `PrivacyPolicyScreen.kt`، `PRIVACY_POLICY.md` |
| **لوحات التحكم والإدارة** | ✅ مستقر ومنظّم | `AdminPanelLayout.kt` (122 سطر — منسّق)، `AdminViewModel.kt` (858 سطر عبر Delegates)، `AdminPaymentPanel.kt` (443 سطر) + `AdminPaymentDialogs.kt` (311 سطر)، `AdminStoresPropertiesPanel.kt` (478 سطر) + `AdminStoresPropertiesDialogs.kt` (176 سطر)، `AdminOperationsAndBookingDialogs.kt` (420 سطر) + `AdminBookingRedirectDialog.kt` (195 سطر)، `AdminSectionBackupAndDataClean.kt` (458 سطر) + `AdminSectionDataClean.kt` (246 سطر) |
| **القواعد السحابية والخوادم** | ✅ جاهز ومختبر | `firestore.rules` (1372 سطر — يشمل `galleries`, `doctors`, `special_offers`, `malls`, `ratings`)، `storage.rules` (326 سطر)، `functions/index.js` (1557 سطر)، `appwrite-function/src/main.js` (170 سطر، `node 22` — `alyemen-backend`)، رفع الصور عبر **ImageKit** (`https://ik.imagekit.io/alyemenservices`) |
| **التحقق المستمر (CI)** | ✅ فعّال | `.github/workflows/verify_before_apk.yml` (3 مراحل: العقود وAppwrite، محاكي قواعد Firestore، اختبارات Android/Robolectric)، بالإضافة إلى `build_apk.yml`, `build.yml`, `deploy_firebase.yml`, `deploy_worker.yml`, `keep_alive_appwrite.yml` |

---

## 2. نتائج التحقق المؤتمت (آخر تشغيل موثّق)

- **العقود بين الطبقات (`node scripts/verify_contracts.mjs`)**: `9/9` ناجح.
- **اختبارات خادم Appwrite (`node --test appwrite-function/test/main.test.js`)**: `8/8` ناجح (خط الأساس قبل دفعات التقسيم؛ لم يتغيّر كود الخادم).
- **اختبارات قواعد Firestore على المحاكي الفعلي (`firebase emulators:exec --only firestore "node --test test/firestore.rules.test.js"`)**: `26/26` ناجح (خط الأساس؛ لم تتغيّر القواعد في دفعات التقسيم 1–4).
- **اختبارات Android/Compose/Robolectric المستهدفة بعد الدفعة 4** (`CriticalScreensComposeTest`, `CriticalFlowsRegressionTest`, `NewTestRunnersVerificationTest`): `13/13` ناجح (`7+4+2`).

> ملاحظة صدق هندسي: جميع النتائج أعلاه ناتجة عن اختبارات مؤتمتة وبيئة JVM/محاكي Firestore فقط، ولا تغني عن اختبار QA يدوي على هاتف أندرويد فعلي قبل النشر العام.

---

## 3. دفعات التقسيم الآمنة المنجزة (1–4)

تم تقليل الملفات `>= 500` سطر من **86 إلى 71** دون كسر أي عقد أو اختبار:
- **الدفعة 1 (86 → 83)**: `AppThemesCatalog.kt` (+ Part1/Part2)، `ServicesBrowserComponents.kt` (+ FilterBottomSheet / CategoryChips)، `FavoritesScreenLayout.kt` (+ FavoriteItemCards).
- **الدفعة 2 (83 → 79، `>= 800`: 17 → 15)**: `ProductAttachmentsSection.kt` (+ SpecialOffersSection)، `StoreCustomerCartModals.kt` (+ StoreProductItemCard)، `AdminSectionBackupAndDataClean.kt` (+ AdminSectionDataClean)، `ChatBubbleItem.kt` (+ MediaContent / Overlays).
- **الدفعة 3 (79 → 75)**: `BookingCardItem.kt` (343) + `BookingCardActions.kt` (356)، `ProfileTabContent.kt` (279) + `ProfileTabBusinessAndMedical.kt` (305) + `ProfileTabPropertyAndJob.kt` (232)، `StoreCreateEditDialog.kt` (488) + `StoreCreateEditMediaAndCategories.kt` (207)، `AdminPaymentPanel.kt` (443) + `AdminPaymentDialogs.kt` (311).
- **الدفعة 4 (75 → 71)**: `AdminStoresPropertiesPanel.kt` (478) + `AdminStoresPropertiesDialogs.kt` (176)، `MapScreenDialogsHost.kt` (282) + `MapScreenSosAndDownloadDialogs.kt` (220) + `MapScreenDestinationPickerDialog.kt` (229)، `AdminOperationsAndBookingDialogs.kt` (420) + `AdminBookingRedirectDialog.kt` (195)، `MedicalCentersScreen.kt` (278) + `MedicalCenterCard.kt` (345).

---

## 4. الملفات الأربع المتبقية `>= 1000` سطر والبنود المؤجلة

1. **`NavigationScreen.kt`** (1301 سطر) — يحتاج تقسيماً حذراً لوحدات العرض والتحكم بالملاحة.
2. **`MapScreenContent.kt`** (1266 سطر) — يحتاج فصلاً تدريجياً للأشرطة العائمة والحالة.
3. **`RealValhallaNavigator.kt`** (1044 سطر) — منطق ملاحة حساس يفضّل تجزئته مع اختبارات توجيه.
4. **`AppNavigator.kt`** (1001 سطر) — موجّه التنقل الرئيسي؛ يُفضّل فصله بحذر حسب المسارات.
5. ⏸️ **بنود ما بعد الإطلاق الأولي**: تفعيل الدفع الإلكتروني (`isPaymentEnabled = false`)، المكالمات الصوتية (`Agora SDK`)، توقيع `Release Keystore / AAB`، وتفعيل App Check (Play Integrity) في Firebase Console.
