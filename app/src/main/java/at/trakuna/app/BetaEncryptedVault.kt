package at.trakuna.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Single encrypted store for the Beta parcel list, warehouse and audit history.
 *
 * Migration is deliberately fail-closed: plaintext sources are removed only after
 * the encrypted vault has been written, reopened and fully validated. A damaged
 * vault is never replaced with an empty state and never falls back to stale files.
 */
internal class BetaEncryptedVault(context: Context) {
    private val appContext = context.applicationContext
    private val vaultFile = File(appContext.filesDir, VAULT_FILE)
    private val atomicFile = AtomicFile(vaultFile)
    private val cipher = AesGcmCipher(::getOrCreateKey)

    @Volatile private var lockedError: String? = null

    private data class VaultState(
        val parcels: List<ParcelEntry> = emptyList(),
        val warehouse: Map<String, WarehouseEntry> = emptyMap(),
        val auditLines: List<String> = emptyList(),
        val warehouseEnabled: Boolean = false,
        val handoverQueue: List<PartnerHandoverRecord> = emptyList(),
        val partnerLabels: List<PartnerLabelRecord> = emptyList()
    )

    @Synchronized
    fun initialize(): Boolean {
        return try {
            val hasVault = try {
                atomicFile.openRead().use { true }
            } catch (_: java.io.FileNotFoundException) {
                false
            }
            val migrationMetadata = appContext.getSharedPreferences(VAULT_META_PREFS, Context.MODE_PRIVATE)
            val migrationComplete = migrationMetadata.getBoolean(MIGRATION_COMPLETE_KEY, false)
            val state = if (hasVault) {
                readState().also(::validateState)
            } else {
                check(!migrationComplete) {
                    "Verschlüsselter Bestand fehlt nach abgeschlossener Migration. Alte Klartextdateien werden nicht als Ersatz verwendet."
                }
                readLegacyState().also(::validateState).also { legacy ->
                    writeState(legacy)
                    validateState(readState())
                }
            }
            validateState(state)
            if (!migrationComplete && !migrationMetadata.edit().putBoolean(MIGRATION_COMPLETE_KEY, true).commit()) {
                throw IllegalStateException("Vault-Migrationsstatus konnte nicht sicher gespeichert werden.")
            }
            removeLegacyPlaintext()
            lockedError = null
            true
        } catch (error: Exception) {
            lockedError = "Geschützter Paketbestand ist gesperrt. Daten wurden nicht gelöscht oder überschrieben. ${safeError(error)}"
            false
        }
    }

    @Synchronized
    fun storageError(): String? {
        lockedError?.let { return it }
        return try {
            validateState(readState())
            null
        } catch (error: Exception) {
            lockedError = "Geschützter Paketbestand ist nicht lesbar. Daten wurden nicht verändert. ${safeError(error)}"
            lockedError
        }
    }

    @Synchronized
    fun loadBatch(): List<ParcelEntry> = readUnlockedState().parcels

    @Synchronized
    fun saveBatch(entries: List<ParcelEntry>) {
        val state = readUnlockedState()
        require(entries.size <= MAX_PARCELS) { "Speicherlimit für Pakete erreicht." }
        val ids = entries.map { it.id }.toSet()
        state.handoverQueue.forEach { queued ->
            val before = state.parcels.firstOrNull { it.id == queued.parcelId }
            val after = entries.firstOrNull { it.id == queued.parcelId }
            require(before != null && after != null && before.code == after.code && before.carrier == after.carrier) {
                "Sendungen mit ausstehender Partnerbestätigung dürfen nicht entfernt oder geändert werden."
            }
        }
        val updated = state.copy(
            parcels = entries.toList(),
            warehouse = state.warehouse.filterKeys { it in ids }
        )
        writeState(updated)
    }

    @Synchronized
    fun loadHandoverQueue(): List<PartnerHandoverRecord> = readUnlockedState().handoverQueue.toList()

    @Synchronized
    fun saveHandoverQueue(entries: List<PartnerHandoverRecord>) {
        val state = readUnlockedState()
        require(entries.size <= MAX_PARCELS) { "Speicherlimit für Partnerübergaben erreicht." }
        require(entries.map { it.parcelId }.distinct().size == entries.size) { "Doppelte Sendung in der Partnerwarteschlange." }
        val parcelById = state.parcels.associateBy { it.id }
        require(entries.all { entry ->
            entry.parcelId in parcelById && entry.stage in PartnerHandoverRules.allowedStages &&
                (entry.stage == PartnerHandoverRules.READY_TO_COPY && entry.updatedAt == 0L ||
                    entry.stage == PartnerHandoverRules.WAITING_FOR_PARTNER_CONFIRMATION && entry.updatedAt > 0L)
        }) { "Partnerwarteschlange enthält ungültige oder nicht mehr vorhandene Sendungen." }
        PartnerHandoverRules.validateUpdate(state.handoverQueue, entries)
        writeState(state.copy(handoverQueue = entries.toList()))
    }

    @Synchronized
    fun loadPartnerLabels(): List<PartnerLabelRecord> = readUnlockedState().partnerLabels.toList()

    @Synchronized
    fun savePartnerLabels(entries: List<PartnerLabelRecord>) {
        val state = readUnlockedState()
        PartnerLabelArchiveRules.validateUpdate(state.partnerLabels, entries, state.parcels)
        writeState(state.copy(partnerLabels = entries.toList()))
    }

    @Synchronized
    fun loadWarehouse(): Map<String, WarehouseEntry> = readUnlockedState().warehouse

    @Synchronized
    fun saveWarehouse(entries: Map<String, WarehouseEntry>) {
        val state = readUnlockedState()
        // Preserve any legacy orphan rows during edits; removing a parcel prunes
        // its warehouse row atomically in saveBatch().
        writeState(state.copy(warehouse = entries.toMap()))
    }

    @Synchronized
    fun isWarehouseEnabled(): Boolean = readUnlockedState().warehouseEnabled

    @Synchronized
    fun saveWarehouseEnabled(enabled: Boolean) {
        val state = readUnlockedState()
        writeState(state.copy(warehouseEnabled = enabled))
    }

    @Synchronized
    fun appendAudit(row: String) {
        val state = readUnlockedState()
        val normalized = row.trimEnd('\n', '\r')
        val safeRow = AuditHistorySanitizer.sanitize(listOf(normalized)).singleOrNull()
            ?: throw IllegalArgumentException("Audit-Ereignis ist ungültig.")
        val updated = (state.auditLines + safeRow).takeLast(MAX_AUDIT_ROWS)
        writeState(state.copy(auditLines = updated))
    }

    @Synchronized
    fun loadAuditLines(): List<String> = readUnlockedState().auditLines

    private fun readUnlockedState(): VaultState {
        lockedError?.let { throw IllegalStateException(it) }
        return try {
            readState().also(::validateState)
        } catch (error: Exception) {
            lockedError = "Geschützter Paketbestand ist gesperrt. Daten wurden nicht verändert. ${safeError(error)}"
            throw IllegalStateException(lockedError, error)
        }
    }

    private fun readState(): VaultState {
        check(vaultFile.isFile) { "Verschlüsselter Datenspeicher fehlt." }
        require(vaultFile.length() in 1..MAX_ENCRYPTED_CHARS.toLong()) {
            "Verschlüsselter Datenspeicher hat eine ungültige Größe."
        }
        val encoded = atomicFile.openRead().bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        val root = JSONObject(cipher.decrypt(encoded))
        require(root.optInt("schemaVersion", -1) in 1..SCHEMA_VERSION) {
            "Vault-Version wird nicht unterstützt."
        }

        val parcelsJson = root.getJSONArray("parcels")
        require(parcelsJson.length() <= MAX_PARCELS) { "Zu viele Pakete im Datenspeicher." }
        val parcels = buildList {
            for (index in 0 until parcelsJson.length()) {
                val item = parcelsJson.getJSONObject(index)
                add(
                    ParcelEntry(
                        id = item.getString("id"),
                        code = item.getString("code"),
                        carrier = item.getString("carrier")
                    )
                )
            }
        }

        val warehouseJson = root.getJSONArray("warehouse")
        require(warehouseJson.length() <= MAX_PARCELS) { "Zu viele Lagereinträge im Datenspeicher." }
        val warehouse = linkedMapOf<String, WarehouseEntry>()
        for (index in 0 until warehouseJson.length()) {
            val item = warehouseJson.getJSONObject(index)
            val entry = WarehouseEntry(
                parcelId = item.getString("parcelId"),
                location = item.getString("location"),
                status = item.getString("status"),
                updatedAt = item.getLong("updatedAt")
            )
            require(warehouse.put(entry.parcelId, entry) == null) { "Doppelte Lager-ID im Datenspeicher." }
        }

        val handoverJson = root.optJSONArray("handoverQueue") ?: JSONArray()
        require(handoverJson.length() <= MAX_PARCELS) { "Zu viele Partnerübergaben im Datenspeicher." }
        val handoverQueue = buildList {
            for (index in 0 until handoverJson.length()) {
                val item = handoverJson.getJSONObject(index)
                add(PartnerHandoverRecord(
                    parcelId = item.getString("parcelId"),
                    stage = item.getString("stage"),
                    updatedAt = item.getLong("updatedAt")
                ))
            }
        }

        val partnerLabelsJson = root.optJSONArray("partnerLabels") ?: JSONArray()
        require(partnerLabelsJson.length() <= MAX_PARTNER_LABELS) { "Zu viele archivierte Etiketten." }
        val partnerLabels = buildList {
            for (index in 0 until partnerLabelsJson.length()) {
                val item = partnerLabelsJson.getJSONObject(index)
                val pageParcelIdsJson = item.optJSONArray("pageParcelIds") ?: JSONArray()
                val pageParcelIds = buildList {
                    for (page in 0 until pageParcelIdsJson.length()) add(pageParcelIdsJson.getString(page))
                }
                add(PartnerLabelRecord(
                    id = item.getString("id"),
                    fileName = item.getString("fileName"),
                    displayName = item.getString("displayName"),
                    pageCount = item.getInt("pageCount"),
                    importedAt = item.getLong("importedAt"),
                    pageParcelIds = pageParcelIds,
                    contentSha256 = if (item.has("contentSha256") && !item.isNull("contentSha256")) item.getString("contentSha256") else null,
                    pageParcelIdentities = buildList {
                        val identities = item.optJSONArray("pageParcelIdentities") ?: JSONArray()
                        require(identities.length() <= 100) { "Zu viele Seitenidentitäten." }
                        for (page in 0 until identities.length()) {
                            val identity = identities.getJSONObject(page)
                            add(PartnerLabelParcelIdentity(identity.getString("id"), identity.getString("code"), identity.getString("carrier")))
                        }
                    }
                ))
            }
        }

        val auditJson = root.getJSONArray("audit")
        require(auditJson.length() <= MAX_AUDIT_ROWS) { "Zu viele Verlaufseinträge." }
        val audit = buildList {
            for (index in 0 until auditJson.length()) add(auditJson.getString(index))
        }
        return VaultState(
            parcels = parcels,
            warehouse = warehouse,
            auditLines = audit,
            warehouseEnabled = root.optBoolean("warehouseEnabled", false),
            handoverQueue = handoverQueue,
            partnerLabels = partnerLabels
        )
    }

    private fun writeState(state: VaultState) {
        validateState(state)
        val encoded = cipher.encrypt(encodeState(state).toString())
        val output = atomicFile.startWrite()
        try {
            output.write(encoded.toByteArray(StandardCharsets.UTF_8))
            output.fd.sync()
            atomicFile.finishWrite(output)
        } catch (error: Exception) {
            atomicFile.failWrite(output)
            throw error
        }
        val verified = readState()
        validateState(verified)
        require(verified == state) { "Vault-Prüfung nach dem Speichern fehlgeschlagen." }
    }

    private fun encodeState(state: VaultState): JSONObject = JSONObject().apply {
        put("schemaVersion", SCHEMA_VERSION)
        put("warehouseEnabled", state.warehouseEnabled)
        put("parcels", JSONArray().apply {
            state.parcels.forEach { parcel ->
                put(JSONObject().apply {
                    put("id", parcel.id)
                    put("code", parcel.code)
                    put("carrier", parcel.carrier)
                })
            }
        })
        put("warehouse", JSONArray().apply {
            state.warehouse.values.sortedBy { it.parcelId }.forEach { entry ->
                put(JSONObject().apply {
                    put("parcelId", entry.parcelId)
                    put("location", entry.location)
                    put("status", entry.status)
                    put("updatedAt", entry.updatedAt)
                })
            }
        })
        put("audit", JSONArray().apply {
            state.auditLines.forEach { put(it) }
        })
        put("handoverQueue", JSONArray().apply {
            state.handoverQueue.forEach { entry ->
                put(JSONObject().apply {
                    put("parcelId", entry.parcelId)
                    put("stage", entry.stage)
                    put("updatedAt", entry.updatedAt)
                })
            }
        })
        put("partnerLabels", JSONArray().apply {
            state.partnerLabels.forEach { entry ->
                put(JSONObject().apply {
                    put("id", entry.id)
                    put("fileName", entry.fileName)
                    put("displayName", entry.displayName)
                    put("pageCount", entry.pageCount)
                    put("importedAt", entry.importedAt)
                    put("pageParcelIds", JSONArray(entry.pageParcelIds))
                    put("contentSha256", entry.contentSha256 ?: JSONObject.NULL)
                    put("pageParcelIdentities", JSONArray().apply {
                        entry.pageParcelIdentities.forEach { identity ->
                            put(JSONObject().apply {
                                put("id", identity.id)
                                put("code", identity.code)
                                put("carrier", identity.carrier)
                            })
                        }
                    })
                })
            }
        })
    }

    private fun readLegacyState(): VaultState {
        val parcelCandidates = listOf(
            File(appContext.filesDir, LEGACY_PARCELS_FILE),
            File(appContext.cacheDir, LEGACY_PARCELS_FILE)
        )
        val parcelSource = parcelCandidates.firstOrNull(::hasAtomicFileData)
        val parcels = parcelSource?.let { source ->
            readStrictLines(source).map { line ->
                val parts = line.split('\t', limit = 3)
                require(parts.size == 3 && parts[0].isNotBlank() && parts[1].length in 1..120) {
                    "Alte Paketliste enthält einen ungültigen Datensatz."
                }
                require(parts[2] in ALLOWED_STORED_CARRIERS) {
                    "Alte Paketliste enthält einen unbekannten Paketpartner."
                }
                ParcelEntry(parts[0], parts[1], parts[2])
            }
        }.orEmpty()

        val warehouseSource = File(appContext.filesDir, LEGACY_WAREHOUSE_FILE)
        val warehouse: Map<String, WarehouseEntry> = if (hasAtomicFileData(warehouseSource)) {
            buildMap {
                readStrictLines(warehouseSource).forEach { line ->
                    val parts = line.split('\t', limit = 4)
                    require(parts.size == 4 && parts[0].isNotBlank() && parts[2] in WarehouseRules.statuses) {
                        "Alte Lagerdatei enthält einen ungültigen Datensatz."
                    }
                    val timestamp = parts[3].toLongOrNull()
                        ?: throw IllegalArgumentException("Zeitstempel in alter Lagerdatei ist ungültig.")
                    require(timestamp > 0L) { "Zeitstempel in alter Lagerdatei ist ungültig." }
                    val location = WarehouseRules.normalizeLocation(parts[1])
                    require(location.isNotBlank() && location.length <= 60) {
                        "Lagerplatz in alter Lagerdatei ist ungültig."
                    }
                    val entry = WarehouseEntry(
                        parcelId = parts[0],
                        location = location,
                        status = parts[2],
                        updatedAt = timestamp
                    )
                    require(put(entry.parcelId, entry) == null) {
                        "Alte Lagerdatei enthält doppelte Paket-IDs."
                    }
                }
            }
        } else emptyMap()

        val auditSource = File(appContext.filesDir, LEGACY_AUDIT_FILE)
        val auditLines = if (hasAtomicFileData(auditSource)) {
            val legacyLines = readStrictLines(auditSource)
            val sanitized = AuditHistorySanitizer.sanitize(legacyLines)
            require(sanitized.size == legacyLines.size) {
                "Alte Verlaufdatei enthält beschädigte Zeilen. Quelldatei bleibt zur Wiederherstellung erhalten."
            }
            sanitized
        } else emptyList()

        val warehouseEnabled = appContext
            .getSharedPreferences(LEGACY_WAREHOUSE_PREFS, Context.MODE_PRIVATE)
            .getBoolean("enabled", false)

        return VaultState(parcels, warehouse, auditLines, warehouseEnabled)
    }

    private fun hasAtomicFileData(file: File): Boolean =
        file.isFile || File(file.path + ".bak").isFile

    private fun readStrictLines(file: File): List<String> {
        val input = AtomicFile(file).openRead()
        val text = input.bufferedReader(Charsets.UTF_8).use { reader ->
            require(file.length() <= MAX_LEGACY_FILE_BYTES) {
                "Alte Datendatei überschreitet die sichere Speichergrenze."
            }
            reader.readText()
        }
        if (text.isEmpty()) return emptyList()
        val lines = text.split('\n').let { parts ->
            if (parts.lastOrNull().isNullOrEmpty()) parts.dropLast(1) else parts
        }
        require(lines.none { it.isBlank() }) { "Alte Datendatei enthält eine unerwartete Leerzeile." }
        return lines.map { it.removeSuffix("\r") }
    }

    private fun removeLegacyPlaintext() {
        val files = listOf(
            File(appContext.filesDir, LEGACY_PARCELS_FILE),
            File(appContext.cacheDir, LEGACY_PARCELS_FILE),
            File(appContext.filesDir, LEGACY_WAREHOUSE_FILE),
            File(appContext.filesDir, LEGACY_AUDIT_FILE)
        ).flatMap { file -> listOf(file, File(file.path + ".bak")) }
        files.forEach { file ->
            if (file.exists() && !file.delete()) {
                throw IllegalStateException("Alte Klartextdatei konnte nicht entfernt werden: ${file.name}")
            }
        }
        val prefs = appContext.getSharedPreferences(LEGACY_WAREHOUSE_PREFS, Context.MODE_PRIVATE)
        if (prefs.contains("enabled") && !prefs.edit().remove("enabled").commit()) {
            throw IllegalStateException("Alte Lager-Einstellungen konnten nicht bereinigt werden.")
        }
    }

    private fun validateState(state: VaultState) {
        require(state.parcels.size <= MAX_PARCELS) { "Zu viele Pakete." }
        require(state.parcels.map { it.id }.distinct().size == state.parcels.size) { "Doppelte Paket-IDs." }
        require(state.parcels.map { it.code.uppercase(java.util.Locale.ROOT) }.distinct().size == state.parcels.size) {
            "Doppelte Sendungsnummern im Paketbestand."
        }
        require(state.parcels.all {
            it.id.isNotBlank() && it.id.length <= 100 &&
                it.code.length in 1..120 && it.carrier in ALLOWED_STORED_CARRIERS
        }) { "Paketbestand enthält ungültige Datensätze." }
        require(state.warehouse.size <= MAX_PARCELS) { "Zu viele Lagereinträge." }
        require(state.warehouse.all { (id, entry) ->
            id == entry.parcelId && id.isNotBlank() &&
                entry.location.isNotBlank() && entry.location.length <= 60 &&
                entry.status in WarehouseRules.statuses && entry.updatedAt > 0L
        }) { "Lagerbestand enthält ungültige Datensätze." }
        PartnerLabelArchiveRules.validateRecords(state.partnerLabels)
        require(state.partnerLabels.size <= MAX_PARTNER_LABELS) { "Zu viele archivierte Etiketten." }
        require(state.auditLines.size <= MAX_AUDIT_ROWS) { "Zu viele Verlaufseinträge." }
        require(AuditHistorySanitizer.sanitize(state.auditLines) == state.auditLines) {
            "Verlauf enthält ungültige oder nicht bereinigte Einträge."
        }
        val parcelIds = state.parcels.map { it.id }.toSet()
        require(state.handoverQueue.size <= MAX_PARCELS &&
            state.handoverQueue.map { it.parcelId }.distinct().size == state.handoverQueue.size &&
            state.handoverQueue.all { entry ->
                entry.parcelId in parcelIds && entry.stage in PartnerHandoverRules.allowedStages &&
                    (entry.stage == PartnerHandoverRules.READY_TO_COPY && entry.updatedAt == 0L ||
                        entry.stage == PartnerHandoverRules.WAITING_FOR_PARTNER_CONFIRMATION && entry.updatedAt > 0L)
            }) { "Partnerwarteschlange enthält ungültige oder verwaiste Einträge." }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        check(!vaultFile.exists()) {
            "Der zugehörige Android-Keystore-Schlüssel fehlt. Der vorhandene Datenbestand bleibt gesperrt."
        }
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

    private fun safeError(error: Exception): String = when (error) {
        is SecurityException -> "Android Keystore ist nicht verfügbar."
        is java.io.IOException -> "Datei konnte nicht sicher gelesen oder geschrieben werden."
        is javax.crypto.AEADBadTagException -> "Authentifizierung der verschlüsselten Daten fehlgeschlagen."
        else -> "Datenprüfung fehlgeschlagen (${error.javaClass.simpleName})."
    }

    private companion object {
        const val VAULT_FILE = "trakuna-beta-vault-v1.enc"
        const val SCHEMA_VERSION = 4
        const val MAX_PARCELS = 500
        const val MAX_PARTNER_LABELS = 1_000
        const val MAX_AUDIT_ROWS = 5_000
        const val MAX_ENCRYPTED_CHARS = 2_800_000
        const val MAX_LEGACY_FILE_BYTES = 2 * 1024 * 1024L
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "at.trakuna.beta.local.vault.v1"
        const val LEGACY_PARCELS_FILE = "trakuna-parcels-v2.txt"
        const val LEGACY_WAREHOUSE_FILE = "trakuna-warehouse-v1.tsv"
        const val LEGACY_AUDIT_FILE = "trakuna-history-v1.log"
        const val LEGACY_WAREHOUSE_PREFS = "trakuna-warehouse"
        const val VAULT_META_PREFS = "trakuna-beta-vault-meta"
        const val MIGRATION_COMPLETE_KEY = "migration_complete"
        val ALLOWED_STORED_CARRIERS = setOf(
            "Hermes", "DPD", "GLS", "UPS", "DHL", "FedEx", "Österreichische Post"
        )
    }
}
