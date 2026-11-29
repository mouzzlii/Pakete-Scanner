package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanBatchWorkflowTest {
    @Test fun addsSeveralDistinctCodesAndDetectsKnownCarriers() {
        val first = ScanBatchWorkflow.add(emptyList(), "1041606105947440140304", "one") as ScanBatchAddResult.Added
        val second = ScanBatchWorkflow.add(listOf(first.item), "1Z999AA10123456784", "two") as ScanBatchAddResult.Added

        assertEquals("hermes", first.item.carrierId)
        assertEquals("ups", second.item.carrierId)
        assertEquals(2, listOf(first.item, second.item).size)
    }

    @Test fun keepsUnknownCodesUnassignedUntilOperatorChoosesPartner() {
        val result = ScanBatchWorkflow.add(emptyList(), "UNKNOWN-REF-2026", "one") as ScanBatchAddResult.Added
        assertEquals(null, result.item.carrierId)
        assertFalse(ScanBatchWorkflow.canConfirm(listOf(result.item)))

        val assigned = ScanBatchWorkflow.assignCarrier(listOf(result.item), "one", "gls")
        assertEquals("gls", assigned.single().carrierId)
        assertTrue(ScanBatchWorkflow.canConfirm(assigned))
    }

    @Test fun rejectsDuplicateCodesWithoutAddingSecondItem() {
        val first = ScanBatchWorkflow.add(emptyList(), "1Z999AA10123456784", "one") as ScanBatchAddResult.Added
        val duplicate = ScanBatchWorkflow.add(listOf(first.item), "1z999aa10123456784", "two")
        assertTrue(duplicate is ScanBatchAddResult.Duplicate)
    }

    @Test fun glsUsesMixedAlphanumericTrackIdInsteadOfNumericParcelReference() {
        val result = ScanBatchWorkflow.add(emptyList(), "GLS Track-ID: P3L11002 872123456789", "one") as ScanBatchAddResult.Added
        assertEquals("P3L11002", result.item.code)
        assertEquals("gls", result.item.carrierId)
    }

    @Test fun rejectsEmptyAndControlCharacterCodes() {
        assertTrue(ScanBatchWorkflow.add(emptyList(), "   ", "one") is ScanBatchAddResult.Rejected)
        assertTrue(ScanBatchWorkflow.add(emptyList(), "ABC\n123", "one") is ScanBatchAddResult.Rejected)
    }
}
