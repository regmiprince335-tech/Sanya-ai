package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ImageGenState
import com.example.model.OrbMode
import com.example.model.StudioSheet
import com.example.model.TranslationResult
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HairlineBright
import com.example.ui.theme.NeuralAqua
import com.example.ui.theme.NeuralCyan
import com.example.ui.theme.NeuralIndigo
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.PanelCard
import com.example.ui.theme.PanelDark
import com.example.ui.theme.TextOnGradient
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun StudioHubSheet(
    onOpenSheet: (StudioSheet) -> Unit,
    onPickDocument: () -> Unit,
    onPickAudio: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = PanelDark,
        border = BorderStroke(1.dp, HairlineBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Sanya Studio",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close studio", tint = TextSecondary)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            val tiles = listOf(
                Triple("Live Voice", "Real-time talk", Icons.Rounded.GraphicEq) to { onOpenSheet(StudioSheet.LIVE_VOICE) },
                Triple("Generate Image", "Nano Banana 2.1", Icons.Rounded.Image) to { onOpenSheet(StudioSheet.IMAGE_GEN) },
                Triple("Live Translate", "Voice & text", Icons.Rounded.Translate) to { onOpenSheet(StudioSheet.TRANSLATE) },
                Triple("Analyze File", "PDF, DOCX, XLSX", Icons.Rounded.Description) to onPickDocument,
                Triple("Transcribe Audio", "Speech to text", Icons.Rounded.Mic) to onPickAudio,
                Triple("Neural Pulse", "Play mini-game", Icons.Rounded.SportsEsports) to { onOpenSheet(StudioSheet.GAME) },
            )

            tiles.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowItems.forEach { (meta, action) ->
                        StudioTileCard(
                            title = meta.first,
                            subtitle = meta.second,
                            icon = meta.third,
                            onClick = action,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = { onOpenSheet(StudioSheet.ACCOUNT) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, HairlineBright),
            ) {
                Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = NeuralCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Account & Cloud Sync", color = TextPrimary)
            }
        }
    }
}

@Composable
private fun StudioTileCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = PanelCard,
        border = BorderStroke(1.dp, HairlineBorder),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
            Icon(icon, contentDescription = null, tint = NeuralAqua, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ImageGenSheet(
    state: ImageGenState,
    onGenerate: (String) -> Unit,
    onClose: () -> Unit,
) {
    var prompt by remember { mutableStateOf("") }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = PanelDark,
        border = BorderStroke(1.dp, HairlineBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeuralCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Generate Image",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = { Text("Describe an image to create…", color = TextSecondary) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("image_gen_prompt"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeuralCyan,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = NeuralCyan,
                ),
                maxLines = 3,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(NeuralViolet, NeuralIndigo, NeuralCyan))),
            ) {
                Button(
                    onClick = { if (prompt.isNotBlank()) onGenerate(prompt) },
                    enabled = prompt.isNotBlank() && state !is ImageGenState.Loading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        contentColor = TextOnGradient,
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("image_gen_button"),
                ) {
                    Text(
                        text = if (state is ImageGenState.Loading) "Creating…" else "Create with Gemini",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (state) {
                is ImageGenState.Loading -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 28.dp),
                    ) {
                        CircularProgressIndicator(color = NeuralCyan)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Synthesizing image (may take 30–60s)…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
                is ImageGenState.Success -> {
                    Image(
                        bitmap = state.bitmap.asImageBitmap(),
                        contentDescription = state.prompt,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                }
                is ImageGenState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ErrorSurface,
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = state.message,
                            color = ErrorRed,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
                is ImageGenState.Idle -> {
                    Text(
                        text = "Powered by Nano Banana 2.1",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
fun TranslateSheet(
    targetLanguage: String,
    result: TranslationResult?,
    isTranslating: Boolean,
    onTargetChange: (String) -> Unit,
    onTranslate: (String) -> Unit,
    onSpeakTranslation: (String) -> Unit,
    onClose: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    val languages = listOf("Hindi", "Nepali", "Spanish", "French", "Japanese", "Korean", "German", "Arabic")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = PanelDark,
        border = BorderStroke(1.dp, HairlineBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Translate, contentDescription = null, tint = NeuralCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Live Translate",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                languages.forEach { lang ->
                    FilterChip(
                        selected = targetLanguage == lang,
                        onClick = { onTargetChange(lang) },
                        label = { Text(lang) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeuralCyan.copy(alpha = 0.22f),
                            selectedLabelColor = NeuralCyan,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Type text to translate…", color = TextSecondary) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeuralCyan,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
                maxLines = 3,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(NeuralViolet, NeuralCyan))),
            ) {
                Button(
                    onClick = { if (input.isNotBlank()) onTranslate(input) },
                    enabled = input.isNotBlank() && !isTranslating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        contentColor = TextOnGradient,
                    ),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Text(
                        text = if (isTranslating) "Translating…" else "Translate & Speak",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            if (result != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PanelCard,
                    border = BorderStroke(1.dp, NeuralCyan.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = result.targetLanguage,
                                style = MaterialTheme.typography.labelSmall,
                                color = NeuralCyan,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = result.translated,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary,
                            )
                        }
                        IconButton(onClick = { onSpeakTranslation(result.translated) }) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Speak", tint = NeuralCyan)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveVoiceOverlay(
    status: String,
    userTranscript: String,
    sanyaTranscript: String,
    isActive: Boolean,
    onStart: () -> Unit,
    onEnd: () -> Unit,
    onClose: () -> Unit,
) {
    NeuralBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Live Voice",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = {
                    onEnd()
                    onClose()
                }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close live voice", tint = TextPrimary)
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            NeuralOrb(
                mode = if (isActive) OrbMode.SPEAKING else OrbMode.IDLE,
                size = 220.dp,
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = status,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) NeuralCyan else TextSecondary,
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (userTranscript.isNotBlank()) {
                Text(
                    text = "You: $userTranscript",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (sanyaTranscript.isNotBlank()) {
                Text(
                    text = sanyaTranscript,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(27.dp))
                    .background(
                        if (isActive) Brush.linearGradient(listOf(ErrorRed, ErrorRed))
                        else Brush.linearGradient(listOf(NeuralViolet, NeuralCyan))
                    ),
            ) {
                Button(
                    onClick = { if (isActive) onEnd() else onStart() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = if (isActive) Color.White else TextOnGradient,
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("live_voice_toggle_button"),
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Rounded.CallEnd else Icons.Rounded.GraphicEq,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isActive) "End Live Call" else "Start Live Voice",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun AccountSyncSheet(
    displayName: String,
    email: String,
    bestScore: Int,
    onClearHistory: () -> Unit,
    onSignOut: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = PanelDark,
        border = BorderStroke(1.dp, HairlineBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = NeuralCyan, modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(displayName.ifBlank { "Google Account" }, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(email.ifBlank { "Cloud sync active" }, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = PanelCard,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("CLOUD SYNC ACTIVE", style = MaterialTheme.typography.labelMedium, color = NeuralCyan)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Your chats and Neural Pulse best score ($bestScore) are synced privately to your Google account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Created by Prince and chahat boss",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeuralViolet,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = onClearHistory,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, HairlineBright),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Clear Synced Chat History", color = TextPrimary)
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.5f)),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out", color = ErrorRed)
            }
        }
    }
}
