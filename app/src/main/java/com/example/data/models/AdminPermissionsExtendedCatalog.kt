package com.example.data.models

internal fun MutableList<AdminPermissionItem>.addExtendedPermissions() {
    // 32. الأيقونات الذهبية والخطوط (GOLDEN_ICONS) - 14 صلاحية
    addPermissionGroup(
        PermissionCategory.GOLDEN_ICONS,
        PermissionLevel.BASIC,
        listOf(
            "ICON_STYLE_SELECT" to ("اختيار نمط الأيقونات" to "اختيار النمط (ذهبي ثلاثي الأبعاد 3D، معدني فاخر، خطي)"),
            "ICON_SIZE_SELECT" to ("تحديد حجم أيقونات التنقل" to "تعديل مقاس وحجم أيقونات أشرطة التنقل بالـ DP"),
            "ICON_FONT_SCALE" to ("تحديد مقياس حجم الخط العام" to "تعديل مقياس وضبط حجم الخطوط في التطبيق"),
            "ICON_SET_HOME" to ("تخصيص أيقونة تبويب الرئيسية" to "تغيير وتعيين الرمز الخاص بالصفحة الرئيسية"),
            "ICON_SET_MAPS" to ("تخصيص أيقونة تبويب الخرائط" to "تغيير وتعيين رمز شاشة الخرائط"),
            "ICON_SET_JOIN" to ("تخصيص أيقونة تبويب الانضمام" to "تغيير وتعيين رمز شاشة طلبات الانضمام"),
            "ICON_SET_NOTIF" to ("تخصيص أيقونة تبويب الإشعارات" to "تغيير وتعيين رمز شاشة الإشعارات"),
            "ICON_SET_CHATS" to ("تخصيص أيقونة تبويب المحادثات" to "تغيير وتعيين رمز شاشة المحادثات"),
            "ICON_SET_INFO" to ("تخصيص أيقونة عن التطبيق" to "تغيير وتعيين رمز صفحة عن التطبيق والدعم"),
            "ICON_SET_BOOKINGS" to ("تخصيص أيقونة تبويب الحجوزات" to "تغيير وتعيين رمز شاشة الحجوزات والطلبات"),
            "ICON_SET_LANG" to ("تخصيص أيقونة تبديل اللغة" to "تغيير وتعيين رمز زر تغيير لغة التطبيق"),
            "ICON_SET_ADMIN" to ("تخصيص أيقونة لوحة الإدارة" to "تغيير وتعيين رمز زر الدخول للوحة التحكم"),
            "ICON_SAVE_SYNC" to ("حفظ ومزامنة الأيقونات" to "حفظ وتثبيت وتطبيق مظهر الأيقونات فورياً"),
            "ICON_RESET_DEFAULT" to ("استعادة الأيقونات الافتراضية" to "إعادة ضبط جميع الأيقونات إلى المظهر الافتراضي")
        )
    )

    // 33. الدردشات المتقدمة (ADVANCED_CHAT) - 4 صلاحيات
    addPermissionGroup(
        PermissionCategory.ADVANCED_CHAT,
        PermissionLevel.ADVANCED,
        listOf(
            "ADCHAT_ROUTING" to ("تحديد نمط توجيه المحادثات المتقدم" to "تحديد آلية توجيه الشات (مباشر، للأدمن، للأدمن والمشرفين)"),
            "ADCHAT_IDENTITY" to ("تحديد طريقة عرض هوية أطراف الشات" to "تحديد ظهور الهوية (الاسم + الرقم، الاسم فقط، الرقم فقط)"),
            "ADCHAT_MEDIA_RULES" to ("تفعيل/تعطيل وسائط الشات المتقدمة" to "التحكم في قيود إرسال الصور والفيديوهات والرسائل الصوتية"),
            "ADCHAT_SYNC_SERVER" to ("حفظ ومزامنة إعدادات الدردشة" to "مزامنة إعدادات وسياسات الدردشة المتقدمة سحابياً")
        )
    )

    // 34. تخصيص البطاقات (CARD_CUSTOMIZER) - 5 صلاحيات
    addPermissionGroup(
        PermissionCategory.CARD_CUSTOMIZER,
        PermissionLevel.BASIC,
        listOf(
            "CARD_SELECT_SECTION" to ("اختيار القسم المستهدف للتخصيص" to "تحديد القسم المطلوب تعديل شكل بطاقاته"),
            "CARD_SET_SHAPE" to ("تحديد شكل وزوايا البطاقة" to "اختيار الشكل (زوايا دائرية، كبسولة، مربع حاد)"),
            "CARD_SET_SIZE" to ("تحديد حجم وكثافة عناصر البطاقة" to "اختيار الكثافة (مضغوط، عادي، كبير بارز)"),
            "CARD_TOGGLE_ACTION_BTNS" to ("تفعيل/تعطيل أزرار التفاعل" to "التحكم في ظهور (واتساب، اتصال، خريطة، حجز)"),
            "CARD_SAVE_SYNC" to ("حفظ ومزامنة تخصيص البطاقات" to "حفظ وتطبيق شكل البطاقات فورياً لجميع الأجهزة")
        )
    )

    // 35. إنشاء الأقسام الجديدة (NEW_SECTION_CREATOR) - 10 صلاحيات
    addPermissionGroup(
        PermissionCategory.NEW_SECTION_CREATOR,
        PermissionLevel.ADVANCED,
        listOf(
            "SEC_CREATE_NEW" to ("إنشاء قسم جديد بالكامل" to "إضافة قسم جديد (توصيل، محفظة، خدمي) للمنظومة"),
            "SEC_SET_NAME" to ("تحديد اسم القسم الجديد" to "كتابة الاسم الرسمي للقسم الجديد"),
            "SEC_SET_TYPE" to ("تحديد طبيعة وتصنيف القسم" to "تحديد نوع القسم (توصيل، محفظة رقمية، خدمي عام)"),
            "SEC_SET_ICON" to ("تحديد أيقونة القسم الجديد" to "اختيار أيقونة أو إيموجي معبر للقسم الجديد"),
            "SEC_LINK_MAP" to ("ربط القسم بشاشة الخرائط" to "تمكين إظهار منسوبي ومواقع القسم على الخريطة"),
            "SEC_LINK_ORDERS" to ("ربط القسم بشاشة الطلبات" to "تمكين استقبال وتتبع طلبات القسم في صفحة طلباتي"),
            "SEC_LINK_PAYMENT" to ("ربط القسم بأنظمة الدفع والمحافظ" to "تمكين التحويلات والدفع المالي المباشر للقسم"),
            "SEC_ENABLE_NOTIF" to ("تمكين إشعارات التنبيه للقسم" to "تفعيل إرسال واستقبال التنبيهات المباشرة للقسم"),
            "SEC_ENABLE_BOOKINGS" to ("تمكين نظام الحجوزات للقسم" to "تفعيل ميزة الحجز المسبق لخدمات القسم الجديد"),
            "SEC_LAUNCH_SYNC" to ("إنشاء وتفعيل القسم فورياً" to "إطلاق القسم الجديد وتوفيره في التطبيق مباشرة")
        )
    )

    // 36. استمارات التسجيل والشروط (REG_FORMS_MANAGER) - 4 صلاحيات
    addPermissionGroup(
        PermissionCategory.REG_FORMS_MANAGER,
        PermissionLevel.ADVANCED,
        listOf(
            "FORM_SELECT_SECTION" to ("اختيار القسم المستهدف للاستمارة" to "تحديد القسم المطلوب تعديل استمارة تسجيله"),
            "FORM_ADD_CUSTOM_FIELD" to ("إضافة حقل جديد للاستمارة" to "إضافة حقل مخصص (نص، هاتف، صورة، قائمة)"),
            "FORM_TERMS_EDIT" to ("تعديل وإدارة شروط الانضمام" to "إضافة وتعديل وحذف شروط وقوانين التسجيل بالقسم"),
            "FORM_SAVE_SYNC" to ("حفظ ومزامنة استمارات التسجيل" to "حفظ وتطبيق نموذج الاستمارة والشروط فورياً")
        )
    )

    // 37. الصلاحيات والأدوار (ROLES_PERMISSIONS) - 6 صلاحيات
    addPermissionGroup(
        PermissionCategory.ROLES_PERMISSIONS,
        PermissionLevel.SENSITIVE,
        listOf(
            "ROLE_VIEW_ALL" to ("عرض جميع الأدوار والمصفوفة" to "مشاهدة جميع الأدوار والصلاحيات في المنظومة"),
            "ROLE_ASSIGN_USER" to ("تعيين صلاحية لمستخدم أو مشرف" to "منح أو سحب صلاحيات محددة من أي حساب"),
            "ROLE_CHANGE_USER_ROLE" to ("تغيير دور مستخدم" to "ترقية أو تعديل مسمى ودور أي مستخدم"),
            "ROLE_VIEW_ROLE_PERMS" to ("عرض صلاحيات دور معين" to "مشاهدة حزمة الصلاحيات الممنوحة لدور معين"),
            "ROLE_ADD_CUSTOM_ROLE" to ("إضافة دور مخصص جديد" to "إنشاء دور إداري جديد بحزمة صلاحيات مخصصة"),
            "ROLE_SAVE_MATRIX_SYNC" to ("حفظ ومزامنة مصفوفة الصلاحيات" to "حفظ وتطبيق مصفوفة الصلاحيات الشاملة في Firestore")
        )
    )

    // 38. التحكم بشاشة الخرائط (MAP_CONTROLS) - 28 صلاحية
    addPermissionGroup(
        PermissionCategory.MAP_CONTROLS,
        PermissionLevel.ADVANCED,
        listOf(
            "MAP_SHOW_ALL" to ("إظهار الخريطة للجميع" to "عرض شاشة الخرائط لكافة المستخدمين والزوار"),
            "MAP_HIDE_ALL" to ("إخفاء الخريطة عن الجميع" to "إخفاء شاشة وميزة الخرائط بالكامل في التطبيق"),
            "MAP_SHOW_USERS_ONLY" to ("إظهار الخريطة للمستخدمين فقط" to "حصر استخدام الخرائط على العملاء المسجلين فقط"),
            "MAP_HIDE_PROVIDERS" to ("إخفاء الخريطة عن الفنيين" to "منع الفنيين من رؤية شاشة ومواقع الخريطة"),
            "MAP_HIDE_STORES" to ("إخفاء الخريطة عن المحلات" to "منع أصحاب المتاجر من رؤية شاشة الخريطة"),
            "MAP_HIDE_REST" to ("إخفاء الخريطة عن المطاعم" to "منع المطاعم من استعراض مواقع الخريطة"),
            "MAP_HIDE_MED" to ("إخفاء الخريطة عن المراكز الطبية" to "منع المراكز الطبية من رؤية الخريطة"),
            "MAP_HIDE_PROP" to ("إخفاء الخريطة عن العقارات" to "منع معلني العقارات من استعراض الخريطة"),
            "MAP_SYSTEM_ALL" to ("تغيير نظام ومزود الخريطة للجميع" to "تغيير مزود الخرائط العام لكافة المستخدمين"),
            "MAP_SYSTEM_USERS" to ("تغيير نظام الخريطة للمستخدمين" to "تحديد مزود خريطة مخصص للعملاء فقط"),
            "MAP_SYSTEM_PROVIDERS" to ("تغيير نظام الخريطة للفنيين" to "تحديد مزود خريطة مخصص للمهنيين"),
            "MAP_SELECT_ENGINE" to ("تحديد محرك الخرائط" to "اختيار المحرك (MapLibre، شوارع OSM/Mapbox، الأقمار الصناعية، Valhalla)"),
            "MAP_LINK_SECTION" to ("ربط الخريطة بقسم محدد" to "عرض فنيي ومنشآت قسم معين فقط على الخريطة"),
            "MAP_LINK_PROVIDER" to ("ربط الخريطة بفني محدد" to "إظهار وتتبع موقع فني معين على الخريطة"),
            "MAP_LINK_STORE" to ("ربط الخريطة بمحل محدد" to "إظهار موقع محل تجاري معين على الخريطة"),
            "MAP_LINK_REST" to ("ربط الخريطة بمطعم محدد" to "إظهار موقع مطعم معين على الخريطة"),
            "MAP_LINK_MED" to ("ربط الخريطة بمركز طبي محدد" to "إظهار موقع عيادة أو مركز طبي على الخريطة"),
            "MAP_LINK_PROP" to ("ربط الخريطة بعقار محدد" to "إظهار موقع أرض أو عقار معين على الخريطة"),
            "MAP_UNLINK_SECTION" to ("إلغاء ربط الخريطة بقسم" to "إلغاء ربط الخريطة وتصفية القسم"),
            "MAP_REMOVE_PROVIDER" to ("إزالة فني من الخريطة" to "إخفاء موقع فني معين من الخريطة"),
            "MAP_REMOVE_STORE" to ("إزالة محل من الخريطة" to "إخفاء موقع محل معين من الخريطة"),
            "MAP_REMOVE_REST" to ("إزالة مطعم من الخريطة" to "إخفاء موقع مطعم معين من الخريطة"),
            "MAP_REMOVE_MED" to ("إزالة مركز طبي من الخريطة" to "إخفاء موقع مركز طبي من الخريطة"),
            "MAP_REMOVE_PROP" to ("إزالة عقار من الخريطة" to "إخفاء موقع عقار معين من الخريطة"),
            "MAP_REMOVE_SECTION_ALL" to ("إزالة جميع فنيي قسم من الخريطة" to "إخفاء جميع منسوبي قسم معين من الخريطة"),
            "MAP_REMOVE_STORES_ALL" to ("إزالة جميع المحلات من الخريطة" to "إخفاء جميع المحلات التجارية من الخريطة"),
            "MAP_REMOVE_REST_ALL" to ("إزالة جميع المطاعم من الخريطة" to "إخفاء جميع المطاعم والكافيهات من الخريطة"),
            "MAP_REMOVE_MED_ALL" to ("إزالة جميع المراكز الطبية من الخريطة" to "إخفاء جميع المراكز الطبية من الخريطة")
        )
    )

    // 39. المساعد الذكي وقاموس الصيانة (AI_ASSISTANT_PANEL) - 5 صلاحيات
    addPermissionGroup(
        PermissionCategory.AI_ASSISTANT_PANEL,
        PermissionLevel.MEDIUM,
        listOf(
            "AI_PANEL_VIEW" to ("عرض لوحة المساعد الذكي" to "الاطلاع على إعدادات وإحصائيات المساعد الذكي"),
            "AI_GUIDES_MANAGE" to ("إدارة أدلة الأعطال والصيانة" to "إضافة وتعديل أدلة الصيانة واللهجات اليمنية"),
            "AI_FAQ_MANAGE" to ("إدارة الأسئلة الشائعة" to "تحديث ردود المساعد الفورية للأسئلة الشائعة"),
            "AI_TTS_TOGGLE" to ("التحكم بالنطق الصوتي للمساعد" to "تفعيل أو تعطيل ميزة قراءة ردود المساعد صوتياً"),
            "AI_SYNC_CLOUD" to ("مزامنة أدلة المساعد سحابياً" to "مزامنة قاموس الصيانة مع Firestore ضمن الحدود الآمنة")
        )
    )

    // 40. بوابات الدفع والاشتراكات (ADMIN_PAYMENT_PANEL) - 6 صلاحيات
    addPermissionGroup(
        PermissionCategory.ADMIN_PAYMENT_PANEL,
        PermissionLevel.SENSITIVE,
        listOf(
            "ADMPAY_VIEW" to ("عرض إعدادات البوابات المالية" to "مشاهدة حالة بوابات الدفع واشتراكات المنشآت"),
            "ADMPAY_GATEWAYS_CONFIG" to ("ضبط إعدادات بوابات الدفع" to "تهيئة وتفعيل بوابات الدفع المعتمدة"),
            "ADMPAY_WALLET_FREEZE" to ("تجميد وفك تجميد المحافظ" to "التحكم في حالة المحافظ الإلكترونية سحابياً"),
            "ADMPAY_TOPUPS_APPROVE" to ("اعتماد ورفض طلبات الشحن" to "مراجعة طلبات شحن الرصيد وتنفيذ الاعتماد"),
            "ADMPAY_SUBSCRIPTIONS" to ("إدارة باقات الاشتراكات" to "التحكم في رسوم الاشتراكات والباقات الشهرية"),
            "ADMPAY_COMMISSION" to ("تعديل نسبة عمولة المنصة" to "ضبط نسبة العمولة المطبقة على العمليات")
        )
    )

    // 41. إدارة المكالمات الصوتية (VOICE_CALLS_PANEL) - 4 صلاحيات
    addPermissionGroup(
        PermissionCategory.VOICE_CALLS_PANEL,
        PermissionLevel.ADVANCED,
        listOf(
            "VOICE_PANEL_VIEW" to ("عرض إعدادات المكالمات الصوتية" to "مشاهدة حالة خدمة المكالمات وسجلات التشغيل"),
            "VOICE_TOGGLE_SERVICE" to ("تفعيل/تعطيل المكالمات الصوتية" to "تشغيل أو إيقاف المكالمات الصوتية داخل التطبيق"),
            "VOICE_DURATION_LIMIT" to ("ضبط الحد الأقصى للمكالمة" to "تحديد المدة القصوى المسموحة للمكالمات الصوتية"),
            "VOICE_ENGINE_SETTINGS" to ("إعدادات جودة وبروتوكول الصوت" to "ضبط معايير الاتصال الصوتي")
        )
    )

    // 42. الخدمات الفورية والفنيين (QUICK_SERVICE) - 6 صلاحيات
    addPermissionGroup(
        PermissionCategory.QUICK_SERVICE,
        PermissionLevel.ADVANCED,
        listOf(
            "QS_VIEW_REQUESTS" to ("عرض الطلبات الفورية" to "مشاهدة كافة طلبات الخدمة الفورية والعاجلة"),
            "QS_ASSIGN_TECH" to ("تعيين وتوجيه الفنيين" to "إسناد الطلب العاجل لفني مناسب يدوياً"),
            "QS_CANCEL_REQUEST" to ("إلغاء أو إغلاق طلب فوري" to "إغلاق الطلبات المعلقة أو المتعثرة"),
            "QS_OFFERS_MANAGE" to ("متابعة عروض أسعار الفنيين" to "مراجعة وتدقيق عروض الأسعار المقدمة على الطلبات"),
            "QS_SETTINGS_EDIT" to ("تعديل إعدادات الطلب السريع" to "تعديل مهل الانتظار ونطاق الإشعار للفنيين"),
            "QS_SLA_MONITOR" to ("مراقبة سرعة الاستجابة SLA" to "متابعة مؤشرات استجابة الفنيين للطلبات الطارئة")
        )
    )

    // 43. تقارير الأرباح والإيرادات (FINANCIAL_REPORTS) - 5 صلاحيات
    addPermissionGroup(
        PermissionCategory.FINANCIAL_REPORTS,
        PermissionLevel.SENSITIVE,
        listOf(
            "FIN_VIEW_SUMMARY" to ("عرض ملخص الأرباح والإيرادات" to "الاطلاع على إجمالي الإيرادات وعمولة المنصة"),
            "FIN_VIEW_PAYOUTS" to ("متابعة مستحقات مقدمي الخدمات" to "مراجعة المبالغ المستحقة للتجار والفنيين"),
            "FIN_FILTER_PERIOD" to ("تصفية التقارير حسب الفترة" to "عرض التقارير المالية اليومية والشهرية والسنوية"),
            "FIN_EXPORT_CSV" to ("تصدير التقارير المالية CSV" to "تصدير ومشاركة تقارير الأرباح بصيغة CSV"),
            "FIN_RECONCILE" to ("مطابقة وتسوية الحسابات" to "مراجعة ومطابقة الحجوزات والمدفوعات المكتملة")
        )
    )

    // 44. سعة التخزين والكاش (STORAGE_QUOTA) - 4 صلاحيات
    addPermissionGroup(
        PermissionCategory.STORAGE_QUOTA,
        PermissionLevel.MEDIUM,
        listOf(
            "STOR_QUOTA_VIEW" to ("عرض استهلاك التخزين والكاش" to "متابعة استهلاك الذاكرة المؤقتة وقواعد البيانات"),
            "STOR_CLEAR_CACHE" to ("تفريغ الذاكرة المؤقتة" to "مسح الملفات المؤقتة لتحرير مساحة الجهاز"),
            "STOR_MEDIA_POLICY" to ("ضبط حدود ضغط الصور والوسائط" to "تحديد الحجم الأقصى للصور والملفات المرفوعة"),
            "STOR_SPARK_OPTIMIZE" to ("مراقبة استهلاك قراءة Firestore" to "ضبط حدود الجلب والتخزين المؤقت لحفظ الحصة المجانية")
        )
    )

    // 45. سجل التدقيق والأمان (SECURITY_AUDIT) - 5 صلاحيات
    addPermissionGroup(
        PermissionCategory.SECURITY_AUDIT,
        PermissionLevel.SENSITIVE,
        listOf(
            "AUDIT_VIEW_LOGS" to ("عرض سجل التدقيق الأمني" to "مراجعة كافة عمليات الدخول والتعديل الإدارية"),
            "AUDIT_FILTER_EVENTS" to ("تصفية الأحداث الأمنية" to "البحث والفرز في سجل الأمان والعمليات الحساسة"),
            "AUDIT_EXPORT_LOGS" to ("تصدير سجل الأمان" to "تصدير تقارير التدقيق بصيغة ملف نصي أو CSV"),
            "AUDIT_SYSTEM_HEALTH" to ("فحص سلامة الجلسات والحماية" to "التحقق من حالة التشفير والجلسات الإدارية النشطة"),
            "AUDIT_CLEAR_OLD" to ("أرشفة السجلات القديمة" to "تنظيف وأرشفة سجلات النظام المنتهية")
        )
    )

    // 46. إعدادات النظام المتقدمة (SYSTEM_SETTINGS) - 6 صلاحيات
    addPermissionGroup(
        PermissionCategory.SYSTEM_SETTINGS,
        PermissionLevel.SENSITIVE,
        listOf(
            "SYS_SET_VIEW" to ("عرض إعدادات النظام المتقدمة" to "مشاهدة التهيئة الأساسية والتكاملية للتطبيق"),
            "SYS_SET_EDIT" to ("تعديل إعدادات النظام العامة" to "تحديث خيارات التشغيل وسياسات المنصة"),
            "SYS_SYNC_ATOMIC" to ("المزامنة الذرية للإعدادات" to "حفظ الإعدادات سحابياً مع توثيق رقم الإصدار"),
            "SYS_MAP_DEFAULTS" to ("ضبط إعدادات الخرائط والملاحة" to "تعديل محرك الخرائط الافتراضي ونطاق البحث"),
            "SYS_CHAT_POLICY" to ("سياسات الدردشة والحماية" to "التحكم بقيود الوسائط وجدار حماية المحادثات"),
            "SYS_SUPPORT_CHANNELS" to ("تحديث قنوات التواصل والدعم" to "ضبط أرقام الدعم الفني وروابط التواصل")
        )
    )

    // 47. التوجيه التلقائي للطلبات (AUTO_DISPATCH) - 5 صلاحيات
    addPermissionGroup(
        PermissionCategory.AUTO_DISPATCH,
        PermissionLevel.ADVANCED,
        listOf(
            "DISPATCH_VIEW" to ("عرض إعدادات التوجيه التلقائي" to "مشاهدة قواعد توزيع الطلبات على الفنيين"),
            "DISPATCH_TOGGLE" to ("تفعيل/تعطيل التوجيه التلقائي" to "تشغيل أو إيقاف التوزيع الذكي للطلبات الفورية"),
            "DISPATCH_RADIUS" to ("تحديد نطاق البحث الجغرافي" to "تحديد المسافة القصوى بالكيلومتر لتوجيه الطلب"),
            "DISPATCH_PRIORITY" to ("تحديد أولوية الترشيح" to "ضبط أولوية التوجيه حسب التقييم أو الأقرب مسافة"),
            "DISPATCH_SAVE_SYNC" to ("حفظ ومزامنة قواعد التوجيه" to "اعتماد قواعد التوجيه التلقائي سحابياً")
        )
    )

    // 48. مفاتيح والربط البرمجي API (API_MANAGEMENT) - 5 صلاحيات
    addPermissionGroup(
        PermissionCategory.API_MANAGEMENT,
        PermissionLevel.SENSITIVE,
        listOf(
            "API_VIEW_STATUS" to ("عرض حالة التكامل والمفاتيح" to "الاطلاع على حالة الخدمات الخارجية والواجهات"),
            "API_TOGGLE_SERVICES" to ("تفعيل/تعطيل الخدمات التكاملية" to "تشغيل أو إيقاف خدمات الخرائط والطقس والملاحة"),
            "API_WEBHOOK_CONFIG" to ("تهيئة روابط الربط الآمنة" to "تحديث عناوين الخادم الآمنة بدون مفاتيح مكشوفة"),
            "API_RATE_LIMIT" to ("ضبط حدود الطلبات اليومية" to "حماية الحصة المجانية عبر تحديد معدل الاستعلامات"),
            "API_DIAGNOSTICS" to ("اختبار جاهزية الاتصالات" to "فحص استجابة الخدمات والشبكة بأمان")
        )
    )

    // 49. وضع الصيانة والطوارئ (MAINTENANCE_MODE) - 4 صلاحيات
    addPermissionGroup(
        PermissionCategory.MAINTENANCE_MODE,
        PermissionLevel.SENSITIVE,
        listOf(
            "MAINT_VIEW" to ("عرض حالة وضع الصيانة" to "متابعة حالة التوقف المؤقت وتجميد الطلبات"),
            "MAINT_TOGGLE_APP" to ("تفعيل/تعطيل وضع الصيانة العام" to "إغلاق التطبيق مؤقتاً أمام المستخدمين للصيانة"),
            "MAINT_FREEZE_ORDERS" to ("تجميد استقبال الطلبات والحجوزات" to "إيقاف إنشاء طلبات أو حجوزات جديدة مؤقتاً"),
            "MAINT_EDIT_MESSAGE" to ("تعديل رسالة إعلان الصيانة" to "كتابة الرسالة التوضيحية التي تظهر للزوار أثناء الصيانة")
        )
    )

    // 50. الإدارة الشاملة للمنشآت (DATA_MANAGEMENT) - 5 صلاحيات
    addPermissionGroup(
        PermissionCategory.DATA_MANAGEMENT,
        PermissionLevel.SENSITIVE,
        listOf(
            "DM_VIEW_COLLECTIONS" to ("عرض إحصاءات المجموعات" to "استعراض أعداد السجلات لكل قطاع في قاعدة البيانات"),
            "DM_FILTER_SECTION" to ("تصفية المنشآت حسب القطاع" to "فرز المتاجر والمطاعم والمراكز الطبية والمولات"),
            "DM_EXPORT_SECTION" to ("تصدير بيانات قطاع محدد" to "نسخ وتصدير سجلات القطاع ضمن الحدود الآمنة"),
            "DM_BATCH_DELETE" to ("تنظيف دفعي لسجلات قطاع" to "حذف دفعي آمن مع تسجيل العملية في سجل التدقيق"),
            "DM_SYNC_INDEX" to ("مزامنة وتحديث الفهارس" to "تحديث حالة عرض البيانات بين التطبيق والسحابة")
        )
    )
}
