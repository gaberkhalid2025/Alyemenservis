package com.example.utils

/**
 * 🇾🇪 OfflineYemenGazetteerExtra
 * معالم جغرافية موسعة تشمل مكاتب البريد، الجولات الرئيسية، الصالات، المساجد، والمدارس في المحافظات اليمنية.
 * مكمل لقاعدة بيانات OfflineYemenGazetteer.
 */
object OfflineYemenGazetteerExtra {

    val EXTRA_PLACES: List<OfflineYemenGazetteer.OfflinePlace> = listOf(
        // ───────── مكاتب البريد اليمني (صنعاء والمحافظات) ─────────
        OfflineYemenGazetteer.OfflinePlace("بريد شعوب", "صنعاء", "بريد", "📮", 15.3675, 44.2215, listOf("مكتب بريد شعوب", "بريد حي شعوب", "بريد مسيك")),
        OfflineYemenGazetteer.OfflinePlace("مكتب بريد شعوب", "صنعاء", "بريد", "📮", 15.3675, 44.2215, listOf("بريد شعوب")),
        OfflineYemenGazetteer.OfflinePlace("بريد التحرير (البريد العام)", "صنعاء", "بريد", "📮", 15.3548, 44.2072, listOf("الهيئة العامة للبريد", "البريد العام", "بريد التحرير")),
        OfflineYemenGazetteer.OfflinePlace("بريد الحصبة", "صنعاء", "بريد", "📮", 15.3810, 44.2048, listOf("مكتب بريد الحصبة")),
        OfflineYemenGazetteer.OfflinePlace("بريد حدة", "صنعاء", "بريد", "📮", 15.3265, 44.1930, listOf("مكتب بريد حدة", "بريد حي حدة")),
        OfflineYemenGazetteer.OfflinePlace("بريد شميلة", "صنعاء", "بريد", "📮", 15.3080, 44.2155, listOf("مكتب بريد شميلة", "بريد شارع تعز")),
        OfflineYemenGazetteer.OfflinePlace("بريد الأصبحي", "صنعاء", "بريد", "📮", 15.2975, 44.1985, listOf("مكتب بريد الاصبحي", "بريد المقالح")),
        OfflineYemenGazetteer.OfflinePlace("بريد الصافية", "صنعاء", "بريد", "📮", 15.3395, 44.2115, listOf("مكتب بريد الصافية")),
        OfflineYemenGazetteer.OfflinePlace("بريد باب اليمن", "صنعاء", "بريد", "📮", 15.3525, 44.2140, listOf("مكتب بريد صنعاء القديمة", "بريد باب اليمن")),
        OfflineYemenGazetteer.OfflinePlace("بريد مذبح", "صنعاء", "بريد", "📮", 15.3670, 44.1715, listOf("مكتب بريد مذبح", "بريد الستين الغربي")),
        OfflineYemenGazetteer.OfflinePlace("بريد عصر", "صنعاء", "بريد", "📮", 15.3485, 44.1720, listOf("مكتب بريد عصر")),
        OfflineYemenGazetteer.OfflinePlace("بريد القاع", "صنعاء", "بريد", "📮", 15.3510, 44.1980, listOf("مكتب بريد القاع", "بريد قاع العلفي")),
        OfflineYemenGazetteer.OfflinePlace("بريد جامعة صنعاء", "صنعاء", "بريد", "📮", 15.3640, 44.1855, listOf("بريد الجامعة")),
        OfflineYemenGazetteer.OfflinePlace("بريد الروضة", "صنعاء", "بريد", "📮", 15.4240, 44.2205, listOf("مكتب بريد الروضة")),
        OfflineYemenGazetteer.OfflinePlace("بريد بيت بوس", "صنعاء", "بريد", "📮", 15.2810, 44.1925, listOf("مكتب بريد بيت بوس")),
        OfflineYemenGazetteer.OfflinePlace("بريد سعوان", "صنعاء", "بريد", "📮", 15.3630, 44.2470, listOf("مكتب بريد سعوان")),
        OfflineYemenGazetteer.OfflinePlace("بريد الجراف", "صنعاء", "بريد", "📮", 15.3970, 44.2115, listOf("مكتب بريد الجراف")),
        OfflineYemenGazetteer.OfflinePlace("بريد شملان", "صنعاء", "بريد", "📮", 15.3975, 44.1550, listOf("مكتب بريد شملان")),
        OfflineYemenGazetteer.OfflinePlace("بريد دار سلم", "صنعاء", "بريد", "📮", 15.2755, 44.2125, listOf("مكتب بريد دار سلم")),
        OfflineYemenGazetteer.OfflinePlace("بريد كريتر عدن", "عدن", "بريد", "📮", 12.7800, 45.0350, listOf("بريد عدن العام", "مكتب بريد كريتر")),
        OfflineYemenGazetteer.OfflinePlace("بريد المعلا عدن", "عدن", "بريد", "📮", 12.7875, 45.0075, listOf("مكتب بريد المعلا")),
        OfflineYemenGazetteer.OfflinePlace("بريد خور مكسر عدن", "عدن", "بريد", "📮", 12.8090, 45.0290, listOf("مكتب بريد خور مكسر")),
        OfflineYemenGazetteer.OfflinePlace("بريد الشيخ عثمان عدن", "عدن", "بريد", "📮", 12.8665, 44.9860, listOf("مكتب بريد الشيخ عثمان")),
        OfflineYemenGazetteer.OfflinePlace("بريد المنصورة عدن", "عدن", "بريد", "📮", 12.8525, 44.9950, listOf("مكتب بريد المنصورة")),
        OfflineYemenGazetteer.OfflinePlace("بريد التواهي عدن", "عدن", "بريد", "📮", 12.7835, 44.9820, listOf("مكتب بريد التواهي")),
        OfflineYemenGazetteer.OfflinePlace("بريد شارع جمال تعز", "تعز", "بريد", "📮", 13.5770, 44.0175, listOf("البريد العام تعز", "مكتب بريد جمال")),
        OfflineYemenGazetteer.OfflinePlace("بريد الحوبان تعز", "تعز", "بريد", "📮", 13.6050, 44.0730, listOf("مكتب بريد الحوبان")),
        OfflineYemenGazetteer.OfflinePlace("بريد عصيفرة تعز", "تعز", "بريد", "📮", 13.5895, 44.0230, listOf("مكتب بريد عصيفرة")),
        OfflineYemenGazetteer.OfflinePlace("بريد شارع العدين إب", "إب", "بريد", "📮", 13.9710, 44.1615, listOf("بريد اب العام", "مكتب بريد اب")),
        OfflineYemenGazetteer.OfflinePlace("بريد الميناء الحديدة", "الحديدة", "بريد", "📮", 14.8080, 42.9440, listOf("بريد الحديدة العام", "مكتب بريد الميناء")),
        OfflineYemenGazetteer.OfflinePlace("بريد المكلا الشرج", "حضرموت (المكلا)", "بريد", "📮", 14.5375, 49.1160, listOf("بريد المكلا العام", "مكتب بريد الشرج")),
        OfflineYemenGazetteer.OfflinePlace("بريد سيئون", "سيئون", "بريد", "📮", 15.9440, 48.7865, listOf("مكتب بريد سيئون")),
        OfflineYemenGazetteer.OfflinePlace("بريد مأرب", "مأرب", "بريد", "📮", 15.4625, 45.3230, listOf("مكتب بريد مارب")),
        OfflineYemenGazetteer.OfflinePlace("بريد ذمار", "ذمار", "بريد", "📮", 14.5435, 44.4040, listOf("مكتب بريد ذمار")),

        // ───────── الجولات والتقاطعات والميادين الشهيرة ─────────
        OfflineYemenGazetteer.OfflinePlace("جولة الضبيبي", "صنعاء", "جولة", "🔄", 15.3570, 44.1705, listOf("الضبيبي", "تقاطع الضبيبي", "دوار الضبيبي", "السنينة")),
        OfflineYemenGazetteer.OfflinePlace("جولة مصعب", "صنعاء", "جولة", "🔄", 15.4290, 44.2095, listOf("مصعب", "دوار مصعب", "خط المطار مصعب")),
        OfflineYemenGazetteer.OfflinePlace("جولة باب شعوب", "صنعاء", "جولة", "🔄", 15.3620, 44.2195, listOf("باب شعوب", "دوار شعوب")),
        OfflineYemenGazetteer.OfflinePlace("جولة الحثيلي", "صنعاء", "جولة", "🔄", 15.2680, 44.2380, listOf("الحثيلي", "سوق الحثيلي", "خط خولان")),
        OfflineYemenGazetteer.OfflinePlace("جولة شملان", "صنعاء", "جولة", "🔄", 15.3950, 44.1590, listOf("شملان", "دوار شملان")),
        OfflineYemenGazetteer.OfflinePlace("جولة الصياح", "صنعاء", "جولة", "🔄", 15.3725, 44.2185, listOf("الصياح", "شعوب")),
        OfflineYemenGazetteer.OfflinePlace("جولة زايد", "صنعاء", "جولة", "🔄", 15.3705, 44.2410, listOf("شارع زايد", "سعوان")),
        OfflineYemenGazetteer.OfflinePlace("جولة سبأ", "صنعاء", "جولة", "🔄", 15.3642, 44.2072, listOf("سبأ", "ميدان سبأ")),
        OfflineYemenGazetteer.OfflinePlace("جولة عطان", "صنعاء", "جولة", "🔄", 15.3210, 44.1740, listOf("فج عطان", "عطان")),
        OfflineYemenGazetteer.OfflinePlace("جولة القادسية", "صنعاء", "جولة", "🔄", 15.3340, 44.2160, listOf("القادسية", "الصافية")),
        OfflineYemenGazetteer.OfflinePlace("جولة الأصبحي", "صنعاء", "جولة", "🔄", 15.2970, 44.1980, listOf("الاصبحي", "المقالح")),
        OfflineYemenGazetteer.OfflinePlace("جولة دار سلم", "صنعاء", "جولة", "🔄", 15.2760, 44.2120, listOf("دار سلم", "خط تعز")),
        OfflineYemenGazetteer.OfflinePlace("جولة الحرازي", "صنعاء", "جولة", "🔄", 15.3520, 44.1950, listOf("الحرازي", "شارع صخر")),
        OfflineYemenGazetteer.OfflinePlace("جولة الرقاص", "صنعاء", "جولة", "🔄", 15.3520, 44.1880, listOf("الرقاص", "شارع الرقاص")),
        OfflineYemenGazetteer.OfflinePlace("جولة الثورة", "صنعاء", "جولة", "🔄", 15.3400, 44.2110, listOf("مستشفى الثورة")),
        OfflineYemenGazetteer.OfflinePlace("جولة برلين", "صنعاء", "جولة", "🔄", 15.3275, 44.1920, listOf("برلين", "شارع حدة")),
        OfflineYemenGazetteer.OfflinePlace("جولة كينيا", "صنعاء", "جولة", "🔄", 15.3195, 44.1880, listOf("السفارة الكينية")),

        // ───────── صالات ومستشفيات ومدارس ومعالم إضافية ─────────
        OfflineYemenGazetteer.OfflinePlace("قاعة الأمراء للأفراح", "صنعاء", "صالة أفراح", "💒", 15.3450, 44.1780, listOf("صالة الامراء", "قاعة الامراء", "الستين الغربي")),
        OfflineYemenGazetteer.OfflinePlace("قاعة السفير للمناسبات", "صنعاء", "صالة أفراح", "💒", 15.3260, 44.1880, listOf("صالة السفير", "قاعة السفير", "حي حدة")),
        OfflineYemenGazetteer.OfflinePlace("صالة ليلة العمر للأفراح", "صنعاء", "صالة أفراح", "💒", 15.3050, 44.2170, listOf("قاعة ليلة العمر", "شميلة")),
        OfflineYemenGazetteer.OfflinePlace("قاعة الماسة للأفراح", "صنعاء", "صالة أفراح", "💒", 15.3720, 44.1810, listOf("صالة الماسة", "مذبح")),
        OfflineYemenGazetteer.OfflinePlace("قاعة ريماس للأفراح", "صنعاء", "صالة أفراح", "💒", 15.3290, 44.1930, listOf("صالة ريماس", "شارع حدة")),
        OfflineYemenGazetteer.OfflinePlace("مستشفى سيبلاس", "صنعاء", "مستشفى", "🏥", 15.3540, 44.1760, listOf("مستشفى سيبلاس للولادة", "سيبلاس")),
        OfflineYemenGazetteer.OfflinePlace("مستشفى الأمل للأورام", "صنعاء", "مستشفى", "🏥", 15.3615, 44.2250, listOf("مركز الامل", "مستشفى الامل")),
        OfflineYemenGazetteer.OfflinePlace("مستشفى الدكتور عبدالقادر المتوكل", "صنعاء", "مستشفى", "🏥", 15.3470, 44.2030, listOf("المتوكل", "مستشفى المتوكل")),
        OfflineYemenGazetteer.OfflinePlace("مستشفى جامعة العلوم", "صنعاء", "مستشفى", "🏥", 15.3822, 44.1735, listOf("مستشفى العلوم والتكنولوجيا")),
        OfflineYemenGazetteer.OfflinePlace("مدرسة رابعة العدوية", "صنعاء", "مدرسة", "🏫", 15.3570, 44.1880, listOf("ثانوية رابعة العدوية")),
        OfflineYemenGazetteer.OfflinePlace("مدرسة ابن خلدون", "صنعاء", "مدرسة", "🏫", 15.3440, 44.1920, listOf("ابن خلدون")),
        OfflineYemenGazetteer.OfflinePlace("مدرسة نشوان الحميري", "صنعاء", "مدرسة", "🏫", 15.3780, 44.2070, listOf("ثانوية نشوان الحميري")),
        OfflineYemenGazetteer.OfflinePlace("جامع الهدى", "صنعاء", "جامع", "🕌", 15.3630, 44.2490, listOf("مسجد الهدى سعوان")),
        OfflineYemenGazetteer.OfflinePlace("جامع الخير مذبح", "صنعاء", "جامع", "🕌", 15.3670, 44.1730, listOf("مسجد الخير", "جامع الخير")),
        OfflineYemenGazetteer.OfflinePlace("جامع قبة المهدي", "صنعاء", "جامع", "🕌", 15.3550, 44.2120, listOf("قبة المهدي", "مسجد قبة المهدي"))
    )
}
