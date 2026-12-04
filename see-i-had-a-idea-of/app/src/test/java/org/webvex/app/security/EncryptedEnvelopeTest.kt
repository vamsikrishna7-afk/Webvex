package org.webvex.app.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EncryptedEnvelopeTest {

    @Test
    fun encodeDecode_roundTripsEnvelope() {
        val iv = ByteArray(12) { (it + 1).toByte() }
        val cipher = byteArrayOf(10, 20, 30, 40, 50)
        val original = EncryptedEnvelope(
            version = EncryptedEnvelope.CURRENT_VERSION,
            iv = iv,
            ciphertext = cipher
        )

        val encoded = original.encode()
        val decoded = EncryptedEnvelope.decode(encoded)

        assertEquals(original.version, decoded.version)
        assertArrayEquals(original.iv, decoded.iv)
        assertArrayEquals(original.ciphertext, decoded.ciphertext)
    }

    @Test(expected = IllegalArgumentException::class)
    fun decode_rejectsUnsupportedVersion() {
        val raw = byteArrayOf(99, 12) + ByteArray(12) + byteArrayOf(1, 2, 3)
        EncryptedEnvelope.decode(raw)
    }

    @Test(expected = IllegalArgumentException::class)
    fun decode_rejectsTruncatedPayload() {
        EncryptedEnvelope.decode(byteArrayOf(1, 12, 0))
    }

    @Test
    fun constantTimeEquals_andWipe_behaveCorrectly() {
        val a = byteArrayOf(1, 2, 3, 4)
        val b = byteArrayOf(1, 2, 3, 4)
        val c = byteArrayOf(1, 2, 3, 5)

        assertTrue(EncryptedEnvelope.constantTimeEquals(a, b))
        assertFalse(EncryptedEnvelope.constantTimeEquals(a, c))

        EncryptedEnvelope.wipe(a)
        assertArrayEquals(byteArrayOf(0, 0, 0, 0), a)
    }
}
