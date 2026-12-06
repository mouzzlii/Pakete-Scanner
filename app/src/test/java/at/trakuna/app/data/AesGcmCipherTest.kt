package at.trakuna.app.data

import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AesGcmCipherTest {
    private val key: SecretKey = SecretKeySpec(ByteArray(32) { (it + 1).toByte() }, "AES")
    private val cipher = AesGcmCipher { key }

    @Test
    fun roundTripsUnicodeAndLongText() {
        val source = "TRAKUNA – Paketshop äöü € " + "X".repeat(4096)
        assertEquals(source, cipher.decrypt(cipher.encrypt(source)))
    }

    @Test
    fun everyEncryptionUsesFreshRandomIv() {
        val first = cipher.encrypt("same parcel data")
        val second = cipher.encrypt("same parcel data")
        assertNotEquals(first, second)
        assertEquals("same parcel data", cipher.decrypt(first))
        assertEquals("same parcel data", cipher.decrypt(second))
    }

    @Test
    fun modifiedCiphertextIsRejected() {
        val valid = cipher.encrypt("sensitive parcel data")
        val decoded = java.util.Base64.getDecoder().decode(valid)
        decoded[decoded.lastIndex] = (decoded.last().toInt() xor 1).toByte()
        val tampered = java.util.Base64.getEncoder().withoutPadding().encodeToString(decoded)
        assertThrows(Exception::class.java) { cipher.decrypt(tampered) }
    }

    @Test
    fun unsupportedEnvelopeVersionIsRejected() {
        val decoded = java.util.Base64.getDecoder().decode(cipher.encrypt("data"))
        decoded[0] = 9
        val future = java.util.Base64.getEncoder().withoutPadding().encodeToString(decoded)
        assertThrows(IllegalArgumentException::class.java) { cipher.decrypt(future) }
    }

    @Test
    fun oversizedPlaintextIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            cipher.encrypt("x".repeat(AesGcmCipher.MAX_PLAINTEXT_BYTES + 1))
        }
    }
}
