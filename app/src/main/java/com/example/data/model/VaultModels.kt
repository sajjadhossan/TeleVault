package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FileCategory(val label: String) {
    PHOTO("Photos"),
    VIDEO("Videos"),
    AUDIO("Audio"),
    PDF("PDF"),
    EXCEL("Excel"),
    DOCUMENT("Docs"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): FileCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER

        fun fromMimeAndName(mimeType: String?, fileName: String): FileCategory {
            val lowerName = fileName.lowercase()
            val lowerMime = mimeType.orEmpty().lowercase()
            return when {
                lowerMime.startsWith("image/") || lowerName.endsWith(".jpg") ||
                    lowerName.endsWith(".jpeg") || lowerName.endsWith(".png") ||
                    lowerName.endsWith(".webp") || lowerName.endsWith(".heic") ||
                    lowerName.endsWith(".bmp") -> PHOTO
                lowerMime.startsWith("video/") || lowerName.endsWith(".mp4") ||
                    lowerName.endsWith(".mkv") || lowerName.endsWith(".mov") ||
                    lowerName.endsWith(".webm") || lowerName.endsWith(".3gp") -> VIDEO
                lowerMime.startsWith("audio/") || lowerName.endsWith(".mp3") ||
                    lowerName.endsWith(".wav") || lowerName.endsWith(".m4a") ||
                    lowerName.endsWith(".ogg") || lowerName.endsWith(".aac") ||
                    lowerName.endsWith(".flac") -> AUDIO
                lowerMime == "application/pdf" || lowerName.endsWith(".pdf") -> PDF
                lowerMime.contains("spreadsheet") || lowerMime.contains("excel") ||
                    lowerName.endsWith(".xlsx") || lowerName.endsWith(".xls") ||
                    lowerName.endsWith(".csv") -> EXCEL
                lowerMime.startsWith("text/") || lowerName.endsWith(".txt") ||
                    lowerName.endsWith(".md") || lowerName.endsWith(".json") ||
                    lowerName.endsWith(".xml") || lowerName.endsWith(".doc") ||
                    lowerName.endsWith(".docx") -> DOCUMENT
                else -> OTHER
            }
        }
    }
}

enum class SyncStatus(val label: String) {
    SYNCED("Synced"),
    LOCAL_ONLY("Local"),
    PENDING("Pending"),
    ERROR("Retry");

    companion object {
        fun fromRaw(raw: String?): SyncStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LOCAL_ONLY
    }
}

enum class FolderAccent(val label: String) {
    CYAN("Cyan"),
    COBALT("Cobalt"),
    EMERALD("Emerald"),
    AMBER("Amber"),
    VIOLET("Violet"),
    CORAL("Coral");

    companion object {
        fun fromRaw(raw: String?): FolderAccent =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CYAN
    }
}

enum class ActivityAction(val label: String) {
    UPLOAD_TELEGRAM("Telegram Upload"),
    TELEGRAM_SHARE("Telegram Share"),
    CLOUD_RESTORE("Cloud Restore"),
    FREE_UP_SPACE("Free Up Space"),
    DOWNLOAD_CLOUD("Cloud Download"),
    SCAN_DEVICE("Folder Scan"),
    CONVERT_FORMAT("Format Convert"),
    DOCUMENT_SCAN("Doc Scan"),
    COMPRESS_PHOTO("Photo Optimize"),
    CLOUD_SYNC("Cloud Sync"),
    OFFLINE_PIN("Offline Vault");

    companion object {
        fun fromRaw(raw: String?): ActivityAction =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CLOUD_SYNC
    }
}

enum class ActivityStatus {
    COMPLETED, FAILED, IN_PROGRESS;

    companion object {
        fun fromRaw(raw: String?): ActivityStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: COMPLETED
    }
}

enum class ScanFilterMode(val label: String) {
    ORIGINAL("Original"),
    MAGIC_COLOR("Magic Color"),
    MAGIC_VIVID("Vivid / ID Card"),
    CRISP_BW("Crisp B&W"),
    SEAL_PROTECT_BW("Seal & Stamp Color"),
    SHADOW_CLEAR("Shadow Clear"),
    GRAYSCALE("Grayscale"),
    THERMAL_RECEIPT("Receipt / Voucher")
}

@Keep
@IgnoreExtraProperties
data class UserVaultProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Vault User",
    val telegramLinked: Boolean = false,
    val telegramPhoneMasked: String? = null,
    val telegramUsername: String? = null,
    val telegramChatId: String? = null,
    val offlineVaultLocked: Boolean = false,
    val totalSyncedFiles: Long = 0L,
    val totalSyncedBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VaultFolder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val parentPath: String = "/",
    val fullPath: String = "/",
    val folderColor: String = FolderAccent.CYAN.name,
    val itemCount: Long = 0L,
    val isSecret: Boolean = false,
    val telegramTopicId: Int? = null,
    val telegramTopicName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isHidden: Boolean get() = name.startsWith(".") || fullPath.contains("/.")
}

@Keep
@IgnoreExtraProperties
data class VaultFile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val folderPath: String = "/",
    val category: String = FileCategory.OTHER.name,
    val mimeType: String = "application/octet-stream",
    val sizeBytes: Long = 0L,
    val localUri: String? = null,
    val contentSnippet: String? = null,
    val isSecret: Boolean = false,
    val tagsCsv: String = "",
    val telegramFileId: String? = null,
    val telegramMessageId: String? = null,
    val chunkCount: Int = 1,
    val telegramTargetChatId: Long? = null,
    val telegramTopicId: Int? = null,
    val syncStatus: String = SyncStatus.LOCAL_ONLY.name,
    val offlinePinned: Boolean = false,
    val encryptedLocal: Boolean = false,
    val sha256Hash: String? = null,
    val deletedAtEpochMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val fileCategory: FileCategory get() = FileCategory.fromRaw(category)
    val fileSyncStatus: SyncStatus get() = SyncStatus.fromRaw(syncStatus)
    val isHidden: Boolean get() = name.startsWith(".") || folderPath.contains("/.")
    val localPath: String?
        get() = localUri?.let { if (it.startsWith("file://")) it.removePrefix("file://") else it }
    val tags: List<String>
        get() = if (tagsCsv.isBlank()) emptyList()
        else tagsCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val isCloudOnly: Boolean
        get() = (telegramFileId != null || telegramMessageId != null) &&
            (localUri == null || !java.io.File(localUri).exists())
    val isAvailableOffline: Boolean
        get() = localUri != null && java.io.File(localUri).exists()
}

enum class VaultSortOrder(val label: String) {
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    DATE_DESC("Newest First"),
    DATE_ASC("Oldest First"),
    SIZE_DESC("Largest First"),
    SIZE_ASC("Smallest First")
}

enum class VaultDateFilter(val label: String) {
    ALL("All Time"),
    TODAY("Today"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month")
}

enum class VaultSizeFilter(val label: String) {
    ALL("Any Size"),
    SMALL("< 1 MB"),
    MEDIUM("1 – 20 MB"),
    LARGE("20 – 100 MB"),
    VERY_LARGE("> 100 MB")
}

enum class VaultSyncFilter(val label: String) {
    ALL("All Sync"),
    SYNCED("Synced"),
    LOCAL_ONLY("Local Only"),
    CLOUD_ONLY("Cloud Only"),
    PENDING("Queued")
}

data class VaultFilterCriteria(
    val selectedCategory: FileCategory? = null,
    val selectedTag: String? = null,
    val selectedTags: Set<String> = emptySet(),
    val onlyDocuments: Boolean = false,
    val searchEntireVault: Boolean = false,
    val dateFilter: VaultDateFilter = VaultDateFilter.ALL,
    val sizeFilter: VaultSizeFilter = VaultSizeFilter.ALL,
    val syncFilter: VaultSyncFilter = VaultSyncFilter.ALL,
    val onlySecret: Boolean = false,
    val onlyEncrypted: Boolean = false,
    val sortOrder: VaultSortOrder = VaultSortOrder.DATE_DESC
) {
    val isDefault: Boolean
        get() = selectedCategory == null &&
            selectedTag == null &&
            selectedTags.isEmpty() &&
            !onlyDocuments &&
            !searchEntireVault &&
            dateFilter == VaultDateFilter.ALL &&
            sizeFilter == VaultSizeFilter.ALL &&
            syncFilter == VaultSyncFilter.ALL &&
            !onlySecret &&
            !onlyEncrypted &&
            sortOrder == VaultSortOrder.DATE_DESC

    val activeFilterCount: Int
        get() {
            var count = 0
            if (selectedCategory != null) count++
            if (selectedTag != null) count++
            if (selectedTags.isNotEmpty()) count += selectedTags.size
            if (onlyDocuments) count++
            if (searchEntireVault) count++
            if (dateFilter != VaultDateFilter.ALL) count++
            if (sizeFilter != VaultSizeFilter.ALL) count++
            if (syncFilter != VaultSyncFilter.ALL) count++
            if (onlySecret) count++
            if (onlyEncrypted) count++
            if (sortOrder != VaultSortOrder.DATE_DESC) count++
            return count
        }
}

enum class TransferType {
    UPLOAD, DOWNLOAD
}

enum class TransferState(val label: String) {
    QUEUED("Queued"),
    RUNNING("Transferring"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

data class TransferTask(
    val id: String,
    val fileId: String,
    val fileName: String,
    val transferType: TransferType,
    val state: TransferState,
    val progress: Float = 0f,
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class StorageUsageReport(
    val syncedLocalBytes: Long = 0L,
    val syncedLocalCount: Int = 0,
    val cloudOnlyBytes: Long = 0L,
    val cloudOnlyCount: Int = 0,
    val localOnlyBytes: Long = 0L,
    val localOnlyCount: Int = 0,
    val totalVaultFiles: Int = 0
) {
    val canFreeUpBytes: Long get() = syncedLocalBytes
    val totalDeviceVaultBytes: Long get() = syncedLocalBytes + localOnlyBytes
    val totalCloudVaultBytes: Long get() = syncedLocalBytes + cloudOnlyBytes
}

@Keep
@IgnoreExtraProperties
data class SyncActivity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actionType: String = ActivityAction.CLOUD_SYNC.name,
    val summary: String = "",
    val status: String = ActivityStatus.COMPLETED.name,
    val bytesProcessed: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val activityAction: ActivityAction get() = ActivityAction.fromRaw(actionType)
    val activityStatus: ActivityStatus get() = ActivityStatus.fromRaw(status)
}

data class FolderBackupProgress(
    val folderFullPath: String,
    val folderName: String,
    val totalFiles: Int,
    val backedUpFiles: Int,
    val totalBytes: Long,
    val backedUpBytes: Long,
    val isHidden: Boolean,
    val isBackingUp: Boolean = false
) {
    val progressPercent: Float
        get() = if (totalFiles == 0) 100f else (backedUpFiles.toFloat() / totalFiles.toFloat() * 100f).coerceIn(0f, 100f)
    val isFullyBackedUp: Boolean
        get() = totalFiles > 0 && backedUpFiles >= totalFiles
    val remainingFiles: Int
        get() = (totalFiles - backedUpFiles).coerceAtLeast(0)
    val remainingBytes: Long
        get() = (totalBytes - backedUpBytes).coerceAtLeast(0L)
}

data class PhoneBackupSummary(
    val totalFolders: Int = 0,
    val fullyBackedUpFolders: Int = 0,
    val totalFiles: Int = 0,
    val backedUpFiles: Int = 0,
    val totalBytes: Long = 0L,
    val backedUpBytes: Long = 0L,
    val isBackingUp: Boolean = false,
    val autoDeleteAfterBackup: Boolean = false,
    val includeHiddenFolders: Boolean = true
) {
    val progressPercent: Float
        get() = if (totalFiles == 0) 100f else (backedUpFiles.toFloat() / totalFiles.toFloat() * 100f).coerceIn(0f, 100f)
    val remainingFiles: Int
        get() = (totalFiles - backedUpFiles).coerceAtLeast(0)
    val remainingBytes: Long
        get() = (totalBytes - backedUpBytes).coerceAtLeast(0L)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

fun formatFileSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format("%.2f MB", mb)
    val gb = mb / 1024.0
    return String.format("%.2f GB", gb)
}
