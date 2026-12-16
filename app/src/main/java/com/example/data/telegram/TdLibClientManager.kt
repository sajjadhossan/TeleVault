package com.example.data.telegram

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.data.local.OfflineCryptoManager
import com.example.data.local.VaultPreferences
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

data class TelegramAccountInfo(
    val userId: Long,
    val displayName: String,
    val phoneNumber: String,
    val username: String?,
    val savedMessagesChatId: Long
) {
    val ownerKey: String get() = "tg_$userId"

    val maskedPhone: String
        get() {
            val clean = phoneNumber.trim()
            if (clean.length <= 6) return if (clean.startsWith("+")) clean else "+$clean"
            val normalized = if (clean.startsWith("+")) clean else "+$clean"
            return "${normalized.take(4)}***${normalized.takeLast(4)}"
        }
}

enum class TdConnectionState(val label: String) {
    WAITING_FOR_NETWORK("Waiting for network"),
    CONNECTING("Connecting…"),
    UPDATING("Updating…"),
    READY("Connected")
}

sealed interface TdAuthState {
    data object MissingApiCredentials : TdAuthState
    data object Initializing : TdAuthState
    data class WaitPhoneNumber(val errorMessage: String? = null) : TdAuthState
    data class WaitOtpCode(
        val phoneNumber: String,
        val codeLength: Int,
        val deliveryMethod: String,
        val timeoutSeconds: Int = 60,
        val errorMessage: String? = null
    ) : TdAuthState
    data class WaitPassword(
        val passwordHint: String,
        val errorMessage: String? = null
    ) : TdAuthState
    data class Ready(val account: TelegramAccountInfo) : TdAuthState
    data object LoggingOut : TdAuthState
    data class Error(val message: String) : TdAuthState
}

data class TelegramUploadResult(
    val telegramFileId: String,
    val telegramMessageId: String,
    val detail: String,
    val targetChatId: Long? = null,
    val forumTopicId: Int? = null,
    val chunkCount: Int = 1,
    val chunkFileIds: List<String> = emptyList(),
    val chunkMessageIds: List<String> = emptyList()
)

class TdLibClientManager private constructor(private val appContext: Context) : TelegramFileSyncClient {

    companion object {
        private const val TAG = "TdLibClientManager"
        private const val PLACEHOLDER_API_ID = "YOUR_TELEGRAM_API_ID"
        private const val PLACEHOLDER_API_HASH = "YOUR_TELEGRAM_API_HASH"

        @Volatile
        private var INSTANCE: TdLibClientManager? = null

        fun getInstance(context: Context): TdLibClientManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: TdLibClientManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cryptoManager = OfflineCryptoManager()
    private val preferences = VaultPreferences(appContext)

    @Volatile
    private var cachedCustomApiId: String? = null
    @Volatile
    private var cachedCustomApiHash: String? = null

    private val _authState = MutableStateFlow<TdAuthState>(TdAuthState.Initializing)
    val authState: StateFlow<TdAuthState> = _authState.asStateFlow()

    private val _connectionState = MutableStateFlow(TdConnectionState.CONNECTING)
    override val connectionState: StateFlow<TdConnectionState> = _connectionState.asStateFlow()

    private val _isSubmittingAuth = MutableStateFlow(false)
    val isSubmittingAuth: StateFlow<Boolean> = _isSubmittingAuth.asStateFlow()

    private val _uploadProgressByPath = MutableStateFlow<Map<String, Float>>(emptyMap())
    override val uploadProgressByPath: StateFlow<Map<String, Float>> = _uploadProgressByPath.asStateFlow()

    @Volatile
    private var client: Client? = null

    @Volatile
    private var nativeLibraryLoaded = false

    @Volatile
    private var wipeSessionDirOnClose = false

    private val pendingMessageSends = ConcurrentHashMap<Long, CompletableDeferred<Result<TelegramUploadResult>>>()
    private val pendingMessagePaths = ConcurrentHashMap<Long, String>()
    private val pendingMessageChatIds = ConcurrentHashMap<Long, Long>()
    private val pendingMessageTopicIds = ConcurrentHashMap<Long, Int>()
    private val activeDownloadListeners = ConcurrentHashMap<Int, (TdApi.File) -> Unit>()

    init {
        scope.launch {
            preferences.customTelegramApiCredentialsFlow.collect { (customId, customHash) ->
                val changed = cachedCustomApiId != customId || cachedCustomApiHash != customHash
                cachedCustomApiId = customId
                cachedCustomApiHash = customHash
                if (changed && client == null && hasValidApiCredentials()) {
                    startIfNeeded()
                }
            }
        }
    }

    fun resolveApiCredentials(): Pair<String, String> {
        val customId = cachedCustomApiId?.trim().orEmpty()
        val customHash = cachedCustomApiHash?.trim().orEmpty()
        val id = if (customId.isNotBlank()) customId else BuildConfig.TELEGRAM_API_ID.trim()
        val hash = if (customHash.isNotBlank()) customHash else BuildConfig.TELEGRAM_API_HASH.trim()
        return id to hash
    }

    fun hasValidApiCredentials(): Boolean {
        val (idRaw, hashRaw) = resolveApiCredentials()
        val parsedId = idRaw.toIntOrNull()
        return parsedId != null &&
            parsedId > 0 &&
            idRaw != PLACEHOLDER_API_ID &&
            hashRaw.isNotBlank() &&
            hashRaw != PLACEHOLDER_API_HASH &&
            hashRaw.length >= 16
    }

    fun getEffectiveApiCredentials(): Pair<String, String> = resolveApiCredentials()

    suspend fun updateCustomCredentials(apiId: String, apiHash: String) {
        cachedCustomApiId = apiId.trim()
        cachedCustomApiHash = apiHash.trim()
        preferences.saveCustomTelegramApiCredentials(apiId, apiHash)
        resetAndRestart()
    }

    suspend fun clearCustomCredentials() {
        cachedCustomApiId = null
        cachedCustomApiHash = null
        preferences.clearCustomTelegramApiCredentials()
        resetAndRestart()
    }

    @Synchronized
    fun startIfNeeded() {
        if (!hasValidApiCredentials()) {
            _authState.value = TdAuthState.MissingApiCredentials
            return
        }
        if (client != null) {
            if (_authState.value is TdAuthState.Error) {
                resetAndRestart()
            }
            return
        }

        _authState.value = TdAuthState.Initializing
        _connectionState.value = TdConnectionState.CONNECTING
        try {
            if (!nativeLibraryLoaded) {
                runCatching { System.loadLibrary("tdjni") }
                    .recoverCatching { System.loadLibrary("tdjson") }
                nativeLibraryLoaded = true
            }
            runCatching {
                Client.execute(TdApi.SetLogVerbosityLevel(1))
            }
            client = Client.create(
                { obj -> handleUpdate(obj) },
                { err -> Log.e(TAG, "TDLib update handler exception", err) },
                { err -> Log.e(TAG, "TDLib default exception", err) }
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to initialize TDLib client", t)
            _authState.value = TdAuthState.Error(
                t.localizedMessage ?: "Failed to initialize Telegram TDLib engine on this device."
            )
        }
    }

    private fun handleUpdate(obj: TdApi.Object) {
        when (obj) {
            is TdApi.UpdateAuthorizationState -> handleAuthorizationState(obj.authorizationState)
            is TdApi.UpdateConnectionState -> handleConnectionState(obj.state)
            is TdApi.UpdateFile -> handleFileUpdate(obj.file)
            is TdApi.UpdateMessageSendSucceeded -> handleMessageSendSucceeded(obj)
            is TdApi.UpdateMessageSendFailed -> handleMessageSendFailed(obj)
        }
    }

    private fun handleConnectionState(state: TdApi.ConnectionState?) {
        _connectionState.value = when (state) {
            is TdApi.ConnectionStateWaitingForNetwork -> TdConnectionState.WAITING_FOR_NETWORK
            is TdApi.ConnectionStateConnecting,
            is TdApi.ConnectionStateConnectingToProxy -> TdConnectionState.CONNECTING
            is TdApi.ConnectionStateUpdating -> TdConnectionState.UPDATING
            is TdApi.ConnectionStateReady -> TdConnectionState.READY
            else -> TdConnectionState.CONNECTING
        }
    }

    private fun handleAuthorizationState(state: TdApi.AuthorizationState) {
        _isSubmittingAuth.value = false
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                sendTdlibParameters()
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                _authState.value = TdAuthState.WaitPhoneNumber()
            }
            is TdApi.AuthorizationStateWaitCode -> {
                val info = state.codeInfo
                val phone = info?.phoneNumber.orEmpty()
                val timeout = info?.timeout?.takeIf { it > 0 } ?: 60
                val (length, delivery) = describeCodeType(info?.type)
                _authState.value = TdAuthState.WaitOtpCode(
                    phoneNumber = phone,
                    codeLength = length,
                    deliveryMethod = delivery,
                    timeoutSeconds = timeout
                )
            }
            is TdApi.AuthorizationStateWaitPassword -> {
                _authState.value = TdAuthState.WaitPassword(
                    passwordHint = state.passwordHint.orEmpty()
                )
            }
            is TdApi.AuthorizationStateReady -> {
                scope.launch { loadConnectedAccountInfo() }
            }
            is TdApi.AuthorizationStateLoggingOut,
            is TdApi.AuthorizationStateClosing -> {
                _authState.value = TdAuthState.LoggingOut
            }
            is TdApi.AuthorizationStateClosed -> {
                client = null
                pendingMessageSends.values.forEach {
                    it.complete(Result.failure(IllegalStateException("Telegram session closed.")))
                }
                pendingMessageSends.clear()
                pendingMessagePaths.clear()
                pendingMessageChatIds.clear()
                pendingMessageTopicIds.clear()
                _uploadProgressByPath.value = emptyMap()
                if (wipeSessionDirOnClose) {
                    wipeSessionDirOnClose = false
                    runCatching { File(appContext.filesDir, "tdlib_televault").deleteRecursively() }
                }
                scope.launch { startIfNeeded() }
            }
            else -> {
                Log.d(TAG, "Unhandled TDLib authorization state: ${state.javaClass.simpleName}")
            }
        }
    }

    private fun sendTdlibParameters() {
        val (effectiveId, effectiveHash) = resolveApiCredentials()
        val apiIdInt = effectiveId.trim().toIntOrNull()
        val apiHashStr = effectiveHash.trim()
        if (apiIdInt == null || apiIdInt <= 0 || apiHashStr.isBlank() || apiHashStr == PLACEHOLDER_API_HASH) {
            _authState.value = TdAuthState.MissingApiCredentials
            return
        }

        val tdRoot = File(appContext.filesDir, "tdlib_televault").apply { mkdirs() }
        val tdFiles = File(tdRoot, "files").apply { mkdirs() }
        val dbKey = cryptoManager.getOrCreateTdlibDbKey(tdRoot)

        val params = TdApi.SetTdlibParameters().apply {
            useTestDc = false
            databaseDirectory = tdRoot.absolutePath
            filesDirectory = tdFiles.absolutePath
            databaseEncryptionKey = dbKey
            useFileDatabase = true
            useChatInfoDatabase = true
            useMessageDatabase = true
            useSecretChats = false
            apiId = apiIdInt
            apiHash = apiHashStr
            systemLanguageCode = Locale.getDefault().language.ifBlank { "en" }
            deviceModel = Build.MODEL.orEmpty().ifBlank { "Android" }
            systemVersion = Build.VERSION.RELEASE.orEmpty().ifBlank { "14" }
            applicationVersion = BuildConfig.VERSION_NAME.ifBlank { "1.0" }
        }

        client?.send(params) { res ->
            if (res is TdApi.Error) {
                Log.e(TAG, "SetTdlibParameters error: ${res.code} ${res.message}")
                if (res.code == 401 || res.message.contains("database encryption key", ignoreCase = true) || res.message.contains("Wrong database", ignoreCase = true)) {
                    Log.w(TAG, "Database encryption key mismatch on SetTdlibParameters (code 401). Triggering self-healing recovery...")
                    scope.launch(Dispatchers.IO) {
                        recoverFromDatabaseKeyMismatch()
                    }
                } else {
                    _authState.value = TdAuthState.Error("Telegram config error (${res.code}): ${res.message}")
                }
            }
        }
    }

    internal suspend fun recoverFromDatabaseKeyMismatch() {
        Log.w(TAG, "Self-healing TDLib database: closing client and purging orphaned database files.")
        runCatching {
            client?.send(TdApi.Close(), null)
        }
        client = null
        val tdRoot = File(appContext.filesDir, "tdlib_televault")
        cryptoManager.resetTdlibDbKey(tdRoot)
        runCatching { tdRoot.deleteRecursively() }
        tdRoot.mkdirs()
        File(tdRoot, "files").mkdirs()
        delay(400L)
        withContext(Dispatchers.Main) {
            _authState.value = TdAuthState.Initializing
            startIfNeeded()
        }
    }

    fun resetAndRestart() {
        scope.launch(Dispatchers.IO) {
            recoverFromDatabaseKeyMismatch()
        }
    }

    private suspend fun loadConnectedAccountInfo() {
        val meResult = sendRequest(TdApi.GetMe())
        val user = meResult as? TdApi.User
        if (user == null) {
            val errMsg = (meResult as? TdApi.Error)?.message ?: "Unable to fetch Telegram profile."
            _authState.value = TdAuthState.Error(errMsg)
            return
        }

        val fullName = listOf(user.firstName, user.lastName)
            .filter { !it.isNullOrBlank() }
            .joinToString(" ")
            .ifBlank { "Telegram User" }

        val username = user.usernames?.activeUsernames?.firstOrNull()?.let { "@$it" }
        val phone = user.phoneNumber.orEmpty()

        val chatResult = sendRequest(TdApi.CreatePrivateChat(user.id, false))
        val savedChatId = (chatResult as? TdApi.Chat)?.id ?: user.id

        _authState.value = TdAuthState.Ready(
            TelegramAccountInfo(
                userId = user.id,
                displayName = fullName,
                phoneNumber = phone,
                username = username,
                savedMessagesChatId = savedChatId
            )
        )
    }

    internal fun setPhoneValidationError(message: String) {
        _isSubmittingAuth.value = false
        _authState.value = TdAuthState.WaitPhoneNumber(errorMessage = message)
    }

    internal fun setOtpValidationError(message: String) {
        _isSubmittingAuth.value = false
        val current = _authState.value as? TdAuthState.WaitOtpCode ?: return
        _authState.value = current.copy(errorMessage = message)
    }

    internal fun setPasswordValidationError(message: String) {
        _isSubmittingAuth.value = false
        val current = _authState.value as? TdAuthState.WaitPassword ?: return
        _authState.value = current.copy(errorMessage = message)
    }

    fun submitPhoneNumber(sanitizedPhone: String) {
        val activeClient = client
        if (activeClient == null) {
            startIfNeeded()
            return
        }
        _isSubmittingAuth.value = true
        _authState.value = TdAuthState.WaitPhoneNumber(errorMessage = null)
        activeClient.send(TdApi.SetAuthenticationPhoneNumber(sanitizedPhone, null)) { res ->
            if (res is TdApi.Error) {
                _isSubmittingAuth.value = false
                _authState.value = TdAuthState.WaitPhoneNumber(
                    errorMessage = mapTdError(res)
                )
            }
        }
    }

    fun submitOtpCode(cleanCode: String) {
        val current = _authState.value as? TdAuthState.WaitOtpCode ?: return
        val activeClient = client ?: return
        _isSubmittingAuth.value = true
        _authState.value = current.copy(errorMessage = null)
        activeClient.send(TdApi.CheckAuthenticationCode(cleanCode)) { res ->
            if (res is TdApi.Error) {
                _isSubmittingAuth.value = false
                val latest = _authState.value as? TdAuthState.WaitOtpCode
                if (latest != null) {
                    _authState.value = latest.copy(errorMessage = mapTdError(res))
                }
            }
        }
    }

    fun resendOtpCode() {
        val activeClient = client ?: return
        if (_authState.value !is TdAuthState.WaitOtpCode) return
        _isSubmittingAuth.value = true
        activeClient.send(TdApi.ResendAuthenticationCode()) { res ->
            _isSubmittingAuth.value = false
            if (res is TdApi.Error) {
                val latest = _authState.value as? TdAuthState.WaitOtpCode
                if (latest != null) {
                    _authState.value = latest.copy(errorMessage = mapTdError(res))
                }
            }
        }
    }

    fun returnToPhoneEntry() {
        _isSubmittingAuth.value = false
        _authState.value = TdAuthState.WaitPhoneNumber()
    }

    fun submitPassword(password: String) {
        val current = _authState.value as? TdAuthState.WaitPassword ?: return
        val activeClient = client ?: return
        _isSubmittingAuth.value = true
        _authState.value = current.copy(errorMessage = null)
        activeClient.send(TdApi.CheckAuthenticationPassword(password)) { res ->
            if (res is TdApi.Error) {
                _isSubmittingAuth.value = false
                val latest = _authState.value as? TdAuthState.WaitPassword
                if (latest != null) {
                    _authState.value = latest.copy(errorMessage = mapTdError(res))
                }
            }
        }
    }

    fun logOut() {
        val activeClient = client ?: run {
            startIfNeeded()
            return
        }
        wipeSessionDirOnClose = true
        _authState.value = TdAuthState.LoggingOut
        activeClient.send(TdApi.LogOut()) { res ->
            if (res is TdApi.Error) {
                Log.w(TAG, "TDLib LogOut error: ${res.code} ${res.message}")
            }
        }
    }

    override suspend fun ensurePrivateVaultGroup(
        groupTitle: String,
        cachedChatId: Long?
    ): Result<TelegramVaultGroupInfo> {
        if (_authState.value !is TdAuthState.Ready) {
            return Result.failure(IllegalStateException("Telegram account is not connected yet."))
        }
        if (client == null) {
            return Result.failure(IllegalStateException("TDLib engine is not active."))
        }
        val cleanTitle = groupTitle.trim().take(120).ifBlank { "TeleVault Private Drive" }

        // 1. Verify cached Private Vault Group chat ID first & ensure Forum Topics enabled
        if (cachedChatId != null && cachedChatId != 0L) {
            val cachedRes = sendRequest(TdApi.GetChat(cachedChatId))
            if (cachedRes is TdApi.Chat && cachedRes.id != 0L) {
                val forumOk = ensureSupergroupIsForum(cachedRes)
                return Result.success(
                    TelegramVaultGroupInfo(
                        chatId = cachedRes.id,
                        title = cachedRes.title.orEmpty().ifBlank { cleanTitle },
                        isPrivateGroup = true,
                        isForumEnabled = forumOk
                    )
                )
            }
        }

        // 2. Reuse an existing Private Supergroup with the same name so reinstalling doesn't create duplicates
        val searchRes = sendRequest(TdApi.SearchChatsOnServer(cleanTitle, null, 20))
        if (searchRes is TdApi.Chats) {
            for (foundId in searchRes.chatIds) {
                val chatObj = sendRequest(TdApi.GetChat(foundId)) as? TdApi.Chat ?: continue
                val supergroupType = chatObj.type as? TdApi.ChatTypeSupergroup
                val isPrivateSupergroup = supergroupType != null && !supergroupType.isChannel
                if (isPrivateSupergroup && chatObj.title.equals(cleanTitle, ignoreCase = true)) {
                    val forumOk = ensureSupergroupIsForum(chatObj)
                    return Result.success(
                        TelegramVaultGroupInfo(
                            chatId = chatObj.id,
                            title = chatObj.title.orEmpty().ifBlank { cleanTitle },
                            isPrivateGroup = true,
                            isForumEnabled = forumOk
                        )
                    )
                }
            }
        }

        // 3. Create a brand-new Private Forum Supergroup (no public username => strictly private by default)
        val createReq = TdApi.CreateNewSupergroupChat().apply {
            title = cleanTitle
            isForum = true
            isChannel = false
            description = "TeleVault private encrypted cloud drive with folder-based Forum Topics."
            location = null
            messageAutoDeleteTime = 0
            forImport = false
        }
        val createdRes = sendRequest(createReq)
        val createdChat = createdRes as? TdApi.Chat
            ?: run {
                val err = (createdRes as? TdApi.Error)?.let { mapTdError(it) }
                    ?: "Failed to create Dedicated Private Vault Group in Telegram."
                return Result.failure(IllegalStateException(err))
            }

        return Result.success(
            TelegramVaultGroupInfo(
                chatId = createdChat.id,
                title = createdChat.title.orEmpty().ifBlank { cleanTitle },
                isPrivateGroup = true,
                isForumEnabled = true
            )
        )
    }

    private suspend fun ensureSupergroupIsForum(chat: TdApi.Chat): Boolean {
        val supergroup = chat.type as? TdApi.ChatTypeSupergroup ?: return false
        if (supergroup.isChannel) return false
        val toggleRes = sendRequest(TdApi.ToggleSupergroupIsForum(supergroup.supergroupId, true, false))
        return toggleRes !is TdApi.Error || toggleRes.message.orEmpty().contains("NOT_MODIFIED", ignoreCase = true)
    }

    override suspend fun listForumTopics(chatId: Long): Result<List<TelegramForumTopicInfo>> {
        if (_authState.value !is TdAuthState.Ready || client == null) {
            return Result.failure(IllegalStateException("Telegram account is not connected yet."))
        }
        val res = sendRequest(TdApi.GetForumTopics(chatId, "", 0, 0L, 0, 100))
        val topicsObj = res as? TdApi.ForumTopics
            ?: run {
                val err = (res as? TdApi.Error)?.let { mapTdError(it) }
                    ?: "Unable to load Forum Topics for this group."
                return Result.failure(IllegalStateException(err))
            }

        val mapped = topicsObj.topics.orEmpty().mapNotNull { topic ->
            val info = topic.info ?: return@mapNotNull null
            TelegramForumTopicInfo(
                chatId = chatId,
                forumTopicId = info.forumTopicId,
                name = info.name.orEmpty().ifBlank { if (info.isGeneral) "General" else "Topic ${info.forumTopicId}" }
            )
        }
        return Result.success(mapped)
    }

    override suspend fun ensureFolderForumTopic(
        chatId: Long,
        topicName: String,
        cachedTopicId: Int?
    ): Result<TelegramForumTopicInfo> {
        if (_authState.value !is TdAuthState.Ready || client == null) {
            return Result.failure(IllegalStateException("Telegram account is not connected yet."))
        }
        val cleanName = topicName.trim().take(120).ifBlank { "General" }

        val existingTopics = listForumTopics(chatId).getOrDefault(emptyList())
        if (cachedTopicId != null && cachedTopicId > 0) {
            existingTopics.firstOrNull { it.forumTopicId == cachedTopicId }?.let {
                return Result.success(it)
            }
        }
        existingTopics.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }?.let {
            return Result.success(it)
        }

        // Reuse General topic if folder is root "/"
        if (cleanName.equals("General", ignoreCase = true)) {
            existingTopics.firstOrNull()?.let { return Result.success(it) }
        }

        val createRes = sendRequest(TdApi.CreateForumTopic(chatId, cleanName, false, null))
        val info = createRes as? TdApi.ForumTopicInfo
            ?: run {
                val err = (createRes as? TdApi.Error)?.let { mapTdError(it) }
                    ?: "Failed to create Forum Topic '$cleanName'."
                return Result.failure(IllegalStateException(err))
            }

        return Result.success(
            TelegramForumTopicInfo(
                chatId = chatId,
                forumTopicId = info.forumTopicId,
                name = info.name.orEmpty().ifBlank { cleanName }
            )
        )
    }

    override suspend fun uploadFileToVault(
        file: File,
        fileCaption: String,
        targetChatId: Long?,
        forumTopicId: Int?
    ): Result<TelegramUploadResult> {
        val ready = _authState.value as? TdAuthState.Ready
            ?: return Result.failure(IllegalStateException("Telegram account is not connected yet."))
        if (!file.exists() || !file.canRead()) {
            return Result.failure(IllegalArgumentException("Local file is unreadable: ${file.name}"))
        }
        if (client == null) {
            return Result.failure(IllegalStateException("TDLib engine is not active."))
        }

        val resolvedChatId = targetChatId ?: ready.account.savedMessagesChatId
        val isSavedMessages = resolvedChatId == ready.account.savedMessagesChatId
        if (isSavedMessages) {
            sendRequest(TdApi.CreatePrivateChat(ready.account.userId, false))
        } else {
            sendRequest(TdApi.GetChat(resolvedChatId))
        }

        val inputDocument = TdApi.InputDocument(
            TdApi.InputFileLocal(file.absolutePath),
            null,
            false
        )
        val docContent = TdApi.InputMessageDocument(
            inputDocument,
            TdApi.FormattedText(fileCaption.take(900), null)
        )
        val request = TdApi.SendMessage().apply {
            chatId = resolvedChatId
            topicId = if (!isSavedMessages && forumTopicId != null && forumTopicId > 0) {
                TdApi.MessageTopicForum(forumTopicId)
            } else {
                null
            }
            inputMessageContent = docContent
        }

        _uploadProgressByPath.update { it + (file.absolutePath to 0.05f) }

        val initialResponse = sendRequest(request)
        if (initialResponse is TdApi.Error) {
            _uploadProgressByPath.update { it - file.absolutePath }
            return Result.failure(IllegalStateException("Telegram upload error: ${mapTdError(initialResponse)}"))
        }

        val pendingMsg = initialResponse as? TdApi.Message
            ?: run {
                _uploadProgressByPath.update { it - file.absolutePath }
                return Result.failure(IllegalStateException("Unexpected response while sending file to Telegram."))
            }

        val destLabel = if (isSavedMessages) "Saved Messages" else "Private Vault Group"
        if (pendingMsg.sendingState == null) {
            _uploadProgressByPath.update { it - file.absolutePath }
            val remoteId = extractRemoteFileId(pendingMsg) ?: "tg_msg_${pendingMsg.id}"
            val msgIdStr = pendingMsg.id.toString()
            return Result.success(
                TelegramUploadResult(
                    telegramFileId = remoteId,
                    telegramMessageId = msgIdStr,
                    detail = "Backed up ${file.name} to Telegram $destLabel.",
                    targetChatId = resolvedChatId,
                    forumTopicId = forumTopicId,
                    chunkCount = 1,
                    chunkFileIds = listOf(remoteId),
                    chunkMessageIds = listOf(msgIdStr)
                )
            )
        }

        val deferred = CompletableDeferred<Result<TelegramUploadResult>>()
        pendingMessageSends[pendingMsg.id] = deferred
        pendingMessagePaths[pendingMsg.id] = file.absolutePath
        pendingMessageChatIds[pendingMsg.id] = resolvedChatId
        if (forumTopicId != null && forumTopicId > 0) {
            pendingMessageTopicIds[pendingMsg.id] = forumTopicId
        }

        return try {
            withTimeout(15 * 60 * 1000L) {
                deferred.await()
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Telegram upload timed out or interrupted: ${e.localizedMessage}"))
        } finally {
            pendingMessageSends.remove(pendingMsg.id)
            pendingMessagePaths.remove(pendingMsg.id)
            pendingMessageChatIds.remove(pendingMsg.id)
            pendingMessageTopicIds.remove(pendingMsg.id)
            _uploadProgressByPath.update { it - file.absolutePath }
        }
    }

    override suspend fun getShareableTelegramChats(limit: Int): Result<List<TelegramChatTarget>> {
        val ready = _authState.value as? TdAuthState.Ready
            ?: return Result.failure(IllegalStateException("Telegram account is not connected yet."))
        if (client == null) {
            return Result.failure(IllegalStateException("TDLib engine is not active."))
        }

        val chatsRes = sendRequest(TdApi.GetChats(null, limit.coerceIn(10, 100)))
        val chats = chatsRes as? TdApi.Chats
            ?: run {
                val err = (chatsRes as? TdApi.Error)?.let { mapTdError(it) }
                    ?: "Failed to fetch Telegram chats."
                return Result.failure(IllegalStateException(err))
            }

        val results = mutableListOf<TelegramChatTarget>()
        for (chatId in chats.chatIds) {
            val chat = sendRequest(TdApi.GetChat(chatId)) as? TdApi.Chat ?: continue
            val isSaved = chat.id == ready.account.savedMessagesChatId
            val (typeLabel, isChannel) = when (val type = chat.type) {
                is TdApi.ChatTypePrivate -> (if (isSaved) "Saved Messages" else "Private Chat") to false
                is TdApi.ChatTypeBasicGroup -> "Group" to false
                is TdApi.ChatTypeSupergroup -> (if (type.isChannel) "Channel" else "Supergroup") to type.isChannel
                else -> "Chat" to false
            }
            val title = if (isSaved) "Saved Messages" else chat.title.orEmpty().ifBlank { "Telegram Chat" }
            results += TelegramChatTarget(
                chatId = chat.id,
                title = title,
                typeLabel = typeLabel,
                isChannel = isChannel
            )
        }
        return Result.success(results)
    }

    override suspend fun forwardMessagesToChat(
        fromChatId: Long,
        toChatId: Long,
        messageIds: List<Long>,
        sendAsCopy: Boolean
    ): Result<Int> {
        if (_authState.value !is TdAuthState.Ready || client == null) {
            return Result.failure(IllegalStateException("Telegram account is not connected yet."))
        }
        val cleanIds = messageIds.filter { it != 0L }
        if (cleanIds.isEmpty()) {
            return Result.failure(IllegalArgumentException("No valid Telegram message IDs to forward."))
        }

        sendRequest(TdApi.GetChat(fromChatId))
        sendRequest(TdApi.GetChat(toChatId))

        val req = TdApi.ForwardMessages(
            toChatId,
            null,
            fromChatId,
            cleanIds.toLongArray(),
            null,
            sendAsCopy,
            false
        )
        val res = sendRequest(req)
        return when (res) {
            is TdApi.Messages -> Result.success(res.messages?.size ?: cleanIds.size)
            is TdApi.Error -> Result.failure(IllegalStateException("Forward failed: ${mapTdError(res)}"))
            else -> Result.failure(IllegalStateException("Unexpected response while forwarding message."))
        }
    }

    override suspend fun fetchChatDocuments(
        chatId: Long,
        maxMessages: Int
    ): Result<List<TelegramRemoteDocument>> {
        if (_authState.value !is TdAuthState.Ready || client == null) {
            return Result.failure(IllegalStateException("Telegram account is not connected yet."))
        }

        sendRequest(TdApi.GetChat(chatId))
        val collected = mutableListOf<TelegramRemoteDocument>()
        var fromMessageId = 0L
        var scanned = 0
        val cap = maxMessages.coerceIn(20, 1000)

        while (scanned < cap) {
            val batchSize = minOf(50, cap - scanned)
            val res = sendRequest(TdApi.GetChatHistory(chatId, fromMessageId, 0, batchSize, false))
            if (res is TdApi.Error) {
                return if (collected.isNotEmpty()) Result.success(collected)
                else Result.failure(IllegalStateException("History fetch failed: ${mapTdError(res)}"))
            }
            val messagesObj = res as? TdApi.Messages ?: break
            val msgs = messagesObj.messages.orEmpty()
            if (msgs.isEmpty()) break

            scanned += msgs.size
            for (msg in msgs) {
                extractRemoteDocument(msg)?.let { collected += it }
            }

            val oldestId = msgs.last().id
            if (oldestId == fromMessageId || oldestId == 0L) break
            fromMessageId = oldestId
        }

        return Result.success(collected)
    }

    private fun extractRemoteDocument(msg: TdApi.Message): TelegramRemoteDocument? {
        val topicId = (msg.topicId as? TdApi.MessageTopicForum)?.forumTopicId
        return when (val content = msg.content) {
            is TdApi.MessageDocument -> {
                val doc = content.document ?: return null
                val file = doc.document ?: return null
                val remoteId = file.remote?.id?.takeIf { it.isNotBlank() } ?: return null
                TelegramRemoteDocument(
                    messageId = msg.id,
                    chatId = msg.chatId,
                    forumTopicId = topicId,
                    remoteFileId = remoteId,
                    fileName = doc.fileName.orEmpty().ifBlank { "document_${msg.id}" },
                    mimeType = doc.mimeType.orEmpty().ifBlank { "application/octet-stream" },
                    sizeBytes = file.size.coerceAtLeast(file.expectedSize).coerceAtLeast(0L),
                    caption = content.caption?.text.orEmpty(),
                    dateEpochSec = msg.date
                )
            }
            is TdApi.MessageVideo -> {
                val video = content.video ?: return null
                val file = video.video ?: return null
                val remoteId = file.remote?.id?.takeIf { it.isNotBlank() } ?: return null
                TelegramRemoteDocument(
                    messageId = msg.id,
                    chatId = msg.chatId,
                    forumTopicId = topicId,
                    remoteFileId = remoteId,
                    fileName = video.fileName.orEmpty().ifBlank { "video_${msg.id}.mp4" },
                    mimeType = video.mimeType.orEmpty().ifBlank { "video/mp4" },
                    sizeBytes = file.size.coerceAtLeast(file.expectedSize).coerceAtLeast(0L),
                    caption = content.caption?.text.orEmpty(),
                    dateEpochSec = msg.date
                )
            }
            is TdApi.MessageAudio -> {
                val audio = content.audio ?: return null
                val file = audio.audio ?: return null
                val remoteId = file.remote?.id?.takeIf { it.isNotBlank() } ?: return null
                TelegramRemoteDocument(
                    messageId = msg.id,
                    chatId = msg.chatId,
                    forumTopicId = topicId,
                    remoteFileId = remoteId,
                    fileName = audio.fileName.orEmpty().ifBlank { "audio_${msg.id}.mp3" },
                    mimeType = audio.mimeType.orEmpty().ifBlank { "audio/mpeg" },
                    sizeBytes = file.size.coerceAtLeast(file.expectedSize).coerceAtLeast(0L),
                    caption = content.caption?.text.orEmpty(),
                    dateEpochSec = msg.date
                )
            }
            is TdApi.MessagePhoto -> {
                val largest = content.photo?.sizes?.lastOrNull()?.photo ?: return null
                val remoteId = largest.remote?.id?.takeIf { it.isNotBlank() } ?: return null
                TelegramRemoteDocument(
                    messageId = msg.id,
                    chatId = msg.chatId,
                    forumTopicId = topicId,
                    remoteFileId = remoteId,
                    fileName = "photo_${msg.id}.jpg",
                    mimeType = "image/jpeg",
                    sizeBytes = largest.size.coerceAtLeast(largest.expectedSize).coerceAtLeast(0L),
                    caption = content.caption?.text.orEmpty(),
                    dateEpochSec = msg.date
                )
            }
            else -> null
        }
    }

    private suspend fun resolveTdFile(
        remoteFileId: String,
        targetChatId: Long?,
        messageId: Long?
    ): TdApi.File? {
        if (targetChatId != null && messageId != null) {
            val msgRes = sendRequest(TdApi.GetMessage(targetChatId, messageId))
            if (msgRes is TdApi.Message) {
                val f = when (val c = msgRes.content) {
                    is TdApi.MessageDocument -> c.document?.document
                    is TdApi.MessageVideo -> c.video?.video
                    is TdApi.MessageAudio -> c.audio?.audio
                    is TdApi.MessagePhoto -> c.photo?.sizes?.maxByOrNull { it.width * it.height }?.photo
                    else -> null
                }
                if (f != null) return f
            }
        }
        if (remoteFileId.isNotBlank()) {
            val remoteRes = sendRequest(TdApi.GetRemoteFile(remoteFileId, null))
            if (remoteRes is TdApi.File) return remoteRes
        }
        return null
    }

    override suspend fun downloadRemoteFile(
        remoteFileId: String,
        targetChatId: Long?,
        messageId: Long?,
        onProgress: ((Float, Long, Long) -> Unit)?
    ): Result<File> {
        if (_authState.value !is TdAuthState.Ready) {
            return Result.failure(IllegalStateException("Telegram account is not connected yet."))
        }
        val tdFile = resolveTdFile(remoteFileId, targetChatId, messageId)
            ?: return Result.failure(IllegalStateException("File not found in Telegram."))

        val existingLocalPath = tdFile.local?.path
        if (tdFile.local?.isDownloadingCompleted == true && !existingLocalPath.isNullOrBlank()) {
            val f = File(existingLocalPath)
            if (f.exists()) {
                onProgress?.invoke(1f, f.length(), f.length())
                return Result.success(f)
            }
        }

        val deferred = CompletableDeferred<Result<File>>()
        val fileId = tdFile.id
        val expectedSize = tdFile.expectedSize.coerceAtLeast(tdFile.size).coerceAtLeast(1L)

        activeDownloadListeners[fileId] = { updatedFile ->
            val path = updatedFile.local?.path
            val downloaded = updatedFile.local?.downloadedSize ?: 0L
            val progress = (downloaded.toFloat() / expectedSize.toFloat()).coerceIn(0f, 1f)
            onProgress?.invoke(progress, downloaded, expectedSize)

            if (updatedFile.local?.isDownloadingCompleted == true && !path.isNullOrBlank()) {
                val f = File(path)
                if (f.exists()) {
                    deferred.complete(Result.success(f))
                } else {
                    deferred.complete(Result.failure(IllegalStateException("Downloaded file does not exist.")))
                }
            }
        }

        return try {
            sendRequest(TdApi.DownloadFile(fileId, 32, 0L, 0L, false))
            withTimeout(15 * 60 * 1000L) {
                deferred.await()
            }
        } catch (e: Exception) {
            sendRequest(TdApi.CancelDownloadFile(fileId, false))
            Result.failure(e)
        } finally {
            activeDownloadListeners.remove(fileId)
        }
    }

    override fun streamMediaProgressive(
        remoteFileId: String,
        targetChatId: Long?,
        messageId: Long?
    ): Flow<CloudStreamProgress> = callbackFlow {
        if (_authState.value !is TdAuthState.Ready) {
            trySend(CloudStreamProgress(errorMessage = "Telegram is not connected."))
            close()
            return@callbackFlow
        }

        val tdFile = resolveTdFile(remoteFileId, targetChatId, messageId)
        if (tdFile == null) {
            trySend(CloudStreamProgress(errorMessage = "Telegram media file not found."))
            close()
            return@callbackFlow
        }

        val fileId = tdFile.id
        val existingLocalPath = tdFile.local?.path
        if (tdFile.local?.isDownloadingCompleted == true && !existingLocalPath.isNullOrBlank()) {
            val f = File(existingLocalPath)
            if (f.exists()) {
                trySend(
                    CloudStreamProgress(
                        downloadedBytes = f.length(),
                        totalBytes = f.length(),
                        progress = 1f,
                        localFile = f,
                        isComplete = true
                    )
                )
                close()
                return@callbackFlow
            }
        }

        val expectedSize = tdFile.expectedSize.coerceAtLeast(tdFile.size).coerceAtLeast(1L)
        activeDownloadListeners[fileId] = { updatedFile ->
            val path = updatedFile.local?.path
            val downloaded = updatedFile.local?.downloadedSize ?: 0L
            val progress = (downloaded.toFloat() / expectedSize.toFloat()).coerceIn(0f, 1f)
            val isComplete = updatedFile.local?.isDownloadingCompleted == true
            val localFile = if (!path.isNullOrBlank() && File(path).exists()) File(path) else null

            trySend(
                CloudStreamProgress(
                    downloadedBytes = downloaded,
                    totalBytes = expectedSize,
                    progress = progress,
                    localFile = localFile,
                    isComplete = isComplete
                )
            )

            if (isComplete) {
                close()
            }
        }

        sendRequest(TdApi.DownloadFile(fileId, 32, 0L, 0L, false))

        awaitClose {
            activeDownloadListeners.remove(fileId)
            scope.launch {
                sendRequest(TdApi.CancelDownloadFile(fileId, false))
            }
        }
    }

    suspend fun sendRequest(function: TdApi.Function<*>): TdApi.Object? {
        val activeClient = client ?: return null
        return suspendCancellableCoroutine { cont ->
            activeClient.send(function) { obj ->
                if (cont.isActive) {
                    cont.resume(obj)
                }
            }
        }
    }

    private fun handleFileUpdate(file: TdApi.File) {
        val downloadListener = activeDownloadListeners[file.id]
        if (downloadListener != null) {
            downloadListener.invoke(file)
        }

        val localPath = file.local?.path
        val remote = file.remote ?: return
        if (!localPath.isNullOrBlank() && remote.isUploadingActive) {
            val expected = file.expectedSize.coerceAtLeast(file.size).coerceAtLeast(1L)
            val progress = (remote.uploadedSize.toFloat() / expected.toFloat()).coerceIn(0.05f, 0.99f)
            _uploadProgressByPath.update { current ->
                if (current.containsKey(localPath)) current + (localPath to progress) else current
            }
        }
    }

    private fun handleMessageSendSucceeded(update: TdApi.UpdateMessageSendSucceeded) {
        val oldId = update.oldMessageId
        val deferred = pendingMessageSends.remove(oldId) ?: return
        val localPath = pendingMessagePaths.remove(oldId)
        val targetChatId = pendingMessageChatIds.remove(oldId)
        val forumTopicId = pendingMessageTopicIds.remove(oldId)
        if (localPath != null) {
            _uploadProgressByPath.update { it - localPath }
        }
        val msg = update.message
        val remoteId = extractRemoteFileId(msg) ?: "tg_msg_${msg.id}"
        val msgIdStr = msg.id.toString()
        val fileName = localPath?.let { File(it).name } ?: "file"
        val ready = _authState.value as? TdAuthState.Ready
        val destLabel = if (targetChatId == null || targetChatId == ready?.account?.savedMessagesChatId) {
            "Saved Messages"
        } else {
            "Private Vault Group"
        }
        deferred.complete(
            Result.success(
                TelegramUploadResult(
                    telegramFileId = remoteId,
                    telegramMessageId = msgIdStr,
                    detail = "Backed up $fileName to Telegram $destLabel.",
                    targetChatId = targetChatId ?: msg.chatId,
                    forumTopicId = forumTopicId ?: (msg.topicId as? TdApi.MessageTopicForum)?.forumTopicId,
                    chunkCount = 1,
                    chunkFileIds = listOf(remoteId),
                    chunkMessageIds = listOf(msgIdStr)
                )
            )
        )
    }

    private fun handleMessageSendFailed(update: TdApi.UpdateMessageSendFailed) {
        val oldId = update.oldMessageId
        val deferred = pendingMessageSends.remove(oldId) ?: return
        val localPath = pendingMessagePaths.remove(oldId)
        pendingMessageChatIds.remove(oldId)
        pendingMessageTopicIds.remove(oldId)
        if (localPath != null) {
            _uploadProgressByPath.update { it - localPath }
        }
        val errMsg = update.error?.message ?: "Telegram rejected the file backup."
        deferred.complete(Result.failure(IllegalStateException(errMsg)))
    }

    private fun extractRemoteFileId(message: TdApi.Message): String? {
        return when (val content = message.content) {
            is TdApi.MessageDocument -> content.document?.document?.remote?.id
            is TdApi.MessagePhoto -> content.photo?.sizes?.lastOrNull()?.photo?.remote?.id
            is TdApi.MessageVideo -> content.video?.video?.remote?.id
            is TdApi.MessageAudio -> content.audio?.audio?.remote?.id
            else -> null
        }?.takeIf { it.isNotBlank() }
    }

    private fun describeCodeType(type: TdApi.AuthenticationCodeType?): Pair<Int, String> {
        return when (type) {
            is TdApi.AuthenticationCodeTypeTelegramMessage -> type.length to "Telegram App"
            is TdApi.AuthenticationCodeTypeSms -> type.length to "SMS"
            is TdApi.AuthenticationCodeTypeCall -> type.length to "Phone Call"
            is TdApi.AuthenticationCodeTypeFragment -> type.length to "Fragment"
            else -> 5 to "Telegram App"
        }
    }

    fun mapTdError(error: TdApi.Error): String {
        val raw = error.message.orEmpty()
        return when {
            raw.contains("PHONE_NUMBER_INVALID", ignoreCase = true) ->
                "Invalid phone number. Include country code (e.g. +88017XXXXXXXX)."
            raw.contains("PHONE_CODE_INVALID", ignoreCase = true) ->
                "Incorrect verification code. Please check your Telegram app and try again."
            raw.contains("PHONE_CODE_EXPIRED", ignoreCase = true) ->
                "Verification code expired. Tap Resend Code to request a fresh OTP."
            raw.contains("PASSWORD_HASH_INVALID", ignoreCase = true) ->
                "Incorrect 2FA cloud password."
            raw.contains("FLOOD_WAIT", ignoreCase = true) ->
                "Too many attempts. Please wait briefly before retrying ($raw)."
            else -> raw.ifBlank { "Telegram error (${error.code})" }
        }
    }
}
