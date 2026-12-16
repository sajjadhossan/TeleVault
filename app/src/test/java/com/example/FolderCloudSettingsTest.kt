package com.example

import com.example.data.model.FileCategory
import com.example.data.model.SyncStatus
import com.example.data.model.VaultFile
import com.example.data.model.VaultFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderCloudSettingsTest {

    @Test
    fun testFolderAutoBackupDetermination() {
        val autoBackupFolders = setOf("/Scans", "/DCIM/Camera", "/Documents/Receipts")
        val globalAutoBackup = true

        fun isFolderAutoBackup(path: String): Boolean {
            return path in autoBackupFolders || (autoBackupFolders.isEmpty() && globalAutoBackup)
        }

        assertTrue(isFolderAutoBackup("/Scans"))
        assertTrue(isFolderAutoBackup("/DCIM/Camera"))
        assertTrue(isFolderAutoBackup("/Documents/Receipts"))
        assertFalse(isFolderAutoBackup("/Downloads"))
        assertFalse(isFolderAutoBackup("/Music"))

        // When custom folder set is empty, fallback to global
        val emptyFolderSet = emptySet<String>()
        fun isFolderAutoBackupFallback(path: String, global: Boolean): Boolean {
            return path in emptyFolderSet || (emptyFolderSet.isEmpty() && global)
        }
        assertTrue(isFolderAutoBackupFallback("/Downloads", global = true))
        assertFalse(isFolderAutoBackupFallback("/Downloads", global = false))
    }

    @Test
    fun testFolderAutoDeleteDetermination() {
        val permittedFolders = setOf("/Scans", "/TempPhotos")
        var globalAutoDelete = false

        fun isFolderAutoDelete(path: String): Boolean {
            return globalAutoDelete || path in permittedFolders
        }

        assertTrue(isFolderAutoDelete("/Scans"))
        assertTrue(isFolderAutoDelete("/TempPhotos"))
        assertFalse(isFolderAutoDelete("/Documents/Passports"))

        // When global auto-delete is enabled, all folders permit deletion
        globalAutoDelete = true
        assertTrue(isFolderAutoDelete("/Documents/Passports"))
        assertTrue(isFolderAutoDelete("/AnyFolder"))
    }

    @Test
    fun testFolderFilesFreeSpaceCandidates() {
        val f1 = VaultFile(
            id = "1",
            name = "scan1.pdf",
            folderPath = "/Scans",
            syncStatus = SyncStatus.SYNCED.name,
            telegramFileId = "tg_1",
            localUri = "/data/vault/scan1.pdf"
        )
        val f2 = VaultFile(
            id = "2",
            name = "scan2.pdf",
            folderPath = "/Scans",
            syncStatus = SyncStatus.LOCAL_ONLY.name,
            telegramFileId = null,
            localUri = "/data/vault/scan2.pdf"
        )
        val f3 = VaultFile(
            id = "3",
            name = "doc1.txt",
            folderPath = "/Documents",
            syncStatus = SyncStatus.SYNCED.name,
            telegramFileId = "tg_3",
            localUri = "/data/vault/doc1.txt"
        )

        val allFiles = listOf(f1, f2, f3)

        // Filter for /Scans files that are backed up and can be safely deleted to free space
        val freeSpaceCandidates = allFiles.filter {
            (it.folderPath == "/Scans" || it.folderPath.startsWith("/Scans/")) &&
            (it.fileSyncStatus == SyncStatus.SYNCED || !it.telegramFileId.isNullOrBlank())
        }

        assertEquals(1, freeSpaceCandidates.size)
        assertEquals("scan1.pdf", freeSpaceCandidates[0].name)
    }
}
