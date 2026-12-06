package at.trakuna.app.domain

enum class WorkflowType {
    SHIPMENT_CREATE_FROM_QR,
    SHIPMENT_ACCEPT,
    CUSTOMER_RETURN,
    SHIPMENT_CREATE_AT_COUNTER,
    PARCEL_PICKUP,
    CARRIER_DELIVERY,
    CARRIER_COLLECTION
}

enum class WorkflowStatus {
    SCANNED, NEEDS_REVIEW, READY, DATA_REQUIRED, SUBMITTED, LABEL_RECEIVED,
    PRINT_SUBMITTED, PRINT_CONFIRMED, ACCEPTED, AWAITING_CARRIER,
    PICKUP_PENDING, AUTHORIZED, HANDED_TO_CUSTOMER, EXPECTED, RECEIVED,
    HANDOVER_READY, HANDED_TO_CARRIER, FAILED, CANCELLED
}

data class WorkflowInstance(
    val id: String,
    val type: WorkflowType,
    val status: WorkflowStatus,
    val parcelIds: List<String>,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long = createdAtEpochMillis
) {
    init {
        require(id.isNotBlank()) { "Workflow id must not be blank" }
        require(parcelIds.isNotEmpty()) { "A workflow must reference at least one parcel" }
        require(parcelIds.all { it.isNotBlank() }) { "Parcel ids must not be blank" }
        require(parcelIds.distinct().size == parcelIds.size) { "A parcel may only occur once in a workflow" }
        require(updatedAtEpochMillis >= createdAtEpochMillis) { "Updated time cannot precede creation time" }
    }
}
