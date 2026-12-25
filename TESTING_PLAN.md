# 📋 خطة وحالة اختبارات الوحدة والتحقق متعدد الطبقات — دليل خدمات اليمن

تاريخ التحديث: **24 ديسمبر 2026**

## الوضع الحالي المحدّث
- ✅ إجمالي ملفات الاختبار في `app/src/test/`: **71 ملف `*Test.kt`** (إجمالي **75 ملف Kotlin**، **452 حالة `@Test`**).
- ✅ المكتبات المفعّلة: **JUnit 4**، **MockK**، **Turbine**، **kotlinx-coroutines-test**، **Robolectric**، **Compose UI Test**.
- ✅ طبقات التحقق المؤتمتة الإضافية (مفعّلة في `.github/workflows/verify_before_apk.yml`):
  1. **العقود بين الطبقات:** `scripts/verify_contracts.mjs` — **9/9** ناجح.
  2. **اختبارات خادم Appwrite:** `appwrite-function/test/main.test.js` — **8/8** ناجح (خط الأساس).
  3. **اختبارات قواعد حماية Firestore على المحاكي الفعلي:** `test/firestore.rules.test.js` — **26/26** ناجح (خط الأساس).
  4. **اختبارات Android/Compose/Robolectric المستهدفة بعد الدفعة 4** (`CriticalScreensComposeTest`, `CriticalFlowsRegressionTest`, `NewTestRunnersVerificationTest`): **13/13** ناجح (`7+4+2`).

---

## الأنظمة المغطاة باختبارات الوحدة حالياً

- **التحقق والمدخلات والأمان:** `ValidatePhoneUseCaseTest`، `BookingSecurityHelperTest`، `PasswordHasherTest`، `SecureHasherTest`، `SecurityCryptoUtilsTest`، `SanitizationTest`، `InputSanitizerTest`.
- **الحجوزات والطلبات:** `BookingRepositoryTest`، `BookingStateMachineTest`، `BookingViewModelTest`، `BookingUtilsTest`، `InstantRequestViewModelTest`، `QuickServiceRequestStateTest`.
- **المحادثات والمحافظ والتقييم:** `ChatRepositoryTest`، `ChatCryptoManagerTest`، `ChatValidationUtilsTest`، `WalletManagerTest`، `RatingCalculatorTest`.
- **الملاحة والخرائط والأدوات:** `NavigationTest`، `LandmarkAddressTest`، `OfflineYemenGazetteerTest`، `ArabicNormalizerTest`، `AppPreferenceHelperTest`.
- **إدارة الحالات و ViewModels:** `MainViewModelTest`، `AdminViewModelTest`، `AuthViewModelTest`، `HomeViewModelTest`، `OrdersViewModelTest`، `SettingsViewModelTest`، `OffersViewModelTest`.
- **الشاشات الحرجة والتدفقات (Compose/Robolectric):** `CriticalScreensComposeTest`، `CriticalFlowsRegressionTest`، `NewTestRunnersVerificationTest`.

---

## أوامر التحقق قبل الإصدار

```bash
# 1. العقود بين الطبقات
node scripts/verify_contracts.mjs

# 2. اختبارات خادم Appwrite
node --test appwrite-function/test/main.test.js

# 3. محاكي قواعد Firestore الفعلي
npm run test:rules

# 4. اختبارات Android المستهدفة السريعة
./gradlew :app:testDebugUnitTest \
  --tests com.example.ui.CriticalScreensComposeTest \
  --tests com.example.ui.viewmodels.CriticalFlowsRegressionTest \
  --tests com.example.NewTestRunnersVerificationTest

# 5. جميع اختبارات Android
./gradlew :app:testDebugUnitTest --continue --no-daemon
```

> ملاحظة صدق: الاختبارات الحالية تعمل على JVM / محاكي Firestore فقط، ولا بد من اختبار يدوي على هاتف أندرويد فعلي قبل النشر العام.
