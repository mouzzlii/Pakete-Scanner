package at.trakuna.app.domain

enum class AuditAction {
    MEMBER_SIGNED_IN,
    MEMBER_DEACTIVATED,
    PARCEL_SCANNED,
    PARCEL_REVIEWED,
    PARCEL_ACCEPTED,
    PARCEL_PICKUP_AUTHORIZED,
    PARCEL_HANDED_TO_CUSTOMER,
    CARRIER_DELIVERY_RECORDED,
    CARRIER_COLLECTION_RECORDED,
    PRINT_JOB_QUEUED,
    PRINT_JOB_SUBMITTED,
    PRINT_JOB_FAILED,
    PARTNER_CONNECTION_CHANGED,
    SHOP_SETTINGS_CHANGED
}

/**
 * Privacy-minimal event metadata. Never put full QR payloads, tracking numbers,
 * customer names, identity documents, credentials, or label contents in this model.
 */
data class AuditEvent(
    val id: String,
    val shopId: String,
    val actorUserId: String,
    val action: AuditAction,
    val subjectReference: String? = null,
    val occurredAtEpochMillis: Long,
    val outcomeCode: String? = null
) {
    init {
        require(id.isNotBlank())
        require(shopId.isNotBlank())
        require(actorUserId.isNotBlank())
        require(subjectReference == null || subjectReference.isNotBlank())
        require(occurredAtEpochMillis >= 0L)
        require(outcomeCode == null || outcomeCode.length <= 64)
    }
}
