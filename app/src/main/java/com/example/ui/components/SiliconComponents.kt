package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.WrapText
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DeviceSpecs
import com.example.data.MemoryEstimate
import com.example.data.MemoryFitStatus
import com.example.data.TuningConfig
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CodeSurface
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
import com.example.ui.theme.VioletAccent
import java.util.Locale

@Composable
fun StatusPill(
    status: MemoryFitStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        MemoryFitStatus.OPTIMAL -> EmeraldContainer to EmeraldAccent
        MemoryFitStatus.TIGHT -> AmberContainer to AmberWarning
        MemoryFitStatus.OOM_RISK -> CoralContainer to CoralError
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelemetryHeroCard(
    specs: DeviceSpecs,
    config: TuningConfig,
    estimate: MemoryEstimate,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.6f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_gemma_studio),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.32f)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.94f),
                                ObsidianBg.copy(alpha = 0.78f),
                                SlateSurface.copy(alpha = 0.68f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${config.variant.shortName} · ${config.quantType.cliName}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${specs.deviceModel} · ${specs.primaryAbi} · ${specs.cpuCores} cores",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(status = estimate.status)
                }

                // Key metrics row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricChip(
                        icon = Icons.Filled.Memory,
                        label = "RAM Footprint",
                        value = "${formatGb(estimate.totalNeededGb)} / ${formatGb(estimate.usableBudgetGb)} GB",
                        accentColor = when (estimate.status) {
                            MemoryFitStatus.OPTIMAL -> EmeraldAccent
                            MemoryFitStatus.TIGHT -> AmberWarning
                            MemoryFitStatus.OOM_RISK -> CoralError
                        },
                        modifier = Modifier.weight(1f)
                    )
                    MetricChip(
                        icon = Icons.Filled.Speed,
                        label = "Est. Speed",
                        value = "~${String.format(Locale.US, "%.1f", estimate.estimatedTokensPerSec)} tok/s",
                        accentColor = ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Segmented Memory Budget Bar
                MemoryBudgetBar(estimate = estimate)

                // Legend breakdown
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LegendItem(color = ElectricCyan, label = "Weights ${formatGb(estimate.weightsGb)}G")
                    if (estimate.mmprojGb > 0f) {
                        LegendItem(color = VioletAccent, label = "mmproj ${formatGb(estimate.mmprojGb)}G")
                    }
                    LegendItem(color = EmeraldAccent, label = "KV ${formatGb(estimate.kvCacheGb)}G")
                    LegendItem(color = AmberWarning, label = "Buffer ${formatGb(estimate.computeBufferGb)}G")
                }

                AnimatedVisibility(visible = estimate.warningTip != null) {
                    estimate.warningTip?.let { tip ->
                        Surface(
                            color = if (estimate.status == MemoryFitStatus.OOM_RISK) CoralContainer else AmberContainer,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(
                                1.dp,
                                (if (estimate.status == MemoryFitStatus.OOM_RISK) CoralError else AmberWarning).copy(alpha = 0.45f)
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = "Memory tuning warning",
                                    tint = if (estimate.status == MemoryFitStatus.OOM_RISK) CoralError else AmberWarning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = tip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricChip(
    icon: ImageVector,
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SlateSurfaceHigh.copy(alpha = 0.8f),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun MemoryBudgetBar(
    estimate: MemoryEstimate,
    modifier: Modifier = Modifier
) {
    val budget = estimate.usableBudgetGb.coerceAtLeast(1f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(SlateSurfaceHigh)
    ) {
        val totalW = size.width
        val h = size.height
        val denom = maxOf(budget, estimate.totalNeededGb)

        val wWeights = (estimate.weightsGb / denom) * totalW
        val wMmproj = (estimate.mmprojGb / denom) * totalW
        val wKv = (estimate.kvCacheGb / denom) * totalW
        val wBuf = (estimate.computeBufferGb / denom) * totalW

        var cursor = 0f
        if (wWeights > 0f) {
            drawRoundRect(
                color = ElectricCyan,
                topLeft = Offset(cursor, 0f),
                size = Size(wWeights, h),
                cornerRadius = CornerRadius(4f, 4f)
            )
            cursor += wWeights
        }
        if (wMmproj > 0f) {
            drawRect(
                color = VioletAccent,
                topLeft = Offset(cursor, 0f),
                size = Size(wMmproj, h)
            )
            cursor += wMmproj
        }
        if (wKv > 0f) {
            drawRect(
                color = EmeraldAccent,
                topLeft = Offset(cursor, 0f),
                size = Size(wKv, h)
            )
            cursor += wKv
        }
        if (wBuf > 0f) {
            drawRoundRect(
                color = if (estimate.status == MemoryFitStatus.OOM_RISK) CoralError else AmberWarning,
                topLeft = Offset(cursor, 0f),
                size = Size(wBuf, h),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
        // Budget threshold tick
        val thresholdX = (budget / denom) * totalW
        if (thresholdX < totalW - 2f) {
            drawLine(
                color = Color.White.copy(alpha = 0.85f),
                start = Offset(thresholdX, 0f),
                end = Offset(thresholdX, h),
                strokeWidth = 3f
            )
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}

@Composable
fun SectionCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = SlateSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = CyanContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
fun SliderParameterRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    hint: String? = null,
    testTag: String? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Surface(
                color = SlateSurfaceHigh,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.5f))
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = ElectricCyan,
                activeTrackColor = ElectricCyan,
                inactiveTrackColor = SlateSurfaceHigh
            ),
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
        if (hint != null) {
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun SwitchParameterRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = ElectricCyan,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SlateSurfaceHigh
            ),
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
fun CodeBlockCard(
    code: String,
    languageLabel: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    showLineNumbers: Boolean = true
) {
    var wrapLines by remember { mutableStateOf(false) }
    val lines = remember(code) { code.lines() }

    Surface(
        color = CodeSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateSurfaceHigh.copy(alpha = 0.7f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = languageLabel.uppercase(Locale.US),
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { wrapLines = !wrapLines },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WrapText,
                            contentDescription = "Toggle line wrap",
                            tint = if (wrapLines) ElectricCyan else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("copy_code_icon_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy code",
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Code body
            val scrollMod = if (wrapLines) {
                Modifier.fillMaxWidth()
            } else {
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            }

            SelectionContainer {
                Column(
                    modifier = scrollMod.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    lines.forEachIndexed { index, line ->
                        Row(verticalAlignment = Alignment.Top) {
                            if (showLineNumbers) {
                                Text(
                                    text = String.format(Locale.US, "%2d ", index + 1),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    color = TextSecondary.copy(alpha = 0.45f)
                                )
                            }
                            Text(
                                text = line.ifEmpty { " " },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = highlightLineColor(line)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun highlightLineColor(line: String): Color {
    val trimmed = line.trimStart()
    return when {
        trimmed.startsWith("#") || trimmed.startsWith("//") -> Color(0xFF64748B)
        trimmed.startsWith("pkg ") || trimmed.startsWith("cmake") ||
            trimmed.startsWith("git ") || trimmed.startsWith("python ") ||
            trimmed.startsWith("hf ") || trimmed.startsWith("./") ||
            trimmed.startsWith("from ") || trimmed.startsWith("import ") ||
            trimmed.startsWith("class ") || trimmed.startsWith("fun ") ||
            trimmed.startsWith("data class ") -> ElectricCyan
        trimmed.startsWith("--") || trimmed.startsWith("-") -> EmeraldAccent
        else -> TextPrimary
    }
}

private fun formatGb(value: Float): String = String.format(Locale.US, "%.2f", value)
