package at.trakuna.app.domain

import org.junit.Assert.*
import org.junit.Test

class SharedPrintJobTest {
    @Test fun queuedJobCanRepresentMultipleParcelLabels() {
        val job = SharedPrintJob(
            id = "job-1",
            shopId = "shop-1",
            createdByUserId = "user-1",
            idempotencyKey = "shop-1:request-1",
            parcelIds = listOf("parcel-1", "parcel-2"),
            documentReference = "private-doc-ref",
            createdAtEpochMillis = 100L
        )
        assertEquals(PrintJobStatus.QUEUED, job.status)
        assertEquals(2, job.parcelIds.size)
    }

    @Test fun duplicateParcelIdsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            SharedPrintJob(
                id = "job-1",
                shopId = "shop-1",
                createdByUserId = "user-1",
                idempotencyKey = "request-1",
                parcelIds = listOf("parcel-1", "parcel-1"),
                documentReference = "private-doc-ref",
                createdAtEpochMillis = 100L
            )
        }
    }

    @Test fun claimedJobMustNameTheDevice() {
        assertThrows(IllegalArgumentException::class.java) {
            SharedPrintJob(
                id = "job-1",
                shopId = "shop-1",
                createdByUserId = "user-1",
                idempotencyKey = "request-1",
                parcelIds = listOf("parcel-1"),
                documentReference = "private-doc-ref",
                status = PrintJobStatus.CLAIMED_BY_DEVICE,
                createdAtEpochMillis = 100L
            )
        }
    }
}
