package at.trakuna.app.domain

object ParcelWorkflow {
    fun complete(parcel: ParcelRecord): ParcelRecord? =
        if (parcel.status == ParcelStatus.OPEN) parcel.copy(status = ParcelStatus.COMPLETED) else null

    fun cancel(parcel: ParcelRecord): ParcelRecord? =
        if (parcel.status == ParcelStatus.OPEN) parcel.copy(status = ParcelStatus.CANCELLED) else null
}
