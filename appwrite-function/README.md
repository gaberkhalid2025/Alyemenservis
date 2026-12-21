# دالة Appwrite المجانية لتطبيق خدمات اليمن

دالة Node.js بدون أي مكتبات خارجية (صفر اعتماديات — بناء فوري خلال ثانيتين) تعمل **بجانب** Firebase Spark وCloudflare Worker:

- `GET  /health` — فحص الحالة (يعرض فقط `true/false` ولا يُظهر أي مفتاح).
- `POST /auth` — إصدار توقيع مؤقت للرفع المباشر إلى ImageKit.
- `POST /upload` — رفع صورة احتياطي عبر الخادم (JSON Base64، حد 500KB، رفض ملفات الهوية KYC).
- `DELETE /delete` — حذف صورة للمالك أو الأدمن فقط.
- `POST /wallet/verify-payment` — اعتماد/رفض دفعة للمشرف/الأدمن فقط مع منع التكرار وتسجيل سجل تدقيق (`audit_logs`) وشحن المحفظة ذرياً.
- `POST /orders/accept-offer` — قبول عرض سعر واحد فقط لكل طلب فوري باستخدام السعر المخزّن على الخادم ومنع قبول عرضين بنفس اللحظة.
- `POST /admin/set-role` — تعيين صلاحيات المستخدمين (Custom Claims في Firebase Auth + سجل تدقيق) للمالك فقط.

## متغيرات البيئة (Environment Variables داخل Appwrite)
- `IMAGEKIT_PRIVATE_KEY` (مطلوب لرفع الصور — اجعله Secret)
- `IMAGEKIT_PUBLIC_KEY` (مطلوب لـ `/auth`)
- `IMAGEKIT_URL_ENDPOINT` (افتراضي: `https://ik.imagekit.io/alyemenservices`)
- `FIREBASE_WEB_API_KEY` (مطلوب للتحقق من جلسات المستخدمين)
- `ADMIN_EMAILS` (قائمة إيميلات المالك/الأدمن مفصولة بفاصلة)
- `FIREBASE_SERVICE_ACCOUNT_JSON` (مطلوب فقط للعمليات الحساسة الثلاث: الدفع، قبول العرض، الصلاحيات — اجعله Secret)
