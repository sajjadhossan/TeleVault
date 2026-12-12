package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OfflineCryptoManager
import com.example.data.local.RoomLocalVaultDataSource
import com.example.data.local.VaultDatabase
import com.example.data.local.VaultDestinationMode
import com.example.data.local.VaultPreferences
import com.example.data.model.FileCategory
import com.example.data.model.FolderAccent
import com.example.data.model.SyncStatus
import com.example.data.model.VaultDateFilter
import com.example.data.model.VaultFilterCriteria
import com.example.data.model.VaultSizeFilter
import com.example.data.model.VaultSortOrder
import com.example.data.model.VaultSyncFilter
import com.example.data.repository.VaultRepository
import com.example.data.telegram.CloudStreamProgress
import com.example.data.telegram.TdConnectionState
import com.example.data.telegram.TelegramAccountInfo
import com.example.data.telegram.TelegramChatTarget
import com.example.data.telegram.TelegramFileSyncClient
import com.example.data.telegram.TelegramForumTopicInfo
import com.example.data.telegram.TelegramRemoteDocument
import com.example.data.telegram.TelegramUploadResult
import com.example.data.telegram.TelegramVaultGroupInfo
import com.example.domain.FileChunkingEngine
import com.example.domain.FileScannerEngine
import com.example.domain.ScannedFileCandidate
import com.example.domain.VaultFilterEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

private class FakeTelegramFileSyncClient(
    private val storageDir: File
) : TelegramFileSyncClient {
    override val connectionState = MutableStateFlow(TdConnectionState.READY)
    override val uploadProgressByPath = MutableStateFlow<Map<String, Float>>(emptyMap())

    var shouldFailUpload: Boolean = false
    var uploadCallCount: Int = 0
    val uploadedTargetChatIds = mutableListOf<Long?>()
    val uploadedTopicIds = mutableListOf<Int?>()
    val uploadedCaptions = mutableListOf<String>()
    val restoredFiles = mutableMapOf<String, File>()
    val privateGroupChatId = -1009988776655L

    private var nextTopicId = 10
    val forumTopics = mutableListOf<TelegramForumTopicInfo>()
    val storedCloudMessages = mutableListOf<TelegramRemoteDocument>()
    val forwardedRecords = mutableListOf<Triple<Long, Long, List<Long>>>()
    val shareableChats = mutableListOf(
        TelegramChatTarget(chatId = 5001L, title = "Project Team", typeLabel = "Supergroup"),
        TelegramChatTarget(chatId = 5002L, title = "Design Channel", typeLabel = "Channel", isChannel = true)
    )

    override suspend fun ensurePrivateVaultGroup(
        groupTitle: String,
        cachedChatId: Long?
    ): Result<TelegramVaultGroupInfo> {
        return Result.success(
            TelegramVaultGroupInfo(
                chatId = cachedChatId ?: privateGroupChatId,
                title = groupTitle,
                isPrivateGroup = true,
                isForumEnabled = true
            )
        )
    }

    override suspend fun ensureFolderForumTopic(
        chatId: Long,
        topicName: String,
        cachedTopicId: Int?
    ): Result<TelegramForumTopicInfo> {
        if (cachedTopicId != null) {
            forumTopics.firstOrNull { it.chatId == chatId && it.forumTopicId == cachedTopicId }?.let {
                return Result.success(it)
            }
        }
        forumTopics.firstOrNull { it.chatId == chatId && it.name.equals(topicName, ignoreCase = true) }?.let {
            return Result.success(it)
        }
        val created = TelegramForumTopicInfo(chatId = chatId, forumTopicId = nextTopicId++, name = topicName)
        forumTopics += created
        return Result.success(created)
    }

    override suspend fun listForumTopics(chatId: Long): Result<List<TelegramForumTopicInfo>> =
        Result.success(forumTopics.filter { it.chatId == chatId })

    override suspend fun uploadFileToVault(
        file: File,
        fileCaption: String,
        targetChatId: Long?,
        forumTopicId: Int?
    ): Result<TelegramUploadResult> {
        uploadCallCount++
        uploadedTargetChatIds += targetChatId
        uploadedTopicIds += forumTopicId
        uploadedCaptions += fileCaption
        if (shouldFailUpload) {
            return Result.failure(IllegalStateException("Simulated network timeout"))
        }
        val remoteId = "remote_file_$uploadCallCount"
        val messageId = 1000L + uploadCallCount
        val remoteCopy = File(storageDir, "remote_$remoteId.bin")
        file.copyTo(remoteCopy, overwrite = true)
        restoredFiles[remoteId] = remoteCopy

        storedCloudMessages += TelegramRemoteDocument(
            messageId = messageId,
            chatId = targetChatId ?: privateGroupChatId,
            forumTopicId = forumTopicId,
            remoteFileId = remoteId,
            fileName = file.name,
            mimeType = "application/octet-stream",
            sizeBytes = file.length(),
            caption = fileCaption,
            dateEpochSec = (System.currentTimeMillis() / 1000L).toInt() + uploadCallCount
        )

        return Result.success(
            TelegramUploadResult(
                telegramFileId = remoteId,
                telegramMessageId = messageId.toString(),
                detail = "Uploaded ${file.name}",
                targetChatId = targetChatId,
                forumTopicId = forumTopicId,
                chunkCount = 1,
                chunkFileIds = listOf(remoteId),
                chunkMessageIds = listOf(messageId.toString())
            )
        )
    }

    override suspend fun getShareableTelegramChats(limit: Int): Result<List<TelegramChatTarget>> =
        Result.success(shareableChats.take(limit))

    override suspend fun forwardMessagesToChat(
        fromChatId: Long,
        toChatId: Long,
        messageIds: List<Long>,
        sendAsCopy: Boolean
    ): Result<Int> {
        forwardedRecords += Triple(fromChatId, toChatId, messageIds)
        return Result.success(messageIds.size)
    }

    override suspend fun fetchChatDocuments(
        chatId: Long,
        maxMessages: Int
    ): Result<List<TelegramRemoteDocument>> =
        Result.success(storedCloudMessages.filter { it.chatId == chatId }.take(maxMessages))

    override suspend fun downloadRemoteFile(
        remoteFileId: String,
        targetChatId: Long?,
        messageId: Long?,
        onProgress: ((Float, Long, Long) -> Unit)?
    ): Result<File> {
        val file = restoredFiles[remoteFileId]
            ?: return Result.failure(IllegalStateException("Remote file not found: $remoteFileId"))
        onProgress?.invoke(1f, file.length(), file.length())
        return Result.success(file)
    }

    override fun streamMediaProgressive(
        remoteFileId: String,
        targetChatId: Long?,
        messageId: Long?
    ): Flow<CloudStreamProgress> {
        val file = restoredFiles[remoteFileId]
        return if (file != null && file.exists()) {
            flowOf(
                CloudStreamProgress(
                    downloadedBytes = file.length(),
                    totalBytes = file.length(),
                    progress = 1.0f,
                    localFile = file,
                    isComplete = true
                )
            )
        } else {
            flowOf(CloudStreamProgress(errorMessage = "File not found"))
        }
    }
}

@RunWith(RobolectricTestRunner::class)
class VaultRepositorySyncTest {

    private lateinit var context: Context
    private lateinit var database: VaultDatabase
    private lateinit var localDataSource: RoomLocalVaultDataSource
    private lateinit var fakeTelegram: FakeTelegramFileSyncClient
    private lateinit var crypto: OfflineCryptoManager
    private lateinit var scanner: FileScannerEngine
    private lateinit var preferences: VaultPreferences
    private lateinit var account: TelegramAccountInfo
    private lateinit var repository: VaultRepository
    private lateinit var tempWorkDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempWorkDir = File(context.cacheDir, "repo_sync_test_${System.nanoTime()}").apply { mkdirs() }
        database = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        localDataSource = RoomLocalVaultDataSource(database.vaultDao())
        fakeTelegram = FakeTelegramFileSyncClient(File(tempWorkDir, "fake_tg_cloud").apply { mkdirs() })
        crypto = OfflineCryptoManager()
        scanner = FileScannerEngine(context, crypto)
        preferences = VaultPreferences(context)
        account = TelegramAccountInfo(
            userId = 777001L,
            displayName = "Test Vault User",
            phoneNumber = "+8801712345678",
            username = "@testvault",
            savedMessagesChatId = 777001L
        )
        repository = VaultRepository(
            db = null,
            localDataSource = localDataSource,
            preferences = preferences,
            scannerEngine = scanner,
            telegramSyncClient = fakeTelegram,
            cryptoManager = crypto,
            appContext = context,
            telegramAccount = account,
            auth = null,
            autoStartReconnectObserver = false
        )
    }

    @After
    fun tearDown() {
        database.close()
        tempWorkDir.deleteRecursively()
    }

    @Test
    fun folderBasedForumTopics_mapsFoldersToDedicatedTopicsAndRoutesUploads() = runBlocking {
        repository.setVaultDestinationMode(VaultDestinationMode.PRIVATE_GROUP)
        repository.createFolder("Invoices", "/Documents", FolderAccent.CYAN).getOrThrow()

        val sampleFile = File(tempWorkDir, "invoice_2026.pdf").apply { writeText("PDF_INVOICE_CONTENT") }
        val candidate = ScannedFileCandidate(
            name = sampleFile.name,
            folderPath = "/Documents/Invoices",
            mimeType = "application/pdf",
            category = FileCategory.PDF,
            sizeBytes = sampleFile.length(),
            localFile = sampleFile,
            sha256Hash = crypto.computeSha256(sampleFile)
        )

        val registered = repository.registerScannedOrCreatedFile(
            candidate = candidate,
            triggerAutoBackup = false
        ).getOrThrow()

        val syncRes = repository.syncFileToTelegram(registered)
        assertTrue(syncRes.isSuccess)

        val folderEntity = localDataSource.getFolderByPath(account.ownerKey, "/Documents/Invoices")
        assertNotNull(folderEntity?.telegramTopicId)

        val storedAfterSync = localDataSource.getFileById(registered.id)!!
        assertEquals(SyncStatus.SYNCED.name, storedAfterSync.syncStatus)
        assertEquals(fakeTelegram.privateGroupChatId, storedAfterSync.telegramTargetChatId)
        assertEquals(folderEntity?.telegramTopicId, storedAfterSync.telegramTopicId)
        assertEquals(folderEntity?.telegramTopicId, fakeTelegram.uploadedTopicIds.last())
        assertTrue(fakeTelegram.forumTopics.any { it.name == "Documents • Invoices" })
    }

    @Test
    fun inAppDirectTelegramShare_forwardsBackedUpFileWithoutReupload() = runBlocking {
        repository.setVaultDestinationMode(VaultDestinationMode.PRIVATE_GROUP)
        val sampleFile = File(tempWorkDir, "contract.pdf").apply { writeText("SIGNED_CONTRACT") }
        val candidate = ScannedFileCandidate(
            name = sampleFile.name,
            folderPath = "/Documents",
            mimeType = "application/pdf",
            category = FileCategory.PDF,
            sizeBytes = sampleFile.length(),
            localFile = sampleFile,
            sha256Hash = crypto.computeSha256(sampleFile)
        )
        val registered = repository.registerScannedOrCreatedFile(candidate, triggerAutoBackup = false).getOrThrow()
        repository.syncFileToTelegram(registered).getOrThrow()
        assertEquals(1, fakeTelegram.uploadCallCount)

        val chats = repository.loadShareableTelegramChats().getOrThrow()
        assertEquals(2, chats.size)

        val shareRes = repository.shareFileToTelegramChat(
            file = registered,
            targetChat = chats.first(),
            hideForwardHeader = true
        )
        assertTrue(shareRes.isSuccess)
        // Zero re-upload! Still only 1 upload call, and ForwardMessages was invoked directly
        assertEquals(1, fakeTelegram.uploadCallCount)
        assertEquals(1, fakeTelegram.forwardedRecords.size)
        val (fromChat, toChat, msgIds) = fakeTelegram.forwardedRecords.first()
        assertEquals(fakeTelegram.privateGroupChatId, fromChat)
        assertEquals(5001L, toChat)
        assertEquals(listOf(1001L), msgIds)
    }

    @Test
    fun twoWayCloudRestore_reconstructsSingleAndMultiPartFilesOnNewDeviceDatabase() = runBlocking {
        // Device A: upload 1 normal file + 1 multi-part chunked file (4 parts) to Private Forum Group
        val deviceARepo = VaultRepository(
            db = null,
            localDataSource = localDataSource,
            preferences = preferences,
            scannerEngine = scanner,
            telegramSyncClient = fakeTelegram,
            cryptoManager = crypto,
            appContext = context,
            telegramAccount = account,
            auth = null,
            autoStartReconnectObserver = false,
            maxChunkBytes = 1024L
        )
        deviceARepo.setVaultDestinationMode(VaultDestinationMode.PRIVATE_GROUP)
        deviceARepo.ensureUserVaultInitialized().getOrThrow()

        val smallFile = File(tempWorkDir, "notes.txt").apply { writeText("Hello from Device A") }
        val smallCandidate = ScannedFileCandidate(
            name = smallFile.name,
            folderPath = "/Documents",
            mimeType = "text/plain",
            category = FileCategory.DOCUMENT,
            sizeBytes = smallFile.length(),
            localFile = smallFile,
            sha256Hash = crypto.computeSha256(smallFile)
        )
        val regSmall = deviceARepo.registerScannedOrCreatedFile(smallCandidate, triggerAutoBackup = false).getOrThrow()
        deviceARepo.syncFileToTelegram(regSmall).getOrThrow()

        val originalLargeBytes = ByteArray(3500) { idx -> ((idx * 17 + 3) and 0xFF).toByte() }
        val largeFile = File(tempWorkDir, "4k_trip.mp4").apply { writeBytes(originalLargeBytes) }
        val largeCandidate = ScannedFileCandidate(
            name = largeFile.name,
            folderPath = "/Videos",
            mimeType = "video/mp4",
            category = FileCategory.VIDEO,
            sizeBytes = largeFile.length(),
            localFile = largeFile,
            sha256Hash = crypto.computeSha256(largeFile)
        )
        val regLarge = deviceARepo.registerScannedOrCreatedFile(largeCandidate, triggerAutoBackup = false).getOrThrow()
        deviceARepo.syncFileToTelegram(regLarge).getOrThrow()
        assertEquals(5, fakeTelegram.uploadCallCount) // 1 small + 4 large parts

        // Device B: brand-new empty Room database logging into the same Telegram account!
        val deviceBDb = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val deviceBLocal = RoomLocalVaultDataSource(deviceBDb.vaultDao())
            val deviceBRepo = VaultRepository(
                db = null,
                localDataSource = deviceBLocal,
                preferences = preferences,
                scannerEngine = scanner,
                telegramSyncClient = fakeTelegram,
                cryptoManager = crypto,
                appContext = context,
                telegramAccount = account,
                auth = null,
                autoStartReconnectObserver = false,
                maxChunkBytes = 1024L
            )

            assertEquals(0, deviceBRepo.getLocalFileCount())
            val restoreReport = deviceBRepo.restoreIndexFromTelegramCloud().getOrThrow()
            assertEquals(2, restoreReport.restoredFiles)
            assertTrue(restoreReport.restoredFolders >= 2)
            assertEquals(2, deviceBRepo.getLocalFileCount())

            // Running restore a second time must be idempotent (0 duplicates!)
            val secondRestore = deviceBRepo.restoreIndexFromTelegramCloud().getOrThrow()
            assertEquals(0, secondRestore.restoredFiles)
            assertEquals(2, secondRestore.skippedExisting)

            // Opening the restored 4-part video on Device B downloads & merges all 4 parts byte-for-byte!
            val restoredLargeEntity = deviceBLocal.getFilesOnce(account.ownerKey).first { it.name == "4k_trip.mp4" }
            assertEquals(4, restoredLargeEntity.chunkCount)
            assertEquals("/Videos", restoredLargeEntity.folderPath)

            val restoredOnDisk = deviceBRepo.resolveReadableFile(
                com.example.data.model.VaultFile(
                    id = restoredLargeEntity.id,
                    userId = restoredLargeEntity.userId,
                    name = restoredLargeEntity.name,
                    folderPath = restoredLargeEntity.folderPath,
                    telegramFileId = restoredLargeEntity.telegramFileId,
                    chunkCount = restoredLargeEntity.chunkCount,
                    syncStatus = SyncStatus.SYNCED.name
                )
            )
            assertNotNull(restoredOnDisk)
            assertArrayEquals(originalLargeBytes, restoredOnDisk!!.readBytes())
        } finally {
            deviceBDb.close()
        }
    }

    @Test
    fun failedUpload_tracksRetryCountAndErrorInRoom_andRecoversOnRetry() = runBlocking {
        val sampleFile = File(tempWorkDir, "report.xlsx").apply { writeText("EXCEL_DATA") }
        val candidate = ScannedFileCandidate(
            name = sampleFile.name,
            folderPath = "/Documents",
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            category = FileCategory.EXCEL,
            sizeBytes = sampleFile.length(),
            localFile = sampleFile,
            sha256Hash = crypto.computeSha256(sampleFile)
        )
        val registered = repository.registerScannedOrCreatedFile(
            candidate = candidate,
            triggerAutoBackup = false
        ).getOrThrow()

        fakeTelegram.shouldFailUpload = true
        val firstAttempt = repository.syncFileToTelegram(registered)
        assertTrue(firstAttempt.isFailure)

        val failedRecord = localDataSource.getFileById(registered.id)
        assertEquals(SyncStatus.ERROR.name, failedRecord?.syncStatus)
        assertEquals(1, failedRecord?.syncRetryCount)
        assertEquals("Simulated network timeout", failedRecord?.lastSyncError)

        val summaryDuringError = repository.observeSyncQueueSummary().first()
        assertEquals(1, summaryDuringError.failedCount)

        fakeTelegram.shouldFailUpload = false
        val recoveredCount = repository.retryFailedUploads()
        assertEquals(1, recoveredCount)

        val syncedRecord = localDataSource.getFileById(registered.id)
        assertEquals(SyncStatus.SYNCED.name, syncedRecord?.syncStatus)
        assertEquals(0, syncedRecord?.syncRetryCount)
        assertEquals(null, syncedRecord?.lastSyncError)
    }

    @Test
    fun fileChunkingEngine_detectsCorruptedChunkHashOnMerge() {
        val raw = File(tempWorkDir, "archive.zip").apply { writeBytes(ByteArray(2500) { it.toByte() }) }
        val staging = File(tempWorkDir, "staging").apply { mkdirs() }
        val parts = FileChunkingEngine.splitFileToChunks(raw, staging, maxChunkBytes = 1000L)
        assertEquals(3, parts.size)

        val out = File(tempWorkDir, "merged_bad.zip")
        try {
            FileChunkingEngine.mergeChunks(
                chunkFiles = parts.map { it.file },
                outputFile = out,
                expectedFullSha256 = "0000000000000000000000000000000000000000000000000000000000000000"
            )
            fail("Expected SHA-256 mismatch to throw IllegalStateException")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message.orEmpty().contains("SHA-256 mismatch"))
        }
    }

    @Test
    fun roomDatabase_storesMetadataAndContentSnippets_enablesOfflineSnippetSearch() = runBlocking {
        val docText = "Confidential TeleVault Project Roadmap. Offline snippets make local files searchable without internet."
        val textFile = File(tempWorkDir, "roadmap.md").apply { writeText(docText) }
        val candidate = ScannedFileCandidate(
            name = textFile.name,
            folderPath = "/Documents",
            mimeType = "text/markdown",
            category = FileCategory.DOCUMENT,
            sizeBytes = textFile.length(),
            localFile = textFile,
            sha256Hash = crypto.computeSha256(textFile)
        )

        val registered = repository.registerScannedOrCreatedFile(
            candidate = candidate,
            triggerAutoBackup = false
        ).getOrThrow()

        // Verify snippet extraction
        val savedEntity = localDataSource.getFileById(registered.id)
        assertNotNull(savedEntity)
        assertEquals(registered.id, savedEntity!!.id)
        assertNotNull(savedEntity.contentSnippet)
        assertTrue(savedEntity.contentSnippet!!.contains("Confidential TeleVault Project Roadmap"))

        // Verify offline snippet query
        val searchHits = localDataSource.searchFilesWithSnippets(account.ownerKey, "searchable without internet", true).first()
        assertEquals(1, searchHits.size)
        assertEquals("roadmap.md", searchHits.first().name)
    }

    @Test
    fun secretVault_filtersSecretFoldersAndFiles_whenLocked() = runBlocking {
        // Create normal folder and secret folder
        repository.createFolder("PublicNotes", "/Notes", FolderAccent.CYAN, isSecret = false).getOrThrow()
        repository.createFolder("HiddenVault", "/Notes", FolderAccent.VIOLET, isSecret = true).getOrThrow()

        // When locked (includeSecret = false)
        val lockedFolders = localDataSource.observeFolders(account.ownerKey, includeSecret = false).first()
        assertTrue(lockedFolders.any { it.name == "PublicNotes" })
        assertTrue(lockedFolders.none { it.name == "HiddenVault" })

        // When unlocked (includeSecret = true)
        val unlockedFolders = localDataSource.observeFolders(account.ownerKey, includeSecret = true).first()
        assertTrue(unlockedFolders.any { it.name == "PublicNotes" })
        assertTrue(unlockedFolders.any { it.name == "HiddenVault" })

        // Secret file tagging
        val secretDoc = File(tempWorkDir, "tax_record.pdf").apply { writeText("TAX_DATA_2026") }
        val candidate = ScannedFileCandidate(
            name = secretDoc.name,
            folderPath = "/Notes/HiddenVault",
            mimeType = "application/pdf",
            category = FileCategory.PDF,
            sizeBytes = secretDoc.length(),
            localFile = secretDoc,
            sha256Hash = crypto.computeSha256(secretDoc)
        )
        val regSecret = repository.registerScannedOrCreatedFile(candidate, triggerAutoBackup = false).getOrThrow()
        assertTrue(regSecret.isSecret)

        val lockedFiles = localDataSource.observeFiles(account.ownerKey, includeSecret = false).first()
        assertTrue(lockedFiles.none { it.id == regSecret.id })

        val unlockedFiles = localDataSource.observeFiles(account.ownerKey, includeSecret = true).first()
        assertTrue(unlockedFiles.any { it.id == regSecret.id })
    }

    @Test
    fun fileTags_updateAndFilter_worksCorrectly() = runBlocking {
        val testFile = File(tempWorkDir, "tagged_invoice.pdf").apply { writeText("INVOICE_AMOUNT_9000") }
        val candidate = ScannedFileCandidate(
            name = testFile.name,
            folderPath = "/",
            mimeType = "application/pdf",
            category = FileCategory.PDF,
            sizeBytes = testFile.length(),
            localFile = testFile,
            sha256Hash = crypto.computeSha256(testFile)
        )
        val registered = repository.registerScannedOrCreatedFile(candidate, triggerAutoBackup = false).getOrThrow()
        assertEquals(0, registered.tags.size)

        // Add tags
        repository.updateFileTags(registered.id, listOf("Invoice", "Tax2026", "Urgent")).getOrThrow()

        val updatedEntity = localDataSource.getFileById(registered.id)
        assertNotNull(updatedEntity)
        assertEquals("Invoice,Tax2026,Urgent", updatedEntity!!.tagsCsv)

        val domainFile = com.example.data.model.VaultFile(
            id = updatedEntity.id,
            name = updatedEntity.name,
            folderPath = updatedEntity.folderPath,
            category = updatedEntity.category,
            sizeBytes = updatedEntity.sizeBytes,
            tagsCsv = updatedEntity.tagsCsv
        )
        assertEquals(3, domainFile.tags.size)
        assertTrue(domainFile.tags.contains("Tax2026"))

        // Test filtering via VaultFilterEngine
        val criteriaWithTag = VaultFilterCriteria(selectedTag = "Tax2026")
        val filtered = VaultFilterEngine.filterAndSort(listOf(domainFile), criteriaWithTag, null, "")
        assertEquals(1, filtered.size)

        val criteriaMismatchTag = VaultFilterCriteria(selectedTag = "NonExistent")
        val emptyFiltered = VaultFilterEngine.filterAndSort(listOf(domainFile), criteriaMismatchTag, null, "")
        assertEquals(0, emptyFiltered.size)
    }

    @Test
    fun folderTopicBinding_savesAndPersists_topicName() = runBlocking {
        repository.createFolder("Receipts", "/Finance", FolderAccent.AMBER).getOrThrow()
        val created = localDataSource.getFolderByPath(account.ownerKey, "/Finance/Receipts")
        assertNotNull(created)
        assertEquals(null, created!!.telegramTopicName)

        // Bind folder to topic
        repository.bindFolderToTopic("/Finance/Receipts", 2048, "Finance Receipts").getOrThrow()

        val bound = localDataSource.getFolderByPath(account.ownerKey, "/Finance/Receipts")
        assertNotNull(bound)
        assertEquals(2048, bound!!.telegramTopicId)
        assertEquals("Finance Receipts", bound.telegramTopicName)

        val domainFolders = localDataSource.observeFolders(account.ownerKey, includeSecret = true).first()
        val domainFolder = domainFolders.first { it.fullPath == "/Finance/Receipts" }
        assertEquals(2048, domainFolder.telegramTopicId)
        assertEquals("Finance Receipts", domainFolder.telegramTopicName)
    }

    @Test
    fun advancedFiltering_sizeAndSortOrder_worksCorrectly() = runBlocking {
        val f1 = com.example.data.model.VaultFile(id = "1", name = "alpha.txt", sizeBytes = 500L, category = FileCategory.DOCUMENT.name)
        val f2 = com.example.data.model.VaultFile(id = "2", name = "beta.pdf", sizeBytes = 5 * 1024 * 1024L, category = FileCategory.PDF.name)
        val f3 = com.example.data.model.VaultFile(id = "3", name = "gamma.mp4", sizeBytes = 50 * 1024 * 1024L, category = FileCategory.VIDEO.name)
        val files = listOf(f2, f3, f1)

        // Sort Name Ascending
        val sortNameAsc = VaultFilterEngine.filterAndSort(files, VaultFilterCriteria(sortOrder = VaultSortOrder.NAME_ASC), null, "")
        assertEquals("alpha.txt", sortNameAsc[0].name)
        assertEquals("beta.pdf", sortNameAsc[1].name)
        assertEquals("gamma.mp4", sortNameAsc[2].name)

        // Sort Size Descending
        val sortSizeDesc = VaultFilterEngine.filterAndSort(files, VaultFilterCriteria(sortOrder = VaultSortOrder.SIZE_DESC), null, "")
        assertEquals("gamma.mp4", sortSizeDesc[0].name)
        assertEquals("beta.pdf", sortSizeDesc[1].name)
        assertEquals("alpha.txt", sortSizeDesc[2].name)

        // Filter Medium Size (1MB - 20MB)
        val filterMedium = VaultFilterEngine.filterAndSort(files, VaultFilterCriteria(sizeFilter = VaultSizeFilter.MEDIUM), null, "")
        assertEquals(1, filterMedium.size)
        assertEquals("beta.pdf", filterMedium[0].name)
    }

    @Test
    fun autoDeleteAfterBackup_deletesLocalCopy_onceSynced() = runBlocking {
        preferences.setAutoDeleteAfterBackup(true)
        assertTrue(preferences.isAutoDeleteAfterBackupEnabled())

        val testDoc = File(tempWorkDir, "autodelete_test.pdf").apply { writeText("AUTODELETE_CONTENT") }
        val candidate = ScannedFileCandidate(
            name = testDoc.name,
            folderPath = "/AutoDel",
            mimeType = "application/pdf",
            category = FileCategory.PDF,
            sizeBytes = testDoc.length(),
            localFile = testDoc,
            sha256Hash = crypto.computeSha256(testDoc)
        )
        val registered = repository.registerScannedOrCreatedFile(candidate, triggerAutoBackup = false).getOrThrow()
        assertTrue(testDoc.exists())

        // Sync file to Telegram (which invokes onUploadCompleted)
        val syncRes = repository.syncFileToTelegram(registered)
        assertTrue(syncRes.isSuccess)

        // Verify the file copy was deleted from device disk
        val refreshedEntity = localDataSource.getFileById(registered.id)
        assertNotNull(refreshedEntity)
        assertEquals(SyncStatus.SYNCED.name, refreshedEntity!!.syncStatus)
        assertEquals(null, refreshedEntity.localPath)
        assertTrue(!testDoc.exists())
    }

    @Test
    fun folderBackupProgress_calculatesAccurateCounts_andPercentages() = runBlocking {
        preferences.setAutoDeleteAfterBackup(false)
        repository.createFolder("Invoices", "/Finance", FolderAccent.EMERALD).getOrThrow()

        val f1 = File(tempWorkDir, "inv1.pdf").apply { writeText("INV_1") }
        val f2 = File(tempWorkDir, "inv2.pdf").apply { writeText("INV_2") }
        val f3 = File(tempWorkDir, "inv3.pdf").apply { writeText("INV_3") }

        val cand1 = ScannedFileCandidate(name = f1.name, folderPath = "/Finance/Invoices", mimeType = "application/pdf", category = FileCategory.PDF, sizeBytes = f1.length(), localFile = f1, sha256Hash = crypto.computeSha256(f1))
        val cand2 = ScannedFileCandidate(name = f2.name, folderPath = "/Finance/Invoices", mimeType = "application/pdf", category = FileCategory.PDF, sizeBytes = f2.length(), localFile = f2, sha256Hash = crypto.computeSha256(f2))
        val cand3 = ScannedFileCandidate(name = f3.name, folderPath = "/Finance/Invoices", mimeType = "application/pdf", category = FileCategory.PDF, sizeBytes = f3.length(), localFile = f3, sha256Hash = crypto.computeSha256(f3))

        val reg1 = repository.registerScannedOrCreatedFile(cand1, triggerAutoBackup = false).getOrThrow()
        val reg2 = repository.registerScannedOrCreatedFile(cand2, triggerAutoBackup = false).getOrThrow()
        repository.registerScannedOrCreatedFile(cand3, triggerAutoBackup = false).getOrThrow()

        // Sync 2 of the 3 files
        repository.syncFileToTelegram(reg1)
        repository.syncFileToTelegram(reg2)

        val progressList = repository.observeFolderBackupProgress().first()
        val invoiceProgress = progressList.first { it.folderFullPath == "/Finance/Invoices" }

        assertEquals(3, invoiceProgress.totalFiles)
        assertEquals(2, invoiceProgress.backedUpFiles)
        assertEquals(1, invoiceProgress.remainingFiles)
        assertEquals(false, invoiceProgress.isFullyBackedUp)
        assertEquals(66, invoiceProgress.progressPercent.toInt())
    }

    @Test
    fun hiddenFolders_detectedAndFlagged_properly() = runBlocking {
        repository.createFolder(".secret_backup", "/Private", FolderAccent.VIOLET).getOrThrow()
        val progressList = repository.observeFolderBackupProgress().first()
        val hiddenProgress = progressList.first { it.folderName == ".secret_backup" }
        assertTrue(hiddenProgress.isHidden)
    }

    @Test
    fun tdlibDbKey_recoversGracefully_whenCorruptedOrDesynced() {
        val testDir = File(context.filesDir, "test_tdlib_dir").apply { mkdirs() }
        val corruptedKeyFile = File(testDir, ".tdlib_db_key.enc")
        corruptedKeyFile.writeBytes(byteArrayOf(12, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 99, 98, 97))

        val key = crypto.getOrCreateTdlibDbKey(testDir)
        assertNotNull(key)
        testDir.deleteRecursively()
    }
}
