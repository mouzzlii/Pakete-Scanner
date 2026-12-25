package at.trakuna.app

import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

internal data class PartnerLabelParcelIdentity(val id: String, val code: String, val carrier: String) {
    companion object {
        fun from(parcel: ParcelEntry) = PartnerLabelParcelIdentity(parcel.id, parcel.code, parcel.carrier)
    }
}

/**
 * Metadata for an immutable app-private carrier PDF. Pre-v4 mappings without
 * an identity or source fingerprint are retained but must be checked again.
 */
internal data class PartnerLabelRecord(
    val id: String,
    val fileName: String,
    val displayName: String,
    val pageCount: Int,
    val importedAt: Long,
    val pageParcelIds: List<String> = emptyList(),
    val contentSha256: String? = null,
    val pageParcelIdentities: List<PartnerLabelParcelIdentity> = emptyList()
)

internal object PartnerLabelPdfIntegrity {
    const val MAX_BYTES = 20 * 1024 * 1024
    private val digestPattern = Regex("^[a-f0-9]{64}$")
    fun validDigest(digest: String) = digestPattern.matches(digest)
    fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(java.util.Locale.ROOT, it.toInt() and 0xff) }

    /** Read one bounded immutable copy. Never supply bytes to the spooler before checking the digest. */
    fun readVerified(file: File, expectedSha256: String? = null): ByteArray {
        require(file.isFile && file.length() in 1..MAX_BYTES.toLong()) { "Original-PDF fehlt oder ist zu groß." }
        val bytes = file.inputStream().use { input ->
            ByteArrayOutputStream().use { output ->
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_BYTES) { "Original-PDF ist zu groß." }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        }
        val signature = "%PDF-".toByteArray(Charsets.US_ASCII)
        require(bytes.size >= signature.size && bytes.copyOfRange(0, signature.size).contentEquals(signature)) {
            "PDF-Signatur ungültig."
        }
        require(expectedSha256 == null || (validDigest(expectedSha256) && digest(bytes) == expectedSha256)) {
            "Das archivierte Original-PDF wurde verändert."
        }
        return bytes
    }
}

internal object PartnerLabelArchiveRules {
    /** Originals are passed through unmodified: only an explicit full-document request is safe. */
    fun fullDocumentRequested(ranges: List<IntRange>?, pageCount: Int): Boolean {
        if (pageCount !in 1..100 || ranges.isNullOrEmpty()) return false
        if (ranges.size == 1 && ranges.single() == (0..Int.MAX_VALUE)) return true
        if (ranges.any { it.isEmpty() || it.first < 0 || it.last >= pageCount }) return false
        return (0 until pageCount).all { page -> ranges.any { page in it } }
    }

    private val fileNamePattern = Regex("^partner-label-[A-Za-z0-9-]{1,64}\\.pdf$")
    private val mappingCarriers = setOf("Hermes", "DPD", "GLS", "UPS", "DHL", "FedEx")

    fun validateRecord(record: PartnerLabelRecord) {
        require(record.id.matches(Regex("^[A-Za-z0-9-]{1,64}$"))) { "Ungültige Etiketten-ID." }
        require(fileNamePattern.matches(record.fileName)) { "Ungültiger Etiketten-Dateiname." }
        require(record.displayName.isNotBlank() && record.displayName.length <= 120 &&
            record.displayName.none { it.isISOControl() }) { "Ungültiger Etikettenname." }
        require(record.pageCount in 1..100) { "Ungültige PDF-Seitenzahl." }
        require(record.importedAt > 0L) { "Ungültiger Importzeitpunkt." }
        require(record.contentSha256 == null || PartnerLabelPdfIntegrity.validDigest(record.contentSha256)) {
            "Ungültiger PDF-Fingerabdruck."
        }
        require(record.pageParcelIds.isEmpty() ||
            (record.pageParcelIds.size == record.pageCount &&
                record.pageParcelIds.all { it.isNotBlank() && it.length <= 100 } &&
                record.pageParcelIds.distinct().size == record.pageParcelIds.size)) {
            "Die Seitenzuordnung ist unvollständig oder enthält doppelte Sendungen."
        }
        val identities = record.pageParcelIdentities
        require(identities.isEmpty() || (record.contentSha256 != null &&
            identities.map { it.id } == record.pageParcelIds &&
            identities.size == record.pageCount &&
            identities.all { it.code.isNotBlank() && it.code.length <= 120 && it.carrier in mappingCarriers } &&
            identities.map { it.carrier }.distinct().size == 1)) {
            "Die geprüften Sendungsidentitäten passen nicht zur Seitenzuordnung."
        }
    }

    /** This list intentionally includes queued/waiting parcels, independent of the handover selection. */
    fun eligibleParcels(
        records: List<PartnerLabelRecord>, labelId: String, parcels: List<ParcelEntry>,
        assignedIds: List<String>, currentId: String?
    ): List<ParcelEntry> {
        val otherLabelIds = records.filter { it.id != labelId }.flatMap { it.pageParcelIds }.toSet()
        val otherPages = assignedIds.filter { it != currentId }.toSet()
        val otherCarriers = parcels.filter { it.id in otherPages }.map { it.carrier }.distinct()
        if (otherCarriers.size > 1 || parcels.count { it.id in otherPages } != otherPages.size) return emptyList()
        return parcels.filter { parcel ->
            parcel.carrier in mappingCarriers && parcel.id !in otherLabelIds && parcel.id !in otherPages &&
                (otherCarriers.isEmpty() || parcel.carrier == otherCarriers.single())
        }
    }

    fun bindPages(
        records: List<PartnerLabelRecord>, labelId: String, pages: List<ParcelEntry>, digest: String
    ): List<PartnerLabelRecord> {
        val record = records.firstOrNull { it.id == labelId }
            ?: throw IllegalArgumentException("Etikett wurde im Archiv nicht gefunden.")
        require(PartnerLabelPdfIntegrity.validDigest(digest) &&
            (record.contentSha256 == null || record.contentSha256 == digest)) { "Original-PDF stimmt nicht mehr überein." }
        require(pages.size == record.pageCount && pages.map { it.id }.distinct().size == pages.size &&
            pages.map { it.carrier }.distinct().size == 1 && pages.all { it.carrier in mappingCarriers }) {
            "Für jede Seite muss eine eindeutige Sendung desselben Paketdienstes gewählt werden."
        }
        val alreadyAssigned = records.filter { it.id != labelId }.flatMap { it.pageParcelIds }.toSet()
        require(pages.none { it.id in alreadyAssigned }) { "Eine Sendung ist bereits einem anderen Etikett zugeordnet." }
        return records.map {
            if (it.id != labelId) it else it.copy(
                pageParcelIds = pages.map { page -> page.id },
                contentSha256 = digest,
                pageParcelIdentities = pages.map { PartnerLabelParcelIdentity.from(it) }
            )
        }.also(::validateRecords)
    }

    fun readyToPrint(record: PartnerLabelRecord, parcelsInPageOrder: List<ParcelEntry>): Boolean =
        runCatching { validateRecord(record) }.isSuccess && record.contentSha256 != null &&
            record.pageParcelIdentities.size == record.pageCount &&
            parcelsInPageOrder.map { PartnerLabelParcelIdentity.from(it) } == record.pageParcelIdentities

    fun validateRecords(records: List<PartnerLabelRecord>) {
        require(records.size <= 1_000) { "Zu viele archivierte Etiketten." }
        require(records.map { it.id }.distinct().size == records.size) { "Doppelte Etiketten-ID." }
        require(records.map { it.fileName }.distinct().size == records.size) { "Doppelte Etiketten-Datei." }
        records.forEach(::validateRecord)
        val assigned = records.flatMap { it.pageParcelIds }
        require(assigned.distinct().size == assigned.size) { "Eine Sendung ist mehreren Etikettenseiten zugeordnet." }
    }

    /** Vault-level check: a changed mapping must refer to the current parcel identity, not merely its ID. */
    fun validateUpdate(existing: List<PartnerLabelRecord>, proposed: List<PartnerLabelRecord>, parcels: List<ParcelEntry>) {
        validateRecords(existing)
        validateRecords(proposed)
        require(proposed.size >= existing.size) { "Archivierte Originaletiketten dürfen nicht entfernt werden." }
        require(proposed.take(existing.size).map { it.id } == existing.map { it.id }) {
            "Die Reihenfolge archivierter Originaletiketten darf nicht verändert werden."
        }
        val byId = parcels.associateBy { it.id }
        existing.forEachIndexed { index, current ->
            val next = proposed[index]
            require(current.copy(
                pageParcelIds = next.pageParcelIds,
                contentSha256 = next.contentSha256,
                pageParcelIdentities = next.pageParcelIdentities
            ) == next) { "Archivierte Originaldateien und Importdaten dürfen nicht verändert werden." }
            require(current.contentSha256 == null || current.contentSha256 == next.contentSha256) {
                "Der Fingerabdruck eines Originaletiketts darf nicht verändert werden."
            }
            if (current != next) {
                require(next.pageParcelIds.isNotEmpty() &&
                    readyToPrint(next, next.pageParcelIds.mapNotNull(byId::get))) {
                    "Die geprüfte Zuordnung stimmt nicht mit dem aktuellen Paketbestand überein."
                }
            }
        }
        proposed.drop(existing.size).forEach {
            require(it.pageParcelIds.isEmpty() && it.pageParcelIdentities.isEmpty() && it.contentSha256 != null) {
                "Neue Etiketten müssen mit Fingerabdruck und zunächst unzugeordnet archiviert werden."
            }
        }
    }
}
