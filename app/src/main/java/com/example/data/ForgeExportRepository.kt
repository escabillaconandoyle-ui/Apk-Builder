package com.example.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class ForgeExportRepository(private val context: Context) {

    private fun exportsDir(): File {
        val dir = File(context.filesDir, "apk_exports")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun listSavedZips(): List<SavedForgeZip> {
        val dir = exportsDir()
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".zip", ignoreCase = true) }
            ?: return emptyList()

        return files
            .sortedByDescending { it.lastModified() }
            .map { file ->
                SavedForgeZip(
                    fileName = file.name,
                    internalPath = file.absolutePath,
                    visibleLocation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        "Internal storage > Download > ForgeAPK > ${file.name}"
                    } else {
                        file.absolutePath
                    },
                    sizeBytes = file.length(),
                    lastModifiedMs = file.lastModified()
                )
            }
    }

    fun deleteZip(fileName: String): Boolean {
        val safe = sanitizeZipName(fileName) ?: return false
        val dir = exportsDir()
        val target = File(dir, safe)
        if (!target.canonicalPath.startsWith(dir.canonicalPath + File.separator)) return false
        return if (target.exists()) target.delete() else false
    }

    fun getShareUri(fileName: String): Uri? {
        val safe = sanitizeZipName(fileName) ?: return null
        val dir = exportsDir()
        val target = File(dir, safe)
        if (!target.exists() || !target.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
            return null
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
    }

    suspend fun saveToDownloads(config: ForgeConfig): Result<SavedForgeZip> = withContext(Dispatchers.IO) {
        try {
            val err = ForgeProjectGenerator.validate(config)
            if (err != null) return@withContext Result.failure(IllegalArgumentException(err))

            val safeName = sanitizeZipName(config.zipFileName)
                ?: return@withContext Result.failure(IllegalArgumentException("Invalid ZIP filename."))
            val bytes = ForgeProjectGenerator.buildZipBytes(config)

            val localFile = File(exportsDir(), safeName)
            localFile.writeBytes(bytes)

            val visiblePath = writeToPublicDownloads(safeName, bytes)

            Result.success(
                SavedForgeZip(
                    fileName = safeName,
                    internalPath = localFile.absolutePath,
                    visibleLocation = visiblePath,
                    sizeBytes = localFile.length(),
                    lastModifiedMs = localFile.lastModified()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveToSafUri(uri: Uri, config: ForgeConfig): Result<SavedForgeZip> = withContext(Dispatchers.IO) {
        try {
            val err = ForgeProjectGenerator.validate(config)
            if (err != null) return@withContext Result.failure(IllegalArgumentException(err))

            val safeName = sanitizeZipName(config.zipFileName)
                ?: return@withContext Result.failure(IllegalArgumentException("Invalid ZIP filename."))
            val bytes = ForgeProjectGenerator.buildZipBytes(config)

            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return@withContext Result.failure(IllegalStateException("Could not open chosen file."))

            val localFile = File(exportsDir(), safeName)
            localFile.writeBytes(bytes)

            Result.success(
                SavedForgeZip(
                    fileName = safeName,
                    internalPath = localFile.absolutePath,
                    visibleLocation = "Saved via File Picker ($safeName)",
                    sizeBytes = localFile.length(),
                    lastModifiedMs = localFile.lastModified()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun writeToPublicDownloads(fileName: String, bytes: ByteArray): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/zip")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ForgeAPK")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not save to Download/ForgeAPK.")
            try {
                resolver.openOutputStream(uri)?.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                } ?: throw IllegalStateException("Could not write ZIP stream.")
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null
                )
                return "Internal storage > Download > ForgeAPK > $fileName"
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: exportsDir()
            if (!dir.exists()) dir.mkdirs()
            val out = File(dir, fileName)
            out.writeBytes(bytes)
            return out.absolutePath
        }
    }

    private fun sanitizeZipName(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.contains("..") || trimmed.contains('/') || trimmed.contains('\\')) {
            return null
        }
        val cleaned = trimmed.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        if (!cleaned.lowercase(Locale.US).endsWith(".zip")) return null
        return cleaned.take(160)
    }

    companion object {
        fun formatSize(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val kb = 1024.0
            val mb = kb * 1024.0
            return when {
                bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
                bytes >= kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
                else -> "$bytes B"
            }
        }
    }
}
