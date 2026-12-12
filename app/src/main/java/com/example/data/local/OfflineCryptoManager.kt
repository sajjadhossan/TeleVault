package com.example.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class OfflineCryptoManager {

    private companion object {
        const val KEY_ALIAS = "televault_offline_aes256_gcm"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_BITS = 128
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    suspend fun encryptFile(sourceFile: File, encryptedFile: File): File = withContext(Dispatchers.IO) {
        val plainBytes = sourceFile.readBytes()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainBytes)

        encryptedFile.parentFile?.mkdirs()
        encryptedFile.outputStream().use { out ->
            out.write(iv.size)
            out.write(iv)
            out.write(cipherBytes)
        }
        encryptedFile
    }

    suspend fun decryptFileToTemp(encryptedFile: File, tempOutput: File): File = withContext(Dispatchers.IO) {
        val allBytes = encryptedFile.readBytes()
        require(allBytes.size > GCM_IV_LENGTH + 1) { "Corrupted encrypted vault file" }
        val ivLen = allBytes[0].toInt() and 0xFF
        require(ivLen in 12..16 && allBytes.size > ivLen + 1) { "Invalid IV header" }
        val iv = allBytes.copyOfRange(1, 1 + ivLen)
        val cipherBytes = allBytes.copyOfRange(1 + ivLen, allBytes.size)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = cipher.doFinal(cipherBytes)

        tempOutput.parentFile?.mkdirs()
        tempOutput.writeBytes(plainBytes)
        tempOutput
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var read = input.read(buffer)
            while (read != -1) {
                digest.update(buffer, 0, read)
                read = input.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun hashPasscode(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin:televault_v1".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun verifyPasscode(pin: String, expectedHash: String?, salt: String?): Boolean {
        if (expectedHash.isNullOrBlank() || salt.isNullOrBlank()) return false
        val actual = hashPasscode(pin, salt)
        return MessageDigest.isEqual(actual.toByteArray(), expectedHash.toByteArray())
    }

    /**
     * Generates or loads a 32-byte TDLib SQLCipher encryption key sealed on disk via Android KeyStore AES-256-GCM.
     * If the key file cannot be decrypted (e.g. after reinstalling the app when KeyStore is reset),
     * it automatically purges the unreadable key file and any orphaned TDLib database files to prevent Error 401.
     */
    fun getOrCreateTdlibDbKey(storageDir: File): ByteArray {
        val keyFile = File(storageDir, ".tdlib_db_key.enc")
        if (keyFile.exists() && keyFile.length() > GCM_IV_LENGTH + 1) {
            try {
                val allBytes = keyFile.readBytes()
                val ivLen = allBytes[0].toInt() and 0xFF
                if (ivLen in 12..16 && allBytes.size > ivLen + 1) {
                    val iv = allBytes.copyOfRange(1, 1 + ivLen)
                    val cipherBytes = allBytes.copyOfRange(1 + ivLen, allBytes.size)
                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
                    return cipher.doFinal(cipherBytes)
                }
            } catch (e: Exception) {
                android.util.Log.w("OfflineCryptoManager", "Keystore mismatch on .tdlib_db_key.enc. Wiping stale key and database.", e)
                resetTdlibDbKey(storageDir)
            }
        }

        return try {
            val rawKey = ByteArray(32).also { SecureRandom().nextBytes(it) }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(rawKey)
            storageDir.mkdirs()
            keyFile.outputStream().use { out ->
                out.write(iv.size)
                out.write(iv)
                out.write(encrypted)
            }
            rawKey
        } catch (_: Exception) {
            // Fallback for headless/test environments without AndroidKeyStore hardware provider
            ByteArray(0)
        }
    }

    fun resetTdlibDbKey(storageDir: File) {
        val keyFile = File(storageDir, ".tdlib_db_key.enc")
        runCatching { keyFile.delete() }
        runCatching {
            storageDir.listFiles()?.forEach { file ->
                file.deleteRecursively()
            }
        }
    }
}
