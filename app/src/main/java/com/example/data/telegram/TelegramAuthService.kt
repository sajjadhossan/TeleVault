package com.example.data.telegram

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.drinkless.tdlib.TdApi

data class TelegramDeviceSession(
    val id: Long,
    val isCurrent: Boolean,
    val deviceModel: String,
    val platform: String,
    val systemVersion: String,
    val applicationName: String,
    val applicationVersion: String,
    val ipAddress: String,
    val location: String,
    val lastActiveEpochSec: Long,
    val logInEpochSec: Long
)

/**
 * High-level Telegram Authentication & Session Management service backed by TDLib (MTProto).
 *
 * Responsibilities:
 * - Phone number E.164 normalization, validation, and OTP dispatch (`SetAuthenticationPhoneNumber`)
 * - OTP verification (`CheckAuthenticationCode`) and resend (`ResendAuthenticationCode`)
 * - 2FA Cloud Password verification (`CheckAuthenticationPassword`)
 * - Encrypted local session persistence, connection telemetry, active device listing
 *   (`GetActiveSessions`), remote session revocation (`TerminateSession`,
 *   `TerminateAllOtherSessions`), and clean sign-out (`LogOut`).
 */
class TelegramAuthService(
    private val tdLibManager: TdLibClientManager
) {
    companion object {
        private val E164_REGEX = Regex("^\\+[1-9]\\d{6,14}$")

        @Volatile
        private var INSTANCE: TelegramAuthService? = null

        fun getInstance(context: Context): TelegramAuthService {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: TelegramAuthService(
                    TdLibClientManager.getInstance(context.applicationContext)
                ).also { INSTANCE = it }
            }
        }

        fun normalizeAndValidatePhone(rawPhone: String): Result<String> {
            val cleaned = rawPhone
                .trim()
                .replace(" ", "")
                .replace("-", "")
                .replace("(", "")
                .replace(")", "")
            val normalized = if (cleaned.startsWith("00")) "+${cleaned.drop(2)}" else cleaned
            if (!E164_REGEX.matches(normalized)) {
                return Result.failure(
                    IllegalArgumentException(
                        "Enter a valid international phone number with country code (e.g. +88017XXXXXXXX)."
                    )
                )
            }
            return Result.success(normalized)
        }

        fun validateOtpCode(rawCode: String, expectedLength: Int = 5): Result<String> {
            val digits = rawCode.filter { it.isDigit() }
            val minLen = expectedLength.coerceIn(4, 8)
            if (digits.length < minLen) {
                return Result.failure(
                    IllegalArgumentException("Enter the $minLen-digit verification code sent to Telegram.")
                )
            }
            return Result.success(digits)
        }

        internal fun mapTdSession(session: TdApi.Session): TelegramDeviceSession =
            TelegramDeviceSession(
                id = session.id,
                isCurrent = session.isCurrent,
                deviceModel = session.deviceModel.orEmpty().ifBlank { "Telegram Device" },
                platform = session.platform.orEmpty().ifBlank { "Unknown" },
                systemVersion = session.systemVersion.orEmpty(),
                applicationName = session.applicationName.orEmpty().ifBlank { "Telegram Client" },
                applicationVersion = session.applicationVersion.orEmpty(),
                ipAddress = session.ipAddress.orEmpty(),
                location = session.location.orEmpty().ifBlank { "Unknown location" },
                lastActiveEpochSec = session.lastActiveDate.toLong(),
                logInEpochSec = session.logInDate.toLong()
            )
    }

    val authState: StateFlow<TdAuthState> = tdLibManager.authState
    val connectionState: StateFlow<TdConnectionState> = tdLibManager.connectionState
    val isSubmitting: StateFlow<Boolean> = tdLibManager.isSubmittingAuth

    private val _activeSessions = MutableStateFlow<List<TelegramDeviceSession>>(emptyList())
    val activeSessions: StateFlow<List<TelegramDeviceSession>> = _activeSessions.asStateFlow()

    private val _isLoadingSessions = MutableStateFlow(false)
    val isLoadingSessions: StateFlow<Boolean> = _isLoadingSessions.asStateFlow()

    private val _inactiveSessionTtlDays = MutableStateFlow(180)
    val inactiveSessionTtlDays: StateFlow<Int> = _inactiveSessionTtlDays.asStateFlow()

    fun initializeSession() {
        tdLibManager.startIfNeeded()
    }

    fun resetAndRestartSession() {
        tdLibManager.resetAndRestart()
    }

    fun submitPhoneNumber(rawPhone: String) {
        val validated = normalizeAndValidatePhone(rawPhone)
        validated.fold(
            onSuccess = { normalized -> tdLibManager.submitPhoneNumber(normalized) },
            onFailure = { err ->
                tdLibManager.setPhoneValidationError(
                    err.message ?: "Invalid phone number format."
                )
            }
        )
    }

    fun submitOtpCode(rawCode: String) {
        val expectedLength = (authState.value as? TdAuthState.WaitOtpCode)?.codeLength ?: 5
        val validated = validateOtpCode(rawCode, expectedLength)
        validated.fold(
            onSuccess = { cleanCode -> tdLibManager.submitOtpCode(cleanCode) },
            onFailure = { err ->
                tdLibManager.setOtpValidationError(
                    err.message ?: "Enter the verification code sent to Telegram."
                )
            }
        )
    }

    fun resendOtpCode() {
        tdLibManager.resendOtpCode()
    }

    fun changePhoneNumber() {
        tdLibManager.returnToPhoneEntry()
    }

    fun submitCloudPassword(password: String) {
        if (password.isBlank()) {
            tdLibManager.setPasswordValidationError("Please enter your Telegram 2FA cloud password.")
            return
        }
        tdLibManager.submitPassword(password)
    }

    suspend fun refreshActiveSessions(): Result<List<TelegramDeviceSession>> {
        if (authState.value !is TdAuthState.Ready) {
            return Result.failure(IllegalStateException("Telegram session is not authenticated."))
        }
        _isLoadingSessions.value = true
        return try {
            val response = tdLibManager.sendRequest(TdApi.GetActiveSessions())
            when (response) {
                is TdApi.Sessions -> {
                    val mapped = response.sessions
                        .orEmpty()
                        .map { mapTdSession(it) }
                        .sortedWith(
                            compareByDescending<TelegramDeviceSession> { it.isCurrent }
                                .thenByDescending { it.lastActiveEpochSec }
                        )
                    _activeSessions.value = mapped
                    if (response.inactiveSessionTtlDays > 0) {
                        _inactiveSessionTtlDays.value = response.inactiveSessionTtlDays
                    }
                    Result.success(mapped)
                }
                is TdApi.Error -> Result.failure(IllegalStateException(tdLibManager.mapTdError(response)))
                else -> Result.failure(IllegalStateException("Unable to load active Telegram sessions."))
            }
        } finally {
            _isLoadingSessions.value = false
        }
    }

    suspend fun terminateSession(sessionId: Long): Result<Unit> {
        if (authState.value !is TdAuthState.Ready) {
            return Result.failure(IllegalStateException("Telegram session is not authenticated."))
        }
        val response = tdLibManager.sendRequest(TdApi.TerminateSession(sessionId))
        return when (response) {
            is TdApi.Ok -> {
                _activeSessions.value = _activeSessions.value.filterNot { it.id == sessionId }
                Result.success(Unit)
            }
            is TdApi.Error -> Result.failure(IllegalStateException(tdLibManager.mapTdError(response)))
            else -> Result.failure(IllegalStateException("Failed to terminate session."))
        }
    }

    suspend fun terminateAllOtherSessions(): Result<Unit> {
        if (authState.value !is TdAuthState.Ready) {
            return Result.failure(IllegalStateException("Telegram session is not authenticated."))
        }
        val response = tdLibManager.sendRequest(TdApi.TerminateAllOtherSessions())
        return when (response) {
            is TdApi.Ok -> {
                _activeSessions.value = _activeSessions.value.filter { it.isCurrent }
                Result.success(Unit)
            }
            is TdApi.Error -> Result.failure(IllegalStateException(tdLibManager.mapTdError(response)))
            else -> Result.failure(IllegalStateException("Failed to terminate other sessions."))
        }
    }

    fun logOutSession() {
        _activeSessions.value = emptyList()
        tdLibManager.logOut()
    }

    suspend fun saveCustomCredentials(apiId: String, apiHash: String) {
        tdLibManager.updateCustomCredentials(apiId, apiHash)
    }

    suspend fun clearCustomCredentials() {
        tdLibManager.clearCustomCredentials()
    }

    fun getEffectiveApiCredentials(): Pair<String, String> = tdLibManager.getEffectiveApiCredentials()
}
