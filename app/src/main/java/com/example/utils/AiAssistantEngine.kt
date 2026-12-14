package com.example.utils

import android.content.Context
import androidx.annotation.Keep
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min

@Keep
data class AiResponse(
    val title: String = "",
    val message: String = "",
    val diySteps: List<String> = emptyList(),
    val preventiveTips: String? = null,
    val chipLabel: String? = null,
    val suggestedCategory: String? = null,
    val referralAction: String? = null, // "CREATE_SERVICE_ORDER", "CHECK_BOOKINGS", "REQUEST_TECHNICIAN", "EXPLORE_STORES", "EXPLORE_MAP"
    val deepLinkRoute: String? = null,
    val isOfflineMode: Boolean = true,
    val estimatedCost: String? = null,
    val safetyLevel: String = "LOW",
    val safetyWarning: String? = null,
    val immediateActions: List<String> = emptyList()
)

@Keep
data class TroubleshootingGuide(
    val id: String = "",
    val category: String = "",
    val keywords: List<String> = emptyList(),
    val title: String = "",
    val diySteps: List<String> = emptyList(),
    val preventiveTips: String = "",
    val referralAction: String = "REQUEST_TECHNICIAN",
    val suggestedCategory: String = "",
    val chipLabel: String = "طلب فني متخصص",
    val estimatedCost: String = "",
    val safetyLevel: String = "LOW",
    val safetyWarning: String? = null,
    val immediateActions: List<String> = emptyList()
)

/**
 * 🇾🇪 محرك المساعد الذكي اليمني المتقدم
 * يفهم المصطلحات واللهجات اليمنية، الاستفسارات الطويلة، استعلامات الحجوزات، إرشادات الصيانة (DIY)، وإنشاء الطلبات الفورية
 */
class AiAssistantEngine(private val context: Context) {

    private val guidesList = mutableListOf<TroubleshootingGuide>()
    private val faqList = mutableListOf<Pair<List<String>, String>>()
    private val queryCache = ConcurrentHashMap<String, AiResponse>()

    companion object {
        private const val GUIDES_CACHE_TTL_MS = 6L * 60 * 60 * 1000L
        @Volatile
        private var lastGuidesFetchMs: Long = 0L
        @Volatile
        private var sharedRemoteGuides: List<TroubleshootingGuide> = emptyList()
    }

    init {
        loadOfflineData()
        loadBuiltInYemeniGuides()
        val persistedRemote = try {
            com.example.data.LocalAppCacheManager.getShared(context)
                .readTypedCache("ai_guides", TroubleshootingGuide::class.java)
        } catch (_: Exception) {
            emptyList()
        }
        if (persistedRemote.isNotEmpty() && sharedRemoteGuides.isEmpty()) {
            sharedRemoteGuides = persistedRemote
        }
        val cachedRemote = sharedRemoteGuides
        if (cachedRemote.isNotEmpty()) {
            synchronized(guidesList) {
                val merged = (guidesList + cachedRemote).associateBy { it.id }.values.toList()
                guidesList.clear()
                guidesList.addAll(merged)
            }
        }
    }

    suspend fun refreshGuidesFromFirestore(forceRefresh: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && lastGuidesFetchMs > 0L && (now - lastGuidesFetchMs) < GUIDES_CACHE_TTL_MS) {
            val cachedRemote = sharedRemoteGuides
            if (cachedRemote.isNotEmpty()) {
                synchronized(guidesList) {
                    val merged = (guidesList + cachedRemote).associateBy { it.id }.values.toList()
                    guidesList.clear()
                    guidesList.addAll(merged)
                }
            }
            return
        }
        try {
            val db = FirebaseFirestore.getInstance()
            val cache = com.example.data.LocalAppCacheManager.getShared(context)
            val meta = com.example.data.sync.FirestoreDeltaSyncManager.fetchMetaVersions(
                db = db,
                forceServer = forceRefresh
            )
            val newGuides = com.example.data.sync.FirestoreDeltaSyncManager.syncCollection(
                db = db,
                cache = cache,
                cacheKey = "ai_guides",
                collectionName = "ai_guides",
                clazz = TroubleshootingGuide::class.java,
                limit = 100L,
                metaVersions = meta,
                idSelector = { it.id },
                parser = { doc -> doc.toObject(TroubleshootingGuide::class.java)?.copy(id = doc.id) },
                forceFull = forceRefresh && meta.isEmpty()
            )
            lastGuidesFetchMs = System.currentTimeMillis()
            if (newGuides.isNotEmpty()) {
                sharedRemoteGuides = newGuides
                synchronized(guidesList) {
                    val merged = (guidesList + newGuides).associateBy { it.id }.values.toList()
                    guidesList.clear()
                    guidesList.addAll(merged)
                }
                synchronized(queryCache) {
                    queryCache.clear()
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("AiAssistantEngine", "Failed syncing ai_guides: ${e.message}")
        }
    }

    private fun loadOfflineData() {
        try {
            val jsonString = context.assets.open("ai_assistant_data.json").bufferedReader().use { it.readText() }
            val root = JSONObject(jsonString)

            if (root.has("troubleshooting_guides")) {
                val guidesArray = root.getJSONArray("troubleshooting_guides")
                for (i in 0 until guidesArray.length()) {
                    val obj = guidesArray.getJSONObject(i)
                    val keywordsArr = obj.getJSONArray("keywords")
                    val kwList = mutableListOf<String>()
                    for (k in 0 until keywordsArr.length()) kwList.add(keywordsArr.getString(k))

                    val stepsArr = obj.getJSONArray("diy_steps")
                    val stepsList = mutableListOf<String>()
                    for (s in 0 until stepsArr.length()) stepsList.add(stepsArr.getString(s))

                    val immArr = obj.optJSONArray("immediate_actions")
                    val immList = mutableListOf<String>()
                    if (immArr != null) {
                        for (a in 0 until immArr.length()) immList.add(immArr.getString(a))
                    }

                    guidesList.add(
                        TroubleshootingGuide(
                            id = obj.getString("id"),
                            category = obj.optString("category", ""),
                            keywords = kwList,
                            title = obj.getString("title"),
                            diySteps = stepsList,
                            preventiveTips = obj.optString("preventive_tips", ""),
                            referralAction = obj.optString("referral_action", "REQUEST_TECHNICIAN"),
                            suggestedCategory = obj.optString("suggested_category", ""),
                            chipLabel = obj.optString("chip_label", "طلب فني متخصص"),
                            estimatedCost = obj.optString("estimated_cost", ""),
                            safetyLevel = obj.optString("safety_level", "LOW"),
                            safetyWarning = obj.optString("safety_warning", "").takeIf { it.isNotBlank() },
                            immediateActions = immList
                        )
                    )
                }
            }

            if (root.has("faq")) {
                val faqArr = root.getJSONArray("faq")
                for (i in 0 until faqArr.length()) {
                    val obj = faqArr.getJSONObject(i)
                    val keywordsArr = obj.getJSONArray("keywords")
                    val kwList = mutableListOf<String>()
                    for (k in 0 until keywordsArr.length()) kwList.add(keywordsArr.getString(k))
                    val answer = obj.getString("answer")
                    faqList.add(Pair(kwList, answer))
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("AiAssistantEngine", "Failed loading asset guides: ${e.message}")
        }
    }

    private fun loadBuiltInYemeniGuides() {
        // قاموس إضافي شامل لجميع خدمات المنصة والمصطلحات والمهن اليومية في اليمن

        guidesList.add(
            TroubleshootingGuide(
                id = "furniture_moving_cleaning",
                category = "نقل أثاث ونظافة",
                keywords = listOf(
                    "نقل اثاث", "نقل اثاث ونظافة", "نقل اثاث ونظافه", "عفش", "نقل عفش", "دينا", "وانيت", "دباب",
                    "نقل", "ترحيل", "فك وتركيب", "تغليف اثاث", "نظافة", "نظافه", "تنظيف", "تنظيف شقق",
                    "غسيل سجاد", "تعقيم", "مكافحة حشرات", "رش مبيدات", "شغالة", "عامل نظافة", "مغسلة"
                ),
                title = "🚚 خدمات نقل الأثاث والعفش والنظافة الشاملة",
                diySteps = listOf(
                    "قم بترقيم الصناديق وكتابة محتواها لسهولة التفريغ في الموقع الجديد.",
                    "غلّف القطع الزجاجية والشاشات بفقاعات هوائية وبطانيات حماية لمنع الخدوش والكسر.",
                    "فك الدواليب الكبيرة والأسرة مسبقاً لتسريع عملية النقل وحماية مداخل وأبواب المنزل.",
                    "لخدمات النظافة والتعقيم: حدد المساحة ونوع التنظيف (بعد التشطيب، نظافة دورية، أو جلي وتلميع بلاط)."
                ),
                preventiveTips = "احجز وسيلة النقل المناسبة (دينا أو دباب مغلق) وفريق التحميل قبل موعد الانتقال بـ 24 ساعة لضمان الجاهزية التامة.",
                referralAction = "CREATE_SERVICE_ORDER",
                suggestedCategory = "نقل أثاث ونظافة",
                chipLabel = "🚚 طلب دينا نقل أثاث أو فريق نظافة الآن",
                estimatedCost = "نقل العفش: 15,000 - 35,000 ريال يمني | النظافة: 8,000 - 20,000 ريال يمني"
            )
        )

        guidesList.add(
            TroubleshootingGuide(
                id = "car_mechanic_tire",
                category = "ميكانيك وبنشر متنقل",
                keywords = listOf(
                    "ميكانيكي وبنشر متنقل", "ميكانيكي", "بنشر", "بنشري", "بنشر متنقل", "كفر", "تاير",
                    "بطارية سيارة", "بطاريه", "ما تدقش سلف", "عطلان في الطريق", "سطحة", "سحب سيارات",
                    "طرمبة بنزين", "حرارة السيارة", "رديتر", "دينامو", "سلف", "تبديل زيت", "فرامل"
                ),
                title = "🚗 خدمات طوارئ السيارات والبنشر والميكانيك المتنقل",
                diySteps = listOf(
                    "أوقف السيارة بمكان آمن جانبي واشعل أضواء الخطر (الفلشر) وثبّت مثلث التحذير.",
                    "في حال انخفاض ضغط الإطار أو البنشر، تأكد من ثبات الهاندبريك ووضع حجر خلف الإطار قبل رفع الجك.",
                    "إذا كانت البطارية نائمة، تأكد من توصيل الكابل الأحمر بالموجب أولاً ثم الأسود بالسالب.",
                    "يمكنك طلب فني بنشر وميكانيك متنقل ليصل إلى موقعك الجغرافي فوراً عبر التطبيق."
                ),
                preventiveTips = "افحص ضغط الإطار الاحتياطي ومستوى ماء الرديتر وزيت المحرك بانتظام كل أسبوع.",
                referralAction = "CREATE_SERVICE_ORDER",
                suggestedCategory = "سيارات",
                chipLabel = "🚗 طلب فني طوارئ سيارات فوراً",
                estimatedCost = "3,000 - 10,000 ريال يمني"
            )
        )

        guidesList.add(
            TroubleshootingGuide(
                id = "plumbing_water_motor",
                category = "سباكة",
                keywords = listOf(
                    "أقرب سباك في منطقتي", "دينمو", "ماطور", "ماطور ماء", "بزبوز", "حنفية", "خزان يقطر",
                    "تسريب ماء", "سباك", "أشتي سباك", "مواسير", "عوامة الخزان", "سباكة", "تسليك مجاري", "سيفون", "خلاط ماء"
                ),
                title = "🔧 تشخيص وتصليح أعطال السباكة ومضخات المياه",
                diySteps = listOf(
                    "أغلق المحبس الرئيسي فوراً لوقف تدفق المياه والحد من الأضرار.",
                    "إذا كان البزبوز ينقط، افحص الجلبة المطاطية (الواشر) واستبدلها لتوفير المياه.",
                    "تأكد من عدم وجود هواء محبوس في ماسورة السحب (قم بتنفيس الدينمو من برغي الهواء العلوي).",
                    "افحص عوامة الخزان وتأكد من إغلاقها عند امتلاء الخزان لمنع الفائض."
                ),
                preventiveTips = "ينصح بتركيب فلاتر ترسبات قبل المضخة لحمايتها من الرمال والشوائب.",
                referralAction = "CREATE_SERVICE_ORDER",
                suggestedCategory = "سباكة",
                chipLabel = "🛠️ إنشاء طلب سباك معتمد الآن",
                estimatedCost = "3,000 - 6,000 ريال يمني"
            )
        )

        guidesList.add(
            TroubleshootingGuide(
                id = "ac_cooling_issue",
                category = "تكييف وتبريد",
                keywords = listOf(
                    "صيانة وتعبئة تكييف", "مكيف", "تبريد", "ما يبردش", "حار", "كمبروسر", "غاز الفريون",
                    "تعبئة فريون", "مكيف صحراوي", "مكيف سبليت", "ينقط ماء", "ثلاجة", "فريزر", "تبريد ضعيف"
                ),
                title = "❄️ تشخيص وصيانة التكييف وتعبئة الفريون",
                diySteps = listOf(
                    "تأكد من ضبط الريموت على وضع التبريد (Cool ❄️) بدرجة حرارة بين 22-24 مئوية.",
                    "قم بفك فلاتر الهواء الأمامية وغسلها جيداً من الغبار والأتربة ثم جففها قبل إعادتها.",
                    "افحص خرطوم تصريف الماء الخارجي وتأكد من عدم انسداده بالأتربة.",
                    "إذا كان الهواء يخرج حاراً والكمبروسر لا يعمل، قد يحتاج المكيف لفحص الفريون أو مكثف التشغيل (الكابستر)."
                ),
                preventiveTips = "تنظيف فلاتر المكيف شهرياً يوفر حتى 15% من استهلاك الطاقة ويضاعف قوة التبريد.",
                referralAction = "CREATE_SERVICE_ORDER",
                suggestedCategory = "تكييف وتبريد",
                chipLabel = "❄️ طلب فني تكييف للمعاينة",
                estimatedCost = "5,000 - 14,000 ريال يمني"
            )
        )

        guidesList.add(
            TroubleshootingGuide(
                id = "electricity_solar",
                category = "كهرباء وطاقة شمسية",
                keywords = listOf(
                    "كهربائي منازل فوري", "كهرباء", "طاقة شمسية", "الواح", "انفرتر", "انفيرتر", "بطارية",
                    "بطارية ليتيوم", "بطارية جيل", "القاطع نزل", "التماس", "كنداكتر", "كهربائي", "مافيش كهرباء",
                    "شورت", "طبلون", "فيش", "مفتاح لمبة", "سخان شمسي"
                ),
                title = "⚡ تحذير سلامة: كهرباء المنازل ومنظومة الطاقة الشمسية",
                diySteps = listOf(
                    "لا تفتح غطاء الانفرتر أو لوحة التوزيع بنفسك لوجود جهد تيار مستمر ومتردد عالٍ.",
                    "اطلب فني كهرباء وطاقة شمسية معتمد للفحص الآمن بأجهزة العزل والقياس."
                ),
                referralAction = "CREATE_SERVICE_ORDER",
                suggestedCategory = "كهرباء",
                chipLabel = "⚡ طلب فني طاقة وكهرباء",
                estimatedCost = "4,000 - 8,000 ريال يمني",
                safetyLevel = "HIGH",
                safetyWarning = "تحذير أمان: أعطال الكهرباء والإنفرتر والبطاريات تحمل خطر الصعق الكهربائي واشتعال الشرر. لا تفك الأسلاك أو المكثفات بيدك.",
                immediateActions = listOf(
                    "افصل القاطع الرئيسي فوراً إذا سمعت صوت طقطقة أو شممت رائحة احتراق.",
                    "أبعد الأطفال والمياه تماماً عن لوحة التوزيع والبطاريات والأسلاك المكشوفة.",
                    "أطفئ الأجهزة الثقيلة ثم اطلب فني كهرباء معتمد عبر التطبيق فوراً."
                )
            )
        )

        guidesList.add(
            TroubleshootingGuide(
                id = "medical_clinic",
                category = "مراكز طبية وصيدليات",
                keywords = listOf(
                    "عيادات ومراكز طبية", "مراكز طبية", "دكتور", "طبيب", "صيدلية", "صيدلية مناوبة", "مستشفى",
                    "باطنية", "أسنان", "عيادة", "فحص", "مختبر", "علاج", "دواء", "أطفال", "طوارئ طبية", "عظام", "عيون"
                ),
                title = "🏥 العيادات والمراكز الطبية والصيدليات المناوبة",
                diySteps = listOf(
                    "في حالات الطوارئ الطبية الحرجة يرجى الاتصال بالإسعاف (199) أو التوجه لأقرب طوارئ مستشفى فوراً.",
                    "يمكنك تصفح العيادات والمراكز المعتمدة ومطابقة أوقات الدوام والتخصص وساعات العمل.",
                    "استخدم خريطة الخدمات للوصول إلى أقرب صيدلية مناوبة تعمل على مدار 24 ساعة بالقرب منك."
                ),
                preventiveTips = "احتفظ دائماً بالروشتة والوصفة الطبية الأصلية وقارن تاريخ صلاحية الأدوية.",
                referralAction = "EXPLORE_MAP",
                suggestedCategory = "مراكز طبية",
                chipLabel = "🏥 عرض العيادات والصيدليات القريبة",
                estimatedCost = "كشف العيادة: 2,500 - 6,000 ريال يمني"
            )
        )

        guidesList.add(
            TroubleshootingGuide(
                id = "jobs_vacancies",
                category = "وظائف وفرص عمل",
                keywords = listOf(
                    "وظائف وفرص عمل متاحة", "وظائف", "وظيفة", "عمل", "شاغر", "شواغر", "توظيف",
                    "فرص عمل", "تقديم على وظيفة", "سيرة ذاتية", "راتب", "دوام كامل", "دوام جزئي", "فرصة عمل"
                ),
                title = "💼 قسم الوظائف وفرص العمل المتاحة في اليمن",
                diySteps = listOf(
                    "تصفح قسم الوظائف المنشورة للاطلاع على أحدث الشواغر الموثقة من المنشآت والشركات.",
                    "راجع متطلبات الوظيفة وساعات الدوام ونطاق الراتب المعلن قبل التقديم.",
                    "تواصل مباشرة مع صاحب العمل عبر الهاتف أو المحادثة المباشرة لإرسال سيرتك الذاتية."
                ),
                preventiveTips = "تأكد من صياغة سيرة ذاتية واضحة وموجزة تبرز خبراتك وأرقام التواصل السليمة.",
                referralAction = "EXPLORE_MAP",
                suggestedCategory = "وظائف",
                chipLabel = "💼 تصفح الوظائف المتاحة الآن",
                estimatedCost = "خدمة البحث والتقديم مجانية 100%"
            )
        )

        guidesList.add(
            TroubleshootingGuide(
                id = "real_estate_rental",
                category = "عقارات",
                keywords = listOf(
                    "شقة", "ايجار", "عقار", "بيت", "عمارة", "دكان", "مكتب", "أشتي استأجر", "عقارات",
                    "سمسار", "شقق للايجار", "بيت للبيع", "ارض", "مستودع", "حوش"
                ),
                title = "🏠 البحث عن العقارات والشقق المتاحة للإيجار والبيع",
                diySteps = listOf(
                    "حدد المنطقة المرغوبة (حدة، الأصبحي، المطار، الستين، خور مكسر، كريتر...).",
                    "يمكنك تصفح قسم العقارات مباشرة لمشاهدة الصور، الأسعار، والمواصفات الكاملة.",
                    "تواصل مباشرة مع المالك أو المكتب عبر المحادثة أو زر الاتصال لمعاينة الموقع على الطبيعة."
                ),
                preventiveTips = "احرص على قراءة بنود عقد الإيجار والتأكد من فواتير المياه والكهرباء السابقة قبل التوقيع.",
                referralAction = "EXPLORE_MAP",
                suggestedCategory = "عقارات",
                chipLabel = "🏢 تصفح العقارات على الخريطة",
                estimatedCost = "حسب المنطقة وعدد الغرف"
            )
        )

        guidesList.add(
            TroubleshootingGuide(
                id = "restaurants_and_cafes",
                category = "مطاعم وكافيهات",
                keywords = listOf(
                    "مطعم", "مطاعم", "كافيه", "كافيهات", "وجبات", "اكل", "غداء", "عشاء", "شواية",
                    "سلتة", "فحسة", "مندي", "شاورما", "برجر", "توصيل طعام", "مأكولات شعبية", "حلويات", "عصائر"
                ),
                title = "🍽️ دليل المطاعم والكافيهات وتوصيل الوجبات",
                diySteps = listOf(
                    "تصفح قائمة المطاعم حسب نوع المأكولات (شعبية، مشاوي، وجبات سريعة، كافيهات عائلية).",
                    "اطلع على قائمة الأسعار وموقع المطعم الجغرافي وأرقام التوصيل المباشر.",
                    "يمكنك النقر على زر الخريطة للوصول المباشر أو المحادثة للطلب والتوصيل."
                ),
                preventiveTips = "يمكنك مراجعة تقييمات العملاء السابقين لاختيار أفضل تجربة طعام في منطقتك.",
                referralAction = "EXPLORE_MAP",
                suggestedCategory = "مطاعم",
                chipLabel = "🍽️ تصفح المطاعم القريبة على الخريطة",
                estimatedCost = "حسب أصناف الوجبة"
            )
        )

        guidesList.add(
            TroubleshootingGuide(
                id = "stores_and_shopping",
                category = "متاجر وأسواق",
                keywords = listOf(
                    "متجر", "متاجر", "محل", "محلات", "سوبرماركت", "مول", "تسوق", "بقالة", "ملابس",
                    "الكترونيات", "هواتف", "أجهزة", "مواد بناء", "قطع غيار", "خضار", "لحوم", "صرافة"
                ),
                title = "🏬 دليل المتاجر والأسواق والمراكز التجارية",
                diySteps = listOf(
                    "ابحث عن المتاجر القريبة في حيك السكني حسب التصنيف المطلوب.",
                    "تصفح العروض والمنتجات المتوفرة وأسعارها المعلنة.",
                    "تواصل مع المتجر عبر المحادثة أو الهاتف للاستفسار أو حجز المنتج."
                ),
                preventiveTips = "تأكد من الحصول على فاتورة الشراء والضمان المكتوب للأجهزة والإلكترونيات.",
                referralAction = "EXPLORE_MAP",
                suggestedCategory = "متاجر",
                chipLabel = "🏬 تصفح المتاجر والأسواق المعتمدة",
                estimatedCost = "حسب المشتريات"
            )
        )

        guidesList.add(
            TroubleshootingGuide(
                id = "painting_decor",
                category = "دهان وديكور",
                keywords = listOf(
                    "دهان", "بوية", "ديكور", "جبس", "تشطيب", "سيراميك", "بلاط", "نجار", "حداد", "المنيوم", "شبابيك", "ابواب"
                ),
                title = "🎨 خدمات الدهان والديكور والتشطيبات المنزلية",
                diySteps = listOf(
                    "حدد مساحة الغرف ونوع الدهان المطلوب (بلاستيك مائي، زيتي، أو ديكوري).",
                    "عالج أي رطوبة أو شروخ في الجدران بالمعجون المقاوم قبل البدء بالطلاء.",
                    "احصل على معاينة مجانية من فني دهان معتمد لحساب كميات الجوالين وتكلفة اليد."
                ),
                preventiveTips = "تأكد من تغطية الأرضيات والأثاث بمشمعات بلاستيكية لحمايتها من رذاذ الطلاء.",
                referralAction = "CREATE_SERVICE_ORDER",
                suggestedCategory = "تشطيبات",
                chipLabel = "🎨 طلب فني دهان وديكور للمعاينة",
                estimatedCost = "أجرة اليد: 400 - 800 ريال يمني للمتر المربع"
            )
        )

        guidesList.add(
            TroubleshootingGuide(
                id = "washing_machine_appliance_repair",
                category = "صيانة غسالات وأجهزة منزلية",
                keywords = listOf("غسالة", "غساله", "صيانة الغسالة", "سعر صيانة الغسالة", "تنشيف", "تصريف الغسالة", "غسالة اتوماتيك", "ثلاجة", "أجهزة منزلية"),
                title = "🧺 تشخيص وتسعيرة صيانة الغسالات والأجهزة المنزلية",
                diySteps = listOf(
                    "تأكد من نظافة فلتر طرمبة التصريف السفلي وإزالة أي عوالق أو عملات معدنية.",
                    "افحص خرطوم التصريف الخلفي وتأكد من عدم انثنائه أو انسداده.",
                    "تأكد من توازن أرجل الغسالة على أرضية مستوية لمنع الاهتزاز العالي أثناء التنشيف.",
                    "متوسط سعر المعاينة وصيانة الغسالات في اليمن يتراوح بين 4,000 إلى 9,000 ريال يمني حسب نوع العطل وقطع الغيار."
                ),
                preventiveTips = "ينصح بتنظيف فلتر الغسالة مرة كل شهر وعدم تجاوز الوزن المسموح للملابس.",
                referralAction = "CREATE_SERVICE_ORDER",
                suggestedCategory = "صيانة أجهزة منزلية",
                chipLabel = "🛠️ طلب فني صيانة غسالات الآن",
                estimatedCost = "4,000 - 9,000 ريال يمني"
            )
        )
    }

    /**
     * معالجة الاستعلام وفهم السياق ولهجات اليمن مع دعم الكاشينج
     */
    suspend fun queryAssistant(
        prompt: String,
        currentCity: String = "صنعاء",
        isOnlineAvailable: Boolean = false,
        onResult: (AiResponse) -> Unit
    ) {
        val response = withContext(Dispatchers.Default) {
            queryAssistantSync(prompt, currentCity, isOnlineAvailable)
        }
        onResult(response)
    }

    fun queryAssistantSync(
        prompt: String,
        currentCity: String = "صنعاء",
        @Suppress("UNUSED_PARAMETER") isOnlineAvailable: Boolean = false
    ): AiResponse {
        val rawPrompt = prompt.trim()
        val cleanQuery = rawPrompt
            .replace(Regex("[\\p{So}\\p{Cn}\\p{Sk}\\p{Sm}]"), " ")
            .replace(Regex("[.,!?;:\"'()\\[\\]\\-_/\\\\#@*]"), " ")
            .trim()
        val queryLower = cleanQuery.lowercase(Locale.getDefault())
        val queryNorm = normalizeArabicInternal(queryLower)

        synchronized(queryCache) {
            if (queryCache.size > 100) {
                val keysToRemove = queryCache.keys.take(queryCache.size - 100)
                keysToRemove.forEach { queryCache.remove(it) }
            }
        }

        if (queryNorm.isBlank()) {
            return AiResponse(
                title = "مساعد دليل خدمات اليمن الذكي 🇾🇪",
                message = "حياك الله! أنا مساعدك الشخصي للبحث عن الفنيين، المحلات، العيادات، العقارات، وحل الأعطال في جميع المحافظات.",
                chipLabel = "🛠️ طلب خدمة جديدة",
                referralAction = "CREATE_SERVICE_ORDER"
            )
        }

        queryCache[queryNorm]?.let { return it }

        if (queryNorm.contains("حجز") || queryNorm.contains("طلباتي") || queryNorm.contains("حاله الطلب") || queryNorm.contains("حجوزاتي") || queryNorm.contains("وين وصل طلبي") || queryNorm.contains("تتبع")) {
            val resp = AiResponse(
                title = "📋 الاستعلام عن حالة الحجوزات والطلبات",
                message = "يمكنك متابعة حالة جميع حجوزاتك وطلباتك المباشرة ومعرفة هل تم قبولها أو وصول الفني إليك من خلال شاشة الحجوزات والطلبات.",
                chipLabel = "📋 فتح سجل حجوزاتي الآن",
                referralAction = "CHECK_BOOKINGS",
                deepLinkRoute = "bookings_screen",
                isOfflineMode = true
            )
            queryCache[queryNorm] = resp
            return resp
        }

        var bestGuideMatch: TroubleshootingGuide? = null
        var maxScore = 0
        val snapshotGuides = synchronized(guidesList) { guidesList.toList() }
        val queryTokens = queryNorm.split("\\s+".toRegex()).filter { it.length >= 2 }

        for (guide in snapshotGuides) {
            var matchCount = 0
            val guideCategoryNorm = normalizeArabicInternal(guide.category)
            if (queryNorm.contains(guideCategoryNorm) || guideCategoryNorm.contains(queryNorm)) {
                matchCount += 8
            }

            for (kw in guide.keywords) {
                val kwNorm = normalizeArabicInternal(kw.lowercase(Locale.getDefault()))
                if (queryNorm == kwNorm) {
                    matchCount += 10
                } else if (queryNorm.contains(kwNorm)) {
                    matchCount += 6
                } else if (kwNorm.contains(queryNorm) && queryNorm.length >= 3) {
                    matchCount += 5
                } else {
                    for (token in queryTokens) {
                        if (token.length >= 3 && kwNorm.contains(token)) {
                            matchCount += 3
                        }
                    }
                    if (levenshteinDistance(queryNorm, kwNorm) <= 2 && queryNorm.length >= 4) {
                        matchCount += 2
                    }
                }
            }
            if (matchCount > maxScore) {
                maxScore = matchCount
                bestGuideMatch = guide
            }
        }

        if (bestGuideMatch != null && maxScore >= 2) {
            val costText = if (bestGuideMatch.estimatedCost.isNotBlank()) " | التكلفة التقديرية: ${bestGuideMatch.estimatedCost}" else ""
            val isHighRisk = bestGuideMatch.safetyLevel.equals("HIGH", ignoreCase = true)
            val resp = AiResponse(
                title = bestGuideMatch.title,
                message = if (isHighRisk) {
                    bestGuideMatch.safetyWarning
                        ?: "⚠️ هذا العطل ينطوي على خطورة عالية. اتبع خطوات الأمان الفورية واطلب فنياً مختصاً بدلاً من الصيانة اليدوية."
                } else {
                    "إليك إرشادات معتمدة وخطوات فحص سريعة$costText:"
                },
                diySteps = if (isHighRisk) emptyList() else bestGuideMatch.diySteps,
                preventiveTips = bestGuideMatch.preventiveTips.ifEmpty { null },
                chipLabel = bestGuideMatch.chipLabel,
                suggestedCategory = bestGuideMatch.suggestedCategory,
                referralAction = bestGuideMatch.referralAction,
                deepLinkRoute = "urgent_request/${bestGuideMatch.suggestedCategory}",
                isOfflineMode = true,
                estimatedCost = bestGuideMatch.estimatedCost,
                safetyLevel = bestGuideMatch.safetyLevel,
                safetyWarning = bestGuideMatch.safetyWarning,
                immediateActions = bestGuideMatch.immediateActions
            )
            queryCache[queryNorm] = resp
            return resp
        }

        for ((kwList, answer) in faqList) {
            if (kwList.any { kw ->
                val kwNorm = normalizeArabicInternal(kw)
                queryNorm.contains(kwNorm) || kwNorm.contains(queryNorm)
            }) {
                val resp = AiResponse(
                    title = "معلومات الخدمة المعتمدة",
                    message = answer,
                    chipLabel = "🛠️ إنشاء طلب مباشر الآن",
                    referralAction = "CREATE_SERVICE_ORDER",
                    deepLinkRoute = "urgent_request_create",
                    isOfflineMode = true
                )
                queryCache[queryNorm] = resp
                return resp
            }
        }

        val defaultResp = AiResponse(
            title = "المساعد الذكي لدليل اليمن 🇾🇪",
            message = "يسعدني خدمتك بخصوص: \"$cleanQuery\" في مدينة $currentCity. يتوفر في الدليل مزودو خدمات وفنيون معتمدون ومحلات تغطي طلبك بالكامل.",
            diySteps = listOf(
                "يمكنك الضغط على '⚡ اطلب الآن' لإرسال طلب مباشر لمقدمي الخدمة المعتمدين.",
                "أو استكشاف خريطة الخدمات لمشاهدة مقدمي الخدمة والمحلات الأقرب إلى موقعك الحالي."
            ),
            chipLabel = "🛠️ إنشاء طلب لهذه الخدمة الآن",
            referralAction = "CREATE_SERVICE_ORDER",
            deepLinkRoute = "urgent_request_create",
            isOfflineMode = true
        )
        queryCache[queryNorm] = defaultResp
        return defaultResp
    }

    private fun normalizeArabicInternal(text: String): String {
        var str = text.trim().lowercase(Locale.ROOT)
        str = str.replace(Regex("[\\u064B-\\u0652]"), "") // Diacritics
        str = str.replace(Regex("[أإآ]"), "ا")
        str = str.replace("ى", "ي")
        str = str.replace("ة", "ه")
        return str
    }

    private fun levenshteinDistance(lhs: CharSequence, rhs: CharSequence): Int {
        val lhsLength = lhs.length
        val rhsLength = rhs.length
        var cost = IntArray(lhsLength + 1) { it }
        var newCost = IntArray(lhsLength + 1) { 0 }

        for (i in 1..rhsLength) {
            newCost[0] = i
            for (j in 1..lhsLength) {
                val match = if (lhs[j - 1] == rhs[i - 1]) 0 else 1
                val costReplace = cost[j - 1] + match
                val costInsert = cost[j] + 1
                val costDelete = newCost[j - 1] + 1
                newCost[j] = min(min(costInsert, costDelete), costReplace)
            }
            val swap = cost
            cost = newCost
            newCost = swap
        }
        return cost[lhsLength]
    }
}
