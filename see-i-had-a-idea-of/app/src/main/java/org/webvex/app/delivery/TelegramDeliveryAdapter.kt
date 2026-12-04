package org.webvex.app.delivery

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.webvex.app.data.vault.DecryptedEvidence
import org.webvex.app.data.vault.EvidencePayload
import org.webvex.app.security.InputValidator
import org.webvex.app.security.RedactingLogger
import org.webvex.app.security.SecureConfigStore
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * User-controlled Telegram Bot API adapter using strict modern TLS and input validation.
 */
class TelegramDeliveryAdapter(
    private val secureConfigStore: SecureConfigStore
) : DeliveryAdapter {

    override val id: String = ADAPTER_ID
    override val displayName: String = "Telegram Bot"
    override val isSupportedInMvp: Boolean = true

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.RESTRICTED_TLS))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    override fun isConfigured(): Boolean {
        val secrets = secureConfigStore.load()
        return InputValidator.validateTelegramBotToken(secrets.telegramBotToken).isValid &&
            InputValidator.validateTelegramChatId(secrets.telegramChatId).isValid
    }

    override suspend fun deliver(evidence: DecryptedEvidence): DeliveryResult =
        withContext(Dispatchers.IO) {
            val secrets = secureConfigStore.load()
            val tokenCheck = InputValidator.validateTelegramBotToken(secrets.telegramBotToken)
            if (tokenCheck is InputValidator.ValidationResult.Invalid) {
                return@withContext DeliveryResult.PermanentFailure(tokenCheck.reason)
            }
            val chatCheck = InputValidator.validateTelegramChatId(secrets.telegramChatId)
            if (chatCheck is InputValidator.ValidationResult.Invalid) {
                return@withContext DeliveryResult.PermanentFailure(chatCheck.reason)
            }

            val token = secrets.telegramBotToken.trim()
            val chatId = secrets.telegramChatId.trim()
            val caption = formatAlertText(evidence.payload)

            val frontBytes = evidence.frontPhotoBytes
            val rearBytes = evidence.rearPhotoBytes

            if (frontBytes != null && frontBytes.isNotEmpty()) {
                val primaryResult = sendPhoto(token, chatId, caption, frontBytes, "front.jpg")
                if (primaryResult !is DeliveryResult.Success) {
                    return@withContext primaryResult
                }
                if (rearBytes != null && rearBytes.isNotEmpty()) {
                    return@withContext sendPhoto(
                        token = token,
                        chatId = chatId,
                        caption = "Webvex rear camera (${evidence.payload.eventId.take(8)})",
                        photoBytes = rearBytes,
                        filename = "rear.jpg"
                    )
                }
                return@withContext DeliveryResult.Success
            }

            if (rearBytes != null && rearBytes.isNotEmpty()) {
                return@withContext sendPhoto(token, chatId, caption, rearBytes, "rear.jpg")
            }

            sendMessage(token, chatId, caption)
        }

    suspend fun sendTestPing(): DeliveryResult = withContext(Dispatchers.IO) {
        val secrets = secureConfigStore.load()
        val tokenCheck = InputValidator.validateTelegramBotToken(secrets.telegramBotToken)
        if (tokenCheck is InputValidator.ValidationResult.Invalid) {
            return@withContext DeliveryResult.PermanentFailure(tokenCheck.reason)
        }
        val chatCheck = InputValidator.validateTelegramChatId(secrets.telegramChatId)
        if (chatCheck is InputValidator.ValidationResult.Invalid) {
            return@withContext DeliveryResult.PermanentFailure(chatCheck.reason)
        }
        sendMessage(
            token = secrets.telegramBotToken.trim(),
            chatId = secrets.telegramChatId.trim(),
            text = "Webvex test notification: Telegram delivery is configured and reachable."
        )
    }

    private fun sendMessage(token: String, chatId: String, text: String): DeliveryResult {
        val url = "https://api.telegram.org/bot$token/sendMessage"
        val body = FormBody.Builder()
            .add("chat_id", chatId)
            .add("text", text)
            .build()
        val request = Request.Builder().url(url).post(body).build()
        return executeRequest(request)
    }

    private fun sendPhoto(
        token: String,
        chatId: String,
        caption: String,
        photoBytes: ByteArray,
        filename: String
    ): DeliveryResult {
        val url = "https://api.telegram.org/bot$token/sendPhoto"
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("chat_id", chatId)
            .addFormDataPart("caption", caption.take(1024))
            .addFormDataPart(
                "photo",
                filename,
                photoBytes.toRequestBody("image/jpeg".toMediaType())
            )
            .build()
        val request = Request.Builder().url(url).post(multipart).build()
        return executeRequest(request)
    }

    private fun executeRequest(request: Request): DeliveryResult {
        return try {
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    in 200..299 -> DeliveryResult.Success
                    429, in 500..599 -> DeliveryResult.RetryableFailure(
                        "Telegram API temporary error (HTTP ${response.code})."
                    )
                    else -> DeliveryResult.PermanentFailure(
                        "Telegram API rejected request (HTTP ${response.code}). Check bot token and chat ID."
                    )
                }
            }
        } catch (ex: IOException) {
            RedactingLogger.w("TelegramDeliveryAdapter", "Network failure: ${ex.javaClass.simpleName}")
            DeliveryResult.RetryableFailure("Network unavailable (${ex.javaClass.simpleName}).")
        } catch (ex: Exception) {
            RedactingLogger.e("TelegramDeliveryAdapter", "Unexpected delivery error", ex.javaClass.simpleName)
            DeliveryResult.PermanentFailure(InputValidator.sanitizeErrorMessage(ex.message))
        }
    }

    private fun formatAlertText(payload: EvidencePayload): String {
        val prefix = if (payload.isTestHarnessEvent) "[Webvex Test Harness]" else "[Webvex Alert]"
        val locationLine = if (payload.latitude != null && payload.longitude != null) {
            val acc = payload.accuracyMeters?.let { " (±${it.toInt()}m)" } ?: ""
            "\nLocation: ${"%.5f".format(payload.latitude)}, ${"%.5f".format(payload.longitude)}$acc"
        } else {
            "\nLocation: not attached"
        }
        val notesLine = if (payload.notes.isNotBlank()) "\nNotes: ${payload.notes}" else ""
        return buildString {
            append(prefix)
            append("\nEvent: ").append(payload.triggerType)
            append("\nDevice: ").append(payload.deviceLabel)
            append("\nTime (UTC): ").append(payload.timestampIso)
            append(locationLine)
            append(notesLine)
        }
    }

    companion object {
        const val ADAPTER_ID = "telegram"
    }
}
