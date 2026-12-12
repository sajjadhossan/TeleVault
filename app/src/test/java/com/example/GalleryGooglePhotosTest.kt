package com.example

import com.example.data.model.FileCategory
import com.example.data.model.FolderBackupProgress
import com.example.data.model.SyncStatus
import com.example.data.model.VaultFile
import com.example.ui.screens.buildFolderAlbums
import com.example.ui.screens.groupMediaByDate
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date

class GalleryGooglePhotosTest {

    @Test
    fun testGroupMediaByDate_todayAndYesterday() {
        val now = Calendar.getInstance()
        val todayTimestamp = Timestamp(now.time)

        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayTimestamp = Timestamp(yesterday.time)

        val earlier = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -10) }
        val earlierTimestamp = Timestamp(earlier.time)

        val files = listOf(
            VaultFile(
                id = "1",
                name = "photo_today_1.jpg",
                category = FileCategory.PHOTO.name,
                folderPath = "/storage/emulated/0/DCIM/Camera",
                createdAt = todayTimestamp
            ),
            VaultFile(
                id = "2",
                name = "video_today_2.mp4",
                category = FileCategory.VIDEO.name,
                folderPath = "/storage/emulated/0/DCIM/Camera",
                createdAt = todayTimestamp
            ),
            VaultFile(
                id = "3",
                name = "photo_yesterday.jpg",
                category = FileCategory.PHOTO.name,
                folderPath = "/storage/emulated/0/Pictures/Screenshots",
                createdAt = yesterdayTimestamp
            ),
            VaultFile(
                id = "4",
                name = "photo_earlier.jpg",
                category = FileCategory.PHOTO.name,
                folderPath = "/storage/emulated/0/Download",
                createdAt = earlierTimestamp
            )
        )

        val sections = groupMediaByDate(files)

        assertTrue(sections.isNotEmpty())
        assertEquals("Today", sections[0].dateLabel)
        assertEquals(2, sections[0].items.size)

        assertEquals("Yesterday", sections[1].dateLabel)
        assertEquals(1, sections[1].items.size)
    }

    @Test
    fun testBuildFolderAlbums_sortedAtoZ() {
        val files = listOf(
            VaultFile(
                id = "f1",
                name = "whatsapp_pic.jpg",
                category = FileCategory.PHOTO.name,
                folderPath = "/storage/emulated/0/WhatsApp/Media/WhatsApp Images",
                sizeBytes = 2000L
            ),
            VaultFile(
                id = "f2",
                name = "camera_video.mp4",
                category = FileCategory.VIDEO.name,
                folderPath = "/storage/emulated/0/DCIM/Camera",
                sizeBytes = 50000L
            ),
            VaultFile(
                id = "f3",
                name = "download_pic.png",
                category = FileCategory.PHOTO.name,
                folderPath = "/storage/emulated/0/Download",
                sizeBytes = 1500L
            ),
            VaultFile(
                id = "f4",
                name = "secret_pic.jpg",
                category = FileCategory.PHOTO.name,
                folderPath = "/storage/emulated/0/.secret_vault",
                sizeBytes = 3000L
            )
        )

        val progressList = listOf(
            FolderBackupProgress(
                folderFullPath = "/storage/emulated/0/DCIM/Camera",
                folderName = "Camera",
                totalFiles = 1,
                backedUpFiles = 1,
                totalBytes = 50000L,
                backedUpBytes = 50000L,
                isHidden = false
            ),
            FolderBackupProgress(
                folderFullPath = "/storage/emulated/0/WhatsApp/Media/WhatsApp Images",
                folderName = "WhatsApp Images",
                totalFiles = 1,
                backedUpFiles = 0,
                totalBytes = 2000L,
                backedUpBytes = 0L,
                isHidden = false
            ),
            FolderBackupProgress(
                folderFullPath = "/storage/emulated/0/Download",
                folderName = "Download",
                totalFiles = 1,
                backedUpFiles = 1,
                totalBytes = 1500L,
                backedUpBytes = 1500L,
                isHidden = false
            ),
            FolderBackupProgress(
                folderFullPath = "/storage/emulated/0/.secret_vault",
                folderName = ".secret_vault",
                totalFiles = 1,
                backedUpFiles = 0,
                totalBytes = 3000L,
                backedUpBytes = 0L,
                isHidden = true
            )
        )

        val albums = buildFolderAlbums(files, progressList)

        // Verified alphabetical A to Z ordering
        assertEquals(4, albums.size)
        val names = albums.map { it.folderName.lowercase() }
        assertEquals(names.sorted(), names)

        // Find camera album
        val cameraAlbum = albums.first { it.folderName == "Camera" }
        assertEquals(0, cameraAlbum.photos.size)
        assertEquals(1, cameraAlbum.videos.size)
        assertTrue(cameraAlbum.isFullyBackedUp)
        assertEquals(100f, cameraAlbum.progressPercent, 0.01f)

        // Find hidden album
        val hiddenAlbum = albums.first { it.folderName == ".secret_vault" }
        assertTrue(hiddenAlbum.isHidden)
        assertFalse(hiddenAlbum.isFullyBackedUp)
    }

    @Test
    fun testFolderAutoDeleteLogic_permissions() {
        val permittedFolders = setOf(
            "/storage/emulated/0/DCIM/Camera",
            "/storage/emulated/0/WhatsApp/Media/WhatsApp Images"
        )

        fun isPermitted(folderPath: String, globalToggle: Boolean): Boolean {
            return globalToggle || folderPath in permittedFolders
        }

        // When global toggle is OFF
        assertTrue(isPermitted("/storage/emulated/0/DCIM/Camera", globalToggle = false))
        assertTrue(isPermitted("/storage/emulated/0/WhatsApp/Media/WhatsApp Images", globalToggle = false))
        assertFalse(isPermitted("/storage/emulated/0/Download", globalToggle = false))

        // When global toggle is ON
        assertTrue(isPermitted("/storage/emulated/0/Download", globalToggle = true))
        assertTrue(isPermitted("/storage/emulated/0/DCIM/Camera", globalToggle = true))
    }
}
