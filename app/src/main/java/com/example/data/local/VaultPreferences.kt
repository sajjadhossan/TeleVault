package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.VaultSecurityPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class VaultPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("televault_prefs", Context.MODE_PRIVATE)

    private val _securityPrefs = MutableStateFlow(
        VaultSecurityPrefs(
            useBiometric = prefs.getBoolean("use_biometric", true),
            autoLockTimeoutSec = prefs.getInt("auto_lock_timeout", 300),
            encryptLocalFiles = prefs.getBoolean("encrypt_local", false),
            hideSecretContent = prefs.getBoolean("hide_secret", false),
            requirePinOnLaunch = prefs.getBoolean("require_pin", false)
        )
    )
    val securityPrefs: StateFlow<VaultSecurityPrefs> = _securityPrefs.asStateFlow()

    fun updateSecurityPrefs(updater: (VaultSecurityPrefs) -> VaultSecurityPrefs) {
        val updated = updater(_securityPrefs.value)
        _securityPrefs.value = updated
        prefs.edit()
            .putBoolean("use_biometric", updated.useBiometric)
            .putInt("auto_lock_timeout", updated.autoLockTimeoutSec)
            .putBoolean("encrypt_local", updated.encryptLocalFiles)
            .putBoolean("hide_secret", updated.hideSecretContent)
            .putBoolean("require_pin", updated.requirePinOnLaunch)
            .apply()
    }
}

class OfflineCryptoManager {
    fun encryptBytes(data: ByteArray): ByteArray = data
    fun decryptBytes(data: ByteArray): ByteArray = data
}
