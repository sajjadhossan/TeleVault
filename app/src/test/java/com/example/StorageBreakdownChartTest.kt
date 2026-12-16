package com.example

import com.example.data.model.FileCategory
import com.example.data.model.SyncStatus
import com.example.data.model.VaultFile
import com.example.ui.components.computeStorageBreakdown
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class StorageBreakdownChartTest {

    private lateinit var tempDir: File

    @Before
    fun setup() {
        tempDir = File(System.getProperty("java.io.tmpdir"), "storage_chart_test_${System.currentTimeMillis()}").apply { mkdirs() }
    }

    @After
    fun cleanup() {
        tempDir.deleteRecursively()
    }

    private fun createFile(
        id: String,
        name: String,
        category: FileCategory,
        sizeBytes: Long,
        hasTelegramCloudCopy: Boolean = true,
        isCloudOnly: Boolean = false
    ): VaultFile {
        val diskPath = if (!isCloudOnly) {
            val f = File(tempDir, "$id-$name")
            f.writeText("test file payload")
            f.absolutePath
        } else null

        return VaultFile(
            id = id,
            userId = "user_chart_test",
            name = name,
            category = category.name,
            sizeBytes = sizeBytes,
            localUri = diskPath,
            telegramFileId = if (hasTelegramCloudCopy) "tg_file_$id" else null,
            syncStatus = if (hasTelegramCloudCopy) SyncStatus.SYNCED.name else SyncStatus.LOCAL_ONLY.name
        )
    }

    @Test
    fun testEmptyFilesStorageBreakdown() {
        val summary = computeStorageBreakdown(emptyList())
        assertEquals(0L, summary.totalBytes)
        assertEquals(0, summary.totalFiles)
        assertTrue(summary.slices.isEmpty())
        assertNull(summary.largestCategory)
    }

    @Test
    fun testCloudOnlyScopeBreakdown() {
        val photoCloud = createFile("1", "Sunset.jpg", FileCategory.PHOTO, 50_000_000L, hasTelegramCloudCopy = true, isCloudOnly = true)
        val docCloud = createFile("2", "Contract.docx", FileCategory.DOCUMENT, 10_000_000L, hasTelegramCloudCopy = true, isCloudOnly = false)
        val videoCloud = createFile("3", "Tutorial.mp4", FileCategory.VIDEO, 100_000_000L, hasTelegramCloudCopy = true, isCloudOnly = true)
        val localPhoto = createFile("4", "PrivateLocal.png", FileCategory.PHOTO, 30_000_000L, hasTelegramCloudCopy = false, isCloudOnly = false)

        val allFiles = listOf(photoCloud, docCloud, videoCloud, localPhoto)

        // When cloudOnlyScope is true, localPhoto (without telegramFileId) must be omitted
        val cloudSummary = computeStorageBreakdown(allFiles, cloudOnlyScope = true)

        assertEquals(160_000_000L, cloudSummary.totalBytes)
        assertEquals(3, cloudSummary.totalFiles)
        assertEquals(3, cloudSummary.slices.size)

        // Largest category should be VIDEO (100MB / 160MB = 62.5%)
        assertNotNull(cloudSummary.largestCategory)
        assertEquals(FileCategory.VIDEO, cloudSummary.largestCategory?.category)
        assertEquals(100_000_000L, cloudSummary.largestCategory?.totalBytes)
        assertEquals(62.5f, cloudSummary.largestCategory?.percentageOfTotal ?: 0f, 0.1f)

        // Second largest should be PHOTO (50MB / 160MB = 31.25%)
        val photoSlice = cloudSummary.slices.first { it.category == FileCategory.PHOTO }
        assertEquals(50_000_000L, photoSlice.totalBytes)
        assertEquals(31.25f, photoSlice.percentageOfTotal, 0.1f)

        // Third should be DOCUMENT (10MB / 160MB = 6.25%)
        val docSlice = cloudSummary.slices.first { it.category == FileCategory.DOCUMENT }
        assertEquals(10_000_000L, docSlice.totalBytes)
        assertEquals(6.25f, docSlice.percentageOfTotal, 0.1f)

        // Cloud-only vs offline cached bytes breakdown
        assertEquals(150_000_000L, cloudSummary.cloudOnlyBytes) // photo (50M) + video (100M)
        assertEquals(10_000_000L, cloudSummary.offlineCachedBytes) // doc (10M)
    }

    @Test
    fun testAllVaultScopeBreakdown() {
        val pdf = createFile("1", "Invoice.pdf", FileCategory.PDF, 20_000_000L, hasTelegramCloudCopy = true)
        val audio = createFile("2", "Podcast.mp3", FileCategory.AUDIO, 40_000_000L, hasTelegramCloudCopy = false)
        val excel = createFile("3", "Budget.xlsx", FileCategory.EXCEL, 10_000_000L, hasTelegramCloudCopy = false)

        val files = listOf(pdf, audio, excel)
        val summary = computeStorageBreakdown(files, cloudOnlyScope = false)

        assertEquals(70_000_000L, summary.totalBytes)
        assertEquals(3, summary.totalFiles)
        assertEquals(3, summary.slices.size)

        // Largest is Audio (40M / 70M = ~57.14%)
        assertEquals(FileCategory.AUDIO, summary.slices[0].category)
        assertEquals(40_000_000L, summary.slices[0].totalBytes)

        // Second is PDF (20M / 70M = ~28.57%)
        assertEquals(FileCategory.PDF, summary.slices[1].category)

        // Third is Excel (10M / 70M = ~14.29%)
        assertEquals(FileCategory.EXCEL, summary.slices[2].category)

        // Sum of percentages should equal 100%
        val totalPercentage = summary.slices.sumOf { it.percentageOfTotal.toDouble() }
        assertEquals(100.0, totalPercentage, 0.1)
    }
}
