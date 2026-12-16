package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.telegram.TdAuthState
import com.example.data.telegram.TdConnectionState
import com.example.data.telegram.TelegramAuthService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TelegramAuthViewModel(
    private val authService: TelegramAuthService
) : ViewModel() {

    val authState: StateFlow<TdAuthState> = authService.authState
    val connectionState: StateFlow<TdConnectionState> = authService.connectionState
    val isSubmitting: StateFlow<Boolean> = authService.isSubmitting

    private val _phoneInput = MutableStateFlow("+880")
    val phoneInput: StateFlow<String> = _phoneInput.asStateFlow()

    private val _otpInput = MutableStateFlow("")
    val otpInput: StateFlow<String> = _otpInput.asStateFlow()

    private val _passwordInput = MutableStateFlow("")
    val passwordInput: StateFlow<String> = _passwordInput.asStateFlow()

    private val _resendCooldownSeconds = MutableStateFlow(0)
    val resendCooldownSeconds: StateFlow<Int> = _resendCooldownSeconds.asStateFlow()

    private val _customApiIdInput = MutableStateFlow("")
    val customApiIdInput: StateFlow<String> = _customApiIdInput.asStateFlow()

    private val _customApiHashInput = MutableStateFlow("")
    val customApiHashInput: StateFlow<String> = _customApiHashInput.asStateFlow()

    private val _showApiSetupDialog = MutableStateFlow(false)
    val showApiSetupDialog: StateFlow<Boolean> = _showApiSetupDialog.asStateFlow()

    private val _apiSetupErrorMessage = MutableStateFlow<String?>(null)
    val apiSetupErrorMessage: StateFlow<String?> = _apiSetupErrorMessage.asStateFlow()

    private var cooldownJob: Job? = null

    init {
        val (effId, effHash) = authService.getEffectiveApiCredentials()
        if (effId.isNotBlank() && effId != "YOUR_TELEGRAM_API_ID") {
            _customApiIdInput.value = effId
        }
        if (effHash.isNotBlank() && effHash != "YOUR_TELEGRAM_API_HASH") {
            _customApiHashInput.value = effHash
        }
        authService.initializeSession()
        viewModelScope.launch {
            authService.authState.collect { state ->
                when (state) {
                    is TdAuthState.WaitOtpCode -> {
                        _otpInput.value = ""
                        startResendCooldown(state.timeoutSeconds)
                    }
                    is TdAuthState.WaitPassword -> {
                        _passwordInput.value = ""
                        cooldownJob?.cancel()
                        _resendCooldownSeconds.value = 0
                    }
                    else -> {
                        cooldownJob?.cancel()
                        _resendCooldownSeconds.value = 0
                    }
                }
            }
        }
    }

    fun updatePhoneInput(value: String) {
        _phoneInput.value = value
    }

    fun applyCountryPrefix(prefix: String) {
        _phoneInput.value = prefix
    }

    fun updateOtpInput(value: String) {
        val maxLen = (authState.value as? TdAuthState.WaitOtpCode)?.codeLength?.coerceAtLeast(5) ?: 6
        _otpInput.value = value.filter { it.isDigit() }.take(maxLen)
    }

    fun updatePasswordInput(value: String) {
        _passwordInput.value = value
    }

    fun submitPhoneNumber() {
        authService.submitPhoneNumber(_phoneInput.value)
    }

    fun submitOtpCode() {
        authService.submitOtpCode(_otpInput.value)
    }

    fun resendOtpCode() {
        if (_resendCooldownSeconds.value > 0) return
        authService.resendOtpCode()
        startResendCooldown(60)
    }

    fun changePhoneNumber() {
        authService.changePhoneNumber()
    }

    fun submitCloudPassword() {
        authService.submitCloudPassword(_passwordInput.value)
    }

    fun retryInitialization() {
        authService.resetAndRestartSession()
    }

    fun updateCustomApiId(value: String) {
        _customApiIdInput.value = value.filter { it.isDigit() }
        _apiSetupErrorMessage.value = null
    }

    fun updateCustomApiHash(value: String) {
        _customApiHashInput.value = value.trim()
        _apiSetupErrorMessage.value = null
    }

    fun setShowApiSetupDialog(show: Boolean) {
        _showApiSetupDialog.value = show
        if (show) {
            val (effId, effHash) = authService.getEffectiveApiCredentials()
            if (_customApiIdInput.value.isBlank() && effId.isNotBlank() && effId != "YOUR_TELEGRAM_API_ID") {
                _customApiIdInput.value = effId
            }
            if (_customApiHashInput.value.isBlank() && effHash.isNotBlank() && effHash != "YOUR_TELEGRAM_API_HASH") {
                _customApiHashInput.value = effHash
            }
            _apiSetupErrorMessage.value = null
        }
    }

    fun saveCustomApiCredentials() {
        val id = _customApiIdInput.value.trim()
        val hash = _customApiHashInput.value.trim()
        val parsedId = id.toIntOrNull()
        if (parsedId == null || parsedId <= 0) {
            _apiSetupErrorMessage.value = "Enter a valid numeric Telegram API ID (e.g. 12345678)."
            return
        }
        if (hash.length < 16) {
            _apiSetupErrorMessage.value = "Enter a valid Telegram API Hash (32-character hex string)."
            return
        }
        viewModelScope.launch {
            authService.saveCustomCredentials(id, hash)
            _showApiSetupDialog.value = false
        }
    }

    fun clearCustomApiCredentials() {
        viewModelScope.launch {
            authService.clearCustomCredentials()
            _customApiIdInput.value = ""
            _customApiHashInput.value = ""
            _showApiSetupDialog.value = false
        }
    }

    private fun startResendCooldown(seconds: Int) {
        cooldownJob?.cancel()
        val initial = seconds.coerceIn(15, 180)
        _resendCooldownSeconds.value = initial
        cooldownJob = viewModelScope.launch {
            var remaining = initial
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _resendCooldownSeconds.value = remaining
            }
        }
    }
}
