package at.trakuna.app

/**
 * Metadata for an immutable, app-private copy of a carrier-generated PDF.
 * pageParcelIds is empty until a human explicitly maps every PDF page.
 */
internal data class PartnerLabelRecord(
    val id: String,
    val fileName: String,
    val displayName: String,
    val pageCount: Int,
    val importedAt: Long,
    val pageParcelIds: List<String> = emptyList()
)

internal object PartnerLabelArchiveRules {
    private val fileNamePattern = Regex("^partner-label-[A-Za-z0-9-]{1,64}\\.pdf$")

    fun validateRecord(record: PartnerLabelRecord) {
        require(record.id.matches(Regex("^[A-Za-z0-9-]{1,64}$"))) { "Ungültige Etiketten-ID." }
        require(fileNamePattern.matches(record.fileName)) { "Ungültiger Etiketten-Dateiname." }
        require(record.displayName.isNotBlank() && record.displayName.length <= 120 &&
            record.displayName.none { it.isISOControl() }) { "Ungültiger Etikettenname." }
        require(record.pageCount in 1..100) { "Ungültige PDF-Seitenzahl." }
        require(record.importedAt > 0L) { "Ungültiger Importzeitpunkt." }
        require(record.pageParcelIds.isEmpty() ||
            (record.pageParcelIds.size == record.pageCount &&
                record.pageParcelIds.all { it.isNotBlank() && it.length <= 100 } &&
                record.pageParcelIds.distinct().size == record.pageParcelIds.size)) {
            "Die Seitenzuordnung ist unvollständig oder enthält doppelte Sendungen."
        }
    }

    fun assignPages(
        records: List<PartnerLabelRecord>,
        labelId: String,
        pageParcelIds: List<String>
    ): List<PartnerLabelRecord> {
        val record = records.firstOrNull { it.id == labelId }
            ?: throw IllegalArgumentException("Etikett wurde im Archiv nicht gefunden.")
        require(record.pageParcelIds.isEmpty()) { "Dieses Etikett ist bereits zugeordnet." }
        require(pageParcelIds.size == record.pageCount) {
            "Für jede PDF-Seite muss genau eine Sendung ausgewählt werden."
        }
        require(pageParcelIds.all { it.isNotBlank() && it.length <= 100 } &&
            pageParcelIds.distinct().size == pageParcelIds.size) {
            "Jede Sendung darf in dieser Zuordnung nur einmal vorkommen."
        }
        val alreadyAssigned = records
            .filter { it.id != labelId }
            .flatMap { it.pageParcelIds }
            .toSet()
        require(pageParcelIds.none { it in alreadyAssigned }) {
            "Mindestens eine Sendung ist bereits einem anderen Etikett zugeordnet."
        }
        return records.map { if (it.id == labelId) it.copy(pageParcelIds = pageParcelIds.toList()) else it }
            .also(::validateRecords)
    }

    fun validateRecords(records: List<PartnerLabelRecord>) {
        require(records.size <= 1_000) { "Zu viele archivierte Etiketten." }
        require(records.map { it.id }.distinct().size == records.size) { "Doppelte Etiketten-ID." }
        require(records.map { it.fileName }.distinct().size == records.size) { "Doppelte Etiketten-Datei." }
        records.forEach(::validateRecord)
        val assigned = records.flatMap { it.pageParcelIds }
        require(assigned.distinct().size == assigned.size) {
            "Eine Sendung ist mehreren Etikettenseiten zugeordnet."
        }
    }

    fun validateUpdate(existing: List<PartnerLabelRecord>, proposed: List<PartnerLabelRecord>) {
        validateRecords(existing)
        validateRecords(proposed)
        require(proposed.size >= existing.size) { "Archivierte Originaletiketten dürfen nicht entfernt werden." }
        require(proposed.take(existing.size).map { it.id } == existing.map { it.id }) {
            "Die Reihenfolge archivierter Originaletiketten darf nicht verändert werden."
        }
        existing.forEachIndexed { index, current ->
            val next = proposed[index]
            require(current.copy(pageParcelIds = next.pageParcelIds) == next) {
                "Archivierte Originaldateien und Importdaten dürfen nicht verändert werden."
            }
            if (current.pageParcelIds.isNotEmpty()) {
                require(next.pageParcelIds == current.pageParcelIds) {
                    "Eine bestätigte Seitenzuordnung darf nicht stillschweigend geändert werden."
                }
            } else {
                require(next.pageParcelIds.isEmpty() ||
                    (next.pageParcelIds.size == current.pageCount &&
                        next.pageParcelIds.distinct().size == current.pageCount)) {
                    "Die Seitenzuordnung ist ungültig."
                }
            }
        }
        proposed.drop(existing.size).forEach {
            require(it.pageParcelIds.isEmpty()) { "Neue Etiketten müssen zunächst unzugeordnet archiviert werden." }
        }
    }
}
