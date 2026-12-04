package org.webvex.app.data.vault

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.webvex.app.security.EncryptedEnvelope
import org.webvex.app.security.KeystoreCryptoManager
import org.webvex.app.security.RedactingLogger
import java.io.ByteArrayOutputStream
import java.io.File

data class StoredVaultPaths(
    val metadataRelativePath: String,
    val frontPhotoRelativePath: String?,
    val rearPhotoRelativePath: String?
)

data class DecryptedEvidence(
    val payload: EvidencePayload,
    val frontPhotoBytes: ByteArray?,
    val rearPhotoBytes: ByteArray?
)

/**
 * Local Android Keystore-encrypted evidence vault stored inside app-private [filesDir]/vault.
 * Every metadata file and camera JPEG is encrypted with AES-256-GCM before hitting disk.
 */
class EncryptedEvidenceVault(
    private val context: Context,
    private val cryptoManager: KeystoreCryptoManager
) {
    private val vaultRoot: File
        get() = File(context.filesDir, VAULT_DIR_NAME).apply { mkdirs() }

    fun storeEncryptedEvent(
        payload: EvidencePayload,
        frontPhotoJpeg: ByteArray?,
        rearPhotoJpeg: ByteArray?
    ): StoredVaultPaths {
        val safeEventDirName = sanitizeEventId(payload.eventId)
        val eventDir = File(vaultRoot, safeEventDirName).apply { mkdirs() }

        val metadataRel = "$safeEventDirName/$METADATA_FILE"
        val metadataFile = File(eventDir, METADATA_FILE)
        metadataFile.writeBytes(cryptoManager.encryptString(payload.toJsonString()))

        var frontRel: String? = null
        if (frontPhotoJpeg != null && frontPhotoJpeg.isNotEmpty()) {
            frontRel = "$safeEventDirName/$FRONT_PHOTO_FILE"
            File(eventDir, FRONT_PHOTO_FILE).writeBytes(cryptoManager.encrypt(frontPhotoJpeg))
        }

        var rearRel: String? = null
        if (rearPhotoJpeg != null && rearPhotoJpeg.isNotEmpty()) {
            rearRel = "$safeEventDirName/$REAR_PHOTO_FILE"
            File(eventDir, REAR_PHOTO_FILE).writeBytes(cryptoManager.encrypt(rearPhotoJpeg))
        }

        return StoredVaultPaths(
            metadataRelativePath = metadataRel,
            frontPhotoRelativePath = frontRel,
            rearPhotoRelativePath = rearRel
        )
    }

    fun decryptEvent(
        metadataRelativePath: String,
        frontPhotoRelativePath: String?,
        rearPhotoRelativePath: String?
    ): DecryptedEvidence? {
        return try {
            val metadataFile = resolveSafeVaultFile(metadataRelativePath) ?: return null
            if (!metadataFile.exists()) return null
            val payloadJson = cryptoManager.decryptString(metadataFile.readBytes())
            val payload = EvidencePayload.fromJsonString(payloadJson)

            val frontBytes = frontPhotoRelativePath?.let { rel ->
                resolveSafeVaultFile(rel)?.takeIf { it.exists() }?.let {
                    cryptoManager.decrypt(it.readBytes())
                }
            }
            val rearBytes = rearPhotoRelativePath?.let { rel ->
                resolveSafeVaultFile(rel)?.takeIf { it.exists() }?.let {
                    cryptoManager.decrypt(it.readBytes())
                }
            }

            DecryptedEvidence(
                payload = payload,
                frontPhotoBytes = frontBytes,
                rearPhotoBytes = rearBytes
            )
        } catch (ex: Exception) {
            RedactingLogger.e(
                "EncryptedEvidenceVault",
                "Failed decrypting vault event",
                ex.javaClass.simpleName
            )
            null
        }
    }

    fun deleteEvent(eventId: String) {
        val dir = File(vaultRoot, sanitizeEventId(eventId))
        if (dir.exists()) {
            overwriteAndDeleteTree(dir)
        }
    }

    fun wipeVault() {
        if (vaultRoot.exists()) {
            overwriteAndDeleteTree(vaultRoot)
            vaultRoot.mkdirs()
        }
    }

    /**
     * Generates a synthetic test card JPEG for the fake-event test harness
     * so encryption, local preview, and delivery can be tested without camera hardware.
     */
    fun generateSyntheticTestJpeg(eventId: String, timestampIso: String): ByteArray? {
        return try {
            val bitmap = Bitmap.createBitmap(480, 270, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.rgb(24, 28, 46))

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(129, 140, 248)
                textSize = 26f
            }
            canvas.drawText("WEBVEX TEST HARNESS", 28f, 64f, paint)

            paint.color = Color.WHITE
            paint.textSize = 18f
            canvas.drawText("Synthetic evidence sample (no camera used)", 28f, 112f, paint)
            canvas.drawText("Event: ${eventId.take(12)}", 28f, 152f, paint)
            canvas.drawText("UTC: $timestampIso", 28f, 188f, paint)
            canvas.drawText("Encrypted locally with Android Keystore", 28f, 224f, paint)

            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, output)
            bitmap.recycle()
            output.toByteArray()
        } catch (_: Throwable) {
            null
        }
    }

    private fun resolveSafeVaultFile(relativePath: String): File? {
        val candidate = File(vaultRoot, relativePath).canonicalFile
        val rootCanonical = vaultRoot.canonicalFile
        return if (candidate.path.startsWith(rootCanonical.path + File.separator)) {
            candidate
        } else {
            null
        }
    }

    private fun sanitizeEventId(eventId: String): String =
        eventId.replace(Regex("[^A-Za-z0-9_-]"), "_")

    private fun overwriteAndDeleteTree(target: File) {
        if (target.isDirectory) {
            target.listFiles()?.forEach { overwriteAndDeleteTree(it) }
        } else if (target.isFile) {
            try {
                val len = target.length().toInt().coerceAtMost(256 * 1024)
                if (len > 0) {
                    val zeros = ByteArray(len)
                    target.writeBytes(zeros)
                    EncryptedEnvelope.wipe(zeros)
                }
            } catch (_: Exception) {
                // Best-effort overwrite before unlink
            }
        }
        target.delete()
    }

    companion object {
        private const val VAULT_DIR_NAME = "vault"
        private const val METADATA_FILE = "metadata.enc"
        private const val FRONT_PHOTO_FILE = "front.jpg.enc"
        private const val REAR_PHOTO_FILE = "rear.jpg.enc"
    }
}
