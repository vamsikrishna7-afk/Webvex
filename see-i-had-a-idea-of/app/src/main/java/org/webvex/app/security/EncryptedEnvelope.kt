package org.webvex.app.security

import java.nio.ByteBuffer

/**
 * Binary envelope framing encrypted payloads:
 * [1-byte version][1-byte IV length][IV bytes][ciphertext + GCM auth tag].
 */
data class EncryptedEnvelope(
    val version: Byte,
    val iv: ByteArray,
    val ciphertext: ByteArray
) {
    fun encode(): ByteArray {
        require(iv.isNotEmpty() && iv.size <= 32) { "Invalid IV size: ${iv.size}" }
        require(ciphertext.isNotEmpty()) { "Ciphertext cannot be empty" }
        val buffer = ByteBuffer.allocate(2 + iv.size + ciphertext.size)
        buffer.put(version)
        buffer.put(iv.size.toByte())
        buffer.put(iv)
        buffer.put(ciphertext)
        return buffer.array()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EncryptedEnvelope) return false
        return version == other.version &&
            constantTimeEquals(iv, other.iv) &&
            constantTimeEquals(ciphertext, other.ciphertext)
    }

    override fun hashCode(): Int {
        var result = version.toInt()
        result = 31 * result + iv.contentHashCode()
        result = 31 * result + ciphertext.contentHashCode()
        return result
    }

    companion object {
        const val CURRENT_VERSION: Byte = 1

        fun decode(raw: ByteArray): EncryptedEnvelope {
            require(raw.size >= 4) { "Encrypted payload is truncated" }
            val version = raw[0]
            require(version == CURRENT_VERSION) { "Unsupported envelope version: $version" }
            val ivLength = raw[1].toInt() and 0xFF
            require(ivLength in 12..32) { "Unexpected IV length: $ivLength" }
            require(raw.size > 2 + ivLength) { "Encrypted payload missing ciphertext" }

            val iv = raw.copyOfRange(2, 2 + ivLength)
            val ciphertext = raw.copyOfRange(2 + ivLength, raw.size)
            return EncryptedEnvelope(version = version, iv = iv, ciphertext = ciphertext)
        }

        fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
            if (a.size != b.size) return false
            var diff = 0
            for (i in a.indices) {
                diff = diff or (a[i].toInt() xor b[i].toInt())
            }
            return diff == 0
        }

        fun wipe(bytes: ByteArray?) {
            bytes?.fill(0)
        }
    }
}
