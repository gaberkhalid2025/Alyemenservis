# 🛠️ دليل المطور (Developer Architecture & Guidelines)

## 📁 هيكلية المشروع (Project Architecture)

المشروع مبني وفق معمارية **MVVM + Clean Architecture** النظيفة في نظام Android:

```
com.example/
├── data/                       # نماذج البيانات وكيانات Room
│   ├── ProviderEntity.kt
│   ├── StoreEntity.kt
│   ├── PropertyEntity.kt
│   ├── BookingEntity.kt
│   ├── NotificationEntity.kt
│   ├── ChatMessageEntity.kt
│   └── AdminSettingsEntity.kt
├── ui/
│   ├── MainViewModel.kt        # إدارة الحالة المركزية
│   ├── screens/
│   │   ├── assistant/          # المساعد الذكي والصوتي
│   │   ├── map/                # خريطة MapLibre GL 2D/3D والتحديد الجغرافي والملاحة
│   │   ├── chat/               # المحادثات الفورية والوسائط
│   │   ├── dashboard/          # لوحات تحكم مزودي الخدمات
│   │   ├── notifications/      # مركز الإشعارات
│   │   └── home/               # الشاشة الرئيسية والتصنيفات
│   └── theme/                  # ثيمات التطبيق والألوان
└── util/
    ├── AiAssistantEngine.kt    # محرك الذكاء الاصطناعي واللهجة اليمنية
    ├── VoiceManager.kt         # محرك النطق والتعرف الصوتي
    ├── RealValhallaNavigator.kt # محرك الملاحة والاتجاهات وإحداثيات المحافظات
    └── BookingNotificationManager.kt
```

---

## ⚡ قواعد البناء والأداء
- **توفير البيانات**: تم ضبط التخزين المؤقت المحلي (Local Cache First) للتقليل من استهلاك حزم الإنترنت.
- **التوافق**: الحد الأدنى لإصدار أندرويد SDK 24+ مع دعم كامل لـ Android 14 و Android 15.
- **الخرائط**: تعتمد على MapLibre GL JS و OpenStreetMap و Valhalla دون أي تكاليف اشتراك أو قيود Google Maps API.
- **الصوت**: يعتمد على محرك TextToSpeech ومسجل Android SpeechRecognizer المدمج بالنظام لضمان الاستجابة السريعة دون اتصال.
