package com.example.data

import android.content.Context
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit

data class SavedGgufFile(
    val name: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val isValidGgufHeader: Boolean
)

data class QuickHuggingFaceModel(
    val label: String,
    val quantTag: String,
    val approxSize: String,
    val url: String
)

sealed interface DownloadProgressEvent {
    data class Connecting(val fileName: String) : DownloadProgressEvent
    data class Downloading(
        val fileName: String,
        val bytesRead: Long,
        val totalBytes: Long,
        val bytesPerSec: Long
    ) : DownloadProgressEvent
    data class Completed(val file: SavedGgufFile) : DownloadProgressEvent
}

data class ParsedHuggingFaceUrl(
    val downloadUrl: String,
    val fileName: String
)

object HuggingFaceUrlParser {

    val quickPresets = listOf(
        QuickHuggingFaceModel(
            label = "Gemma 4 E2B Q4_K_M",
            quantTag = "8 GB+ Balanced",
            approxSize = "~3.1 GB",
            url = "https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF/resolve/main/gemma-4-E2B-it-Q4_K_M.gguf"
        ),
        QuickHuggingFaceModel(
            label = "Gemma 4 E2B IQ4_XS",
            quantTag = "6 GB Safe",
            approxSize = "~2.6 GB",
            url = "https://huggingface.co/bartowski/google_gemma-4-E2B-it-GGUF/resolve/main/google_gemma-4-E2B-it-IQ4_XS.gguf"
        ),
        QuickHuggingFaceModel(
            label = "Gemma 4 E2B Q5_K_M",
            quantTag = "12 GB+ High",
            approxSize = "~3.6 GB",
            url = "https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF/resolve/main/gemma-4-E2B-it-Q5_K_M.gguf"
        ),
        QuickHuggingFaceModel(
            label = "E2B mmproj Q8_0",
            quantTag = "Vision/Audio",
            approxSize = "~0.4 GB",
            url = "https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF/resolve/main/mmproj-gemma-4-E2B-it-Q8_0.gguf"
        )
    )

    fun parseAndNormalize(rawInput: String): Result<ParsedHuggingFaceUrl> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a Hugging Face .gguf file URL."))
        }

        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val uri = try {
            URI(withScheme)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("Invalid URL syntax."))
        }

        val host = uri.host?.lowercase(Locale.US)
            ?: return Result.failure(IllegalArgumentException("URL must include a valid host."))

        if (uri.scheme != "https" && uri.scheme != "http") {
            return Result.failure(IllegalArgumentException("Only HTTPS/HTTP URLs are supported."))
        }

        val isHfHost = host == "huggingface.co" || host.endsWith(".huggingface.co") || host == "hf.co"
        if (!isHfHost) {
            return Result.failure(
                IllegalArgumentException("Please enter a Hugging Face URL (huggingface.co or hf.co).")
            )
        }

        val rawPath = uri.path ?: ""
        // Convert browser /blob/ URLs to direct /resolve/ download URLs
        val normalizedPath = rawPath.replace(Regex("/blob/"), "/resolve/")

        val rawFileName = normalizedPath.substringAfterLast('/').trim()
        if (rawFileName.isEmpty() || !rawFileName.lowercase(Locale.US).endsWith(".gguf")) {
            return Result.failure(
                IllegalArgumentException("URL must point directly to a .gguf file (e.g. .../resolve/main/model.gguf).")
            )
        }

        val sanitizedFileName = sanitizeFileName(rawFileName)
            ?: return Result.failure(IllegalArgumentException("Unsafe or invalid .gguf filename."))

        val cleanQuery = uri.rawQuery?.takeIf { it.isNotBlank() }?.let { "?$it" } ?: ""
        val rebuiltUrl = "https://$host$normalizedPath$cleanQuery"

        return Result.success(
            ParsedHuggingFaceUrl(
                downloadUrl = rebuiltUrl,
                fileName = sanitizedFileName
            )
        )
    }

    fun sanitizeFileName(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.contains("..") || trimmed.contains('/') || trimmed.contains('\\')) {
            return null
        }
        val cleaned = trimmed.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        if (!cleaned.lowercase(Locale.US).endsWith(".gguf")) return null
        return cleaned.take(160)
    }
}

class GgufDownloadRepository(private val context: Context) {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    fun modelsDir(): File {
        val dir = File(context.filesDir, "models")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun getAvailableInternalBytes(): Long {
        return try {
            val dir = modelsDir()
            val stat = StatFs(dir.path)
            stat.availableBytes
        } catch (_: Exception) {
            0L
        }
    }

    fun listSavedFiles(): List<SavedGgufFile> {
        val dir = modelsDir()
        val files = dir.listFiles { file ->
            file.isFile && file.name.lowercase(Locale.US).endsWith(".gguf")
        } ?: return emptyList()

        return files
            .sortedByDescending { it.lastModified() }
            .map { file ->
                SavedGgufFile(
                    name = file.name,
                    absolutePath = file.absolutePath,
                    sizeBytes = file.length(),
                    lastModifiedMs = file.lastModified(),
                    isValidGgufHeader = hasValidGgufMagic(file)
                )
            }
    }

    fun deleteFile(fileName: String): Boolean {
        val sanitized = HuggingFaceUrlParser.sanitizeFileName(fileName) ?: return false
        val dir = modelsDir()
        val target = File(dir, sanitized)
        if (!target.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
            return false
        }
        return if (target.exists()) target.delete() else false
    }

    fun downloadGguf(
        rawUrl: String,
        bearerToken: String? = null
    ): Flow<DownloadProgressEvent> = flow {
        val parsed = HuggingFaceUrlParser.parseAndNormalize(rawUrl).getOrThrow()
        val dir = modelsDir()
        val targetFile = File(dir, parsed.fileName)
        if (!targetFile.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
            throw SecurityException("Invalid target file path.")
        }
        val tempFile = File(dir, "${parsed.fileName}.part")

        emit(DownloadProgressEvent.Connecting(parsed.fileName))

        val requestBuilder = Request.Builder()
            .url(parsed.downloadUrl)
            .header("User-Agent", "GemmaGgufAndroidStudio/1.0")
        val cleanToken = bearerToken?.trim().orEmpty()
        if (cleanToken.isNotEmpty()) {
            requestBuilder.header("Authorization", "Bearer $cleanToken")
        }

        val call = client.newCall(requestBuilder.build())
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val code = response.code
                    val hint = when (code) {
                        401, 403 -> "Authentication required or gated model (HTTP $code). Add a Hugging Face Read token or pick an open GGUF repo."
                        404 -> "File not found at that URL (HTTP 404). Verify the repo and .gguf filename."
                        else -> "Download failed with HTTP $code."
                    }
                    throw IllegalStateException(hint)
                }

                val body = response.body ?: throw IllegalStateException("Empty response body from server.")
                val totalBytes = body.contentLength()
                val freeBytes = getAvailableInternalBytes()
                if (totalBytes > 0L && totalBytes + (32L * 1024L * 1024L) > freeBytes) {
                    throw IllegalStateException(
                        "Not enough internal storage: needs ${formatFileSize(totalBytes)}, only ${formatFileSize(freeBytes)} free."
                    )
                }

                if (tempFile.exists()) tempFile.delete()

                var bytesRead = 0L
                val startMs = System.currentTimeMillis()
                var lastEmitMs = 0L
                val buffer = ByteArray(64 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (currentCoroutineContext().isActive) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            bytesRead += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 150L || (totalBytes > 0 && bytesRead == totalBytes)) {
                                val elapsedSec = ((now - startMs).coerceAtLeast(250L)) / 1000.0
                                val speed = (bytesRead / elapsedSec).toLong()
                                emit(
                                    DownloadProgressEvent.Downloading(
                                        fileName = parsed.fileName,
                                        bytesRead = bytesRead,
                                        totalBytes = totalBytes,
                                        bytesPerSec = speed
                                    )
                                )
                                lastEmitMs = now
                            }
                        }
                        output.flush()
                    }
                }

                if (!currentCoroutineContext().isActive) {
                    tempFile.delete()
                    return@flow
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                val saved = SavedGgufFile(
                    name = targetFile.name,
                    absolutePath = targetFile.absolutePath,
                    sizeBytes = targetFile.length(),
                    lastModifiedMs = targetFile.lastModified(),
                    isValidGgufHeader = hasValidGgufMagic(targetFile)
                )
                emit(DownloadProgressEvent.Completed(saved))
            }
        } catch (e: Exception) {
            if (!call.isCanceled()) {
                call.cancel()
            }
            if (tempFile.exists()) {
                tempFile.delete()
            }
            throw e
        }
    }.flowOn(Dispatchers.IO)

    private fun hasValidGgufMagic(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return try {
            file.inputStream().use { stream ->
                val magic = ByteArray(4)
                val read = stream.read(magic)
                read == 4 &&
                    magic[0] == 'G'.code.toByte() &&
                    magic[1] == 'G'.code.toByte() &&
                    magic[2] == 'U'.code.toByte() &&
                    magic[3] == 'F'.code.toByte()
            }
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        fun formatFileSize(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val kb = 1024.0
            val mb = kb * 1024.0
            val gb = mb * 1024.0
            return when {
                bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
                bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
                bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
                else -> "$bytes B"
            }
        }
    }
}
