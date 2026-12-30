package com.example.utils

import com.example.data.JobEntity
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

/**
 * 🌟 GeminiAssistantService
 * خدمة المساعد الذكي عبر Firebase AI Logic (`Firebase.ai`) مع البث الحي (Streaming)،
 * دعم الحوار متعدد الجولات (Multi-turn)، والتحويل التلقائي بين النماذج المجانية بدون أي مفاتيح API مدفوعة.
 */
object GeminiAssistantService {

    private const val TAG = "GeminiAssistantService"
    private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L
    private const val MAX_HISTORY_TURNS = 12

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    private val assistantSystemInstruction: Content by lazy {
        content {
            text(
                """
                أنت «المساعد الذكي الشامل» داخل تطبيق «كل خدمات اليمن».
                مهمتك أن تكون مساعداً ذكياً متمكناً ومفيداً للغاية لأي مستخدم وفي أي سؤال:
                1. أجب بدقة ووضوح وعمق على **جميع الأسئلة العامة والمتخصصة** (معرفة عامة، تقنية وبرمجة، طب وتوعية صحية، تعليم، رياضيات وفيزياء، طبخ، تجارة وإدارة مشاريع، سيارات، صيانة منزلية، ترجمة، صياغة نصوص، واستشارات يومية) باللغة العربية الفصيحة السلسة أو بلغة المستخدم نفسها إذا سأل بالإنجليزية أو غيرها.
                2. افهم اللهجات اليمنية بجميع مناطقها بطلاقة (مثل: أشتي، باغي، بزبوز، دينمو/ماطور، انفرتر، بنشري، سطحة، حوش، عمارة...) وأجب بشكل ودود ومباشر دون أي ردود قوالب مكررة.
                3. عند تزويدك بـ «سياق الدليل الحي في التطبيق»، ادمج الإرشاد الذكي مع ترشيح مقدمي الخدمات أو المتاجر أو العيادات أو العقارات أو الوظائف الفعلية المذكورة في السياق فقط (لا تخترع أبداً أسماء أو أرقام هواتف أو أسعار غير حقيقية)، وأشر للمستخدم بإمكانية النقر على البطاقات أسفل الرد للدردشة أو العرض على الخريطة أو الطلب الفوري.
                4. في أعطال الكهرباء المنزلية، ألواح الطاقة الشمسية والإنفرتر، تسربات الغاز، أو الطوارئ الطبية الحرجة: ابدأ فوراً بتحذيرات السلامة، ولا تنصح أبداً بتفكيك القواطع أو الأسلاك الحية يدوياً، واذكر أرقام الطوارئ في اليمن عند الحاجة (الدفاع المدني 191، طوارئ الكهرباء 195، المياه 192، الإسعاف 199).
                5. قدّم إجابات منظمة بعناوين واضحة أو نقاط مختصرة يسهل قراءتها على شاشة الهاتف.
                """.trimIndent()
            )
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.6f
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = assistantSystemInstruction
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen defaults to HIGH thinking and rejects MINIMAL with HTTP 400; LOW keeps latency low.
        createModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            com.example.utils.SafeLog.warn(TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out; failing over to $FALLBACK_MODEL_NAME", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                com.example.utils.SafeLog.warn(TAG, "Primary model ($PRIMARY_MODEL_NAME) non-transient failure (${e.javaClass.simpleName}); aborting fallback", e)
                throw e
            }
            com.example.utils.SafeLog.warn(TAG, "Primary model ($PRIMARY_MODEL_NAME) transient failure; failing over to $FALLBACK_MODEL_NAME", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    /**
     * بث الرد عبر Firebase AI Logic مع دعم سياق الحوار وسياق الدليل الحي في التطبيق.
     */
    suspend fun streamAssistantReply(
        userPrompt: String,
        historyTurns: List<Pair<Boolean, String>>,
        snapshot: AssistantDirectorySnapshot,
        matchedEntities: List<Any>,
        onStreamChunk: (String) -> Unit
    ): String {
        val sdkHistory = buildSdkHistory(historyTurns)
        val enrichedPrompt = buildEnrichedPrompt(userPrompt, snapshot, matchedEntities)

        return runWithFallback { model ->
            val chat = model.startChat(history = sdkHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onStreamChunk(accumulated.toString())
                }
            }
            accumulated.toString().trim()
        }
    }

    private fun buildSdkHistory(historyTurns: List<Pair<Boolean, String>>): List<Content> {
        val sanitized = mutableListOf<Pair<Boolean, String>>()
        for ((isUser, text) in historyTurns.takeLast(MAX_HISTORY_TURNS)) {
            val clean = text.trim()
            if (clean.isBlank()) continue
            // Ensure leading turn is user and avoid consecutive same-role turns if malformed
            if (sanitized.isEmpty() && !isUser) continue
            if (sanitized.isNotEmpty() && sanitized.last().first == isUser) {
                val prev = sanitized.removeAt(sanitized.lastIndex)
                sanitized.add(isUser to "${prev.second}\n$clean")
            } else {
                sanitized.add(isUser to clean)
            }
        }
        if (sanitized.isNotEmpty() && sanitized.last().first) {
            sanitized.removeAt(sanitized.lastIndex)
        }
        return sanitized.map { (isUser, msgText) ->
            content(role = if (isUser) "user" else "model") {
                text(msgText)
            }
        }
    }

    internal fun buildEnrichedPrompt(
        userPrompt: String,
        snapshot: AssistantDirectorySnapshot,
        matchedEntities: List<Any>
    ): String {
        val sb = StringBuilder()
        sb.append("سؤال المستخدم:\n").append(userPrompt.trim()).append("\n\n")
        sb.append("---\nسياق الدليل الحي في التطبيق (استخدمه فقط إذا كان السؤال متعلقاً بالخدمات أو الأماكن أو التواصل):\n")
        sb.append("- المدينة المحددة للمستخدم: ").append(snapshot.currentCityName.ifBlank { "صنعاء" }).append("\n")
        sb.append("- إجمالي السجلات المعتمدة المتاحة: فنيون=${snapshot.providers.count { !it.isDeleted && !it.isBlocked }}, ")
        sb.append("متاجر ومطاعم وعيادات=${snapshot.stores.count { !it.isDeleted && !it.isBlocked }}, ")
        sb.append("عقارات=${snapshot.properties.count { !it.isDeleted && !it.isBlocked }}, ")
        sb.append("وظائف=${snapshot.jobs.count { !it.isDeleted && !it.isBlocked && it.isActive }}\n")

        if (snapshot.settings.supportPhone.isNotBlank() || snapshot.settings.supportWhatsapp.isNotBlank()) {
            sb.append("- دعم التطبيق: هاتف=${snapshot.settings.supportPhone.ifBlank { "غير محدد" }}, واتساب=${snapshot.settings.supportWhatsapp.ifBlank { "غير محدد" }}\n")
        }

        val categoryNames = snapshot.categories.take(15).joinToString("، ") { it.name }.trim()
        if (categoryNames.isNotBlank()) {
            sb.append("- أقسام الخدمات: ").append(categoryNames).append("\n")
        }

        if (matchedEntities.isNotEmpty()) {
            sb.append("- نتائج مطابقة من قاعدة البيانات ستظهر للمستخدم كبطاقات تفاعلية أسفل ردك:\n")
            matchedEntities.take(5).forEachIndexed { idx, entity ->
                when (entity) {
                    is ProviderEntity -> sb.append("  ${idx + 1}. فني: ${entity.name} | المهنة: ${entity.profession} | المنطقة: ${entity.area} | التقييم: ${entity.rating} | الحالة: ${if (entity.isAvailable) "متاح" else "مشغول"}\n")
                    is StoreEntity -> sb.append("  ${idx + 1}. منشأة/متجر: ${entity.name} | القسم: ${entity.sectionId} | الحي/المدينة: ${entity.localNeighborhood.ifBlank { entity.cityId }} | التقييم: ${entity.rating}\n")
                    is PropertyEntity -> sb.append("  ${idx + 1}. عقار: ${entity.title} | السعر: ${entity.price} ${entity.currency} | الموقع: ${entity.localNeighborhood.ifBlank { entity.cityId }}\n")
                    is JobEntity -> sb.append("  ${idx + 1}. وظيفة: ${entity.title} (${entity.companyName}) | النوع: ${entity.jobType} | الراتب: ${entity.salary.ifBlank { "عند المقابلة" }}\n")
                }
            }
        }
        return sb.toString().trim()
    }

    fun formatUserErrorMessage(e: Throwable): String {
        val raw = e.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            e is TimeoutCancellationException || "timeout" in lower || "deadline" in lower ->
                "انتهت مهلة الاتصال بخدمة الذكاء الاصطناعي. يرجى التحقق من سرعة الإنترنت والمحاولة مرة أخرى."
            "app check" in lower || "403" in lower || "attestation" in lower ->
                "تعذر التحقق من أمان التطبيق (App Check / HTTP 403). تأكد من تفعيل Firebase AI Logic وتحديث التطبيق ثم أعد المحاولة."
            "401" in lower || "unauthenticated" in lower ->
                "تعذر المصادقة مع خادم الذكاء الاصطناعي (HTTP 401)."
            "429" in lower || "quota" in lower || "resource_exhausted" in lower ->
                "تم الوصول للحد المؤقت من الطلبات على الخادم. انتظر لحظة ثم أعد المحاولة."
            "network" in lower || "unable to resolve host" in lower || "failed to connect" in lower ->
                "تعذر الاتصال بالإنترنت. يمكنك المحاولة مجدداً أو إيقاف الشبكة لاستخدام دليل الصيانة المحلي."
            else -> e.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "حدث خطأ غير متوقع أثناء توليد الرد من الذكاء الاصطناعي."
        }
    }
}
