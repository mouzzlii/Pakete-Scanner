package at.trakuna.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedPrintJobTest {
    private fun job(
        status: PrintJobStatus = PrintJobStatus.QUEUED,
        claimedBy: String? = null
    ) = SharedPrintJob(
        id = "job-1",
        shopId = "shop-1",
        createdByUserId = "user-1",
        idempotencyKey = "idem-1",
        parcelIds = listOf("parcel-1"),
        documentReference = "local-device://device-1/label-1",
        status = status,
        createdAtEpochMillis = 100L,
        claimedByDeviceId = claimedBy
    )

    @Test fun queuedJobDoesNotRequireClaimingDevice() {
        assertNull(job().claimedByDeviceId)
        assertEquals(PrintJobStatus.QUEUED, job().status)
    }

    @Test(expected = IllegalArgumentException::class)
    fun claimedJobRequiresDeviceIdentity() {
        job(status = PrintJobStatus.CLAIMED_BY_DEVICE)
    }

    @Test fun claimedJobAcceptsDeviceIdentity() {
        assertEquals("device-1", job(
            status = PrintJobStatus.CLAIMED_BY_DEVICE,
            claimedBy = "device-1"
        ).claimedByDeviceId)
    }

    @Test(expected = IllegalArgumentException::class)
    fun duplicateParcelIdsAreRejected() {
        SharedPrintJob(
            id = "job-1", shopId = "shop-1", createdByUserId = "user-1",
            idempotencyKey = "idem-1", parcelIds = listOf("parcel-1", "parcel-1"),
            documentReference = "local-device://device-1/label-1",
            createdAtEpochMillis = 100L
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun backwardsUpdateTimeIsRejected() {
        SharedPrintJob(
            id = "job-1", shopId = "shop-1", createdByUserId = "user-1",
            idempotencyKey = "idem-1", parcelIds = listOf("parcel-1"),
            documentReference = "local-device://device-1/label-1",
            createdAtEpochMillis = 100L, updatedAtEpochMillis = 99L
        )
    }
}
