package com.example.ui.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminSettingsEntity
import com.example.ui.MainViewModel
import com.example.ui.screens.assistant.AssistantMessage
import com.example.utils.AiAssistantEngine
import com.example.utils.AssistantDirectorySnapshot
import com.example.utils.GeminiAssistantService
import com.example.utils.LocalGuideBrain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AssistantUiState {
    data object Idle : AssistantUiState
    data object Loading : AssistantUiState
    data class Streaming(val text: String) : AssistantUiState
    data class Success(val text: String) : AssistantUiState
    data class Error(val message: String) : AssistantUiState
}

/**
 * 🤖 AssistantViewModel
 * يدير جلسة المساعد الذكي عبر Firebase AI Logic (Gemini مجاني بدون مفاتيح مدفوعة) عند الاتصال،
 * مع بث حي (Streaming) وحوار متعدد الجولات وترشيح النتائج الفعلية من الدليل،
 * ودعم المحرك المحلي [LocalGuideBrain] و[AiAssistantEngine] تلقائياً في وضع عدم الاتصال.
 */
class AssistantViewModel : ViewModel() {

    companion object {
        private const val TAG = "AssistantViewModel"
    }

    private var cachedEngine: AiAssistantEngine? = null
    private var cachedBrain: LocalGuideBrain? = null

    private fun getOrCreateBrain(context: Context?): LocalGuideBrain {
        val currentBrain = cachedBrain
        if (currentBrain != null && (cachedEngine != null || context == null)) {
            return currentBrain
        }
        return synchronized(this) {
            if (cachedEngine == null && context != null) {
                cachedEngine = AiAssistantEngine(context.applicationContext)
                cachedBrain = LocalGuideBrain(cachedEngine)
            } else if (cachedBrain == null) {
                cachedBrain = LocalGuideBrain(cachedEngine)
            }
            cachedBrain ?: LocalGuideBrain(cachedEngine).also { cachedBrain = it }
        }
    }

    private val defaultWelcome = "مرحباً بك في المساعد الذكي لدليل خدمات اليمن 🇾🇪! اسألني في أي موضوع عام أو تقني أو عن الفنيين والخدمات والمحلات والعقارات والوظائف في مدينتك."

    private val _chatHistory = MutableStateFlow<List<AssistantMessage>>(
        listOf(AssistantMessage(text = defaultWelcome, isUser = false))
    )
    val chatHistory: StateFlow<List<AssistantMessage>> = _chatHistory.asStateFlow()

    private val _typedText = MutableStateFlow("")
    val typedText: StateFlow<String> = _typedText.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _uiState = MutableStateFlow<AssistantUiState>(AssistantUiState.Idle)
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    private var lastSubmittedPrompt: String = ""

    fun updateTypedText(text: String) {
        _typedText.value = text
    }

    fun dismissError() {
        if (_uiState.value is AssistantUiState.Error) {
            _uiState.value = AssistantUiState.Idle
        }
    }

    fun searchLocalSmart(rawQuery: String): String {
        return getOrCreateBrain(null).translateDialect(rawQuery)
    }

    fun clearChat(welcomeMsg: String = defaultWelcome) {
        _chatHistory.value = listOf(AssistantMessage(text = welcomeMsg.ifEmpty { defaultWelcome }, isUser = false))
        _uiState.value = AssistantUiState.Idle
        lastSubmittedPrompt = ""
        synchronized(cachedResponses) {
            cachedResponses.clear()
        }
    }

    private fun buildSnapshot(
        mainViewModel: MainViewModel,
        settings: AdminSettingsEntity
    ): AssistantDirectorySnapshot {
        return AssistantDirectorySnapshot(
            providers = mainViewModel.providers.value,
            stores = mainViewModel.stores.value,
            properties = mainViewModel.properties.value,
            categories = mainViewModel.categories.value,
            settings = settings,
            currentCityName = mainViewModel.homeViewModel.selectedCityName.value.ifBlank { "صنعاء" },
            jobs = mainViewModel.jobs.value
        )
    }

    fun sendUserQuery(
        prompt: String,
        isOnline: Boolean,
        mainViewModel: MainViewModel,
        settings: AdminSettingsEntity,
        onSpeechSpeak: ((String) -> Unit)? = null,
        onError: ((String) -> Unit)? = null,
        context: Context? = null
    ) {
        val trimmedPrompt = prompt.trim()
        if (trimmedPrompt.isBlank() || _isGenerating.value) return
        lastSubmittedPrompt = trimmedPrompt

        // Serve local cache ONLY when offline to avoid serving stale offline templates when online AI is available
        if (!isOnline) {
            val cached = getCachedResponse(trimmedPrompt)
            if (cached != null) {
                val userMsg = AssistantMessage(text = trimmedPrompt, isUser = true)
                var updatedHistory = _chatHistory.value + userMsg + cached
                if (updatedHistory.size > 100) updatedHistory = updatedHistory.takeLast(100)
                _chatHistory.value = updatedHistory
                _typedText.value = ""
                _uiState.value = AssistantUiState.Success(cached.text)
                if (settings.allowTextToSpeechAssistant) {
                    onSpeechSpeak?.invoke(cached.text)
                }
                return
            }
        }

        val priorHistoryTurns = _chatHistory.value
            .drop(1) // Skip static greeting message
            .filter { !it.isError && it.text.isNotBlank() }
            .map { it.isUser to it.text }

        val userMsg = AssistantMessage(text = trimmedPrompt, isUser = true)
        var updatedHistory = _chatHistory.value + userMsg
        if (updatedHistory.size > 100) {
            updatedHistory = updatedHistory.takeLast(100)
        }
        _chatHistory.value = updatedHistory
        _typedText.value = ""
        _isGenerating.value = true
        _uiState.value = AssistantUiState.Loading

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val brain = getOrCreateBrain(context)
                val snapshot = buildSnapshot(mainViewModel, settings)

                if (isOnline) {
                    val matchedEntities = brain.findRelevantEntities(trimmedPrompt, snapshot)
                    val safetyInfo = brain.detectSafetyInfo(trimmedPrompt, snapshot.currentCityName)

                    val aiText = try {
                        GeminiAssistantService.streamAssistantReply(
                            userPrompt = trimmedPrompt,
                            historyTurns = priorHistoryTurns,
                            snapshot = snapshot,
                            matchedEntities = matchedEntities,
                            onStreamChunk = { partialText ->
                                _uiState.value = AssistantUiState.Streaming(partialText)
                            }
                        )
                    } catch (t: Throwable) {
                        if (t is CancellationException || t is VirtualMachineError) throw t
                        com.example.utils.SafeLog.warn(TAG, "Cloud AI stream failed (${t.javaClass.simpleName}); using local guide fallback", t)
                        ""
                    }

                    if (aiText.isBlank()) {
                        val fallbackMsg = brain.answer(trimmedPrompt, isOnline = false, snapshot = snapshot)
                        val finalMsg = if (matchedEntities.isNotEmpty() && fallbackMsg.matchedEntities.isEmpty()) {
                            fallbackMsg.copy(
                                matchedEntities = matchedEntities,
                                safetyLevel = safetyInfo?.safetyLevel ?: fallbackMsg.safetyLevel,
                                safetyWarning = safetyInfo?.safetyWarning ?: fallbackMsg.safetyWarning,
                                immediateActions = safetyInfo?.immediateActions?.takeIf { it.isNotEmpty() } ?: fallbackMsg.immediateActions
                            )
                        } else {
                            fallbackMsg
                        }
                        cacheResponse(trimmedPrompt, finalMsg)
                        withContext(Dispatchers.Main) {
                            appendMessage(finalMsg)
                            _isGenerating.value = false
                            _uiState.value = AssistantUiState.Success(finalMsg.text)
                            if (settings.allowTextToSpeechAssistant) {
                                onSpeechSpeak?.invoke(finalMsg.text)
                            }
                        }
                        return@launch
                    }

                    val responseMsg = AssistantMessage(
                        text = aiText,
                        isUser = false,
                        matchedEntities = matchedEntities,
                        safetyLevel = safetyInfo?.safetyLevel ?: "LOW",
                        safetyWarning = safetyInfo?.safetyWarning,
                        immediateActions = safetyInfo?.immediateActions.orEmpty(),
                        isAiGenerated = true
                    )

                    withContext(Dispatchers.Main) {
                        appendMessage(responseMsg)
                        _isGenerating.value = false
                        _uiState.value = AssistantUiState.Success(aiText)
                        if (settings.allowTextToSpeechAssistant) {
                            onSpeechSpeak?.invoke(aiText)
                        }
                    }
                } else {
                    val responseMsg = brain.answer(trimmedPrompt, isOnline = false, snapshot = snapshot)
                    cacheResponse(trimmedPrompt, responseMsg)

                    withContext(Dispatchers.Main) {
                        appendMessage(responseMsg)
                        _isGenerating.value = false
                        _uiState.value = AssistantUiState.Success(responseMsg.text)
                        if (settings.allowTextToSpeechAssistant) {
                            onSpeechSpeak?.invoke(responseMsg.text)
                        }
                    }
                }
            } catch (t: Throwable) {
                if (t is CancellationException || t is VirtualMachineError) throw t
                com.example.utils.SafeLog.warn(TAG, "Assistant fallback triggered (${t.javaClass.simpleName})", t)
                val fallbackMsg = runCatching {
                    val brain = getOrCreateBrain(context)
                    val snapshot = buildSnapshot(mainViewModel, settings)
                    brain.answer(trimmedPrompt, isOnline = false, snapshot = snapshot)
                }.getOrElse {
                    AssistantMessage(
                        text = "أهلاً بك في دليل خدمات اليمن 🇾🇪! يمكنك تصفح الأقسام الرئيسية أو طلب فني ومزود خدمة مباشرة من الشاشة الرئيسية وسنكون دائماً في خدمتك.",
                        isUser = false
                    )
                }
                cacheResponse(trimmedPrompt, fallbackMsg)
                withContext(Dispatchers.Main) {
                    appendMessage(fallbackMsg)
                    _isGenerating.value = false
                    _uiState.value = AssistantUiState.Success(fallbackMsg.text)
                    if (settings.allowTextToSpeechAssistant) {
                        onSpeechSpeak?.invoke(fallbackMsg.text)
                    }
                }
            } finally {
                if (_isGenerating.value) {
                    withContext(Dispatchers.Main) {
                        _isGenerating.value = false
                    }
                }
            }
        }
    }

    fun retryLastQuery(
        isOnline: Boolean,
        mainViewModel: MainViewModel,
        settings: AdminSettingsEntity,
        onSpeechSpeak: ((String) -> Unit)? = null,
        onError: ((String) -> Unit)? = null,
        context: Context? = null
    ) {
        val query = lastSubmittedPrompt.ifBlank {
            _chatHistory.value.lastOrNull { it.isUser }?.text.orEmpty()
        }
        if (query.isBlank() || _isGenerating.value) return
        // Remove trailing error bubble cleanly before retrying
        val current = _chatHistory.value
        if (current.lastOrNull()?.isError == true) {
            _chatHistory.value = current.dropLast(1)
        }
        sendUserQuery(
            prompt = query,
            isOnline = isOnline,
            mainViewModel = mainViewModel,
            settings = settings,
            onSpeechSpeak = onSpeechSpeak,
            onError = onError,
            context = context
        )
    }

    fun useLocalGuideForLastQuery(
        mainViewModel: MainViewModel,
        settings: AdminSettingsEntity,
        context: Context? = null
    ) {
        val query = lastSubmittedPrompt.ifBlank {
            _chatHistory.value.lastOrNull { it.isUser }?.text.orEmpty()
        }
        if (query.isBlank() || _isGenerating.value) return

        viewModelScope.launch(Dispatchers.IO) {
            val brain = getOrCreateBrain(context)
            val snapshot = buildSnapshot(mainViewModel, settings)
            val localMsg = brain.answer(query, isOnline = false, snapshot = snapshot)
            withContext(Dispatchers.Main) {
                val base = if (_chatHistory.value.lastOrNull()?.isError == true) {
                    _chatHistory.value.dropLast(1)
                } else {
                    _chatHistory.value
                }
                var updated = base + localMsg
                if (updated.size > 100) updated = updated.takeLast(100)
                _chatHistory.value = updated
                _uiState.value = AssistantUiState.Success(localMsg.text)
            }
        }
    }

    private fun appendMessage(message: AssistantMessage) {
        var updatedHistory = _chatHistory.value + message
        if (updatedHistory.size > 100) {
            updatedHistory = updatedHistory.takeLast(100)
        }
        _chatHistory.value = updatedHistory
    }

    private val cachedResponses = object : LinkedHashMap<String, AssistantMessage>(40, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, AssistantMessage>?): Boolean {
            return size > 40
        }
    }

    @Synchronized
    fun getCachedResponse(query: String): AssistantMessage? {
        return cachedResponses[normalizeArabic(query)]
    }

    @Synchronized
    fun cacheResponse(query: String, response: AssistantMessage) {
        cachedResponses[normalizeArabic(query)] = response
    }

    fun generateLocalOfflineResponse(prompt: String, viewModel: MainViewModel): Pair<String, List<Any>> {
        val msg = generateLocalOfflineMessage(prompt, viewModel)
        return Pair(msg.text, msg.matchedEntities)
    }

    fun generateLocalOfflineMessage(prompt: String, viewModel: MainViewModel): AssistantMessage {
        val brain = getOrCreateBrain(null)
        val snapshot = buildSnapshot(viewModel, viewModel.settings.value)
        return brain.answerSync(prompt, isOnline = false, snapshot = snapshot)
    }

    fun normalizeArabic(text: String): String = LocalGuideBrain.normalizeArabic(text)

    override fun onCleared() {
        super.onCleared()
        cachedResponses.clear()
    }
}
