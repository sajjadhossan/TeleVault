package com.example

import com.example.data.model.FileCategory
import com.example.data.model.SyncStatus
import com.example.data.model.VaultFile
import com.example.ui.screens.CacheTabFilter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class OfflineCacheManagerTest {

    private lateinit var testDir: File

    @Before
    fun setup() {
        testDir = File(System.getProperty("java.io.tmpdir"), "offline_cache_test_${System.currentTimeMillis()}").apply { mkdirs() }
    }

    @After
    fun cleanup() {
        testDir.deleteRecursively()
    }

    private fun createTestVaultFile(
        id: String,
        name: String,
        category: FileCategory,
        sizeBytes: Long,
        hasLocalFile: Boolean = false,
        offlinePinned: Boolean = false,
        syncStatus: SyncStatus = SyncStatus.SYNCED,
        telegramFileId: String? = "tg_test_123"
    ): VaultFile {
        val localPath = if (hasLocalFile) {
            val f = File(testDir, "$id-$name")
            f.writeText("sample content for $name")
            f.absolutePath
        } else null

        return VaultFile(
            id = id,
            userId = "user_test",
            name = name,
            folderPath = if (category == FileCategory.PDF) "/Scans" else "/Photos",
            category = category.name,
            mimeType = if (category == FileCategory.PDF) "application/pdf" else "image/jpeg",
            sizeBytes = sizeBytes,
            localUri = localPath,
            syncStatus = syncStatus.name,
            offlinePinned = offlinePinned,
            telegramFileId = telegramFileId
        )
    }

    @Test
    fun testCacheTabFilterLogic() {
        val pinnedLocal = createTestVaultFile("1", "Passport.pdf", FileCategory.PDF, 2048L, hasLocalFile = true, offlinePinned = true)
        val unpinnedLocal = createTestVaultFile("2", "Food.jpg", FileCategory.PHOTO, 1024L, hasLocalFile = true, offlinePinned = false)
        val pinnedCloud = createTestVaultFile("3", "Contract.pdf", FileCategory.PDF, 4096L, hasLocalFile = false, offlinePinned = true)
        val unpinnedCloud = createTestVaultFile("4", "Video.mp4", FileCategory.VIDEO, 8192L, hasLocalFile = false, offlinePinned = false)

        val allFiles = listOf(pinnedLocal, unpinnedLocal, pinnedCloud, unpinnedCloud)

        // 1. ALL_CACHED: Only files currently on device
        val allCached = allFiles.filter { !it.isCloudOnly }
        assertEquals(2, allCached.size)
        assertTrue(allCached.contains(pinnedLocal))
        assertTrue(allCached.contains(unpinnedLocal))

        // 2. PINNED_ONLY: Only files marked with offline priority
        val pinnedOnly = allFiles.filter { it.offlinePinned }
        assertEquals(2, pinnedOnly.size)
        assertTrue(pinnedOnly.contains(pinnedLocal))
        assertTrue(pinnedOnly.contains(pinnedCloud))

        // 3. UNPINNED: Only cached files eligible for space cleanup
        val unpinned = allFiles.filter { !it.isCloudOnly && !it.offlinePinned }
        assertEquals(1, unpinned.size)
        assertEquals(unpinnedLocal, unpinned.first())

        // 4. CLOUD_ONLY: Files on Telegram cloud without a local copy
        val cloudOnly = allFiles.filter { it.isCloudOnly }
        assertEquals(2, cloudOnly.size)
        assertTrue(cloudOnly.contains(pinnedCloud))
        assertTrue(cloudOnly.contains(unpinnedCloud))
    }

    @Test
    fun testStorageUsageBreakdownCalculations() {
        val files = listOf(
            createTestVaultFile("1", "Doc1.pdf", FileCategory.PDF, 5000L, hasLocalFile = true, offlinePinned = true),
            createTestVaultFile("2", "Doc2.pdf", FileCategory.PDF, 3000L, hasLocalFile = true, offlinePinned = false),
            createTestVaultFile("3", "Photo.jpg", FileCategory.PHOTO, 2000L, hasLocalFile = true, offlinePinned = false),
            createTestVaultFile("4", "Backup.zip", FileCategory.OTHER, 10000L, hasLocalFile = false, offlinePinned = true)
        )

        val localFiles = files.filter { !it.isCloudOnly }
        val pinnedLocalFiles = localFiles.filter { it.offlinePinned }
        val unpinnedCachedFiles = localFiles.filter { !it.offlinePinned }
        val cloudOnlyFiles = files.filter { it.isCloudOnly }

        val totalCachedBytes = localFiles.sumOf { it.sizeBytes }
        val pinnedCachedBytes = pinnedLocalFiles.sumOf { it.sizeBytes }
        val unpinnedCachedBytes = unpinnedCachedFiles.sumOf { it.sizeBytes }
        val cloudOnlyBytes = cloudOnlyFiles.sumOf { it.sizeBytes }

        assertEquals(10000L, totalCachedBytes)
        assertEquals(5000L, pinnedCachedBytes)
        assertEquals(5000L, unpinnedCachedBytes)
        assertEquals(10000L, cloudOnlyBytes)

        assertEquals(3, localFiles.size)
        assertEquals(1, pinnedLocalFiles.size)
        assertEquals(2, unpinnedCachedFiles.size)
        assertEquals(1, cloudOnlyFiles.size)
    }

    @Test
    fun testPrioritizeAllDocumentsSelection() {
        val pdf1 = createTestVaultFile("1", "Invoice.pdf", FileCategory.PDF, 1000L, hasLocalFile = true, offlinePinned = false)
        val doc2 = createTestVaultFile("2", "Notes.docx", FileCategory.DOCUMENT, 1500L, hasLocalFile = true, offlinePinned = false)
        val photo3 = createTestVaultFile("3", "Sunset.jpg", FileCategory.PHOTO, 2000L, hasLocalFile = true, offlinePinned = false)

        val allFiles = listOf(pdf1, doc2, photo3)

        // Rule used by onPrioritizeAllDocuments in OfflineCacheManagerScreen
        val docsToPrioritize = allFiles.filter {
            it.fileCategory == FileCategory.PDF ||
                it.fileCategory == FileCategory.DOCUMENT ||
                it.folderPath.startsWith("/Scans")
        }

        assertEquals(2, docsToPrioritize.size)
        assertTrue(docsToPrioritize.contains(pdf1))
        assertTrue(docsToPrioritize.contains(doc2))
        assertFalse(docsToPrioritize.contains(photo3))
    }

    @Test
    fun testPinnedCloudDownloadDetection() {
        val pinnedLocal = createTestVaultFile("1", "A.pdf", FileCategory.PDF, 1000L, hasLocalFile = true, offlinePinned = true)
        val pinnedCloud = createTestVaultFile("2", "B.pdf", FileCategory.PDF, 2000L, hasLocalFile = false, offlinePinned = true)
        val unpinnedCloud = createTestVaultFile("3", "C.jpg", FileCategory.PHOTO, 3000L, hasLocalFile = false, offlinePinned = false)

        val files = listOf(pinnedLocal, pinnedCloud, unpinnedCloud)

        // Needs download when it is pinned for offline availability but not currently cached
        val needDownload = files.filter { it.offlinePinned && it.isCloudOnly }

        assertEquals(1, needDownload.size)
        assertEquals("2", needDownload.first().id)
    }

    @Test
    fun testCacheEvictionCandidateSelectionPreservesPinnedFiles() {
        val pinnedLocal = createTestVaultFile("1", "KeepSafe.pdf", FileCategory.PDF, 5000L, hasLocalFile = true, offlinePinned = true)
        val unpinnedLocal = createTestVaultFile("2", "CacheMe.jpg", FileCategory.PHOTO, 2500L, hasLocalFile = true, offlinePinned = false)
        val unpinnedUnsynced = createTestVaultFile("3", "LocalOnly.txt", FileCategory.DOCUMENT, 1000L, hasLocalFile = true, offlinePinned = false, syncStatus = SyncStatus.LOCAL_ONLY, telegramFileId = null)

        val files = listOf(pinnedLocal, unpinnedLocal, unpinnedUnsynced)

        // Eviction candidate algorithm:
        // preservePinned = true: excludes offlinePinned
        // requires isSynced or hasCloudRef so data is never lost from Telegram
        // requires hasLocal copy
        val candidates = files.filter { file ->
            val matchesPinned = !file.offlinePinned
            val isSafeInCloud = file.syncStatus == SyncStatus.SYNCED.name || !file.telegramFileId.isNullOrBlank()
            val hasLocal = !file.isCloudOnly
            matchesPinned && isSafeInCloud && hasLocal
        }

        assertEquals(1, candidates.size)
        assertEquals("2", candidates.first().id)
        assertFalse("Pinned file must never be an eviction candidate", candidates.contains(pinnedLocal))
        assertFalse("Unsynced local-only file must never be evicted before backup", candidates.contains(unpinnedUnsynced))
    }

    @Test
    fun testCategorySpecificCacheEviction() {
        val photo1 = createTestVaultFile("1", "P1.jpg", FileCategory.PHOTO, 1000L, hasLocalFile = true, offlinePinned = false)
        val photo2Pinned = createTestVaultFile("2", "P2.jpg", FileCategory.PHOTO, 1000L, hasLocalFile = true, offlinePinned = true)
        val pdf3 = createTestVaultFile("3", "D1.pdf", FileCategory.PDF, 2000L, hasLocalFile = true, offlinePinned = false)

        val files = listOf(photo1, photo2Pinned, pdf3)
        val targetCategory = FileCategory.PHOTO

        val candidates = files.filter { file ->
            val matchesCategory = file.fileCategory == targetCategory
            val matchesPinned = !file.offlinePinned
            val hasLocal = !file.isCloudOnly
            matchesCategory && matchesPinned && hasLocal
        }

        assertEquals(1, candidates.size)
        assertEquals("1", candidates.first().id)
        assertFalse("Pinned photos must be protected", candidates.contains(photo2Pinned))
        assertFalse("PDFs must not be touched when clearing Photos", candidates.contains(pdf3))
    }
}
