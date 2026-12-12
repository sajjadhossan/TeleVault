package com.example

import com.example.data.telegram.TelegramAccountInfo
import com.example.data.telegram.TelegramAuthService
import org.drinkless.tdlib.TdApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramAuthServiceTest {

    @Test
    fun normalizeAndValidatePhone_acceptsStandardE164WithFormatting() {
        val result = TelegramAuthService.normalizeAndValidatePhone(" +880 1712-345678 ")
        assertTrue(result.isSuccess)
        assertEquals("+8801712345678", result.getOrNull())
    }

    @Test
    fun normalizeAndValidatePhone_convertsDoubleZeroPrefixToPlus() {
        val result = TelegramAuthService.normalizeAndValidatePhone("001 (555) 123-4567")
        assertTrue(result.isSuccess)
        assertEquals("+15551234567", result.getOrNull())
    }

    @Test
    fun normalizeAndValidatePhone_rejectsInvalidShortOrMissingCountryCode() {
        assertTrue(TelegramAuthService.normalizeAndValidatePhone("01712345678").isFailure)
        assertTrue(TelegramAuthService.normalizeAndValidatePhone("+123").isFailure)
        assertTrue(TelegramAuthService.normalizeAndValidatePhone("").isFailure)
    }

    @Test
    fun validateOtpCode_extractsDigitsAndEnforcesLength() {
        val valid = TelegramAuthService.validateOtpCode("12-345", expectedLength = 5)
        assertTrue(valid.isSuccess)
        assertEquals("12345", valid.getOrNull())

        val tooShort = TelegramAuthService.validateOtpCode("123", expectedLength = 5)
        assertTrue(tooShort.isFailure)
    }

    @Test
    fun telegramAccountInfo_masksPhoneAndBuildsOwnerKey() {
        val account = TelegramAccountInfo(
            userId = 987654321L,
            displayName = "Test User",
            phoneNumber = "8801712345678",
            username = "@testuser",
            savedMessagesChatId = 987654321L
        )
        assertEquals("tg_987654321", account.ownerKey)
        assertEquals("+880***5678", account.maskedPhone)
    }

    @Test
    fun mapTdSession_mapsFieldsSafely() {
        val tdSession = TdApi.Session().apply {
            id = 42L
            isCurrent = true
            deviceModel = "Pixel 9"
            platform = "Android"
            systemVersion = "15"
            applicationName = "TeleVault"
            applicationVersion = "1.0"
            ipAddress = "103.10.20.30"
            location = "Dhaka, Bangladesh"
            logInDate = 1700000000
            lastActiveDate = 1700001000
        }
        val mapped = TelegramAuthService.mapTdSession(tdSession)
        assertEquals(42L, mapped.id)
        assertTrue(mapped.isCurrent)
        assertEquals("Pixel 9", mapped.deviceModel)
        assertEquals("Dhaka, Bangladesh", mapped.location)
    }
}
