package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tuningDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "gemma_gguf_tuner_prefs"
)

class TuningPreferencesRepository(private val context: Context) {

    private object Keys {
        val VARIANT = stringPreferencesKey("variant")
        val QUANT = stringPreferencesKey("quant")
        val IMATRIX = booleanPreferencesKey("imatrix")
        val RAM_TIER = stringPreferencesKey("ram_tier")
        val BACKEND = stringPreferencesKey("backend")
        val CTX_LEN = intPreferencesKey("ctx_len")
        val KV_CACHE = stringPreferencesKey("kv_cache")
        val THREADS = intPreferencesKey("threads")
        val BATCH = intPreferencesKey("batch")
        val GPU_LAYERS = intPreferencesKey("gpu_layers")
        val FLASH_ATTN = booleanPreferencesKey("flash_attn")
        val MMAP = booleanPreferencesKey("mmap")
        val MLOCK = booleanPreferencesKey("mlock")
        val TEMP = floatPreferencesKey("temp")
        val MIN_P = floatPreferencesKey("min_p")
        val TOP_K = intPreferencesKey("top_k")
        val TOP_P = floatPreferencesKey("top_p")
        val REPEAT_PENALTY = floatPreferencesKey("repeat_penalty")
        val LORA_RANK = intPreferencesKey("lora_rank")
        val LORA_ALPHA = intPreferencesKey("lora_alpha")
        val LORA_LR = stringPreferencesKey("lora_lr")
        val LORA_EPOCHS = intPreferencesKey("lora_epochs")
        val LORA_SEQ_LEN = intPreferencesKey("lora_seq_len")
    }

    fun observeConfig(defaultThreads: Int): Flow<TuningConfig> {
        return context.tuningDataStore.data.map { prefs ->
            TuningConfig(
                variant = prefs[Keys.VARIANT]?.let { name ->
                    ModelVariant.entries.firstOrNull { it.name == name }
                } ?: ModelVariant.TEXT_PRUNED,
                quantType = prefs[Keys.QUANT]?.let { name ->
                    GemmaQuantType.entries.firstOrNull { it.name == name }
                } ?: GemmaQuantType.Q4_K_M,
                useImatrix = prefs[Keys.IMATRIX] ?: true,
                targetRamTier = prefs[Keys.RAM_TIER]?.let { name ->
                    TargetRamTier.entries.firstOrNull { it.name == name }
                } ?: TargetRamTier.THIS_DEVICE,
                backend = prefs[Keys.BACKEND]?.let { name ->
                    HardwareBackend.entries.firstOrNull { it.name == name }
                } ?: HardwareBackend.ARM64_CPU,
                contextLength = prefs[Keys.CTX_LEN] ?: 4096,
                kvCacheType = prefs[Keys.KV_CACHE]?.let { name ->
                    KvCacheType.entries.firstOrNull { it.name == name }
                } ?: KvCacheType.Q8_0,
                threads = prefs[Keys.THREADS] ?: defaultThreads,
                batchSize = prefs[Keys.BATCH] ?: 256,
                gpuLayers = prefs[Keys.GPU_LAYERS] ?: 0,
                flashAttention = prefs[Keys.FLASH_ATTN] ?: true,
                useMmap = prefs[Keys.MMAP] ?: true,
                useMlock = prefs[Keys.MLOCK] ?: false,
                temperature = prefs[Keys.TEMP] ?: 0.7f,
                minP = prefs[Keys.MIN_P] ?: 0.05f,
                topK = prefs[Keys.TOP_K] ?: 40,
                topP = prefs[Keys.TOP_P] ?: 0.95f,
                repeatPenalty = prefs[Keys.REPEAT_PENALTY] ?: 1.05f,
                loraRank = prefs[Keys.LORA_RANK] ?: 16,
                loraAlpha = prefs[Keys.LORA_ALPHA] ?: 32,
                loraLearningRate = prefs[Keys.LORA_LR] ?: "2e-4",
                loraEpochs = prefs[Keys.LORA_EPOCHS] ?: 2,
                loraSeqLen = prefs[Keys.LORA_SEQ_LEN] ?: 2048
            )
        }
    }

    suspend fun saveConfig(config: TuningConfig) {
        context.tuningDataStore.edit { prefs ->
            prefs[Keys.VARIANT] = config.variant.name
            prefs[Keys.QUANT] = config.quantType.name
            prefs[Keys.IMATRIX] = config.useImatrix
            prefs[Keys.RAM_TIER] = config.targetRamTier.name
            prefs[Keys.BACKEND] = config.backend.name
            prefs[Keys.CTX_LEN] = config.contextLength
            prefs[Keys.KV_CACHE] = config.kvCacheType.name
            prefs[Keys.THREADS] = config.threads
            prefs[Keys.BATCH] = config.batchSize
            prefs[Keys.GPU_LAYERS] = config.gpuLayers
            prefs[Keys.FLASH_ATTN] = config.flashAttention
            prefs[Keys.MMAP] = config.useMmap
            prefs[Keys.MLOCK] = config.useMlock
            prefs[Keys.TEMP] = config.temperature
            prefs[Keys.MIN_P] = config.minP
            prefs[Keys.TOP_K] = config.topK
            prefs[Keys.TOP_P] = config.topP
            prefs[Keys.REPEAT_PENALTY] = config.repeatPenalty
            prefs[Keys.LORA_RANK] = config.loraRank
            prefs[Keys.LORA_ALPHA] = config.loraAlpha
            prefs[Keys.LORA_LR] = config.loraLearningRate
            prefs[Keys.LORA_EPOCHS] = config.loraEpochs
            prefs[Keys.LORA_SEQ_LEN] = config.loraSeqLen
        }
    }
}
