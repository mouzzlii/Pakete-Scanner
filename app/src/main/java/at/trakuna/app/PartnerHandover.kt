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

    /**
     * Queue updates are append-only and monotonic until a real partner
     * acknowledgement workflow exists. A waiting parcel can never be reopened
     * or silently removed by a local UI action.
     */
    fun validateUpdate(
        existing: List<PartnerHandoverRecord>,
        proposed: List<PartnerHandoverRecord>
    ) {
        require(existing.map { it.parcelId }.distinct().size == existing.size) {
            "Bestehende Partnerwarteschlange enthält doppelte Sendungen."
        }
        require(proposed.map { it.parcelId }.distinct().size == proposed.size) {
            "Doppelte Sendung in der Partnerwarteschlange."
        }
        require(proposed.size >= existing.size) {
            "Einträge mit ausstehender Partnerbestätigung dürfen nicht aus der Warteschlange entfernt werden."
        }
        require(proposed.take(existing.size).map { it.parcelId } == existing.map { it.parcelId }) {
            "Die Reihenfolge bestehender Partnerübergaben darf nicht verändert werden."
        }
        val proposedById = proposed.associateBy { it.parcelId }
        existing.forEach { current ->
            val next = proposedById[current.parcelId]
                ?: throw IllegalArgumentException("Bestehende Partnerübergabe fehlt.")
            when (current.stage) {
                READY_TO_COPY -> require(
                    (next.stage == READY_TO_COPY && next.updatedAt == 0L) ||
                        (next.stage == WAITING_FOR_PARTNER_CONFIRMATION && next.updatedAt > 0L)
                ) { "Partnerübergabe darf nur einmal von bereit zu wartender Bestätigung wechseln." }
                WAITING_FOR_PARTNER_CONFIRMATION -> require(
                    next.stage == WAITING_FOR_PARTNER_CONFIRMATION &&
                        next.updatedAt == current.updatedAt
                ) { "Wartende Partnerübergaben dürfen lokal nicht zurückgesetzt oder verändert werden." }
                else -> throw IllegalArgumentException("Unbekannter bestehender Übergabestatus.")
            }
        }
        proposed.drop(existing.size).forEach { added ->
            require(added.stage == READY_TO_COPY && added.updatedAt == 0L) {
                "Neue Partnerübergaben müssen im Status READY_TO_COPY beginnen."
            }
        }
    }

    fun isQueued(queue: List<PartnerHandoverRecord>, parcelId: String): Boolean =
        queue.any { it.parcelId == parcelId }
}
