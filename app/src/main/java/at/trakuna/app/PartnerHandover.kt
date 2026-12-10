package at.trakuna.app

/**
 * Durable handover queue. Copying a tracking number is never treated as a
 * carrier acknowledgement or as proof that a shipment has been created.
 */
internal data class PartnerHandoverRecord(
    val parcelId: String,
    val stage: String,
    val updatedAt: Long
)

internal object PartnerHandoverRules {
    const val READY_TO_COPY = "READY_TO_COPY"
    const val WAITING_FOR_PARTNER_CONFIRMATION = "WAITING_FOR_PARTNER_CONFIRMATION"
    val allowedStages = setOf(READY_TO_COPY, WAITING_FOR_PARTNER_CONFIRMATION)

    fun enqueue(existing: List<PartnerHandoverRecord>, parcels: List<ParcelEntry>): List<PartnerHandoverRecord> {
        require(parcels.map { it.id }.distinct().size == parcels.size) { "Doppelte Sendung in der Auswahl." }
        val existingIds = existing.map { it.parcelId }.toSet()
        return existing + parcels.filterNot { it.id in existingIds }.map {
            PartnerHandoverRecord(it.id, READY_TO_COPY, 0L)
        }
    }

    fun nextReady(queue: List<PartnerHandoverRecord>, parcels: List<ParcelEntry>, carrier: String): PartnerHandoverRecord? {
        val carrierById = parcels.associate { it.id to it.carrier }
        return queue.firstOrNull { it.stage == READY_TO_COPY && carrierById[it.parcelId] == carrier }
    }

    fun markCopied(queue: List<PartnerHandoverRecord>, parcelId: String, timestamp: Long): List<PartnerHandoverRecord> {
        require(timestamp > 0L) { "Ungültiger Übergabezeitpunkt." }
        require(queue.any { it.parcelId == parcelId && it.stage == READY_TO_COPY }) {
            "Sendung ist nicht zum Kopieren bereit."
        }
        return queue.map {
            if (it.parcelId == parcelId) it.copy(stage = WAITING_FOR_PARTNER_CONFIRMATION, updatedAt = timestamp) else it
        }
    }

    fun isQueued(queue: List<PartnerHandoverRecord>, parcelId: String): Boolean =
        queue.any { it.parcelId == parcelId }
}
