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

        val lettersOnly = CarrierAssignmentRules.resolve(
            "ZABCDEFG", "Barcode:CODE_128", allowedCarriers = setOf("GLS", "DPD")
        )
        assertFalse(lettersOnly.status == CarrierAssignmentStatus.AUTOMATIC)

        val numericOnly = CarrierAssignmentRules.resolve(
            "12345678", "Barcode:CODE_128", allowedCarriers = setOf("GLS", "DPD")
        )
        assertFalse(numericOnly.carrier == "GLS")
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