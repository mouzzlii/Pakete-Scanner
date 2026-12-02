package at.trakuna.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuditEventTest {
    @Test fun acceptsMinimalAuditMetadata() {
        val event = AuditEvent(
            id = "event-1",
            shopId = "shop-1",
            actorUserId = "user-1",
            action = AuditAction.PARCEL_SCANNED,
            subjectReference = "parcel-1",
            occurredAtEpochMillis = 100L
        )
        assertEquals(AuditAction.PARCEL_SCANNED, event.action)
        assertNull(event.outcomeCode)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOversizedOutcomeCode() {
        AuditEvent(
            id = "event-1",
            shopId = "shop-1",
            actorUserId = "user-1",
            action = AuditAction.PARCEL_SCANNED,
            occurredAtEpochMillis = 100L,
            outcomeCode = "x".repeat(65)
        )
    }
}
