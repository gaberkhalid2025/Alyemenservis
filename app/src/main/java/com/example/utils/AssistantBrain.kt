package com.example.utils

import com.example.data.AdminSettingsEntity
import com.example.data.CategoryEntity
import com.example.data.JobEntity
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.screens.assistant.AssistantMessage
import java.util.Locale

data class AssistantDirectorySnapshot(
    val providers: List<ProviderEntity>,
    val stores: List<StoreEntity>,
    val properties: List<PropertyEntity>,
    val categories: List<CategoryEntity>,
    val settings: AdminSettingsEntity,
    val currentCityName: String,
    val jobs: List<JobEntity> = emptyList()
)

/**
 * 🧠 AssistantBrain
 * واجهة موحّدة لمحرك المساعد الذكي تمنع الازدواجية وتضمن أولوية تحذيرات السلامة العالية.
 */
interface AssistantBrain {
    suspend fun answer(
        prompt: String,
        isOnline: Boolean,
        snapshot: AssistantDirectorySnapshot
    ): AssistantMessage
}

/**
 * 🇾🇪 LocalGuideBrain
 * محرك موحد يجمع اللهجة اليمنية، أدلة AiAssistantEngine المعتمدة، وبحث الدليل المحلي
 * بدون أي استهلاك لحصة Firebase Spark أو مفاتيح مدفوعة مهما زاد عدد المستخدمين.
 */
class LocalGuideBrain(
    private val engine: AiAssistantEngine?
) : AssistantBrain {

    private val yemeniDialectMap = linkedMapOf(
        "ابغى" to "اريد",
        "ابا" to "اريد",
        "باغي" to "اريد",
        "اشتي" to "اريد",
        "شتي" to "اريد",
        "اشتيك" to "اريد",
        "ايش" to "ما",
        "ماهو" to "ما",
        "فين" to "اين",
        "وين" to "اين",
        "بكم" to "ما سعر",
        "بكام" to "ما سعر",
        "عفش" to "نقل اثاث وعفش",
        "نقل اثاث" to "نقل اثاث ونظافة",
        "نظافه" to "نظافة وتنظيف",
        "تنظيف" to "نظافة وتنظيف",
        "غسيل" to "نظافة وتنظيف غسيل",
        "ثلاجه" to "صيانة ثلاجات",
        "غساله" to "صيانة غسالات",
        "سخان" to "صيانة سخانات",
        "مكيف" to "صيانة تكييف وتبريد",
        "بزبوز" to "سباك حنفية",
        "دينمو" to "سباك ماطور ماء",
        "ماطور" to "ماطور ماء سباك",
        "كهربا" to "كهربائي",
        "طاقه شمسيه" to "كهرباء وطاقة شمسية",
        "الواح شمسية" to "طاقة شمسية",
        "انفرتر" to "طاقة شمسية وانفرتر",
        "بنشر" to "ميكانيكي وبنشر متنقل",
        "بنشري" to "بنشري اطارات وبنشر",
        "ميكانيكي" to "ميكانيكي سيارات متنقل",
        "سطحه" to "سطحة وسحب سيارات",
        "سمكري" to "سمكري سيارات",
        "صيدليه" to "صيدلية",
        "دواء" to "صيدلية",
        "علاج" to "صيدلية",
        "دكتور" to "مركز طبي وعيادة",
        "مستشفى" to "مركز طبي",
        "عياده" to "مركز طبي",
        "شقه" to "شقة عقار",
        "بيت" to "منزل عقار",
        "عمارة" to "عقار",
        "حوش" to "عقار",
        "وظيفه" to "وظائف وفرص عمل",
        "شغل" to "وظائف وفرص عمل",
        "دهان" to "دهان وديكور وتشطيب",
        "بويه" to "دهان وبوية وتشطيب",
        "جبس" to "ديكور وجبس وتشطيب",
        "سيراميك" to "بلاط وسيراميك",
        "حده" to "صنعاء حدة",
        "السبعين" to "صنعاء السبعين",
        "شميله" to "صنعاء شميلة",
        "التحرير" to "صنعاء التحرير",
        "مذبح" to "صنعاء مذبح",
        "الستين" to "صنعاء الستين"
    )

    fun translateDialect(rawQuery: String): String {
        var translated = normalizeArabic(rawQuery)
        yemeniDialectMap.forEach { (dialect, standard) ->
            if (translated.contains(dialect)) {
                translated = translated.replace(dialect, standard)
            }
        }
        return translated
    }

    override suspend fun answer(
        prompt: String,
        isOnline: Boolean,
        snapshot: AssistantDirectorySnapshot
    ): AssistantMessage = answerSync(prompt, isOnline, snapshot)

    fun answerSync(
        prompt: String,
        isOnline: Boolean,
        snapshot: AssistantDirectorySnapshot
    ): AssistantMessage {
        val cleanPrompt = prompt
            .replace(Regex("[\\p{So}\\p{Cn}\\p{Sk}\\p{Sm}]"), " ")
            .trim()
        val resp: AiResponse? = engine?.queryAssistantSync(
            prompt = cleanPrompt,
            currentCity = snapshot.currentCityName.ifBlank { "صنعاء" },
            isOnlineAvailable = isOnline
        )

        val matchedEntities = findMatchingEntities(cleanPrompt, snapshot)
        if (resp != null && (hasRichGuideContent(resp) || resp.message.isNotBlank())) {
            val isHigh = resp.safetyLevel.equals("HIGH", ignoreCase = true)
            val sb = StringBuilder()
            if (isHigh) {
                sb.append("🚨 *${resp.title}*\n\n")
                resp.safetyWarning?.let { sb.append("⚠️ $it\n\n") }
                if (resp.immediateActions.isNotEmpty()) {
                    sb.append("🛡️ خطوات الأمان الفورية:\n")
                    resp.immediateActions.forEachIndexed { idx, act -> sb.append("${idx + 1}. $act\n") }
                }
            } else {
                sb.append("🤖 *${resp.title}*\n\n")
                if (resp.message.isNotBlank()) sb.append("${resp.message}\n\n")
                if (resp.diySteps.isNotEmpty()) {
                    sb.append("📋 خطوات الإرشاد والفحص السريع:\n")
                    resp.diySteps.forEachIndexed { idx, step -> sb.append("${idx + 1}. $step\n") }
                }
            }
            resp.preventiveTips?.takeIf { it.isNotBlank() }?.let { sb.append("\n💡 نصيحة وقائية: $it\n") }
            resp.estimatedCost?.takeIf { it.isNotBlank() }?.let { sb.append("\n💰 التكلفة التقديرية: $it\n") }

            val related = if (matchedEntities.isNotEmpty()) matchedEntities else findProvidersForCategory(resp.suggestedCategory.orEmpty(), snapshot.providers)
            if (related.isNotEmpty()) {
                sb.append("\n👇 عثرت لك على نتائج معتمدة في دليلك:")
            }
            return AssistantMessage(
                text = sb.toString().trim(),
                isUser = false,
                matchedEntities = related,
                safetyLevel = resp.safetyLevel,
                safetyWarning = resp.safetyWarning,
                immediateActions = resp.immediateActions
            )
        }

        return buildDirectoryOrFaqFallback(cleanPrompt, matchedEntities, snapshot)
    }

    fun detectSafetyInfo(prompt: String, currentCityName: String): AiResponse? {
        val cleanPrompt = prompt
            .replace(Regex("[\\p{So}\\p{Cn}\\p{Sk}\\p{Sm}]"), " ")
            .trim()
        val resp = engine?.queryAssistantSync(
            prompt = cleanPrompt,
            currentCity = currentCityName.ifBlank { "صنعاء" },
            isOnlineAvailable = false
        ) ?: return null
        return if (resp.safetyLevel.equals("HIGH", ignoreCase = true)) resp else null
    }

    fun findRelevantEntities(prompt: String, snapshot: AssistantDirectorySnapshot): List<Any> {
        val cleanPrompt = prompt
            .replace(Regex("[\\p{So}\\p{Cn}\\p{Sk}\\p{Sm}]"), " ")
            .trim()
        val matched = findMatchingEntities(cleanPrompt, snapshot)
        if (matched.isNotEmpty()) return matched
        val guideResp = engine?.queryAssistantSync(
            prompt = cleanPrompt,
            currentCity = snapshot.currentCityName.ifBlank { "صنعاء" },
            isOnlineAvailable = false
        )
        val cat = guideResp?.suggestedCategory.orEmpty()
        return if (cat.isNotBlank()) findProvidersForCategory(cat, snapshot.providers) else emptyList()
    }

    private fun hasRichGuideContent(resp: AiResponse): Boolean {
        val isSpecific = resp.title.startsWith("📋") || resp.title.contains("دليل") || resp.title == "معلومات الخدمة المعتمدة"
        return resp.safetyLevel.equals("HIGH", ignoreCase = true) ||
            resp.diySteps.isNotEmpty() ||
            resp.immediateActions.isNotEmpty() ||
            !resp.estimatedCost.isNullOrBlank() ||
            (isSpecific && resp.message.isNotBlank()) ||
            !resp.suggestedCategory.isNullOrBlank()
    }

    private fun isProviderEligible(p: ProviderEntity): Boolean {
        val status = p.subscriptionStatus.uppercase(Locale.ROOT)
        return !p.isBlocked && !p.isDeleted && (
            status == "APPROVED" || status == "ACCEPTED" || status == "ACTIVE" || p.isVerified
        )
    }

    private fun findProvidersForCategory(catRaw: String, providers: List<ProviderEntity>): List<Any> {
        val cat = normalizeArabic(catRaw)
        if (cat.isBlank()) return emptyList()
        return providers.filter { p ->
            isProviderEligible(p) && (
                normalizeArabic(p.profession).contains(cat) ||
                    normalizeArabic(p.specialization).contains(cat) ||
                    cat.contains(normalizeArabic(p.profession)) ||
                    cat.contains(normalizeArabic(p.specialization))
            )
        }.take(3)
    }

    private fun extractSearchTokens(normalizedPrompt: String, translatedPrompt: String): List<String> {
        val stopWords = setOf(
            "اريد", "احتاج", "ابحث", "عن", "في", "من", "الي", "على", "مع", "هل",
            "كيف", "كم", "ما", "هو", "هي", "اقرب", "افضل", "احسن", "فوري", "لو", "سمحت"
        )
        return (normalizedPrompt + " " + translatedPrompt)
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.length >= 3 && it !in stopWords }
            .distinct()
    }

    private fun findMatchingEntities(prompt: String, snapshot: AssistantDirectorySnapshot): List<Any> {
        val qNorm = normalizeArabic(prompt)
        val translated = translateDialect(prompt)
        val tokens = extractSearchTokens(qNorm, translated)
        val matched = mutableListOf<Any>()

        val professions = listOf(
            "سباك", "كهربا", "دهان", "نجار", "حداد", "خياط", "سائق", "مصلح",
            "صيانه", "فني", "مهندس", "تكييف", "تبريد", "بناء", "مقاول", "طبيب",
            "تنظيف", "ميكانيك", "غساله", "غسالات", "ثلاجه", "انفرتر", "شمسيه",
            "نقل", "اثاث", "عفش", "نظافه", "بنشر", "بنشري", "سطحه", "سحب",
            "ديكور", "بويه", "جبس", "سيراميك", "بلاط", "دكتور", "عياده", "صيدليه"
        )
        if (professions.any { qNorm.contains(it) || translated.contains(it) }) {
            matched.addAll(snapshot.providers.filter { p ->
                isProviderEligible(p) && run {
                    val pName = normalizeArabic(p.name)
                    val pProf = normalizeArabic(p.profession)
                    val pSpec = normalizeArabic(p.specialization)
                    val pArea = normalizeArabic(p.area)
                    pName.contains(qNorm) ||
                        (pProf.isNotBlank() && (pProf.contains(qNorm) || qNorm.contains(pProf) || translated.contains(pProf))) ||
                        (pSpec.isNotBlank() && (pSpec.contains(qNorm) || qNorm.contains(pSpec) || translated.contains(pSpec))) ||
                        tokens.any { tok -> pProf.contains(tok) || pSpec.contains(tok) || pName.contains(tok) || pArea.contains(tok) }
                }
            }.take(3))
        }

        val storeKeys = listOf("مطعم", "اكل", "غداء", "عشاء", "كافيه", "قهوه", "محل", "متجر", "سوبر", "مول", "مركز تجاري", "صيدليه", "مستشفى", "عياده", "طبي")
        if (storeKeys.any { qNorm.contains(it) || translated.contains(it) } || qNorm.contains("شراء")) {
            matched.addAll(snapshot.stores.filter { s ->
                !s.isBlocked && !s.isDeleted && s.isApproved && run {
                    val sName = normalizeArabic(s.name)
                    val sDesc = normalizeArabic(s.description)
                    sName.contains(qNorm) || sDesc.contains(qNorm) ||
                        storeKeys.any { k -> qNorm.contains(k) && (sName.contains(k) || sDesc.contains(k)) } ||
                        tokens.any { tok -> sName.contains(tok) || sDesc.contains(tok) }
                }
            }.take(3))
        }

        if (qNorm.contains("بيت") || qNorm.contains("شقه") || qNorm.contains("عقار") || qNorm.contains("ايجار") || qNorm.contains("بيع")) {
            matched.addAll(snapshot.properties.filter { pr ->
                !pr.isBlocked && !pr.isDeleted && pr.isApproved && run {
                    val pTitle = normalizeArabic(pr.title)
                    val pDesc = normalizeArabic(pr.description)
                    pTitle.contains(qNorm) || pDesc.contains(qNorm) ||
                        tokens.any { tok -> pTitle.contains(tok) || pDesc.contains(tok) }
                }
            }.take(3))
        }

        val jobKeys = listOf("وظيف", "وظايف", "وظائف", "توظيف", "شاغر", "شواغر", "عمل", "راتب", "فرصه عمل")
        val wantsJobs = jobKeys.any { qNorm.contains(it) || translated.contains(it) }
        if (wantsJobs) {
            val activeJobs = snapshot.jobs.filter { j ->
                !j.isDeleted && !j.isBlocked && j.isApproved && j.isActive
            }
            val specificJobs = activeJobs.filter { j ->
                val jTitle = normalizeArabic(j.title)
                val jComp = normalizeArabic(j.companyName)
                val jDesc = normalizeArabic(j.description)
                jTitle.contains(qNorm) || jComp.contains(qNorm) || jDesc.contains(qNorm) ||
                    tokens.any { tok ->
                        !jobKeys.any { tok.contains(it) } && (jTitle.contains(tok) || jComp.contains(tok) || jDesc.contains(tok))
                    }
            }
            matched.addAll((if (specificJobs.isNotEmpty()) specificJobs else activeJobs).take(3))
        }
        return matched.distinct()
    }

    private fun buildDirectoryOrFaqFallback(
        prompt: String,
        matchedEntities: List<Any>,
        snapshot: AssistantDirectorySnapshot
    ): AssistantMessage {
        val qNorm = normalizeArabic(prompt)
        if ((qNorm.contains("غساله") || qNorm.contains("غسالات")) &&
            (qNorm.contains("سعر") || qNorm.contains("كم") || qNorm.contains("تكلفه") || qNorm.contains("صيانه"))
        ) {
            return AssistantMessage(
                text = "🧺 متوسط تكلفة معاينة وصيانة الغسالات في دليل خدمات اليمن يتراوح بين 4,000 إلى 9,000 ريال يمني (حسب نوع الغسالة والعطل وقطع الغيار). يمكنك طلب فني صيانة غسالات معتمد للمعاينة المباشرة!",
                isUser = false,
                matchedEntities = matchedEntities
            )
        }

        if (matchedEntities.isNotEmpty()) {
            val sb = StringBuilder("🔍 عثرت لك على النتائج التالية في دليل خدمات اليمن:\n\n")
            matchedEntities.forEachIndexed { index, ent ->
                when (ent) {
                    is ProviderEntity -> {
                        val catName = snapshot.categories.find { it.id == ent.categoryId }?.name ?: ent.profession
                        sb.append("${index + 1}. *${ent.name}* (فني) | $catName\n")
                        sb.append("   📍 ${ent.area} | ⭐ ${ent.rating} | ${if (ent.isAvailable) "🟢 متاح" else "🔴 مشغول"}\n\n")
                    }
                    is StoreEntity -> {
                        sb.append("${index + 1}. *${ent.name}* (متجر/منشأة)\n")
                        sb.append("   📍 ${ent.localNeighborhood.ifBlank { ent.cityId }} | ⭐ ${ent.rating}\n\n")
                    }
                    is PropertyEntity -> {
                        sb.append("${index + 1}. *${ent.title}* (عقار)\n")
                        sb.append("   📍 ${ent.localNeighborhood.ifBlank { ent.cityId }} | 💰 ${ent.price} ${ent.currency}\n\n")
                    }
                    is JobEntity -> {
                        sb.append("${index + 1}. *${ent.title}* (${ent.companyName.ifBlank { "فرصة عمل" }})\n")
                        sb.append("   📍 ${ent.address.ifBlank { ent.cityId }} | 💼 ${ent.jobType} | 💰 ${ent.salary.ifBlank { "يحدد عند المقابلة" }}\n\n")
                    }
                }
            }
            sb.append("💡 انقر على البطاقة بالأسفل لمزيد من التفاصيل!")
            return AssistantMessage(text = sb.toString(), isUser = false, matchedEntities = matchedEntities)
        }

        val mathResult = evaluateSimpleExpression(prompt)
        if (mathResult != null) {
            return AssistantMessage(
                text = "🧮 نتيجة العملية الحسابية:\n*$mathResult*",
                isUser = false,
                matchedEntities = emptyList()
            )
        }

        val isSupportContact = qNorm.contains("رقم") || qNorm.contains("اتصال") ||
            qNorm.contains("دعم") || qNorm.contains("تواصل") || qNorm.contains("واتساب")
        val isJoinRequest = qNorm.contains("تسجيل") || qNorm.contains("انضم") || qNorm.contains("حساب")
        val isPriceInfo = qNorm.contains("سعر") || qNorm.contains("رسوم") || qNorm.contains("مجاني")
        val isMapFeature = qNorm.contains("خريطه") || qNorm.contains("موقع") || qNorm.contains("gps")

        val textResult = when {
            qNorm.contains("مرحبا") || qNorm.contains("السلام") || qNorm.contains("هلا") || qNorm.contains("صباح") || qNorm.contains("مساء") || qNorm.contains("كيف حال") -> {
                "أهلاً وسهلاً بك في دليل خدمات اليمن 🇾🇪! أنا مساعدك الذكي المدمج لمساعدتك في الإجابة على أسئلتك والوصول لأفضل الفنيين، المحلات، العيادات، المطاعم، والعقارات في ثوانٍ. تفضل بسؤالي في أي موضوع!"
            }
            qNorm.contains("من انت") || qNorm.contains("ايش تعمل") || qNorm.contains("ماذا تفعل") || qNorm.contains("تقدر") -> {
                "🤖 أنا المساعد الذكي الشامل لتطبيق «كل خدمات اليمن»:\n• أُجيب عن أسئلتك العامة والتقنية والحياتية واليومية.\n• أفهم اللهجات اليمنية وأرشدك لخطوات الصيانة والسلامة.\n• أرشّح لك أقرب الفنيين، المتاجر، المطاعم، المراكز الطبية، العقارات، والوظائف المعتمدة في مدينتك."
            }
            qNorm.contains("نقل") || qNorm.contains("عفش") || qNorm.contains("اثاث") || qNorm.contains("نظاف") || qNorm.contains("تنظيف") -> {
                "🚚 خدمات نقل الأثاث والعفش والنظافة في دليل خدمات اليمن:\n- يتوفر لدينا سيارات نقل مجهزة (دينات ودبابات) مع عمالة فنية لفك وتغليف وتركيب الأثاث بأمان.\n- كما تتوفر فرق نظافة متخصصة للشقق والفلل بعد التشطيب أو دورياً، مع غسيل السجاد والكنب.\n- متوسط التكلفة: نقل العفش (15,000 - 35,000 ريال) والنظافة (8,000 - 20,000 ريال).\nاضغط على '⚡ اطلب الآن' لإرسال طلب فوري لمقدمي الخدمة!"
            }
            qNorm.contains("بنشر") || qNorm.contains("ميكانيك") || qNorm.contains("سيار") || qNorm.contains("سطح") || qNorm.contains("بطاري") -> {
                "🚗 طوارئ السيارات والبنشر المتنقل:\n- تتوفر خدمات بنشر متنقل، تبديل بطاريات، اشتراك كهربائي، وفحص ميكانيكي سريع في موقعك.\n- يمكنك طلب سطحة لسحب سيارتك لأقرب ورشة معتمدة عبر الضغط على '⚡ اطلب الآن'."
            }
            isSupportContact -> {
                "📱 للتواصل المباشر والآمن مع الدعم الفني للدليل:\n- هاتف الإدارة: *${snapshot.settings.supportPhone}*\n- واتساب الدعم الفني المباشر: *${snapshot.settings.supportWhatsapp}*\nنحن هنا لخدمتك على مدار الساعة!"
            }
            isJoinRequest -> {
                "📝 للانضمام كفني محترف أو صاحب متجر/خدمة في الدليل وعرض خدماتك مجاناً، يرجى فتح القائمة الجانبية للتطبيق واختيار 'طلب الانضمام' وتعبئة البيانات!"
            }
            isPriceInfo || qNorm.contains("تكلفه") -> {
                "💰 استخدام تطبيق دليل خدمات اليمن مجاني تماماً للبحث وتصفح الفنيين والمحلات. أسعار المعاينة والصيانة تبدأ من 3,000 ريال يمني وتحدد التكلفة الإجمالية للعمل بالتراضي المباشر."
            }
            isMapFeature || qNorm.contains("رادار") -> {
                "🗺️ يمكنك النقر على 'خريطة الخدمات' لعرض مواقع مقدمي الخدمات القريبين منك جغرافياً وبلاغات الطريق دون استهلاك يذكر للبيانات!"
            }
            qNorm.contains("عدن") || qNorm.contains("صنعاء") || qNorm.contains("تعز") || qNorm.contains("حضرموت") || qNorm.contains("الحديده") || qNorm.contains("اب") || qNorm.contains("مارب") || qNorm.contains("ذمار") -> {
                "🇾🇪 دليل خدمات اليمن يغطي جميع المحافظات والمناطق اليمنية الرئيسية لتسهيل العثور على أقرب فني ومحل ومركز طبي معتمد في منطقتك السكنية!"
            }
            qNorm.contains("طوارئ") || qNorm.contains("اسعاف") || qNorm.contains("دفاع") || qNorm.contains("حريق") || qNorm.contains("شرطه") || qNorm.contains("نجده") || qNorm.contains("191") || qNorm.contains("195") || qNorm.contains("199") -> {
                YemenEmergencyNumbers.formattedList()
            }
            qNorm.contains("دفع") || qNorm.contains("كاش") || qNorm.contains("فلوس") || qNorm.contains("محفظه") -> {
                "💳 يتيح تطبيقنا الدفع نقداً (كاش) مباشرة للفني، أو عبر المحافظ الإلكترونية اليمنية المعتمدة بالتنسيق المباشر مع مقدم الخدمة."
            }
            qNorm.contains("تقييم") || qNorm.contains("شكوى") || qNorm.contains("شكاوى") || qNorm.contains("سيء") -> {
                "⭐ نحن نهتم بجودة الخدمات جداً! يمكنك تقييم الفني بنجوم وتوضيح تجربتك بعد إتمام الطلب مباشرة من شاشة الحجوزات، أو مراسلة الدعم الفني وسنتابع الشكوى فوراً."
            }
            qNorm.contains("صح") || qNorm.contains("مرض") || qNorm.contains("علاج") || qNorm.contains("الم ") || qNorm.contains("صداع") || qNorm.contains("حمى") -> {
                "🩺 إرشاد صحي سريع:\n• للشكاوى البسيطة احرص على شرب السوائل والراحة الكافية وتجنب تناول أدوية بدون استشارة طبية.\n• إذا ظهرت أعراض شديدة (ألم صدر، ضيق تنفس، حرارة مرتفعة مستمرة، أو دوخة حادة)، اتصل فوراً بالإسعاف (*${YemenEmergencyNumbers.AMBULANCE}*) أو عمليات الطوارئ (*${YemenEmergencyNumbers.POLICE_OPERATIONS}*) أو توجه لأقرب مركز طبي من قسم «المراكز الطبية» في التطبيق.\n• ${YemenEmergencyNumbers.DISCLAIMER}"
            }
            qNorm.contains("برمج") || qNorm.contains("تطبيق") || qNorm.contains("هاتف") || qNorm.contains("انترنت") || qNorm.contains("واي فاي") || qNorm.contains("جوال") -> {
                "💻 إرشاد تقني سريع:\n• لتحسين أداء الهاتف والاتصال: أعد تشغيل الراوتر أو بدّل لنطاق شبكة أكثر استقراراً، وتأكد من تحديث التطبيقات وإغلاق العمليات الخلفية غير المستخدمة.\n• وإذا احتجت فني صيانة جوالات، لابتوب، أو شبكات قريب منك، يمكنك البحث باسم الخدمة أو طلب فني تقني مباشر من الشاشة الرئيسية."
            }
            qNorm.contains("طبخ") || qNorm.contains("اكله") || qNorm.contains("وصفه") || qNorm.contains("سلت") || qNorm.contains("مندي") || qNorm.contains("عشاء") -> {
                "🍲 قسم المأكولات والمطاعم:\n• لتحضير وجبة منزلية سريعة ومتوازنة: ابدأ بتتبيل البروتين بالكمون والكزبرة والثوم والليمون، واطهه على نار هادئة للحفاظ على النكهة.\n• كما يمكنك تصفح «المطاعم والكافيهات» في التطبيق للوصول لأقرب المطاعم الشعبية والحديثة وطلب وجبتك مباشرة!"
            }
            qNorm.contains("مشروع") || qNorm.contains("تجاره") || qNorm.contains("تسويق") || qNorm.contains("مبيعات") || qNorm.contains("دخل") -> {
                "📈 نصائح عملية لنجاح مشروعك التجاري:\n1. ابدأ بدراسة احتياج منطقتك الفعلية وتكاليف التشغيل الشهرية بدقة.\n2. ركّز على سرعة الاستجابة وجودة الخدمة الأولى لبناء سمعة وتقييمات ممتازة.\n3. يمكنك تسجيل متجرك أو خدمتك مجاناً في دليل خدمات اليمن لزيادة وصول العملاء إليك يومياً."
            }
            qNorm.contains("دراسه") || qNorm.contains("اختبار") || qNorm.contains("امتحان") || qNorm.contains("مذاكره") || qNorm.contains("انجليزي") -> {
                "📚 نصائح ذكية للمذاكرة والتعلّم:\n• استخدم تقنية بومودورو (25 دقيقة تركيز + 5 دقائق راحة) وقسّم المنهج إلى أهداف يومية قصيرة.\n• راجع الملخصات قبل النوم مباشرة وحل نماذج أسئلة عملية لترسيخ الفهم."
            }
            qNorm.contains("صلاه") || qNorm.contains("قران") || qNorm.contains("دعاء") || qNorm.contains("صيام") || qNorm.contains("زكاه") -> {
                "🕌 إرشاد إيماني عام:\n• المحافظة على الصلوات الخمس في أوقاتها والأذكار اليومية (الصباح والمساء) من أعظم أسباب الطمأنينة والبركة.\n• في أحكام العبادات والزكاة التفصيلية يُنصح بسؤال أهل العلم الموثوقين أو مراجعة الفتاوى الرسمية في منطقتك."
            }
            qNorm.contains("ترجم") || qNorm.contains("رساله") || qNorm.contains("صياغ") || qNorm.contains("سيره ذاتيه") || qNorm.contains("cv") -> {
                "✍️ مساعدة الصياغة والكتابة الاحترافية:\n• لكتابة رسالة رسمية أو سيرة ذاتية قوية: ابدأ بعنوان واضح ومباشر، ثم أبرز المهارات والخبرات العملية بالأرقام، واختم ببيانات التواصل وموعد جاهزيتك.\n• عند توفر الإنترنت، أعد إرسال النص أو الجملة التي تريد ترجمتها أو صياغتها وسأكتبها لك كاملة بالصيغة المطلوبة فوراً!"
            }
            qNorm.contains("عقد") || qNorm.contains("قانون") || qNorm.contains("ايجار") || qNorm.contains("ضمان") || qNorm.contains("فاتوره") -> {
                "⚖️ نصيحة توثيق التعاملات والحقوق:\n• احرص دائماً على توثيق أي اتفاق صيانة أو بيع أو إيجار بفاتورة أو محادثة مكتوبة تتضمن: المبلغ، المواصفات، مدة الضمان، وتاريخ التسليم.\n• يمكنك الاحتفاظ بنسخة طلباتك وسجل الدردشة داخل التطبيق كمرجع منظم لأي تعامل."
            }
            qNorm.contains("طاقه") || qNorm.contains("شمسيه") || qNorm.contains("انفرتر") || qNorm.contains("بطاريه") || qNorm.contains("الواح") -> {
                "☀️ نصائح إطالة عمر منظومة الطاقة الشمسية:\n• لا تفرّغ البطاريات لأقل من 50% (للجل/الأسيد)، ونظّف الألواح دورياً من الغبار لرفع الكفاءة حتى 20%.\n• تجنّب تشغيل الأحمال الثقيلة (غسالة/مكواة/سخان) معاً وقت الغروب؛ وعند ظهور أي رمز عطل على الإنفرتر اطلب فني طاقة شمسية من الدليل."
            }
            else -> {
                val city = snapshot.currentCityName.ifBlank { "مدينتك" }
                val providersCount = snapshot.providers.count { !it.isDeleted && !it.isBlocked }
                val storesCount = snapshot.stores.count { !it.isDeleted && !it.isBlocked }
                "🤖 إرشاد المساعد الذكي حول: «$prompt»\n" +
                    "• أعمل حالياً بالوضع الذكي المحلي السريع؛ وفي دليلك بمدينة ($city) يتوفر حالياً **$providersCount** فنياً و**$storesCount** متجراً ومنشأة معتمدة.\n" +
                    "• يمكنك سؤالي باللهجة اليمنية أو الفصحى عن الصيانة، الأسعار التقديرية، العمليات الحسابية، الطوارئ، الصحة، المشاريع، أو كتابة التخصص المطلوب (سباك، كهربائي، طاقة شمسية، عيادة، مطعم، عقار، وظيفة) وسأعرض لك النتائج فوراً."
            }
        }
        return AssistantMessage(text = textResult, isUser = false, matchedEntities = emptyList())
    }

    private fun evaluateSimpleExpression(raw: String): String? {
        val cleaned = raw.replace("×", "*").replace("÷", "/").replace("=", " ")
        val match = Regex("(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/])\\s*(-?\\d+(?:\\.\\d+)?)").find(cleaned) ?: return null
        val a = match.groupValues[1].toDoubleOrNull() ?: return null
        val op = match.groupValues[2]
        val b = match.groupValues[3].toDoubleOrNull() ?: return null
        val res = when (op) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            "/" -> if (b != 0.0) a / b else return null
            else -> return null
        }
        return if (res % 1.0 == 0.0 && kotlin.math.abs(res) < 1e15) {
            res.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", res).trimEnd('0').trimEnd('.')
        }
    }

    companion object {
        fun normalizeArabic(text: String): String {
            var str = text.trim().lowercase(Locale.ROOT)
            str = str.replace(Regex("[\\u064B-\\u0652]"), "")
            str = str.replace(Regex("[أإآ]"), "ا")
            str = str.replace("ى", "ي")
            str = str.replace("ة", "ه")
            return str
        }
    }
}
