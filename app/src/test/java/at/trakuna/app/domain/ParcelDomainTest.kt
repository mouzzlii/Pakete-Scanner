package at.trakuna.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ParcelDomainTest {
    @Test fun parcelDefaultsToDraftAndKeepsTimestamp() {
        val parcel = Parcel(id = "p-1", createdAtEpochMillis = 100L)
        assertEquals(ParcelStatus.DRAFT, parcel.status)
        assertEquals(100L, parcel.updatedAtEpochMillis)
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankParcelIdIsRejected() {
        Parcel(id = " ", createdAtEpochMillis = 100L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun updateTimestampCannotPrecedeCreation() {
        Parcel(id = "p-1", createdAtEpochMillis = 100L, updatedAtEpochMillis = 99L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun workflowCannotContainDuplicateParcelIds() {
        WorkflowInstance(
            id = "wf-1",
            type = WorkflowType.SHIPMENT_ACCEPT,
            status = WorkflowStatus.READY,
            parcelIds = listOf("p-1", "p-1"),
            createdAtEpochMillis = 100L
        )
    }
}
