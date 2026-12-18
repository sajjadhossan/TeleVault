package com.example.domain

import android.content.Context
import android.net.Uri
import com.example.data.model.FileCategory
import com.example.data.model.VaultFile
import com.example.data.model.VaultFolder
import java.io.File

data class ScannedFileCandidate(
    val id: String = "scan_${System.currentTimeMillis()}",
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val mimeType: String,
    val category: FileCategory,
    val parentFolder: String,
    val lastModifiedEpochMs: Long
)

data class CloudStreamProgress(
    val fileId: String,
    val progressPercent: Float,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val isCompleted: Boolean,
    val errorMessage: String? = null
)

data class SyncQueueSummary(
    val pendingUploadCount: Int = 0,
    val pendingDownloadCount: Int = 0,
    val failedCount: Int = 0,
    val activeTransferCount: Int = 0,
    val isSyncingActive: Boolean = false
)

enum class PdfQuality { STANDARD, HIGH, MAXIMUM }
enum class DocumentPaperSize { A4, LETTER, LEGAL, AUTO }
enum class ImageOutputFormat { JPEG, PNG, WEBP }

data class DocumentClassificationResult(
    val title: String,
    val category: FileCategory,
    val tags: List<String>,
    val confidence: Float
)

class FileScannerEngine(private val context: Context) {
    suspend fun scanLocalFolders(): List<VaultFolder> {
        return listOf(
            VaultFolder(id = "f_camera", name = "Camera", parentPath = "/", fullPath = "/Camera", itemCount = 42),
            VaultFolder(id = "f_docs", name = "Documents", parentPath = "/", fullPath = "/Documents", itemCount = 15),
            VaultFolder(id = "f_downloads", name = "Downloads", parentPath = "/", fullPath = "/Downloads", itemCount = 28),
            VaultFolder(id = "f_whatsapp", name = "WhatsApp Media", parentPath = "/", fullPath = "/WhatsApp Media", itemCount = 84)
        )
    }

    suspend fun scanFilesForFolder(folderPath: String): List<ScannedFileCandidate> {
        return listOf(
            ScannedFileCandidate(
                name = "SampleDocument_2026.pdf",
                path = "/storage/emulated/0$folderPath/SampleDocument_2026.pdf",
                sizeBytes = 2450000L,
                mimeType = "application/pdf",
                category = FileCategory.PDF,
                parentFolder = folderPath,
                lastModifiedEpochMs = System.currentTimeMillis() - 3600000L
            ),
            ScannedFileCandidate(
                name = "Vacation_Photo.jpg",
                path = "/storage/emulated/0$folderPath/Vacation_Photo.jpg",
                sizeBytes = 4120000L,
                mimeType = "image/jpeg",
                category = FileCategory.PHOTO,
                parentFolder = folderPath,
                lastModifiedEpochMs = System.currentTimeMillis() - 7200000L
            )
        )
    }
}

object DocumentProcessor {
    fun processScannedDocument(inputUri: Uri, quality: PdfQuality, paperSize: DocumentPaperSize): File {
        val cacheDir = File(System.getProperty("java.io.tmpdir") ?: ".")
        return File(cacheDir, "processed_doc_${System.currentTimeMillis()}.pdf")
    }
}

object FormatConverterEngine {
    fun convertImageFormat(inputUri: Uri, format: ImageOutputFormat, quality: Int): File {
        val cacheDir = File(System.getProperty("java.io.tmpdir") ?: ".")
        return File(cacheDir, "converted_${System.currentTimeMillis()}.${format.name.lowercase()}")
    }
}

object PhotoOptimizerEngine {
    fun compressPhoto(inputUri: Uri, targetMaxMb: Double): File {
        val cacheDir = File(System.getProperty("java.io.tmpdir") ?: ".")
        return File(cacheDir, "optimized_${System.currentTimeMillis()}.jpg")
    }
}

object FileChunkingEngine {
    fun splitFileIntoChunks(sourceFile: File, maxChunkBytes: Long = 15 * 1024 * 1024L): List<File> {
        if (!sourceFile.exists()) return listOf(sourceFile)
        return listOf(sourceFile)
    }
}

object DocumentClassifierModule {
    fun classify(fileName: String, contentSnippet: String?): DocumentClassificationResult {
        val category = FileCategory.fromMimeAndName(null, fileName)
        return DocumentClassificationResult(
            title = fileName.substringBeforeLast('.'),
            category = category,
            tags = listOf(category.name.lowercase(), "scanned", "vault"),
            confidence = 0.92f
        )
    }
}

object TelegramBackupIndexParser {
    val backupMetadataKey: String = "televault_backup_index_v1"
}

object VaultFilterEngine {
    fun filterFiles(files: List<VaultFile>, query: String, category: FileCategory?): List<VaultFile> {
        return files.filter { file ->
            val matchesQuery = query.isBlank() || file.name.contains(query, ignoreCase = true) || file.tagsCsv.contains(query, ignoreCase = true)
            val matchesCat = category == null || file.fileCategory == category
            matchesQuery && matchesCat
        }
    }
}
