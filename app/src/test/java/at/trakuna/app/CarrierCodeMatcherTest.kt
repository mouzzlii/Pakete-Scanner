package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class CarrierCodeMatcherTest {
    @Test fun sanitizesLegacyTrackingNumbersFromAuditHistory() {
        val legacyRows = listOf(
            "1700000000000\tPAKET_HINZUGEFÜGT\tparcel-1\t1041606105947440140304\tHermes\tQR-Code bestätigt",
            "1700000000001\tSENDUNGSNUMMER_GEÄNDERT\tparcel-1\t8721335813708\tGLS\tNeue Nummer: 8721335813708; neuer Partner: GLS",
            "invalid legacy row"
        )

        val sanitized = AuditHistorySanitizer.sanitize(legacyRows)

        assertEquals(2, sanitized.size)
        assertEquals("1700000000000\tPAKET_HINZUGEFÜGT\tparcel-1\t\tHermes\tQR-Code bestätigt", sanitized[0])
        assertEquals("1700000000001\tSENDUNGSNUMMER_GEÄNDERT\tparcel-1\t\tGLS\t", sanitized[1])
        assertFalse(sanitized.joinToString("\n").contains("1041606105947440140304"))
        assertFalse(sanitized.joinToString("\n").contains("8721335813708"))
    }

    @Test fun doesNotAssignAnIsolatedEightCharacterTokenToGls() {
        assertNull(CarrierCodeMatcher.suggest("Z4EIOR5P"))
        assertNull(CarrierCodeMatcher.suggest("T3ST1234"))
        assertNull(CarrierCodeMatcher.suggest("ABCDEFGH"))
        assertNull(CarrierCodeMatcher.suggest("81234567"))
    }

    @Test fun doesNotAssignIsolatedGlsParcelNumberLengthsToGls() {
        assertNull(CarrierCodeMatcher.suggest("31220879741"))
        assertEquals(setOf("FedEx", "UPS"), CarrierCodeMatcher.candidates("926026658768"))
        assertNull(CarrierCodeMatcher.suggest("926026658768"))
        assertEquals(setOf("FedEx", "UPS"), CarrierCodeMatcher.candidates("123456789012"))
        assertNull(CarrierCodeMatcher.suggest("123456789012"))
    }

    @Test fun doesNotExtractGlsFromTrackingUrlQueryParameterAlone() {
        assertNull(CarrierCodeMatcher.resolvePayload(
            "https://gls-group.com/AT/de/sendungsverfolgung?match=Z4EIOR5P"
        ))
    }

    @Test fun doesNotTreatNonAustrianPrimary2dLayoutsAsAustrianGlsMatrix() {
        assertNull(CarrierCodeMatcher.resolvePayload(
            "ADE 777DE 77727602208452769995N0EY2IDFFZNAAe 3esa081565760 02400001001564887 "
        ))
        assertNull(CarrierCodeMatcher.resolvePayload(
            "ADE 777DE 7771234567890 1234567890 T3ST1234AA 3esa123465760 02320001001 "
        ))
    }

    @Test fun recognizesObservedZPrefixedGlsTrackIdsOnlyWithScannerSymbology() {
        assertNull(CarrierCodeMatcher.suggest("Z4EIOR5P"))
        assertNull(CarrierCodeMatcher.suggest("Z7M8FBSZ"))
        assertEquals(
            CarrierPayloadMatch("GLS", "Z4EIOR5P"),
            CarrierCodeMatcher.resolvePayload("Z4EIOR5P", "Barcode:CODE_128")
        )
        assertEquals(
            CarrierPayloadMatch("GLS", "Z7M8FBSZ"),
            CarrierCodeMatcher.resolvePayload("Z7M8FBSZ", "Barcode:CODE_128")
        )
        assertNull(CarrierCodeMatcher.resolvePayload("T3ST1234", "Barcode:CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload("ABCDEFGH", "Barcode:CODE_128"))
    }

    @Test fun recognizesGlsPrimary1dOnCommonLinearBarcodeSymbologies() {
        listOf("Barcode:CODE_128", "Barcode:CODE_39", "Barcode:ITF").forEach { source ->
            assertEquals(
                CarrierPayloadMatch("GLS", "38217720195"),
                CarrierCodeMatcher.resolvePayload("38217720195", source)
            )
        }
    }

    @Test fun acceptsGlsPrimary2dWithGroupSeparatorFieldBoundaries() {
        val result = CarrierCodeMatcher.resolvePayload(
            "AAT\u001D520AT\u001D3201234567890040rrd554\u001DZ7M8FBSZAAe\u001D0\u001D04018970\u001D02320001001"
        )
        assertEquals(CarrierPayloadMatch("GLS", "Z7M8FBSZ"), result)
    }

    @Test fun stripsAIMPrefixBeforeParsingDpdCode128() {
        val result = CarrierCodeMatcher.resolvePayload(
            "]C0%007110601632532948375179276",
            "Barcode:CODE_128"
        )
        assertEquals(CarrierPayloadMatch("DPD", "01632532948375"), result)
    }

    @Test fun extractsGlsParcelNumberFromShipItPrimary1dCode128() {
        assertNull(CarrierCodeMatcher.suggest("38217720195"))
        assertEquals(
            CarrierPayloadMatch("GLS", "38217720195"),
            CarrierCodeMatcher.resolvePayload("38217720195", "Barcode:CODE_128")
        )
        assertEquals(
            CarrierPayloadMatch("GLS", "Z7M8FBSZ"),
            CarrierCodeMatcher.resolvePayload("Z7M8FBSZ", "Barcode:CODE_128")
        )
    }

    @Test fun extractsGlsTrackIdFromOfficialAustrianPrimary2dFixture() {
        val result = CarrierCodeMatcher.resolvePayload(
            "AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001 "
        )
        assertEquals(CarrierPayloadMatch("GLS", "TEST5678"), result)
    }

    @Test fun acceptsTabSeparatedAustrianPrimary2dPayload() {
        val result = CarrierCodeMatcher.resolvePayload(
            "AAT\t520AT\t3201234567890040rrd554\tTEST5678AA\t0\t04018970\t02320001001"
        )
        assertEquals(CarrierPayloadMatch("GLS", "TEST5678"), result)
    }

    @Test fun rejectsIncompleteOrMalformedAustrianPrimary2dPayloads() {
        assertNull(CarrierCodeMatcher.resolvePayload(
            "AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970"
        ))
        assertNull(CarrierCodeMatcher.resolvePayload(
            "AAT 520AT 3201234567890040rrd554 TEST5678 0 04018970 02320001001"
        ))
        assertNull(CarrierCodeMatcher.resolvePayload(
            "AAT 520AT 3201234567890040rrd554 206200100109AA 0 04018970 02320001001"
        ))
    }

    @Test fun malformedAustrianShipItPayloadCannotFallThroughToAnotherCarrierToken() {
        val result = CarrierCodeMatcher.resolvePayload(
            "AAT 520AT 3201234567890040rrd554 TEST5678AA 1Z9999999999999999 04018970 02320001001"
        )
        assertNull(result)
    }

    @Test fun refusesQrPayloadWithMoreThanOneRecognizedTrackingToken() {
        val result = CarrierCodeMatcher.resolvePayload(
            "https://example.test/track?ups=1Z9999999999999999&hermes=H1234567890123456789"
        )
        assertNull(result)
    }

    @Test fun doesNotGuessCarrierForUserSuppliedFourteenDigitCode() {
        val code = "06425410147007"
        assertEquals(setOf("FedEx", "DPD", "Hermes"), CarrierCodeMatcher.candidates(code))
        assertNull(CarrierCodeMatcher.suggest(code))
        assertNull(CarrierCodeMatcher.resolvePayload(code))
    }

    @Test fun doesNotAssignElevenDigitNumericValueToGlsWithoutPrimary2dContext() {
        assertNull(CarrierCodeMatcher.suggest("12345678901"))
    }

    @Test fun doesNotAutoAssignSevenDigitNumericCodeToGls() {
        assertNull(CarrierCodeMatcher.suggest("8123456"))
    }

    @Test fun recognizesObservedThirteenDigitGlsOnlyFromConfirmedCode128Scan() {
        val observedGlsNumber = "8721335813708"
        assertNull(CarrierCodeMatcher.suggest(observedGlsNumber))
        assertEquals(
            CarrierPayloadMatch("GLS", observedGlsNumber),
            CarrierCodeMatcher.resolvePayload(observedGlsNumber, "Barcode:CODE_128")
        )
        assertNull(CarrierCodeMatcher.resolvePayload(observedGlsNumber, "Barcode:EAN_13"))
        assertNull(CarrierCodeMatcher.resolvePayload(observedGlsNumber, ""))
        // A single observed value does not establish a general 13-digit GLS family.
        assertNull(CarrierCodeMatcher.resolvePayload("1234567890123", "Barcode:CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload("8721335813709", "Barcode:CODE_128"))
        // Twelve digits overlap documented UPS/FedEx families; Code 128 alone
        // is not enough evidence to force GLS.
        assertNull(CarrierCodeMatcher.resolvePayload("123456789012", "Barcode:CODE_128"))
    }

    @Test fun extractsDpdTrackingNumberOnlyFromVerifiedCode128Barcode() {
        val barcode = "%007110601632532948375179276"
        assertEquals(28, barcode.length)
        assertNull(CarrierCodeMatcher.suggest(barcode))
        assertEquals(
            CarrierPayloadMatch("DPD", "01632532948375"),
            CarrierCodeMatcher.resolvePayload(barcode, "Barcode:CODE_128")
        )
        assertEquals("01632532948375", CarrierCodeMatcher.parcelNumberFor(barcode, "DPD"))

        val alphanumericTracking = "%0071106A1632532948375179276"
        assertEquals(28, alphanumericTracking.length)
        assertEquals(
            CarrierPayloadMatch("DPD", "A1632532948375"),
            CarrierCodeMatcher.resolvePayload(alphanumericTracking, "Barcode:CODE_128")
        )
    }

    @Test fun acceptsDpdAlphanumericRoutingTagOnlyWithCompleteCode128Structure() {
        val observedPercentIdentifier = "%007110601632532948375179276"
        val observedAlphaIdentifier = "A007110601632532948375179276"
        val unknownAlphaIdentifier = "B007110601632532948375179276"
        val invalidIdentifier = "!007110601632532948375179276"
        assertEquals(28, observedPercentIdentifier.length)
        assertEquals(28, observedAlphaIdentifier.length)
        assertEquals(28, unknownAlphaIdentifier.length)
        assertEquals(28, invalidIdentifier.length)
        assertEquals(
            CarrierPayloadMatch("DPD", "01632532948375"),
            CarrierCodeMatcher.resolvePayload(observedPercentIdentifier, "Barcode:CODE_128")
        )
        assertEquals(
            CarrierPayloadMatch("DPD", "01632532948375"),
            CarrierCodeMatcher.resolvePayload(observedAlphaIdentifier, "Barcode:CODE_128")
        )
        assertNull(CarrierCodeMatcher.resolvePayload(unknownAlphaIdentifier, "Barcode:CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload(invalidIdentifier, "Barcode:CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload(
            "%007110601632532948375179276", "Barcode:CODE_39"
        ))
    }

    @Test fun extractsFourteenDigitDpdNumberFromTheUsersPrintedLabelStructure() {
        // Human-readable DPD label line: postcode 0006500, tracking 06425410147007,
        // service 136, destination 100, followed by printed check character 7.
        val encodedBarcode = "A000650006425410147007136100"
        assertEquals(28, encodedBarcode.length)
        assertEquals(
            CarrierPayloadMatch("DPD", "06425410147007"),
            CarrierCodeMatcher.resolvePayload(encodedBarcode, "Barcode:CODE_128")
        )
        assertEquals("06425410147007", CarrierCodeMatcher.parcelNumberFor(encodedBarcode, "DPD"))
        assertNull(CarrierCodeMatcher.resolvePayload("06425410147007"))
    }

    @Test fun ocrAcceptsOnlyUnambiguousCarrierContextAndRejectsProductNoise() {
        assertEquals(
            CarrierPayloadMatch("Hermes", "1041606105947440140304"),
            CarrierCodeMatcher.resolvePayload(
                "HERMES SHOP2SHOP 1041606105947440140304",
                "OCR-Text"
            )
        )
        // A bare 14-digit OCR line overlaps multiple carriers and must not be assigned.
        assertNull(CarrierCodeMatcher.resolvePayload("06425410147007", "OCR-Text"))
        assertNull(CarrierCodeMatcher.resolvePayload("12345678901234", "OCR-Text"))
        assertNull(CarrierCodeMatcher.resolvePayload("PRODUCT 4006381333931", "OCR-Text"))
    }

    @Test fun recognizesGlsShipItTrackIdFromExplicitOcrContextOnly() {
        assertEquals(
            CarrierPayloadMatch("GLS", "Z4EIOR5P"),
            CarrierCodeMatcher.resolvePayload("GLS ShipIT TrackID Z4EIOR5P", "OCR-Text")
        )
        assertEquals(
            CarrierPayloadMatch("GLS", "Z7M8FBSZ"),
            CarrierCodeMatcher.resolvePayload("GLS TrackID Z7M8FBSZ", "OCR-Text")
        )
        assertNull(CarrierCodeMatcher.resolvePayload("Z4EIOR5P", "OCR-Text"))
        assertNull(CarrierCodeMatcher.resolvePayload("GLS TrackID Z4EIOR5P Z7M8FBSZ", "OCR-Text"))
        assertNull(CarrierCodeMatcher.resolvePayload("GLS TrackID T3ST1234", "OCR-Text"))
    }

    @Test fun recognizesObservedHermesShop2ShopLabelNumber() {
        val code = "1041606103891350140300"
        assertEquals(setOf("Hermes"), CarrierCodeMatcher.candidates(code))
        assertEquals("Hermes", CarrierCodeMatcher.suggest(code))
    }

    @Test fun extractsTheUsersObservedDpdBarcodeExactly() {
        val barcode = "%000403006215303748826327040"
        assertEquals(28, barcode.length)
        assertEquals(
            CarrierPayloadMatch("DPD", "06215303748826"),
            CarrierCodeMatcher.resolvePayload(barcode, "Barcode:CODE_128")
        )
        assertEquals("06215303748826", CarrierCodeMatcher.parcelNumberFor(barcode, "DPD"))
    }

    @Test fun doesNotAssignStandaloneAlphanumericFourteenCharacterCodeToDpd() {
        assertNull(CarrierCodeMatcher.suggest("A1632532948375"))
        assertNull(CarrierCodeMatcher.suggest("Z1234567890123"))
    }

    @Test fun doesNotGuessBetweenBareFourteenDigitDpdHermesAndFedExFormats() {
        assertEquals(setOf("FedEx", "DPD", "Hermes"), CarrierCodeMatcher.candidates("01234567890123"))
        assertNull(CarrierCodeMatcher.suggest("01234567890123"))
    }

    @Test fun recognizesHermesHPrefixedNineteenDigitFamily() {
        assertEquals("Hermes", CarrierCodeMatcher.suggest("H1234567890123456789"))
    }

    @Test fun prioritizesObservedHermesTwentyTwoDigitBusinessLabelFamily() {
        val sample = "1041606105947440140304"
        assertEquals(setOf("Hermes"), CarrierCodeMatcher.candidates(sample))
        assertEquals("Hermes", CarrierCodeMatcher.suggest(sample))
    }

    @Test fun recognizesObservedAustrianHermesTwentyTwoDigitTrackingNumber() {
        val sample = "1041606105947440140304"
        assertEquals(setOf("Hermes"), CarrierCodeMatcher.candidates(sample))
        assertEquals("Hermes", CarrierCodeMatcher.suggest(sample))
    }

    @Test fun recognizesAustrianPostIdentCodeWhenChecksumIsValid() {
        assertEquals("Österreichische Post", CarrierCodeMatcher.suggest("1012345123456780110103"))
    }

    @Test fun rejectsAustrianPostIdentCodeWithInvalidChecksum() {
        assertNull(CarrierCodeMatcher.suggest("1012345123456780110104"))
    }

    @Test fun rejectsAustrianPostIdentCodeWithUndocumentedProductProcessCode() {
        assertNull(CarrierCodeMatcher.suggest("1012345123456784510107"))
    }

    @Test fun doesNotAssignAimPrefixedStandaloneTrackIdToGls() {
        assertNull(CarrierCodeMatcher.suggest("]Q3Z4EIOR5P"))
    }

    @Test fun recognizesUpsPublishedTrackingFormats() {
        assertEquals("UPS", CarrierCodeMatcher.suggest("1Z9999999999999999"))
        assertEquals("UPS", CarrierCodeMatcher.suggest("T1234567890"))
        assertEquals("UPS", CarrierCodeMatcher.suggest("123456789"))
    }

    @Test fun recognizesDhlExpressTenDigitBusinessWaybill() {
        assertEquals(setOf("DHL"), CarrierCodeMatcher.candidates("1234567890"))
        assertEquals("DHL", CarrierCodeMatcher.suggest("1234567890"))
    }

    @Test fun extractsHermesFourteenDigitIdOnlyWithHermesQrContext() {
        val result = CarrierCodeMatcher.resolvePayload(
            "https://myhermes.at/shop2shop/qr?sendungsnummer=12345678901234"
        )
        assertEquals(CarrierPayloadMatch("Hermes", "12345678901234"), result)
    }

    @Test fun extractsHermesIdFromLongShop2ShopQrPayload() {
        val payload = "HERMES SHOP2SHOP " + "X".repeat(220) + " 1041606105947440140304"
        assertEquals(
            CarrierPayloadMatch("Hermes", "1041606105947440140304"),
            CarrierCodeMatcher.resolvePayload(payload)
        )
    }

    @Test fun doesNotGuessFourteenDigitCodeWithoutCarrierContext() {
        assertNull(CarrierCodeMatcher.resolvePayload("12345678901234"))
    }

    @Test fun unknownCodesRequireManualPartnerSelection() {
        assertNull(CarrierCodeMatcher.suggest("123456789012345"))
    }

    @Test fun refusesOpaqueShop2ShopQrTokenAsTrackingNumber() {
        val opaquePayload = "shop2shop/drop?key=abc1234"
        assertNull(CarrierCodeMatcher.resolvePayload(opaquePayload))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload(opaquePayload, "QR-Code"))
    }

    @Test fun acceptsVerifiedHermesIdentifierInsideShop2ShopQrPayload() {
        val payload = "HERMES SHOP2SHOP 1041606105947440140304"
        assertFalse(CarrierCodeMatcher.isUnresolved2dPayload(payload, "QR-Code"))
    }

    @Test fun doesNotApplyQrCredentialGuardToOrdinaryLinearBarcode() {
        assertFalse(CarrierCodeMatcher.isUnresolved2dPayload("UNKNOWN-CODE-123", "Barcode"))
    }

    @Test fun rejectsOpaqueAztecPayloadLikeOtherTwoDimensionalCodes() {
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload("opaque-token-12345", "Aztec"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload("Z4EIOR5P", "Aztec"))
    }

}
