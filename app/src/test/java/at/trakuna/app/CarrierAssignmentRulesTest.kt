package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierAssignmentRulesTest {
    private val providers = setOf(
        "Österreichische Post", "Hermes", "DPD", "GLS", "UPS", "DHL", "FedEx"
    )

    @Test
    fun automaticallyAssignsConfirmedGlsNumericAndAlphanumericLabels() {
        val numeric = CarrierAssignmentRules.resolve(
            "31220879741", "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, numeric.status)
        assertEquals("GLS", numeric.carrier)
        assertEquals("31220879741", numeric.code)

        val alpha = CarrierAssignmentRules.resolve(
            "Z4EIOR5P", "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, alpha.status)
        assertEquals("GLS", alpha.carrier)
        assertEquals("Z4EIOR5P", alpha.code)
    }

    @Test
    fun doesNotMisassignUnconfirmedNumberOrAmbiguousNumericLengthsToGls() {
        val oldFalsePositive = CarrierAssignmentRules.resolve(
            "8721335813708", "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.NEEDS_MANUAL, oldFalsePositive.status)
        assertNull(oldFalsePositive.carrier)

        val overlapping = CarrierAssignmentRules.resolve(
            "926026658768", "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.NEEDS_MANUAL, overlapping.status)
        assertNull(overlapping.carrier)
    }

    @Test
    fun automaticallyRecognizesObservedHermesBusinessNumber() {
        val result = CarrierAssignmentRules.resolve(
            "1041606105947440140304", "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, result.status)
        assertEquals("Hermes", result.carrier)
        assertEquals("1041606105947440140304", result.code)
    }

    @Test
    fun extractsOnlyTheVerifiedDpdTrackingNumberFromFullCode128Payload() {
        val result = CarrierAssignmentRules.resolve(
            "%000403006215303748826327040",
            "Barcode:CODE_128",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, result.status)
        assertEquals("DPD", result.carrier)
        assertEquals("06215303748826", result.code)
    }

    @Test
    fun permitsManualFallbackButRejectsConflictWithUniqueScannerMatch() {
        val manual = CarrierAssignmentRules.resolve(
            "926026658768", manualCarrier = "UPS", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.MANUAL, manual.status)
        assertEquals("UPS", manual.carrier)

        val conflict = CarrierAssignmentRules.resolve(
            "31220879741", "Barcode:CODE_128", "DPD", providers
        )
        assertEquals(CarrierAssignmentStatus.CONFLICT, conflict.status)
        assertEquals("GLS", conflict.detectedCarrier)
        assertEquals("DPD", conflict.selectedCarrier)
    }

    @Test
    fun refusesUnresolvedTwoDimensionalAndRetailPayloads() {
        val qr = CarrierAssignmentRules.resolve(
            "123456789012", "QR-Code", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.INVALID, qr.status)

        val retail = CarrierAssignmentRules.resolve(
            "1234567890123", "Barcode:EAN_13", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.INVALID, retail.status)
    }

    @Test
    fun supportsTheVerifiedHermesShop2ShopQrContext() {
        val result = CarrierAssignmentRules.resolve(
            "HERMES SHOP2SHOP 1041606105947440140304",
            "QR-Code",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, result.status)
        assertEquals("Hermes", result.carrier)
        assertEquals("1041606105947440140304", result.code)
    }
}
