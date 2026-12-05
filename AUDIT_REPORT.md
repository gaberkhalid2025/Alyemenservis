# 🧪 التقرير الهندسي الشامل المحدّث — تطبيق دليل خدمات اليمن (`AlYemenServices`)

تاريخ التحديث: 2026 | عدد ملفات الكود المصدري: **654 ملف Kotlin** في `app/src/main/java` + **63 ملف اختبار وحدة** في `app/src/test`.

---

## 1. ملخص الأنظمة الأساسية والحالة الهندسية

| النظام | الحالة | أبرز المكونات والملفات المعتمدة |
|---|---|---|
| **الخرائط والملاحة 3D** | ✅ محدّث ومستقر | `MapLibreMapView.kt` (بديل Leaflet بالكامل)، `Map3DView.kt`، `Nav3DView.kt`، `RealValhallaNavigator.kt`، `TileReachability.kt`، `MapDiagnostics.kt`، `OfflineMapManager.kt` |
| **المحادثات والتواجد** | ✅ مستقر | `ChatScreen.kt`، `ChatListScreen.kt`، `ChatRepository.kt` (مفوّض عبر `ChatChannelDelegate` و `ChatMessageDelegate`)، `ChatCryptoManager.kt`، `ChatPresenceManager.kt` |
| **الحجوزات والمواعيد** | ✅ مستقر | `CreateBookingScreen.kt`، `BookingCalendarScreen.kt`، `BookingRepository.kt`، `BookingStateMachine.kt`، `BookingSecurityHelper.kt` |
| **الطلبات العاجلة والمزايدة** | ✅ مستقر | `RequestServiceScreen.kt`، `OfferSelectionScreen.kt`، `InstantRequestViewModel.kt` |
| **التسجيل والاستعادة** | ✅ مستقر | `RegisterScreen.kt`، `UnifiedRegistrationForm.kt`، `PasswordResetWaitingScreen.kt`، `SimplifiedRegistrationViewModel.kt` |
| **حذف الحساب والخصوصية** | ✅ مضاف حديثاً | `AccountDeletionDialog.kt` (`AccountDeletionHelper`)، `ClientPersonalAccountDashboard.kt`، `UnifiedSettingsSection.kt`، `PrivacyPolicyScreen.kt` |
| **لوحات التحكم والإدارة** | ✅ مستقر | `AdminPanelLayout.kt` (118 سطر — منسّق موحّد)، `AdminViewModel.kt` (858 سطر عبر Delegates)، `OwnerBackdoorPanelLayout.kt` (252 سطر) |
| **القواعد السحابية و Functions** | ✅ جاهز للنشر | `firestore.rules` (760 سطر)، `storage.rules` (211 سطر)، `functions/index.js` (1269 سطر) |

---

## 2. تحسينات الجودة المنفذة قبل الإطلاق

- ✅ إزالة مكتبة Leaflet وحجب البلاطات المحظورة بالكامل والاعتماد على **MapLibre GL** + **Carto / ESRI / OpenFreeMap / Valhalla Offline**.
- ✅ إزالة تسجيل الدخول المجهول (`signInAnonymously`) من `MyApplication.kt` مع الحفاظ على `try/catch` وبوابات الصلاحيات الصارمة.
- ✅ تحويل عمليات `Tasks.await` المتبقية إلى Coroutines غير حاجبة (`.await()`)، واستبدال جميع `printStackTrace()` بسجلات `Log.w/e`.
- ✅ إزالة `!!` التشغيلية في الملاحة وتشخيص الخرائط.
- ✅ إضافة خيار **طلب حذف الحساب والبيانات نهائياً** داخل لوحة العميل ولوحات الشركاء السبعة، متوافق مع سياسة Google Play.
- ✅ تنظيف ملفات النسخ الاحتياطي القديمة (`.zip`) وتعليق اعتماديات الاختبار غير المستخدمة (`Roborazzi`) وملحق `secrets` غير المستخدم.

---

## 3. البنود المؤجلة بقرار صريح (لمرحلة ما بعد الإطلاق الأولي)

1. ⏸️ **المكالمات الصوتية السحابية (Agora SDK)** وبوابات الدفع الإلكتروني (`IS_PAYMENT_ENABLED = false`).
2. ⏸️ **تقسيم الملفات الكبيرة** المتبقية (>1000 سطر مثل `StoreCustomerCatalogView.kt` و `QuickServiceRequestDialog.kt`).
3. ⏸️ **توقيع نسخة الإصدار النهائي (`Release Keystore` / AAB)** — يُنفَّذ مباشرة عند النشر على المتجر.
