package com.example.domain

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.local.OfflineCryptoManager
import com.example.data.model.FileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ScannedFileCandidate(
    val name: String,
    val folderPath: String,
    val mimeType: String,
    val category: FileCategory,
    val sizeBytes: Long,
    val localFile: File,
    val sha256Hash: String,
    val initialTags: List<String> = emptyList()
)

data class ScannedFolderCandidate(
    val name: String,
    val parentPath: String,
    val fullPath: String
)

data class ScanBatchResult(
    val folders: List<ScannedFolderCandidate>,
    val files: List<ScannedFileCandidate>
)

class FileScannerEngine(
    private val context: Context,
    private val cryptoManager: OfflineCryptoManager
) {
    val vaultRootDir: File by lazy {
        File(context.applicationContext.filesDir, "televault").apply { mkdirs() }
    }

    fun ensureDefaultDirectories(): List<ScannedFolderCandidate> {
        val defaults = listOf("Documents", "Photos", "Videos", "Audio", "Scans", "Converted")
        return defaults.map { name ->
            resolveSafeVaultFile("/$name").mkdirs()
            ScannedFolderCandidate(name = name, parentPath = "/", fullPath = "/$name")
        }
    }

    /**
     * Resolves a virtual vault path safely inside vaultRootDir (prevents path traversal).
     */
    fun resolveSafeVaultFile(virtualPath: String): File {
        val cleaned = virtualPath
            .replace("\\", "/")
            .split("/")
            .filter { it.isNotBlank() && it != "." && it != ".." }
            .joinToString(File.separator)
        val candidate = if (cleaned.isEmpty()) vaultRootDir else File(vaultRootDir, cleaned)
        val canonicalRoot = vaultRootDir.canonicalPath
        val canonicalTarget = candidate.canonicalPath
        require(canonicalTarget == canonicalRoot || canonicalTarget.startsWith(canonicalRoot + File.separator)) {
            "Unsafe path outside TeleVault root"
        }
        return candidate
    }

    /**
     * Complete Device Scanner: Discovers all photos, videos, audio tracks, documents,
     * and downloads across the entire phone and all nested subfolders!
     */
    suspend fun scanDeviceMediaAndStorage(includeHidden: Boolean = true): ScanBatchResult = withContext(Dispatchers.IO) {
        val folders = linkedMapOf<String, ScannedFolderCandidate>()
        val files = mutableListOf<ScannedFileCandidate>()
        val seenFilePaths = hashSetOf<String>()

        // 1. Ensure standard default folders
        ensureDefaultDirectories().forEach { folders[it.fullPath] = it }

        // 2. Query MediaStore for Images, Videos, Audio, and Files across device
        queryMediaStore(folders, files, seenFilePaths, includeHidden)

        // 3. Recursively scan public storage roots (DCIM, Pictures, Download, Documents, WhatsApp, Telegram, etc.)
        scanPublicStorageDirectories(folders, files, seenFilePaths, includeHidden)

        // 4. Scan internal managed vault directory
        val internalBatch = scanManagedVault(includeHidden)
        internalBatch.folders.forEach { folders[it.fullPath] = it }
        internalBatch.files.forEach {
            if (seenFilePaths.add(it.localFile.absolutePath)) {
                files.add(it)
            }
        }

        ScanBatchResult(folders = folders.values.toList(), files = files)
    }

    private fun queryMediaStore(
        folders: MutableMap<String, ScannedFolderCandidate>,
        files: MutableList<ScannedFileCandidate>,
        seenFilePaths: MutableSet<String>,
        includeHidden: Boolean
    ) {
        val resolver = context.applicationContext.contentResolver

        val queries = listOf(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI to FileCategory.PHOTO,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI to FileCategory.VIDEO,
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to FileCategory.AUDIO
        )

        for ((contentUri, defaultCategory) in queries) {
            runCatching {
                val projection = arrayOf(
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.DATA,
                    MediaStore.MediaColumns.SIZE,
                    MediaStore.MediaColumns.MIME_TYPE
                )
                resolver.query(contentUri, projection, null, null, null)?.use { cursor ->
                    val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                    val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)

                    while (cursor.moveToNext()) {
                        val path = if (dataIdx >= 0) cursor.getString(dataIdx) else null
                        if (path.isNullOrBlank()) continue
                        val file = File(path)
                        if (!file.exists() || !file.isFile || file.length() <= 0L) continue
                        if (!includeHidden && (file.name.startsWith(".") || path.contains("/."))) continue
                        if (!seenFilePaths.add(file.absolutePath)) continue

                        val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)?.ifBlank { file.name } ?: file.name
                        val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null) ?: guessMimeType(name)
                        val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx).coerceAtLeast(file.length()) else file.length()

                        val parentFile = file.parentFile ?: continue
                        val parentVirtualPath = normalizeDevicePath(parentFile.absolutePath)

                        ensureFolderHierarchy(parentFile, folders)

                        val cat = if (defaultCategory != FileCategory.OTHER) defaultCategory else FileCategory.fromMimeAndName(mime, name)
                        files.add(
                            ScannedFileCandidate(
                                name = name,
                                folderPath = parentVirtualPath,
                                mimeType = mime,
                                category = cat,
                                sizeBytes = size,
                                localFile = file,
                                sha256Hash = computeFastSignature(file)
                            )
                        )
                    }
                }
            }
        }
    }

    private fun scanPublicStorageDirectories(
        folders: MutableMap<String, ScannedFolderCandidate>,
        files: MutableList<ScannedFileCandidate>,
        seenFilePaths: MutableSet<String>,
        includeHidden: Boolean
    ) {
        val storageRoots = listOfNotNull(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
            File("/storage/emulated/0/Download"),
            File("/storage/emulated/0/Documents"),
            File("/storage/emulated/0/WhatsApp"),
            File("/storage/emulated/0/Telegram"),
            File("/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media")
        ).distinctBy { it.absolutePath }

        fun walkDirectory(dir: File, depth: Int = 0) {
            if (depth > 8 || !dir.exists() || !dir.canRead()) return
            ensureFolderHierarchy(dir, folders)

            val children = dir.listFiles() ?: return
            val dirVirtual = normalizeDevicePath(dir.absolutePath)

            for (child in children) {
                if (!includeHidden && child.name.startsWith(".")) continue
                if (child.isDirectory) {
                    walkDirectory(child, depth + 1)
                } else if (child.isFile && child.length() > 0L) {
                    if (seenFilePaths.add(child.absolutePath)) {
                        val mime = guessMimeType(child.name)
                        files.add(
                            ScannedFileCandidate(
                                name = child.name,
                                folderPath = dirVirtual,
                                mimeType = mime,
                                category = FileCategory.fromMimeAndName(mime, child.name),
                                sizeBytes = child.length(),
                                localFile = child,
                                sha256Hash = computeFastSignature(child)
                            )
                        )
                    }
                }
            }
        }

        for (root in storageRoots) {
            walkDirectory(root, 0)
        }
    }

    private fun ensureFolderHierarchy(dir: File, folders: MutableMap<String, ScannedFolderCandidate>) {
        val virtualPath = normalizeDevicePath(dir.absolutePath)
        if (folders.containsKey(virtualPath) || virtualPath == "/") return

        val parentDir = dir.parentFile
        val parentVirtual = if (parentDir != null) normalizeDevicePath(parentDir.absolutePath) else "/"
        if (parentDir != null && parentVirtual != "/") {
            ensureFolderHierarchy(parentDir, folders)
        }

        folders[virtualPath] = ScannedFolderCandidate(
            name = dir.name.ifBlank { "Folder" },
            parentPath = parentVirtual,
            fullPath = virtualPath
        )
    }

    fun normalizeDevicePath(rawPath: String): String {
        val prefix = "/storage/emulated/0"
        val relative = if (rawPath.startsWith(prefix)) {
            rawPath.removePrefix(prefix)
        } else {
            rawPath
        }
        return normalizeFolderPath(relative)
    }

    private fun computeFastSignature(file: File): String {
        return if (file.length() > 2 * 1024 * 1024) {
            "${file.length()}_${file.lastModified()}"
        } else {
            cryptoManager.computeSha256(file)
        }
    }

    /**
     * Automatically scans the local managed TeleVault folder hierarchy recursively.
     */
    suspend fun scanManagedVault(includeHidden: Boolean = true): ScanBatchResult = withContext(Dispatchers.IO) {
        val defaultFolders = ensureDefaultDirectories().toMutableList()
        val folders = linkedMapOf<String, ScannedFolderCandidate>()
        defaultFolders.forEach { folders[it.fullPath] = it }
        val files = mutableListOf<ScannedFileCandidate>()

        fun walk(dir: File, currentVirtualPath: String) {
            val children = dir.listFiles() ?: return
            for (child in children) {
                if (child.name.endsWith(".enc")) continue
                if (!includeHidden && child.name.startsWith(".")) continue
                if (child.isDirectory) {
                    val childPath = normalizeFolderPath("$currentVirtualPath/${child.name}")
                    folders[childPath] = ScannedFolderCandidate(
                        name = child.name,
                        parentPath = currentVirtualPath,
                        fullPath = childPath
                    )
                    walk(child, childPath)
                } else if (child.isFile) {
                    val mime = guessMimeType(child.name)
                    files.add(
                        ScannedFileCandidate(
                            name = child.name,
                            folderPath = currentVirtualPath,
                            mimeType = mime,
                            category = FileCategory.fromMimeAndName(mime, child.name),
                            sizeBytes = child.length(),
                            localFile = child,
                            sha256Hash = computeFastSignature(child)
                        )
                    )
                }
            }
        }

        walk(vaultRootDir, "/")
        ScanBatchResult(folders = folders.values.toList(), files = files)
    }

    /**
     * Play-policy-compliant recursive folder scanner using Storage Access Framework (OpenDocumentTree).
     * Discovers all subdirectories (including hidden folders) and copies them into the vault.
     */
    suspend fun scanSafDocumentTree(
        treeUri: Uri,
        maxFiles: Int = 1000,
        maxDepth: Int = 8,
        includeHidden: Boolean = true
    ): ScanBatchResult =
        withContext(Dispatchers.IO) {
            val resolver = context.applicationContext.contentResolver
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootFolderName = rootDocId.substringAfterLast(':').substringAfterLast('/').ifBlank { "Scanned" }
            val baseVirtual = normalizeFolderPath("/$rootFolderName")
            val folders = mutableListOf(
                ScannedFolderCandidate(
                    name = rootFolderName,
                    parentPath = "/",
                    fullPath = baseVirtual
                )
            )
            val files = mutableListOf<ScannedFileCandidate>()

            fun traverse(parentDocId: String, currentVirtualPath: String, depth: Int) {
                if (depth > maxDepth || files.size >= maxFiles) return
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                )
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

                    while (cursor.moveToNext() && files.size < maxFiles) {
                        val childId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                        val displayName = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)
                            ?.takeIf { it.isNotBlank() } ?: continue
                        if (!includeHidden && displayName.startsWith(".")) continue
                        val mimeType = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null)
                            ?: guessMimeType(displayName)

                        if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                            val subPath = normalizeFolderPath("$currentVirtualPath/$displayName")
                            folders.add(
                                ScannedFolderCandidate(
                                    name = displayName,
                                    parentPath = currentVirtualPath,
                                    fullPath = subPath
                                )
                            )
                            resolveSafeVaultFile(subPath).mkdirs()
                            traverse(childId, subPath, depth + 1)
                        } else {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                            val copied = copyUriToVaultFolder(docUri, displayName, mimeType, currentVirtualPath)
                            if (copied != null) files.add(copied)
                        }
                    }
                }
            }

            resolveSafeVaultFile(baseVirtual).mkdirs()
            traverse(rootDocId, baseVirtual, 0)
            ScanBatchResult(folders = folders, files = files)
        }

    /**
     * Zero-permission import from Android Photo Picker or SAF OpenMultipleDocuments.
     */
    suspend fun importContentUris(uris: List<Uri>, targetFolderPath: String): List<ScannedFileCandidate> =
        withContext(Dispatchers.IO) {
            val resolver = context.applicationContext.contentResolver
            val imported = mutableListOf<ScannedFileCandidate>()
            for (uri in uris) {
                val mime = resolver.getType(uri) ?: "application/octet-stream"
                val rawName = queryDisplayName(uri) ?: "imported_${System.currentTimeMillis()}.${extFromMime(mime)}"
                val autoFolder = if (targetFolderPath == "/") {
                    when (FileCategory.fromMimeAndName(mime, rawName)) {
                        FileCategory.PHOTO -> "/Photos"
                        FileCategory.VIDEO -> "/Videos"
                        FileCategory.AUDIO -> "/Audio"
                        FileCategory.PDF, FileCategory.EXCEL, FileCategory.DOCUMENT -> "/Documents"
                        FileCategory.OTHER -> "/Documents"
                    }
                } else {
                    targetFolderPath
                }
                val item = copyUriToVaultFolder(uri, rawName, mime, autoFolder)
                if (item != null) imported.add(item)
            }
            imported
        }

    private fun copyUriToVaultFolder(
        uri: Uri,
        rawName: String,
        mimeType: String,
        folderPath: String
    ): ScannedFileCandidate? {
        return try {
            val safeName = sanitizeFileName(rawName)
            val targetDir = resolveSafeVaultFile(folderPath).apply { mkdirs() }
            val destFile = resolveUniqueFile(targetDir, safeName)

            context.applicationContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            val category = FileCategory.fromMimeAndName(mimeType, destFile.name)
            ScannedFileCandidate(
                name = destFile.name,
                folderPath = normalizeFolderPath(folderPath),
                mimeType = mimeType.ifBlank { guessMimeType(destFile.name) },
                category = category,
                sizeBytes = destFile.length(),
                localFile = destFile,
                sha256Hash = cryptoManager.computeSha256(destFile)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.applicationContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveUniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val base = fileName.substringBeforeLast('.', fileName)
        val ext = fileName.substringAfterLast('.', "")
        var counter = 1
        while (candidate.exists() && counter < 999) {
            val suffix = if (ext.isEmpty()) "${base}_$counter" else "${base}_$counter.$ext"
            candidate = File(dir, suffix)
            counter++
        }
        return candidate
    }

    fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
            .trim()
            .take(180)
            .ifBlank { "file_${System.currentTimeMillis()}" }
    }

    fun normalizeFolderPath(raw: String): String {
        val parts = raw.replace("\\", "/").split("/").filter { it.isNotBlank() && it != "." && it != ".." }
        return if (parts.isEmpty()) "/" else "/" + parts.joinToString("/")
    }

    private fun guessMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "m4a" -> "audio/mp4"
            "pdf" -> "application/pdf"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "xls" -> "application/vnd.ms-excel"
            "csv" -> "text/csv"
            "txt", "md" -> "text/plain"
            "json" -> "application/json"
            else -> "application/octet-stream"
        }
    }

    private fun extFromMime(mime: String): String {
        return when {
            mime.contains("jpeg") -> "jpg"
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("mp4") && mime.startsWith("video") -> "mp4"
            mime.contains("mpeg") && mime.startsWith("audio") -> "mp3"
            mime.contains("pdf") -> "pdf"
            mime.contains("spreadsheet") -> "xlsx"
            mime.contains("csv") -> "csv"
            else -> "bin"
        }
    }
}
