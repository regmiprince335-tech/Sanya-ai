package com.example.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.AppActionParser
import com.example.data.SanyaFirestoreRepository
import com.example.data.VoiceAssistantManager
import com.example.model.AttachedFile
import com.example.model.PendingAppAction
import com.example.model.SanyaVoicePreset
import com.example.model.SourceLink
import com.example.model.StudioSheet
import com.example.ui.components.AccountSyncSheet
import com.example.ui.components.AiModeSelectorRow
import com.example.ui.components.ChatMessageBubble
import com.example.ui.components.ImageGenSheet
import com.example.ui.components.LiveVoiceOverlay
import com.example.ui.components.NeuralBackground
import com.example.ui.components.NeuralOrb
import com.example.ui.components.NeuralPulseGameOverlay
import com.example.ui.components.SanyaComposerBar
import com.example.ui.components.SanyaHeader
import com.example.ui.components.StatusHintBanner
import com.example.ui.components.StudioHubSheet
import com.example.ui.components.TranslateSheet
import com.example.ui.components.WelcomeHero
import com.example.ui.theme.HairlineBright
import com.example.ui.theme.NeuralCyan
import com.example.ui.theme.PanelDark
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.util.Locale

private const val MAX_ATTACHMENT_BYTES = 18 * 1024 * 1024

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SanyaScreen(
    currentUser: FirebaseUser,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firestoreRepo = remember(currentUser.uid) { SanyaFirestoreRepository(context) }
    val viewModel: SanyaViewModel = viewModel(
        key = currentUser.uid,
        factory = SanyaViewModel.provideFactory(firestoreRepo),
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var pendingMicForLive by remember { mutableStateOf(false) }

    val showScrollToBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 3 && lastVisible < total - 2
        }
    }

    LaunchedEffect(context) {
        val prefs = context.getSharedPreferences("sanya_voice_prefs", Context.MODE_PRIVATE)
        viewModel.loadSavedVoice(prefs.getString("selected_voice_name", SanyaVoicePreset.LEDA.voiceId))
        val count = withContext(Dispatchers.IO) {
            AppActionParser.getAvailableAppsPreview(context, limit = 200).size
        }
        viewModel.setInstalledAppsCount(count)
    }

    val voiceAssistant = remember(context, viewModel) {
        VoiceAssistantManager(
            context = context,
            synthesizeHumanVoice = { text -> viewModel.synthesizeHumanVoice(text) },
            onPartialText = { partial -> viewModel.onInputChanged(partial) },
            onFinalText = { finalText ->
                viewModel.onInputChanged("")
                viewModel.sendMessage(
                    context = context,
                    rawText = finalText,
                    onSpeakReply = { reply -> voiceManagerSpeakHolder.speak?.invoke(reply) },
                )
            },
            onListeningChanged = { listening -> viewModel.setListening(listening) },
            onSpeakingChanged = { speaking -> viewModel.setSpeaking(speaking) },
            onHint = { message -> viewModel.showHint(message) },
        )
    }

    DisposableEffect(voiceAssistant) {
        voiceManagerSpeakHolder.speak = { text -> voiceAssistant.speak(text) }
        onDispose {
            voiceManagerSpeakHolder.speak = null
            voiceAssistant.release()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val launchLive = pendingMicForLive
        pendingMicForLive = false
        if (granted) {
            if (launchLive) {
                voiceAssistant.stopSpeaking()
                voiceAssistant.stopListening()
                viewModel.startLiveVoiceConversation()
            } else {
                voiceAssistant.startListening()
            }
        } else {
            viewModel.showHint("Microphone access is needed for voice input. You can still type anytime.")
        }
    }

    val onMicTrigger: () -> Unit = {
        if (uiState.isListening) {
            voiceAssistant.stopListening()
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                voiceAssistant.startListening()
            } else {
                pendingMicForLive = false
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val startLiveVoiceWithPermission: () -> Unit = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            voiceAssistant.stopSpeaking()
            voiceAssistant.stopListening()
            viewModel.startLiveVoiceConversation()
        } else {
            pendingMicForLive = true
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                readAttachedFile(context, uri, isAudio = false)
                    .onSuccess { viewModel.attachFile(it) }
                    .onFailure { viewModel.showHint(it.message ?: "Couldn't read that file.") }
            }
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                readAttachedFile(context, uri, isAudio = true)
                    .onSuccess { viewModel.attachFile(it) }
                    .onFailure { viewModel.showHint(it.message ?: "Couldn't read that audio file.") }
            }
        }
    }

    val openDocumentPicker: () -> Unit = {
        documentPickerLauncher.launch(
            arrayOf(
                "application/pdf",
                "text/*",
                "image/*",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            )
        )
    }

    val openAudioPicker: () -> Unit = {
        audioPickerLauncher.launch(arrayOf("audio/*"))
    }

    val copyToClipboard: (String) -> Unit = { text ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Sanya AI", text))
        viewModel.showHint("Copied to clipboard")
    }

    val saveBitmap: (Bitmap, String) -> Unit = { bitmap, label ->
        scope.launch {
            saveBitmapToGallery(context, bitmap, label)
                .onSuccess { viewModel.showHint("Saved image to Gallery (Pictures/SanyaAI)") }
                .onFailure { viewModel.showHint(it.message ?: "Couldn't save image.") }
        }
    }

    val shareBitmap: (Bitmap, String) -> Unit = { bitmap, label ->
        scope.launch {
            saveBitmapToGallery(context, bitmap, label)
                .onSuccess { uri ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    try {
                        context.startActivity(Intent.createChooser(shareIntent, "Share image"))
                    } catch (_: Exception) {
                        viewModel.showHint("No app found to share this image.")
                    }
                }
                .onFailure { viewModel.showHint(it.message ?: "Couldn't prepare image to share.") }
        }
    }

    BackHandler(enabled = uiState.activeSheet != StudioSheet.NONE) {
        if (uiState.activeSheet == StudioSheet.LIVE_VOICE) {
            viewModel.stopLiveVoiceConversation()
        }
        viewModel.closeSheet()
    }

    // Auto-scroll to the latest message or streaming chunk
    LaunchedEffect(uiState.messages.size, uiState.messages.lastOrNull()?.text?.length) {
        if (uiState.messages.isNotEmpty() && !showScrollToBottom) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { _ ->
        NeuralBackground {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                ) {
                    SanyaHeader(
                        orbMode = uiState.computedOrbMode,
                        autoSpeakEnabled = uiState.autoSpeakEnabled,
                        onStudioClick = {
                            voiceAssistant.stopSpeaking()
                            voiceAssistant.stopListening()
                            viewModel.openSheet(StudioSheet.HUB)
                        },
                        onNewChat = {
                            voiceAssistant.stopSpeaking()
                            voiceAssistant.stopListening()
                            viewModel.startNewChat()
                        },
                        onLiveVoiceClick = {
                            voiceAssistant.stopSpeaking()
                            voiceAssistant.stopListening()
                            viewModel.openSheet(StudioSheet.LIVE_VOICE)
                        },
                        onToggleAutoSpeak = {
                            if (uiState.autoSpeakEnabled) {
                                voiceAssistant.stopSpeaking()
                            }
                            viewModel.toggleAutoSpeak()
                        },
                    )

                    AiModeSelectorRow(
                        selectedMode = uiState.selectedMode,
                        onSelectMode = { viewModel.selectMode(it) },
                    )

                    if (uiState.messages.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            WelcomeHero(
                                orbMode = uiState.computedOrbMode,
                                onPromptClick = { prompt ->
                                    voiceAssistant.stopSpeaking()
                                    viewModel.sendMessage(
                                        context = context,
                                        rawText = prompt,
                                        onSpeakReply = { reply -> voiceAssistant.speak(reply) },
                                    )
                                },
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    horizontal = 16.dp,
                                    vertical = 10.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                item(key = "compact_orb") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NeuralOrb(
                                            mode = uiState.computedOrbMode,
                                            size = 80.dp,
                                        )
                                    }
                                }

                                items(
                                    items = uiState.messages,
                                    key = { it.id },
                                ) { message ->
                                    ChatMessageBubble(
                                        message = message,
                                        onActionClick = { action ->
                                            launchActionSafely(context, action) { err ->
                                                viewModel.showHint(err)
                                            }
                                        },
                                        onSourceClick = { source ->
                                            openSourceLink(context, source) { err ->
                                                viewModel.showHint(err)
                                            }
                                        },
                                        onReplayAudio = { text ->
                                            voiceAssistant.speak(text)
                                        },
                                        onCopyText = copyToClipboard,
                                        onRetryMessage = { msgId ->
                                            voiceAssistant.stopSpeaking()
                                            viewModel.retryMessage(msgId, context) { reply ->
                                                voiceAssistant.speak(reply)
                                            }
                                        },
                                        onSaveImage = saveBitmap,
                                        onShareImage = shareBitmap,
                                    )
                                }

                                item(key = "bottom_spacer") {
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = showScrollToBottom,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 16.dp, bottom = 10.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, HairlineBright),
                                    color = Color.Transparent,
                                ) {
                                    SmallFloatingActionButton(
                                        onClick = {
                                            scope.launch {
                                                listState.animateScrollToItem(uiState.messages.lastIndex.coerceAtLeast(0))
                                            }
                                        },
                                        shape = CircleShape,
                                        containerColor = PanelDark.copy(alpha = 0.94f),
                                        contentColor = NeuralCyan,
                                        modifier = Modifier.testTag("scroll_to_bottom_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = stringResource(R.string.cd_scroll_bottom),
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    StatusHintBanner(
                        hint = uiState.statusHint,
                        onDismiss = { viewModel.dismissHint() },
                    )

                    SanyaComposerBar(
                        inputText = uiState.inputText,
                        attachedFile = uiState.attachedFile,
                        isListening = uiState.isListening,
                        isThinking = uiState.isThinking,
                        onInputChange = { viewModel.onInputChanged(it) },
                        onAttachClick = { viewModel.openSheet(StudioSheet.HUB) },
                        onClearAttachment = { viewModel.clearAttachment() },
                        onMicClick = onMicTrigger,
                        onSendClick = {
                            val text = uiState.inputText
                            voiceAssistant.stopListening()
                            voiceAssistant.stopSpeaking()
                            viewModel.sendMessage(
                                context = context,
                                rawText = text,
                                onSpeakReply = { reply -> voiceAssistant.speak(reply) },
                            )
                        },
                        onStopClick = {
                            viewModel.stopGenerating()
                        },
                    )
                }
            }
        }
    }

    // Modal bottom sheets for Studio Hub, Image Gen, Translate, Account Sync
    when (uiState.activeSheet) {
        StudioSheet.HUB,
        StudioSheet.IMAGE_GEN,
        StudioSheet.TRANSLATE,
        StudioSheet.ACCOUNT,
        -> {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { viewModel.closeSheet() },
                sheetState = sheetState,
                containerColor = PanelDark,
                dragHandle = null,
            ) {
                val onSelectVoice: (SanyaVoicePreset) -> Unit = { preset ->
                    context.getSharedPreferences("sanya_voice_prefs", Context.MODE_PRIVATE)
                        .edit()
                        .putString("selected_voice_name", preset.voiceId)
                        .apply()
                    viewModel.selectVoice(preset)
                }
                val onPreviewVoice: (SanyaVoicePreset) -> Unit = { preset ->
                    onSelectVoice(preset)
                    voiceAssistant.speak("Hey! I'm Sanya, your friend. How does my voice sound now?")
                }
                when (uiState.activeSheet) {
                    StudioSheet.HUB -> StudioHubSheet(
                        autoSpeakEnabled = uiState.autoSpeakEnabled,
                        selectedVoice = uiState.selectedVoice,
                        onSelectVoice = onSelectVoice,
                        onPreviewVoice = onPreviewVoice,
                        onToggleAutoSpeak = {
                            if (uiState.autoSpeakEnabled) voiceAssistant.stopSpeaking()
                            viewModel.toggleAutoSpeak()
                        },
                        onOpenSheet = { sheet -> viewModel.openSheet(sheet) },
                        onQuickCommand = { cmd ->
                            viewModel.closeSheet()
                            voiceAssistant.stopSpeaking()
                            viewModel.sendMessage(
                                context = context,
                                rawText = cmd,
                                onSpeakReply = { reply -> voiceAssistant.speak(reply) },
                            )
                        },
                        onPickDocument = openDocumentPicker,
                        onPickAudio = openAudioPicker,
                        onClose = { viewModel.closeSheet() },
                    )
                    StudioSheet.IMAGE_GEN -> ImageGenSheet(
                        state = uiState.imageGenState,
                        selectedAspect = uiState.imageAspect,
                        onAspectChange = { viewModel.setImageAspect(it) },
                        onGenerate = { prompt -> viewModel.generateAiImage(prompt) },
                        onReset = { viewModel.resetImageGen() },
                        onSaveImage = saveBitmap,
                        onShareImage = shareBitmap,
                        onClose = { viewModel.closeSheet() },
                    )
                    StudioSheet.TRANSLATE -> TranslateSheet(
                        targetLanguage = uiState.translationTarget,
                        result = uiState.translationResult,
                        isTranslating = uiState.isTranslating,
                        onTargetChange = { viewModel.setTranslationTarget(it) },
                        onTranslate = { text ->
                            val locale = languageToLocale(uiState.translationTarget)
                            viewModel.translateMessage(text) { translated ->
                                voiceAssistant.speak(translated, locale)
                            }
                        },
                        onSpeakTranslation = { translated, lang ->
                            voiceAssistant.speak(translated, languageToLocale(lang))
                        },
                        onCopyText = copyToClipboard,
                        onClose = { viewModel.closeSheet() },
                    )
                    StudioSheet.ACCOUNT -> AccountSyncSheet(
                        displayName = currentUser.displayName.orEmpty(),
                        email = currentUser.email.orEmpty(),
                        bestScore = uiState.bestGameScore,
                        installedAppsCount = uiState.installedAppsCount,
                        autoSpeakEnabled = uiState.autoSpeakEnabled,
                        selectedVoice = uiState.selectedVoice,
                        onSelectVoice = onSelectVoice,
                        onPreviewVoice = onPreviewVoice,
                        onToggleAutoSpeak = {
                            if (uiState.autoSpeakEnabled) voiceAssistant.stopSpeaking()
                            viewModel.toggleAutoSpeak()
                        },
                        onClearHistory = { viewModel.clearSyncedHistory() },
                        onSignOut = {
                            voiceAssistant.stopSpeaking()
                            voiceAssistant.stopListening()
                            viewModel.stopLiveVoiceConversation()
                            viewModel.closeSheet()
                            onSignOut()
                        },
                        onClose = { viewModel.closeSheet() },
                    )
                    else -> Unit
                }
            }
        }
        StudioSheet.LIVE_VOICE -> {
            LiveVoiceOverlay(
                phase = uiState.liveVoicePhase,
                status = uiState.liveVoiceStatus,
                userTranscript = uiState.liveUserTranscript,
                sanyaTranscript = uiState.liveSanyaTranscript,
                isActive = uiState.isLiveSessionActive,
                onStart = startLiveVoiceWithPermission,
                onEnd = { viewModel.stopLiveVoiceConversation() },
                onClose = {
                    viewModel.stopLiveVoiceConversation()
                    viewModel.closeSheet()
                },
            )
        }
        StudioSheet.GAME -> {
            NeuralPulseGameOverlay(
                bestScore = uiState.bestGameScore,
                onScoreCommitted = { score -> viewModel.saveGameScore(score) },
                onClose = { viewModel.closeSheet() },
            )
        }
        StudioSheet.NONE -> Unit
    }
}

private object voiceManagerSpeakHolder {
    var speak: ((String) -> Unit)? = null
}

private fun languageToLocale(language: String): Locale = when (language.lowercase(Locale.ROOT)) {
    "hindi" -> Locale.forLanguageTag("hi-IN")
    "nepali" -> Locale.forLanguageTag("ne-NP")
    "spanish" -> Locale.forLanguageTag("es-ES")
    "french" -> Locale.forLanguageTag("fr-FR")
    "japanese" -> Locale.JAPAN
    "korean" -> Locale.KOREA
    "german" -> Locale.GERMANY
    "arabic" -> Locale.forLanguageTag("ar-SA")
    else -> Locale.US
}

private suspend fun saveBitmapToGallery(
    context: Context,
    bitmap: Bitmap,
    label: String,
): Result<Uri> = withContext(Dispatchers.IO) {
    runCatching {
        val safeName = label
            .replace(Regex("[^a-zA-Z0-9]+"), "_")
            .trim('_')
            .take(28)
            .ifBlank { "sanya_image" }
        val fileName = "${safeName}_${System.currentTimeMillis()}.png"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SanyaAI")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Could not create gallery entry.")
        try {
            resolver.openOutputStream(uri)?.use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                    throw IllegalStateException("Failed to encode image.")
                }
            } ?: throw IllegalStateException("Could not write image file.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }
}

private suspend fun readAttachedFile(
    context: Context,
    uri: Uri,
    isAudio: Boolean,
): Result<AttachedFile> = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val displayName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: if (isAudio) "audio_clip" else "document"
        val mimeType = resolver.getType(uri)
            ?: if (isAudio) "audio/mpeg" else "application/octet-stream"
        val bytes = resolver.openInputStream(uri)?.use { stream ->
            val buffer = stream.readBytes()
            if (buffer.size > MAX_ATTACHMENT_BYTES) {
                throw IllegalArgumentException("File is larger than 18 MB — please choose a smaller file.")
            }
            buffer
        } ?: throw IllegalStateException("Could not open the selected file.")
        if (bytes.isEmpty()) {
            throw IllegalStateException("Selected file is empty.")
        }
        AttachedFile(
            name = displayName,
            mimeType = mimeType,
            bytes = bytes,
            isAudio = isAudio,
        )
    }
}

private fun openSourceLink(
    context: Context,
    source: SourceLink,
    onError: (String) -> Unit,
) {
    val uri = Uri.parse(source.url)
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        onError("Couldn't open link for \"${source.title}\".")
    }
}

private fun launchActionSafely(
    context: Context,
    action: PendingAppAction,
    onError: (String) -> Unit,
) {
    try {
        context.startActivity(action.intent)
    } catch (_: ActivityNotFoundException) {
        val dataString = action.intent.dataString
        if (dataString != null && dataString.startsWith("market://")) {
            val query = action.intent.data?.getQueryParameter("q").orEmpty()
            val encoded = URLEncoder.encode(query, "UTF-8")
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/search?q=$encoded&c=apps"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(webIntent)
                return
            } catch (_: Exception) {
            }
        }
        onError("No app on this device can handle \"${action.label}\".")
    } catch (_: Exception) {
        onError("Couldn't open \"${action.label}\" on this device.")
    }
}
