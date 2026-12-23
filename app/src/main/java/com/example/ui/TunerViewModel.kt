package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiChatMessage
import com.example.data.AiCoderRepository
import com.example.data.CodeGenerator
import com.example.data.CodeTarget
import com.example.data.DeviceSpecs
import com.example.data.DownloadProgressEvent
import com.example.data.GemmaQuantType
import com.example.data.GgufDownloadRepository
import com.example.data.HardwareBackend
import com.example.data.KvCacheType
import com.example.data.MemoryEstimate
import com.example.data.MemoryEstimator
import com.example.data.ModelVariant
import com.example.data.PresetCatalog
import com.example.data.SavedGgufFile
import com.example.data.TargetRamTier
import com.example.data.TuningConfig
import com.example.data.TuningPreferencesRepository
import com.example.data.TuningPreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val TAG = "TunerViewModel"

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val partialText: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

sealed interface DownloadUiState {
    data object Idle : DownloadUiState
    data class Connecting(val fileName: String) : DownloadUiState
    data class Downloading(
        val fileName: String,
        val bytesRead: Long,
        val totalBytes: Long,
        val bytesPerSec: Long
    ) : DownloadUiState
    data class Completed(val fileName: String) : DownloadUiState
    data class Error(val message: String) : DownloadUiState
}

enum class MainDestination {
    TUNE,
    CODE,
    DOWNLOADS,
    AI_CODER
}

enum class TunerSection(val title: String) {
    QUANT_MEMORY("Quant"),
    ANDROID_RUNTIME("Runtime"),
    SAMPLING_QLORA("LoRA")
}

data class StudioUiState(
    val activeTab: MainDestination = MainDestination.TUNE,
    val activeTunerSection: TunerSection = TunerSection.QUANT_MEMORY,
    val deviceSpecs: DeviceSpecs,
    val config: TuningConfig,
    val memoryEstimate: MemoryEstimate,
    val activePresetId: String? = null,
    val selectedCodeTarget: CodeTarget = CodeTarget.TERMUX_CLI,
    val generatedCode: String = "",
    val attachConfigToAi: Boolean = true,
    val chatMessages: List<AiChatMessage> = emptyList(),
    val aiState: AiUiState = AiUiState.Idle,
    val lastAiPrompt: String? = null,
    val downloadUrlInput: String = "",
    val hfTokenInput: String = "",
    val downloadState: DownloadUiState = DownloadUiState.Idle,
    val savedFiles: List<SavedGgufFile> = emptyList(),
    val freeInternalStorageBytes: Long = 0L,
    val modelsDirectoryPath: String = ""
)

class TunerViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = TuningPreferencesRepository(application.applicationContext)
    private val aiRepo = AiCoderRepository()
    private val downloadRepo = GgufDownloadRepository(application.applicationContext)

    private val initialSpecs = MemoryEstimator.readDeviceSpecs(application.applicationContext)
    private val initialConfig = TuningConfig(threads = initialSpecs.recommendedThreads)

    private val _uiState = MutableStateFlow(
        StudioUiState(
            deviceSpecs = initialSpecs,
            config = initialConfig,
            memoryEstimate = MemoryEstimator.estimate(initialConfig, initialSpecs),
            generatedCode = CodeGenerator.generate(CodeTarget.TERMUX_CLI, initialConfig, initialSpecs),
            savedFiles = downloadRepo.listSavedFiles(),
            freeInternalStorageBytes = downloadRepo.getAvailableInternalBytes(),
            modelsDirectoryPath = downloadRepo.modelsDir().absolutePath
        )
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var activeAiJob: Job? = null
    private var activeDownloadJob: Job? = null

    init {
        viewModelScope.launch {
            try {
                val savedConfig = prefsRepo.observeConfig(initialSpecs.recommendedThreads).first()
                applyConfigUpdate(savedConfig, presetId = matchPresetId(savedConfig), persist = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Unable to load saved tuning preferences", e)
            }
        }
    }

    fun selectTab(tab: MainDestination) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == MainDestination.DOWNLOADS) {
            refreshSavedFiles()
        }
    }

    fun selectTunerSection(section: TunerSection) {
        _uiState.update { it.copy(activeTunerSection = section) }
    }

    fun selectCodeTarget(target: CodeTarget) {
        _uiState.update { state ->
            state.copy(
                selectedCodeTarget = target,
                generatedCode = CodeGenerator.generate(target, state.config, state.deviceSpecs)
            )
        }
    }

    fun applyPreset(preset: TuningPreset) {
        applyConfigUpdate(preset.config, presetId = preset.id, persist = true)
    }

    fun updateVariant(variant: ModelVariant) {
        updateConfig { it.copy(variant = variant) }
    }

    fun updateQuant(quant: GemmaQuantType) {
        updateConfig { it.copy(quantType = quant) }
    }

    fun toggleImatrix(enabled: Boolean) {
        updateConfig { it.copy(useImatrix = enabled) }
    }

    fun updateTargetRam(tier: TargetRamTier) {
        updateConfig { it.copy(targetRamTier = tier) }
    }

    fun updateBackend(backend: HardwareBackend) {
        updateConfig { current ->
            val nextGpuLayers = if (backend == HardwareBackend.VULKAN_GPU && current.gpuLayers == 0) {
                24
            } else if (backend != HardwareBackend.VULKAN_GPU) {
                0
            } else {
                current.gpuLayers
            }
            current.copy(backend = backend, gpuLayers = nextGpuLayers)
        }
    }

    fun updateContextLength(ctx: Int) {
        updateConfig { it.copy(contextLength = ctx) }
    }

    fun updateKvCache(kv: KvCacheType) {
        updateConfig { it.copy(kvCacheType = kv) }
    }

    fun updateThreads(threads: Int) {
        updateConfig { it.copy(threads = threads.coerceIn(1, 12)) }
    }

    fun updateBatchSize(batch: Int) {
        updateConfig { it.copy(batchSize = batch) }
    }

    fun updateGpuLayers(layers: Int) {
        updateConfig { it.copy(gpuLayers = layers.coerceIn(0, 40)) }
    }

    fun toggleFlashAttention(enabled: Boolean) {
        updateConfig { it.copy(flashAttention = enabled) }
    }

    fun toggleMmap(enabled: Boolean) {
        updateConfig { it.copy(useMmap = enabled) }
    }

    fun toggleMlock(enabled: Boolean) {
        updateConfig { it.copy(useMlock = enabled) }
    }

    fun updateTemperature(temp: Float) {
        updateConfig { it.copy(temperature = temp) }
    }

    fun updateMinP(minP: Float) {
        updateConfig { it.copy(minP = minP) }
    }

    fun updateTopK(topK: Int) {
        updateConfig { it.copy(topK = topK) }
    }

    fun updateTopP(topP: Float) {
        updateConfig { it.copy(topP = topP) }
    }

    fun updateRepeatPenalty(penalty: Float) {
        updateConfig { it.copy(repeatPenalty = penalty) }
    }

    fun updateLoraRank(rank: Int) {
        updateConfig { it.copy(loraRank = rank, loraAlpha = rank * 2) }
    }

    fun updateLoraLearningRate(lr: String) {
        updateConfig { it.copy(loraLearningRate = lr) }
    }

    fun updateLoraEpochs(epochs: Int) {
        updateConfig { it.copy(loraEpochs = epochs) }
    }

    fun updateLoraSeqLen(seqLen: Int) {
        updateConfig { it.copy(loraSeqLen = seqLen) }
    }

    fun toggleAttachConfigToAi(attached: Boolean) {
        _uiState.update { it.copy(attachConfigToAi = attached) }
    }

    // Download Manager actions
    fun updateDownloadUrl(url: String) {
        _uiState.update { state ->
            val clearedError = if (state.downloadState is DownloadUiState.Error) {
                DownloadUiState.Idle
            } else {
                state.downloadState
            }
            state.copy(downloadUrlInput = url, downloadState = clearedError)
        }
    }

    fun updateHfToken(token: String) {
        _uiState.update { it.copy(hfTokenInput = token) }
    }

    fun refreshSavedFiles() {
        _uiState.update {
            it.copy(
                savedFiles = downloadRepo.listSavedFiles(),
                freeInternalStorageBytes = downloadRepo.getAvailableInternalBytes()
            )
        }
    }

    fun startGgufDownload() {
        val state = _uiState.value
        val url = state.downloadUrlInput.trim()
        val token = state.hfTokenInput.trim().ifEmpty { null }

        activeDownloadJob?.cancel()
        activeDownloadJob = viewModelScope.launch {
            try {
                downloadRepo.downloadGguf(url, token).collect { event ->
                    when (event) {
                        is DownloadProgressEvent.Connecting -> {
                            _uiState.update {
                                it.copy(downloadState = DownloadUiState.Connecting(event.fileName))
                            }
                        }
                        is DownloadProgressEvent.Downloading -> {
                            _uiState.update {
                                it.copy(
                                    downloadState = DownloadUiState.Downloading(
                                        fileName = event.fileName,
                                        bytesRead = event.bytesRead,
                                        totalBytes = event.totalBytes,
                                        bytesPerSec = event.bytesPerSec
                                    )
                                )
                            }
                        }
                        is DownloadProgressEvent.Completed -> {
                            _uiState.update {
                                it.copy(
                                    downloadState = DownloadUiState.Completed(event.file.name),
                                    savedFiles = downloadRepo.listSavedFiles(),
                                    freeInternalStorageBytes = downloadRepo.getAvailableInternalBytes()
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update {
                    it.copy(
                        downloadState = DownloadUiState.Idle,
                        savedFiles = downloadRepo.listSavedFiles(),
                        freeInternalStorageBytes = downloadRepo.getAvailableInternalBytes()
                    )
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "GGUF download failed", e)
                _uiState.update {
                    it.copy(
                        downloadState = DownloadUiState.Error(
                            e.localizedMessage ?: "Failed to download GGUF file."
                        ),
                        savedFiles = downloadRepo.listSavedFiles(),
                        freeInternalStorageBytes = downloadRepo.getAvailableInternalBytes()
                    )
                }
            }
        }
    }

    fun cancelGgufDownload() {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        _uiState.update {
            it.copy(
                downloadState = DownloadUiState.Idle,
                savedFiles = downloadRepo.listSavedFiles(),
                freeInternalStorageBytes = downloadRepo.getAvailableInternalBytes()
            )
        }
    }

    fun deleteSavedGguf(fileName: String) {
        downloadRepo.deleteFile(fileName)
        refreshSavedFiles()
    }

    fun askAiAboutCurrentScript() {
        val state = _uiState.value
        val prompt = buildString {
            appendLine("Review and optimize this ${state.selectedCodeTarget.title} setup for Gemma 4 E2B on my Android phone (${state.deviceSpecs.deviceModel}, ${String.format(java.util.Locale.US, "%.1f", state.deviceSpecs.totalRamGb)} GB RAM):")
            appendLine()
            appendLine("```${state.selectedCodeTarget.fileExtension}")
            appendLine(state.generatedCode)
            appendLine("```")
            appendLine()
            append("Highlight any RAM/OOM risks, Termux/NDK flags to improve tokens/sec, and give me an improved version.")
        }
        _uiState.update { it.copy(activeTab = MainDestination.AI_CODER) }
        sendAiPrompt(prompt)
    }

    fun sendAiPrompt(promptText: String) {
        val trimmed = promptText.trim()
        if (trimmed.isEmpty()) return

        activeAiJob?.cancel()
        val stateBefore = _uiState.value
        val historySnapshot = stateBefore.chatMessages
        val userMsg = AiChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = trimmed
        )

        _uiState.update {
            it.copy(
                chatMessages = it.chatMessages + userMsg,
                aiState = AiUiState.Loading,
                lastAiPrompt = trimmed
            )
        }

        activeAiJob = viewModelScope.launch {
            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    aiRepo.streamReply(
                        history = historySnapshot,
                        userPrompt = trimmed,
                        attachedConfig = if (stateBefore.attachConfigToAi) stateBefore.config else null,
                        deviceSpecs = stateBefore.deviceSpecs,
                        memoryEstimate = stateBefore.memoryEstimate
                    ).collect { chunk ->
                        accumulated.append(chunk)
                        _uiState.update {
                            it.copy(aiState = AiUiState.Streaming(accumulated.toString()))
                        }
                    }
                }
                val finalText = accumulated.toString().trim()
                if (finalText.isNotEmpty()) {
                    val modelMsg = AiChatMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = finalText
                    )
                    _uiState.update {
                        it.copy(
                            chatMessages = it.chatMessages + modelMsg,
                            aiState = AiUiState.Idle
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(aiState = AiUiState.Error("Gemini returned an empty response. Please try again."))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                _uiState.update {
                    it.copy(aiState = AiUiState.Error("Request timed out after 60 seconds. Check your connection and retry."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI generation failed", e)
                _uiState.update {
                    it.copy(
                        aiState = AiUiState.Error(
                            e.localizedMessage ?: "AI generation failed. Verify network & Firebase App Check."
                        )
                    )
                }
            }
        }
    }

    fun retryLastAiPrompt() {
        val last = _uiState.value.lastAiPrompt ?: return
        _uiState.update { state ->
            val trimmedList = if (state.chatMessages.lastOrNull()?.isUser == true) {
                state.chatMessages.dropLast(1)
            } else {
                state.chatMessages
            }
            state.copy(chatMessages = trimmedList, aiState = AiUiState.Idle)
        }
        sendAiPrompt(last)
    }

    fun clearAiChat() {
        activeAiJob?.cancel()
        _uiState.update {
            it.copy(
                chatMessages = emptyList(),
                aiState = AiUiState.Idle,
                lastAiPrompt = null
            )
        }
    }

    private inline fun updateConfig(transform: (TuningConfig) -> TuningConfig) {
        val next = transform(_uiState.value.config)
        applyConfigUpdate(next, presetId = matchPresetId(next), persist = true)
    }

    private fun applyConfigUpdate(config: TuningConfig, presetId: String?, persist: Boolean) {
        _uiState.update { state ->
            val estimate = MemoryEstimator.estimate(config, state.deviceSpecs)
            val code = CodeGenerator.generate(state.selectedCodeTarget, config, state.deviceSpecs)
            state.copy(
                config = config,
                memoryEstimate = estimate,
                activePresetId = presetId,
                generatedCode = code
            )
        }
        if (persist) {
            viewModelScope.launch {
                try {
                    prefsRepo.saveConfig(config)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to save tuning config", e)
                }
            }
        }
    }

    private fun matchPresetId(config: TuningConfig): String? {
        return PresetCatalog.presets.firstOrNull { it.config == config }?.id
    }
}
