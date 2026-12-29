# Project Rules & Custom Instructions

## 🗑️ سياسة التعامل مع الملفات المكررة (Duplicate Files Policy)

إذا اكتشفت أثناء تنفيذ المهام ملفاً يبدو مكرراً (يعمل نفس عمل ملف آخر موجود)، اتبع هذا الإجراء بدقة وبدون استثناء:

---

### الخطوة الأولى: لا تحذف مباشرة
ممنوع تماماً حذف أي ملف مكرر بشكل فوري. حتى لو بدا واضحاً أنه مكرر، قد يكون مستخدماً في مكان لا تراه.

---

### الخطوة الثانية: ابحث عن كل الاستخدامات
ابحث في كل المشروع عن اسم الملف المشتبه في تكراره. ابحث عن:
1. **اسم الفئة الرئيسية** داخل الملف (مثلاً: `BookingUtils`).
2. **اسم الملف نفسه** في الاستيرادات (`import`).
3. **اسم الدالة أو الدوال الرئيسية** داخل الملف.
4. **اسم النموذج أو الفئة** إذا كان الملف يحتوي على `data class` أو `enum` أو `interface`.

استخدم خاصية "البحث في كل المشروع" (Find in Files).

---

### الخطوة الثالثة: قارن بين الملفين
ضع الملفين المشتبه فيهما جنباً إلى جنب وقارن:
- **قارن الفئات:** هل الفئات لها نفس الاسم؟ نفس الحقول؟ نفس الدوال؟
- **قارن المنطق:** هل الكود في كليهما يقوم بنفس الشيء؟ هل هناك اختلافات جوهرية؟
- **قارن الاستخدامات:** هل كل ملف مستخدم في أماكن مختلفة؟ أم أن أحدهما مستخدم والآخر لا؟
- **قارن التواريخ:** أي ملف أحدث؟

اكتب تقريراً بهذه المقارنة قبل اتخاذ أي قرار.

---

### الخطوة الرابعة: حدد أي الملفين يمكن حذفه
الملف الذي يمكن حذفه هو الذي يحقق الشروط التالية مجتمعة:
- **الشرط الأول:** لا يوجد أي `import` يشير إليه في أي ملف آخر بالمشروع.
- **الشرط الثاني:** الفئة الرئيسية داخله لا تُستدعى في أي مكان.
- **الشرط الثالث:** كل الدوال أو الفئات داخله موجودة بشكل مكافئ في الملف الآخر الذي سيبقى.
- **الشرط الرابع:** الملف الآخر (الذي سيبقى) أكثر اكتمالاً أو أحدث.
- **الشرط الخامس:** لا يوجد أي تعليق في المشروع يشير إلى أن هذا الملف ضروري.

إذا لم تتحقق كل الشروط الخمسة، لا تحذف الملف. أبلغ عنه فقط.

---

### الخطوة الخامسة: إذا تحققت الشروط، اسأل قبل الحذف
لا تحذف من تلقاء نفسك. أرسل استفساراً واضحاً بالصيغة التالية:

> "يوجد ملفان يبدو أنهما مكرران:
> · الملف الأول: [مسار الملف]
> · الملف الثاني: [مسار الملف]
> 
> نتيجة البحث:
> · عدد الاستخدامات للملف الأول: [رقم]
> · عدد الاستخدامات للملف الثاني: [رقم]
> · الملف المستخدم فعلياً: [اسم الملف]
> · الملف غير المستخدم: [اسم الملف]
> 
> تأكيدي أن حذف [اسم الملف غير المستخدم] لن يؤثر على التطبيق:
> · لا يوجد import يشير إليه في أي مكان
> · لا توجد أي دالة داخله تُستدعى
> · كل وظائفه موجودة في الملف الآخر
> · الملف الآخر أحدث وأكمل
> 
> السؤال: هل تسمح بحذف الملف غير المستخدم؟"

---

### الخطوة السادسة: انتظر الإجابة قبل الحذف
لا تحذف أي ملف حتى يُطلب منك الحذف صراحة.

---

### 📋 قائمة الملفات المرجعية المشتبه بها
- **ملفات دفع / مزامنة:** `SyncManager.kt` في الأدوات والمزامنة.
- **ملفات مساعدة:** `Helper.kt` و `Helpers.kt`.
- **ملفات إشعارات:** `NotificationChannels.kt` و `NotificationHelper.kt` و `ChatNotificationHelper.kt`.
- **ملفات نماذج:** `Category.kt` و `CategoryEntity.kt`.
- **مكتبات الخرائط في assets (ممنوع الحذف نهائياً):** `maplibre-gl.js`, `maplibre-gl.css`, `map.html`, `map3d.html`, `nav3d.html`, `MAPLIBRE_LICENSE.txt`.

---

### 🚨 القاعدة الذهبية
عند الشك، لا تحذف. أبلغ فقط. الإبلاغ أفضل من الحذف دائماً.

---

## 📌 توثيق البنية الحالية والملفات الخاصة

### 1️⃣ تحذير بشأن `SyncManager`:
يوجد ملفان بنفس الاسم في المشروع:
- `utils/SyncManager.kt` = مزامنة محلية (Room / SQLite Cache)
- `sync/SyncManager.kt` = مزامنة شبكية (Firestore Remote Sync)
هما ليسا مكررين بل مكملان لبعضهما. لا تحذف أياً منهما. الاسم المشابه كان نتيجة التسمية الأولية للتصميم الوظيفي.

### 2️⃣ تحذير بشأن مكتبات الخرائط:
الملفات التالية في مجلد `assets/` هي ملفات MapLibre GL ومحرك الخرائط التفاعلي:
- `maplibre-gl.js`, `maplibre-gl.css`, `MAPLIBRE_LICENSE.txt`
- `map.html`, `map3d.html`, `nav3d.html`
لا تحذفها مطلقاً. يعتمد عليها عرض الخرائط ثنائية وثلاثية الأبعاد والملاحة داخل التطبيق.

### 3️⃣ قسم ملفات الإشعارات (Notification Files):
المشروع يحتوي على ثلاثة ملفات إشعارات، كل واحد له دور واضح ومختلف:

- **الملف الأول: `utils/NotificationChannels.kt`**
  · الدور: إنشاء قنوات الإشعارات العامة الأساسية
  · الحالة: مؤقت، سيُدمج لاحقاً
  · لا تُعدّله الآن

- **الملف الثاني: `utils/NotificationHelper.kt`**
  · الدور: إشعارات الإدارة الحرجة والعادية
  · الحالة: حرج، يعتمد عليه FCMService.kt
  · ممنوع حذفه أو تعديله

- **الملف الثالث: `utils/ChatNotificationHelper.kt`**
  · الدور: إشعارات المحادثات والوسائط والطلبات العاجلة مع ميزات متقدمة
  · الحالة: حرج، يعتمد عليه FCMService.kt و NotificationScheduler.kt
  · ممنوع حذفه أو تعديله

قاعدة عامة: لا يُحذف أي ملف إشعارات إلا بعد نقل كل قنواته إلى ملف آخر والتأكد من أن MyApplication.kt يستدعي الملف الباقي فقط.

### 4️⃣ قسم توحيد الأنظمة المتوازية (المرحلة الثالثة):

- **القسم الأول — توحيد الأدوار:**
  ملف `UserRole.kt` هو المصدر الموحّد لكل الأدوار. يجب استخدامه في الكود الجديد بدلاً من النصوص. القيم النصية القديمة موجودة للتوافقية فقط.

- **القسم الثاني — توحيد حالات الحجز:**
  ملف `BookingStatusColors.kt` هو المصدر الموحّد لألوان ونصوص حالات الحجز. القيمة `ACCEPTED` هي المعتمدة، و `APPROVED` قديمة للتوافقية.

### 5️⃣ الديون التقنية المعروفة (Technical Debts):

- **قسم OrdersScreenLayout:**
  ملف `OrdersScreenLayout.kt` يحتوي على 500+ سطر في Composable واحد. الحالة: يعمل بشكل مستقر. القاعدة: ممنوع إضافة ميزات جديدة كبيرة إليه حتى يُقسَّم. الخطة المستقبلية: يُقسَّم إلى 5 ملفات (`OrdersScreenLayout`, `InstantRequestOrderCard`, `StoreOrderCard`, `OrderDeletionDialog`, `DeleteAllOrdersDialog`) قبل الإطلاق الرسمي.

- **قسم 4 شاشات القوائم:**
  شاشات `StoresScreen` و `RestaurantsScreen` و `MedicalCentersScreen` و `PropertiesScreen` تحتوي على منطق متشابه. الحالة: مستقرة. الخطة: تُوحَّد في ملف واحد بعد تقسيم `OrdersScreenLayout`.

- **قسم 3 نماذج التقييم:**
  يوجد ثلاثة نماذج تقييم في المشروع:
  · `MultiDimensionRatingDialog` (الأفضل والأشمل)
  · `ReviewInput` (مبسط)
  · `EnhancedReviewInput` (في `ProfileReviewCard.kt` مع صور)
  الحالة: مستقرة. الخطة: يُبقى على `MultiDimensionRatingDialog` ويُدمج الآخران.

- **قسم AdminPanelLayout:**
  تم تقسيم `AdminPanelLayout.kt` بنجاح ✅ (يحتوي حالياً على ~118 سطراً فقط كمنسّق رئيسي يوجّه إلى ملفات `AdminSection*` و`Admin*Panel`). القاعدة: الإبقاء عليه كمنسّق فقط وعدم إعادة تكديس الواجهات داخله.

- **قسم ملفات الإشعارات الثلاثة:**
  يوجد ثلاثة ملفات إشعارات:
  · `NotificationChannels.kt` (قنوات عامة)
  · `NotificationHelper.kt` (إشعارات الإدارة)
  · `ChatNotificationHelper.kt` (إشعارات المحادثات والطوارئ)
  الحالة: مستقرة وكلها مستخدمة. الخطة: دمجها في ملف واحد لاحقاً.

- **قسم ملفي SyncManager:**
  يوجد ملفان بنفس الاسم:
  · `utils/SyncManager.kt` (مزامنة محلية)
  · `sync/SyncManager.kt` (مزامنة شبكية)
  هما ليسا مكررين بل مكملان. ممنوع حذف أحدهما.

- **قسم مكتبات الخرائط:**
  ملفات `maplibre-gl.js`, `maplibre-gl.css`, `map.html`, `map3d.html`, `nav3d.html` في مجلد `assets/` هي ملفات محرك MapLibre GL المستخدم في الخرائط. ممنوع حذفها.

### 6️⃣ الحقول المهجورة في النماذج (Deprecated Fields):

- **قسم BookingEntity:**
  *الحقول المعتمدة:*
  · `customerName` (الاسم)
  · `customerPhone` (الهاتف)
  · `customerArea` (المنطقة)
  · `date` (التاريخ)
  · `time` (الوقت)
  
  *الحقول المهجورة (للتوافقية فقط):*
  · `fullName`, `clientName`, `userName`
  · `clientPhone`, `userPhone`
  · `fullAddress`, `clientAddress`
  · `dateString`, `timeString`

- **قسم ChatChannel:**
  *الحقول المعتمدة:*
  · `title`, `participantNames` (العنوان)
  · `targetPhone` (الهاتف)
  · `groupAvatarUrl`, `participantPhotos` (الصورة)
  
  *الحقول المهجورة:*
  · `providerName`, `clientName`, `targetName`, `userName`, `customerName`
  · `customerPhone`
  · `providerId`, `clientId`


### 7️⃣ الحمايات الزمنية لحالات التحميل (Load State Timeouts):

تمت إضافة حمايات زمنية (Timeouts) لحالات التحميل في:
- `BookingCalendarScreen` — 30 ثانية كحد أقصى لحالة الإرسال (`isSubmitting`) لتجنب بقاء الزر معطلاً للأبد في حال حدوث أي خطأ غير متوقع.
- `StatusViewModel.refreshData` — إعادة تشغيل وتحديث مراجع مستمعي قاعدة البيانات (Flow Stream collection) عند الضغط على زر "تحديث" لتجاوز أي تعليق أو تجمد للبيانات.
- `OrdersScreenLayout` — شاشة الطلبات لا تحتوي على حالة تحميل داخلية صريحة (تعتمد مباشرة على viewModel StateFlow)، ولذا تم الالتزام بالاستراتيجية الاحترازية بعدم التعديل العشوائي.

*القاعدة العامة:* أي حالة تحميل أو إرسال يجب أن يكون لها حد زمني لتجنب تعليق واجهات المستخدم.


### 8️⃣ قواعد تعديل الكود (Code Modification Rules):

قواعد صارمة لأي تعديل مستقبلي:
1. لا تعدّل `MyApplication.kt` أو `MainActivity.kt` دون مراجعة كاملة وتبرير هندسي واضح.
2. لا تحذف أي `try/catch` موجود في ملفات التهيئة الأساسية للمشروع.
3. لا تحذف أي حقل من أي نموذج بيانات قائم ومستخدم للتوافقية العكسية — أضف بدلاً من أن تحذف.
4. عند الشك أو عدم التيقن، أبلغ في التقرير ولا تقم بالحذف أو التعديل من تلقاء نفسك.
5. أي تعديل على ملفات التهيئة والربط للنظام يجب أن يخضع لاختبار وبناء فوري للتحقق من سلامة البناء (compile_applet).


### 9️⃣ نماذج التقييم الثلاثة

المشروع يحتوي على 3 نماذج تقييم، كل واحد له سياق مختلف:

**ReviewInput** (`ui/components/ReviewInput.kt`)
- الاستخدام: التقييم العام للخدمات (متاجر، مطاعم، عقارات، طبي)
- الميزات: نجوم إجمالية + تعليق
- الحالة: مستخدم بكثرة

**MultiDimensionRatingDialog** (`ui/dialogs/MultiDimensionRatingDialog.kt`)
- الاستخدام: التقييم المفصل للفنيين في الطلبات العاجلة
- الميزات: 4 أبعاد (جودة، سرعة، احترافية، سعر) + تعليق
- الحالة: مستخدم في شاشة واحدة

**EnhancedReviewInput** (`ui/screens/entities/ProfileReviewCard.kt`)
- الاستخدام: حالياً غير مستخدم
- الميزات: نجوم إجمالية + تعليق + صور
- الحالة: معرف للاستخدام المستقبلي

**قرار معماري:**
لا يتم توحيد النماذج الثلاثة لأنها تخدم سياقات مختلفة، والتوحيد سيضيف تعقيداً بدلاً من التبسيط.

**قاعدة:**
كل نموذج يبقى في مكانه. عند الحاجة لنموذج تقييم جديد، اختر الأنسب من الثلاثة بدلاً من إنشاء رابع.


### 🔟 الملفات الكبيرة والمقسّمة (Large & Refactored Files)

**ملفات تم تقسيمها / تقليصها بنجاح ✅ (تحديث 2026-12-24):**
- `AdminPanelLayout.kt` — **122 سطر** ✅ (منسّق رئيسي يوجّه إلى `AdminSection*` و `Admin*Panel` و `AdminPanelDialogs`)
- `ChatRepository.kt` — ~193 سطر ✅ (مفوّض عبر `ChatChannelDelegate` و `ChatMessageDelegate`)
- `OwnerBackdoorPanelLayout.kt` — ~246 سطر ✅ (مقسّم إلى `OwnerBackdoor*Section` و `OwnerBackdoorStateHolder`)
- `SettingsViewModel.kt` — ~342 سطر ✅ (مفوّض عبر delegates)
- `AdminViewModel.kt` — **858 سطر** ✅ (مقلّص ومفوّض عبر Delegates)
- `MainViewModel.kt` — ~847 سطر ✅ (مفوّض عبر Delegates)
- `MainActivity.kt` — **735 سطر** ⚠️ (ملف تهيئة — يُترك مستقراً دون إضافات عشوائية)
- **الدفعة الآمنة 1 (`>=500`: 86 → 83):** `AppThemesCatalog.kt` (158) + `Part1` (274) + `Part2` (274)، `ServicesBrowserComponents.kt` (234) + `ServicesFilterBottomSheet.kt` (312) + `ServicesCategoryChips.kt` (306)، `FavoritesScreenLayout.kt` (492) + `FavoriteItemCards.kt` (224).
- **الدفعة الآمنة 2 (`>=500`: 83 → 79، `>=800`: 17 → 15):** `ProductAttachmentsSection.kt` (472) + `SpecialOffersSection.kt` (402)، `StoreCustomerCartModals.kt` (410) + `StoreProductItemCard.kt` (271)، `AdminSectionBackupAndDataClean.kt` (458) + `AdminSectionDataClean.kt` (246)، `ChatBubbleItem.kt` (406) + `ChatBubbleMediaContent.kt` (416) + `ChatBubbleOverlays.kt` (215).
- **الدفعة الآمنة 3 (`>=500`: 79 → 75):** `BookingCardItem.kt` (343) + `BookingCardActions.kt` (356)، `ProfileTabContent.kt` (279) + `ProfileTabBusinessAndMedical.kt` (305) + `ProfileTabPropertyAndJob.kt` (232)، `StoreCreateEditDialog.kt` (488) + `StoreCreateEditMediaAndCategories.kt` (207)، `AdminPaymentPanel.kt` (443) + `AdminPaymentDialogs.kt` (311).
- **الدفعة الآمنة 4 (`>=500`: 75 → 71):** `AdminStoresPropertiesPanel.kt` (478) + `AdminStoresPropertiesDialogs.kt` (176)، `MapScreenDialogsHost.kt` (282) + `MapScreenSosAndDownloadDialogs.kt` (220) + `MapScreenDestinationPickerDialog.kt` (229)، `AdminOperationsAndBookingDialogs.kt` (420) + `AdminBookingRedirectDialog.kt` (195)، `MedicalCentersScreen.kt` (278) + `MedicalCenterCard.kt` (345).

**الملخص الحالي (`app/src/main/java` — تحديث 2026-12-29):** **777** ملف Kotlin (**188,119 سطر**) | `>=500`: **11** | `>=800`: **6** | `>=1000`: **0**.
- **الدفعة الآمنة الأخيرة (2026-12-29):** تقسيم آمن مع عزل التوابع إلى ملفات `< 500` سطر:
  - `RealValhallaNavigator.kt` (`1045 → 640`) + `ValhallaPlaceSearchHelper.kt` (`455`)
  - `ValhallaTileDownloader.kt` (`881 → 477`) + `ValhallaConfigBuilder.kt` (`462`)
  - `OfflineTileInterceptor.kt` (`824 → 456`) + `OfflineTileFallbackHelper.kt` (`456`)
  دون المساس بأي ملف محمي بعقود `verify_contracts.mjs` أو عالي المخاطر.

**الملفات `>= 500` سطر المتبقية حالياً (11 ملفاً يُمنع تضخيمها أو لمسها عشوائياً):**
1. `NavigationScreen.kt` — 993 سطر
2. `MapScreenContent.kt` — 981 سطر
3. `UnifiedRegistrationForm.kt` — 896 سطر (ملف محمي بعقود `verify_contracts.mjs`)
4. `AdminRequestsPanel.kt` — 896 سطر (ملف محمي بعقود `verify_contracts.mjs`)
5. `MapLibreMapView.kt` — 886 سطر
6. `AdminViewModel.kt` — 859 سطر
7. `MainActivity.kt` — 768 سطر
8. `SettingsPasswordRecoveryAndCleanupDelegate.kt` — 720 سطر (ملف محمي بعقود `verify_contracts.mjs`)
9. `RealValhallaNavigator.kt` — 640 سطر (القلب الأصلي للملاحة وـ mutex)
10. `SecurityCryptoUtils.kt` — 599 سطر
11. `MainViewModel.kt` — 502 سطر

**القاعدة:**
- هذه الملفات **ممنوع أن تنمو أكثر**.
- أي ميزة جديدة كبيرة يجب أن تكون في ملف منفصل.
- يُحظر إنشاء ملفات عملاقة جديدة (الحد المستهدف < 500 سطر للملف).


### 1️⃣1️⃣ أفضل الممارسات (Best Practices)

عند إضافة أي ميزة جديدة:

**القواعد الإلزامية:**

1. **لا تُضف كوداً جديداً إلى `AdminPanelLayout.kt`** — أنشئ ملفاً فرعياً منفصلاً.

2. **لا تُضف كوداً جديداً إلى `OrdersScreenLayout.kt`** — انتظر تقسيمه.

3. **استخدم `UserRole` من `data/models/UserRole.kt`** بدلاً من النصوص.

4. **استخدم `BookingStatusColors` من `ui/theme/BookingStatusColors.kt`** بدلاً من منطق الألوان المكرر.

5. **استخدم `AppPreferenceHelper.normalizePhoneNumber`** لأي مقارنة أرقام هواتف.

6. **عند إضافة نموذج بيانات جديد:**
   - أضف `@Keep` annotation
   - اجعل كل الحقول بـ قيمة افتراضية
   - لا تعدّل ترتيب الحقول في نماذج موجودة

7. **عند تعديل نموذج بيانات موجود:**
   - أضف حقولاً في النهاية فقط
   - لا تحذف أي حقل (استخدم تعليق "مهجور" بدلاً)
   - اختبر بناء المشروع فوراً

8. **عند إضافة ملف UI جديد:**
   - لا تخلط منطق الأعمال مع العرض
   - استخدم ViewModel للحالة
   - استخدم `StateFlow` وليس `LiveData`

9. **عند إضافة دالة Repository:**
   - أضف دالة جديدة بدلاً من تعديل القديمة
   - استخدم `Result` أو `AppResult` للعودة
   - وثّق السلوك

10. **قبل أي commit:**
    - تأكد من نجاح البناء
    - تأكد من فتح التطبيق
    - اختبر الشاشة المعدّلة


### 1️⃣3️⃣ الملفات ذات الأسماء المتشابهة

المشروع يحتوي على عدة ملفات بأسماء متشابهة، لكنها مختلفة تماماً:

**VoiceManager مقابل AgoraVoiceManager:**
- `com.example.VoiceManager` (84 سطر) — TTS + Speech Recognition محلي
- `com.example.utils.AgoraVoiceManager` (230 سطر) — VoIP حقيقي عبر Agora SDK
- **هما مختلفان تماماً — لا تحذف أحدهما**

**SyncManager المزدوج:**
- `utils.SyncManager` — مزامنة محلية
- `sync.SyncManager` — مزامنة شبكية
- **مكملان لبعضهما — لا تحذف أحدهما**

**NotificationHelper مقابل ChatNotificationHelper:**
- `utils.NotificationHelper` — إشعارات الإدارة العامة
- `utils.ChatNotificationHelper` — إشعارات المحادثات والطوارئ
- **يخدمان مسارات مختلفة — لا تحذف أحدهما**


### 1️⃣4️⃣ حالة اختبارات الوحدة والتحقق متعدد الطبقات

**الوضع الحالي (تحديث 2026-12-29):**
- يوجد **72** ملف اختبار `*Test.kt` (إجمالي **76** ملف Kotlin في `app/src/test/`، **456** اختباراً ناجحاً عبر **78** ملف `TEST-*.xml`) تغطي الوحدات الحرجة، الأمان، Room، Compose/Robolectric، والـ ViewModels.
- مساعدة الاختبارات جاهزة في `app/src/test/java/com/example/utils/` (`CoroutineTestRule`, `TestMockFactory`).
- طبقات التحقق الإضافية (مفعّلة في `.github/workflows/verify_before_apk.yml`):
  - **العقود بين الطبقات:** `npm run test:contracts` (`9/9` ناجح).
  - **اختبارات خادم Appwrite:** `npm run test:appwrite` (`11/11` ناجح).
  - **اختبارات أمان Cloud Functions:** `npm run test:functions` (`8/8` ناجح).
  - **اختبارات قواعد Firestore على المحاكي الفعلي:** `npm run test:rules` (`30/30` ناجح).

**الخطة الكاملة:** راجع `TESTING_PLAN.md` و `TESTING_GUIDE.md` في جذر المشروع.

**المكتبات المعتمدة في الاختبارات:**
- MockK & Robolectric & Compose Test
- Turbine & kotlinx-coroutines-test
- `@firebase/rules-unit-testing` & Node built-in test runner

**الأولويات:**
- عالية: BookingRepository, ChatRepository, WalletManager، وقواعد Firestore
- متوسطة: ValidatePhoneUseCase, BookingStateMachine, ChatCryptoManager
- منخفضة: بقية الفئات

**قاعدة:**
- لا نسخة نهائية بدون تمرير طبقات التحقق الثلاث واختبارات الوحدة الأساسية على الأقل.




