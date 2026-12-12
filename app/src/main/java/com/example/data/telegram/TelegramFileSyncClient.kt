package com.example.data.telegram

import kotlinx.coroutines.flow.StateFlow
import java.io.File

data class TelegramVaultGroupInfo(
    val chatId: Long,
    val title: String,
    val isPrivateGroup: Boolean = true,
    val isForumEnabled: Boolean = true
)

data class TelegramForumTopicInfo(
    val chatId: Long,
    val forumTopicId: Int,
    val name: String
)

data class TelegramChatTarget(
    val chatId: Long,
    val title: String,
    val typeLabel: String,
    val isChannel: Boolean = false
)

data class TelegramRemoteDocument(
    val messageId: Long,
    val chatId: Long,
    val forumTopicId: Int?,
    val remoteFileId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val caption: String,
    val dateEpochSec: Int
)

data class CloudStreamProgress(
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val progress: Float = 0f,
    val localFile: File? = null,
    val isComplete: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Abstraction for TDLib cloud vault operations:
 * - Dedicated Private Vault Forum Supergroup + folder-based Forum Topics
 * - Single & chunked file uploads to specific chat/topic
 * - Zero-reupload server-side forwarding to any Telegram chat/group/channel
 * - Two-Way Cloud Restore via chat history & forum topic indexing
 * - Background downloads & in-app direct Telegram cloud video/audio streaming
 */
interface TelegramFileSyncClient {
    val connectionState: StateFlow<TdConnectionState>
    val uploadProgressByPath: StateFlow<Map<String, Float>>

    suspend fun ensurePrivateVaultGroup(
        groupTitle: String,
        cachedChatId: Long? = null
    ): Result<TelegramVaultGroupInfo>

    suspend fun ensureFolderForumTopic(
        chatId: Long,
        topicName: String,
        cachedTopicId: Int? = null
    ): Result<TelegramForumTopicInfo>

    suspend fun listForumTopics(chatId: Long): Result<List<TelegramForumTopicInfo>>

    suspend fun uploadFileToVault(
        file: File,
        fileCaption: String,
        targetChatId: Long? = null,
        forumTopicId: Int? = null
    ): Result<TelegramUploadResult>

    suspend fun getShareableTelegramChats(limit: Int = 60): Result<List<TelegramChatTarget>>

    suspend fun forwardMessagesToChat(
        fromChatId: Long,
        toChatId: Long,
        messageIds: List<Long>,
        sendAsCopy: Boolean = false
    ): Result<Int>

    suspend fun fetchChatDocuments(
        chatId: Long,
        maxMessages: Int = 300
    ): Result<List<TelegramRemoteDocument>>

    suspend fun downloadRemoteFile(
        remoteFileId: String,
        targetChatId: Long? = null,
        messageId: Long? = null,
        onProgress: ((Float, Long, Long) -> Unit)? = null
    ): Result<File>

    fun streamMediaProgressive(
        remoteFileId: String,
        targetChatId: Long? = null,
        messageId: Long? = null
    ): kotlinx.coroutines.flow.Flow<CloudStreamProgress>
}
