package at.trakuna.app.domain

enum class PrintJobStatus {
    QUEUED,
    CLAIMED_BY_DEVICE,
    SUBMITTED_TO_ANDROID_PRINT,
    FAILED,
    CANCELLED
}

/**
 * A shared queue item. SUBMITTED_TO_ANDROID_PRINT means Android accepted the hand-off;
 * it does not prove that paper physically came out of the printer.
 */
data class SharedPrintJob(
    val id: String,
    val shopId: String,
    val createdByUserId: String,
    val idempotencyKey: String,
    val parcelIds: List<String>,
    val documentReference: String,
    val status: PrintJobStatus = PrintJobStatus.QUEUED,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long = createdAtEpochMillis,
    val claimedByDeviceId: String? = null
) {
    init {
        require(id.isNotBlank())
        require(shopId.isNotBlank())
        require(createdByUserId.isNotBlank())
        require(idempotencyKey.isNotBlank())
        require(parcelIds.isNotEmpty())
        require(parcelIds.all { it.isNotBlank() })
        require(parcelIds.distinct().size == parcelIds.size)
        require(documentReference.isNotBlank())
        require(createdAtEpochMillis >= 0L)
        require(updatedAtEpochMillis >= createdAtEpochMillis)
        require(claimedByDeviceId == null || claimedByDeviceId.isNotBlank())
        if (status == PrintJobStatus.CLAIMED_BY_DEVICE) {
            require(!claimedByDeviceId.isNullOrBlank()) {
                "A claimed print job must identify the claiming device"
            }
        }
    }
}
