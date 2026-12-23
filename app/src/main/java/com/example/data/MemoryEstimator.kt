package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import kotlin.math.max

object MemoryEstimator {

    fun readDeviceSpecs(context: Context): DeviceSpecs {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val totalBytes = memInfo.totalMem.takeIf { it > 0L } ?: (8L * 1024L * 1024L * 1024L)
        val availBytes = memInfo.availMem.takeIf { it > 0L } ?: (4L * 1024L * 1024L * 1024L)

        val totalGb = totalBytes / (1024f * 1024f * 1024f)
        val availGb = availBytes / (1024f * 1024f * 1024f)
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(4)
        // Mobile big.LITTLE CPUs perform best on P-cores (roughly half to 6 cores)
        val recThreads = when {
            cores >= 8 -> 4
            cores >= 6 -> 4
            else -> 2
        }
        val modelName = listOfNotNull(
            Build.MANUFACTURER?.replaceFirstChar { it.uppercase() },
            Build.MODEL
        ).joinToString(" ").ifBlank { "Android Device" }
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"

        return DeviceSpecs(
            deviceModel = modelName,
            primaryAbi = abi,
            totalRamGb = totalGb,
            availableRamGb = availGb,
            cpuCores = cores,
            recommendedThreads = recThreads
        )
    }

    fun estimate(config: TuningConfig, deviceSpecs: DeviceSpecs): MemoryEstimate {
        val targetTotalRamGb = config.targetRamTier.totalRamGb ?: deviceSpecs.totalRamGb
        // Android OS + launcher + background services reserve ~2.1–2.9 GB depending on RAM tier
        val osReserveGb = when {
            targetTotalRamGb <= 4.5f -> 1.85f
            targetTotalRamGb <= 6.5f -> 2.25f
            targetTotalRamGb <= 8.5f -> 2.55f
            else -> 2.95f
        }
        val usableBudgetGb = max(1.2f, targetTotalRamGb - osReserveGb)

        val weightsGb = when (config.variant) {
            ModelVariant.TEXT_PRUNED -> config.quantType.textModelGb
            ModelVariant.MULTIMODAL_FULL -> config.quantType.fullModelGb
        }
        val mmprojGb = config.variant.mmprojGb

        val kvCacheMb = config.contextLength * config.kvCacheType.mbPerToken
        val faSavings = if (config.flashAttention) 0.88f else 1.0f
        val kvCacheGb = (kvCacheMb / 1024f) * faSavings

        val batchOverheadGb = 0.16f + (config.batchSize / 1024f) * 0.18f
        val gpuScratchGb = if (config.backend == HardwareBackend.VULKAN_GPU && config.gpuLayers > 0) 0.22f else 0f
        val computeBufferGb = batchOverheadGb + gpuScratchGb

        val totalNeededGb = weightsGb + mmprojGb + kvCacheGb + computeBufferGb
        val headroomGb = usableBudgetGb - totalNeededGb

        // Throughput estimation for Gemma 4 E2B on mobile SoCs
        val threadFactor = when {
            config.threads <= 2 -> 0.65f
            config.threads in 3..5 -> 1.0f
            config.threads == 6 -> 1.06f
            else -> 0.92f // Too many threads can hit E-core contention & thermal throttling
        }
        val baseTokPerSec = 14.5f * config.quantType.speedMultiplier * config.backend.speedFactor * threadFactor
        val ctxPenalty = if (config.contextLength > 8192) 0.88f else 1.0f
        val memPenalty = if (headroomGb < 0.35f) 0.55f else 1.0f
        val estimatedTokPerSec = (baseTokPerSec * ctxPenalty * memPenalty).coerceAtLeast(1.8f)

        val status = when {
            headroomGb < 0.15f -> MemoryFitStatus.OOM_RISK
            headroomGb < 0.75f -> MemoryFitStatus.TIGHT
            else -> MemoryFitStatus.OPTIMAL
        }

        val warningTip = when {
            config.useMlock && targetTotalRamGb <= 8.5f ->
                "Disable --mlock on phones <=8 GB; Android LMKD will kill pinned pages."
            status == MemoryFitStatus.OOM_RISK ->
                "Exceeds safe mobile RAM! Switch to IQ4_XS, Q4_0 KV cache, or lower n_ctx."
            config.threads > 6 ->
                "Using >6 threads hits slow E-cores on big.LITTLE SoCs and increases heat."
            config.kvCacheType == KvCacheType.F16 && config.contextLength >= 8192 ->
                "Enable Q8_0 KV cache to save ~50% memory with minimal quality loss."
            status == MemoryFitStatus.TIGHT ->
                "Close heavy background apps in Android before starting llama-cli/server."
            else -> null
        }

        return MemoryEstimate(
            targetTotalRamGb = targetTotalRamGb,
            usableBudgetGb = usableBudgetGb,
            weightsGb = weightsGb,
            mmprojGb = mmprojGb,
            kvCacheGb = kvCacheGb,
            computeBufferGb = computeBufferGb,
            totalNeededGb = totalNeededGb,
            headroomGb = headroomGb,
            estimatedTokensPerSec = estimatedTokPerSec,
            status = status,
            warningTip = warningTip
        )
    }
}
