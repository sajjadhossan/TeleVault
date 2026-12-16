package com.example

import com.example.data.sync.TelegramFileSyncService
import com.example.data.sync.TelegramSyncState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramSyncServiceTest {

    @Test
    fun serviceConstants_areConfiguredCorrectly() {
        assertEquals("televault_file_sync_channel", TelegramFileSyncService.CHANNEL_ID)
        assertEquals(50501, TelegramFileSyncService.NOTIFICATION_ID)
        assertEquals(50502, TelegramFileSyncService.COMPLETION_NOTIFICATION_ID)
        assertEquals("com.example.televault.action.START_TELEGRAM_SYNC", TelegramFileSyncService.ACTION_START_SYNC)
        assertEquals("com.example.televault.action.STOP_TELEGRAM_SYNC", TelegramFileSyncService.ACTION_STOP_SYNC)
    }

    @Test
    fun syncState_transitionsAndHoldData() {
        val idleState: TelegramSyncState = TelegramSyncState.Idle
        assertEquals(TelegramSyncState.Idle, idleState)

        val connectingState: TelegramSyncState = TelegramSyncState.Connecting
        assertEquals(TelegramSyncState.Connecting, connectingState)

        val syncingState = TelegramSyncState.Syncing(
            currentFileName = "invoice_2026.pdf",
            currentIndex = 2,
            totalCount = 5,
            progressPercent = 0.4f,
            targetChatTitle = "Private Vault Group"
        )
        assertEquals("invoice_2026.pdf", syncingState.currentFileName)
        assertEquals(2, syncingState.currentIndex)
        assertEquals(5, syncingState.totalCount)
        assertEquals(0.4f, syncingState.progressPercent, 0.001f)
        assertEquals("Private Vault Group", syncingState.targetChatTitle)

        val successState = TelegramSyncState.Success(
            syncedCount = 5,
            failedCount = 0,
            message = "All documents synchronized"
        )
        assertEquals(5, successState.syncedCount)
        assertEquals(0, successState.failedCount)

        val errorState = TelegramSyncState.Error("Network timeout connecting to MTProto")
        assertEquals("Network timeout connecting to MTProto", errorState.message)
    }

    @Test
    fun customApiCredentialsValidation_detectsValidAndInvalidCredentials() {
        fun isValid(id: String, hash: String): Boolean {
            val parsedId = id.trim().toIntOrNull()
            val cleanHash = hash.trim()
            return parsedId != null &&
                parsedId > 0 &&
                id.trim() != "YOUR_TELEGRAM_API_ID" &&
                cleanHash.isNotBlank() &&
                cleanHash != "YOUR_TELEGRAM_API_HASH" &&
                cleanHash.length >= 16
        }

        // Valid custom credentials
        assertTrue(isValid("12345678", "0123456789abcdef0123456789abcdef"))
        assertTrue(isValid("99999", "a1b2c3d4e5f6a1b2"))

        // Invalid: missing or placeholder ID
        assertFalse(isValid("YOUR_TELEGRAM_API_ID", "0123456789abcdef0123456789abcdef"))
        assertFalse(isValid("", "0123456789abcdef0123456789abcdef"))
        assertFalse(isValid("-12", "0123456789abcdef0123456789abcdef"))
        assertFalse(isValid("abc", "0123456789abcdef0123456789abcdef"))

        // Invalid: missing or short hash
        assertFalse(isValid("12345678", "YOUR_TELEGRAM_API_HASH"))
        assertFalse(isValid("12345678", ""))
        assertFalse(isValid("12345678", "short123"))
    }

    @Test
    fun apiCredentialsResolution_prioritizesCustomOverBuildConfig() {
        fun resolveCredentials(
            customId: String?,
            customHash: String?,
            buildConfigId: String,
            buildConfigHash: String
        ): Pair<String, String> {
            val cId = customId?.trim().orEmpty()
            val cHash = customHash?.trim().orEmpty()
            val id = if (cId.isNotBlank()) cId else buildConfigId.trim()
            val hash = if (cHash.isNotBlank()) cHash else buildConfigHash.trim()
            return id to hash
        }

        // Both custom provided
        val customResolved = resolveCredentials(
            customId = "87654321",
            customHash = "fedcba9876543210fedcba9876543210",
            buildConfigId = "11111111",
            buildConfigHash = "00000000000000000000000000000000"
        )
        assertEquals("87654321", customResolved.first)
        assertEquals("fedcba9876543210fedcba9876543210", customResolved.second)

        // Custom empty falls back to BuildConfig
        val fallbackResolved = resolveCredentials(
            customId = null,
            customHash = "",
            buildConfigId = "11111111",
            buildConfigHash = "00000000000000000000000000000000"
        )
        assertEquals("11111111", fallbackResolved.first)
        assertEquals("00000000000000000000000000000000", fallbackResolved.second)
    }
}
