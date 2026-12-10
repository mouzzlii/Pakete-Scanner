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
            CarrierCodeMatcher.isAutoAcceptableMatch(raw, source, match)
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
            CarrierCodeMatcher.isAutoAcceptableMatch(raw, source, match)
        assertTrue(verified)
        assertEquals(
            ScanIntakeDecision.AUTO_ADD,
            ScanIntakeRules.decide(verified, false, false, false)
        )
    }


    @Test
    fun twelveDigitGlsCode128StaysInReviewBecauseItOverlapsOtherCarriers() {
        val raw = "206200100109"
        val source = "Barcode:CODE_128"
        val match = CarrierCodeMatcher.resolvePayload(raw, source)
        assertEquals(CarrierPayloadMatch("GLS", raw), match)
        val verified = match != null &&
            CarrierCodeMatcher.isAutoAcceptableMatch(raw, source, match)
        assertFalse(verified)
        assertEquals(
            ScanIntakeDecision.REVIEW,
            ScanIntakeRules.decide(verified, false, false, false)
        )
    }

    @Test
    fun autoAddsVerifiedGlsPrimary2dTrackId() {
        val raw = "AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001"
        val source = "DataMatrix"
        val match = CarrierCodeMatcher.resolvePayload(raw, source)
        assertEquals(CarrierPayloadMatch("GLS", "TEST5678"), match)
        val verified = match != null && CarrierCodeMatcher.isAutoAcceptableMatch(raw, source, match)
        assertTrue(verified)
        assertEquals(ScanIntakeDecision.AUTO_ADD, ScanIntakeRules.decide(verified, false, false, false))
    }

    @Test
    fun autoAddsHermesOnlyWhenQrCarriesExplicitHermesContext() {
        val raw = "HERMES SHOP2SHOP 1041606105947440140304"
        val source = "QR-Code"
        val match = CarrierCodeMatcher.resolvePayload(raw, source)
        assertEquals(CarrierPayloadMatch("Hermes", "1041606105947440140304"), match)
        val verified = match != null && CarrierCodeMatcher.isAutoAcceptableMatch(raw, source, match)
        assertTrue(verified)
        assertEquals(ScanIntakeDecision.AUTO_ADD, ScanIntakeRules.decide(verified, false, false, false))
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
    fun genericCarrierSuggestionsRemainInReviewUntilExplicitlyValidated() {
        val samples = listOf(
            "1Z9999999999999999" to "Barcode:CODE_93",
            "1234567890" to "Barcode:CODE_128",
            "1041606105947440140304" to "Barcode:CODE_128"
        )
        samples.forEach { (raw, source) ->
            val match = CarrierCodeMatcher.resolvePayload(raw, source)
            assertTrue("Expected a suggestion for $raw", match != null)
            val verified = match != null && CarrierCodeMatcher.isAutoAcceptableMatch(raw, source, match)
            assertFalse(verified)
            assertEquals(
                ScanIntakeDecision.REVIEW,
                ScanIntakeRules.decide(verified, false, false, false)
            )
        }
    }

    @Test
    fun duplicateAlwaysStopsTheScanFlow() {
        assertEquals(
            ScanIntakeDecision.DUPLICATE,
            ScanIntakeRules.decide(true, false, false, true)
        )
    }
}
