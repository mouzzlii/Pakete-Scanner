package at.trakuna.app.domain

object ParcelWorkflow {
    /**
     * New records must start as a pristine open workflow. Tasks that find or
     * complete an existing parcel must never create a new parcel record.
     */
    fun isNewRecord(record: ParcelRecord): Boolean =
        record.status == ParcelStatus.OPEN &&
            record.archivedAt == null &&
            record.updatedAt == record.createdAt &&
            record.workType !in setOf(
                WorkType.CUSTOMER_PICKUP,
                WorkType.CUSTOMER_QR,
                WorkType.COURIER_HANDOVER
            ) &&
            record.history == listOf(
                ParcelEvent(record.createdAt, ParcelEventType.CREATED, toStatus = ParcelStatus.OPEN)
            )

    /**
     * Accept only a single legal append-only transition from the latest stored
     * state. This rejects stale UI snapshots, duplicate taps and attempts to
     * rewrite identity or carrier data through the general save path.
     */
    fun isAllowedSuccessor(current: ParcelRecord, next: ParcelRecord): Boolean {
        if (current.id != next.id ||
            current.trackingNumber != next.trackingNumber ||
            current.carrier != next.carrier ||
            current.workType != next.workType ||
            current.createdAt != next.createdAt
        ) return false

        if (current.status != ParcelStatus.OPEN ||
            current.archivedAt != null ||
            next.archivedAt != null
        ) return false

        if (next.history.size != current.history.size + 1 ||
            next.history.dropLast(1) != current.history ||
            next.updatedAt < current.updatedAt
        ) return false

        val event = next.history.last()
        if (event.at != next.updatedAt || event.at < current.updatedAt) return false

        return when (event.type) {
            ParcelEventType.STATUS_CHANGED ->
                event.fromStatus == ParcelStatus.OPEN &&
                    event.toStatus in setOf(ParcelStatus.COMPLETED, ParcelStatus.CANCELLED) &&
                    next.status == event.toStatus

            ParcelEventType.CUSTOMER_PICKUP_CONFIRMED ->
                current.workType == WorkType.COURIER_ACCEPTANCE &&
                    event.fromStatus == ParcelStatus.OPEN &&
                    event.toStatus == ParcelStatus.COMPLETED &&
                    next.status == ParcelStatus.COMPLETED

            ParcelEventType.COURIER_HANDOVER_CONFIRMED ->
                current.workType in setOf(
                    WorkType.CUSTOMER_ACCEPTANCE,
                    WorkType.CUSTOMER_RETURN,
                    WorkType.NEW_SHIPMENT
                ) &&
                    event.fromStatus == ParcelStatus.OPEN &&
                    event.toStatus == ParcelStatus.COMPLETED &&
                    next.status == ParcelStatus.COMPLETED

            ParcelEventType.CREATED,
            ParcelEventType.ARCHIVED,
            ParcelEventType.RESTORED -> false
        }
    }

    fun complete(parcel: ParcelRecord, now: Long = System.currentTimeMillis()): ParcelRecord? =
        transition(parcel, ParcelStatus.COMPLETED, ParcelEventType.STATUS_CHANGED, now)
(parcel: ParcelRecord, now: Long = System.currentTimeMillis()): ParcelRecord? =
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
