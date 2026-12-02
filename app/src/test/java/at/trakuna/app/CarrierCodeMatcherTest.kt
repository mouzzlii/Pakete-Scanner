package at.trakuna.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierCodeMatcherTest {
    @Test
    fun glsZTrackIdRequiresLettersAndDigitsAndLinearBarcodeSymbology() {
        val good = CarrierAssignmentRules.resolve(
            "Z1A2B3C4", "Barcode:CODE_128", allowedCarriers = setOf("GLS", "DPD")
        )
        assertTrue(good.status == CarrierAssignmentStatus.AUTOMATIC)
        assertTrue(good.carrier == "GLS")

        // ShipIT TrackID is documented as eight-character alphanumeric;
        // it does not have to contain a digit.
        val lettersOnly = CarrierAssignmentRules.resolve(
            "ZABCDEFG", "Barcode:CODE_128", allowedCarriers = setOf("GLS", "DPD")
        )
        assertTrue(lettersOnly.status == CarrierAssignmentStatus.AUTOMATIC)
        assertTrue(lettersOnly.carrier == "GLS")

        val numericOnly = CarrierAssignmentRules.resolve(
            "12345678", "Barcode:CODE_128", allowedCarriers = setOf("GLS", "DPD")
        )
        assertFalse(numericOnly.carrier == "GLS")
    }

    @Test
    fun officialGlsShipItPrimary2dExamplesExtractTrackIdAcrossLayouts() {
        val examples = listOf(
            "ADE 777DE 7771234567890 1234567890 TEST0258AA 3esa123465760 02320001001 " to "TEST0258",
            "AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001 " to "TEST5678",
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
    fun unrelatedThirteenDigitValueIsNotAutomaticallyAssignedToGls() {
        val result = CarrierAssignmentRules.resolve(
            "8721335813708", "Barcode:CODE_128",
            allowedCarriers = setOf("GLS", "DPD", "DHL")
        )
        assertFalse(result.status == CarrierAssignmentStatus.AUTOMATIC && result.carrier == "GLS")
    }

    @Test
    fun dpdPinIsNeverAParcelTrackingNumber() {
        assertTrue(CarrierCodeMatcher.rejectionReason("P123456789012")?.contains("DPD-PIN") == true)
    }
}