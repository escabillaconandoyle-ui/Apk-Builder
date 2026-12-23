package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiChatMessage
import com.example.ui.AiUiState
import com.example.ui.StudioUiState
import com.example.ui.TunerViewModel
import com.example.ui.components.CodeBlockCard
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private sealed interface MessageSegment {
    data class Prose(val text: String) : MessageSegment
    data class Code(val language: String, val code: String) : MessageSegment
}

private val QuickCoderPrompts = listOf(
    "Termux build script for Snapdragon",
    "Paano i-fix ang OOM sa phone ko?",
    "QLoRA Tagalog dataset -> GGUF",
    "Android JNI Kotlin llama.cpp wrapper",
    "Best big.LITTLE thread tuning"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiCoderScreen(
    uiState: StudioUiState,
    viewModel: TunerViewModel,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val clipboardManager = LocalClipboardManager.current
    val copiedMsg = stringResource(R.string.msg_copied_clipboard)

    val streamingText = (uiState.aiState as? AiUiState.Streaming)?.partialText
    LaunchedEffect(uiState.chatMessages.size, streamingText?.length) {
        val total = uiState.chatMessages.size + if (streamingText != null) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Top context controls
        Surface(
            color = SlateSurface,
            border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = uiState.attachConfigToAi,
                    onClick = { viewModel.toggleAttachConfigToAi(!uiState.attachConfigToAi) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (uiState.attachConfigToAi) {
                                "Synced: ${uiState.config.quantType.cliName} · ${uiState.config.contextLength} ctx"
                            } else {
                                "Attach Tuner Config"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanContainer,
                        selectedLabelColor = ElectricCyan,
                        selectedLeadingIconColor = ElectricCyan
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("attach_config_chip")
                )

                if (uiState.chatMessages.isNotEmpty()) {
                    IconButton(
                        onClick = viewModel::clearAiChat,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_ai_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Clear conversation",
                            tint = TextSecondary
                        )
                    }
                }
            }
        }

        // Messages area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (uiState.chatMessages.isEmpty() && uiState.aiState is AiUiState.Idle) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = CyanContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Terminal,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.ai_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.ai_empty_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickCoderPrompts.forEach { prompt ->
                            Surface(
                                onClick = { viewModel.sendAiPrompt(prompt) },
                                color = SlateSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.65f)),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = prompt,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ElectricCyan,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.chatMessages, key = { it.id }) { msg ->
                        AiMessageBubble(
                            message = msg,
                            onCopyCode = { code ->
                                clipboardManager.setText(AnnotatedString(code))
                                onShowMessage(copiedMsg)
                            }
                        )
                    }

                    if (uiState.aiState is AiUiState.Loading) {
                        item(key = "loading_indicator") {
                            Surface(
                                color = SlateSurface,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = ElectricCyan,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Compiling Gemma 4 E2B tuning code…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    if (streamingText != null) {
                        item(key = "streaming_bubble") {
                            AiMessageBubble(
                                message = AiChatMessage(
                                    id = "streaming",
                                    isUser = false,
                                    text = streamingText
                                ),
                                onCopyCode = { code ->
                                    clipboardManager.setText(AnnotatedString(code))
                                    onShowMessage(copiedMsg)
                                }
                            )
                        }
                    }

                    if (uiState.aiState is AiUiState.Error) {
                        item(key = "error_card") {
                            Surface(
                                color = CoralContainer,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, CoralError.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.ErrorOutline,
                                            contentDescription = "Error",
                                            tint = CoralError,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = uiState.aiState.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary
                                        )
                                    }
                                    TextButton(
                                        onClick = viewModel::retryLastAiPrompt,
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            tint = ElectricCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Retry", color = ElectricCyan)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Composer bar
        Surface(
            color = SlateSurface,
            border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.ai_placeholder_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = SlateOutline,
                        focusedContainerColor = SlateSurfaceHigh,
                        unfocusedContainerColor = SlateSurfaceHigh,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input")
                )

                val isBusy = uiState.aiState is AiUiState.Loading || uiState.aiState is AiUiState.Streaming
                Button(
                    onClick = {
                        val toSend = inputText
                        inputText = ""
                        viewModel.sendAiPrompt(toSend)
                    },
                    enabled = inputText.isNotBlank() && !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = ObsidianBg
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("send_ai_prompt_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send prompt",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiMessageBubble(
    message: AiChatMessage,
    onCopyCode: (String) -> Unit
) {
    if (message.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                color = CyanContainer,
                shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(0.88f)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    } else {
        val segments = remember(message.text) { parseMarkdownSegments(message.text) }
        Surface(
            color = SlateSurface,
            shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
            border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = EmeraldAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Gemma GGUF AI Coder",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldAccent,
                        fontWeight = FontWeight.Bold
                    )
                }

                segments.forEach { segment ->
                    when (segment) {
                        is MessageSegment.Prose -> {
                            Text(
                                text = segment.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                        }
                        is MessageSegment.Code -> {
                            CodeBlockCard(
                                code = segment.code,
                                languageLabel = segment.language.ifBlank { "code" },
                                onCopy = { onCopyCode(segment.code) },
                                showLineNumbers = false
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseMarkdownSegments(markdown: String): List<MessageSegment> {
    val result = mutableListOf<MessageSegment>()
    val regex = Regex("```([a-zA-Z0-9_+-]*)\\n([\\s\\S]*?)```")
    var lastIndex = 0
    for (match in regex.findAll(markdown)) {
        if (match.range.first > lastIndex) {
            val prose = markdown.substring(lastIndex, match.range.first).trim()
            if (prose.isNotEmpty()) {
                result.add(MessageSegment.Prose(prose))
            }
        }
        val lang = match.groupValues[1].trim()
        val code = match.groupValues[2].trimEnd()
        if (code.isNotEmpty()) {
            result.add(MessageSegment.Code(lang, code))
        }
        lastIndex = match.range.last + 1
    }
    if (lastIndex < markdown.length) {
        val tail = markdown.substring(lastIndex).trim()
        if (tail.isNotEmpty()) {
            result.add(MessageSegment.Prose(tail))
        }
    }
    if (result.isEmpty() && markdown.isNotBlank()) {
        result.add(MessageSegment.Prose(markdown))
    }
    return result
}
