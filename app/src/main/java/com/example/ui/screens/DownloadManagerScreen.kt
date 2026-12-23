package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GgufDownloadRepository
import com.example.data.HuggingFaceUrlParser
import com.example.data.SavedGgufFile
import com.example.ui.DownloadUiState
import com.example.ui.StudioUiState
import com.example.ui.TunerViewModel
import com.example.ui.components.SectionCard
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DownloadManagerScreen(
    uiState: StudioUiState,
    viewModel: TunerViewModel,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    val copiedPathMsg = stringResource(R.string.msg_copied_path)
    var showTokenField by rememberSaveable { mutableStateOf(false) }

    val isDownloading = uiState.downloadState is DownloadUiState.Connecting ||
        uiState.downloadState is DownloadUiState.Downloading

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "GGUF Download Manager",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Download Hugging Face .gguf models directly into this app's private internal storage.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // Internal Storage summary card
        item {
            Surface(
                color = SlateSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = CyanContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Storage,
                                    contentDescription = "Internal storage",
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "${uiState.savedFiles.size} GGUF file(s) saved",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "Free internal space: ${GgufDownloadRepository.formatFileSize(uiState.freeInternalStorageBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldAccent
                            )
                        }
                    }
                }
            }
        }

        // URL Input & Quick-Fill Card
        item {
            SectionCard(
                title = "Hugging Face Model URL",
                subtitle = "Paste a /resolve/main/ or /blob/main/ .gguf link",
                icon = Icons.Filled.CloudDownload
            ) {
                OutlinedTextField(
                    value = uiState.downloadUrlInput,
                    onValueChange = viewModel::updateDownloadUrl,
                    enabled = !isDownloading,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.download_url_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (uiState.downloadUrlInput.isNotEmpty() && !isDownloading) {
                                IconButton(
                                    onClick = { viewModel.updateDownloadUrl("") },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear URL",
                                        tint = TextSecondary
                                    )
                                }
                            } else if (!isDownloading) {
                                IconButton(
                                    onClick = {
                                        clipboardManager.getText()?.text?.let { pasted ->
                                            viewModel.updateDownloadUrl(pasted)
                                        }
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentPaste,
                                        contentDescription = "Paste URL",
                                        tint = ElectricCyan
                                    )
                                }
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = SlateOutline,
                        focusedContainerColor = SlateSurfaceHigh,
                        unfocusedContainerColor = SlateSurfaceHigh,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hf_url_input")
                )

                Text(
                    text = "Quick-Fill Gemma 4 E2B URLs",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HuggingFaceUrlParser.quickPresets.forEach { preset ->
                        val selected = uiState.downloadUrlInput.trim() == preset.url
                        Surface(
                            onClick = {
                                if (!isDownloading) viewModel.updateDownloadUrl(preset.url)
                            },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) CyanContainer else SlateSurfaceHigh,
                            border = BorderStroke(
                                1.dp,
                                if (selected) ElectricCyan else SlateOutline.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) ElectricCyan else TextPrimary
                                )
                                Text(
                                    text = "${preset.quantTag} · ${preset.approxSize}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                // Optional HF Token toggle for gated models
                TextButton(
                    onClick = { showTokenField = !showTokenField },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showTokenField) "Hide HF Token (optional)" else "Add HF Token (for gated repos)",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                }

                AnimatedVisibility(visible = showTokenField) {
                    OutlinedTextField(
                        value = uiState.hfTokenInput,
                        onValueChange = viewModel::updateHfToken,
                        enabled = !isDownloading,
                        placeholder = {
                            Text(
                                text = "hf_...",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = SlateOutline,
                            focusedContainerColor = SlateSurfaceHigh,
                            unfocusedContainerColor = SlateSurfaceHigh,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hf_token_input")
                    )
                }

                // Download / Cancel CTA
                if (isDownloading) {
                    OutlinedButton(
                        onClick = viewModel::cancelGgufDownload,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CoralError.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CoralContainer,
                            contentColor = CoralError
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("cancel_download_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Cancel Download",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Button(
                        onClick = viewModel::startGgufDownload,
                        enabled = uiState.downloadUrlInput.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("start_download_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Save GGUF to Internal Storage",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Active Download Progress / Status Card
        when (val dlState = uiState.downloadState) {
            is DownloadUiState.Idle -> Unit
            is DownloadUiState.Connecting -> {
                item {
                    Surface(
                        color = SlateSurface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Connecting to Hugging Face…",
                                style = MaterialTheme.typography.titleSmall,
                                color = ElectricCyan
                            )
                            Text(
                                text = dlState.fileName,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            LinearProgressIndicator(
                                color = ElectricCyan,
                                trackColor = SlateSurfaceHigh,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
            is DownloadUiState.Downloading -> {
                item {
                    val progress = if (dlState.totalBytes > 0L) {
                        (dlState.bytesRead.toFloat() / dlState.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else {
                        null
                    }
                    Surface(
                        color = SlateSurface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = dlState.fileName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${GgufDownloadRepository.formatFileSize(dlState.bytesPerSec)}/s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldAccent
                                )
                            }

                            if (progress != null) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    color = ElectricCyan,
                                    trackColor = SlateSurfaceHigh,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                val pct = (progress * 100f).toInt()
                                Text(
                                    text = "${GgufDownloadRepository.formatFileSize(dlState.bytesRead)} / ${GgufDownloadRepository.formatFileSize(dlState.totalBytes)} ($pct%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = ElectricCyan,
                                    trackColor = SlateSurfaceHigh,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "${GgufDownloadRepository.formatFileSize(dlState.bytesRead)} downloaded",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
            is DownloadUiState.Completed -> {
                item {
                    Surface(
                        color = EmeraldContainer,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Download complete",
                                tint = EmeraldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Saved ${dlState.fileName} to internal storage.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
            is DownloadUiState.Error -> {
                item {
                    Surface(
                        color = CoralContainer,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, CoralError.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = "Download error",
                                tint = CoralError,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = dlState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Saved Files Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Saved in App Internal Storage",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = uiState.modelsDirectoryPath,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (uiState.savedFiles.isEmpty()) {
            item {
                Surface(
                    color = SlateSurface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "No GGUF models downloaded yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "Tap a Gemma 4 E2B preset above or paste any Hugging Face .gguf resolve URL to save it locally.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(uiState.savedFiles, key = { it.name }) { file ->
                SavedGgufCard(
                    file = file,
                    onCopyPath = {
                        clipboardManager.setText(AnnotatedString(file.absolutePath))
                        onShowMessage(copiedPathMsg)
                    },
                    onDelete = { viewModel.deleteSavedGguf(file.name) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun SavedGgufCard(
    file: SavedGgufFile,
    onCopyPath: () -> Unit,
    onDelete: () -> Unit
) {
    val dateStr = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(file.lastModifiedMs))
    Surface(
        color = SlateSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${GgufDownloadRepository.formatFileSize(file.sizeBytes)} · $dateStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = if (file.isValidGgufHeader) EmeraldContainer else AmberContainer,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (file.isValidGgufHeader) Icons.Filled.Verified else Icons.Filled.Warning,
                            contentDescription = if (file.isValidGgufHeader) "Valid GGUF header" else "Unverified header",
                            tint = if (file.isValidGgufHeader) EmeraldAccent else AmberWarning,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (file.isValidGgufHeader) "GGUF" else "CHECK",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (file.isValidGgufHeader) EmeraldAccent else AmberWarning,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onCopyPath,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy Path", color = ElectricCyan)
                }

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete ${file.name}",
                        tint = CoralError
                    )
                }
            }
        }
    }
}
