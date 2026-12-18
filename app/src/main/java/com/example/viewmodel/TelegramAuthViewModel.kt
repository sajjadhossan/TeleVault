package com.example.viewmodel

import androidx.lifecycle.ViewModel
import com.example.data.telegram.TelegramAccountInfo
import com.example.data.telegram.TelegramAuthService
import kotlinx.coroutines.flow.StateFlow

class TelegramAuthViewModel(
    private val authService: TelegramAuthService
) : ViewModel() {
    val authState = authService.authState

    fun setPhoneNumber(phone: String) {
        authService.setPhoneNumber(phone)
    }

    fun verifyCode(code: String) {
        authService.verifyCode(code)
    }

    fun verifyPassword(password: String) {
        authService.verifyPassword(password)
    }

    fun logout() {
        authService.logout()
    }
}
