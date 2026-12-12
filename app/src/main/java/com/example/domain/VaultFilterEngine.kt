package com.example.domain

import com.example.data.model.FileCategory
import com.example.data.model.SyncStatus
import com.example.data.model.VaultDateFilter
import com.example.data.model.VaultFile
import com.example.data.model.VaultFilterCriteria
import com.example.data.model.VaultSizeFilter
import com.example.data.model.VaultSortOrder
import com.example.data.model.VaultSyncFilter

object VaultFilterEngine {

    fun isDocumentFile(file: VaultFile): Boolean {
        if (file.fileCategory == FileCategory.PDF || file.fileCategory == FileCategory.DOCUMENT) return true
        val nameLower = file.name.lowercase()
        if (nameLower.endsWith(".pdf") ||
            nameLower.endsWith(".doc") ||
            nameLower.endsWith(".docx") ||
            nameLower.endsWith(".txt") ||
            nameLower.endsWith(".odt") ||
            nameLower.endsWith(".rtf") ||
            nameLower.endsWith(".csv") ||
            nameLower.endsWith(".xlsx") ||
            nameLower.endsWith(".pptx")) return true
        if (file.folderPath.startsWith("/Scans", ignoreCase = true) ||
            file.folderPath.startsWith("/Documents", ignoreCase = true)) return true
        val mimeLower = file.mimeType.lowercase()
        return mimeLower.contains("pdf") ||
            mimeLower.contains("document") ||
            mimeLower.contains("text/") ||
            mimeLower.contains("msword") ||
            mimeLower.contains("sheet")
    }

    fun filterAndSort(
        files: List<VaultFile>,
        criteria: VaultFilterCriteria,
        currentPath: String?,
        searchQuery: String
    ): List<VaultFile> {
        val now = System.currentTimeMillis()
        val oneDayMs = 24 * 60 * 60 * 1000L
        val oneWeekMs = 7 * oneDayMs
        val oneMonthMs = 30 * oneDayMs

        val query = searchQuery.trim()
        val queryCleanTag = query.removePrefix("#").trim()

        return files.asSequence()
            .filter { file ->
                // Scope to folder when no global search or category/tag/document filter is active
                val isGlobalScope = query.isNotBlank() ||
                    criteria.searchEntireVault ||
                    criteria.selectedCategory != null ||
                    criteria.selectedTag != null ||
                    criteria.selectedTags.isNotEmpty() ||
                    criteria.onlyDocuments

                if (!isGlobalScope && currentPath != null) {
                    file.folderPath == currentPath
                } else {
                    true
                }
            }
            .filter { file ->
                // Only documents filter
                if (criteria.onlyDocuments) {
                    isDocumentFile(file)
                } else {
                    true
                }
            }
            .filter { file ->
                // Search query matching: file name, category, snippet, and tags
                if (query.isBlank()) true
                else {
                    file.name.contains(query, ignoreCase = true) ||
                        file.category.contains(query, ignoreCase = true) ||
                        (!file.contentSnippet.isNullOrBlank() && file.contentSnippet.contains(query, ignoreCase = true)) ||
                        file.tags.any { it.contains(queryCleanTag, ignoreCase = true) }
                }
            }
            .filter { file ->
                // Category filter
                criteria.selectedCategory == null || file.fileCategory == criteria.selectedCategory
            }
            .filter { file ->
                // Single tag filter
                criteria.selectedTag == null || file.tags.any { it.equals(criteria.selectedTag, ignoreCase = true) }
            }
            .filter { file ->
                // Multi-tag filter: all selected tags must be present
                if (criteria.selectedTags.isEmpty()) true
                else {
                    criteria.selectedTags.all { targetTag ->
                        file.tags.any { it.equals(targetTag, ignoreCase = true) }
                    }
                }
            }
            .filter { file ->
                // Sync status filter
                when (criteria.syncFilter) {
                    VaultSyncFilter.ALL -> true
                    VaultSyncFilter.SYNCED -> file.fileSyncStatus == SyncStatus.SYNCED
                    VaultSyncFilter.LOCAL_ONLY -> file.fileSyncStatus == SyncStatus.LOCAL_ONLY
                    VaultSyncFilter.CLOUD_ONLY -> file.isCloudOnly
                    VaultSyncFilter.PENDING -> file.fileSyncStatus == SyncStatus.PENDING || file.fileSyncStatus == SyncStatus.ERROR
                }
            }
            .filter { file ->
                // Security filters
                if (criteria.onlySecret && !file.isSecret) false
                else if (criteria.onlyEncrypted && !file.encryptedLocal) false
                else true
            }
            .filter { file ->
                // File size range filter
                when (criteria.sizeFilter) {
                    VaultSizeFilter.ALL -> true
                    VaultSizeFilter.SMALL -> file.sizeBytes < 1024 * 1024L
                    VaultSizeFilter.MEDIUM -> file.sizeBytes in (1024 * 1024L)..(20 * 1024 * 1024L)
                    VaultSizeFilter.LARGE -> file.sizeBytes in (20 * 1024 * 1024L)..(100 * 1024 * 1024L)
                    VaultSizeFilter.VERY_LARGE -> file.sizeBytes > 100 * 1024 * 1024L
                }
            }
            .filter { file ->
                // Timestamp date filter
                val fileEpoch = file.updatedAt?.toDate()?.time ?: file.createdAt?.toDate()?.time ?: now
                val diff = now - fileEpoch
                when (criteria.dateFilter) {
                    VaultDateFilter.ALL -> true
                    VaultDateFilter.TODAY -> diff <= oneDayMs
                    VaultDateFilter.THIS_WEEK -> diff <= oneWeekMs
                    VaultDateFilter.THIS_MONTH -> diff <= oneMonthMs
                }
            }
            .sortedWith { a, b ->
                when (criteria.sortOrder) {
                    VaultSortOrder.NAME_ASC -> a.name.compareTo(b.name, ignoreCase = true)
                    VaultSortOrder.NAME_DESC -> b.name.compareTo(a.name, ignoreCase = true)
                    VaultSortOrder.DATE_DESC -> {
                        val timeA = a.updatedAt?.seconds ?: a.createdAt?.seconds ?: 0L
                        val timeB = b.updatedAt?.seconds ?: b.createdAt?.seconds ?: 0L
                        timeB.compareTo(timeA)
                    }
                    VaultSortOrder.DATE_ASC -> {
                        val timeA = a.updatedAt?.seconds ?: a.createdAt?.seconds ?: 0L
                        val timeB = b.updatedAt?.seconds ?: b.createdAt?.seconds ?: 0L
                        timeA.compareTo(timeB)
                    }
                    VaultSortOrder.SIZE_DESC -> b.sizeBytes.compareTo(a.sizeBytes)
                    VaultSortOrder.SIZE_ASC -> a.sizeBytes.compareTo(b.sizeBytes)
                }
            }
            .toList()
    }
}
