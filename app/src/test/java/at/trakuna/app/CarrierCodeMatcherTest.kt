package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierCodeMatcherTest {
    @Test
    fun mixedEightCharacterGlsTrackIdShapeNeedsManualConfirmation() {
        // The Austrian workflow expects mixed letters and digits for an
        // isolated GLS TrackID candidate; it still needs operator confirmation.
        listOf("Z1A2B3C4", "Z4EIOR5P", "Z7M8FBSZ", "AB12CD34").forEach { value ->
            val result = CarrierAssignmentRules.resolve(
                value, "Barcode:CODE_128", allowedCarriers = setOf("GLS", "DPD")
            )
            assertTrue("$value was assigned automatically", result.status == CarrierAssignmentStatus.NEEDS_MANUAL)
            assertFalse(result.carrier == "GLS")
            assertTrue("$value did not retain GLS as a candidate", result.message.contains("GLS"))
        }
    }

    @Test
    fun allNumericOrAllAlphabeticEightCharacterValuesAreNotGlsCandidates() {
        listOf("ZABCDEFG", "ABCDEFGH", "12345678").forEach { value ->
            val result = CarrierAssignmentRules.resolve(
                value, "Barcode:CODE_128", allowedCarriers = setOf("GLS", "DPD")
            )
            assertTrue("$value should be rejected", result.status == CarrierAssignmentStatus.INVALID)
        }
    }

    @Test
    fun scanCandidatesRespectSymbologyAndOnlyExposeGlsForMixedTrackIdOrPrimary1d() {
        assertEquals(
            setOf("GLS"),
            CarrierCodeMatcher.candidatesForScan("Z4EIOR5P", "Barcode:CODE_128")
        )
        assertEquals(
            setOf("GLS"),
            CarrierCodeMatcher.candidatesForScan("Z4EIOR5P", "Barcode:CODE_39")
        )
        assertEquals(
            setOf("GLS"),
            CarrierCodeMatcher.candidatesForScan("Z7M8FBSZ", "Barcode:CODE_128")
        )
        assertEquals(
            setOf("GLS"),
            CarrierCodeMatcher.candidatesForScan("Z7M8FBSZ", "Barcode:CODE_39")
        )
        assertEquals(setOf("GLS"), CarrierCodeMatcher.candidatesForScan("206200100109", "Barcode:CODE_128"))
        assertEquals(setOf("GLS"), CarrierCodeMatcher.candidatesForScan("31220879741", "Barcode:CODE_128"))
        assertTrue(CarrierCodeMatcher.candidatesForScan("31220879741", "Barcode:CODE_93").isEmpty())
        assertTrue(CarrierCodeMatcher.candidatesForScan("12345678", "Barcode:CODE_128").isEmpty())
        assertTrue(CarrierCodeMatcher.candidatesForScan("123456789", "Barcode:CODE_128").isEmpty())
        assertTrue(CarrierCodeMatcher.candidatesForScan("1234567890", "Barcode:CODE_128").isEmpty())
        assertTrue(CarrierCodeMatcher.candidatesForScan("12345678901234", "Barcode:CODE_128").isEmpty())
        assertTrue(CarrierCodeMatcher.candidatesForScan("]C1%0004030" + "0".repeat(20), "Barcode:CODE_128").isEmpty())
        assertEquals(setOf("GLS"), CarrierCodeMatcher.candidatesForScan("]C1Z4EIOR5P", "Barcode:CODE_128"))
        assertEquals(setOf("UPS"), CarrierCodeMatcher.candidatesForScan("1Z9999999999999999", "Barcode:CODE_128"))
    }

    @Test
    fun glsTextAndEightCharacterTokenWithoutShipItPrimary2dStructureIsRejected() {
        val result = CarrierAssignmentRules.resolve(
            "GLS SHIPIT TRACKID Z1A2B3C4",
            "DataMatrix",
            allowedCarriers = setOf("GLS", "DPD")
        )
        assertTrue(result.status == CarrierAssignmentStatus.INVALID)
    }

    @Test
    fun glsPrimary2dTrackIdMarkerMustTerminateItsField() {
        val result = CarrierAssignmentRules.resolve(
            "ADE 777DE 7771234567890 TEST1234AAEXTRA 3esa123465760 02320001001",
            "DataMatrix",
            allowedCarriers = setOf("GLS", "DPD")
        )
        assertTrue(result.status == CarrierAssignmentStatus.INVALID)
    }

    @Test
    fun glsPrimary2dUnsupportedInternationalLayoutFailsClosed() {
        // Officially documented Germany-to-Argentina Primary2D sample. Its
        // service-specific structure has no proven TrackID extraction grammar
        // in TRAKUNA yet, so it must not be guessed from substrings.
        val result = CarrierAssignmentRules.resolve(
            "ADE 500DEEFDX27602208452769995N0EZD1DC06CQQ 0NST B1406 0010000100153237",
            "DataMatrix",
            allowedCarriers = setOf("GLS", "DPD")
        )
        assertTrue(result.status == CarrierAssignmentStatus.INVALID)
    }

    @Test
    fun officialGlsShipItPrimary2dExamplesExtractTrackIdAcrossLayouts() {
        val examples = listOf(
            "ADE 777DE 7771234567890 1234567890 TEST0258AA 3esa123465760 02320001001 " to "TEST0258",
            "AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001 " to "TEST5678",
            "ADE 777CH 2341234567890 1234567890 TEST5678CC 2 02013963 02320001001 1234567890 " to "TEST5678",
            "ADE 777NL 1231234567890 1234567890 TEST0258CC 2 02005656 AG02320001001 01053042466616 " to "TEST0258",
            "ADE 330DE 5012760305783276a45eCBdZ5K6M3VEAAGE 4 000150351 00377001001 " to "Z5K6M3VE",
            "ADE 777DE 77712345678901234567890TEST0258AAf 3esa123465760 02320001001 " to "TEST0258",
            "ADE 777DE 7771234567890 1234567890 TEST1234AAw 3esa123465760 02320001001;XxC;Bbn0FYj " to "TEST1234"
        )
        examples.forEach { (payload, expected) ->
            val result = CarrierAssignmentRules.resolve(
                payload, "DataMatrix", allowedCarriers = setOf("GLS", "DPD", "DHL")
            )
            assertTrue("Expected GLS $expected, got ${result.status}: ${result.message}", result.status == CarrierAssignmentStatus.AUTOMATIC)
            assertTrue("Expected $expected, got ${result.code}", result.code == expected)
            assertTrue(result.carrier == "GLS")
        }
    }

    @Test
    fun officialGlsSecondary2dIsNotAcceptedAsTrackingId() {
        val result = CarrierAssignmentRules.resolve(
            "A|Max Mustermann|Falkenbergstrasse 47|Braunschweig|| Ref-Unit-0815| Ref-Ship-4711| ",
            "DataMatrix",
            allowedCarriers = setOf("GLS", "DPD", "DHL")
        )
        assertTrue(result.status == CarrierAssignmentStatus.INVALID)
    }

    @Test
    fun recognizesVerifiedAustrianGlsThirteenDigitValueOnlyFromCode128() {
        val observed = "8721335813708"
        val result = CarrierAssignmentRules.resolve(
            observed, "Barcode:CODE_128",
            allowedCarriers = setOf("GLS", "DPD", "DHL")
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, result.status)
        assertEquals("GLS", result.carrier)
        assertEquals(observed, result.code)
        assertTrue("GLS" in CarrierCodeMatcher.candidatesForScan(observed, "Barcode:CODE_128"))
        assertTrue(CarrierCodeMatcher.suggest(observed) == null)
        assertTrue(CarrierCodeMatcher.resolvePayload(observed, "Barcode:EAN_13") == null)
        assertTrue(CarrierCodeMatcher.resolvePayload(observed, "") == null)
        assertTrue(CarrierCodeMatcher.resolvePayload("1234567890123", "Barcode:CODE_128") == null)
    }

    @Test
    fun austrianPostIdentifiersAreNotSuggestedOrAcceptedAsSupportedCarrier() {
        val postLikeIdentCode = "1000000000000001200000"
        assertTrue(CarrierCodeMatcher.candidates(postLikeIdentCode).isEmpty())
        assertTrue(CarrierCodeMatcher.candidatesForScan(postLikeIdentCode, "Barcode:CODE_128").isEmpty())
    }

    @Test
    fun dpdPinIsNeverAParcelTrackingNumber() {
        assertTrue(CarrierCodeMatcher.rejectionReason("P123456789012")?.contains("DPD-PIN") == true)
    }
}