package com.example

import com.example.data.AdminSettingsEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.screens.assistant.AssistantMessage
import com.example.ui.viewmodels.AssistantViewModel
import com.example.utils.AssistantDirectorySnapshot
import com.example.utils.GeminiAssistantService
import com.example.utils.LocalGuideBrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

/**
 * اختبارات وحدة للتحقق من تحسينات المساعد الذكي (بناء السياق الحي، ترجمة أخطاء الذكاء الاصطناعي،
 * مطابقة اللهجة اليمنية في الدليل، وإدارة الذاكرة المؤقتة في AssistantViewModel).
 */
class AssistantUpgradeUnitTest {

    @Test
    fun geminiService_buildEnrichedPrompt_includesLiveDirectoryCountsAndMatchedEntities() {
        val eligibleProvider = ProviderEntity(
            id = "p_ok",
            name = "مؤسسة النور للسباكة",
            profession = "سباك",
            area = "حدة",
            rating = 4.9f,
            subscriptionStatus = "APPROVED",
            isAvailable = true
        )
        val blockedProvider = ProviderEntity(
            id = "p_blocked",
            name = "فني محظور",
            profession = "سباك",
            isBlocked = true,
            subscriptionStatus = "APPROVED"
        )
        val activeStore = StoreEntity(
            id = "s_ok",
            name = "سوبرماركت السبعين",
            sectionId = "STORES",
            cityId = "صنعاء",
            rating = 4.7f
        )
        val snapshot = AssistantDirectorySnapshot(
            providers = listOf(eligibleProvider, blockedProvider),
            stores = listOf(activeStore),
            properties = emptyList(),
            categories = emptyList(),
            settings = AdminSettingsEntity(supportPhone = "777000111"),
            currentCityName = "صنعاء",
            jobs = emptyList()
        )

        val prompt = GeminiAssistantService.buildEnrichedPrompt(
            userPrompt = "أشتي سباك في حدة",
            snapshot = snapshot,
            matchedEntities = listOf(eligibleProvider)
        )

        assertTrue(prompt.contains("أشتي سباك في حدة"))
        assertTrue(prompt.contains("صنعاء"))
        assertTrue(prompt.contains("فنيون=1"))
        assertTrue(prompt.contains("متاجر ومطاعم وعيادات=1"))
        assertTrue(prompt.contains("777000111"))
        assertTrue(prompt.contains("مؤسسة النور للسباكة"))
        assertFalse(prompt.contains("فني محظور"))
    }

    @Test
    fun geminiService_formatUserErrorMessage_explainsAppCheckQuotaAndNetworkErrors() {
        val appCheckMsg = GeminiAssistantService.formatUserErrorMessage(
            IllegalStateException("HTTP 403 App Check token is invalid")
        )
        assertTrue(appCheckMsg.contains("App Check") || appCheckMsg.contains("403"))

        val quotaMsg = GeminiAssistantService.formatUserErrorMessage(
            IllegalStateException("429 RESOURCE_EXHAUSTED")
        )
        assertTrue(quotaMsg.contains("الحد المؤقت") || quotaMsg.contains("الطلبات"))

        val networkMsg = GeminiAssistantService.formatUserErrorMessage(
            UnknownHostException("Unable to resolve host generativelanguage.googleapis.com")
        )
        assertTrue(networkMsg.contains("الإنترنت") || networkMsg.contains("المحلي"))
    }

    @Test
    fun localGuideBrain_findRelevantEntities_matchesYemeniDialectAndExcludesBlocked() {
        val brain = LocalGuideBrain(engine = null)
        val goodPlumber = ProviderEntity(
            id = "p1",
            name = "خالد السباك",
            profession = "سباك",
            area = "صنعاء - حدة",
            subscriptionStatus = "ACCEPTED",
            isVerified = true
        )
        val deletedPlumber = ProviderEntity(
            id = "p2",
            name = "فني محذوف",
            profession = "سباك",
            area = "حدة",
            subscriptionStatus = "ACCEPTED",
            isDeleted = true
        )
        val snapshot = AssistantDirectorySnapshot(
            providers = listOf(goodPlumber, deletedPlumber),
            stores = emptyList(),
            properties = emptyList(),
            categories = emptyList(),
            settings = AdminSettingsEntity(),
            currentCityName = "صنعاء",
            jobs = emptyList()
        )

        val matched = brain.findRelevantEntities("أشتي سباك بزبوز في حدة", snapshot)
        assertTrue(matched.any { (it as? ProviderEntity)?.id == "p1" })
        assertFalse(matched.any { (it as? ProviderEntity)?.id == "p2" })
    }

    @Test
    fun assistantViewModel_managesOfflineCacheAndClearChatCleanly() {
        val vm = AssistantViewModel()
        val sampleReply = AssistantMessage(text = "رد محلي تجريبي", isUser = false)

        vm.cacheResponse("  أبغى سباك  ", sampleReply)
        assertNotNull(vm.getCachedResponse("ابغى سباك"))

        vm.clearChat()
        assertNull(vm.getCachedResponse("ابغى سباك"))
        assertEquals(1, vm.chatHistory.value.size)
        assertFalse(vm.chatHistory.value.first().isUser)
    }

    @Test
    fun localGuideBrain_answersMathAndGeneralQueriesWithoutErrorMarkers() {
        val brain = LocalGuideBrain(engine = null)
        val snapshot = AssistantDirectorySnapshot(
            providers = emptyList(),
            stores = emptyList(),
            properties = emptyList(),
            categories = emptyList(),
            settings = AdminSettingsEntity(),
            currentCityName = "صنعاء",
            jobs = emptyList()
        )

        val mathMsg = brain.answerSync("كم 25 * 4", isOnline = false, snapshot = snapshot)
        assertTrue(mathMsg.text.contains("100"))
        assertFalse(mathMsg.isError)

        val generalMsg = brain.answerSync("ما هي نصيحتك لتطوير مشروع تجاري", isOnline = false, snapshot = snapshot)
        assertFalse(generalMsg.isError)
        assertFalse(generalMsg.text.contains("⚠️"))
        assertFalse(generalMsg.text.contains("403"))
    }
}
