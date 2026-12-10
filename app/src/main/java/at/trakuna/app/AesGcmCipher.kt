package at.trakuna.app

import android.util.Base64
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Versioned AES-GCM envelope for the TRAKUNA Beta local vault.
 * The key is supplied exclusively by Android Keystore.
 */
internal class AesGcmCipher(private val keyProvider: () -> SecretKey) {
    fun encrypt(plainText: String): String {
        val plain = plainText.toByteArray(StandardCharsets.UTF_8)
        require(plain.size <= MAX_PLAINTEXT_BYTES) {
            "Lokaler Datenbestand überschreitet die sichere Speichergrenze."
        }
        var encrypted: ByteArray? = null
        var envelope: ByteArray? = null
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
            cipher.updateAAD(AAD)
            encrypted = cipher.doFinal(plain)
            val iv = cipher.iv
            require(iv.size == IV_BYTES) { "Android-Keystore hat eine ungültige GCM-Nonce geliefert." }
            envelope = ByteBuffer.allocate(1 + IV_BYTES + encrypted.size)
                .put(FORMAT_VERSION)
                .put(iv)
                .put(encrypted)
                .array()
            iv.fill(0)
            return Base64.encodeToString(envelope, Base64.NO_WRAP)
        } finally {
            plain.fill(0)
            encrypted?.fill(0)
            envelope?.fill(0)
        }
    }

    fun decrypt(encoded: String): String {
        require(encoded.length in MIN_ENCRYPTED_CHARS..MAX_ENCRYPTED_CHARS) {
            "Verschlüsselte Daten sind unvollständig oder zu groß."
        }
        require(ENCODED_PATTERN.matches(encoded)) {
            "Verschlüsseltes Datenformat ist ungültig."
        }
        var envelope: ByteArray? = null
        var iv: ByteArray? = null
        var ciphertext: ByteArray? = null
        var plain: ByteArray? = null
        try {
            envelope = Base64.decode(encoded, Base64.NO_WRAP)
            require(envelope.size >= 1 + IV_BYTES + TAG_BYTES) {
                "Verschlüsselte Daten sind unvollständig."
            }
            require(envelope.size <= 1 + IV_BYTES + MAX_PLAINTEXT_BYTES + TAG_BYTES) {
                "Verschlüsselte Daten überschreiten die sichere Speichergrenze."
            }
            require(envelope[0] == FORMAT_VERSION) {
                "Verschlüsseltes Datenformat wird nicht unterstützt."
            }
            iv = envelope.copyOfRange(1, 1 + IV_BYTES)
            ciphertext = envelope.copyOfRange(1 + IV_BYTES, envelope.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(128, iv))
            cipher.updateAAD(AAD)
            plain = cipher.doFinal(ciphertext)
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            return decoder.decode(ByteBuffer.wrap(plain)).toString()
        } finally {
            envelope?.fill(0)
            iv?.fill(0)
            ciphertext?.fill(0)
            plain?.fill(0)
        }
    }

    private companion object {
        const val MAX_PLAINTEXT_BYTES = 2 * 1024 * 1024
        const val MAX_ENCRYPTED_CHARS = 2_800_000
        const val MIN_ENCRYPTED_CHARS = 40
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BYTES = 16
        const val FORMAT_VERSION: Byte = 1
        val AAD = "TRAKUNA_BETA_LOCAL_VAULT:v1".toByteArray(StandardCharsets.UTF_8)
        val ENCODED_PATTERN = Regex("^[A-Za-z0-9+/]+={0,2}$")
    }
}
