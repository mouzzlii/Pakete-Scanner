package at.trakuna.app

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.KeyStore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BetaEncryptedVaultInstrumentedTest {
    private lateinit var context: Context
    private lateinit var vaultFile: File
    private lateinit var parcelsFile: File
    private lateinit var warehouseFile: File
    private lateinit var auditFile: File

    @Before
    fun resetVaultAndLegacyFiles() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        vaultFile = File(context.filesDir, "trakuna-beta-vault-v1.enc")
        parcelsFile = File(context.filesDir, "trakuna-parcels-v2.txt")
        warehouseFile = File(context.filesDir, "trakuna-warehouse-v1.tsv")
        auditFile = File(context.filesDir, "trakuna-history-v1.log")
        clearFile(vaultFile)
        clearFile(File(vaultFile.path + ".bak"))
        clearFile(parcelsFile)
        clearFile(File(parcelsFile.path + ".bak"))
        clearFile(File(context.cacheDir, "trakuna-parcels-v2.txt"))
        clearFile(File(File(context.cacheDir, "trakuna-parcels-v2.txt").path + ".bak"))
        clearFile(warehouseFile)
        clearFile(File(warehouseFile.path + ".bak"))
        clearFile(auditFile)
        clearFile(File(auditFile.path + ".bak"))
        context.getSharedPreferences("trakuna-warehouse", Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences("trakuna-beta-vault-meta", Context.MODE_PRIVATE)
            .edit().clear().commit()
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (keyStore.containsAlias("at.trakuna.beta.local.vault.v1")) {
            keyStore.deleteEntry("at.trakuna.beta.local.vault.v1")
        }
    }

    @Test
    fun migratesParcelWarehouseAndSanitizedAuditDataBeforeRemovingPlaintext() {
        parcelsFile.writeText("parcel-1\tTEST123456789\tDPD\n", Charsets.UTF_8)
        warehouseFile.writeText("parcel-1\tA-01\tEINGELAGERT\t1700000000000\n", Charsets.UTF_8)
        auditFile.writeText(
            "1700000000000\tPAKET_HINZUGEFÜGT\tparcel-1\tTEST123456789\tDPD\tQR-Code bestätigt\n",
            Charsets.UTF_8
        )
        context.getSharedPreferences("trakuna-warehouse", Context.MODE_PRIVATE)
            .edit().putBoolean("enabled", true).commit()

        val vault = BetaEncryptedVault(context)
        assertTrue(vault.initialize())

        assertEquals(listOf(ParcelEntry("parcel-1", "TEST123456789", "DPD")), vault.loadBatch())
        assertEquals(
            mapOf("parcel-1" to WarehouseEntry("parcel-1", "A-01", "EINGELAGERT", 1700000000000L)),
            vault.loadWarehouse()
        )
        assertTrue(vault.isWarehouseEnabled())

        val history = vault.loadAuditLines().single()
        assertFalse(history.contains("TEST123456789"))
        assertTrue(history.contains("parcel-1\t\tDPD\t"))
        assertTrue(vaultFile.isFile)
        assertFalse(vaultFile.readText(Charsets.UTF_8).contains("TEST123456789"))
        assertFalse(parcelsFile.exists())
        assertFalse(warehouseFile.exists())
        assertFalse(auditFile.exists())
        assertFalse(context.getSharedPreferences("trakuna-warehouse", Context.MODE_PRIVATE).contains("enabled"))

        val reopened = BetaEncryptedVault(context)
        assertTrue(reopened.initialize())
        assertEquals(listOf(ParcelEntry("parcel-1", "TEST123456789", "DPD")), reopened.loadBatch())
        assertEquals(1, reopened.loadWarehouse().size)
        assertTrue(reopened.isWarehouseEnabled())
    }

    @Test
    fun recoversInterruptedAtomicFileBackupBeforeMigratingLegacyParcels() {
        parcelsFile.writeText("interrupted-write-is-not-a-valid-row\n", Charsets.UTF_8)
        File(parcelsFile.path + ".bak").writeText(
            "parcel-backup\tBACKUP1234567\tDPD\n",
            Charsets.UTF_8
        )

        val vault = BetaEncryptedVault(context)
        assertTrue(vault.initialize())
        assertEquals(
            listOf(ParcelEntry("parcel-backup", "BACKUP1234567", "DPD")),
            vault.loadBatch()
        )
        assertFalse(parcelsFile.exists())
        assertFalse(File(parcelsFile.path + ".bak").exists())
    }

    @Test
    fun failedMigrationLeavesOriginalPlaintextUntouchedAndDoesNotCreateVault() {
        parcelsFile.writeText("this is not a valid parcel row\n", Charsets.UTF_8)

        val vault = BetaEncryptedVault(context)
        assertFalse(vault.initialize())
        assertNotNull(vault.storageError())
        assertTrue(parcelsFile.isFile)
        assertFalse(vaultFile.exists())
        assertThrows(IllegalStateException::class.java) { vault.loadBatch() }
    }

    @Test
    fun damagedVaultFailsClosedAndNeverFallsBackToStalePlaintext() {
        val initial = BetaEncryptedVault(context)
        assertTrue(initial.initialize())
        initial.saveBatch(listOf(ParcelEntry("current", "CURRENT12345", "GLS")))

        vaultFile.writeText("not-a-valid-encrypted-envelope", Charsets.UTF_8)
        parcelsFile.writeText("stale\tSTALE123456\tDPD\n", Charsets.UTF_8)

        val damaged = BetaEncryptedVault(context)
        assertFalse(damaged.initialize())
        assertNotNull(damaged.storageError())
        assertThrows(IllegalStateException::class.java) { damaged.loadBatch() }
        assertThrows(IllegalStateException::class.java) {
            damaged.saveBatch(listOf(ParcelEntry("overwrite", "OVERWRITE123", "DPD")))
        }
        assertTrue(parcelsFile.isFile)
        assertFalse(vaultFile.readText(Charsets.UTF_8).contains("STALE123456"))
    }

    @Test
    fun missingVaultAfterCommittedMigrationNeverFallsBackToStalePlaintext() {
        val initial = BetaEncryptedVault(context)
        assertTrue(initial.initialize())
        initial.saveBatch(listOf(ParcelEntry("current", "CURRENT12345", "GLS")))
        assertTrue(vaultFile.delete())

        parcelsFile.writeText("stale\tSTALE123456\tDPD\n", Charsets.UTF_8)
        val missing = BetaEncryptedVault(context)
        assertFalse(missing.initialize())
        assertNotNull(missing.storageError())
        assertTrue(parcelsFile.isFile)
        assertThrows(IllegalStateException::class.java) { missing.loadBatch() }
    }

    @Test
    fun migratesParcelFileFromLegacyCacheDirectory() {
        val cachedLegacy = File(context.cacheDir, "trakuna-parcels-v2.txt")
        cachedLegacy.writeText("cache-1\tCACHE1234567\tHermes\n", Charsets.UTF_8)

        val vault = BetaEncryptedVault(context)
        assertTrue(vault.initialize())
        assertEquals(listOf(ParcelEntry("cache-1", "CACHE1234567", "Hermes")), vault.loadBatch())
        assertFalse(cachedLegacy.exists())
        assertTrue(vaultFile.isFile)
    }

    @Test
    fun missingKeystoreKeyNeverCreatesReplacementOrOverwritesVault() {
        val initial = BetaEncryptedVault(context)
        assertTrue(initial.initialize())
        initial.saveBatch(listOf(ParcelEntry("protected", "PROTECTED12345", "DPD")))
        assertTrue(vaultFile.isFile)

        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        keyStore.deleteEntry("at.trakuna.beta.local.vault.v1")
        parcelsFile.writeText("stale\tSTALE123456\tGLS\n", Charsets.UTF_8)

        val locked = BetaEncryptedVault(context)
        assertFalse(locked.initialize())
        assertNotNull(locked.storageError())
        assertTrue(vaultFile.isFile)
        assertTrue(parcelsFile.isFile)
        val after = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        assertFalse(after.containsAlias("at.trakuna.beta.local.vault.v1"))
        assertThrows(IllegalStateException::class.java) { locked.loadBatch() }
    }

    @Test
    fun eachWriteUsesFreshGcmNonceAndWarehouseIsPrunedWithParcelRemoval() {
        val vault = BetaEncryptedVault(context)
        assertTrue(vault.initialize())
        val parcel = ParcelEntry("parcel-2", "SECRET1234567", "Hermes")
        vault.saveBatch(listOf(parcel))
        vault.saveWarehouse(
            mapOf("parcel-2" to WarehouseEntry("parcel-2", "B-04", "ABHOLBEREIT", 1700000000001L))
        )
        val firstCiphertext = vaultFile.readText(Charsets.UTF_8)

        vault.saveBatch(listOf(parcel))
        val secondCiphertext = vaultFile.readText(Charsets.UTF_8)
        assertNotEquals(firstCiphertext, secondCiphertext)
        assertFalse(secondCiphertext.contains("SECRET1234567"))

        vault.saveBatch(emptyList())
        assertTrue(vault.loadWarehouse().isEmpty())
        val reopened = BetaEncryptedVault(context)
        assertTrue(reopened.initialize())
        assertTrue(reopened.loadBatch().isEmpty())
        assertTrue(reopened.loadWarehouse().isEmpty())
    }

    @Test
    fun partnerHandoverQueueSurvivesRestartAndCannotBeRemovedOrReopened() {
        val vault = BetaEncryptedVault(context)
        assertTrue(vault.initialize())
        val parcel = ParcelEntry("handover-1", "HANDOVER123456", "GLS")
        vault.saveBatch(listOf(parcel))
        val ready = PartnerHandoverRules.enqueue(emptyList(), listOf(parcel))
        vault.saveHandoverQueue(ready)
        val waiting = PartnerHandoverRules.markCopied(ready, parcel.id, 1700000000000L)
        vault.saveHandoverQueue(waiting)

        val reopened = BetaEncryptedVault(context)
        assertTrue(reopened.initialize())
        assertEquals(waiting, reopened.loadHandoverQueue())
        assertThrows(IllegalArgumentException::class.java) {
            reopened.saveHandoverQueue(emptyList())
        }
        assertThrows(IllegalArgumentException::class.java) {
            reopened.saveHandoverQueue(ready)
        }
        assertThrows(IllegalArgumentException::class.java) {
            reopened.saveBatch(emptyList())
        }
        assertThrows(IllegalArgumentException::class.java) {
            reopened.saveBatch(listOf(parcel.copy(code = "CHANGED123456")))
        }
        assertEquals(listOf(parcel), reopened.loadBatch())
        assertEquals(waiting, reopened.loadHandoverQueue())
    }

    @Test
    fun partnerLabelArchivePersistsOriginalMetadataAndExplicitPageMapping() {
        val vault = BetaEncryptedVault(context)
        assertTrue(vault.initialize())
        val first = ParcelEntry("parcel-a", "SYNTHETIC-LABEL-A", "GLS")
        val second = ParcelEntry("parcel-b", "SYNTHETIC-LABEL-B", "GLS")
        vault.saveBatch(listOf(first, second))
        val pdfFile = java.io.File.createTempFile("synthetic-original-", ".pdf", context.cacheDir)
        try {
            val document = android.graphics.pdf.PdfDocument()
            try {
                listOf(first, second).forEachIndexed { index, parcel ->
                    val page = document.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(220, 100, index + 1).create())
                    page.canvas.drawText(parcel.code, 10f, 60f, android.graphics.Paint().apply { textSize = 14f })
                    document.finishPage(page)
                }
                pdfFile.outputStream().use { document.writeTo(it) }
            } finally { document.close() }
            val digest = PartnerLabelPdfIntegrity.digest(PartnerLabelPdfIntegrity.readVerified(pdfFile))
            android.os.ParcelFileDescriptor.open(pdfFile, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                android.graphics.pdf.PdfRenderer(descriptor).use { renderer -> assertEquals(2, renderer.pageCount) }
            }
            val original = PartnerLabelRecord(
                id = "label-archive-1",
                fileName = "partner-label-label-archive-1.pdf",
                displayName = "Herstelleretikett (Original-PDF)",
                pageCount = 2,
                importedAt = 1700000000000L,
                contentSha256 = digest
            )
            vault.savePartnerLabels(listOf(original))
            assertEquals(listOf(original), vault.loadPartnerLabels())

            val assigned = PartnerLabelArchiveRules.bindPages(
                listOf(original), original.id, listOf(first, second), digest
            )
            vault.savePartnerLabels(assigned)

            val reopened = BetaEncryptedVault(context)
            assertTrue(reopened.initialize())
            assertEquals(assigned, reopened.loadPartnerLabels())
            assertTrue(PartnerLabelArchiveRules.readyToPrint(assigned.single(), reopened.loadBatch()))
            assertArrayEquals(PartnerLabelPdfIntegrity.readVerified(pdfFile), PartnerLabelPdfIntegrity.readVerified(pdfFile, digest))
            assertThrows(IllegalArgumentException::class.java) {
                reopened.savePartnerLabels(emptyList())
            }
            reopened.saveBatch(listOf(first.copy(code = "EDITED-SYNTHETIC"), second))
            assertFalse(PartnerLabelArchiveRules.readyToPrint(reopened.loadPartnerLabels().single(), reopened.loadBatch()))
            assertEquals(assigned, reopened.loadPartnerLabels())
            assertFalse(vaultFile.readText(Charsets.UTF_8).contains("SYNTHETIC-LABEL-A"))
        } finally {
            pdfFile.delete()
        }
    }

    @Test
    fun auditWritesAlwaysRemoveTrackingNumberColumn() {
        val vault = BetaEncryptedVault(context)
        assertTrue(vault.initialize())
        vault.appendAudit(
            "1700000000000\tSENDUNGSNUMMER_GEÄNDERT\tparcel-3\tTRACKINGSECRET123\tDPD\tNeue Nummer TRACKINGSECRET123"
        )
        val row = vault.loadAuditLines().single()
        assertFalse(row.contains("TRACKINGSECRET123"))
        assertTrue(row.contains("parcel-3\t\tDPD\t"))
    }

    private fun clearFile(file: File) {
        if (file.exists()) file.delete()
    }
}
