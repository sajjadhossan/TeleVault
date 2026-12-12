package com.example

import com.example.data.local.LocalVaultFileEntity
import com.example.data.model.formatFileSize
import com.example.data.sync.TelegramCloudDocumentSyncWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramCloudDocumentSyncWorkerTest {

    @Test
    fun getUniqueWorkName_formatsCorrectlyWithChatId() {
        val chatId = -1001234567890L
        val workName = TelegramCloudDocumentSyncWorker.getUniqueWorkName(chatId)
        assertEquals("televault_doc_sync_-1001234567890", workName)
    }

    @Test
    fun documentSyncWorkerKeys_areConsistent() {
        assertEquals("target_chat_id", TelegramCloudDocumentSyncWorker.KEY_TARGET_CHAT_ID)
        assertEquals("forum_topic_id", TelegramCloudDocumentSyncWorker.KEY_FORUM_TOPIC_ID)
        assertEquals("chat_title", TelegramCloudDocumentSyncWorker.KEY_CHAT_TITLE)
        assertEquals("folder_path", TelegramCloudDocumentSyncWorker.KEY_FOLDER_PATH)
        assertEquals("document_ids", TelegramCloudDocumentSyncWorker.KEY_DOCUMENT_IDS)
        assertEquals("owner_key", TelegramCloudDocumentSyncWorker.KEY_OWNER_KEY)
        assertEquals("force_resync", TelegramCloudDocumentSyncWorker.KEY_FORCE_RESYNC)
        assertEquals("synced_count", TelegramCloudDocumentSyncWorker.KEY_SYNCED_COUNT)
        assertEquals("failed_count", TelegramCloudDocumentSyncWorker.KEY_FAILED_COUNT)
        assertEquals("total_count", TelegramCloudDocumentSyncWorker.KEY_TOTAL_COUNT)
        assertEquals("total_bytes", TelegramCloudDocumentSyncWorker.KEY_TOTAL_BYTES)
        assertEquals("televault_document_sync", TelegramCloudDocumentSyncWorker.TAG_DOCUMENT_SYNC)
    }

    @Test
    fun candidateDocumentFiltering_identifiesValidDocumentsAndScans() {
        val scanPdf = LocalVaultFileEntity(
            id = "doc_1",
            userId = "user_1",
            name = "Receipt_Scan_2026.pdf",
            folderPath = "/Scans",
            category = "PDF",
            mimeType = "application/pdf",
            sizeBytes = 1024 * 500,
            syncStatus = "PENDING",
            offlinePinned = true,
            encryptedLocal = false
        )

        val wordDoc = LocalVaultFileEntity(
            id = "doc_2",
            userId = "user_1",
            name = "Employment_Contract.docx",
            folderPath = "/Documents",
            category = "DOCUMENT",
            mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            sizeBytes = 1024 * 120,
            syncStatus = "ERROR",
            offlinePinned = true,
            encryptedLocal = false
        )

        val photoJpg = LocalVaultFileEntity(
            id = "photo_1",
            userId = "user_1",
            name = "Sunset.jpg",
            folderPath = "/Photos",
            category = "PHOTO",
            mimeType = "image/jpeg",
            sizeBytes = 1024 * 1024 * 3,
            syncStatus = "PENDING",
            offlinePinned = true,
            encryptedLocal = false
        )

        fun isCandidate(file: LocalVaultFileEntity, targetChatId: Long, folderPath: String?, forceResync: Boolean): Boolean {
            val isDoc = (folderPath != null && file.folderPath.equals(folderPath, ignoreCase = true)) ||
                file.folderPath.startsWith("/Scans") ||
                file.category.equals("DOCUMENT", ignoreCase = true) ||
                file.category.equals("PDF", ignoreCase = true) ||
                file.name.endsWith(".pdf", ignoreCase = true)

            val needsSync = forceResync ||
                file.syncStatus != "SYNCED" ||
                file.telegramTargetChatId != targetChatId

            return isDoc && needsSync
        }

        // Test 1: Scan PDF in /Scans should be selected
        assertTrue(isCandidate(scanPdf, targetChatId = -100123L, folderPath = "/Scans", forceResync = false))

        // Test 2: Word document in /Documents should be selected when folderPath is null (all documents)
        assertTrue(isCandidate(wordDoc, targetChatId = -100123L, folderPath = null, forceResync = false))

        // Test 3: Photo in /Photos should NOT be selected for document sync
        assertFalse(isCandidate(photoJpg, targetChatId = -100123L, folderPath = "/Scans", forceResync = false))

        // Test 4: Already synced document should be skipped unless forceResync is true
        val alreadySynced = scanPdf.copy(syncStatus = "SYNCED", telegramTargetChatId = -100123L)
        assertFalse(isCandidate(alreadySynced, targetChatId = -100123L, folderPath = "/Scans", forceResync = false))
        assertTrue(isCandidate(alreadySynced, targetChatId = -100123L, folderPath = "/Scans", forceResync = true))
    }

    @Test
    fun formatFileSize_formatsDocumentSizesAccurately() {
        assertEquals("512.0 KB", formatFileSize(512 * 1024))
        assertEquals("1.50 MB", formatFileSize((1.5 * 1024 * 1024).toLong()))
        assertEquals("1.95 GB", formatFileSize((1.95 * 1024 * 1024 * 1024).toLong()))
    }
}
