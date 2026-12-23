package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.SettingsInputComponent
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GemmaQuantType
import com.example.data.HardwareBackend
import com.example.data.KvCacheType
import com.example.data.ModelVariant
import com.example.data.PresetCatalog
import com.example.data.TargetRamTier
import com.example.ui.StudioUiState
import com.example.ui.TunerSection
import com.example.ui.TunerViewModel
import com.example.ui.components.SectionCard
import com.example.ui.components.SliderParameterRow
import com.example.ui.components.SwitchParameterRow
import com.example.ui.components.TelemetryHeroCard
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TuneScreen(
    uiState: StudioUiState,
    viewModel: TunerViewModel,
    onOpenCodeScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = uiState.config

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            TelemetryHeroCard(
                specs = uiState.deviceSpecs,
                config = config,
                estimate = uiState.memoryEstimate
            )
        }

        // Quick hardware presets
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Phone & Tuning Presets",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PresetCatalog.presets.forEach { preset ->
                        val selected = uiState.activePresetId == preset.id
                        Surface(
                            onClick = { viewModel.applyPreset(preset) },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) CyanContainer else SlateSurface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) ElectricCyan else SlateOutline.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("preset_${preset.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) ElectricCyan else TextPrimary
                                )
                                Text(
                                    text = preset.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section switcher
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TunerSection.entries.forEachIndexed { index, section ->
                    SegmentedButton(
                        selected = uiState.activeTunerSection == section,
                        onClick = { viewModel.selectTunerSection(section) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = TunerSection.entries.size
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = CyanContainer,
                            activeContentColor = ElectricCyan,
                            inactiveContainerColor = SlateSurface,
                            inactiveContentColor = TextSecondary,
                            activeBorderColor = ElectricCyan,
                            inactiveBorderColor = SlateOutline
                        ),
                        modifier = Modifier.testTag("tuner_section_${section.name}")
                    ) {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        when (uiState.activeTunerSection) {
            TunerSection.QUANT_MEMORY -> {
                item {
                    SectionCard(
                        title = "Gemma 4 E2B Variant & Quant",
                        subtitle = "Effective 2B architecture with mobile quantization",
                        icon = Icons.Filled.Memory
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModelVariant.entries.forEach { variant ->
                                val selected = config.variant == variant
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.updateVariant(variant) },
                                    label = {
                                        Text(
                                            text = variant.shortName,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanContainer,
                                        selectedLabelColor = ElectricCyan
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("variant_${variant.name}")
                                )
                            }
                        }

                        Text(
                            text = "GGUF Quantization Format",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GemmaQuantType.entries.forEach { quant ->
                                val selected = config.quantType == quant
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.updateQuant(quant) },
                                    label = {
                                        Text(
                                            text = quant.cliName,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanContainer,
                                        selectedLabelColor = ElectricCyan
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("quant_${quant.cliName}")
                                )
                            }
                        }
                        Text(
                            text = "${config.quantType.cliName}: ${config.quantType.qualityLabel} (${config.quantType.bitsPerWeight} bpw)",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldAccent
                        )

                        SwitchParameterRow(
                            title = "Use Importance Matrix (imatrix)",
                            subtitle = "Preserves coding & reasoning accuracy in 4-bit/3-bit GGUFs",
                            checked = config.useImatrix,
                            onCheckedChange = viewModel::toggleImatrix,
                            testTag = "switch_imatrix"
                        )
                    }
                }

                item {
                    SectionCard(
                        title = "Phone RAM & KV Cache Budget",
                        subtitle = "Tune context window to avoid Android LMKD kills",
                        icon = Icons.Filled.Tune
                    ) {
                        Text(
                            text = "Target Phone RAM",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TargetRamTier.entries.forEach { tier ->
                                FilterChip(
                                    selected = config.targetRamTier == tier,
                                    onClick = { viewModel.updateTargetRam(tier) },
                                    label = { Text(tier.label, style = MaterialTheme.typography.labelLarge) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanContainer,
                                        selectedLabelColor = ElectricCyan
                                    ),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }

                        Text(
                            text = "Context Length (n_ctx)",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        val ctxOptions = listOf(1024, 2048, 4096, 8192, 16384, 32768)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ctxOptions.forEach { ctx ->
                                FilterChip(
                                    selected = config.contextLength == ctx,
                                    onClick = { viewModel.updateContextLength(ctx) },
                                    label = {
                                        Text(
                                            text = if (ctx >= 1024) "${ctx / 1024}K" else ctx.toString(),
                                            style = MaterialTheme.typography.labelMedium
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

                        Text(
                            text = "KV Cache Precision",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            KvCacheType.entries.forEach { kv ->
                                FilterChip(
                                    selected = config.kvCacheType == kv,
                                    onClick = { viewModel.updateKvCache(kv) },
                                    label = { Text(kv.label, style = MaterialTheme.typography.labelLarge) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanContainer,
                                        selectedLabelColor = ElectricCyan
                                    ),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }
                }
            }

            TunerSection.ANDROID_RUNTIME -> {
                item {
                    SectionCard(
                        title = "Android Execution Backend",
                        subtitle = "Choose CPU ARMv9, Vulkan Adreno/Mali, or Arm KleidiAI",
                        icon = Icons.Filled.SettingsInputComponent
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HardwareBackend.entries.forEach { backend ->
                                val selected = config.backend == backend
                                Surface(
                                    onClick = { viewModel.updateBackend(backend) },
                                    shape = MaterialTheme.shapes.small,
                                    color = if (selected) CyanContainer else SlateSurfaceHigh,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) ElectricCyan else SlateOutline.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = backend.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (selected) ElectricCyan else TextPrimary
                                            )
                                            Text(
                                                text = backend.cmakeFlag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        if (selected) {
                                            Text(
                                                text = "ACTIVE",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ElectricCyan,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        SliderParameterRow(
                            label = "CPU Threads (-t)",
                            valueText = "${config.threads} threads",
                            value = config.threads.toFloat(),
                            valueRange = 1f..12f,
                            steps = 10,
                            onValueChange = { viewModel.updateThreads(it.roundToInt()) },
                            hint = "Recommended for this phone: ${uiState.deviceSpecs.recommendedThreads} P-cores (avoids E-core throttling).",
                            testTag = "slider_threads"
                        )

                        SliderParameterRow(
                            label = "Prompt Batch Size (-b)",
                            valueText = "${config.batchSize}",
                            value = config.batchSize.toFloat(),
                            valueRange = 128f..1024f,
                            steps = 6,
                            onValueChange = {
                                val snapped = ((it / 128f).roundToInt() * 128).coerceIn(128, 1024)
                                viewModel.updateBatchSize(snapped)
                            },
                            hint = "256–512 balances prompt ingestion speed and mobile memory spikes."
                        )

                        if (config.backend == HardwareBackend.VULKAN_GPU) {
                            SliderParameterRow(
                                label = "Vulkan GPU Layers (-ngl)",
                                valueText = "${config.gpuLayers} layers",
                                value = config.gpuLayers.toFloat(),
                                valueRange = 0f..40f,
                                steps = 39,
                                onValueChange = { viewModel.updateGpuLayers(it.roundToInt()) },
                                hint = "Offload layers to Adreno/Mali GPU via Vulkan."
                            )
                        }

                        SwitchParameterRow(
                            title = "Flash Attention (-fa on)",
                            subtitle = "Speeds up long prompts and reduces KV cache footprint",
                            checked = config.flashAttention,
                            onCheckedChange = viewModel::toggleFlashAttention
                        )
                        SwitchParameterRow(
                            title = "Memory Map (--mmap)",
                            subtitle = "Zero-copy weight paging; fastest cold start on Android UFS",
                            checked = config.useMmap,
                            onCheckedChange = viewModel::toggleMmap
                        )
                        SwitchParameterRow(
                            title = "Memory Lock (--mlock)",
                            subtitle = "Locks weights in RAM (avoid on <=8 GB phones)",
                            checked = config.useMlock,
                            onCheckedChange = viewModel::toggleMlock
                        )
                    }
                }
            }

            TunerSection.SAMPLING_QLORA -> {
                item {
                    SectionCard(
                        title = "Sampling Parameters",
                        subtitle = "Control Gemma 4 E2B determinism and coding precision",
                        icon = Icons.Filled.Tune
                    ) {
                        SliderParameterRow(
                            label = "Temperature (--temp)",
                            valueText = String.format(Locale.US, "%.2f", config.temperature),
                            value = config.temperature,
                            valueRange = 0.0f..1.4f,
                            onValueChange = { viewModel.updateTemperature((it * 20f).roundToInt() / 20f) },
                            hint = "0.15–0.35 for strict coding, 0.70 for creative chat."
                        )
                        SliderParameterRow(
                            label = "Min-P (--min-p)",
                            valueText = String.format(Locale.US, "%.2f", config.minP),
                            value = config.minP,
                            valueRange = 0.0f..0.25f,
                            onValueChange = { viewModel.updateMinP((it * 100f).roundToInt() / 100f) }
                        )
                        SliderParameterRow(
                            label = "Top-K (--top-k)",
                            valueText = "${config.topK}",
                            value = config.topK.toFloat(),
                            valueRange = 1f..100f,
                            onValueChange = { viewModel.updateTopK(it.roundToInt()) }
                        )
                        SliderParameterRow(
                            label = "Repeat Penalty",
                            valueText = String.format(Locale.US, "%.2f", config.repeatPenalty),
                            value = config.repeatPenalty,
                            valueRange = 1.0f..1.35f,
                            onValueChange = { viewModel.updateRepeatPenalty((it * 20f).roundToInt() / 20f) }
                        )
                    }
                }

                item {
                    SectionCard(
                        title = "QLoRA Fine-Tuning -> GGUF",
                        subtitle = "Tune adapter hyperparameters for the QLoRA Python script",
                        icon = Icons.Filled.AutoAwesome
                    ) {
                        Text(
                            text = "LoRA Rank (r) & Alpha (2×r = ${config.loraAlpha})",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(8, 16, 32, 64).forEach { r ->
                                FilterChip(
                                    selected = config.loraRank == r,
                                    onClick = { viewModel.updateLoraRank(r) },
                                    label = { Text("r=$r", style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanContainer,
                                        selectedLabelColor = ElectricCyan
                                    ),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }

                        Text(
                            text = "Learning Rate",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("5e-5", "1e-4", "2e-4", "5e-4").forEach { lr ->
                                FilterChip(
                                    selected = config.loraLearningRate == lr,
                                    onClick = { viewModel.updateLoraLearningRate(lr) },
                                    label = { Text(lr, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanContainer,
                                        selectedLabelColor = ElectricCyan
                                    ),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }

                        SliderParameterRow(
                            label = "Training Epochs",
                            valueText = "${config.loraEpochs} epochs",
                            value = config.loraEpochs.toFloat(),
                            valueRange = 1f..5f,
                            steps = 3,
                            onValueChange = { viewModel.updateLoraEpochs(it.roundToInt()) }
                        )
                    }
                }
            }
        }

        // Bottom CTA to jump to live generated code
        item {
            Button(
                onClick = onOpenCodeScreen,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = ObsidianBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("open_code_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Code,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Generate Tuned Code & Commands",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
