package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ForgeConfig
import com.example.data.ForgeExportRepository
import com.example.data.ForgeFolderImporter
import com.example.data.ForgeProjectFile
import com.example.data.ForgeProjectGenerator
import com.example.data.SavedForgeZip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "ForgeViewModel"

enum class ForgeTab {
    FORGE,
    FILES,
    EXPORTS
}

sealed interface ForgeStatus {
    data object Idle : ForgeStatus
    data object Building : ForgeStatus
    data class Success(val fileName: String, val visibleLocation: String) : ForgeStatus
    data class Error(val message: String) : ForgeStatus
}

data class ForgeUiState(
    val activeTab: ForgeTab = ForgeTab.FORGE,
    val config: ForgeConfig = ForgeConfig(),
    val status: ForgeStatus = ForgeStatus.Idle,
    val isImportingFolder: Boolean = false,
    val folderNotice: String? = null,
    val generatedFiles: List<ForgeProjectFile> = ForgeProjectGenerator.generateFiles(ForgeConfig()),
    val selectedFilePath: String = "README.md",
    val savedZips: List<SavedForgeZip> = emptyList()
)

class ForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = ForgeExportRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(
        ForgeUiState(
            savedZips = repo.listSavedZips()
        )
    )
    val uiState: StateFlow<ForgeUiState> = _uiState.asStateFlow()

    fun selectTab(tab: ForgeTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == ForgeTab.EXPORTS) {
            refreshExports()
        }
    }

    fun updateAppName(v: String) = updateConfig { it.copy(appName = v) }
    fun updatePackageName(v: String) = updateConfig { it.copy(packageName = v) }
    fun updateVersionName(v: String) = updateConfig { it.copy(versionName = v) }
    fun updateVersionCode(raw: String) {
        val parsed = raw.filter { it.isDigit() }.toIntOrNull() ?: 1
        updateConfig { it.copy(versionCode = parsed.coerceIn(1, 99999)) }
    }
    fun updateTargetUrl(v: String) = updateConfig { it.copy(targetUrl = v) }
    fun setUseCustomFolder(enabled: Boolean) = updateConfig { it.copy(useCustomFolder = enabled) }
    fun clearCustomFolder() {
        _uiState.update { it.copy(folderNotice = null) }
        updateConfig { it.copy(customFolderName = "", customFiles = emptyList()) }
    }
    fun importFolder(treeUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingFolder = true, folderNotice = null, status = ForgeStatus.Idle) }
            try {
                ForgeFolderImporter.importTree(getApplication(), treeUri).fold(
                    onSuccess = { imported ->
                        val notice = if (imported.skippedCount > 0) {
                            "${imported.skippedCount} oversized/extra file(s) skipped."
                        } else {
                            null
                        }
                        _uiState.update { state ->
                            val next = state.config.copy(
                                useCustomFolder = true,
                                customFolderName = imported.folderName,
                                customFiles = imported.files
                            )
                            val files = ForgeProjectGenerator.generateFiles(next)
                            val keepPath = if (files.any { it.path == state.selectedFilePath }) {
                                state.selectedFilePath
                            } else {
                                "README.md"
                            }
                            state.copy(
                                config = next,
                                isImportingFolder = false,
                                folderNotice = notice,
                                generatedFiles = files,
                                selectedFilePath = keepPath
                            )
                        }
                    },
                    onFailure = { e ->
                        Log.e(TAG, "Folder import failed", e)
                        _uiState.update {
                            it.copy(
                                isImportingFolder = false,
                                status = ForgeStatus.Error(e.localizedMessage ?: "Could not read folder.")
                            )
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }
    fun updateSigningOrg(v: String) = updateConfig { it.copy(signingOrg = v) }
    fun toggleJavaScript(v: Boolean) = updateConfig { it.copy(enableJavaScript = v) }
    fun toggleZoomControls(v: Boolean) = updateConfig { it.copy(enableZoomControls = v) }
    fun toggleCleartext(v: Boolean) = updateConfig { it.copy(allowCleartextHttp = v) }
    fun toggleGithubWorkflow(v: Boolean) = updateConfig { it.copy(includeGithubWorkflow = v) }
    fun togglePermCamera(v: Boolean) = updateConfig { it.copy(permCamera = v) }
    fun togglePermAudio(v: Boolean) = updateConfig { it.copy(permRecordAudio = v) }
    fun togglePermVibrate(v: Boolean) = updateConfig { it.copy(permVibrate = v) }

    fun selectFile(path: String) {
        _uiState.update { it.copy(selectedFilePath = path) }
    }

    fun refreshExports() {
        _uiState.update { it.copy(savedZips = repo.listSavedZips()) }
    }

    fun getShareUri(fileName: String): Uri? = repo.getShareUri(fileName)

    fun forgeAndSaveToDownloads() {
        val cfg = _uiState.value.config
        viewModelScope.launch {
            _uiState.update { it.copy(status = ForgeStatus.Building) }
            try {
                repo.saveToDownloads(cfg).fold(
                    onSuccess = { saved ->
                        _uiState.update {
                            it.copy(
                                status = ForgeStatus.Success(saved.fileName, saved.visibleLocation),
                                savedZips = repo.listSavedZips()
                            )
                        }
                    },
                    onFailure = { e ->
                        Log.e(TAG, "Save to Downloads failed", e)
                        _uiState.update {
                            it.copy(status = ForgeStatus.Error(e.localizedMessage ?: "Export failed."))
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun forgeAndSaveToUri(uri: Uri) {
        val cfg = _uiState.value.config
        viewModelScope.launch {
            _uiState.update { it.copy(status = ForgeStatus.Building) }
            try {
                repo.saveToSafUri(uri, cfg).fold(
                    onSuccess = { saved ->
                        _uiState.update {
                            it.copy(
                                status = ForgeStatus.Success(saved.fileName, saved.visibleLocation),
                                savedZips = repo.listSavedZips()
                            )
                        }
                    },
                    onFailure = { e ->
                        Log.e(TAG, "Save via SAF failed", e)
                        _uiState.update {
                            it.copy(status = ForgeStatus.Error(e.localizedMessage ?: "Export failed."))
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun deleteExport(fileName: String) {
        repo.deleteZip(fileName)
        refreshExports()
    }

    private inline fun updateConfig(transform: (ForgeConfig) -> ForgeConfig) {
        _uiState.update { state ->
            val next = transform(state.config)
            val files = ForgeProjectGenerator.generateFiles(next)
            val keepPath = if (files.any { it.path == state.selectedFilePath }) {
                state.selectedFilePath
            } else {
                "README.md"
            }
            state.copy(
                config = next,
                generatedFiles = files,
                selectedFilePath = keepPath,
                status = if (state.status is ForgeStatus.Error) ForgeStatus.Idle else state.status
            )
        }
    }
}
