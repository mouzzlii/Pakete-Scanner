package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierAssignmentRulesTest {
    private val providers = setOf(
        "Österreichische Post", "Hermes", "DPD", "UPS", "DHL", "FedEx"
    )

    @Test
    fun glsManualSelectionIsTemporarilyRejectedDuringCleanRestart() {
        val result = CarrierAssignmentRules.resolve(
            "Z4EIOR5P", "Barcode:CODE_128",
            manualCarrier = "GLS", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.INVALID, result.status)
        assertEquals("GLS", result.selectedCarrier)
        assertTrue(result.message.contains("vorübergehend deaktiviert"))
    }

    @Test
    fun recognizesAustrianPostIdentCodeUsingOfficialV63ChecksumExample() {
        // 10 + customer reference + sequential number + PPC 01 + postcode 1010 + check digit 3
        val result = CarrierAssignmentRules.resolve(
            "1012345123456780110103",
            "Barcode:CODE_128",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, result.status)
        assertEquals("Österreichische Post", result.carrier)
        assertEquals("1012345123456780110103", result.code)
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
    fun doesNotTreatGs1Code128ReferenceAsDpdTrackingBarcode() {
        val reference = "]C1%0004030" + "0".repeat(20)
        val result = CarrierAssignmentRules.resolve(
            reference,
            "Barcode:CODE_128",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.INVALID, result.status)
        assertNull(result.carrier)
    }

    @Test
    fun keepsDpdCode128WithUnknownRoutingDatabaseTagForManualReview() {
        val payload = "X0004030" + "0".repeat(20)
        val result = CarrierAssignmentRules.resolve(
            payload,
            "Barcode:CODE_128",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.NEEDS_MANUAL, result.status)
        assertNull(result.carrier)
    }

    @Test
    fun manualDpdSelectionExtractsTrackingFieldFromUnknownButValidRouteBarcode() {
        val payload = "X0004030" + "1234" + "1234567890" + "123" + "040"
        assertEquals(28, payload.length)
        val result = CarrierAssignmentRules.resolve(
            payload,
            "Barcode:CODE_128",
            manualCarrier = "DPD",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.MANUAL, result.status)
        assertEquals("DPD", result.carrier)
        assertEquals("12341234567890", result.code)
    }

    @Test
    fun refusesManualDpdAssignmentOfMalformedTwentyEightCharacterBarcode() {
        val payload = "X0004030" + "A".repeat(20)
        val result = CarrierAssignmentRules.resolve(
            payload,
            "Barcode:CODE_128",
            manualCarrier = "DPD",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.INVALID, result.status)
    }

    @Test
    fun parsesDpdAztecIso15434ParcelNumberWithStructuralSeparators() {
        val payload = "[)>\u001e01\u001d02\u001d8970\u001d040\u001d101\u001d12345678901234\u001dGEOP\u001e07"
        val result = CarrierAssignmentRules.resolve(
            payload,
            "Aztec",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, result.status)
        assertEquals("DPD", result.carrier)
        assertEquals("12345678901234", result.code)
    }

    @Test
    fun rejectsGenericCode93CodabarAndItfBarcodesInsteadOfTreatingThemAsParcels() {
        listOf("Barcode:CODE_93", "Barcode:CODABAR", "Barcode:ITF").forEach { source ->
            val result = CarrierAssignmentRules.resolve(
                "31220879741", source, allowedCarriers = providers
            )
            assertEquals(source, CarrierAssignmentStatus.INVALID, result.status)
            assertNull(result.carrier)
        }
    }

    @Test
    fun code39CannotAutoAssignAnUnrelatedUpsLookingReference() {
        val result = CarrierAssignmentRules.resolve(
            "1Z9999999999999999", "Barcode:CODE_39", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.INVALID, result.status)
        assertNull(result.carrier)
    }

    @Test
    fun rejectsBareNumericCarrierLengthsWithoutSpecificLabelStructure() {
        listOf("123456789", "1234567890", "12345678901234").forEach { value ->
            val result = CarrierAssignmentRules.resolve(
                value, "Barcode:CODE_128", allowedCarriers = providers
            )
            assertEquals("$value must not infer a provider from length alone", CarrierAssignmentStatus.INVALID, result.status)
            assertNull(result.carrier)
        }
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
