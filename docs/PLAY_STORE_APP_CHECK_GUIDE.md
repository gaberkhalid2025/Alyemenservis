# دليل توثيق App Check والمراقبة والإطلاق الرسمي (Google Play Store)

> ملاحظة: هذا المشروع يعمل بالكامل ضمن باقة **Firebase Spark Free** دون الحاجة لترقية Blaze. الدفع الإلكتروني والمكالمات الصوتية (Agora) موقوفان افتراضياً ومتحكم فيهما من لوحة الإدارة.

---

## 1. تفعيل وتوثيق Firebase App Check (Play Integrity)

التطبيق مهيأ مسبقاً برمجياً في `MyApplication.kt` (و`MainActivity.kt` كطبقة احتياطية):
- نسخ **Debug**: تستخدم `DebugAppCheckProviderFactory` تلقائياً.
- نسخ **Release**: تستخدم `PlayIntegrityAppCheckProviderFactory` تلقائياً.

### خطوات التفعيل اليدوية قبل الإطلاق:
1. استخرج بصمتي التوقيع النهائي من مفتاح الإصدار الخاص بك (على جهازك المحلي فقط):
   ```bash
   keytool -list -v -keystore my-release-key.jks -alias <YOUR_ALIAS>
   ```
   *(انسخ `SHA-1` و `SHA-256`.)*
2. افتح **Firebase Console → Project Settings → Your apps → Android (`com.alyemenservices`)** وأضف `SHA-1` و `SHA-256`.
   - وإذا فعّلت **Play App Signing** في Google Play Console، أضف أيضاً `SHA-1` و `SHA-256` الخاصة بـ *App signing key certificate* من قسم **Setup → App signing**.
3. افتح **Firebase Console → App Check → Apps → `com.alyemenservices`**:
   - اختر **Play Integrity**.
   - اربطها بتطبيق Google Play عند نشر أول نسخة **Closed Testing**.
   - اضغط **Save**.
4. ابدأ بوضع **Monitoring (المراقبة)** لمدة 3–7 أيام لمراقبة نسبة الطلبات الموثّقة (`Verified requests`)، وبعد التأكد من استقرار النسبة فعّل **Enforcement (الإلزام)** لخدمة **Cloud Firestore**.
5. قيّد مفتاح `FIREBASE_API_KEY` في **Google Cloud Console → APIs & Services → Credentials** بحيث يقبل فقط:
   - **Android apps**: اسم الحزمة `com.alyemenservices` + بصمة `SHA-1`.
   - واجهات API المطلوبة فعلياً فقط.

---

## 2. المراقبة وتشخيص الأعطال (Crashlytics & Analytics)

المكتبات مفعّلة في `app/build.gradle.kts` (`firebase-crashlytics` و`firebase-analytics`):
1. افتح **Firebase Console → Crashlytics** بعد رفع أول نسخة **Internal / Closed Testing** لتأكيد وصول تقارير الأعطال غير القاتلة (`non-fatal`) والقاتلة.
2. افتح **Google Play Console → Android vitals** لمتابعة:
   - معدل الأعطال (الهدف: `< 1.09%`)
   - معدل التجمّد `ANR` (الهدف: `< 0.47%`)
3. لا تفعّل أي إظهار لتتبع الأخطاء الخام للمستخدم النهائي في نسخ الإصدار (تم تعطيلها بالفعل في `CrashReportDialog`).

---

## 3. قائمة Google Play Console النهائية

1. **استضافة سياسة الخصوصية وحذف الحساب:**
   - انشر ملف `public/privacy-policy.html` على رابط **HTTPS** عام (GitHub Pages أو Cloudflare Pages مجاناً) وأدخله في **Policy → App content → Privacy policy**.
2. **نموذج أمان البيانات (Data Safety):**
   - صرّح بجمع البيانات الأساسية للحساب والطلبات والحجز والموقع (عند استخدام الخرائط والملاحة) مع إمكانية حذف الحساب والبيانات من داخل التطبيق.
   - وضح أن المحادثات مشفرة بـ **AES-256-GCM** متماثل للقنوات والتخزين.
3. **تصريح خدمات الخلفية:**
   - أرفق وصفاً واضحاً لاستخدام `FOREGROUND_SERVICE_DATA_SYNC` عند تحميل الخرائط أوفلاين / مزامنة البيانات.
4. **بناء AAB موقّع تلقائياً عبر GitHub Secrets (ممنوع مشاركة كلمات المرور في الدردشة):**
   - أضف هذه الأسرار الأربعة في **GitHub → Settings → Secrets and variables → Actions**:
     - `KEYSTORE_BASE64`
     - `RELEASE_KEY_ALIAS`
     - `RELEASE_KEYSTORE_PASSWORD`
     - `RELEASE_KEY_PASSWORD`
   - شغّل `Build Release APK & AAB (Manual)` (`build_apk.yml`) مع تفعيل `require_release_signing = true` للحصول على `app-aab` موقّع رسمياً وجاهز للرفع.
5. **الاختبار المغلق (Closed Testing):**
   - ارفع الـ `AAB` إلى **Closed Testing** واختبره ميدانياً على أكثر من هاتف (بما فيها أحجام خطوط كبيرة ونسخة Release حقيقية مع App Check Monitoring).

---

## 4. ملاحظة أمنية مهمة بخصوص التوقيع

- **لا تكتب أبداً** اسم المفتاح أو كلمة مرور `keystore` أو محتوى `.jks` في الدردشة أو داخل المستودع.
- إنشاء المفتاح وتحويله إلى Base64 يتم **محلياً على جهازك فقط**، ثم تُضاف القيم مباشرة داخل **GitHub Repository Secrets**.
