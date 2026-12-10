package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class PartnerHandoverRulesTest {
    private val gls = ParcelEntry("g1", "GLS-10001", "GLS")
    private val dpd = ParcelEntry("d1", "DPD-20001", "DPD")

    @Test
    fun enqueuePreservesExistingQueueAndDoesNotDuplicateParcels() {
        val initial = PartnerHandoverRules.enqueue(emptyList(), listOf(gls))
        val expanded = PartnerHandoverRules.enqueue(initial, listOf(gls, dpd))
        assertEquals(listOf("g1", "d1"), expanded.map { it.parcelId })
        assertEquals(PartnerHandoverRules.READY_TO_COPY, expanded[0].stage)
    }

    @Test
    fun nextReadyReturnsOnlyTheRequestedCarrier() {
        val queue = PartnerHandoverRules.enqueue(emptyList(), listOf(gls, dpd))
        assertEquals("g1", PartnerHandoverRules.nextReady(queue, listOf(gls, dpd), "GLS")?.parcelId)
        assertEquals("d1", PartnerHandoverRules.nextReady(queue, listOf(gls, dpd), "DPD")?.parcelId)
        assertNull(PartnerHandoverRules.nextReady(queue, listOf(gls, dpd), "Hermes"))
    }

    @Test
    fun copyingMovesOnlyToWaitingForSystemConfirmation() {
        val queue = PartnerHandoverRules.enqueue(emptyList(), listOf(gls, dpd))
        val copied = PartnerHandoverRules.markCopied(queue, "g1", 1234L)
        assertEquals(PartnerHandoverRules.WAITING_FOR_PARTNER_CONFIRMATION, copied[0].stage)
        assertEquals(1234L, copied[0].updatedAt)
        assertEquals(PartnerHandoverRules.READY_TO_COPY, copied[1].stage)
        assertTrue(PartnerHandoverRules.isQueued(copied, "g1"))
        assertFalse(PartnerHandoverRules.isQueued(copied, "missing"))
    }

    @Test
    fun copiedNumberIsNotAnAcknowledgement() {
        val queue = PartnerHandoverRules.enqueue(emptyList(), listOf(gls))
        val copied = PartnerHandoverRules.markCopied(queue, "g1", 1234L)
        assertTrue(copied.any { it.stage == PartnerHandoverRules.WAITING_FOR_PARTNER_CONFIRMATION })
        assertFalse(copied.any { it.stage == "CONFIRMED" || it.stage == "COMPLETED" })
    }
    @Test
    fun validateUpdateAllowsAppendAndOneWayCopyTransition() {
        val initial = PartnerHandoverRules.enqueue(emptyList(), listOf(gls))
        val expanded = PartnerHandoverRules.enqueue(initial, listOf(dpd))
        PartnerHandoverRules.validateUpdate(initial, expanded)

        val copied = PartnerHandoverRules.markCopied(expanded, "g1", 1234L)
        PartnerHandoverRules.validateUpdate(expanded, copied)
    }

    @Test
    fun validateUpdateRejectsRemovalAndReordering() {
        val queue = PartnerHandoverRules.enqueue(emptyList(), listOf(gls, dpd))
        assertThrows(IllegalArgumentException::class.java) {
            PartnerHandoverRules.validateUpdate(queue, emptyList())
        }
        assertThrows(IllegalArgumentException::class.java) {
            PartnerHandoverRules.validateUpdate(queue, queue.reversed())
        }
    }

    @Test
    fun validateUpdateRejectsResetOrRetimestampOfWaitingParcel() {
        val ready = PartnerHandoverRules.enqueue(emptyList(), listOf(gls))
        val waiting = PartnerHandoverRules.markCopied(ready, "g1", 1234L)
        assertThrows(IllegalArgumentException::class.java) {
            PartnerHandoverRules.validateUpdate(waiting, ready)
        }
        assertThrows(IllegalArgumentException::class.java) {
            PartnerHandoverRules.validateUpdate(waiting, listOf(waiting.single().copy(updatedAt = 5678L)))
        }
    }

    @Test
    fun validateUpdateRequiresNewEntriesToStartReady() {
        val invalid = listOf(
            PartnerHandoverRecord("g1", PartnerHandoverRules.WAITING_FOR_PARTNER_CONFIRMATION, 1234L)
        )
        assertThrows(IllegalArgumentException::class.java) {
            PartnerHandoverRules.validateUpdate(emptyList(), invalid)
        }
    }

}
