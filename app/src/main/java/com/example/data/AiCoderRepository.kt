package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull
import java.util.Locale

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

class AiCoderRepository {

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.35f
                maxOutputTokens = 2048
            },
            systemInstruction = content {
                text(
                    """
                    You are an expert Mobile AI Systems Engineer & GGUF/Gemma 4 E2B Tuning Coder.
                    Your specialty is helping developers tune, quantize, fine-tune (QLoRA/LoRA), and run GGUF models—especially Gemma 4 E2B—directly on Android phones (via Termux + llama.cpp, Vulkan/Adreno, Arm KleidiAI, or Android JNI/NDK).
                    Rules:
                    - Respond clearly and concisely with production-ready code blocks (```bash, ```python, ```kotlin, ```cmake).
                    - Understand both English and Tagalog/Taglish naturally; match the user's language if they write in Tagalog/Taglish.
                    - Be accurate about Android phone constraints: big.LITTLE CPU threads (prefer 4 P-cores over 8 cores), LMKD OOM risk if --mlock is enabled on <=8GB phones, KV cache quantization (--cache-type-k q8_0 / q4_0), flash attention (-fa on), Gemma 4 <|turn>user / <turn|> formatting, and imatrix calibration for 4-bit/3-bit GGUF.
                    - Never invent fake flags. Give exact commands and explain trade-offs briefly.
                    """.trimIndent()
                )
            }
        )
    }

    fun streamReply(
        history: List<AiChatMessage>,
        userPrompt: String,
        attachedConfig: TuningConfig?,
        deviceSpecs: DeviceSpecs,
        memoryEstimate: MemoryEstimate
    ): Flow<String> {
        val chatHistory: List<Content> = history
            .filter { it.text.isNotBlank() }
            .takeLast(8)
            .map { msg ->
                content(role = if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }

        val fullPrompt = buildString {
            if (attachedConfig != null) {
                appendLine("[Active Phone & Gemma 4 E2B Tuner Config]")
                appendLine("- Phone: ${deviceSpecs.deviceModel} (${deviceSpecs.primaryAbi}, ${String.format(Locale.US, "%.1f", deviceSpecs.totalRamGb)} GB total RAM, ${deviceSpecs.cpuCores} cores)")
                appendLine("- Variant: ${attachedConfig.variant.label}, Quant: ${attachedConfig.quantType.cliName}, imatrix: ${attachedConfig.useImatrix}")
                appendLine("- Target RAM Tier: ${attachedConfig.targetRamTier.label} | Est. Footprint: ${String.format(Locale.US, "%.2f", memoryEstimate.totalNeededGb)} GB / ${String.format(Locale.US, "%.2f", memoryEstimate.usableBudgetGb)} GB (${memoryEstimate.status.label})")
                appendLine("- Runtime: ${attachedConfig.backend.label}, n_ctx=${attachedConfig.contextLength}, kv=${attachedConfig.kvCacheType.cliValue}, threads=${attachedConfig.threads}, batch=${attachedConfig.batchSize}, ngl=${attachedConfig.gpuLayers}, flashAttn=${attachedConfig.flashAttention}, mmap=${attachedConfig.useMmap}, mlock=${attachedConfig.useMlock}")
                appendLine("- Sampling: temp=${attachedConfig.temperature}, min_p=${attachedConfig.minP}, top_k=${attachedConfig.topK}, top_p=${attachedConfig.topP}, repeat_penalty=${attachedConfig.repeatPenalty}")
                appendLine("- QLoRA: r=${attachedConfig.loraRank}, alpha=${attachedConfig.loraAlpha}, lr=${attachedConfig.loraLearningRate}, epochs=${attachedConfig.loraEpochs}, seq_len=${attachedConfig.loraSeqLen}")
                appendLine()
            }
            append(userPrompt)
        }

        val chat = model.startChat(history = chatHistory)
        return chat.sendMessageStream(fullPrompt).mapNotNull { chunk -> chunk.text }
    }
}
