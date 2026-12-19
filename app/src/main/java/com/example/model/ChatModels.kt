package com.example.model

import android.content.Intent
import android.graphics.Bitmap

enum class OrbMode {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
}

enum class MessageRole {
    USER,
    ASSISTANT,
}

enum class AiMode(val label: String) {
    SMART("Smart"),
    FAST("Fast"),
    DEEP("Deep"),
    SEARCH("Search"),
    MAPS("Maps"),
}

enum class StudioSheet {
    NONE,
    HUB,
    IMAGE_GEN,
    TRANSLATE,
    LIVE_VOICE,
    GAME,
    ACCOUNT,
}

enum class ActionIconType {
    APP,
    MESSAGE,
    CALL,
    EMAIL,
    SEARCH,
    MAP,
    SETTINGS,
    CAMERA,
    PLAY_STORE,
}

data class SourceLink(
    val title: String,
    val url: String,
    val isMap: Boolean = false,
)

data class AttachedFile(
    val name: String,
    val mimeType: String,
    val bytes: ByteArray,
    val isAudio: Boolean = false,
)

data class PendingAppAction(
    val label: String,
    val intent: Intent,
    val iconType: ActionIconType = ActionIconType.APP,
    val subtitle: String? = null,
    val secondaryAction: PendingAppAction? = null,
)

data class ChatMessage(
    val id: String,
    val role: MessageRole,
    val text: String,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val modeLabel: String? = null,
    val attachedFileName: String? = null,
    val sources: List<SourceLink> = emptyList(),
    val generatedBitmap: Bitmap? = null,
    val action: PendingAppAction? = null,
    val timestampMs: Long = System.currentTimeMillis(),
)

sealed interface ImageGenState {
    data object Idle : ImageGenState
    data object Loading : ImageGenState
    data class Success(val bitmap: Bitmap, val prompt: String) : ImageGenState
    data class Error(val message: String) : ImageGenState
}

data class TranslationResult(
    val original: String,
    val translated: String,
    val targetLanguage: String,
)

data class SanyaUiState(
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val selectedMode: AiMode = AiMode.SMART,
    val attachedFile: AttachedFile? = null,
    val activeSheet: StudioSheet = StudioSheet.NONE,
    val isListening: Boolean = false,
    val isThinking: Boolean = false,
    val isSpeaking: Boolean = false,
    val autoSpeakEnabled: Boolean = true,
    val statusHint: String? = null,
    val isSyncingHistory: Boolean = false,
    val imageGenState: ImageGenState = ImageGenState.Idle,
    val translationTarget: String = "Hindi",
    val translationResult: TranslationResult? = null,
    val isTranslating: Boolean = false,
    val bestGameScore: Int = 0,
    val liveVoiceStatus: String = "Tap to start",
    val liveUserTranscript: String = "",
    val liveSanyaTranscript: String = "",
    val isLiveSessionActive: Boolean = false,
) {
    val computedOrbMode: OrbMode
        get() = when {
            isListening || isLiveSessionActive -> OrbMode.LISTENING
            isThinking -> OrbMode.THINKING
            isSpeaking -> OrbMode.SPEAKING
            else -> OrbMode.IDLE
        }
}
