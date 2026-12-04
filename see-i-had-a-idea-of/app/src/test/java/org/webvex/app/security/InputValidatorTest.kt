package org.webvex.app.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputValidatorTest {

    @Test
    fun validateTelegramBotToken_acceptsValidFormat_andRejectsMalformed() {
        val validToken = "123456789:ABCDEFGHIJKLMNOPQRSTUVWXYZabcdef1234"
        assertTrue(InputValidator.validateTelegramBotToken(validToken).isValid)
        assertFalse(InputValidator.validateTelegramBotToken("").isValid)
        assertFalse(InputValidator.validateTelegramBotToken("not-a-token").isValid)
        assertFalse(InputValidator.validateTelegramBotToken("123456789:has spaces in token string").isValid)
    }

    @Test
    fun validateTelegramChatId_acceptsNumericGroupAndChannelUsernames() {
        assertTrue(InputValidator.validateTelegramChatId("123456789").isValid)
        assertTrue(InputValidator.validateTelegramChatId("-1001234567890").isValid)
        assertTrue(InputValidator.validateTelegramChatId("@webvex_alerts").isValid)
        assertFalse(InputValidator.validateTelegramChatId("abc").isValid)
        assertFalse(InputValidator.validateTelegramChatId("@1bad").isValid)
    }

    @Test
    fun validatePin_rejectsWeakPatterns() {
        assertFalse(InputValidator.validatePin("12345").isValid)
        assertFalse(InputValidator.validatePin("111111").isValid)
        assertFalse(InputValidator.validatePin("123456").isValid)
        assertFalse(InputValidator.validatePin("654321").isValid)
        assertFalse(InputValidator.validatePin("12 3456").isValid)
        assertTrue(InputValidator.validatePin("482915").isValid)
    }

    @Test
    fun sanitizeErrorMessage_redactsBotTokens() {
        val leaked = "Failed calling https://api.telegram.org/bot123456789:ABCDEFGHIJKLMNOPQRSTUVWXYZabcdef1234/sendMessage"
        val sanitized = InputValidator.sanitizeErrorMessage(leaked)
        assertFalse(sanitized.contains("ABCDEFGHIJKLMNOPQRSTUVWXYZ"))
        assertTrue(sanitized.contains("[REDACTED_TOKEN]"))
    }
}
