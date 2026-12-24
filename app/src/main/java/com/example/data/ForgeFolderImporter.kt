package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale

data class ImportedFolder(
    val folderName: String,
    val files: List<CustomUserFile>,
    val skippedCount: Int = 0
)

object ForgeFolderImporter {

    private const val MAX_FILES = 100
    private const val MAX_FILE_BYTES = 2 * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 15 * 1024 * 1024
    private const val MAX_DEPTH = 6

    private val TEXT_EXTENSIONS = setOf(
        "html", "htm", "css", "js", "mjs", "cjs", "json",
        "xml", "txt", "md", "java", "kt", "kts", "svg", "csv"
    )

    suspend fun importTree(context: Context, treeUri: Uri): Result<ImportedFolder> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val folderName = queryDisplayName(context, treeUri, rootDocId)
                    ?.ifBlank { null }
                    ?: rootDocId.substringAfterLast(':').substringAfterLast('/').ifBlank { "CustomFolder" }

                val collected = mutableListOf<CustomUserFile>()
                var totalBytes = 0
                var skipped = 0

                fun walk(parentDocId: String, prefix: String, depth: Int) {
                    if (depth > MAX_DEPTH || collected.size >= MAX_FILES) return
                    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
                    val projection = arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_SIZE
                    )

                    resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                        val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                        while (cursor.moveToNext()) {
                            if (collected.size >= MAX_FILES) {
                                skipped++
                                continue
                            }
                            val docId = cursor.getString(idIdx) ?: continue
                            val name = cursor.getString(nameIdx)?.trim() ?: continue
                            val mime = cursor.getString(mimeIdx) ?: ""
                            val reportedSize = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else -1L

                            if (shouldSkip(name)) continue
                            val relPath = if (prefix.isEmpty()) name else "$prefix/$name"

                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                walk(docId, relPath, depth + 1)
                            } else {
                                if (reportedSize > MAX_FILE_BYTES || totalBytes + reportedSize.coerceAtLeast(0L) > MAX_TOTAL_BYTES) {
                                    skipped++
                                    continue
                                }
                                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                                val bytes = readLimited(resolver.openInputStream(docUri), MAX_FILE_BYTES)
                                if (bytes == null || totalBytes + bytes.size > MAX_TOTAL_BYTES) {
                                    skipped++
                                    continue
                                }
                                val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                                val isBinary = ext !in TEXT_EXTENSIONS && !mime.startsWith("text/")
                                collected.add(CustomUserFile(relPath, bytes, isBinary))
                                totalBytes += bytes.size
                            }
                        }
                    }
                }

                walk(rootDocId, "", 0)

                if (collected.isEmpty()) {
                    return@withContext Result.failure(
                        IllegalStateException("Selected folder is empty (or files exceed 2 MB each).")
                    )
                }

                Result.success(
                    ImportedFolder(
                        folderName = folderName,
                        files = collected.sortedBy { it.relativePath.lowercase(Locale.US) },
                        skippedCount = skipped
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun queryDisplayName(context: Context, treeUri: Uri, docId: String): String? {
        return runCatching {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun shouldSkip(name: String): Boolean {
        val lower = name.lowercase(Locale.US)
        return name.startsWith(".") ||
            name.contains("..") ||
            name.contains('/') ||
            name.contains('\\') ||
            lower == "thumbs.db" ||
            lower == "desktop.ini"
    }

    private fun readLimited(stream: java.io.InputStream?, maxBytes: Int): ByteArray? {
        stream ?: return null
        return stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > maxBytes) return null
                out.write(buf, 0, n)
            }
            out.toByteArray()
        }
    }
}
