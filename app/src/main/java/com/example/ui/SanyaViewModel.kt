package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppActionParser
import com.example.data.SanyaAiRepository
import com.example.data.SanyaFirestoreRepository
import com.example.data.SynthesizedAudio
import com.example.model.AiMode
import com.example.model.AttachedFile
import com.example.model.ChatMessage
import com.example.model.ImageAspectChoice
import com.example.model.ImageGenState
import com.example.model.LiveVoicePhase
import com.example.model.MessageRole
import com.example.model.SanyaUiState
import com.example.model.SanyaVoicePreset
import com.example.model.StudioSheet
import com.example.model.TranslationResult
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "SanyaViewModel"

@OptIn(PublicPreviewAPI::class)
class SanyaViewModel(
    private val firestoreRepo: SanyaFirestoreRepository,
    private val aiRepository: SanyaAiRepository = SanyaAiRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(SanyaUiState())
    val uiState: StateFlow<SanyaUiState> = _uiState.asStateFlow()

    private val conversationHistory = mutableListOf<Content>()
    private var activeGenerationJob: Job? = null
    private var liveSession: LiveSession? = null
    private var liveVoiceJob: Job? = null
    private var hasHydratedFromCloud = false

    init {
        observeCloudHistory()
        observeBestScore()
    }

    private fun observeCloudHistory() {
        viewModelScope.launch {
            firestoreRepo.observeMessages()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Cloud history observe error: ${error.message}")
                }
                .collect { records ->
                    if (!hasHydratedFromCloud && records.isNotEmpty() && _uiState.value.messages.isEmpty()) {
                        hasHydratedFromCloud = true
                        val restored = records.map { rec ->
                            val role = enumValues<MessageRole>().firstOrNull { it.name == rec.role }
                                ?: MessageRole.ASSISTANT
                            ChatMessage(
                                id = rec.id.ifBlank { UUID.randomUUID().toString() },
                                role = role,
                                text = rec.text,
                                modeLabel = rec.modeLabel,
                            )
                        }
                        conversationHistory.clear()
                        restored.takeLast(24).forEach { msg ->
                            val aiRole = if (msg.role == MessageRole.USER) "user" else "model"
                            conversationHistory.add(content(aiRole) { text(msg.text) })
                        }
                        _uiState.update { it.copy(messages = restored) }
                    } else {
                        hasHydratedFromCloud = true
                    }
                }
        }
    }

    private fun observeBestScore() {
        viewModelScope.launch {
            firestoreRepo.observeBestScore()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Best score observe error: ${error.message}")
                }
                .collect { score ->
                    _uiState.update { it.copy(bestGameScore = score) }
                }
        }
    }

    suspend fun synthesizeHumanVoice(text: String): SynthesizedAudio? =
        aiRepository.synthesizeSpeech(text, _uiState.value.selectedVoice)

    fun loadSavedVoice(voiceName: String?) {
        val preset = SanyaVoicePreset.entries.firstOrNull { it.voiceId.equals(voiceName, ignoreCase = true) }
            ?: SanyaVoicePreset.LEDA
        _uiState.update { it.copy(selectedVoice = preset) }
    }

    fun selectVoice(voice: SanyaVoicePreset) {
        _uiState.update {
            it.copy(
                selectedVoice = voice,
                statusHint = "Voice changed to ${voice.label} (${voice.style})",
            )
        }
    }

    fun onInputChanged(value: String) {
        _uiState.update { it.copy(inputText = value) }
    }

    fun selectMode(mode: AiMode) {
        _uiState.update {
            it.copy(
                selectedMode = mode,
                statusHint = when (mode) {
                    AiMode.SEARCH -> "Google Search grounding active"
                    AiMode.MAPS -> "Google Maps grounding active"
                    AiMode.DEEP -> "Deep reasoning mode active"
                    AiMode.FAST -> "Fast response mode active"
                    AiMode.SMART -> null
                },
            )
        }
    }

    fun attachFile(file: AttachedFile) {
        _uiState.update {
            it.copy(
                attachedFile = file,
                activeSheet = StudioSheet.NONE,
                statusHint = if (file.isAudio) "Audio attached — tap Send to transcribe"
                else "File attached: ${file.name}",
            )
        }
    }

    fun clearAttachment() {
        _uiState.update { it.copy(attachedFile = null) }
    }

    fun openSheet(sheet: StudioSheet) {
        _uiState.update { it.copy(activeSheet = sheet) }
    }

    fun closeSheet() {
        _uiState.update { it.copy(activeSheet = StudioSheet.NONE) }
    }

    fun setListening(listening: Boolean) {
        _uiState.update {
            it.copy(
                isListening = listening,
                statusHint = if (listening) null else it.statusHint,
            )
        }
    }

    fun setSpeaking(speaking: Boolean) {
        _uiState.update { it.copy(isSpeaking = speaking) }
    }

    fun showHint(message: String) {
        _uiState.update { it.copy(statusHint = message) }
    }

    fun dismissHint() {
        _uiState.update { it.copy(statusHint = null) }
    }

    fun toggleAutoSpeak() {
        _uiState.update {
            val next = !it.autoSpeakEnabled
            it.copy(
                autoSpeakEnabled = next,
                statusHint = if (next) "Voice replies turned on" else "Voice replies muted",
            )
        }
    }

    fun startNewChat() {
        activeGenerationJob?.cancel()
        conversationHistory.clear()
        _uiState.update {
            it.copy(
                messages = emptyList(),
                attachedFile = null,
                inputText = "",
                isThinking = false,
                statusHint = "Started a fresh chat",
            )
        }
    }

    fun clearSyncedHistory() {
        activeGenerationJob?.cancel()
        conversationHistory.clear()
        _uiState.update { it.copy(messages = emptyList(), activeSheet = StudioSheet.NONE) }
        viewModelScope.launch {
            val res = firestoreRepo.clearAllMessages()
            if (res.isFailure) {
                showHint("Could not clear cloud history right now.")
            } else {
                showHint("Cloud chat history cleared.")
            }
        }
    }

    fun saveGameScore(score: Int) {
        if (score <= _uiState.value.bestGameScore) return
        _uiState.update { it.copy(bestGameScore = score) }
        viewModelScope.launch {
            firestoreRepo.saveBestScore(score)
        }
    }

    fun setInstalledAppsCount(count: Int) {
        _uiState.update { it.copy(installedAppsCount = count) }
    }

    fun setImageAspect(aspect: ImageAspectChoice) {
        _uiState.update { it.copy(imageAspect = aspect) }
    }

    fun resetImageGen() {
        _uiState.update { it.copy(imageGenState = ImageGenState.Idle) }
    }

    fun stopGenerating() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _uiState.update { state ->
            state.copy(
                isThinking = false,
                messages = state.messages.map { msg ->
                    if (msg.isStreaming) {
                        msg.copy(
                            isStreaming = false,
                            text = if (msg.text.isBlank()) "Stopped." else msg.text,
                        )
                    } else {
                        msg
                    }
                },
                statusHint = "Stopped generating",
            )
        }
    }

    fun retryMessage(
        messageId: String,
        context: Context,
        onSpeakReply: (String) -> Unit,
    ) {
        val target = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        val prompt = target.retryPrompt ?: return
        _uiState.update { state ->
            state.copy(messages = state.messages.filterNot { it.id == messageId })
        }
        sendMessage(context = context, rawText = prompt, onSpeakReply = onSpeakReply)
    }

    fun generateAiImage(prompt: String) {
        val aspect = _uiState.value.imageAspect
        viewModelScope.launch {
            _uiState.update { it.copy(imageGenState = ImageGenState.Loading) }
            try {
                val bitmap = aiRepository.generateImage(prompt, aspect)
                if (bitmap != null) {
                    _uiState.update {
                        it.copy(imageGenState = ImageGenState.Success(bitmap, prompt))
                    }
                    val imgMsg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = MessageRole.ASSISTANT,
                        text = "Here's your image for: \"$prompt\"",
                        modeLabel = "Image ${aspect.label}",
                        generatedBitmap = bitmap,
                    )
                    _uiState.update { it.copy(messages = it.messages + imgMsg) }
                } else {
                    _uiState.update {
                        it.copy(imageGenState = ImageGenState.Error("No image was returned by the model."))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                _uiState.update {
                    it.copy(imageGenState = ImageGenState.Error("Image generation timed out after 60 seconds."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _uiState.update {
                    it.copy(
                        imageGenState = ImageGenState.Error(
                            formatAiError(e, "Image generation failed. Ensure Blaze billing is active on Firebase.")
                        )
                    )
                }
            }
        }
    }

    fun setTranslationTarget(language: String) {
        _uiState.update { it.copy(translationTarget = language) }
    }

    fun translateMessage(text: String, onSpeakReply: (String) -> Unit) {
        val target = _uiState.value.translationTarget
        viewModelScope.launch {
            _uiState.update { it.copy(isTranslating = true) }
            try {
                val translated = aiRepository.translateText(text, target)
                if (translated.isNotBlank()) {
                    _uiState.update {
                        it.copy(
                            isTranslating = false,
                            translationResult = TranslationResult(text, translated, target),
                        )
                    }
                    onSpeakReply(translated)
                } else {
                    _uiState.update { it.copy(isTranslating = false, statusHint = "Translation returned empty text.") }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed", e)
                _uiState.update {
                    it.copy(
                        isTranslating = false,
                        statusHint = e.localizedMessage ?: "Translation failed.",
                    )
                }
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    fun startLiveVoiceConversation() {
        if (liveVoiceJob?.isActive == true) return
        liveVoiceJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    liveVoicePhase = LiveVoicePhase.CONNECTING,
                    liveVoiceStatus = "CONNECTING TO LIVE VOICE…",
                    liveUserTranscript = "",
                    liveSanyaTranscript = "",
                    isLiveSessionActive = true,
                )
            }
            try {
                val model = aiRepository.createLiveVoiceModel(_uiState.value.selectedVoice)
                val session = model.connect()
                liveSession = session
                _uiState.update {
                    it.copy(
                        liveVoicePhase = LiveVoicePhase.LIVE,
                        liveVoiceStatus = "LIVE • SPEAK TO SANYA",
                    )
                }
                session.startAudioConversation(
                    transcriptHandler = { input, output ->
                        val userText = input?.text.orEmpty()
                        val modelText = output?.text.orEmpty()
                        _uiState.update { state ->
                            state.copy(
                                liveUserTranscript = if (userText.isNotBlank()) userText else state.liveUserTranscript,
                                liveSanyaTranscript = if (modelText.isNotBlank()) modelText else state.liveSanyaTranscript,
                            )
                        }
                    },
                    enableInterruptions = true,
                )
                // If session completes cleanly, return to idle state
                _uiState.update {
                    it.copy(
                        isLiveSessionActive = false,
                        liveVoicePhase = LiveVoicePhase.IDLE,
                        liveVoiceStatus = "Tap to start",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live voice session error", e)
                _uiState.update {
                    it.copy(
                        isLiveSessionActive = false,
                        liveVoicePhase = LiveVoicePhase.ERROR,
                        liveVoiceStatus = formatAiError(e, "Live API unavailable on this connection."),
                    )
                }
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    fun stopLiveVoiceConversation() {
        liveVoiceJob?.cancel()
        liveVoiceJob = null
        val session = liveSession
        liveSession = null
        viewModelScope.launch {
            try {
                session?.stopAudioConversation()
                session?.close()
            } catch (_: Exception) {
            }
        }
        _uiState.update {
            it.copy(
                isLiveSessionActive = false,
                liveVoicePhase = LiveVoicePhase.IDLE,
                liveVoiceStatus = "Tap to start",
            )
        }
    }

    private fun formatAiError(e: Exception, fallback: String): String {
        val raw = e.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
        return if ("app check" in raw.lowercase()) {
            "$raw\n(Check internet / Play Services and try again, or run via AI Studio.)"
        } else {
            raw
        }
    }

    fun sendMessage(
        context: Context,
        rawText: String,
        onSpeakReply: (String) -> Unit,
    ) {
        val attachment = _uiState.value.attachedFile
        val text = rawText.trim()
        if (text.isEmpty() && attachment == null) return

        val displayUserText = when {
            text.isNotEmpty() -> text
            attachment?.isAudio == true -> "Transcribe audio: ${attachment.name}"
            attachment != null -> "Analyze file: ${attachment.name}"
            else -> ""
        }

        val userMsgId = UUID.randomUUID().toString()
        val userMessage = ChatMessage(
            id = userMsgId,
            role = MessageRole.USER,
            text = displayUserText,
            attachedFileName = attachment?.name,
        )

        val currentMode = _uiState.value.selectedMode
        _uiState.update {
            it.copy(
                messages = it.messages + userMessage,
                inputText = "",
                attachedFile = null,
                statusHint = null,
            )
        }

        viewModelScope.launch {
            firestoreRepo.saveMessage(userMsgId, MessageRole.USER, displayUserText, currentMode.label)
        }

        // Check quick app-launch / text / call / email / search / maps actions when no file attached
        if (attachment == null) {
            val parsedAction = AppActionParser.parse(context, text)
            if (parsedAction != null) {
                val aiMsgId = UUID.randomUUID().toString()
                val assistantMessage = ChatMessage(
                    id = aiMsgId,
                    role = MessageRole.ASSISTANT,
                    text = parsedAction.reply,
                    modeLabel = "Action",
                    action = parsedAction.action,
                )
                conversationHistory.add(content("user") { text(text) })
                conversationHistory.add(content("model") { text(parsedAction.reply) })
                _uiState.update {
                    it.copy(messages = it.messages + assistantMessage)
                }
                viewModelScope.launch {
                    firestoreRepo.saveMessage(aiMsgId, MessageRole.ASSISTANT, parsedAction.reply, "Action")
                }
                if (_uiState.value.autoSpeakEnabled) {
                    onSpeakReply(parsedAction.reply)
                }
                return
            }
        }

        activeGenerationJob?.cancel()
        val assistantMsgId = UUID.randomUUID().toString()
        val placeholder = ChatMessage(
            id = assistantMsgId,
            role = MessageRole.ASSISTANT,
            text = "",
            isStreaming = true,
            modeLabel = currentMode.label,
        )
        _uiState.update {
            it.copy(
                messages = it.messages + placeholder,
                isThinking = true,
            )
        }

        activeGenerationJob = viewModelScope.launch {
            try {
                val historySnapshot = conversationHistory.toList()
                val result = aiRepository.streamReply(
                    history = historySnapshot,
                    userMessage = text,
                    mode = currentMode,
                    attachment = attachment,
                ) { accumulated ->
                    _uiState.update { state ->
                        state.copy(
                            messages = state.messages.map { msg ->
                                if (msg.id == assistantMsgId) {
                                    msg.copy(text = accumulated, isStreaming = true)
                                } else {
                                    msg
                                }
                            },
                        )
                    }
                }

                if (result.text.isNotBlank()) {
                    conversationHistory.add(content("user") { text(displayUserText) })
                    conversationHistory.add(content("model") { text(result.text) })
                    _uiState.update { state ->
                        state.copy(
                            isThinking = false,
                            messages = state.messages.map { msg ->
                                if (msg.id == assistantMsgId) {
                                    msg.copy(
                                        text = result.text,
                                        isStreaming = false,
                                        sources = result.sources,
                                    )
                                } else {
                                    msg
                                }
                            },
                        )
                    }
                    firestoreRepo.saveMessage(
                        assistantMsgId,
                        MessageRole.ASSISTANT,
                        result.text,
                        currentMode.label,
                    )
                    if (_uiState.value.autoSpeakEnabled) {
                        onSpeakReply(result.text)
                    }
                } else {
                    updateAssistantError(
                        assistantMsgId,
                        "I didn't get a response back — mind trying that again?",
                        retryPrompt = if (attachment == null) displayUserText else null,
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini reply timed out", e)
                updateAssistantError(
                    assistantMsgId,
                    "That took too long on my end — please try again.",
                    retryPrompt = if (attachment == null) displayUserText else null,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini reply failed", e)
                val friendlyError = formatAiError(
                    e,
                    "Something went wrong connecting to Sanya's engine. Please try again.",
                )
                updateAssistantError(
                    assistantMsgId,
                    friendlyError,
                    retryPrompt = if (attachment == null) displayUserText else null,
                )
            }
        }
    }

    private fun updateAssistantError(
        messageId: String,
        errorText: String,
        retryPrompt: String? = null,
    ) {
        _uiState.update { state ->
            state.copy(
                isThinking = false,
                messages = state.messages.map { msg ->
                    if (msg.id == messageId) {
                        msg.copy(
                            text = errorText,
                            isStreaming = false,
                            isError = true,
                            retryPrompt = retryPrompt,
                        )
                    } else {
                        msg
                    }
                },
            )
        }
    }

    override fun onCleared() {
        stopLiveVoiceConversation()
        super.onCleared()
    }

    companion object {
        fun provideFactory(firestoreRepo: SanyaFirestoreRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    SanyaViewModel(firestoreRepo = firestoreRepo)
                }
            }
    }
}
