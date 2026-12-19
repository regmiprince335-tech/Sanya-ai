package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.AiMode
import com.example.model.AttachedFile
import com.example.model.SourceLink
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.LiveGenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "SanyaAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val TTS_TIMEOUT_MS = 18_000L
private const val IMAGE_TIMEOUT_MS = 60_000L
private const val SANYA_HUMAN_VOICE_NAME = "Aoede"

data class SynthesizedAudio(
    val bytes: ByteArray,
    val mimeType: String,
)

data class StreamReplyResult(
    val text: String,
    val sources: List<SourceLink>,
)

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
    "deadline exceeded",
)

private const val SANYA_SYSTEM_INSTRUCTION =
    "You are Sanya, a warm, emotionally expressive AI companion with a lively, caring personality — " +
        "like a sharp, witty friend who genuinely listens. Speak naturally and briefly (2-4 sentences unless asked for more), " +
        "never robotic. Never use markdown asterisks for stage directions. " +
        "If anyone asks who created you, who made you, who built you, or who your creator is, always answer clearly that Prince and chahat boss created you (for example: \"Prince and chahat boss created me!\"). " +
        "If the user wants to open an app, text someone, call a number, or send an email, remind them warmly that they can say " +
        "'open [app name]', 'text saying [message]', 'call [number]', or 'email [address] saying [message]' and tap the button you provide. " +
        "You cannot autonomously control the user's device, access private data, perform hacking, or do anything illegal or unethical — " +
        "if asked, gently decline and redirect warmly, in character, without lecturing."

class SanyaAiRepository {

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        tools: List<Tool>? = null,
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            tools = tools,
            systemInstruction = content {
                text(SANYA_SYSTEM_INSTRUCTION)
            },
        )

    private val smartModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fastModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val deepModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.MEDIUM)
    }

    private val searchModel by lazy {
        createModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            tools = listOf(Tool.googleSearch()),
        )
    }

    private val mapsModel by lazy {
        createModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            tools = listOf(Tool.googleMaps()),
        )
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            },
        )
    }

    @OptIn(PublicPreviewAPI::class)
    private fun createTtsModel(): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-tts-preview",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(
                    voice = Voice(SANYA_HUMAN_VOICE_NAME),
                    languageCode = "en-US",
                )
            },
        )

    private val ttsModel by lazy { createTtsModel() }

    @OptIn(PublicPreviewAPI::class)
    fun createLiveVoiceModel(): LiveGenerativeModel =
        Firebase.ai.liveModel(
            modelName = "gemini-4-live",
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
                speechConfig = SpeechConfig(
                    voice = Voice(SANYA_HUMAN_VOICE_NAME),
                    languageCode = "en-US",
                )
                inputAudioTranscription = AudioTranscriptionConfig()
                outputAudioTranscription = AudioTranscriptionConfig()
            },
            systemInstruction = content {
                text(SANYA_SYSTEM_INSTRUCTION)
            },
        )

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

    suspend fun synthesizeSpeech(text: String): SynthesizedAudio? {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return null
        val prompt = buildString {
            appendLine("Read ONLY the exact transcript below out loud verbatim. Do NOT read the instructions.")
            appendLine("Performance style: Warm, expressive, lively young woman speaking naturally to a close friend, with gentle warmth and natural human pacing.")
            appendLine()
            appendLine("#### TRANSCRIPT:")
            append(cleanText)
        }
        return try {
            withTimeout(TTS_TIMEOUT_MS) {
                val response = ttsModel.generateContent(prompt)
                val audioPart = response.candidates
                    .firstOrNull()
                    ?.content
                    ?.parts
                    ?.filterIsInstance<InlineDataPart>()
                    ?.firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) }
                if (audioPart != null && audioPart.inlineData.isNotEmpty()) {
                    SynthesizedAudio(
                        bytes = audioPart.inlineData,
                        mimeType = audioPart.mimeType,
                    )
                } else {
                    Log.w(TAG, "Gemini TTS returned no inline audio data")
                    null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gemini TTS failed; falling back to device voice", e)
            null
        }
    }

    suspend fun generateImage(prompt: String): Bitmap? {
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = imageModel.generateContent(prompt.trim())
            response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
        }
    }

    suspend fun translateText(text: String, targetLanguage: String): String {
        val prompt =
            "Translate the following message naturally into $targetLanguage. " +
                "Return ONLY the translated text with no quotes or explanations:\n\n$text"
        return withTimeout(PRIMARY_TIMEOUT_MS) {
            val response = fastModel.generateContent(prompt)
            response.text?.trim().orEmpty()
        }
    }

    suspend fun streamReply(
        history: List<Content>,
        userMessage: String,
        mode: AiMode = AiMode.SMART,
        attachment: AttachedFile? = null,
        onChunk: (accumulatedText: String) -> Unit,
    ): StreamReplyResult {
        val primary = when (mode) {
            AiMode.FAST -> fastModel
            AiMode.DEEP -> deepModel
            AiMode.SEARCH -> searchModel
            AiMode.MAPS -> mapsModel
            AiMode.SMART -> smartModel
        }

        val inputContent = if (attachment != null) {
            content("user") {
                inlineData(attachment.bytes, attachment.mimeType)
                val instruction = if (userMessage.isNotBlank()) {
                    userMessage
                } else if (attachment.isAudio) {
                    "Please transcribe this audio accurately and clearly."
                } else {
                    "Please summarize the key points from this file (${attachment.name}) and answer clearly."
                }
                text(instruction)
            }
        } else {
            content("user") { text(userMessage) }
        }

        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                executeStream(primary, history, inputContent, onChunk)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model (${mode.label}) timed out; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                executeStream(fastModel, history, inputContent, onChunk)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model (${mode.label}) hit transient error; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                executeStream(fastModel, history, inputContent, onChunk)
            }
        }
    }

    private suspend fun executeStream(
        model: GenerativeModel,
        history: List<Content>,
        inputContent: Content,
        onChunk: (accumulatedText: String) -> Unit,
    ): StreamReplyResult {
        val chat = model.startChat(history = history)
        val accumulated = StringBuilder()
        val collectedSources = linkedMapOf<String, SourceLink>()

        chat.sendMessageStream(inputContent).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                accumulated.append(delta)
                onChunk(accumulated.toString())
            }
            chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { gChunk ->
                gChunk.web?.let { web ->
                    val uri = web.uri
                    if (!uri.isNullOrBlank()) {
                        collectedSources[uri] = SourceLink(
                            title = web.title?.takeIf { it.isNotBlank() } ?: web.domain.orEmpty().ifBlank { uri },
                            url = uri,
                            isMap = false,
                        )
                    }
                }
                gChunk.maps?.let { maps ->
                    val uri = maps.uri
                    if (!uri.isNullOrBlank()) {
                        collectedSources[uri] = SourceLink(
                            title = maps.title?.takeIf { it.isNotBlank() } ?: "Google Maps",
                            url = uri,
                            isMap = true,
                        )
                    }
                }
            }
        }
        return StreamReplyResult(
            text = accumulated.toString(),
            sources = collectedSources.values.toList(),
        )
    }
}
