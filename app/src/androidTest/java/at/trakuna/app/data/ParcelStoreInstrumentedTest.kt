package at.trakuna.app.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import at.trakuna.app.domain.Carrier
import at.trakuna.app.domain.ParcelRecord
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
        val backup = store.exportBackupJson()
        assertTrue(store.validateBackup(backup) is at.trakuna.app.domain.BackupValidation.Valid)

        val preferences = context.getSharedPreferences("trakuna-secure-vault-v1", Context.MODE_PRIVATE)
        assertTrue(preferences.edit().putString("encrypted_vault_v1", "broken-ciphertext").commit())

        val damaged = ParcelStore(context)
        assertNotNull(damaged.storageError())
        assertTrue(damaged.loadParcels().isEmpty())
        assertFalse(damaged.upsertParcel(parcel.copy(id = "must-not-overwrite")))
        assertTrue(damaged.restoreBackupJson(backup))

        val restored = ParcelStore(context)
        assertEquals(listOf(parcel), restored.loadParcels())
        assertNull(restored.storageError())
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
        val corruptedBackup = """{"format":"TRAKUNA_BACKUP","schemaVersion":1,"exportedAt":1,"recordCount":1,"parcels":[{"id":"bad"}],"settings":{}}"""
        assertFalse(store.restoreBackupJson(corruptedBackup))
        assertEquals(listOf(parcel), store.loadParcels())
    }
}
