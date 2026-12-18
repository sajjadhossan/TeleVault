package com.example.data.telegram

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface TdAuthState {
    data object Unauthenticated : TdAuthState()
    data object WaitingForPhoneNumber : TdAuthState()
    data object WaitingForCode : TdAuthState()
    data object WaitingForPassword : TdAuthState()
    data class Authenticated(val accountInfo: TelegramAccountInfo) : TdAuthState()
    data class Error(val message: String) : TdAuthState()
}

sealed interface TdConnectionState {
    data object Connecting : TdConnectionState()
    data object Connected : TdConnectionState()
    data object Updating : TdConnectionState()
    data object Offline : TdConnectionState()
}

data class TelegramAccountInfo(
    val userId: Long = 123456789L,
    val phoneNumber: String = "+1 (555) 019-2834",
    val firstName: String = "Vault",
    val lastName: String = "User",
    val username: String = "televault_user",
    val savedMessagesChatId: Long = -100123456789L
)

data class TelegramDeviceSession(
    val id: String = "session_1",
    val deviceModel: String = "Android Pixel 8 Pro",
    val platform: String = "Android 14",
    val ipAddress: String = "192.168.1.105",
    val location: String = "New York, US",
    val isCurrent: Boolean = true,
    val activeSinceEpochMs: Long = System.currentTimeMillis() - 86400000L
)

data class TelegramChatTarget(
    val chatId: Long,
    val title: String,
    val isGroup: Boolean,
    val memberCount: Int = 1,
    val avatarUrl: String? = null
)

data class TelegramVaultGroupInfo(
    val chatId: Long = -100987654321L,
    val title: String = "TeleVault Secure Cloud",
    val inviteLink: String = "https://t.me/+televault_secure_cloud",
    val memberCount: Int = 1,
    val isForum: Boolean = true,
    val topics: List<TelegramTopicInfo> = listOf(
        TelegramTopicInfo(1, "Photos & Media", "📸"),
        TelegramTopicInfo(2, "Documents & PDF", "📄"),
        TelegramTopicInfo(3, "Backups & Archive", "📦"),
        TelegramTopicInfo(4, "Scan Studio", "🔍")
    )
)

data class TelegramTopicInfo(
    val topicId: Int,
    val name: String,
    val iconEmoji: String
)

object TdLibClientManager {
    private val _connectionState = MutableStateFlow<TdConnectionState>(TdConnectionState.Connected)
    val connectionState: StateFlow<TdConnectionState> = _connectionState.asStateFlow()

    private val _activeSessions = MutableStateFlow<List<TelegramDeviceSession>>(
        listOf(
            TelegramDeviceSession("1", "Pixel 8 Pro", "Android", "192.168.1.10", "Local", true),
            TelegramDeviceSession("2", "Telegram Desktop", "Windows", "10.0.0.4", "Office", false)
        )
    )
    val activeSessions: StateFlow<List<TelegramDeviceSession>> = _activeSessions.asStateFlow()

    fun updateConnectionState(state: TdConnectionState) {
        _connectionState.value = state
    }
}

class TelegramAuthService {
    private val _authState = MutableStateFlow<TdAuthState>(
        TdAuthState.Authenticated(TelegramAccountInfo())
    )
    val authState: StateFlow<TdAuthState> = _authState.asStateFlow()

    fun setPhoneNumber(phone: String) {
        _authState.value = TdAuthState.WaitingForCode
    }

    fun verifyCode(code: String) {
        _authState.value = TdAuthState.Authenticated(TelegramAccountInfo())
    }

    fun verifyPassword(password: String) {
        _authState.value = TdAuthState.Authenticated(TelegramAccountInfo())
    }

    fun logout() {
        _authState.value = TdAuthState.Unauthenticated
    }
}

class TelegramFileSyncClient {
    suspend fun uploadFile(localPath: String, chatId: Long, topicId: Int?): Result<String> {
        kotlinx.coroutines.delay(300)
        return Result.success("tg_file_id_${System.currentTimeMillis()}")
    }

    suspend fun downloadFile(telegramFileId: String, destinationPath: String): Result<Boolean> {
        kotlinx.coroutines.delay(300)
        return Result.success(true)
    }
}
