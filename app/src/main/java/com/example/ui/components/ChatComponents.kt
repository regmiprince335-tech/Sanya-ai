package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ActionIconType
import com.example.model.AiMode
import com.example.model.AttachedFile
import com.example.model.ChatMessage
import com.example.model.MessageRole
import com.example.model.OrbMode
import com.example.model.PendingAppAction
import com.example.model.SourceLink
import com.example.ui.theme.ComposerBackground
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HairlineBright
import com.example.ui.theme.NeuralAqua
import com.example.ui.theme.NeuralCyan
import com.example.ui.theme.NeuralIndigo
import com.example.ui.theme.NeuralPurple
import com.example.ui.theme.NeuralSky
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.PanelCard
import com.example.ui.theme.PanelDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextOnGradient
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

data class QuickPromptItem(
    val title: String,
    val subtitle: String,
    val prompt: String,
    val icon: ImageVector,
    val testTag: String,
)

@Composable
fun SanyaHeader(
    orbMode: OrbMode,
    autoSpeakEnabled: Boolean,
    onStudioClick: () -> Unit,
    onNewChat: () -> Unit,
    onLiveVoiceClick: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusText = when (orbMode) {
        OrbMode.LISTENING -> stringResource(R.string.status_listening)
        OrbMode.THINKING -> stringResource(R.string.status_thinking)
        OrbMode.SPEAKING -> stringResource(R.string.status_speaking)
        OrbMode.IDLE -> stringResource(R.string.status_ready)
    }

    val statusDotColor = when (orbMode) {
        OrbMode.LISTENING -> NeuralAqua
        OrbMode.THINKING -> NeuralViolet
        OrbMode.SPEAKING -> NeuralSky
        OrbMode.IDLE -> NeuralCyan
    }

    val infiniteTransition = rememberInfiniteTransition(label = "status_dot")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dot_alpha",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SanyaAvatarOrb(mode = orbMode)

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(if (orbMode == OrbMode.IDLE) 1f else dotAlpha)
                        .clip(CircleShape)
                        .background(statusDotColor),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 0.6.sp,
                        fontSize = 10.5.sp,
                    ),
                    color = statusDotColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        IconButton(
            onClick = onStudioClick,
            modifier = Modifier.testTag("studio_hub_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = stringResource(R.string.cd_studio_hub),
                tint = NeuralViolet,
                modifier = Modifier.size(21.dp),
            )
        }

        IconButton(
            onClick = onToggleAutoSpeak,
            modifier = Modifier.testTag("toggle_voice_reply_button"),
        ) {
            Icon(
                imageVector = if (autoSpeakEnabled) {
                    Icons.AutoMirrored.Rounded.VolumeUp
                } else {
                    Icons.AutoMirrored.Rounded.VolumeOff
                },
                contentDescription = stringResource(R.string.cd_voice_reply_toggle),
                tint = if (autoSpeakEnabled) NeuralCyan else TextMuted,
                modifier = Modifier.size(21.dp),
            )
        }

        IconButton(
            onClick = onNewChat,
            modifier = Modifier.testTag("new_chat_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.AddComment,
                contentDescription = stringResource(R.string.cd_new_chat),
                tint = TextPrimary,
                modifier = Modifier.size(20.dp),
            )
        }

        IconButton(
            onClick = onLiveVoiceClick,
            modifier = Modifier.testTag("voice_mode_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = stringResource(R.string.cd_live_voice),
                tint = if (orbMode == OrbMode.LISTENING) NeuralCyan else TextPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun AiModeSelectorRow(
    selectedMode: AiMode,
    onSelectMode: (AiMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AiMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val icon = when (mode) {
                AiMode.SMART -> Icons.Rounded.AutoAwesome
                AiMode.FAST -> Icons.Outlined.Bolt
                AiMode.DEEP -> Icons.Outlined.Psychology
                AiMode.SEARCH -> Icons.Rounded.Public
                AiMode.MAPS -> Icons.Rounded.Map
            }
            FilterChip(
                selected = selected,
                onClick = { onSelectMode(mode) },
                leadingIcon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                shape = RoundedCornerShape(18.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = PanelCard.copy(alpha = 0.72f),
                    labelColor = TextSecondary,
                    iconColor = TextSecondary,
                    selectedContainerColor = NeuralCyan.copy(alpha = 0.18f),
                    selectedLabelColor = NeuralCyan,
                    selectedLeadingIconColor = NeuralCyan,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = HairlineBorder,
                    selectedBorderColor = NeuralCyan.copy(alpha = 0.65f),
                ),
                modifier = Modifier.testTag("mode_chip_${mode.name.lowercase()}"),
            )
        }
    }
}

@Composable
fun WelcomeHero(
    orbMode: OrbMode,
    onPromptClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val quickPrompts = listOf(
        QuickPromptItem(
            title = stringResource(R.string.card_fast_analysis_title),
            subtitle = stringResource(R.string.card_fast_analysis_sub),
            prompt = "Help me quickly analyze the pros and cons of starting a new habit today.",
            icon = Icons.Outlined.Bolt,
            testTag = "quick_card_analysis",
        ),
        QuickPromptItem(
            title = stringResource(R.string.card_brainstorm_title),
            subtitle = stringResource(R.string.card_brainstorm_sub),
            prompt = "Let's brainstorm 5 fun, creative weekend ideas I could actually try.",
            icon = Icons.Outlined.Psychology,
            testTag = "quick_card_brainstorm",
        ),
        QuickPromptItem(
            title = stringResource(R.string.card_code_build_title),
            subtitle = stringResource(R.string.card_code_build_sub),
            prompt = "Give me a cool small app idea and outline how to build it cleanly.",
            icon = Icons.Outlined.EditNote,
            testTag = "quick_card_code",
        ),
        QuickPromptItem(
            title = stringResource(R.string.card_plan_research_title),
            subtitle = stringResource(R.string.card_plan_research_sub),
            prompt = "Help me plan a productive, stress-free schedule for tomorrow.",
            icon = Icons.Outlined.Public,
            testTag = "quick_card_plan",
        ),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        NeuralOrb(
            mode = orbMode,
            size = 212.dp,
            description = stringResource(R.string.cd_sanya_orb),
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.hero_headline),
            style = MaterialTheme.typography.displaySmall,
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.hero_subtitle),
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp),
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(34.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                QuickPromptCard(
                    item = quickPrompts[0],
                    onClick = { onPromptClick(quickPrompts[0].prompt) },
                    modifier = Modifier.weight(1f),
                )
                QuickPromptCard(
                    item = quickPrompts[1],
                    onClick = { onPromptClick(quickPrompts[1].prompt) },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                QuickPromptCard(
                    item = quickPrompts[2],
                    onClick = { onPromptClick(quickPrompts[2].prompt) },
                    modifier = Modifier.weight(1f),
                )
                QuickPromptCard(
                    item = quickPrompts[3],
                    onClick = { onPromptClick(quickPrompts[3].prompt) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun QuickPromptCard(
    item: QuickPromptItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.testTag(item.testTag),
        shape = shape,
        color = PanelCard,
        border = BorderStroke(1.dp, HairlineBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 15.dp),
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = NeuralAqua,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ChatMessageBubble(
    message: ChatMessage,
    onActionClick: (PendingAppAction) -> Unit,
    onSourceClick: (SourceLink) -> Unit,
    onReplayAudio: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onRetryMessage: (String) -> Unit,
    onSaveImage: (Bitmap, String) -> Unit,
    onShareImage: (Bitmap, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isUser = message.role == MessageRole.USER

    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 4 },
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        ) {
            if (isUser) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 300.dp)
                        .clip(
                            RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 6.dp,
                                bottomStart = 18.dp,
                                bottomEnd = 18.dp,
                            )
                        )
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(NeuralViolet, NeuralIndigo, NeuralCyan),
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                ) {
                    if (!message.attachedFileName.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.22f),
                            modifier = Modifier.padding(bottom = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = TextOnGradient,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = message.attachedFileName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextOnGradient,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                        color = TextOnGradient,
                    )
                }
            } else {
                val bubbleColor = if (message.isError) ErrorSurface else PanelDark
                val borderColor = if (message.isError) ErrorRed.copy(alpha = 0.5f) else HairlineBorder
                Column(
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .clip(
                            RoundedCornerShape(
                                topStart = 6.dp,
                                topEnd = 18.dp,
                                bottomStart = 18.dp,
                                bottomEnd = 18.dp,
                            )
                        )
                        .background(bubbleColor)
                        .border(
                            width = 1.dp,
                            color = borderColor,
                            shape = RoundedCornerShape(
                                topStart = 6.dp,
                                topEnd = 18.dp,
                                bottomStart = 18.dp,
                                bottomEnd = 18.dp,
                            ),
                        )
                        .padding(start = 15.dp, end = 15.dp, top = 12.dp, bottom = 8.dp),
                ) {
                    if (message.text.isEmpty() && message.isStreaming) {
                        ThinkingDots()
                    } else {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (message.isError) ErrorRed else TextPrimary,
                        )
                    }

                    // Inline generated image from Gemini Nano Banana 2.1
                    val generatedBitmap = message.generatedBitmap
                    if (generatedBitmap != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Image(
                            bitmap = generatedBitmap.asImageBitmap(),
                            contentDescription = message.text,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, HairlineBright, RoundedCornerShape(14.dp)),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                onClick = { onSaveImage(generatedBitmap, message.text) },
                                shape = RoundedCornerShape(10.dp),
                                color = PanelCard,
                                border = BorderStroke(1.dp, HairlineBright),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = stringResource(R.string.cd_save_image),
                                        tint = NeuralCyan,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                }
                            }
                            Surface(
                                onClick = { onShareImage(generatedBitmap, message.text) },
                                shape = RoundedCornerShape(10.dp),
                                color = PanelCard,
                                border = BorderStroke(1.dp, HairlineBright),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = stringResource(R.string.cd_share_image),
                                        tint = NeuralViolet,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                }
                            }
                        }
                    }

                    // Grounding sources from Google Search / Google Maps
                    if (message.sources.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            message.sources.forEach { source ->
                                Surface(
                                    onClick = { onSourceClick(source) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = PanelCard,
                                    border = BorderStroke(1.dp, HairlineBright),
                                    modifier = Modifier.testTag("source_chip"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = if (source.isMap) Icons.Rounded.Map else Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = if (source.isMap) NeuralAqua else NeuralCyan,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = source.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 160.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Tappable confirmation button for any app action — NEVER auto-fired
                    val action = message.action
                    if (action != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        ActionConfirmationButton(
                            action = action,
                            onClick = { onActionClick(action) },
                            isPrimary = true,
                        )
                        action.secondaryAction?.let { secondary ->
                            Spacer(modifier = Modifier.height(8.dp))
                            ActionConfirmationButton(
                                action = secondary,
                                onClick = { onActionClick(secondary) },
                                isPrimary = false,
                            )
                        }
                    }

                    // One-tap Retry button on error bubbles
                    if (message.isError && !message.retryPrompt.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            onClick = { onRetryMessage(message.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = ErrorSurface,
                            border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                            modifier = Modifier.testTag("retry_message_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.cd_retry_message),
                                    tint = ErrorRed,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Retry",
                                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.3.sp),
                                    color = ErrorRed,
                                )
                            }
                        }
                    }

                    // Mode tag + copy & audio replay buttons on completed AI messages
                    if (!message.isStreaming && !message.isError && message.text.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (!message.modeLabel.isNullOrBlank()) {
                                Text(
                                    text = message.modeLabel.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeuralCyan.copy(alpha = 0.72f),
                                )
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onCopyText(message.text) },
                                    modifier = Modifier.testTag("copy_message_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.cd_copy_text),
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onReplayAudio(message.text) },
                                    modifier = Modifier.testTag("replay_audio_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = stringResource(R.string.cd_replay_audio),
                                        tint = NeuralCyan.copy(alpha = 0.78f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinkingDots() {
    val transition = rememberInfiniteTransition(label = "thinking_dots")
    val a1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(600, delayMillis = 0),
            RepeatMode.Reverse,
        ),
        label = "dot1",
    )
    val a2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(600, delayMillis = 180),
            RepeatMode.Reverse,
        ),
        label = "dot2",
    )
    val a3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(600, delayMillis = 360),
            RepeatMode.Reverse,
        ),
        label = "dot3",
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 4.dp),
    ) {
        listOf(a1 to NeuralCyan, a2 to NeuralSky, a3 to NeuralViolet).forEach { (alpha, color) ->
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun ActionConfirmationButton(
    action: PendingAppAction,
    onClick: () -> Unit,
    isPrimary: Boolean,
) {
    val iconVector = when (action.iconType) {
        ActionIconType.APP -> Icons.AutoMirrored.Rounded.OpenInNew
        ActionIconType.MESSAGE -> Icons.Rounded.Message
        ActionIconType.CALL -> Icons.Rounded.Call
        ActionIconType.EMAIL -> Icons.Rounded.Email
        ActionIconType.SEARCH -> Icons.Rounded.Search
        ActionIconType.MAP -> Icons.Rounded.Map
        ActionIconType.SETTINGS -> Icons.Rounded.Settings
        ActionIconType.CAMERA -> Icons.Rounded.CameraAlt
        ActionIconType.PLAY_STORE -> Icons.Rounded.Shop
    }

    val shape = RoundedCornerShape(12.dp)
    if (isPrimary) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(NeuralViolet, NeuralCyan),
                    )
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("action_confirm_button"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = null,
                    tint = TextOnGradient,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = action.label,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = TextOnGradient,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!action.subtitle.isNullOrBlank()) {
                        Text(
                            text = action.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextOnGradient.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    } else {
        Surface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("action_secondary_button"),
            shape = shape,
            color = PanelCard,
            border = BorderStroke(1.dp, HairlineBright),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = null,
                    tint = NeuralCyan,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.5.sp),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun StatusHintBanner(
    hint: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = !hint.isNullOrBlank(),
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut(),
        modifier = modifier,
    ) {
        if (!hint.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = PanelDark.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, NeuralCyan.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                        color = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.cd_dismiss_hint),
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SanyaComposerBar(
    inputText: String,
    attachedFile: AttachedFile?,
    isListening: Boolean,
    isThinking: Boolean,
    onInputChange: (String) -> Unit,
    onAttachClick: () -> Unit,
    onClearAttachment: () -> Unit,
    onMicClick: () -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(28.dp)
    val canSend = (inputText.isNotBlank() || attachedFile != null) && !isThinking

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        AnimatedVisibility(
            visible = attachedFile != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut(),
        ) {
            if (attachedFile != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PanelCard,
                    border = BorderStroke(1.dp, NeuralCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (attachedFile.isAudio) Icons.Rounded.GraphicEq else Icons.Rounded.Description,
                            contentDescription = null,
                            tint = NeuralCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = attachedFile.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 220.dp),
                        )
                        IconButton(
                            onClick = onClearAttachment,
                            modifier = Modifier.testTag("remove_attachment_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_remove_attachment),
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = pillShape,
            color = ComposerBackground,
            border = BorderStroke(
                width = 1.dp,
                color = if (isListening) NeuralCyan.copy(alpha = 0.8f) else HairlineBright.copy(alpha = 0.8f),
            ),
            tonalElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onAttachClick,
                    modifier = Modifier.testTag("attach_file_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = stringResource(R.string.cd_attach_file),
                        tint = if (attachedFile != null) NeuralCyan else TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = onMicClick,
                    modifier = Modifier.testTag("mic_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (isListening) NeuralCyan else Color.Transparent,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = stringResource(
                                if (isListening) R.string.cd_mic_stop else R.string.cd_mic_button
                            ),
                            tint = if (isListening) TextOnGradient else TextSecondary,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = when {
                                isListening -> stringResource(R.string.status_listening)
                                attachedFile?.isAudio == true -> "Tap Send to transcribe…"
                                attachedFile != null -> "Ask about ${attachedFile.name}…"
                                else -> stringResource(R.string.input_placeholder)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isListening) NeuralCyan else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_input_field"),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                        cursorBrush = SolidColor(NeuralCyan),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (canSend) onSendClick()
                            }
                        ),
                    )
                }

                IconButton(
                    onClick = {
                        when {
                            isThinking -> onStopClick()
                            canSend -> onSendClick()
                        }
                    },
                    enabled = isThinking || canSend,
                    modifier = Modifier.testTag(if (isThinking) "stop_button" else "send_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                brush = when {
                                    isThinking -> Brush.linearGradient(
                                        colors = listOf(ErrorRed, ErrorRed.copy(alpha = 0.85f)),
                                    )
                                    canSend -> Brush.linearGradient(
                                        colors = listOf(NeuralSky, NeuralIndigo, NeuralPurple),
                                    )
                                    else -> Brush.linearGradient(
                                        colors = listOf(
                                            NeuralSky.copy(alpha = 0.55f),
                                            NeuralPurple.copy(alpha = 0.55f),
                                        ),
                                    )
                                }
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isThinking) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                            contentDescription = stringResource(
                                if (isThinking) R.string.cd_stop_generating else R.string.cd_send_button
                            ),
                            tint = when {
                                isThinking -> Color.White
                                canSend -> TextPrimary
                                else -> TextPrimary.copy(alpha = 0.65f)
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
