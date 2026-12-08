package at.trakuna.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import at.trakuna.app.domain.BackupValidation
import at.trakuna.app.domain.Carrier
import at.trakuna.app.domain.OperatorRole
import at.trakuna.app.domain.ParcelEvent
import at.trakuna.app.domain.ParcelEventType
import at.trakuna.app.domain.ParcelRecord
import at.trakuna.app.domain.ParcelStatus
import at.trakuna.app.domain.ParcelWorkflow
import at.trakuna.app.domain.PrinterMode
import at.trakuna.app.domain.ShopSettings
import at.trakuna.app.domain.WorkType
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Encrypted device-local vault. A damaged or unreadable vault is never treated as empty.
 * The only export is an explicit user-created backup; no cloud sync or carrier calls exist.
 */
class ParcelStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val cipher = AesGcmCipher(::getOrCreateKey)
    @Volatile private var storageLockedError: String? = null
    @Volatile private var lastStorageError: String? = null

    init {
        runCatching { readState() }.onFailure {
            storageLockedError = "Geschützter lokaler Speicher ist gesperrt: ${it.message ?: "Datenprüfung fehlgeschlagen"}"
        }
    }

    private data class VaultState(
        val parcels: List<ParcelRecord> = emptyList(),
        val settings: ShopSettings = ShopSettings(testMode = true)
    )

    fun storageError(): String? {
        val locked = storageLockedError
        if (locked != null) return locked
        val existing = lastStorageError
        if (existing != null) return existing
        return runCatching {
            readState()
            null
        }.getOrElse {
            "Geschützter lokaler Speicher ist gesperrt: ${it.message ?: "Datenprüfung fehlgeschlagen"}"
        }
    }

    fun loadParcels(): List<ParcelRecord> =
        runCatching { readState().parcels.sortedByDescending { it.updatedAt } }.getOrElse {
            storageLockedError = "Paketbestand ist nicht lesbar. Daten wurden nicht verändert."
            emptyList()
        }

    fun loadSettings(): ShopSettings =
        runCatching { readState().settings }.getOrElse {
            storageLockedError = "Einstellungen sind nicht lesbar. Daten wurden nicht verändert."
            ShopSettings(testMode = true)
        }

    /**
     * Finds an open local package by an explicitly entered or scanned tracking number.
     * Raw QR payloads are never passed here or persisted.
     */
    fun findOpenParcelByTrackingNumber(value: String): ParcelRecord? {
        val number = at.trakuna.app.domain.CarrierDetector.normalizeTrackingNumber(value)
        if (!at.trakuna.app.domain.CarrierDetector.isValidTrackingNumber(number)) return null
        return runCatching {
            readState().parcels.firstOrNull {
                it.archivedAt == null &&
                    it.status == ParcelStatus.OPEN &&
                    it.trackingNumber.equals(number, ignoreCase = true)
            }
        }.getOrElse {
            storageLockedError = "Paketbestand ist nicht lesbar. Daten wurden nicht verändert."
            null
        }
    }

    @Synchronized
    fun upsertParcel(parcel: ParcelRecord): Boolean {
        val current = runCatching { readState() }.getOrElse {
            lastStorageError = "Speichern gesperrt: lokaler Paketbestand ist nicht sicher lesbar."
            return false
        }
        if (!isValidRecord(parcel)) {
            lastStorageError = "Paketdaten sind ungültig. Es wurde nichts gespeichert."
            return false
        }
        val existing = current.parcels.indexOfFirst { it.id == parcel.id }
        val updated = current.parcels.toMutableList()
        if (existing >= 0) {
            val currentParcel = current.parcels[existing]
            if (!ParcelWorkflow.isAllowedSuccessor(currentParcel, parcel)) {
                lastStorageError = "Veraltete oder unzulässige Paketänderung abgelehnt. Bitte den aktuellen Vorgang neu öffnen."
                return false
            }
            updated[existing] = parcel
        } else {
            if (!ParcelWorkflow.isNewRecord(parcel)) {
                lastStorageError = "Neue Paketvorgänge müssen als unveränderte offene Aufgabe beginnen. Es wurde nichts gespeichert."
                return false
            }
            if (updated.any {
                    it.archivedAt == null && it.status == ParcelStatus.OPEN &&
                        it.trackingNumber.equals(parcel.trackingNumber, ignoreCase = true)
                }) {
                lastStorageError = "Diese Sendungsnummer ist bereits als offene Aufgabe gespeichert."
                return false
            }
            if (updated.size >= MAX_RECORDS) {
                lastStorageError = "Speicherlimit erreicht. Bitte zuerst eine Datensicherung erstellen."
                return false
            }
            updated.add(parcel)
        }
        if (!hasNoDuplicateActiveParcels(updated)) {
            lastStorageError = "Doppelte offene Sendung erkannt. Es wurde nichts gespeichert."
            return false
        }
        return writeState(current.copy(parcels = updated))
    }

    @Synchronized
    fun archiveParcel(id: String): Boolean {
        val state = runCatching { readState() }.getOrElse { return fail("Archivieren nicht möglich: Paketbestand ist beschädigt.") }
        val parcel = state.parcels.firstOrNull { it.id == id } ?: return fail("Paket wurde nicht gefunden.")
        val archived = ParcelWorkflow.archive(parcel) ?: return fail("Nur abgeschlossene oder abgebrochene Vorgänge können archiviert werden.")
        return writeState(state.copy(parcels = state.parcels.map { if (it.id == id) archived else it }))
    }

    @Synchronized
    fun restoreParcel(id: String): Boolean {
        val state = runCatching { readState() }.getOrElse { return fail("Wiederherstellung nicht möglich: Paketbestand ist beschädigt.") }
        val parcel = state.parcels.firstOrNull { it.id == id } ?: return fail("Paket wurde nicht gefunden.")
        val restored = ParcelWorkflow.restore(parcel) ?: return fail("Dieser Vorgang ist nicht archiviert.")
        if (state.parcels.any {
                it.id != id && it.archivedAt == null && it.status == ParcelStatus.OPEN &&
                    it.trackingNumber.equals(restored.trackingNumber, ignoreCase = true)
            }) return fail("Eine offene Sendung mit dieser Nummer existiert bereits.")
        return writeState(state.copy(parcels = state.parcels.map { if (it.id == id) restored else it }))
    }

    @Synchronized
    fun permanentlyDeleteArchivedParcel(id: String): Boolean {
        val state = runCatching { readState() }.getOrElse { return fail("Löschen gesperrt: Paketbestand ist beschädigt.") }
        val parcel = state.parcels.firstOrNull { it.id == id } ?: return false
        if (!ParcelWorkflow.canPermanentlyDelete(parcel)) {
            return fail("Endgültiges Löschen ist nur nach Archivierung eines abgeschlossenen Vorgangs erlaubt.")
        }
        return writeState(state.copy(parcels = state.parcels.filterNot { it.id == id }))
    }

    @Synchronized
    fun saveSettings(settings: ShopSettings): Boolean {
        val state = runCatching { readState() }.getOrElse {
            lastStorageError = "Einstellungen können nicht gespeichert werden: lokaler Speicher ist gesperrt."
            return false
        }
        val safeSettings = settings.copy(
            shopName = normalizeSetting(settings.shopName, "Mein Paketshop"),
            deviceName = normalizeSetting(settings.deviceName, "Shop-Gerät"),
            printerName = normalizeSetting(settings.printerName, ""),
            testMode = true
        )
        if (!isValidSettings(safeSettings)) {
            lastStorageError = "Einstellungen enthalten ungültige Werte."
            return false
        }
        return writeState(state.copy(settings = safeSettings))
    }

    @Synchronized
    fun exportBackup(passphrase: CharArray): String {
        try {
            val state = readState()
            val payload = encodeState(state).apply {
                put("format", BACKUP_FORMAT)
                put("exportedAt", System.currentTimeMillis())
                put("recordCount", state.parcels.size)
            }
            return BackupEncryption.encrypt(payload.toString(), passphrase)
        } finally {
            passphrase.fill(Char.MIN_VALUE)
        }
    }

    @Synchronized
    fun validateBackup(raw: String, passphrase: CharArray): BackupValidation {
        return try {
            val plain = BackupEncryption.decrypt(raw, passphrase)
            val root = JSONObject(plain)
            require(root.optString("format") == BACKUP_FORMAT) { "Inhalt ist keine TRAKUNA-Sicherung." }
            require(root.optInt("schemaVersion", -1) == SCHEMA_VERSION) { "Sicherungsversion wird nicht unterstützt." }
            require(root.optLong("exportedAt", 0L) > 0L) { "Sicherungszeitpunkt fehlt." }
            val state = decodeState(root)
            require(root.optInt("recordCount", -1) == state.parcels.size) {
                "Anzahl der Pakete stimmt nicht mit dem Sicherungskopf überein."
            }
            BackupValidation.Valid(state.parcels.size)
        } catch (error: Exception) {
            BackupValidation.Invalid(error.message ?: "Sicherung konnte nicht geprüft werden.")
        } finally {
            passphrase.fill(Char.MIN_VALUE)
        }
    }

    /**
     * Restore is a complete replacement and must be explicitly initiated from the UI.
     * The encrypted envelope and its complete parcel/settings structure are verified before
     * replacing the existing vault. A failed decrypt or validation leaves current data intact.
     */
    @Synchronized
    fun restoreBackup(raw: String, passphrase: CharArray): Boolean {
        val state = try {
            val plain = BackupEncryption.decrypt(raw, passphrase)
            val root = JSONObject(plain)
            require(root.optString("format") == BACKUP_FORMAT) { "Inhalt ist keine TRAKUNA-Sicherung." }
            require(root.optInt("schemaVersion", -1) == SCHEMA_VERSION) { "Sicherungsversion wird nicht unterstützt." }
            require(root.optLong("exportedAt", 0L) > 0L) { "Sicherungszeitpunkt fehlt." }
            decodeState(root).also {
                require(root.optInt("recordCount", -1) == it.parcels.size) { "Anzahl der Pakete stimmt nicht." }
            }
        } catch (error: Exception) {
            lastStorageError = "Wiederherstellung abgelehnt: ${error.message ?: "Sicherung ungültig"}"
            return false
        } finally {
            passphrase.fill(Char.MIN_VALUE)
        }
        return writeState(state)
    }

    private fun readState(): VaultState {
        storageLockedError?.let { error(it) }
        val stored = preferences.getString(KEY_VAULT, null) ?: return VaultState()
        val plain = cipher.decrypt(stored)
        return decodeState(JSONObject(plain))
    }

    private fun writeState(state: VaultState): Boolean {
        return runCatching {
            validateState(state)
            val encrypted = cipher.encrypt(encodeState(state).toString())
            val stored = preferences.edit().putString(KEY_VAULT, encrypted).commit()
            if (!stored) error("Speichern auf dem Gerät ist fehlgeschlagen.")
            storageLockedError = null
            lastStorageError = null
            true
        }.getOrElse {
            lastStorageError = "Sicheres Speichern fehlgeschlagen: ${it.message ?: "unbekannter Fehler"}"
            false
        }
    }

    private fun encodeState(state: VaultState): JSONObject = JSONObject().apply {
        put("schemaVersion", SCHEMA_VERSION)
        put("parcels", JSONArray().apply { state.parcels.forEach { put(encodeParcel(it)) } })
        put("settings", encodeSettings(state.settings))
    }

    private fun decodeState(root: JSONObject): VaultState {
        require(root.optInt("schemaVersion", -1) == SCHEMA_VERSION) { "Lokales Datenformat wird nicht unterstützt." }
        val array = root.optJSONArray("parcels") ?: error("Paketliste fehlt oder ist beschädigt.")
        require(array.length() <= MAX_RECORDS) { "Lokaler Paketbestand überschreitet das Speicherlimit." }
        val records = buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: error("Paketdatensatz ${index + 1} ist beschädigt.")
                add(decodeParcel(item))
            }
        }
        val settings = decodeSettings(root.optJSONObject("settings") ?: error("Shop-Einstellungen fehlen."))
        return VaultState(records, settings).also(::validateState)
    }

    private fun encodeParcel(record: ParcelRecord): JSONObject = JSONObject().apply {
        put("id", record.id)
        put("trackingNumber", record.trackingNumber)
        put("carrier", record.carrier.name)
        put("workType", record.workType.name)
        put("status", record.status.name)
        put("createdAt", record.createdAt)
        put("updatedAt", record.updatedAt)
        put("archivedAt", record.archivedAt ?: JSONObject.NULL)
        put("history", JSONArray().apply {
            record.history.forEach { event ->
                put(JSONObject().apply {
                    put("at", event.at)
                    put("type", event.type.name)
                    put("fromStatus", event.fromStatus?.name ?: JSONObject.NULL)
                    put("toStatus", event.toStatus?.name ?: JSONObject.NULL)
                })
            }
        })
    }

    private fun decodeParcel(item: JSONObject): ParcelRecord {
        val historyArray = item.optJSONArray("history") ?: error("Paket-Historie fehlt oder ist beschädigt.")
        require(historyArray.length() <= MAX_HISTORY_EVENTS) { "Paket-Historie enthält zu viele Ereignisse." }
        val history = buildList {
            for (i in 0 until historyArray.length()) {
                val event = historyArray.optJSONObject(i) ?: error("Historieneintrag ist beschädigt.")
                val from = event.optString("fromStatus").takeIf { it.isNotBlank() && it != "null" }?.let(ParcelStatus::valueOf)
                val to = event.optString("toStatus").takeIf { it.isNotBlank() && it != "null" }?.let(ParcelStatus::valueOf)
                add(
                    ParcelEvent(
                        at = event.getLong("at"),
                        type = ParcelEventType.valueOf(event.getString("type")),
                        fromStatus = from,
                        toStatus = to
                    )
                )
            }
        }
        val archiveValue = item.opt("archivedAt")
        val archivedAt = if (archiveValue == null || archiveValue == JSONObject.NULL) null else item.getLong("archivedAt")
        return ParcelRecord(
            id = item.getString("id"),
            trackingNumber = item.getString("trackingNumber"),
            carrier = Carrier.valueOf(item.getString("carrier")),
            workType = WorkType.valueOf(item.getString("workType")),
            status = ParcelStatus.valueOf(item.getString("status")),
            createdAt = item.getLong("createdAt"),
            updatedAt = item.getLong("updatedAt"),
            history = history,
            archivedAt = archivedAt
        )
    }

    private fun encodeSettings(settings: ShopSettings): JSONObject = JSONObject().apply {
        put("shopName", settings.shopName)
        put("operatorRole", settings.operatorRole.name)
        put("deviceName", settings.deviceName)
        put("defaultCarrier", settings.defaultCarrier.name)
        put("printerMode", settings.printerMode.name)
        put("printerName", settings.printerName)
        put("testMode", true)
    }

    private fun decodeSettings(item: JSONObject): ShopSettings = ShopSettings(
        shopName = item.getString("shopName"),
        operatorRole = OperatorRole.valueOf(item.getString("operatorRole")),
        deviceName = item.getString("deviceName"),
        defaultCarrier = Carrier.valueOf(item.getString("defaultCarrier")),
        printerMode = PrinterMode.valueOf(item.getString("printerMode")),
        printerName = item.getString("printerName"),
        testMode = item.getBoolean("testMode").also { require(it) { "Testmodus muss aktiv bleiben." } }
    )

    private fun validateState(state: VaultState) {
        require(state.parcels.size <= MAX_RECORDS) { "Zu viele Paketvorgänge." }
        require(state.parcels.map { it.id }.distinct().size == state.parcels.size) { "Doppelte Paket-IDs im Datenbestand." }
        require(state.parcels.all(::isValidRecord)) { "Mindestens ein Paketdatensatz ist ungültig." }
        require(hasNoDuplicateActiveParcels(state.parcels)) { "Doppelte offene Sendungen im Datenbestand." }
        require(isValidSettings(state.settings)) { "Shop-Einstellungen sind ungültig." }
    }

    private fun isValidRecord(record: ParcelRecord): Boolean {
        if (record.id.isBlank() || record.id.length > 80) return false
        if (!at.trakuna.app.domain.CarrierDetector.isValidTrackingNumber(record.trackingNumber)) return false
        if (record.createdAt <= 0L || record.updatedAt < record.createdAt) return false
        if (record.archivedAt != null &&
            (record.archivedAt != record.updatedAt || !ParcelWorkflow.isTerminal(record.status))
        ) return false
        if (record.history.isEmpty() || record.history.size > MAX_HISTORY_EVENTS) return false
        if (record.history.first().type != ParcelEventType.CREATED ||
            record.history.first().at != record.createdAt ||
            record.history.first().fromStatus != null ||
            record.history.first().toStatus != ParcelStatus.OPEN
        ) return false
        if (record.history.zipWithNext().any { (a, b) -> b.at < a.at }) return false
        if (record.history.any { it.at !in record.createdAt..record.updatedAt }) return false

        var knownStatus = ParcelStatus.OPEN
        var isArchived = false
        for ((index, event) in record.history.withIndex()) {
            when (event.type) {
                ParcelEventType.CREATED -> if (index != 0) return false
                ParcelEventType.STATUS_CHANGED -> {
                    val from = event.fromStatus ?: return false
                    val to = event.toStatus ?: return false
                    if (knownStatus != ParcelStatus.OPEN ||
                        from != knownStatus ||
                        to !in setOf(ParcelStatus.COMPLETED, ParcelStatus.CANCELLED)
                    ) return false
                    knownStatus = to
                }
                ParcelEventType.CUSTOMER_PICKUP_CONFIRMED -> {
                    if (knownStatus != ParcelStatus.OPEN ||
                        event.fromStatus != ParcelStatus.OPEN ||
                        event.toStatus != ParcelStatus.COMPLETED ||
                        record.workType != WorkType.COURIER_ACCEPTANCE
                    ) return false
                    knownStatus = ParcelStatus.COMPLETED
                }
                ParcelEventType.COURIER_HANDOVER_CONFIRMED -> {
                    if (knownStatus != ParcelStatus.OPEN ||
                        event.fromStatus != ParcelStatus.OPEN ||
                        event.toStatus != ParcelStatus.COMPLETED ||
                        record.workType !in setOf(WorkType.CUSTOMER_ACCEPTANCE, WorkType.CUSTOMER_RETURN, WorkType.NEW_SHIPMENT)
                    ) return false
                    knownStatus = ParcelStatus.COMPLETED
                }
                ParcelEventType.ARCHIVED -> {
                    if (!ParcelWorkflow.isTerminal(knownStatus) ||
                        event.fromStatus != null || event.toStatus != null || isArchived
                    ) return false
                    isArchived = true
                }
                ParcelEventType.RESTORED -> {
                    if (!ParcelWorkflow.isTerminal(knownStatus) ||
                        event.fromStatus != null || event.toStatus != null || !isArchived
                    ) return false
                    isArchived = false
                }
            }
        }
        if (knownStatus != record.status) return false
        if ((record.archivedAt != null) != isArchived) return false
        val lastArchiveEvent = record.history.lastOrNull { it.type == ParcelEventType.ARCHIVED || it.type == ParcelEventType.RESTORED }
        if (record.archivedAt != null && (lastArchiveEvent?.type != ParcelEventType.ARCHIVED || lastArchiveEvent.at != record.archivedAt)) return false
        if (record.archivedAt == null && lastArchiveEvent?.type == ParcelEventType.ARCHIVED) return false
        return true
    }

    private fun hasNoDuplicateActiveParcels(records: List<ParcelRecord>): Boolean {
        val active = records.filter { it.archivedAt == null && it.status == ParcelStatus.OPEN }
        return active.map { it.trackingNumber.uppercase() }.distinct().size == active.size
    }

    private fun normalizeSetting(value: String, fallback: String): String =
        value.filterNot(Char::isISOControl)
            .trim()
            .replace(Regex("\\s+"), " ")
            .take(100)
            .ifBlank { fallback }

    private fun isValidSettings(settings: ShopSettings): Boolean =
        settings.shopName.isNotBlank() && settings.deviceName.isNotBlank() &&
            settings.shopName.length <= 100 && settings.deviceName.length <= 100 &&
            settings.printerName.length <= 100 && settings.testMode

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).apply {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            )
        }.generateKey()
    }

    private fun fail(reason: String): Boolean {
        lastStorageError = reason
        return false
    }

    private companion object {
        const val PREFERENCES = "trakuna-secure-vault-v1"
        const val KEY_VAULT = "encrypted_vault_v1"
        const val MAX_RECORDS = 500
        const val MAX_HISTORY_EVENTS = 100
        const val MAX_BACKUP_BYTES = 4 * 1024 * 1024
        const val BACKUP_FORMAT = "TRAKUNA_BACKUP_DATA"
        const val SCHEMA_VERSION = 1
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "at.trakuna.clean.local.vault.v1"
    }
}
