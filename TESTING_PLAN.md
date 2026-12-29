# 📋 خطة وحالة اختبارات الوحدة والتحقق متعدد الطبقات — دليل خدمات اليمن

تاريخ التحديث: **29 ديسمبر 2026**

## الوضع الحالي المحدّث
- ✅ إجمالي ملفات الاختبار في `app/src/test/`: **72 ملف `*Test.kt`** (إجمالي **76 ملف Kotlin**، **78** ملف `TEST-*.xml`، **456 حالة اختبار**).
- ✅ المكتبات المفعّلة: **JUnit 4**، **MockK**، **Turbine**، **kotlinx-coroutines-test**، **Robolectric**، **Compose UI Test**.
- ✅ طبقات التحقق المؤتمتة الإضافية (مفعّلة في `.github/workflows/verify_before_apk.yml`):
  1. **العقود بين الطبقات:** `scripts/verify_contracts.mjs` — **9/9** ناجح.
  2. **اختبارات خادم Appwrite:** `appwrite-function/test/main.test.js` — **11/11** ناجح.
  3. **اختبارات أمان Cloud Functions:** `test/functions.security.test.js` — **8/8** ناجح.
  4. **اختبارات قواعد حماية Firestore على المحاكي الفعلي:** `test/firestore.rules.test.js` — **30/30** ناجح.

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
# 1. العقود بين الطبقات (9/9)
npm run test:contracts

# 2. اختبارات خادم Appwrite (11/11)
npm run test:appwrite

# 3. اختبارات أمان Cloud Functions (8/8)
npm run test:functions

# 4. محاكي قواعد Firestore الفعلي (30/30)
npm run test:rules

# 5. جميع اختبارات Android (456/456 عبر 78 ملف TEST-*.xml)
./gradlew :app:testDebugUnitTest --continue --no-daemon
```

> ملاحظة صدق: الاختبارات الحالية تعمل على JVM / محاكي Firestore فقط، ولا بد من اختبار يدوي على هاتف أندرويد فعلي قبل النشر العام.
