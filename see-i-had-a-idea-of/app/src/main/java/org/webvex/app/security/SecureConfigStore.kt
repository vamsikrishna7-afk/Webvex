package org.webvex.app.security

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Encrypted local configuration store for sensitive tokens and PBKDF2-salted local PIN hashes.
 * Stored inside private app files encrypted with [KeystoreCryptoManager].
 */
class SecureConfigStore(
    private val context: Context,
    private val cryptoManager: KeystoreCryptoManager
) {
    private val configFile: File
        get() = File(context.filesDir, CONFIG_FILE_NAME)

    private val lock = Any()
    private val secureRandom = SecureRandom()

    data class SecretSettings(
        val telegramBotToken: String = "",
        val telegramChatId: String = "",
        val pinHashHex: String = "",
        val pinSaltHex: String = ""
    ) {
        val hasPin: Boolean
            get() = pinHashHex.isNotEmpty() && pinSaltHex.isNotEmpty()

        val hasTelegramCredentials: Boolean
            get() = telegramBotToken.isNotBlank() && telegramChatId.isNotBlank()
    }

    fun load(): SecretSettings = synchronized(lock) {
        if (!configFile.exists()) return SecretSettings()
        return try {
            val raw = configFile.readBytes()
            val jsonStr = cryptoManager.decryptString(raw)
            val json = JSONObject(jsonStr)
            SecretSettings(
                telegramBotToken = json.optString(KEY_TG_TOKEN, ""),
                telegramChatId = json.optString(KEY_TG_CHAT_ID, ""),
                pinHashHex = json.optString(KEY_PIN_HASH, ""),
                pinSaltHex = json.optString(KEY_PIN_SALT, "")
            )
        } catch (ex: Exception) {
            RedactingLogger.e("SecureConfigStore", "Failed to read encrypted config", ex.javaClass.simpleName)
            SecretSettings()
        }
    }

    fun saveTelegramCredentials(botToken: String, chatId: String) = synchronized(lock) {
        val current = load()
        saveInternal(
            current.copy(
                telegramBotToken = botToken.trim(),
                telegramChatId = chatId.trim()
            )
        )
    }

    fun clearTelegramCredentials() = synchronized(lock) {
        val current = load()
        saveInternal(current.copy(telegramBotToken = "", telegramChatId = ""))
    }

    fun setLocalPin(pin: String) = synchronized(lock) {
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val hash = pbkdf2(pin.toCharArray(), salt)
        try {
            val current = load()
            saveInternal(
                current.copy(
                    pinHashHex = hash.toHex(),
                    pinSaltHex = salt.toHex()
                )
            )
        } finally {
            EncryptedEnvelope.wipe(salt)
            EncryptedEnvelope.wipe(hash)
        }
    }

    fun verifyLocalPin(candidate: String): Boolean = synchronized(lock) {
        val current = load()
        if (!current.hasPin) return false
        val salt = current.pinSaltHex.hexToBytesOrNull() ?: return false
        val expected = current.pinHashHex.hexToBytesOrNull() ?: return false
        val actual = pbkdf2(candidate.toCharArray(), salt)
        return try {
            EncryptedEnvelope.constantTimeEquals(expected, actual)
        } finally {
            EncryptedEnvelope.wipe(salt)
            EncryptedEnvelope.wipe(expected)
            EncryptedEnvelope.wipe(actual)
        }
    }

    fun clearLocalPin() = synchronized(lock) {
        val current = load()
        saveInternal(current.copy(pinHashHex = "", pinSaltHex = ""))
    }

    fun wipeAllSecrets() = synchronized(lock) {
        if (configFile.exists()) {
            configFile.delete()
        }
    }

    private fun saveInternal(settings: SecretSettings) {
        val json = JSONObject().apply {
            put(KEY_TG_TOKEN, settings.telegramBotToken)
            put(KEY_TG_CHAT_ID, settings.telegramChatId)
            put(KEY_PIN_HASH, settings.pinHashHex)
            put(KEY_PIN_SALT, settings.pinSaltHex)
        }
        val encrypted = cryptoManager.encryptString(json.toString())
        val tempFile = File(context.filesDir, "$CONFIG_FILE_NAME.tmp")
        tempFile.writeBytes(encrypted)
        if (!tempFile.renameTo(configFile)) {
            configFile.writeBytes(encrypted)
            tempFile.delete()
        }
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToBytesOrNull(): ByteArray? {
        if (length % 2 != 0 || isEmpty()) return null
        return try {
            ByteArray(length / 2) { i ->
                substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }

    companion object {
        private const val CONFIG_FILE_NAME = "secure_config.enc"
        private const val KEY_TG_TOKEN = "tg_bot_token"
        private const val KEY_TG_CHAT_ID = "tg_chat_id"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val PBKDF2_ITERATIONS = 120_000
        private const val PBKDF2_KEY_BITS = 256
        private const val SALT_BYTES = 16
    }
}
