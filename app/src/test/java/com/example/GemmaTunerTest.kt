package com.example

import com.example.data.CodeGenerator
import com.example.data.CodeTarget
import com.example.data.DeviceSpecs
import com.example.data.GemmaQuantType
import com.example.data.HardwareBackend
import com.example.data.HuggingFaceUrlParser
import com.example.data.KvCacheType
import com.example.data.MemoryEstimator
import com.example.data.MemoryFitStatus
import com.example.data.ModelVariant
import com.example.data.TargetRamTier
import com.example.data.TuningConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GemmaTunerTest {

    private val sampleSpecs = DeviceSpecs(
        deviceModel = "Test Phone",
        primaryAbi = "arm64-v8a",
        totalRamGb = 8.0f,
        availableRamGb = 4.5f,
        cpuCores = 8,
        recommendedThreads = 4
    )

    @Test
    fun `q4_k_m text model fits comfortably on 8gb phone`() {
        val cfg = TuningConfig(
            variant = ModelVariant.TEXT_PRUNED,
            quantType = GemmaQuantType.Q4_K_M,
            targetRamTier = TargetRamTier.RAM_8GB,
            contextLength = 4096,
            kvCacheType = KvCacheType.Q8_0,
            threads = 4
        )
        val est = MemoryEstimator.estimate(cfg, sampleSpecs)
        assertEquals(MemoryFitStatus.OPTIMAL, est.status)
        assertTrue(est.headroomGb > 1.0f)
    }

    @Test
    fun `q8_0 multimodal with 32k fp16 kv triggers oom risk on 6gb phone`() {
        val cfg = TuningConfig(
            variant = ModelVariant.MULTIMODAL_FULL,
            quantType = GemmaQuantType.Q8_0,
            targetRamTier = TargetRamTier.RAM_6GB,
            contextLength = 32768,
            kvCacheType = KvCacheType.F16,
            threads = 4
        )
        val est = MemoryEstimator.estimate(cfg, sampleSpecs)
        assertEquals(MemoryFitStatus.OOM_RISK, est.status)
        assertTrue(est.warningTip != null)
    }

    @Test
    fun `code generator outputs vulkan and gemma 4 e2b flags`() {
        val cfg = TuningConfig(
            variant = ModelVariant.MULTIMODAL_FULL,
            quantType = GemmaQuantType.Q4_K_M,
            backend = HardwareBackend.VULKAN_GPU,
            gpuLayers = 28,
            contextLength = 8192,
            kvCacheType = KvCacheType.Q8_0,
            threads = 4,
            loraRank = 32,
            loraAlpha = 64
        )
        val termux = CodeGenerator.generate(CodeTarget.TERMUX_CLI, cfg, sampleSpecs)
        assertTrue(termux.contains("-DGGML_VULKAN=ON"))
        assertTrue(termux.contains("-ngl 28"))
        assertTrue(termux.contains("--mmproj"))
        assertTrue(termux.contains("-c 8192"))

        val quant = CodeGenerator.generate(CodeTarget.GGUF_QUANT, cfg, sampleSpecs)
        assertTrue(quant.contains("llama-imatrix"))
        assertTrue(quant.contains("Q4_K_M"))

        val qlora = CodeGenerator.generate(CodeTarget.QLORA_PY, cfg, sampleSpecs)
        assertTrue(qlora.contains("r=32"))
        assertTrue(qlora.contains("lora_alpha=64"))
        assertTrue(qlora.contains("quantization_method=\"q4_k_m\""))

        val jni = CodeGenerator.generate(CodeTarget.ANDROID_JNI, cfg, sampleSpecs)
        assertTrue(jni.contains("nGpuLayers: Int = 28"))
        assertTrue(jni.contains("nCtx: Int = 8192"))
    }

    @Test
    fun `huggingface blob url normalizes to resolve url and extracts gguf filename`() {
        val parsed = HuggingFaceUrlParser.parseAndNormalize(
            "https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF/blob/main/gemma-4-E2B-it-Q4_K_M.gguf?download=true"
        ).getOrThrow()

        assertEquals(
            "https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF/resolve/main/gemma-4-E2B-it-Q4_K_M.gguf?download=true",
            parsed.downloadUrl
        )
        assertEquals("gemma-4-E2B-it-Q4_K_M.gguf", parsed.fileName)
    }

    @Test
    fun `url parser rejects non-gguf urls and traversal filenames`() {
        val nonGguf = HuggingFaceUrlParser.parseAndNormalize("https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF")
        assertTrue(nonGguf.isFailure)

        val nonHf = HuggingFaceUrlParser.parseAndNormalize("https://example.com/model.gguf")
        assertTrue(nonHf.isFailure)

        assertNull(HuggingFaceUrlParser.sanitizeFileName("../evil.gguf"))
        assertNull(HuggingFaceUrlParser.sanitizeFileName("readme.txt"))
    }
}
