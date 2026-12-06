package at.trakuna.app.domain

object ParcelWorkflow {
    fun complete(parcel: ParcelRecord, now: Long = System.currentTimeMillis()): ParcelRecord? =
        transition(parcel, ParcelStatus.COMPLETED, ParcelEventType.STATUS_CHANGED, now)

    fun cancel(parcel: ParcelRecord, now: Long = System.currentTimeMillis()): ParcelRecord? =
        transition(parcel, ParcelStatus.CANCELLED, ParcelEventType.STATUS_CHANGED, now)

    fun confirmCustomerPickup(parcel: ParcelRecord, now: Long = System.currentTimeMillis()): ParcelRecord? {
        if (parcel.workType != WorkType.COURIER_ACCEPTANCE) return null
        return transition(parcel, ParcelStatus.COMPLETED, ParcelEventType.CUSTOMER_PICKUP_CONFIRMED, now)
    }

    fun confirmCourierHandover(parcel: ParcelRecord, now: Long = System.currentTimeMillis()): ParcelRecord? {
        if (parcel.workType !in setOf(WorkType.CUSTOMER_ACCEPTANCE, WorkType.CUSTOMER_RETURN, WorkType.NEW_SHIPMENT)) return null
        return transition(parcel, ParcelStatus.COMPLETED, ParcelEventType.COURIER_HANDOVER_CONFIRMED, now)
    }

    fun archive(parcel: ParcelRecord, now: Long = System.currentTimeMillis()): ParcelRecord? {
        if (parcel.archivedAt != null || !isTerminal(parcel.status) || parcel.history.size >= MAX_HISTORY) return null
        val changedAt = maxOf(parcel.updatedAt, now)
        return parcel.copy(
            updatedAt = changedAt,
            archivedAt = changedAt,
            history = normalizedHistory(parcel) + ParcelEvent(changedAt, ParcelEventType.ARCHIVED)
        )
    }

    fun restore(parcel: ParcelRecord, now: Long = System.currentTimeMillis()): ParcelRecord? {
        if (parcel.archivedAt == null || parcel.history.size >= MAX_HISTORY) return null
        val changedAt = maxOf(parcel.updatedAt, now)
        return parcel.copy(
            updatedAt = changedAt,
            archivedAt = null,
            history = normalizedHistory(parcel) + ParcelEvent(changedAt, ParcelEventType.RESTORED)
        )
    }

    fun canPermanentlyDelete(parcel: ParcelRecord): Boolean =
        parcel.archivedAt != null && isTerminal(parcel.status)

    fun isTerminal(status: ParcelStatus): Boolean =
        status == ParcelStatus.COMPLETED || status == ParcelStatus.CANCELLED

    private fun transition(
        parcel: ParcelRecord,
        target: ParcelStatus,
        eventType: ParcelEventType,
        now: Long
    ): ParcelRecord? {
        if (parcel.archivedAt != null || parcel.status != ParcelStatus.OPEN || parcel.history.size >= MAX_HISTORY) return null
        val changedAt = maxOf(parcel.updatedAt, now)
        return parcel.copy(
            status = target,
            updatedAt = changedAt,
            history = normalizedHistory(parcel) + ParcelEvent(changedAt, eventType, parcel.status, target)
        )
    }

    private fun normalizedHistory(parcel: ParcelRecord): List<ParcelEvent> =
        parcel.history.ifEmpty {
            listOf(ParcelEvent(parcel.createdAt, ParcelEventType.CREATED, toStatus = ParcelStatus.OPEN))
        }

    private const val MAX_HISTORY = 100
}
