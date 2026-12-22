package com.example.data.backup

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.offline.AndroidKeystoreCipher
import com.example.data.offline.PayloadCipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.time.Instant

data class BackupSnapshotMeta(
    val id: String,
    val createdAtIso: String,
    val sourceLabel: String, // LOCAL_ENCRYPTED | CLOUD_EXPORT | VERIFIED_RESTORE
    val sizeBytes: Long,
    val sha256Short: String,
    val collectionsSummary: String
)

data class RestorePreview(
    val rawJson: String,
    val collectionCounts: Map<String, Int>,
    val sha256Short: String,
    val valid: Boolean,
    val error: String? = null
)

/**
 * Backup & Recovery Manager (Module 7).
 * Uses Android Keystore AES-256-GCM encryption for local snapshots and zero-permission
 * SAF URIs for JSON, CSV, and native Android PdfDocument exports.
 */
class BackupManager(
    private val context: Context,
    private val cipher: PayloadCipher = AndroidKeystoreCipher("razaberry_backup_aes_v1")
) {
    private val backupDir: File
        get() = File(context.filesDir, "encrypted_backups").apply { mkdirs() }

    suspend fun saveEncryptedLocalSnapshot(jsonPayload: String): Result<BackupSnapshotMeta> =
        withContext(Dispatchers.IO) {
            runCatching {
                val now = Instant.now().toString()
                val id = "bk_${System.currentTimeMillis()}"
                val encrypted = cipher.encrypt(jsonPayload)
                val target = File(backupDir, "$id.enc")
                target.writeText(encrypted, Charsets.UTF_8)
                val counts = summarizeJsonCollections(jsonPayload)
                val meta = BackupSnapshotMeta(
                    id = id,
                    createdAtIso = now,
                    sourceLabel = "LOCAL_ENCRYPTED",
                    sizeBytes = target.length(),
                    sha256Short = sha256Short(jsonPayload),
                    collectionsSummary = counts.entries.joinToString(", ") { "${it.key}:${it.value}" }
                )
                val metaFile = File(backupDir, "$id.meta.json")
                metaFile.writeText(
                    JSONObject().apply {
                        put("id", meta.id)
                        put("createdAtIso", meta.createdAtIso)
                        put("sourceLabel", meta.sourceLabel)
                        put("sizeBytes", meta.sizeBytes)
                        put("sha256Short", meta.sha256Short)
                        put("collectionsSummary", meta.collectionsSummary)
                    }.toString(),
                    Charsets.UTF_8
                )
                meta
            }
        }

    suspend fun listLocalSnapshots(): List<BackupSnapshotMeta> = withContext(Dispatchers.IO) {
        backupDir.listFiles { f -> f.name.endsWith(".meta.json") }
            ?.mapNotNull { file ->
                runCatching {
                    val o = JSONObject(file.readText(Charsets.UTF_8))
                    BackupSnapshotMeta(
                        id = o.optString("id"),
                        createdAtIso = o.optString("createdAtIso"),
                        sourceLabel = o.optString("sourceLabel", "LOCAL_ENCRYPTED"),
                        sizeBytes = o.optLong("sizeBytes", 0L),
                        sha256Short = o.optString("sha256Short"),
                        collectionsSummary = o.optString("collectionsSummary")
                    )
                }.getOrNull()
            }
            ?.sortedByDescending { it.id }
            .orEmpty()
    }

    suspend fun previewLocalSnapshot(id: String): RestorePreview = withContext(Dispatchers.IO) {
        val file = File(backupDir, "$id.enc")
        if (!file.exists()) {
            return@withContext RestorePreview("", emptyMap(), "", false, "Snapshot file not found.")
        }
        runCatching {
            val decrypted = cipher.decrypt(file.readText(Charsets.UTF_8))
            buildRestorePreview(decrypted)
        }.getOrElse { e ->
            RestorePreview("", emptyMap(), "", false, e.message ?: "Unable to decrypt snapshot.")
        }
    }

    suspend fun writeTextToUri(uri: Uri, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Unable to open destination URI for writing.")
        }
    }

    suspend fun readTextFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val maxBytes = 16 * 1024 * 1024
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > maxBytes) {
                        throw IllegalArgumentException("Backup file exceeds 16 MB safety limit.")
                    }
                    out.write(buf, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            } ?: throw IllegalStateException("Unable to open selected file for reading.")
        }
    }

    suspend fun writeSummaryPdfToUri(uri: Uri, title: String, lines: List<String>): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val doc = PdfDocument()
                try {
                    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                    var page = doc.startPage(pageInfo)
                    var canvas = page.canvas
                    val titlePaint = Paint().apply {
                        textSize = 18f
                        isFakeBoldText = true
                    }
                    val bodyPaint = Paint().apply { textSize = 11f }
                    var y = 48f
                    canvas.drawText(title.take(64), 36f, y, titlePaint)
                    y += 28f
                    var pageNum = 1
                    lines.forEach { rawLine ->
                        val chunks = rawLine.chunked(86).ifEmpty { listOf("") }
                        chunks.forEach { line ->
                            if (y > 800f) {
                                doc.finishPage(page)
                                pageNum += 1
                                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                                canvas = page.canvas
                                y = 44f
                            }
                            canvas.drawText(line, 36f, y, bodyPaint)
                            y += 16f
                        }
                    }
                    doc.finishPage(page)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        doc.writeTo(out)
                        out.flush()
                    } ?: throw IllegalStateException("Unable to open PDF destination URI.")
                } finally {
                    doc.close()
                }
            }
        }

    suspend fun clearAllLocalSnapshots() = withContext(Dispatchers.IO) {
        backupDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    companion object {
        fun buildRestorePreview(rawJson: String): RestorePreview {
            return runCatching {
                val counts = summarizeJsonCollections(rawJson)
                RestorePreview(
                    rawJson = rawJson,
                    collectionCounts = counts,
                    sha256Short = sha256Short(rawJson),
                    valid = counts.isNotEmpty()
                )
            }.getOrElse { e ->
                RestorePreview(rawJson, emptyMap(), "", false, "Invalid JSON backup: ${e.message}")
            }
        }

        fun summarizeJsonCollections(rawJson: String): Map<String, Int> {
            val obj = JSONObject(rawJson)
            val result = linkedMapOf<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val arr = obj.optJSONArray(k)
                if (arr != null) result[k] = arr.length()
                else if (obj.optJSONObject(k) != null) result[k] = 1
            }
            return result
        }

        fun jsonToSummaryCsv(rawJson: String): String {
            val sb = StringBuilder("collection,record_count\n")
            summarizeJsonCollections(rawJson).forEach { (k, v) ->
                sb.append('"').append(k.replace("\"", "\"\"")).append('"').append(',').append(v).append('\n')
            }
            return sb.toString()
        }

        fun sha256Short(value: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            return digest.take(6).joinToString("") { "%02x".format(it) }
        }
    }
}
