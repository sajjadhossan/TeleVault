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

    private var cooldownJob: Job? = null

    init {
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
