# 📋 خطة وحالة اختبارات الوحدة — تطبيق دليل خدمات اليمن

## الوضع الحالي المحدّث
- ✅ إجمالي ملفات الاختبار الحالية في `app/src/test/`: **63 ملف اختبار وحدة** (Unit & Robolectric Tests).
- ✅ المكتبات المفعّلة: **JUnit 4**، **MockK**، **Turbine**، **kotlinx-coroutines-test**، **Robolectric**.
- ✅ تم تنظيف اعتماديات Roborazzi غير المستخدمة لتخفيف زمن البناء.

---

## الأنظمة المغطاة باختبارات الوحدة حالياً

- **التحقق والمدخلات والأمان:** `ValidatePhoneUseCaseTest`، `BookingSecurityHelperTest`، `PasswordHasherTest`، `SecureHasherTest`، `SecurityCryptoUtilsTest`، `SanitizationTest`، `InputSanitizerTest`.
- **الحجوزات والطلبات:** `BookingRepositoryTest`، `BookingStateMachineTest`، `BookingViewModelTest`، `BookingUtilsTest`، `InstantRequestViewModelTest`، `QuickServiceRequestStateTest`.
- **المحادثات والمحافظ والتقييم:** `ChatRepositoryTest`، `ChatCryptoManagerTest`، `ChatValidationUtilsTest`، `WalletManagerTest`، `RatingCalculatorTest`.
- **الملاحة والخرائط والأدوات:** `NavigationTest`، `LandmarkAddressTest`، `OfflineYemenGazetteerTest`، `ArabicNormalizerTest`، `AppPreferenceHelperTest`.
- **إدارة الحالات و ViewModels:** `MainViewModelTest`، `AdminViewModelTest`، `AuthViewModelTest`، `HomeViewModelTest`، `OrdersViewModelTest`، `SettingsViewModelTest`، `OffersViewModelTest`.

---

## أوامر التحقق قبل الإصدار

```bash
gradle :app:testDebugUnitTest
```

> ملاحظة: عند تفعيل المكالمات الصوتية (Agora) أو بوابات الدفع الإلكتروني مستقبلاً، تُضاف اختبارات وحدة مخصصة لمسارات الاتصال والدفع.
