package at.trakuna.app.domain

enum class ParcelStatus {
    DRAFT, ACCEPTED, AWAITING_CARRIER, RECEIVED, HANDED_TO_CUSTOMER, HANDED_TO_CARRIER
}

/** Domain-only parcel record. Personal sender/recipient details belong in a separately protected shipment form. */
data class Parcel(
    val id: String,
    val carrierId: String? = null,
    val trackingNumber: String? = null,
    val status: ParcelStatus = ParcelStatus.DRAFT,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long = createdAtEpochMillis
) {
    init {
        require(id.isNotBlank()) { "Parcel id must not be blank" }
        require(carrierId == null || carrierId.isNotBlank()) { "Carrier id must not be blank" }
        require(trackingNumber == null || trackingNumber.isNotBlank()) { "Tracking number must not be blank" }
        require(updatedAtEpochMillis >= createdAtEpochMillis) { "Updated time cannot precede creation time" }
    }
}
