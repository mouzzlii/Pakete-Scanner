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
    fun automaticallyAssignsZPrefixedAlphanumericGlsTrackId() {
        val result = CarrierAssignmentRules.resolve(
            "Z1A2B3C4", "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, result.status)
        assertEquals("GLS", result.carrier)
        assertEquals("Z1A2B3C4", result.code)
    }

    @Test
    fun keepsNumericGlsShapeManualAndRejectsUnrelatedThirteenDigitCode() {
        val numeric = CarrierAssignmentRules.resolve(
            "31220000001", "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.NEEDS_MANUAL, numeric.status)
        assertNull(numeric.carrier)

        val unrelated = CarrierAssignmentRules.resolve(
            "8721000000000", "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.NEEDS_MANUAL, unrelated.status)
        assertNull(unrelated.carrier)
    }

    @Test
    fun automaticallyRecognizesHermesBusinessNumberFamily() {
        val result = CarrierAssignmentRules.resolve(
            "1041600000000000000000", "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, result.status)
        assertEquals("Hermes", result.carrier)
        assertEquals("1041600000000000000000", result.code)
    }

    @Test
    fun extractsOnlyTheDpdTrackingFieldFromFullCode128Payload() {
        val payload = "%0004030" + "0".repeat(20)
        val result = CarrierAssignmentRules.resolve(
            payload, "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, result.status)
        assertEquals("DPD", result.carrier)
        assertEquals("00000000000000", result.code)
    }

    @Test
    fun permitsManualFallbackButRejectsConflictWithUniqueScannerMatch() {
        val manual = CarrierAssignmentRules.resolve(
            "926000000000", manualCarrier = "UPS", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.MANUAL, manual.status)
        assertEquals("UPS", manual.carrier)

        val conflict = CarrierAssignmentRules.resolve(
            "Z1A2B3C4", "Barcode:CODE_128", "DPD", providers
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
    fun parsesLongStructuredHermesQrBeforeApplyingCanonicalCodeLengthLimit() {
        val payload = "HERMES SHOP2SHOP " + "INFO ".repeat(40) + "1041600000000000000000"
        assertTrue(payload.length > 160)
        val result = CarrierAssignmentRules.resolve(payload, "QR-Code", allowedCarriers = providers)
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, result.status)
        assertEquals("Hermes", result.carrier)
        assertEquals("1041600000000000000000", result.code)
    }

    @Test
    fun rejectsDpdPinInsteadOfSavingItAsAShipmentNumber() {
        val result = CarrierAssignmentRules.resolve(
            "P123456789012", "Barcode:CODE_128", "DPD", providers
        )
        assertEquals(CarrierAssignmentStatus.INVALID, result.status)
        assertEquals(true, result.message.contains("DPD-PIN"))
    }

    @Test
    fun rejectsRawPayloadsAboveFourKilobytes() {
        val payload = "HERMES SHOP2SHOP " + "INFO ".repeat(900) + "1041600000000000000000"
        val result = CarrierAssignmentRules.resolve(payload, "QR-Code", allowedCarriers = providers)
        assertEquals(CarrierAssignmentStatus.INVALID, result.status)
    }

    @Test
    fun supportsHermesShop2ShopQrContext() {
        val result = CarrierAssignmentRules.resolve(
            "HERMES SHOP2SHOP 1041600000000000000000",
            "QR-Code",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, result.status)
        assertEquals("Hermes", result.carrier)
        assertEquals("1041600000000000000000", result.code)
    }
}
