package com.example.domain

import com.example.data.model.FileCategory
import com.example.data.telegram.TelegramRemoteDocument

data class RestoredCloudFileRecord(
    val name: String,
    val folderPath: String,
    val category: FileCategory,
    val mimeType: String,
    val totalSizeBytes: Long,
    val primaryRemoteFileId: String,
    val primaryMessageId: String,
    val chunkRemoteFileIds: List<String>,
    val chunkMessageIds: List<String>,
    val chunkCount: Int,
    val targetChatId: Long,
    val forumTopicId: Int?,
    val updatedAtEpochMs: Long
)

/**
 * Parses TeleVault document captions & Telegram Forum Topic mappings from TDLib chat history
 * to reconstruct both single-file backups and multi-part (2GB+ auto-split) file records on a new device.
 */
object TelegramBackupIndexParser {

    // Matches: "TeleVault Part 2/4 • /Videos/movie.mp4 • SHA256:abcdef123456"
    private val chunkCaptionRegex = Regex(
        """^TeleVault\s+Part\s+(\d+)/(\d+)\s*•\s*([^•]+?)(?:\s*•.*)?$""",
        RegexOption.IGNORE_CASE
    )

    // Matches: "TeleVault Backup • /Documents/invoice.pdf" (optional trailing metadata)
    private val singleCaptionRegex = Regex(
        """^TeleVault\s+Backup\s*•\s*([^•]+?)(?:\s*•.*)?$""",
        RegexOption.IGNORE_CASE
    )

    private data class ParsedChunk(
        val partIndex: Int,
        val totalParts: Int,
        val folderPath: String,
        val fileName: String,
        val doc: TelegramRemoteDocument
    )

    fun topicNameForFolderPath(folderPath: String): String {
        val clean = folderPath.trim().trim('/')
        if (clean.isBlank()) return "General"
        return clean.split("/")
            .filter { it.isNotBlank() }
            .joinToString(" • ")
            .take(120)
    }

    fun folderPathFromTopicName(topicName: String?): String {
        val clean = topicName?.trim().orEmpty()
        if (clean.isBlank() || clean.equals("General", ignoreCase = true)) return "/"
        val normalized = clean.split("•")
            .map { it.trim().replace("/", "_") }
            .filter { it.isNotBlank() }
            .joinToString("/")
        return if (normalized.isBlank()) "/" else "/$normalized"
    }

    fun reconstructRecords(
        documents: List<TelegramRemoteDocument>,
        topicNameById: Map<Int, String> = emptyMap()
    ): List<RestoredCloudFileRecord> {
        val chunkGroups = linkedMapOf<String, MutableList<ParsedChunk>>()
        val singleRecords = mutableListOf<RestoredCloudFileRecord>()

        for (doc in documents) {
            if (doc.remoteFileId.isBlank()) continue
            val caption = doc.caption.trim()

            val chunkMatch = chunkCaptionRegex.find(caption)
            if (chunkMatch != null) {
                val partIdx = chunkMatch.groupValues[1].toIntOrNull() ?: 1
                val totalParts = chunkMatch.groupValues[2].toIntOrNull()?.coerceAtLeast(1) ?: 1
                val rawFullPath = chunkMatch.groupValues[3].trim()
                val (folderPath, fileName) = splitFolderAndName(rawFullPath, doc.fileName, topicNameById[doc.forumTopicId])
                val groupKey = "${doc.chatId}|$folderPath|$fileName|$totalParts"
                chunkGroups.getOrPut(groupKey) { mutableListOf() }
                    .add(ParsedChunk(partIdx, totalParts, folderPath, fileName, doc))
                continue
            }

            val singleMatch = singleCaptionRegex.find(caption)
            val (folderPath, fileName) = if (singleMatch != null) {
                splitFolderAndName(singleMatch.groupValues[1].trim(), doc.fileName, topicNameById[doc.forumTopicId])
            } else {
                val topicFolder = topicNameById[doc.forumTopicId]?.let { folderPathFromTopicName(it) } ?: "/Restored"
                val cleanName = doc.fileName.trim().ifBlank { "telegram_file_${doc.messageId}" }
                topicFolder to cleanName
            }

            singleRecords += RestoredCloudFileRecord(
                name = fileName,
                folderPath = folderPath,
                category = FileCategory.fromMimeAndName(doc.mimeType, fileName),
                mimeType = doc.mimeType.ifBlank { "application/octet-stream" },
                totalSizeBytes = doc.sizeBytes.coerceAtLeast(0L),
                primaryRemoteFileId = doc.remoteFileId,
                primaryMessageId = doc.messageId.toString(),
                chunkRemoteFileIds = listOf(doc.remoteFileId),
                chunkMessageIds = listOf(doc.messageId.toString()),
                chunkCount = 1,
                targetChatId = doc.chatId,
                forumTopicId = doc.forumTopicId,
                updatedAtEpochMs = doc.dateEpochSec.toLong() * 1000L
            )
        }

        // Assemble multi-part records in strict part order (deduplicating any retried parts by keeping newest)
        val multiPartRecords = chunkGroups.values.mapNotNull { chunks ->
            val orderedUnique = chunks
                .groupBy { it.partIndex }
                .values
                .map { samePart -> samePart.maxBy { it.doc.dateEpochSec } }
                .sortedBy { it.partIndex }

            if (orderedUnique.isEmpty()) return@mapNotNull null
            val first = orderedUnique.first()
            val expectedTotal = first.totalParts
            // Only restore complete chunk sets so users never get half-merged corrupt downloads
            if (orderedUnique.size < expectedTotal) return@mapNotNull null

            val remoteIds = orderedUnique.map { it.doc.remoteFileId }
            val messageIds = orderedUnique.map { it.doc.messageId.toString() }
            val totalSize = orderedUnique.sumOf { it.doc.sizeBytes.coerceAtLeast(0L) }
            val latestTs = orderedUnique.maxOf { it.doc.dateEpochSec }.toLong() * 1000L

            RestoredCloudFileRecord(
                name = first.fileName,
                folderPath = first.folderPath,
                category = FileCategory.fromMimeAndName(first.doc.mimeType, first.fileName),
                mimeType = first.doc.mimeType.ifBlank { "application/octet-stream" },
                totalSizeBytes = totalSize,
                primaryRemoteFileId = remoteIds.first(),
                primaryMessageId = messageIds.first(),
                chunkRemoteFileIds = remoteIds,
                chunkMessageIds = messageIds,
                chunkCount = remoteIds.size,
                targetChatId = first.doc.chatId,
                forumTopicId = first.doc.forumTopicId,
                updatedAtEpochMs = latestTs
            )
        }

        return (multiPartRecords + singleRecords).sortedByDescending { it.updatedAtEpochMs }
    }

    private fun splitFolderAndName(
        rawPath: String,
        fallbackFileName: String,
        topicName: String?
    ): Pair<String, String> {
        val cleaned = rawPath.trim().replace("//", "/")
        val lastSlash = cleaned.lastIndexOf('/')
        val folderPart = if (lastSlash > 0) cleaned.substring(0, lastSlash) else if (lastSlash == 0) "/" else ""
        val namePart = if (lastSlash >= 0) cleaned.substring(lastSlash + 1).trim() else cleaned

        val normalizedFolder = when {
            folderPart.isNotBlank() -> {
                val trimmed = folderPart.trim().trimEnd('/')
                if (trimmed.isBlank()) "/" else if (trimmed.startsWith("/")) trimmed else "/$trimmed"
            }
            !topicName.isNullOrBlank() -> folderPathFromTopicName(topicName)
            else -> "/"
        }
        val cleanName = namePart
            .removeSuffix(".part001")
            .ifBlank { fallbackFileName.trim().ifBlank { "restored_file" } }
        return normalizedFolder to cleanName
    }
}
