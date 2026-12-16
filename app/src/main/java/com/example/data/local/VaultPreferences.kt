package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "televault_prefs")

enum class VaultDestinationMode(val label: String) {
    PRIVATE_GROUP("Private Vault Group"),
    SAVED_MESSAGES("Saved Messages");

    companion object {
        fun fromRaw(raw: String?): VaultDestinationMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PRIVATE_GROUP
    }
}

data class VaultSecurityPrefs(
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val offlineLockEnabled: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val darkThemeOverride: Boolean? = null,
    val autoShadowClear: Boolean = true,
    val autoBackupToTelegram: Boolean = true,
    val autoDeleteAfterBackup: Boolean = false,
    val includeHiddenFolders: Boolean = true,
    val autoBackupWifiOnly: Boolean = false,
    val autoBackupChargingOnly: Boolean = false,
    val autoDeletePermittedFolders: Set<String> = emptySet(),
    val autoBackupEnabledFolders: Set<String> = emptySet(),
    val mountedSafTreeUri: String? = null,
    val vaultDestinationMode: VaultDestinationMode = VaultDestinationMode.PRIVATE_GROUP,
    val privateVaultChatId: Long? = null,
    val privateVaultChatTitle: String = VaultPreferences.DEFAULT_PRIVATE_GROUP_TITLE,
    val customTelegramApiId: String? = null,
    val customTelegramApiHash: String? = null
)

class VaultPreferences(private val context: Context) {
    companion object {
        const val DEFAULT_PRIVATE_GROUP_TITLE = "TeleVault Private Drive"
    }

    private val dataStore = context.applicationContext.vaultDataStore

    private object Keys {
        val PIN_HASH = stringPreferencesKey("offline_pin_hash")
        val PIN_SALT = stringPreferencesKey("offline_pin_salt")
        val OFFLINE_LOCK_ENABLED = booleanPreferencesKey("offline_lock_enabled")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val DARK_THEME_OVERRIDE = stringPreferencesKey("dark_theme_override")
        val AUTO_SHADOW_CLEAR = booleanPreferencesKey("auto_shadow_clear")
        val AUTO_BACKUP_TO_TELEGRAM = booleanPreferencesKey("auto_backup_to_telegram")
        val AUTO_DELETE_AFTER_BACKUP = booleanPreferencesKey("auto_delete_after_backup")
        val INCLUDE_HIDDEN_FOLDERS = booleanPreferencesKey("include_hidden_folders")
        val AUTO_BACKUP_WIFI_ONLY = booleanPreferencesKey("auto_backup_wifi_only")
        val AUTO_BACKUP_CHARGING_ONLY = booleanPreferencesKey("auto_backup_charging_only")
        val AUTO_DELETE_PERMITTED_FOLDERS_CSV = stringPreferencesKey("auto_delete_permitted_folders_csv")
        val AUTO_BACKUP_ENABLED_FOLDERS_CSV = stringPreferencesKey("auto_backup_enabled_folders_csv")
        val MOUNTED_SAF_TREE_URI = stringPreferencesKey("mounted_saf_tree_uri")
        val VAULT_DESTINATION_MODE = stringPreferencesKey("vault_destination_mode")
        val PRIVATE_VAULT_CHAT_ID = longPreferencesKey("private_vault_chat_id")
        val PRIVATE_VAULT_CHAT_TITLE = stringPreferencesKey("private_vault_chat_title")
        val CUSTOM_TELEGRAM_API_ID = stringPreferencesKey("custom_telegram_api_id")
        val CUSTOM_TELEGRAM_API_HASH = stringPreferencesKey("custom_telegram_api_hash")
    }

    val securityPrefs: Flow<VaultSecurityPrefs> = dataStore.data.map { prefs ->
        VaultSecurityPrefs(
            pinHash = prefs[Keys.PIN_HASH],
            pinSalt = prefs[Keys.PIN_SALT],
            offlineLockEnabled = prefs[Keys.OFFLINE_LOCK_ENABLED] ?: false,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
            darkThemeOverride = when (prefs[Keys.DARK_THEME_OVERRIDE]) {
                "DARK" -> true
                "LIGHT" -> false
                else -> null
            },
            autoShadowClear = prefs[Keys.AUTO_SHADOW_CLEAR] ?: true,
            autoBackupToTelegram = prefs[Keys.AUTO_BACKUP_TO_TELEGRAM] ?: true,
            autoDeleteAfterBackup = prefs[Keys.AUTO_DELETE_AFTER_BACKUP] ?: false,
            includeHiddenFolders = prefs[Keys.INCLUDE_HIDDEN_FOLDERS] ?: true,
            autoBackupWifiOnly = prefs[Keys.AUTO_BACKUP_WIFI_ONLY] ?: false,
            autoBackupChargingOnly = prefs[Keys.AUTO_BACKUP_CHARGING_ONLY] ?: false,
            autoDeletePermittedFolders = prefs[Keys.AUTO_DELETE_PERMITTED_FOLDERS_CSV]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                .orEmpty(),
            autoBackupEnabledFolders = prefs[Keys.AUTO_BACKUP_ENABLED_FOLDERS_CSV]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                .orEmpty(),
            mountedSafTreeUri = prefs[Keys.MOUNTED_SAF_TREE_URI],
            vaultDestinationMode = VaultDestinationMode.fromRaw(prefs[Keys.VAULT_DESTINATION_MODE]),
            privateVaultChatId = prefs[Keys.PRIVATE_VAULT_CHAT_ID],
            privateVaultChatTitle = prefs[Keys.PRIVATE_VAULT_CHAT_TITLE]
                ?.takeIf { it.isNotBlank() }
                ?: DEFAULT_PRIVATE_GROUP_TITLE,
            customTelegramApiId = prefs[Keys.CUSTOM_TELEGRAM_API_ID],
            customTelegramApiHash = prefs[Keys.CUSTOM_TELEGRAM_API_HASH]
        )
    }

    val customTelegramApiCredentialsFlow: Flow<Pair<String?, String?>> = dataStore.data.map { prefs ->
        prefs[Keys.CUSTOM_TELEGRAM_API_ID] to prefs[Keys.CUSTOM_TELEGRAM_API_HASH]
    }

    suspend fun getCustomTelegramApiCredentials(): Pair<String?, String?> {
        val prefs = dataStore.data.first()
        return prefs[Keys.CUSTOM_TELEGRAM_API_ID] to prefs[Keys.CUSTOM_TELEGRAM_API_HASH]
    }

    suspend fun saveCustomTelegramApiCredentials(apiId: String, apiHash: String) {
        dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_TELEGRAM_API_ID] = apiId.trim()
            prefs[Keys.CUSTOM_TELEGRAM_API_HASH] = apiHash.trim()
        }
    }

    suspend fun clearCustomTelegramApiCredentials() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.CUSTOM_TELEGRAM_API_ID)
            prefs.remove(Keys.CUSTOM_TELEGRAM_API_HASH)
        }
    }

    suspend fun isAutoBackupEnabled(): Boolean =
        dataStore.data.map { it[Keys.AUTO_BACKUP_TO_TELEGRAM] ?: true }.first()

    suspend fun isAutoDeleteAfterBackupEnabled(): Boolean =
        dataStore.data.map { it[Keys.AUTO_DELETE_AFTER_BACKUP] ?: false }.first()

    suspend fun setAutoDeleteAfterBackup(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_DELETE_AFTER_BACKUP] = enabled
        }
    }

    suspend fun isIncludeHiddenFoldersEnabled(): Boolean =
        dataStore.data.map { it[Keys.INCLUDE_HIDDEN_FOLDERS] ?: true }.first()

    suspend fun setIncludeHiddenFolders(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.INCLUDE_HIDDEN_FOLDERS] = enabled
        }
    }

    suspend fun isAutoBackupWifiOnly(): Boolean =
        dataStore.data.map { it[Keys.AUTO_BACKUP_WIFI_ONLY] ?: false }.first()

    suspend fun setAutoBackupWifiOnly(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_WIFI_ONLY] = enabled
        }
    }

    suspend fun isAutoBackupChargingOnly(): Boolean =
        dataStore.data.map { it[Keys.AUTO_BACKUP_CHARGING_ONLY] ?: false }.first()

    suspend fun setAutoBackupChargingOnly(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_CHARGING_ONLY] = enabled
        }
    }

    suspend fun getVaultDestinationMode(): VaultDestinationMode =
        dataStore.data.map { VaultDestinationMode.fromRaw(it[Keys.VAULT_DESTINATION_MODE]) }.first()

    suspend fun getPrivateVaultChatId(): Long? =
        dataStore.data.map { it[Keys.PRIVATE_VAULT_CHAT_ID] }.first()

    suspend fun getPrivateVaultChatTitle(): String =
        dataStore.data.map {
            it[Keys.PRIVATE_VAULT_CHAT_TITLE]?.takeIf { t -> t.isNotBlank() } ?: DEFAULT_PRIVATE_GROUP_TITLE
        }.first()

    suspend fun setVaultDestinationMode(mode: VaultDestinationMode) {
        dataStore.edit { prefs ->
            prefs[Keys.VAULT_DESTINATION_MODE] = mode.name
        }
    }

    suspend fun savePrivateVaultGroup(chatId: Long, title: String) {
        dataStore.edit { prefs ->
            prefs[Keys.PRIVATE_VAULT_CHAT_ID] = chatId
            prefs[Keys.PRIVATE_VAULT_CHAT_TITLE] = title.trim().ifBlank { DEFAULT_PRIVATE_GROUP_TITLE }
        }
    }

    suspend fun setAutoBackupToTelegram(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_TO_TELEGRAM] = enabled
        }
    }

    suspend fun saveOfflinePin(hash: String, salt: String, enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.PIN_HASH] = hash
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.OFFLINE_LOCK_ENABLED] = enabled
        }
    }

    suspend fun setOfflineLockEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.OFFLINE_LOCK_ENABLED] = enabled
        }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_LOCK_ENABLED] = enabled
        }
    }

    suspend fun setDarkThemeOverride(dark: Boolean?) {
        dataStore.edit { prefs ->
            when (dark) {
                true -> prefs[Keys.DARK_THEME_OVERRIDE] = "DARK"
                false -> prefs[Keys.DARK_THEME_OVERRIDE] = "LIGHT"
                null -> prefs.remove(Keys.DARK_THEME_OVERRIDE)
            }
        }
    }

    suspend fun setMountedSafTreeUri(uriString: String?) {
        dataStore.edit { prefs ->
            if (uriString.isNullOrBlank()) prefs.remove(Keys.MOUNTED_SAF_TREE_URI)
            else prefs[Keys.MOUNTED_SAF_TREE_URI] = uriString
        }
    }

    val permittedAutoDeleteFolders: Flow<Set<String>> = dataStore.data.map { prefs ->
        prefs[Keys.AUTO_DELETE_PERMITTED_FOLDERS_CSV]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()
    }

    suspend fun isFolderAutoDeletePermitted(folderPath: String): Boolean {
        val prefs = dataStore.data.first()
        val globalAutoDelete = prefs[Keys.AUTO_DELETE_AFTER_BACKUP] ?: false
        if (globalAutoDelete) return true
        val permitted = prefs[Keys.AUTO_DELETE_PERMITTED_FOLDERS_CSV]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()
        return folderPath in permitted
    }

    suspend fun setFolderAutoDeletePermission(folderPath: String, permitted: Boolean) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.AUTO_DELETE_PERMITTED_FOLDERS_CSV]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toMutableSet()
                ?: mutableSetOf()
            if (permitted) {
                current.add(folderPath)
            } else {
                current.remove(folderPath)
            }
            prefs[Keys.AUTO_DELETE_PERMITTED_FOLDERS_CSV] = current.joinToString(",")
        }
    }

    val autoBackupEnabledFolders: Flow<Set<String>> = dataStore.data.map { prefs ->
        prefs[Keys.AUTO_BACKUP_ENABLED_FOLDERS_CSV]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()
    }

    suspend fun isFolderAutoBackupEnabled(folderPath: String): Boolean {
        val prefs = dataStore.data.first()
        val globalAutoBackup = prefs[Keys.AUTO_BACKUP_TO_TELEGRAM] ?: true
        val enabledSet = prefs[Keys.AUTO_BACKUP_ENABLED_FOLDERS_CSV]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()
        return folderPath in enabledSet || (enabledSet.isEmpty() && globalAutoBackup)
    }

    suspend fun setFolderAutoBackupEnabled(folderPath: String, enabled: Boolean) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.AUTO_BACKUP_ENABLED_FOLDERS_CSV]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toMutableSet()
                ?: mutableSetOf()
            if (enabled) {
                current.add(folderPath)
            } else {
                current.remove(folderPath)
            }
            prefs[Keys.AUTO_BACKUP_ENABLED_FOLDERS_CSV] = current.joinToString(",")
        }
    }
}
