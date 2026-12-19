package com.example.data

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice as AndroidTtsVoice
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceAssistantManager"
private val SAMPLE_RATE_REGEX = Regex("rate=(\\d+)", RegexOption.IGNORE_CASE)

class VoiceAssistantManager(
    context: Context,
    private val synthesizeHumanVoice: suspend (String) -> SynthesizedAudio?,
    private val onPartialText: (String) -> Unit,
    private val onFinalText: (String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onSpeakingChanged: (Boolean) -> Unit,
    private val onHint: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false
    private var isListening = false

    private var activeSpeakJob: Job? = null
    @Volatile
    private var activeAudioTrack: AudioTrack? = null
    @Volatile
    private var activeMediaPlayer: MediaPlayer? = null

    init {
        initTextToSpeech()
    }

    private fun initTextToSpeech() {
        try {
            textToSpeech = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val tts = textToSpeech ?: return@TextToSpeech
                    tts.language = Locale.US
                    selectBestHumanFemaleVoice(tts)
                    tts.setSpeechRate(0.98f)
                    tts.setPitch(1.05f)
                    tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            mainHandler.post { onSpeakingChanged(true) }
                        }

                        override fun onDone(utteranceId: String?) {
                            mainHandler.post { onSpeakingChanged(false) }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post { onSpeakingChanged(false) }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            mainHandler.post { onSpeakingChanged(false) }
                        }
                    })
                    isTtsReady = true
                } else {
                    Log.w(TAG, "TextToSpeech initialization failed with status $status")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create TextToSpeech engine", e)
        }
    }

    private fun selectBestHumanFemaleVoice(tts: TextToSpeech) {
        try {
            val voices = tts.voices ?: return
            val englishVoices = voices.filter { it.locale.language.equals("en", ignoreCase = true) }
            if (englishVoices.isEmpty()) return

            // Score voices so natural/high-quality female neural voices win over robotic local voices
            fun voiceScore(voice: AndroidTtsVoice): Int {
                val name = voice.name.lowercase(Locale.ROOT)
                var score = 0
                if (voice.locale == Locale.US) score += 15
                else if (voice.locale.country.equals("GB", true) || voice.locale.country.equals("IN", true)) {
                    score += 8
                }
                if (voice.quality >= AndroidTtsVoice.QUALITY_VERY_HIGH) score += 40
                else if (voice.quality >= AndroidTtsVoice.QUALITY_HIGH) score += 25
                else if (voice.quality >= AndroidTtsVoice.QUALITY_NORMAL) score += 10
                if (voice.isNetworkConnectionRequired) score += 12 // Google neural network voices sound much more human

                val femaleTokens = listOf(
                    "female", "sfg", "tpf", "iob", "iom", "tpc", "gba", "fis",
                    "samantha", "aria", "jenny", "karen", "moira", "ava", "emma", "sarah", "olivia", "en-us-x-sfg",
                )
                if (femaleTokens.any { it in name }) score += 50
                if ("male" in name && "female" !in name) score -= 80
                if ("local" in name) score -= 5
                return score
            }

            val bestVoice = englishVoices.maxByOrNull { voiceScore(it) }
            if (bestVoice != null) {
                tts.voice = bestVoice
                Log.d(TAG, "Selected fallback TTS voice: ${bestVoice.name} (q=${bestVoice.quality})")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not select preferred voice", e)
        }
    }

    fun speak(text: String) {
        val cleanText = text
            .replace(Regex("[*_`#]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleanText.isEmpty()) return

        stopSpeaking()

        activeSpeakJob = scope.launch {
            try {
                val audio = synthesizeHumanVoice(cleanText)
                if (!isActive) return@launch
                if (audio != null && audio.bytes.isNotEmpty()) {
                    mainHandler.post { onSpeakingChanged(true) }
                    val played = playSynthesizedAudio(audio)
                    if (played) {
                        mainHandler.post { onSpeakingChanged(false) }
                        return@launch
                    }
                }
            } catch (e: CancellationException) {
                mainHandler.post { onSpeakingChanged(false) }
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Human TTS playback error; falling back to device TTS", e)
            }

            if (isActive) {
                withContext(Dispatchers.Main) {
                    speakWithDeviceTts(cleanText)
                }
            }
        }
    }

    private suspend fun playSynthesizedAudio(audio: SynthesizedAudio): Boolean {
        val mime = audio.mimeType.lowercase(Locale.ROOT)
        return if ("pcm" in mime || "l16" in mime) {
            playRawPcm(audio.bytes, parseSampleRate(mime))
        } else {
            playEncodedAudio(audio.bytes, mime)
        }
    }

    private fun parseSampleRate(mime: String): Int {
        val match = SAMPLE_RATE_REGEX.find(mime)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(8000, 48000) ?: 24000
    }

    private suspend fun playRawPcm(bytes: ByteArray, sampleRate: Int): Boolean =
        withContext(Dispatchers.IO) {
            val evenLength = bytes.size - (bytes.size % 2)
            if (evenLength <= 0) return@withContext false

            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val audioFormat = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val minBufSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(audioAttributes)
                    .setAudioFormat(audioFormat)
                    .setBufferSizeInBytes(minBufSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                activeAudioTrack = track
                track.play()

                var offset = 0
                val chunkSize = minBufSize.coerceAtLeast(4096)
                while (offset < evenLength && isActive) {
                    val toWrite = minOf(chunkSize, evenLength - offset)
                    val written = track.write(bytes, offset, toWrite)
                    if (written < 0) break
                    offset += written
                }
                if (isActive) {
                    // Let final buffered samples finish playing cleanly
                    val bytesPerSecond = sampleRate * 2.0
                    val drainMs = ((minBufSize / bytesPerSecond) * 1000.0).toLong().coerceIn(80L, 450L)
                    kotlinx.coroutines.delay(drainMs)
                }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "AudioTrack PCM playback failed", e)
                false
            } finally {
                try {
                    track?.pause()
                    track?.flush()
                    track?.release()
                } catch (_: Exception) {
                }
                if (activeAudioTrack === track) {
                    activeAudioTrack = null
                }
            }
        }

    private suspend fun playEncodedAudio(bytes: ByteArray, mime: String): Boolean =
        withContext(Dispatchers.IO) {
            val ext = when {
                "wav" in mime -> "wav"
                "mp3" in mime || "mpeg" in mime -> "mp3"
                "ogg" in mime -> "ogg"
                else -> "wav"
            }
            val tempFile = File(appContext.cacheDir, "sanya_voice_${System.currentTimeMillis()}.$ext")
            var player: MediaPlayer? = null
            try {
                tempFile.writeBytes(bytes)
                val completion = kotlinx.coroutines.CompletableDeferred<Unit>()
                player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(tempFile.absolutePath)
                    setOnCompletionListener {
                        if (!completion.isCompleted) completion.complete(Unit)
                    }
                    setOnErrorListener { _, _, _ ->
                        if (!completion.isCompleted) completion.complete(Unit)
                        true
                    }
                    prepare()
                    start()
                }
                activeMediaPlayer = player
                completion.await()
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "MediaPlayer playback failed for $mime", e)
                false
            } finally {
                try {
                    player?.stop()
                    player?.release()
                } catch (_: Exception) {
                }
                if (activeMediaPlayer === player) {
                    activeMediaPlayer = null
                }
                try {
                    tempFile.delete()
                } catch (_: Exception) {
                }
            }
        }

    private fun speakWithDeviceTts(cleanText: String) {
        if (!isTtsReady) {
            onSpeakingChanged(false)
            return
        }
        try {
            val utteranceId = UUID.randomUUID().toString()
            textToSpeech?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        } catch (e: Exception) {
            Log.e(TAG, "Fallback TTS speak failed", e)
            onSpeakingChanged(false)
        }
    }

    fun stopSpeaking() {
        activeSpeakJob?.cancel()
        activeSpeakJob = null
        try {
            activeAudioTrack?.pause()
            activeAudioTrack?.flush()
            activeAudioTrack?.release()
        } catch (_: Exception) {
        }
        activeAudioTrack = null
        try {
            activeMediaPlayer?.stop()
            activeMediaPlayer?.release()
        } catch (_: Exception) {
        }
        activeMediaPlayer = null
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
        }
        mainHandler.post { onSpeakingChanged(false) }
    }

    fun isRecognitionAvailable(): Boolean {
        return try {
            SpeechRecognizer.isRecognitionAvailable(appContext)
        } catch (_: Exception) {
            false
        }
    }

    fun startListening() {
        mainHandler.post {
            if (!isRecognitionAvailable()) {
                onHint("Speech recognition isn't available on this device — you can still type to Sanya.")
                return@post
            }
            stopSpeaking()
            ensureSpeechRecognizer()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            try {
                isListening = true
                onListeningChanged(true)
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "startListening failed", e)
                isListening = false
                onListeningChanged(false)
                onHint("Could not start voice listening. Try tapping the mic again.")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
            }
            isListening = false
            onListeningChanged(false)
        }
    }

    private fun ensureSpeechRecognizer() {
        if (speechRecognizer != null) return
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    onListeningChanged(true)
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                    onListeningChanged(false)
                }

                override fun onError(error: Int) {
                    isListening = false
                    onListeningChanged(false)
                    val message = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — tap the mic to try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out. Tap the mic anytime."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Microphone access is needed for voice input."
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording issue — try again or type below."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network issue during voice input — check your connection."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice engine is busy — try again in a moment."
                        else -> null
                    }
                    if (message != null) {
                        onHint(message)
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    onListeningChanged(false)
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!text.isNullOrEmpty()) {
                        onFinalText(text)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (!partial.isNullOrEmpty()) {
                        onPartialText(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
    }

    fun release() {
        stopSpeaking()
        scope.cancel()
        mainHandler.post {
            try {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
                speechRecognizer = null
            } catch (_: Exception) {
            }
            try {
                textToSpeech?.stop()
                textToSpeech?.shutdown()
                textToSpeech = null
            } catch (_: Exception) {
            }
            isTtsReady = false
            isListening = false
        }
    }
}
