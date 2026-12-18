package com.example.data.model

enum class VaultDestinationMode(val label: String) {
    SAVED_MESSAGES("Saved Messages"),
    PRIVATE_GROUP("Private Group"),
    TOPIC_FORUM("Topic / Forum"),
    LOCAL_ONLY("Local Device Only"),
    TELEGRAM_SAVED_MESSAGES("Telegram Saved Messages"),
    TELEGRAM_PRIVATE_GROUP("Telegram Private Group"),
    TELEGRAM_TOPIC_FORUM("Telegram Topic / Forum")
}

data class VaultUploadDestination(
    val mode: VaultDestinationMode = VaultDestinationMode.TELEGRAM_SAVED_MESSAGES,
    val chatId: Long? = null,
    val chatTitle: String? = null,
    val topicId: Int? = null,
    val topicName: String? = null
)

data class VaultSecurityPrefs(
    val useBiometric: Boolean = true,
    val autoLockTimeoutSec: Int = 300,
    val encryptLocalFiles: Boolean = false,
    val hideSecretContent: Boolean = false,
    val requirePinOnLaunch: Boolean = false,
    val vaultDestinationMode: VaultDestinationMode = VaultDestinationMode.SAVED_MESSAGES,
    val privateVaultChatTitle: String = "TeleVault Cloud",
    val privateVaultChatId: Long = -100123456789L,
    val offlineLockEnabled: Boolean = false,
    val biometricLockEnabled: Boolean = true,
    val darkThemeOverride: Boolean? = null,
    val autoBackupToTelegram: Boolean = false,
    val pinHash: String? = null
)
