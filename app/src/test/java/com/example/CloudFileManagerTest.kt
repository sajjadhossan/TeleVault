package com.example

import com.example.data.model.FileCategory
import com.example.data.model.SyncStatus
import com.example.data.model.VaultFile
import com.example.data.model.VaultFolder
import com.example.ui.screens.CloudCacheFilter
import com.example.ui.screens.CloudSortOption
import com.google.firebase.Timestamp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.Date

class CloudFileManagerTest {

    private lateinit var tempDir: File

    @Before
    fun setup() {
        tempDir = File(System.getProperty("java.io.tmpdir"), "cloud_fm_test_${System.currentTimeMillis()}").apply { mkdirs() }
    }

    @After
    fun cleanup() {
        tempDir.deleteRecursively()
    }

    private fun createVaultFile(
        id: String,
        name: String,
        category: FileCategory,
        sizeBytes: Long,
        folderPath: String = "/",
        hasLocalDiskFile: Boolean = false,
        offlinePinned: Boolean = false,
        tagsCsv: String = "",
        contentSnippet: String? = null,
        createdEpochSeconds: Long = 1000L,
        updatedEpochSeconds: Long = 1000L
    ): VaultFile {
        val diskPath = if (hasLocalDiskFile) {
            val f = File(tempDir, "$id-$name")
            f.writeText("payload $name")
            f.absolutePath
        } else null

        return VaultFile(
            id = id,
            userId = "user_cloud_tester",
            name = name,
            folderPath = folderPath,
            category = category.name,
            mimeType = if (category == FileCategory.PDF) "application/pdf" else "text/plain",
            sizeBytes = sizeBytes,
            localUri = diskPath,
            contentSnippet = contentSnippet,
            tagsCsv = tagsCsv,
            telegramFileId = "tg_doc_$id",
            telegramMessageId = "msg_$id",
            syncStatus = SyncStatus.SYNCED.name,
            offlinePinned = offlinePinned,
            createdAt = Timestamp(Date(createdEpochSeconds * 1000L)),
            updatedAt = Timestamp(Date(updatedEpochSeconds * 1000L))
        )
    }

    @Test
    fun testCloudCacheFilterMatching() {
        val offlineReady = createVaultFile("f1", "Report.pdf", FileCategory.PDF, 2048L, hasLocalDiskFile = true, offlinePinned = false)
        val cloudOnly = createVaultFile("f2", "Backup.tar", FileCategory.OTHER, 10240L, hasLocalDiskFile = false, offlinePinned = false)
        val pinnedOffline = createVaultFile("f3", "Identity.pdf", FileCategory.PDF, 1024L, hasLocalDiskFile = true, offlinePinned = true)
        val pinnedCloud = createVaultFile("f4", "RemoteArchive.zip", FileCategory.OTHER, 4096L, hasLocalDiskFile = false, offlinePinned = true)

        val files = listOf(offlineReady, cloudOnly, pinnedOffline, pinnedCloud)

        // ALL filter
        val allFiltered = files.filter { file ->
            when (CloudCacheFilter.ALL) {
                CloudCacheFilter.ALL -> true
                CloudCacheFilter.OFFLINE_ONLY -> !file.isCloudOnly
                CloudCacheFilter.CLOUD_ONLY -> file.isCloudOnly
                CloudCacheFilter.PINNED_ONLY -> file.offlinePinned
            }
        }
        assertEquals(4, allFiltered.size)

        // OFFLINE_ONLY filter
        val offlineFiltered = files.filter { file ->
            when (CloudCacheFilter.OFFLINE_ONLY) {
                CloudCacheFilter.ALL -> true
                CloudCacheFilter.OFFLINE_ONLY -> !file.isCloudOnly
                CloudCacheFilter.CLOUD_ONLY -> file.isCloudOnly
                CloudCacheFilter.PINNED_ONLY -> file.offlinePinned
            }
        }
        assertEquals(2, offlineFiltered.size)
        assertTrue(offlineFiltered.contains(offlineReady))
        assertTrue(offlineFiltered.contains(pinnedOffline))

        // CLOUD_ONLY filter
        val cloudFiltered = files.filter { file ->
            when (CloudCacheFilter.CLOUD_ONLY) {
                CloudCacheFilter.ALL -> true
                CloudCacheFilter.OFFLINE_ONLY -> !file.isCloudOnly
                CloudCacheFilter.CLOUD_ONLY -> file.isCloudOnly
                CloudCacheFilter.PINNED_ONLY -> file.offlinePinned
            }
        }
        assertEquals(2, cloudFiltered.size)
        assertTrue(cloudFiltered.contains(cloudOnly))
        assertTrue(cloudFiltered.contains(pinnedCloud))

        // PINNED_ONLY filter
        val pinnedFiltered = files.filter { file ->
            when (CloudCacheFilter.PINNED_ONLY) {
                CloudCacheFilter.ALL -> true
                CloudCacheFilter.OFFLINE_ONLY -> !file.isCloudOnly
                CloudCacheFilter.CLOUD_ONLY -> file.isCloudOnly
                CloudCacheFilter.PINNED_ONLY -> file.offlinePinned
            }
        }
        assertEquals(2, pinnedFiltered.size)
        assertTrue(pinnedFiltered.contains(pinnedOffline))
        assertTrue(pinnedFiltered.contains(pinnedCloud))
    }

    @Test
    fun testSearchAndCategoryFiltering() {
        val invoice = createVaultFile(
            "1", "Invoice_January.pdf", FileCategory.PDF, 3000L,
            tagsCsv = "finance, taxes, verified",
            contentSnippet = "Payment receipt total USD 500"
        )
        val contract = createVaultFile(
            "2", "Employment_Agreement.pdf", FileCategory.PDF, 5000L,
            tagsCsv = "legal, hr",
            contentSnippet = "Official contract terms for employee"
        )
        val photo = createVaultFile(
            "3", "Workspace.jpg", FileCategory.PHOTO, 1500L,
            tagsCsv = "office, setup"
        )

        val files = listOf(invoice, contract, photo)

        // Search by name substring
        val nameSearch = files.filter { it.name.contains("Invoice", ignoreCase = true) }
        assertEquals(1, nameSearch.size)
        assertEquals("Invoice_January.pdf", nameSearch[0].name)

        // Search by tag
        val tagSearch = files.filter { file -> file.tags.any { it.contains("taxes", ignoreCase = true) } }
        assertEquals(1, tagSearch.size)
        assertEquals("Invoice_January.pdf", tagSearch[0].name)

        // Search by content snippet
        val snippetSearch = files.filter { it.contentSnippet?.contains("Official contract", ignoreCase = true) == true }
        assertEquals(1, snippetSearch.size)
        assertEquals("Employment_Agreement.pdf", snippetSearch[0].name)

        // Category filter
        val pdfOnly = files.filter { it.fileCategory == FileCategory.PDF }
        assertEquals(2, pdfOnly.size)

        val photoOnly = files.filter { it.fileCategory == FileCategory.PHOTO }
        assertEquals(1, photoOnly.size)
        assertEquals("Workspace.jpg", photoOnly[0].name)
    }

    @Test
    fun testCloudSortOptionOrdering() {
        val f1 = createVaultFile("1", "bravo.txt", FileCategory.DOCUMENT, 1000L, updatedEpochSeconds = 100L)
        val f2 = createVaultFile("2", "alpha.txt", FileCategory.DOCUMENT, 5000L, updatedEpochSeconds = 300L)
        val f3 = createVaultFile("3", "charlie.txt", FileCategory.DOCUMENT, 2000L, updatedEpochSeconds = 200L)

        val list = listOf(f1, f2, f3)

        // NEWEST first (by updatedAt timestamp)
        val newest = list.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
        assertEquals("alpha.txt", newest[0].name)
        assertEquals("charlie.txt", newest[1].name)
        assertEquals("bravo.txt", newest[2].name)

        // OLDEST first
        val oldest = list.sortedBy { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
        assertEquals("bravo.txt", oldest[0].name)
        assertEquals("charlie.txt", oldest[1].name)
        assertEquals("alpha.txt", oldest[2].name)

        // NAME (A-Z)
        val nameAz = list.sortedBy { it.name.lowercase() }
        assertEquals("alpha.txt", nameAz[0].name)
        assertEquals("bravo.txt", nameAz[1].name)
        assertEquals("charlie.txt", nameAz[2].name)

        // SIZE descending
        val sizeDesc = list.sortedByDescending { it.sizeBytes }
        assertEquals("alpha.txt", sizeDesc[0].name)
        assertEquals("charlie.txt", sizeDesc[1].name)
        assertEquals("bravo.txt", sizeDesc[2].name)
    }

    @Test
    fun testBreadcrumbHierarchyParsing() {
        fun buildBreadcrumbs(currentPath: String): List<Pair<String, String>> {
            val segments = mutableListOf<Pair<String, String>>()
            segments.add("/" to "Vault Root")
            if (currentPath != "/") {
                val parts = currentPath.trim('/').split('/').filter { it.isNotBlank() }
                var accumulated = ""
                for (part in parts) {
                    accumulated += "/$part"
                    segments.add(accumulated to part)
                }
            }
            return segments
        }

        val rootCrumbs = buildBreadcrumbs("/")
        assertEquals(1, rootCrumbs.size)
        assertEquals("/" to "Vault Root", rootCrumbs[0])

        val subCrumbs = buildBreadcrumbs("/Documents/Work/Receipts")
        assertEquals(4, subCrumbs.size)
        assertEquals("/" to "Vault Root", subCrumbs[0])
        assertEquals("/Documents" to "Documents", subCrumbs[1])
        assertEquals("/Documents/Work" to "Work", subCrumbs[2])
        assertEquals("/Documents/Work/Receipts" to "Receipts", subCrumbs[3])
    }

    @Test
    fun testStorageUsageAndFreeableCalculation() {
        val cachedUnpinned = createVaultFile("1", "cached_temp.pdf", FileCategory.PDF, 10_000_000L, hasLocalDiskFile = true, offlinePinned = false)
        val cachedPinned = createVaultFile("2", "pinned_id.pdf", FileCategory.PDF, 2_000_000L, hasLocalDiskFile = true, offlinePinned = true)
        val cloudOnly = createVaultFile("3", "archive.iso", FileCategory.OTHER, 50_000_000L, hasLocalDiskFile = false, offlinePinned = false)

        val files = listOf(cachedUnpinned, cachedPinned, cloudOnly)

        val cachedFiles = files.filter { !it.isCloudOnly }
        val cloudOnlyFiles = files.filter { it.isCloudOnly }

        val totalCachedBytes = cachedFiles.sumOf { it.sizeBytes }
        val totalCloudBytes = cloudOnlyFiles.sumOf { it.sizeBytes }
        val totalPinnedBytes = files.filter { it.offlinePinned }.sumOf { it.sizeBytes }

        // Freeable cache: unpinned files that have a cloud copy
        val freeableBytes = files.filter { !it.isCloudOnly && !it.offlinePinned && it.telegramFileId != null }.sumOf { it.sizeBytes }

        assertEquals(12_000_000L, totalCachedBytes)
        assertEquals(50_000_000L, totalCloudBytes)
        assertEquals(2_000_000L, totalPinnedBytes)
        assertEquals(10_000_000L, freeableBytes)
    }
}
