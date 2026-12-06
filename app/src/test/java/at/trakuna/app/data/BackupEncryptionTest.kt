package at.trakuna.app.data

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupEncryptionTest {
    private fun password() = "Waldweg-Backup-2026!".toCharArray()

    @Test
    fun encryptedBackupRoundTripsUtf8AndLargePayload() {
        val source = "TRAKUNA – vertrauliche Paketdaten äöü €\n" + "X".repeat(32_000)
        val encrypted = BackupEncryption.encrypt(source, password())
        org.junit.Assert.assertFalse(encrypted.contains("vertrauliche Paketdaten"))
        assertEquals(source, BackupEncryption.decrypt(encrypted, password()))
    }

    @Test
    fun everyExportUsesFreshSaltAndNonce() {
        val first = BackupEncryption.encrypt("same parcel data", password())
        val second = BackupEncryption.encrypt("same parcel data", password())
        assertNotEquals(first, second)
        assertEquals("same parcel data", BackupEncryption.decrypt(first, password()))
        assertEquals("same parcel data", BackupEncryption.decrypt(second, password()))
    }

    @Test
    fun wrongPassphraseIsRejected() {
        val encrypted = BackupEncryption.encrypt("sendungsnummer=AB123456789", password())
        assertThrows(IllegalArgumentException::class.java) {
            BackupEncryption.decrypt(encrypted, "Andere-Phrase-2026!".toCharArray())
        }
    }

    @Test
    fun modifiedCiphertextIsRejectedByGcmAuthentication() {
        val encrypted = BackupEncryption.encrypt("private backup contents", password())
        val payload = encrypted.removePrefix("TRAKUNA-ENCRYPTED-BACKUP-V1:")
        val bytes = Base64.getDecoder().decode(payload)
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        val tampered = "TRAKUNA-ENCRYPTED-BACKUP-V1:" +
            Base64.getEncoder().withoutPadding().encodeToString(bytes)
        assertThrows(IllegalArgumentException::class.java) {
            BackupEncryption.decrypt(tampered, password())
        }
    }

    @Test
    fun unsupportedPrefixAndShortPassphraseAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupEncryption.decrypt("plain.json", password())
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupEncryption.encrypt("data", "short".toCharArray())
        }
    }

    @Test
    fun oversizedPlaintextIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupEncryption.encrypt("x".repeat(BackupEncryption.MAX_PLAINTEXT_BYTES + 1), password())
        }
    }
}
