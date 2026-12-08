package at.trakuna.app.data

import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Versioned AES-GCM envelope for the on-device vault.
 * The key is provided by Android Keystore in the app and by a test key in JVM tests.
 */
class AesGcmCipher(private val keyProvider: () -> SecretKey) {
    fun encrypt(plainText: String): String {
        val bytes = plainText.toByteArray(StandardCharsets.UTF_8)
        require(bytes.size <= MAX_PLAINTEXT_BYTES) { "Lokaler Datenbestand überschreitet die sichere Speichergrenze." }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
        cipher.updateAAD(AAD)
        val encrypted = cipher.doFinal(bytes)
        val envelope = byteArrayOf(FORMAT_VERSION) + cipher.iv + encrypted
        return Base64.getEncoder().withoutPadding().encodeToString(envelope)
    }

    fun decrypt(encoded: String): String {
        require(encoded.length <= MAX_ENCRYPTED_CHARS) { "Verschlüsselte Daten sind zu groß." }
        val envelope = Base64.getDecoder().decode(encoded)
        require(envelope.size >= 1 + IV_BYTES + TAG_BYTES) { "Verschlüsselte Daten sind unvollständig." }
        require(envelope[0] == FORMAT_VERSION) { "Verschlüsseltes Datenformat wird nicht unterstützt." }
        require(envelope.size <= 1 + IV_BYTES + MAX_PLAINTEXT_BYTES + TAG_BYTES) {
            "Verschlüsselte Daten überschreiten die sichere Speichergrenze."
        }
        val iv = envelope.copyOfRange(1, 1 + IV_BYTES)
        val ciphertext = envelope.copyOfRange(1 + IV_BYTES, envelope.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(128, iv))
        cipher.updateAAD(AAD)
        val plain = cipher.doFinal(ciphertext)
        val decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return decoder.decode(java.nio.ByteBuffer.wrap(plain)).toString()
    }

    companion object {
        const val MAX_PLAINTEXT_BYTES = 2 * 1024 * 1024
        const val MAX_ENCRYPTED_CHARS = 2_800_000
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val TAG_BYTES = 16
        private const val FORMAT_VERSION: Byte = 1
        private val AAD = "TRAKUNA_LOCAL_VAULT:v1".toByteArray(StandardCharsets.UTF_8)
    }
}
