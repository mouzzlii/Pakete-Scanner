package at.trakuna.app.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import at.trakuna.app.domain.Carrier
import at.trakuna.app.domain.ParcelRecord
import at.trakuna.app.domain.ParcelWorkflow
import at.trakuna.app.domain.OperatorRole
import at.trakuna.app.domain.WorkType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ParcelStoreInstrumentedTest {
    private lateinit var context: Context

    @Before
    fun resetLocalVault() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteSharedPreferences("trakuna-secure-vault-v1")
    }

    @Test
    fun parcelAndShopSettingsAreEncryptedAtRestAndSurviveStoreRecreation() {
        val store = ParcelStore(context)
        val parcel = ParcelRecord(
            id = "instrumentation-test-id",
            trackingNumber = "TEST123456789",
            carrier = Carrier.DPD,
            workType = WorkType.CUSTOMER_ACCEPTANCE
        )
        assertTrue(store.upsertParcel(parcel))
        assertTrue(
            store.saveSettings(
                store.loadSettings().copy(
                    shopName = "Test Shop Confidential",
                    deviceName = "Test Gerät"
                )
            )
        )

        val preferences = context.getSharedPreferences("trakuna-secure-vault-v1", Context.MODE_PRIVATE)
        val storedValues = preferences.all.values.filterIsInstance<String>().joinToString("|")
        assertFalse(storedValues.contains("TEST123456789"))
        assertFalse(storedValues.contains("Test Shop Confidential"))
        assertFalse(storedValues.contains("Test Gerät"))

        val reopened = ParcelStore(context)
        assertEquals(listOf(parcel), reopened.loadParcels())
        assertEquals("Test Shop Confidential", reopened.loadSettings().shopName)
        assertNull(reopened.storageError())
    }

    @Test
    fun damagedVaultFailsClosedAndOnlyValidatedBackupCanRestoreIt() {
        val store = ParcelStore(context)
        val parcel = ParcelRecord(
            id = "restore-test-id",
            trackingNumber = "RESTORE123456",
            carrier = Carrier.GLS,
            workType = WorkType.CUSTOMER_RETURN
        )
        assertTrue(store.upsertParcel(parcel))
        val backup = store.exportBackup("Waldweg-Backup-2026!".toCharArray())
        assertTrue(store.validateBackup(backup, "Waldweg-Backup-2026!".toCharArray()) is at.trakuna.app.domain.BackupValidation.Valid)

        val preferences = context.getSharedPreferences("trakuna-secure-vault-v1", Context.MODE_PRIVATE)
        assertTrue(preferences.edit().putString("encrypted_vault_v1", "broken-ciphertext").commit())

        val damaged = ParcelStore(context)
        assertNotNull(damaged.storageError())
        assertTrue(damaged.loadParcels().isEmpty())
        assertFalse(damaged.upsertParcel(parcel.copy(id = "must-not-overwrite")))
        assertTrue(damaged.restoreBackup(backup, "Waldweg-Backup-2026!".toCharArray()))

        val restored = ParcelStore(context)
        assertEquals(listOf(parcel), restored.loadParcels())
        assertNull(restored.storageError())
    }

    @Test
    fun exportedBackupDoesNotExposeTrackingNumbersAndRejectsWrongPassword() {
        val store = ParcelStore(context)
        val parcel = ParcelRecord(
            id = "encrypted-backup-id",
            trackingNumber = "BACKUPSECRET12345",
            carrier = Carrier.DPD,
            workType = WorkType.CUSTOMER_ACCEPTANCE
        )
        assertTrue(store.upsertParcel(parcel))
        val backup = store.exportBackup("Passphrase-Waidhofen-2026!".toCharArray())
        assertFalse(backup.contains(parcel.trackingNumber))
        assertTrue(
            store.validateBackup(backup, "Passphrase-Waidhofen-2026!".toCharArray()) is
                at.trakuna.app.domain.BackupValidation.Valid
        )
        assertTrue(
            store.validateBackup(backup, "Falsche-Passphrase-2026!".toCharArray()) is
                at.trakuna.app.domain.BackupValidation.Invalid
        )
    }

    @Test
    fun tamperedBackupIsRejectedBeforeReplacingCurrentData() {
        val store = ParcelStore(context)
        val parcel = ParcelRecord(
            id = "valid-current",
            trackingNumber = "CURRENT12345",
            carrier = Carrier.HERMES,
            workType = WorkType.CUSTOMER_ACCEPTANCE
        )
        assertTrue(store.upsertParcel(parcel))
        val validBackup = store.exportBackup("Waldweg-Backup-2026!".toCharArray())
        val corruptedBackup = validBackup.dropLast(2) + "AA"
        assertFalse(store.restoreBackup(corruptedBackup, "Waldweg-Backup-2026!".toCharArray()))
        assertEquals(listOf(parcel), store.loadParcels())
    }

    @Test
    fun permanentDeletionRequiresArchivedTerminalParcel() {
        val store = ParcelStore(context)
        val open = ParcelRecord(
            id = "open-delete-guard",
            trackingNumber = "OPENDELETE123",
            carrier = Carrier.DPD,
            workType = WorkType.CUSTOMER_ACCEPTANCE
        )
        assertTrue(store.upsertParcel(open))
        assertFalse(store.permanentlyDeleteArchivedParcel(open.id))
        assertEquals(listOf(open), store.loadParcels())

        val completed = ParcelWorkflow.complete(open)!!
        assertTrue(store.upsertParcel(completed))
        assertFalse(store.permanentlyDeleteArchivedParcel(open.id))
        assertEquals(listOf(completed), store.loadParcels())

        assertTrue(store.archiveParcel(open.id))
        val archived = store.loadParcels().single()
        assertNotNull(archived.archivedAt)
        assertTrue(store.permanentlyDeleteArchivedParcel(open.id))
        assertTrue(store.loadParcels().isEmpty())
    }

    @Test
    fun operatorRolePersistsAcrossStoreRecreation() {
        val store = ParcelStore(context)
        assertTrue(store.saveSettings(store.loadSettings().copy(operatorRole = OperatorRole.ADMIN)))

        val reopened = ParcelStore(context)
        assertEquals(OperatorRole.ADMIN, reopened.loadSettings().operatorRole)
        assertNull(reopened.storageError())
    }

}
