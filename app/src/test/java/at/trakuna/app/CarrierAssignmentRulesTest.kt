package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierAssignmentRulesTest {
    private val providers = setOf(
        "Österreichische Post", "Hermes", "DPD", "GLS", "UPS", "DHL", "FedEx"
    )

    @Test
    fun doesNotAutomaticallyAssignAnIsolatedZPrefixedTrackIdShapeToGls() {
        // A Z prefix is an observed example, not a carrier rule. Without a
        // structurally valid GLS Primary2D payload, this eight-character
        // Code 128 value must remain a candidate for manual confirmation.
        val result = CarrierAssignmentRules.resolve(
            "Z1A2B3C4", "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.NEEDS_MANUAL, result.status)
        assertNull(result.carrier)
        assertTrue(result.message.contains("GLS"))
        assertEquals("Z1A2B3C4", result.code)
    }

    @Test
    fun confirmsBothObservedGlsTrackIdAndNumericPrimary1dFromScanner() {
        val trackId = CarrierAssignmentRules.resolve(
            "Z4EIOR5P", "Barcode:CODE_128",
            manualCarrier = "GLS", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.MANUAL, trackId.status)
        assertEquals("GLS", trackId.carrier)
        assertEquals("Z4EIOR5P", trackId.code)

        val primary1d = CarrierAssignmentRules.resolve(
            "31220879741", "Barcode:CODE_128",
            manualCarrier = "GLS", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.MANUAL, primary1d.status)
        assertEquals("GLS", primary1d.carrier)
        assertEquals("31220879741", primary1d.code)
    }

    @Test
    fun confirmsGlsTrackIdFromOptionalEan128ButRejectsGs1Reference() {
        val trackId = CarrierAssignmentRules.resolve(
            "]C1Z4EIOR5P", "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.NEEDS_MANUAL, trackId.status)
        assertTrue(trackId.message.contains("GLS"))

        val confirmed = CarrierAssignmentRules.resolve(
            "]C1Z4EIOR5P", "Barcode:CODE_128",
            manualCarrier = "GLS", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.MANUAL, confirmed.status)
        assertEquals("GLS", confirmed.carrier)
        assertEquals("Z4EIOR5P", confirmed.code)

        val reference = CarrierAssignmentRules.resolve(
            "]C1%0004030" + "0".repeat(20), "Barcode:CODE_128",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.INVALID, reference.status)
    }

    @Test
    fun keepsOfficialGlsPrimary1dParcelNumberAsGlsCandidateForManualConfirmation() {
        val result = CarrierAssignmentRules.resolve(
            "206200100109",
            "Barcode:CODE_128",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.NEEDS_MANUAL, result.status)
        assertTrue(result.message.contains("GLS"))
        assertNull(result.carrier)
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
    fun keepsNumericGlsShapeManualAndRejectsUnrelatedThirteenDigitCode() {
        val numeric = CarrierAssignmentRules.resolve(
            "31220000001", "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.NEEDS_MANUAL, numeric.status)
        assertNull(numeric.carrier)

        val unrelated = CarrierAssignmentRules.resolve(
            "8721000000000", "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.INVALID, unrelated.status)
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

        val officialGlsPrimary2d = "ADE 777DE 7771234567890 TEST1234AA 3esa123465760 02320001001"
        val conflict = CarrierAssignmentRules.resolve(
            officialGlsPrimary2d, "DataMatrix", "DPD", providers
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
    fun parsesOfficialGermanAndAustrianGlsPrimary2dLayouts() {
        // GLS ShipIT official REST examples: German Primary2D carries the
        // TrackID at the end of its third field; Austrian labels may put it
        // into a separate field. Both encode the same eight-character ID.
        val german = CarrierAssignmentRules.resolve(
            "ADE 777DE 777abcdefghij2761234567YZ8YO127AA 3esa081538106 00560001001",
            "DataMatrix",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, german.status)
        assertEquals("GLS", german.carrier)
        assertEquals("YZ8YO127", german.code)

        val austrian = CarrierAssignmentRules.resolve(
            "AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001",
            "DataMatrix",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, austrian.status)
        assertEquals("GLS", austrian.carrier)
        assertEquals("TEST5678", austrian.code)

        // Official GLS reprint response also uses a compact "777" route
        // field without a country suffix and places TrackID in its own field.
        val reprint = CarrierAssignmentRules.resolve(
            "ADE 777 abcdefghij276equiul YQ26KY68AA 1 081965760 00420001001",
            "DataMatrix",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, reprint.status)
        assertEquals("GLS", reprint.carrier)
        assertEquals("YQ26KY68", reprint.code)

        val aimPrefixedReprint = CarrierAssignmentRules.resolve(
            "]d2ADE 777 abcdefghij276equiul YQ26KY68AA 1 081965760 00420001001",
            "DataMatrix",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, aimPrefixedReprint.status)
        assertEquals("YQ26KY68", aimPrefixedReprint.code)
    }

    @Test
    fun parsesOfficialGlsShipItTrackIdFromPrimary2dResponseAndRejectsSecondary2d() {
        val primary = CarrierAssignmentRules.resolve(
            "ADE 777DE 777abcdefghij2761234567YZ8YO12SAAz 3esa081538106 02320001001",
            "DataMatrix",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.AUTOMATIC, primary.status)
        assertEquals("GLS", primary.carrier)
        assertEquals("YZ8YO12S", primary.code)

        val secondary = CarrierAssignmentRules.resolve(
            "A|Max Mustermann|Falkenbergstrasse 47|Braunschweig|| Ref-Unit-0815| Ref-Ship-4711|",
            "DataMatrix",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.INVALID, secondary.status)
    }

    @Test
    fun doesNotTreatOptionalGlsCode39ReferenceAsTrackingId() {
        val result = CarrierAssignmentRules.resolve(
            "Z1A2B3C4",
            "Barcode:CODE_39",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.NEEDS_MANUAL, result.status)
        assertTrue(result.message.contains("GLS"))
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
    fun confirmsAmbiguousGlsPrimary1dOnlyAfterExplicitPartnerSelection() {
        val code = "206200100109"
        val unresolved = CarrierAssignmentRules.resolve(
            code, "Barcode:CODE_128", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.NEEDS_MANUAL, unresolved.status)
        assertTrue(unresolved.message.contains("GLS"))

        val confirmed = CarrierAssignmentRules.resolve(
            code, "Barcode:CODE_128", manualCarrier = "GLS", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.MANUAL, confirmed.status)
        assertEquals("GLS", confirmed.carrier)
        assertEquals(code, confirmed.code)
    }

    @Test
    fun refusesManualPartnerSelectionThatDoesNotMatchScannedBarcodeEvidence() {
        val result = CarrierAssignmentRules.resolve(
            "ABCDEF123456789012345", "Barcode:CODE_128",
            manualCarrier = "GLS", allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.INVALID, result.status)
        assertEquals("GLS", result.selectedCarrier)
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
    fun reportsGlsAsCandidateWhenItsLinearParcelNumberOverlapsDhl() {
        val result = CarrierAssignmentRules.resolve(
            "31220879741",
            "Barcode:CODE_128",
            allowedCarriers = providers
        )
        assertEquals(CarrierAssignmentStatus.NEEDS_MANUAL, result.status)
        assertTrue(result.message.contains("GLS"))
        assertFalse(result.message.contains("DHL"))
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
