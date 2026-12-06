package at.trakuna.app.domain

object ParcelWorkflow {
    fun complete(parcel: ParcelRecord, now: Long = System.currentTimeMillis()): ParcelRecord? =
        transition(parcel, ParcelStatus.COMPLETED, now)

    fun cancel(parcel: ParcelRecord, now: Long = System.currentTimeMillis()): ParcelRecord? =
        transition(parcel, ParcelStatus.CANCELLED, now)

    fun archive(parcel: ParcelRecord, now: Long = System.currentTimeMillis()): ParcelRecord? {
        if (parcel.archivedAt != null || !isTerminal(parcel.status)) return null
        val changedAt = maxOf(parcel.updatedAt, now)
        return parcel.copy(
            updatedAt = changedAt,
            archivedAt = changedAt,
            history = (normalizedHistory(parcel) + ParcelEvent(changedAt, ParcelEventType.ARCHIVED)).takeLast(MAX_HISTORY)
        )
    }

    fun restore(parcel: ParcelRecord, now: Long = System.currentTimeMillis()): ParcelRecord? {
        if (parcel.archivedAt == null) return null
        val changedAt = maxOf(parcel.updatedAt, now)
        return parcel.copy(
            updatedAt = changedAt,
            archivedAt = null,
            history = (normalizedHistory(parcel) + ParcelEvent(changedAt, ParcelEventType.RESTORED)).takeLast(MAX_HISTORY)
        )
    }

    fun canPermanentlyDelete(parcel: ParcelRecord): Boolean =
        parcel.archivedAt != null && isTerminal(parcel.status)

    fun isTerminal(status: ParcelStatus): Boolean =
        status == ParcelStatus.COMPLETED || status == ParcelStatus.CANCELLED

    private fun transition(parcel: ParcelRecord, target: ParcelStatus, now: Long): ParcelRecord? {
        if (parcel.archivedAt != null || parcel.status != ParcelStatus.OPEN) return null
        val changedAt = maxOf(parcel.updatedAt, now)
        return parcel.copy(
            status = target,
            updatedAt = changedAt,
            history = (normalizedHistory(parcel) + ParcelEvent(changedAt, ParcelEventType.STATUS_CHANGED, parcel.status, target))
                .takeLast(MAX_HISTORY)
        )
    }

    private fun normalizedHistory(parcel: ParcelRecord): List<ParcelEvent> =
        parcel.history.ifEmpty {
            listOf(ParcelEvent(parcel.createdAt, ParcelEventType.CREATED, toStatus = ParcelStatus.OPEN))
        }

    private const val MAX_HISTORY = 100
}
