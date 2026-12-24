package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ForgeExportRepository
import com.example.data.SavedForgeZip
import com.example.ui.ForgeStatus
import com.example.ui.ForgeUiState
import com.example.ui.ForgeViewModel
import com.example.ui.components.ForgeCard
import com.example.ui.components.ForgeCodeCard
import com.example.ui.components.ForgeSwitchRow
import com.example.ui.components.ForgeTextField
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ForgeTabScreen(
    uiState: ForgeUiState,
    viewModel: ForgeViewModel,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = uiState.config
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val copiedPathMsg = stringResource(R.string.msg_copied_path)
    val isBuilding = uiState.status is ForgeStatus.Building

    val saveAsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.forgeAndSaveToUri(uri)
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.importFolder(treeUri)
        }
    }

    val shareZip: (String) -> Unit = { fileName ->
        val shareUri = viewModel.getShareUri(fileName)
        if (shareUri != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ForgeAPK ZIP"))
        } else {
            onShowMessage("Tap Forge & Save ZIP first.")
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "ForgeAPK Studio",
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary
                )
                Text(
                    text = "Generate an offline-ready Android project ZIP pre-configured for Code On The Go (AGP 9.3.1, compileSdk 36).",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )
            }
        }

        item {
            ForgeCard(
                title = "Source (URL or Folder)",
                subtitle = "Choose a Website URL or your personal offline folder",
                icon = Icons.Filled.FolderOpen
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !cfg.useCustomFolder,
                        onClick = { viewModel.setUseCustomFolder(false) },
                        label = { Text("Website URL", style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = ElectricCyan
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mode_website_url_chip")
                    )
                    FilterChip(
                        selected = cfg.useCustomFolder,
                        onClick = { viewModel.setUseCustomFolder(true) },
                        label = { Text("Use Folder", style = MaterialTheme.typography.labelLarge) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = ElectricCyan
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mode_use_folder_chip")
                    )
                }
                if (!cfg.useCustomFolder) {
                    ForgeTextField(
                        label = "Website URL",
                        value = cfg.targetUrl,
                        placeholder = "https://example.com",
                        onValueChange = viewModel::updateTargetUrl,
                        keyboardType = KeyboardType.Uri,
                        testTag = "forge_url_input"
                    )
                } else {
                    Surface(
                        color = SlateSurfaceHigh,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, SlateOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Personal Folder (Offline Files)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "index.html & assets -> app/src/main/assets/\nMainActivity.java / .kt -> app/src/main/java/${cfg.safePackage.replace('.', '/')}/",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = TextSecondary
                            )
                            if (cfg.customFiles.isNotEmpty()) {
                                val hasHtml = cfg.customFiles.any { it.fileName.endsWith(".html", ignoreCase = true) }
                                val hasJava = cfg.customFiles.any { it.fileName == "MainActivity.java" }
                                val hasKt = cfg.customFiles.any { it.fileName == "MainActivity.kt" }
                                val tags = buildList {
                                    add("${cfg.customFiles.size} file(s)")
                                    if (hasHtml) add("HTML")
                                    if (hasJava) add("MainActivity.java")
                                    if (hasKt) add("MainActivity.kt")
                                }.joinToString(" · ")
                                Text(
                                    text = "${cfg.customFolderName.ifBlank { "Selected folder" }} — $tags",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = EmeraldAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            uiState.folderNotice?.let { notice ->
                                Text(
                                    text = notice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CoralError
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { folderLauncher.launch(null) },
                                    enabled = !uiState.isImportingFolder,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("choose_folder_button")
                                ) {
                                    if (uiState.isImportingFolder) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = ObsidianBg
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Reading...")
                                    } else {
                                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(if (cfg.customFiles.isEmpty()) "Choose Folder" else "Change Folder")
                                    }
                                }
                                if (cfg.customFiles.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = viewModel::clearCustomFolder,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("clear_folder_button")
                                    ) {
                                        Text("Clear")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            ForgeCard(
                title = "App Details",
                subtitle = cfg.zipFileName,
                icon = Icons.Filled.Build
            ) {
                ForgeTextField(
                    label = "App Name",
                    value = cfg.appName,
                    placeholder = "My Web App",
                    onValueChange = viewModel::updateAppName,
                    testTag = "forge_app_name_input"
                )
                ForgeTextField(
                    label = "Package ID",
                    value = cfg.packageName,
                    placeholder = "com.forgeapk.webapp",
                    onValueChange = viewModel::updatePackageName,
                    testTag = "forge_package_input"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ForgeTextField(
                        label = "Version",
                        value = cfg.versionName,
                        placeholder = "1.0.0",
                        onValueChange = viewModel::updateVersionName,
                        modifier = Modifier.weight(1.3f),
                        testTag = "forge_version_input"
                    )
                    ForgeTextField(
                        label = "Code",
                        value = cfg.versionCode.toString(),
                        placeholder = "1",
                        onValueChange = viewModel::updateVersionCode,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(0.7f),
                        testTag = "forge_version_code_input"
                    )
                }
                ForgeTextField(
                    label = "Signing Org (keytool O=)",
                    value = cfg.signingOrg,
                    placeholder = "ForgeAPK Builder",
                    onValueChange = viewModel::updateSigningOrg,
                    testTag = "forge_org_input"
                )
            }
        }

        item {
            ForgeCard(
                title = "Options & Permissions",
                subtitle = "Exact AndroidManifest & GitHub workflow settings",
                icon = Icons.Filled.Security
            ) {
                ForgeSwitchRow(
                    title = "GitHub Actions Workflow",
                    subtitle = "Adds Build Android APK -> Run workflow",
                    checked = cfg.includeGithubWorkflow,
                    onCheckedChange = viewModel::toggleGithubWorkflow,
                    testTag = "switch_workflow"
                )
                ForgeSwitchRow(
                    title = "JavaScript",
                    subtitle = "Enable JS in WebView",
                    checked = cfg.enableJavaScript,
                    onCheckedChange = viewModel::toggleJavaScript
                )
                ForgeSwitchRow(
                    title = "Pinch-to-Zoom",
                    subtitle = "Allow zooming on mobile web pages",
                    checked = cfg.enableZoomControls,
                    onCheckedChange = viewModel::toggleZoomControls
                )
                ForgeSwitchRow(
                    title = "Allow HTTP",
                    subtitle = "Enable cleartext traffic for local URLs",
                    checked = cfg.allowCleartextHttp,
                    onCheckedChange = viewModel::toggleCleartext
                )

                Text(
                    text = "Optional Permissions",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = cfg.permCamera,
                        onClick = { viewModel.togglePermCamera(!cfg.permCamera) },
                        label = { Text("CAMERA") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = ElectricCyan
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    FilterChip(
                        selected = cfg.permRecordAudio,
                        onClick = { viewModel.togglePermAudio(!cfg.permRecordAudio) },
                        label = { Text("AUDIO") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = ElectricCyan
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                    FilterChip(
                        selected = cfg.permVibrate,
                        onClick = { viewModel.togglePermVibrate(!cfg.permVibrate) },
                        label = { Text("VIBRATE") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = ElectricCyan
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = viewModel::forgeAndSaveToDownloads,
                    enabled = !isBuilding,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("forge_save_downloads_button")
                ) {
                    if (isBuilding) {
                        CircularProgressIndicator(
                            color = ObsidianBg,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.FolderZip,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isBuilding) "Forging ZIP…" else "Forge & Save ZIP to Downloads",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { saveAsLauncher.launch(cfg.zipFileName) },
                        enabled = !isBuilding,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SlateOutline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SlateSurfaceHigh,
                            contentColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("forge_save_as_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SaveAs,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save As…", style = MaterialTheme.typography.titleSmall)
                    }

                    OutlinedButton(
                        onClick = { shareZip(cfg.zipFileName) },
                        enabled = !isBuilding && uiState.savedZips.any { it.fileName == cfg.zipFileName },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CyanContainer.copy(alpha = 0.35f),
                            contentColor = ElectricCyan
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("forge_share_zip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share ZIP", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        when (val st = uiState.status) {
            is ForgeStatus.Success -> {
                item {
                    Surface(
                        color = EmeraldContainer,
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Saved",
                                    tint = EmeraldAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Saved to Downloads!",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EmeraldAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = st.visibleLocation,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TextButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(st.visibleLocation))
                                        onShowMessage(copiedPathMsg)
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.ContentCopy, null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy Path", color = ElectricCyan)
                                }
                                TextButton(
                                    onClick = { shareZip(st.fileName) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.Share, null, tint = EmeraldAccent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share", color = EmeraldAccent)
                                }
                            }
                        }
                    }
                }
            }
            is ForgeStatus.Error -> {
                item {
                    Surface(
                        color = CoralContainer,
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, CoralError.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(Icons.Filled.ErrorOutline, "Error", tint = CoralError, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(st.message, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        }
                    }
                }
            }
            else -> Unit
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
fun FilesTabScreen(
    uiState: ForgeUiState,
    viewModel: ForgeViewModel,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val copiedMsg = stringResource(R.string.msg_copied)
    val activeFile = uiState.generatedFiles.firstOrNull {
        it.path == uiState.selectedFilePath
    } ?: uiState.generatedFiles.firstOrNull()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Generated Project Files",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "${uiState.generatedFiles.size} files packaged in ${uiState.config.zipFileName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uiState.generatedFiles.forEach { file ->
                    val shortName = file.path.substringAfterLast('/')
                    val selected = file.path == uiState.selectedFilePath
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectFile(file.path) },
                        label = {
                            Text(
                                text = shortName,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = ElectricCyan
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
        }

        if (activeFile != null) {
            item {
                if (activeFile.isBinary && activeFile.rawBytes != null) {
                    Surface(
                        color = SlateSurfaceHigh,
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, SlateOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = activeFile.path,
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = ElectricCyan
                            )
                            Text(
                                text = "Binary asset (${ForgeExportRepository.formatSize(activeFile.rawBytes.size.toLong())}) — packaged unchanged inside the ZIP.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    ForgeCodeCard(
                        code = activeFile.content,
                        title = activeFile.path,
                        onCopy = {
                            clipboard.setText(AnnotatedString(activeFile.content))
                            onShowMessage(copiedMsg)
                        },
                        showLineNumbers = true
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
fun ExportsTabScreen(
    uiState: ForgeUiState,
    viewModel: ForgeViewModel,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val copiedKeytoolMsg = stringResource(R.string.msg_copied_keytool)
    val copiedPathMsg = stringResource(R.string.msg_copied_path)
    val cfg = uiState.config

    val shareZip: (String) -> Unit = { fileName ->
        val shareUri = viewModel.getShareUri(fileName)
        if (shareUri != null) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ForgeAPK ZIP"))
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ForgeCard(
                title = "Option 1: Cloud (GitHub Actions)",
                subtitle = "Exact build steps (~2 minutes)",
                icon = Icons.Filled.CloudUpload
            ) {
                GuideStep("1. Extract this ZIP and upload all files to a GitHub repository.")
                GuideStep("2. Open the Actions tab on GitHub and click Build Android APK -> Run workflow.")
                GuideStep("3. Download ${cfg.artifactName} to get your installable .apk file.")
            }
        }

        item {
            ForgeCard(
                title = "Option 2: Offline (Code On The Go / Studio)",
                subtitle = "AGP 9.3.1 · Gradle 9.6.1 · compileSdk 36",
                icon = Icons.Filled.Description
            ) {
                GuideStep("1. Extract this ZIP and open the folder in Code On The Go (or Android Studio).")
                GuideStep("2. Tap Sync, then Play (or run gradle assembleDebug in Terminal).")
                GuideStep("3. Your APK will be at app/build/outputs/apk/debug/app-debug.apk.")
            }
        }

        item {
            ForgeCard(
                title = "Release Signing Command",
                subtitle = "Create release.jks for signed APKs",
                icon = Icons.Filled.Key
            ) {
                ForgeCodeCard(
                    code = cfg.keytoolCommand,
                    title = "bash",
                    onCopy = {
                        clipboard.setText(AnnotatedString(cfg.keytoolCommand))
                        onShowMessage(copiedKeytoolMsg)
                    }
                )
            }
        }

        item {
            Text(
                text = "Saved Project ZIPs (${uiState.savedZips.size})",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        }

        if (uiState.savedZips.isEmpty()) {
            item {
                Surface(
                    color = SlateSurface,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No ZIPs forged yet. Go to the Forge tab and tap \"Forge & Save ZIP to Downloads\".",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(uiState.savedZips, key = { it.fileName }) { zip ->
                SavedZipRow(
                    zip = zip,
                    onCopyPath = {
                        clipboard.setText(AnnotatedString(zip.visibleLocation))
                        onShowMessage(copiedPathMsg)
                    },
                    onShare = { shareZip(zip.fileName) },
                    onDelete = { viewModel.deleteExport(zip.fileName) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun GuideStep(text: String) {
    Surface(
        color = SlateSurfaceHigh,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
            modifier = Modifier.padding(14.dp)
        )
    }
}

@Composable
private fun SavedZipRow(
    zip: SavedForgeZip,
    onCopyPath: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val date = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(zip.lastModifiedMs))
    Surface(
        color = SlateSurface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.FolderZip, null, tint = ElectricCyan, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = zip.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ForgeExportRepository.formatSize(zip.sizeBytes)} · $date",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
            Text(
                text = zip.visibleLocation,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.bodySmall,
                color = EmeraldAccent
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onCopyPath, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Text("Copy Path", color = TextPrimary)
                }
                TextButton(onClick = onShare, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Text("Share", color = ElectricCyan)
                }
                IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Filled.DeleteOutline, "Delete ${zip.fileName}", tint = CoralError)
                }
            }
        }
    }
}
