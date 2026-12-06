package at.trakuna.app.data

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Portable, passphrase-protected backup envelope.
 *
 * The passphrase derives a temporary AES-256 key using PBKDF2-HMAC-SHA256.
 * Each export has a fresh 128-bit salt and 96-bit GCM nonce. GCM authenticates
 * both the format context and the complete encrypted payload.
 */
object BackupEncryption {
    const val MIN_PASSPHRASE_LENGTH = 12
    const val MAX_PASSPHRASE_LENGTH = 128
    const val MAX_PLAINTEXT_BYTES = 2_900_000
    const val MAX_BACKUP_BYTES = 4 * 1024 * 1024

    private const val PREFIX = "TRAKUNA-ENCRYPTED-BACKUP-V1:"
    private const val KDF = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 600_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val VERSION: Byte = 1
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private val aad = "TRAKUNA_BACKUP_ENVELOPE:v1:PBKDF2WithHmacSHA256:600000".toByteArray(StandardCharsets.UTF_8)

    fun encrypt(plainText: String, passphrase: CharArray): String {
        var salt: ByteArray? = null
        var iv: ByteArray? = null
        var plain: ByteArray? = null
        var encrypted: ByteArray? = null
        var envelope: ByteArray? = null
        try {
            validatePassphrase(passphrase)
            plain = plainText.toByteArray(StandardCharsets.UTF_8)
            require(plain.size <= MAX_PLAINTEXT_BYTES) { "Sicherung ist größer als 2,9 MB." }

            salt = ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes)
            iv = ByteArray(IV_BYTES).also(SecureRandom()::nextBytes)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase, salt), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(aad)
            encrypted = cipher.doFinal(plain)

            envelope = ByteBuffer.allocate(1 + SALT_BYTES + IV_BYTES + encrypted.size)
                .put(VERSION)
                .put(salt)
                .put(iv)
                .put(encrypted)
                .array()
            val encoded = PREFIX + Base64.getEncoder().withoutPadding().encodeToString(envelope)
            require(encoded.toByteArray(StandardCharsets.UTF_8).size <= MAX_BACKUP_BYTES) {
                "Verschlüsselte Sicherung überschreitet 4 MB."
            }
            return encoded
        } finally {
            passphrase.fill('\u0000')
            salt?.fill(0)
            iv?.fill(0)
            plain?.fill(0)
            encrypted?.fill(0)
            envelope?.fill(0)
        }
    }

    fun decrypt(encoded: String, passphrase: CharArray): String {
        var envelope: ByteArray? = null
        var salt: ByteArray? = null
        var iv: ByteArray? = null
        var encrypted: ByteArray? = null
        var plain: ByteArray? = null
        try {
            validatePassphrase(passphrase)
            require(encoded.toByteArray(StandardCharsets.UTF_8).size <= MAX_BACKUP_BYTES) {
                "Sicherungsdatei überschreitet 4 MB."
            }
            require(encoded.startsWith(PREFIX)) { "Datei ist keine verschlüsselte TRAKUNA-Sicherung." }
            envelope = Base64.getDecoder().decode(encoded.removePrefix(PREFIX))
            require(envelope.size >= 1 + SALT_BYTES + IV_BYTES + 16) { "Sicherungsdatei ist unvollständig." }
            require(envelope.size <= 1 + SALT_BYTES + IV_BYTES + MAX_PLAINTEXT_BYTES + 16) {
                "Sicherungsdatei überschreitet die zulässige Größe."
            }
            require(envelope[0] == VERSION) { "Sicherungsversion wird nicht unterstützt." }

            salt = envelope.copyOfRange(1, 1 + SALT_BYTES)
            iv = envelope.copyOfRange(1 + SALT_BYTES, 1 + SALT_BYTES + IV_BYTES)
            encrypted = envelope.copyOfRange(1 + SALT_BYTES + IV_BYTES, envelope.size)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase, salt), GCMParameterSpec(TAG_BITS, iv))
            cipher.updateAAD(aad)
            plain = try {
                cipher.doFinal(encrypted)
            } catch (_: AEADBadTagException) {
                throw IllegalArgumentException("Passphrase falsch oder Sicherungsdatei wurde verändert.")
            }
            require(plain.size <= MAX_PLAINTEXT_BYTES) { "Entschlüsselte Sicherung ist zu groß." }
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            return decoder.decode(ByteBuffer.wrap(plain)).toString()
        } finally {
            passphrase.fill('\u0000')
            envelope?.fill(0)
            salt?.fill(0)
            iv?.fill(0)
            encrypted?.fill(0)
            plain?.fill(0)
        }
    }

    private fun validatePassphrase(passphrase: CharArray) {
        require(passphrase.size in MIN_PASSPHRASE_LENGTH..MAX_PASSPHRASE_LENGTH) {
            "Passphrase muss mindestens 12 und höchstens 128 Zeichen lang sein."
        }
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, ITERATIONS, KEY_BITS)
        val encoded = try {
            SecretKeyFactory.getInstance(KDF).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return try {
            SecretKeySpec(encoded, "AES")
        } finally {
            encoded.fill(0)
        }
    }
}
