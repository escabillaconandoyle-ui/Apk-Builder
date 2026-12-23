package com.example.data

enum class GemmaQuantType(
    val cliName: String,
    val bitsPerWeight: Float,
    val textModelGb: Float,
    val fullModelGb: Float,
    val qualityLabel: String,
    val speedMultiplier: Float
) {
    IQ3_M("IQ3_M", 3.66f, 1.18f, 2.25f, "Ultra-light 4GB phone", 1.18f),
    IQ4_XS("IQ4_XS", 4.25f, 1.35f, 2.58f, "Compact 6GB sweet spot", 1.12f),
    Q4_K_S("Q4_K_S", 4.50f, 1.45f, 2.76f, "Fast mobile 4-bit", 1.08f),
    Q4_K_M("Q4_K_M", 4.85f, 1.58f, 3.05f, "Best mobile balance", 1.00f),
    Q5_K_M("Q5_K_M", 5.65f, 1.88f, 3.58f, "High fidelity 8GB+", 0.86f),
    Q6_K("Q6_K", 6.56f, 2.18f, 4.12f, "Near lossless 12GB+", 0.74f),
    Q8_0("Q8_0", 8.50f, 2.65f, 5.02f, "Reference 8-bit", 0.58f)
}

enum class KvCacheType(
    val cliValue: String,
    val label: String,
    val mbPerToken: Float
) {
    F16("f16", "FP16 (Max Accuracy)", 0.180f),
    Q8_0("q8_0", "Q8_0 (Balanced)", 0.095f),
    Q4_0("q4_0", "Q4_0 (Low RAM)", 0.052f)
}

enum class HardwareBackend(
    val label: String,
    val cmakeFlag: String,
    val speedFactor: Float
) {
    ARM64_CPU("ARM64 CPU (dotprod/i8mm)", "-DGGML_CPU_AARCH64=ON", 1.0f),
    VULKAN_GPU("Vulkan GPU (Adreno/Mali)", "-DGGML_VULKAN=ON", 1.45f),
    KLEIDIAI("Arm KleidiAI (ARMv9)", "-DGGML_CPU_KLEIDIAI=ON", 1.32f)
}

enum class ModelVariant(
    val label: String,
    val shortName: String,
    val hfRepoHint: String,
    val mmprojGb: Float
) {
    TEXT_PRUNED(
        label = "Gemma 4 E2B (Text-Only)",
        shortName = "E2B Text",
        hfRepoHint = "google/gemma-4-E2B-it",
        mmprojGb = 0f
    ),
    MULTIMODAL_FULL(
        label = "Gemma 4 E2B (Vision + Audio)",
        shortName = "E2B Omni",
        hfRepoHint = "google/gemma-4-E2B-it",
        mmprojGb = 0.42f
    )
}

enum class CodeTarget(val title: String, val subtitle: String, val fileExtension: String) {
    TERMUX_CLI("Termux CLI", "ARM64 llama.cpp build & run", "sh"),
    GGUF_QUANT("GGUF Quant", "Convert, imatrix & quantize", "sh"),
    QLORA_PY("QLoRA Py", "Fine-tune Gemma 4 E2B -> GGUF", "py"),
    ANDROID_JNI("Android JNI", "Kotlin llama.cpp binding", "kt")
}

enum class TargetRamTier(val label: String, val totalRamGb: Float?) {
    THIS_DEVICE("This Phone", null),
    RAM_4GB("4 GB", 4f),
    RAM_6GB("6 GB", 6f),
    RAM_8GB("8 GB", 8f),
    RAM_12GB("12 GB", 12f),
    RAM_16GB("16 GB", 16f)
}

enum class MemoryFitStatus(val label: String) {
    OPTIMAL("OPTIMAL FIT"),
    TIGHT("TIGHT MARGIN"),
    OOM_RISK("OOM RISK")
}

data class DeviceSpecs(
    val deviceModel: String,
    val primaryAbi: String,
    val totalRamGb: Float,
    val availableRamGb: Float,
    val cpuCores: Int,
    val recommendedThreads: Int
)

data class TuningConfig(
    val variant: ModelVariant = ModelVariant.TEXT_PRUNED,
    val quantType: GemmaQuantType = GemmaQuantType.Q4_K_M,
    val useImatrix: Boolean = true,
    val targetRamTier: TargetRamTier = TargetRamTier.THIS_DEVICE,
    val backend: HardwareBackend = HardwareBackend.ARM64_CPU,
    val contextLength: Int = 4096,
    val kvCacheType: KvCacheType = KvCacheType.Q8_0,
    val threads: Int = 4,
    val batchSize: Int = 256,
    val gpuLayers: Int = 0,
    val flashAttention: Boolean = true,
    val useMmap: Boolean = true,
    val useMlock: Boolean = false,
    val temperature: Float = 0.7f,
    val minP: Float = 0.05f,
    val topK: Int = 40,
    val topP: Float = 0.95f,
    val repeatPenalty: Float = 1.05f,
    val loraRank: Int = 16,
    val loraAlpha: Int = 32,
    val loraLearningRate: String = "2e-4",
    val loraEpochs: Int = 2,
    val loraSeqLen: Int = 2048
)

data class MemoryEstimate(
    val targetTotalRamGb: Float,
    val usableBudgetGb: Float,
    val weightsGb: Float,
    val mmprojGb: Float,
    val kvCacheGb: Float,
    val computeBufferGb: Float,
    val totalNeededGb: Float,
    val headroomGb: Float,
    val estimatedTokensPerSec: Float,
    val status: MemoryFitStatus,
    val warningTip: String?
)

data class TuningPreset(
    val id: String,
    val name: String,
    val tag: String,
    val config: TuningConfig
)

object PresetCatalog {
    val presets = listOf(
        TuningPreset(
            id = "6gb_safe",
            name = "6GB Phone Safe",
            tag = "IQ4_XS · Q4 KV",
            config = TuningConfig(
                variant = ModelVariant.TEXT_PRUNED,
                quantType = GemmaQuantType.IQ4_XS,
                useImatrix = true,
                targetRamTier = TargetRamTier.RAM_6GB,
                backend = HardwareBackend.ARM64_CPU,
                contextLength = 4096,
                kvCacheType = KvCacheType.Q4_0,
                threads = 4,
                batchSize = 256,
                gpuLayers = 0,
                flashAttention = true,
                useMmap = true,
                useMlock = false
            )
        ),
        TuningPreset(
            id = "8gb_daily",
            name = "8GB Daily Driver",
            tag = "Q4_K_M · Q8 KV",
            config = TuningConfig(
                variant = ModelVariant.TEXT_PRUNED,
                quantType = GemmaQuantType.Q4_K_M,
                useImatrix = true,
                targetRamTier = TargetRamTier.RAM_8GB,
                backend = HardwareBackend.ARM64_CPU,
                contextLength = 4096,
                kvCacheType = KvCacheType.Q8_0,
                threads = 4,
                batchSize = 512,
                gpuLayers = 0,
                flashAttention = true,
                useMmap = true,
                useMlock = false
            )
        ),
        TuningPreset(
            id = "12gb_omni",
            name = "12GB Omni + Long",
            tag = "Q5_K_M · 16K ctx",
            config = TuningConfig(
                variant = ModelVariant.MULTIMODAL_FULL,
                quantType = GemmaQuantType.Q5_K_M,
                useImatrix = true,
                targetRamTier = TargetRamTier.RAM_12GB,
                backend = HardwareBackend.KLEIDIAI,
                contextLength = 16384,
                kvCacheType = KvCacheType.Q8_0,
                threads = 6,
                batchSize = 512,
                gpuLayers = 0,
                flashAttention = true,
                useMmap = true,
                useMlock = false
            )
        ),
        TuningPreset(
            id = "vulkan_adreno",
            name = "Snapdragon Vulkan",
            tag = "Q4_K_M · 28 NGL",
            config = TuningConfig(
                variant = ModelVariant.TEXT_PRUNED,
                quantType = GemmaQuantType.Q4_K_M,
                useImatrix = true,
                targetRamTier = TargetRamTier.RAM_8GB,
                backend = HardwareBackend.VULKAN_GPU,
                contextLength = 8192,
                kvCacheType = KvCacheType.Q8_0,
                threads = 4,
                batchSize = 512,
                gpuLayers = 28,
                flashAttention = true,
                useMmap = true,
                useMlock = false
            )
        ),
        TuningPreset(
            id = "qlora_coder",
            name = "QLoRA Code Tune",
            tag = "r=32 · Q4_K_M",
            config = TuningConfig(
                variant = ModelVariant.TEXT_PRUNED,
                quantType = GemmaQuantType.Q4_K_M,
                useImatrix = true,
                targetRamTier = TargetRamTier.RAM_8GB,
                backend = HardwareBackend.ARM64_CPU,
                contextLength = 4096,
                kvCacheType = KvCacheType.Q8_0,
                threads = 4,
                batchSize = 256,
                temperature = 0.25f,
                minP = 0.05f,
                topK = 32,
                topP = 0.90f,
                repeatPenalty = 1.05f,
                loraRank = 32,
                loraAlpha = 64,
                loraLearningRate = "1e-4",
                loraEpochs = 3,
                loraSeqLen = 4096
            )
        )
    )
}
