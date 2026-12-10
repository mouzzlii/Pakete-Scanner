package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanIntakeRulesTest {
    @Test
    fun autoAddsVerifiedDpdCode128WithoutReview() {
        val raw = "%000403006215303748826327040"
        val source = "Barcode:CODE_128"
        val match = CarrierCodeMatcher.resolvePayload(raw, source)
        assertEquals(CarrierPayloadMatch("DPD", "06215303748826"), match)
        val verified = match != null &&
            CarrierCodeMatcher.isSupportedParcelLabel(raw, source, match.carrier)
        assertTrue(verified)
        assertEquals(
            ScanIntakeDecision.AUTO_ADD,
            ScanIntakeRules.decide(verified, false, false, false)
        )
    }

    @Test
    fun autoAddsVerifiedGlsCode128WithoutReview() {
        val raw = "38217720195"
        val source = "Barcode:CODE_128"
        val match = CarrierCodeMatcher.resolvePayload(raw, source)
        assertEquals(CarrierPayloadMatch("GLS", raw), match)
        val verified = match != null &&
            CarrierCodeMatcher.isSupportedParcelLabel(raw, source, match.carrier)
        assertTrue(verified)
        assertEquals(
            ScanIntakeDecision.AUTO_ADD,
            ScanIntakeRules.decide(verified, false, false, false)
        )
    }

    @Test
    fun ambiguousFourteenDigitCodeStaysInReview() {
        val raw = "06425410147007"
        val source = "Barcode:CODE_128"
        val match = CarrierCodeMatcher.resolvePayload(raw, source)
        assertNull(match)
        assertEquals(
            ScanIntakeDecision.REVIEW,
            ScanIntakeRules.decide(false, false, false, false)
        )
    }

    @Test
    fun manualEntryAlwaysRequiresReviewEvenWhenItsFormatMatches() {
        assertEquals(
            ScanIntakeDecision.REVIEW,
            ScanIntakeRules.decide(true, false, true, false)
        )
    }

    @Test
    fun explicitCarrierSelectionRequiresReview() {
        assertEquals(
            ScanIntakeDecision.REVIEW,
            ScanIntakeRules.decide(true, true, false, false)
        )
    }

    @Test
    fun unsupportedScannerSymbologyCannotAutoAddEvenWithUniqueIdentifierShape() {
        val raw = "1Z9999999999999999"
        val source = "Barcode:CODE_93"
        val match = CarrierCodeMatcher.resolvePayload(raw, source)
        assertEquals(CarrierPayloadMatch("UPS", raw), match)
        val verified = match != null &&
            CarrierCodeMatcher.isSupportedParcelLabel(raw, source, match.carrier)
        assertFalse(verified)
        assertEquals(
            ScanIntakeDecision.REVIEW,
            ScanIntakeRules.decide(verified, false, false, false)
        )
    }

    @Test
    fun duplicateAlwaysStopsTheScanFlow() {
        assertEquals(
            ScanIntakeDecision.DUPLICATE,
            ScanIntakeRules.decide(true, false, false, true)
        )
    }
}
