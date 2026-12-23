package com.example.data

import java.util.Locale

object CodeGenerator {

    fun generate(target: CodeTarget, config: TuningConfig, specs: DeviceSpecs): String {
        return when (target) {
            CodeTarget.TERMUX_CLI -> buildTermuxScript(config, specs)
            CodeTarget.GGUF_QUANT -> buildQuantScript(config)
            CodeTarget.QLORA_PY -> buildQloraScript(config)
            CodeTarget.ANDROID_JNI -> buildAndroidJniKotlin(config)
        }
    }

    private fun modelFileName(config: TuningConfig): String {
        val tag = if (config.variant == ModelVariant.TEXT_PRUNED) "gemma-4-E2B-it-text" else "gemma-4-E2B-it"
        return "$tag-${config.quantType.cliName}.gguf"
    }

    private fun buildTermuxScript(config: TuningConfig, specs: DeviceSpecs): String {
        val modelFile = modelFileName(config)
        val faFlag = if (config.flashAttention) " -fa on" else ""
        val mmapFlag = if (!config.useMmap) " --no-mmap" else ""
        val mlockFlag = if (config.useMlock) " --mlock" else ""
        val nglFlag = if (config.backend == HardwareBackend.VULKAN_GPU && config.gpuLayers > 0) {
            " -ngl ${config.gpuLayers}"
        } else {
            " -ngl 0"
        }
        val mmprojLine = if (config.variant == ModelVariant.MULTIMODAL_FULL) {
            "  --mmproj ./models/mmproj-gemma-4-E2B-q8_0.gguf \\\n"
        } else {
            ""
        }
        val extraBuildPkg = if (config.backend == HardwareBackend.VULKAN_GPU) {
            " vulkan-headers vulkan-loader-android shaderc"
        } else {
            ""
        }
        val cmakeOpts = buildString {
            append("cmake -B build \\\n")
            append("  ${config.backend.cmakeFlag} \\\n")
            append("  -DCMAKE_BUILD_TYPE=Release")
            if (config.backend == HardwareBackend.ARM64_CPU) {
                append(" \\\n  -DGGML_NATIVE=ON")
            }
        }
        val tempStr = String.format(Locale.US, "%.2f", config.temperature)
        val minPStr = String.format(Locale.US, "%.2f", config.minP)
        val topPStr = String.format(Locale.US, "%.2f", config.topP)
        val repStr = String.format(Locale.US, "%.2f", config.repeatPenalty)

        return """
#!/data/data/com.termux/files/usr/bin/bash
# Tuned for ${specs.deviceModel} (${specs.primaryAbi}, ${String.format(Locale.US, "%.1f", specs.totalRamGb)} GB RAM)
set -euo pipefail

# 1. Install Termux toolchain
pkg update -y && pkg install -y git cmake clang ninja ccache$extraBuildPkg

# 2. Clone & compile llama.cpp for Android ARM64
git clone --depth 1 https://github.com/ggml-org/llama.cpp.git
cd llama.cpp
$cmakeOpts
cmake --build build --config Release -j${config.threads} --target llama-cli llama-server

# 3. Run Gemma 4 E2B (${config.quantType.cliName}) on Phone
./build/bin/llama-cli \
  -m ./models/$modelFile \
$mmprojLine  -c ${config.contextLength} \
  -t ${config.threads} \
  -b ${config.batchSize} \
  -ub ${(config.batchSize / 2).coerceAtLeast(64)}$nglFlag$faFlag$mmapFlag$mlockFlag \
  --cache-type-k ${config.kvCacheType.cliValue} \
  --cache-type-v ${config.kvCacheType.cliValue} \
  --temp $tempStr --min-p $minPStr --top-k ${config.topK} --top-p $topPStr \
  --repeat-penalty $repStr \
  --jinja -cnv
        """.trimIndent()
    }

    private fun buildQuantScript(config: TuningConfig): String {
        val baseSlug = "gemma-4-E2B-it"
        val outGguf = modelFileName(config)
        val imatrixGen = if (config.useImatrix) {
            """
# 3. Generate Importance Matrix (crucial for ${config.quantType.cliName} quality)
./build/bin/llama-imatrix \
  -m ./work/$baseSlug-f16.gguf \
  -f ./calib_data.txt \
  -c ${config.contextLength.coerceAtMost(4096)} \
  -t ${config.threads} \
  -o ./work/imatrix.dat
            """.trimIndent()
        } else {
            "# (imatrix skipped - enable in Tuner for higher accuracy at 4-bit/3-bit)"
        }
        val imatrixFlag = if (config.useImatrix) "--imatrix ./work/imatrix.dat " else ""
        val mmprojStep = if (config.variant == ModelVariant.MULTIMODAL_FULL) {
            """

# 5. Export Multimodal Vision/Audio Projector (mmproj)
python convert_hf_to_gguf.py ./$baseSlug \
  --mmproj \
  --outfile ./models/mmproj-gemma-4-E2B-q8_0.gguf \
  --outtype q8_0
            """.trimIndent()
        } else {
            ""
        }

        return """
#!/usr/bin/env bash
# GGUF Conversion & Quantization Pipeline for Gemma 4 E2B
set -euo pipefail

mkdir -p work models

# 1. Download Hugging Face weights
hf download ${config.variant.hfRepoHint} --local-dir ./$baseSlug

# 2. Convert SafeTensors -> FP16 GGUF
python convert_hf_to_gguf.py ./$baseSlug \
  --outfile ./work/$baseSlug-f16.gguf \
  --outtype f16

$imatrixGen

# 4. Quantize to ${config.quantType.cliName} (${config.quantType.qualityLabel})
./build/bin/llama-quantize \
  $imatrixFlag./work/$baseSlug-f16.gguf \
  ./models/$outGguf \
  ${config.quantType.cliName} ${config.threads}$mmprojStep

echo "Ready for Android: ./models/$outGguf"
        """.trimIndent()
    }

    private fun buildQloraScript(config: TuningConfig): String {
        val quantLower = config.quantType.cliName.lowercase(Locale.US)
        return """
# QLoRA Fine-Tuning for Gemma 4 E2B -> Direct GGUF Export
# Run on Colab / Termux proot-distro / Linux GPU host
from datasets import load_dataset
from unsloth import FastLanguageModel
from trl import SFTTrainer, SFTConfig

MODEL_ID = "${config.variant.hfRepoHint}"
MAX_SEQ_LEN = ${config.loraSeqLen}

model, tokenizer = FastLanguageModel.from_pretrained(
    model_name=MODEL_ID,
    max_seq_length=MAX_SEQ_LEN,
    load_in_4bit=True,
)

model = FastLanguageModel.get_peft_model(
    model,
    r=${config.loraRank},
    lora_alpha=${config.loraAlpha},
    lora_dropout=0.0,
    bias="none",
    target_modules=[
        "q_proj", "k_proj", "v_proj", "o_proj",
        "gate_proj", "up_proj", "down_proj",
    ],
    use_gradient_checkpointing="unsloth",
)

def format_gemma4(example):
    text = (
        f"<|turn>user\n{example['instruction']}<turn|>\n"
        f"<|turn>model\n{example['output']}<turn|>"
    )
    return {"text": text}

dataset = load_dataset("json", data_files="train_android_tune.jsonl", split="train")
dataset = dataset.map(format_gemma4)

trainer = SFTTrainer(
    model=model,
    tokenizer=tokenizer,
    train_dataset=dataset,
    args=SFTConfig(
        dataset_text_field="text",
        max_seq_length=MAX_SEQ_LEN,
        per_device_train_batch_size=2,
        gradient_accumulation_steps=4,
        num_train_epochs=${config.loraEpochs},
        learning_rate=${config.loraLearningRate},
        lr_scheduler_type="cosine",
        warmup_ratio=0.05,
        optim="adamw_8bit",
        output_dir="./gemma4_e2b_lora_out",
    ),
)

trainer.train()

# Export directly to ${config.quantType.cliName} GGUF for Android phone!
model.save_pretrained_gguf(
    "gemma4_e2b_android_gguf",
    tokenizer,
    quantization_method="$quantLower",
)
        """.trimIndent()
    }

    private fun buildAndroidJniKotlin(config: TuningConfig): String {
        val modelFile = modelFileName(config)
        val tempStr = String.format(Locale.US, "%.2ff", config.temperature)
        val minPStr = String.format(Locale.US, "%.2ff", config.minP)
        val topPStr = String.format(Locale.US, "%.2ff", config.topP)
        val repStr = String.format(Locale.US, "%.2ff", config.repeatPenalty)

        return """
package com.example.llm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

data class GemmaLlamaConfig(
    val modelPath: String,
    val nCtx: Int = ${config.contextLength},
    val nThreads: Int = ${config.threads},
    val nBatch: Int = ${config.batchSize},
    val nGpuLayers: Int = ${if (config.backend == HardwareBackend.VULKAN_GPU) config.gpuLayers else 0},
    val flashAttn: Boolean = ${config.flashAttention},
    val useMmap: Boolean = ${config.useMmap},
    val kvCacheType: String = "${config.kvCacheType.cliValue}",
    val temp: Float = $tempStr,
    val minP: Float = $minPStr,
    val topK: Int = ${config.topK},
    val topP: Float = $topPStr,
    val repeatPenalty: Float = $repStr
)

class Gemma4GgufEngine {
    init {
        System.loadLibrary("llama_jni")
    }

    private var nativeHandle: Long = 0L

    fun loadModel(
        filesDir: String,
        cfg: GemmaLlamaConfig = GemmaLlamaConfig(modelPath = "${'$'}filesDir/$modelFile")
    ): Boolean {
        nativeHandle = nativeInitContext(
            modelPath = cfg.modelPath,
            nCtx = cfg.nCtx,
            nThreads = cfg.nThreads,
            nBatch = cfg.nBatch,
            nGpuLayers = cfg.nGpuLayers,
            flashAttn = cfg.flashAttn,
            useMmap = cfg.useMmap,
            kvCacheType = cfg.kvCacheType
        )
        return nativeHandle != 0L
    }

    fun streamPrompt(userPrompt: String, cfg: GemmaLlamaConfig): Flow<String> = flow {
        val formatted = "<|turn>user\n${'$'}userPrompt<turn|>\n<|turn>model\n"
        nativeStartCompletion(
            handle = nativeHandle,
            prompt = formatted,
            temp = cfg.temp,
            minP = cfg.minP,
            topK = cfg.topK,
            topP = cfg.topP,
            repeatPenalty = cfg.repeatPenalty
        )
        while (true) {
            val token = nativeNextToken(nativeHandle) ?: break
            emit(token)
        }
    }.flowOn(Dispatchers.IO)

    fun release() {
        if (nativeHandle != 0L) {
            nativeFree(nativeHandle)
            nativeHandle = 0L
        }
    }

    private external fun nativeInitContext(
        modelPath: String,
        nCtx: Int,
        nThreads: Int,
        nBatch: Int,
        nGpuLayers: Int,
        flashAttn: Boolean,
        useMmap: Boolean,
        kvCacheType: String
    ): Long

    private external fun nativeStartCompletion(
        handle: Long,
        prompt: String,
        temp: Float,
        minP: Float,
        topK: Int,
        topP: Float,
        repeatPenalty: Float
    )

    private external fun nativeNextToken(handle: Long): String?
    private external fun nativeFree(handle: Long)
}
        """.trimIndent()
    }
}
