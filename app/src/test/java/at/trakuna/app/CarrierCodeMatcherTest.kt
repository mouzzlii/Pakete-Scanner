package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierCodeMatcherTest {
    @Test
    fun legacyGlsShapesAreNotCandidatesForAnySupportedSymbology() {
        listOf("Z4EIOR5P", "Z7M8FBSZ", "31220879741", "206200100109").forEach { code ->
            assertTrue(CarrierCodeMatcher.candidates(code).none { it == "GLS" })
            assertTrue(CarrierCodeMatcher.candidatesForScan(code, "Barcode:CODE_128").none { it == "GLS" })
            assertTrue(CarrierCodeMatcher.candidatesForScan(code, "Barcode:CODE_39").none { it == "GLS" })
        }
    }

    @Test
    fun legacyGlsPrimary2dPayloadsAreNoLongerParsed() {
        val payload = "ADE 777DE 7771234567890 1234567890 TEST1234AA 3esa123465760 02320001001"
        assertEquals(null, CarrierCodeMatcher.resolvePayload(payload, "DataMatrix"))
    }

    @Test
    fun dpdPinIsRejected() {
        assertTrue(CarrierCodeMatcher.rejectionReason("P123456789012")?.contains("DPD-PIN") == true)
    }
}
