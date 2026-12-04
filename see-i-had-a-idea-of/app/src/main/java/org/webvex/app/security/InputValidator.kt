package org.webvex.app.security

/**
 * Pure-Kotlin input validation and error-message redaction for user-supplied credentials.
 */
object InputValidator {
    private val telegramTokenRegex = Regex("""^\d{6,15}:[A-Za-z0-9_-]{30,64}$""")
    private val telegramNumericChatRegex = Regex("""^-?\d{5,20}$""")
    private val telegramUsernameChatRegex = Regex("""^@[A-Za-z][A-Za-z0-9_]{3,31}$""")
    private val tokenRedactionRegex =
    Regex("""(?<![A-Za-z0-9_])(?:bot)?\d{6,15}:[A-Za-z0-9_-]{20,}(?![A-Za-z0-9_])""")
    sealed class ValidationResult {
        data object Valid : ValidationResult()
        data class Invalid(val reason: String) : ValidationResult()

        val isValid: Boolean get() = this is Valid
    }

    fun validateTelegramBotToken(token: String): ValidationResult {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult.Invalid("Bot token cannot be empty.")
        }
        if (trimmed.any { it.isWhitespace() }) {
            return ValidationResult.Invalid("Bot token must not contain whitespace.")
        }
        if (!telegramTokenRegex.matches(trimmed)) {
            return ValidationResult.Invalid(
                "Invalid Telegram bot token format (expected digits:secret from @BotFather)."
            )
        }
        return ValidationResult.Valid
    }

    fun validateTelegramChatId(chatId: String): ValidationResult {
        val trimmed = chatId.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult.Invalid("Chat ID cannot be empty.")
        }
        if (telegramNumericChatRegex.matches(trimmed) || telegramUsernameChatRegex.matches(trimmed)) {
            return ValidationResult.Valid
        }
        return ValidationResult.Invalid(
            "Chat ID must be a numeric ID (e.g. 123456789 or -100...) or @channel_username."
        )
    }

    fun validatePin(pin: String): ValidationResult {
        if (pin.length !in 6..12) {
            return ValidationResult.Invalid("PIN must be between 6 and 12 characters.")
        }
        if (pin.any { it.isWhitespace() }) {
            return ValidationResult.Invalid("PIN cannot contain whitespace.")
        }
        if (pin.toSet().size <= 1) {
            return ValidationResult.Invalid("PIN cannot repeat a single character.")
        }
        if (isSimpleSequence(pin)) {
            return ValidationResult.Invalid("PIN is too predictable (avoid simple sequences).")
        }
        return ValidationResult.Valid
    }

    fun sanitizeErrorMessage(message: String?): String {
        if (message.isNullOrBlank()) return "Unknown error"
        return tokenRedactionRegex.replace(message, "[REDACTED_TOKEN]")
            .take(200)
    }

    private fun isSimpleSequence(pin: String): Boolean {
        if (pin.length < 4) return false
        var ascending = true
        var descending = true
        for (i in 1 until pin.length) {
            val diff = pin[i].code - pin[i - 1].code
            if (diff != 1) ascending = false
            if (diff != -1) descending = false
        }
        return ascending || descending
    }
}
