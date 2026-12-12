package com.example.domain

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

data class FileChunkPart(
    val index: Int,
    val totalParts: Int,
    val file: File,
    val sizeBytes: Long,
    val sha256: String
)

/**
 * Streaming file splitter and merger for files exceeding Telegram's 2 GB per-file upload limit.
 * Uses constant-memory 64 KB buffered streams and SHA-256 integrity verification so multi-GB files
 * can be safely chunked, uploaded to Telegram, and reassembled without OutOfMemoryError.
 */
object FileChunkingEngine {
    /** 1.90 GiB per chunk — safely below Telegram's standard 2 GB single-document cap. */
    const val DEFAULT_MAX_CHUNK_BYTES: Long = 1_900L * 1024L * 1024L

    private const val STREAM_BUFFER_BYTES = 64 * 1024

    fun needsChunking(
        file: File,
        maxChunkBytes: Long = DEFAULT_MAX_CHUNK_BYTES
    ): Boolean {
        require(maxChunkBytes > 0L) { "maxChunkBytes must be positive." }
        return file.exists() && file.length() > maxChunkBytes
    }

    fun splitFileToChunks(
        sourceFile: File,
        stagingDir: File,
        maxChunkBytes: Long = DEFAULT_MAX_CHUNK_BYTES
    ): List<FileChunkPart> {
        require(maxChunkBytes > 0L) { "maxChunkBytes must be positive." }
        require(sourceFile.exists() && sourceFile.canRead()) {
            "Source file is unreadable: ${sourceFile.absolutePath}"
        }
        if (!stagingDir.exists()) {
            stagingDir.mkdirs()
        }

        val totalSize = sourceFile.length()
        val totalParts = if (totalSize == 0L) {
            1
        } else {
            ((totalSize + maxChunkBytes - 1L) / maxChunkBytes).toInt().coerceAtLeast(1)
        }

        val createdParts = mutableListOf<FileChunkPart>()
        val buffer = ByteArray(STREAM_BUFFER_BYTES)

        try {
            BufferedInputStream(FileInputStream(sourceFile), STREAM_BUFFER_BYTES).use { input ->
                var partIndex = 1
                var remainingTotal = totalSize

                while (partIndex <= totalParts) {
                    val partName = "${sourceFile.name}.part${partIndex.toString().padStart(3, '0')}"
                    val partFile = File(stagingDir, partName)
                    val digest = MessageDigest.getInstance("SHA-256")
                    var partBytesWritten = 0L

                    BufferedOutputStream(FileOutputStream(partFile), STREAM_BUFFER_BYTES).use { output ->
                        while (partBytesWritten < maxChunkBytes && remainingTotal > 0L) {
                            val maxToRead = minOf(
                                buffer.size.toLong(),
                                maxChunkBytes - partBytesWritten,
                                remainingTotal
                            ).toInt()
                            val bytesRead = input.read(buffer, 0, maxToRead)
                            if (bytesRead <= 0) break
                            output.write(buffer, 0, bytesRead)
                            digest.update(buffer, 0, bytesRead)
                            partBytesWritten += bytesRead
                            remainingTotal -= bytesRead
                        }
                        output.flush()
                    }

                    createdParts += FileChunkPart(
                        index = partIndex,
                        totalParts = totalParts,
                        file = partFile,
                        sizeBytes = partBytesWritten,
                        sha256 = digest.digest().toHexString()
                    )
                    partIndex++
                }
            }
            return createdParts
        } catch (t: Throwable) {
            createdParts.forEach { runCatching { it.file.delete() } }
            throw t
        }
    }

    fun mergeChunks(
        chunkFiles: List<File>,
        outputFile: File,
        expectedFullSha256: String? = null
    ): File {
        require(chunkFiles.isNotEmpty()) { "No chunk files supplied for merging." }
        chunkFiles.forEachIndexed { idx, file ->
            require(file.exists() && file.canRead()) {
                "Chunk ${idx + 1}/${chunkFiles.size} is missing or unreadable: ${file.absolutePath}"
            }
        }

        outputFile.parentFile?.mkdirs()
        val tempMerged = File(outputFile.parentFile, "${outputFile.name}.merging_${System.nanoTime()}")
        val buffer = ByteArray(STREAM_BUFFER_BYTES)
        val digest = MessageDigest.getInstance("SHA-256")

        try {
            BufferedOutputStream(FileOutputStream(tempMerged), STREAM_BUFFER_BYTES).use { output ->
                for (chunk in chunkFiles) {
                    BufferedInputStream(FileInputStream(chunk), STREAM_BUFFER_BYTES).use { input ->
                        while (true) {
                            val bytesRead = input.read(buffer)
                            if (bytesRead <= 0) break
                            output.write(buffer, 0, bytesRead)
                            digest.update(buffer, 0, bytesRead)
                        }
                    }
                }
                output.flush()
            }

            val actualHash = digest.digest().toHexString()
            if (!expectedFullSha256.isNullOrBlank() && !actualHash.equals(expectedFullSha256, ignoreCase = true)) {
                tempMerged.delete()
                throw IllegalStateException(
                    "Merged file integrity check failed (SHA-256 mismatch). Expected ${expectedFullSha256.take(12)}, got ${actualHash.take(12)}."
                )
            }

            if (outputFile.exists()) {
                outputFile.delete()
            }
            if (!tempMerged.renameTo(outputFile)) {
                tempMerged.copyTo(outputFile, overwrite = true)
                tempMerged.delete()
            }
            return outputFile
        } catch (t: Throwable) {
            runCatching { tempMerged.delete() }
            throw t
        }
    }

    fun encodeChunkIds(remoteIds: List<String>): String =
        remoteIds.map { it.trim() }.filter { it.isNotBlank() }.joinToString(",")

    fun decodeChunkIds(encoded: String?): List<String> =
        encoded?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()

    private fun ByteArray.toHexString(): String =
        joinToString("") { "%02x".format(it) }
}
