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

    @Test fun doesNotGuessGlsForUnverifiedFourteenDigitNumber() {
        assertNull(CarrierCodeMatcher.resolvePayload("38217720161559", "Barcode:CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload("38217720161559", ""))
    }

    @Test fun recognizesGlsAlphanumericTrackIdsOnlyWithCarrierContextOrAsCandidate() {
        assertNull(CarrierCodeMatcher.suggest("Z4EIOR5P"))
        // Confirmed GLS TrackIDs are recognized from the parcel-label
        // symbology; an unverified eight-character token is never enough.
        assertEquals(CarrierPayloadMatch("GLS", "Z4EIOR5P"), CarrierCodeMatcher.resolvePayload("Z4EIOR5P", "Barcode:CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload("P3L11002", "Barcode:CODE_39"))
        assertEquals(setOf("GLS"), CarrierCodeMatcher.candidates("Z4EIOR5P"))
        assertEquals(
            CarrierPayloadMatch("GLS", "Z4EIOR5P"),
            CarrierCodeMatcher.resolvePayload("https://gls-group.com/AT/de/sendungsverfolgung?match=Z4EIOR5P", "QR-Code")
        )
        assertNull(CarrierCodeMatcher.resolvePayload("Z4EIOR5P", "QR-Code"))
        assertNull(CarrierCodeMatcher.resolvePayload("ABCDEFGH", "Barcode:CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload("81234567", "Barcode:CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload("Z4EIOR5P", ""))
    }

    @Test fun doesNotAssignIsolatedGlsParcelNumberLengthsToGls() {
        assertNull(CarrierCodeMatcher.suggest("31220879741"))
        assertEquals(setOf("GLS", "FedEx", "UPS"), CarrierCodeMatcher.candidates("926026658768"))
        assertNull(CarrierCodeMatcher.suggest("926026658768"))
        assertEquals(setOf("GLS", "FedEx", "UPS"), CarrierCodeMatcher.candidates("123456789012"))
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

    @Test fun recognizesObservedGlsParcelNumberWithoutGuessingOtherElevenDigitCodes() {
        assertNull(CarrierCodeMatcher.suggest("38217720195"))
        assertEquals(setOf("GLS", "DHL"), CarrierCodeMatcher.candidates("38217720195"))
        assertEquals(
            CarrierPayloadMatch("GLS", "38217720195"),
            CarrierCodeMatcher.resolvePayload("38217720195", "Barcode:CODE_128")
        )
        assertNull(CarrierCodeMatcher.resolvePayload("38217720195", "Barcode:CODE_39"))
        assertNull(CarrierCodeMatcher.resolvePayload("12345678901", "Barcode:CODE_128"))
        assertEquals(CarrierPayloadMatch("GLS", "Z7M8FBSZ"), CarrierCodeMatcher.resolvePayload("Z7M8FBSZ", "Barcode:CODE_128"))
        assertEquals(setOf("GLS"), CarrierCodeMatcher.candidates("Z7M8FBSZ"))
    }

    @Test fun unverifiedEightCharacterCodesAreNotAutoAssignedToGls() {
        assertNull(CarrierCodeMatcher.resolvePayload("P3L11002", "Barcode:CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload("T3ST1234", "Barcode:CODE_128"))
        assertTrue(CarrierCodeMatcher.candidates("P3L11002").isEmpty())
        assertTrue(CarrierCodeMatcher.candidates("T3ST1234").isEmpty())
        assertNull(CarrierCodeMatcher.resolvePayload("ABCDEFGH", "Barcode:CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload("12345678", "Barcode:CODE_128"))
        assertTrue(CarrierCodeMatcher.candidates("ABCDEFGH").isEmpty())
        assertTrue(CarrierCodeMatcher.candidates("12345678").isEmpty())
    }

    @Test fun keepsTwelveDigitGlsParcelNumberAmbiguousWithoutGlsLabelContext() {
        assertNull(CarrierCodeMatcher.resolvePayload("123456789012", "Barcode:CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload("926026658768", "Barcode:CODE_128"))
        assertEquals(setOf("GLS", "FedEx", "UPS"), CarrierCodeMatcher.candidates("123456789012"))
        assertEquals(setOf("GLS", "FedEx", "UPS"), CarrierCodeMatcher.candidates("926026658768"))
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

    @Test fun recognizesDocumentedElevenDigitGlsParcelNumbersInCode128() {
        assertEquals(
            CarrierPayloadMatch("GLS", "31220879741"),
            CarrierCodeMatcher.resolvePayload("31220879741", "Barcode:CODE_128")
        )
        assertNull(CarrierCodeMatcher.resolvePayload("31220879741", "Barcode:CODE_39"))
        assertNull(CarrierCodeMatcher.resolvePayload("8721335813708", "Barcode:CODE_128"))
    }

    @Test fun doesNotAssignGenericElevenDigitCode128ToGlsByLengthAlone() {
        assertNull(CarrierCodeMatcher.suggest("12345678901"))
        assertEquals(setOf("GLS", "DHL"), CarrierCodeMatcher.candidates("12345678901"))
        assertNull(CarrierCodeMatcher.resolvePayload("12345678901", "Barcode:CODE_128"))
        assertEquals(
            CarrierPayloadMatch("GLS", "31220879741"),
            CarrierCodeMatcher.resolvePayload("31220879741", "Barcode:CODE_128")
        )
    }

    @Test fun doesNotAutoAssignSevenDigitNumericCodeToGls() {
        assertNull(CarrierCodeMatcher.suggest("8123456"))
    }

    @Test fun rejectsPreviouslyMisroutedThirteenDigitNumberAsGls() {
        assertNull(CarrierCodeMatcher.suggest("8721335813708"))
        assertNull(CarrierCodeMatcher.resolvePayload("8721335813708", "Barcode:CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload("1234567890123", "Barcode:CODE_128"))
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

    @Test fun doesNotTreatCustomerOrOrderQrReferencesAsTrackingNumbers() {
        val customerQrWithUpsLookingReference =
            "https://shop.example/customer/order/1Z9999999999999999"
        val customerQrWithDhlLookingReference =
            "CUSTOMER=1234567890;ORDER=9876543210"
        val customerQrWithNumericParcelLikeReference =
            "RETURN/1041606105947440140304"

        assertNull(CarrierCodeMatcher.resolvePayload(customerQrWithUpsLookingReference, "QR-Code"))
        assertNull(CarrierCodeMatcher.resolvePayload(customerQrWithDhlLookingReference, "QR-Code"))
        assertNull(CarrierCodeMatcher.resolvePayload(customerQrWithNumericParcelLikeReference, "QR-Code"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload(customerQrWithUpsLookingReference, "QR-Code"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload(customerQrWithDhlLookingReference, "QR-Code"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload(customerQrWithNumericParcelLikeReference, "QR-Code"))
    }

    @Test fun customerQrWithCarrierLookingSubstringRemainsUnresolved() {
        val customerQrWithUpsReference = "https://shop.example/customer/order/1Z9999999999999999"
        val customerQrWithDhlReference = "CUSTOMER=1234567890;ORDER=9876543210"

        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload(customerQrWithUpsReference, "QR-Code"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload(customerQrWithDhlReference, "QR-Code"))
    }

    @Test fun doesNotTreatCustomerDataMatrixOrPdf417ReferencesAsTrackingNumbers() {
        assertNull(CarrierCodeMatcher.resolvePayload("ORDER=1Z9999999999999999", "DataMatrix"))
        assertNull(CarrierCodeMatcher.resolvePayload("CUSTOMER=1234567890", "PDF417"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload("ORDER=1Z9999999999999999", "DataMatrix"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload("CUSTOMER=1234567890", "PDF417"))
    }

    @Test fun doesNotApplyQrCredentialGuardToOrdinaryLinearBarcode() {
        assertFalse(CarrierCodeMatcher.isUnresolved2dPayload("UNKNOWN-CODE-123", "Barcode"))
    }

    @Test fun preservesSourceAndRequiresGlsContextForTwoDimensionalTrackIds() {
        assertFalse(CarrierCodeMatcher.isUnresolved2dPayload("GLS SHIPIT Z4EIOR5P", "QR-Code"))
        assertFalse(CarrierCodeMatcher.isUnresolved2dPayload("GLS SHIPIT Z4EIOR5P", "DataMatrix"))
        assertEquals(CarrierPayloadMatch("GLS", "P3L11002"), CarrierCodeMatcher.resolvePayload("GLS SHIPIT TRACKID P3L11002", "QR-Code"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload("Z4EIOR5P", "QR-Code"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload("opaque-token-12345", "Aztec"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload("T3ST1234", "Aztec"))
    }


    @Test fun multiScanCandidatesAreOrderedTopToBottomThenLeftToRight() {
        val candidates = listOf(
            MultiScanCandidate("right-bottom", "CODE_128", 0.8f, 0.8f),
            MultiScanCandidate("left-top", "CODE_128", 0.1f, 0.1f),
            MultiScanCandidate("right-top", "QR", 0.8f, 0.1f),
            MultiScanCandidate("unknown-position", "CODE_39", null, null)
        )

        assertEquals(
            listOf("left-top", "right-top", "right-bottom", "unknown-position"),
            MultiScanCandidateRules.ordered(candidates).map { it.rawValue }
        )
    }

    @Test fun multiScanCandidatePositionIsReportedWithoutGuessingCarrier() {
        val candidate = MultiScanCandidate("Z7M8FBSZ", "Barcode:CODE_128", 0.82f, 0.18f)
        assertEquals("oben · rechts (82%, 18%)", candidate.positionLabel())
        assertEquals("Position unbekannt", MultiScanCandidate("x", "QR", null, null).positionLabel())
    }


    @Test fun cameraAcceptsOnlyCarrierShapedParcelLabelCodes() {
        assertTrue(CarrierCodeMatcher.isSupportedParcelLabel("Z7M8FBSZ", "Barcode:CODE_128"))
        assertTrue(CarrierCodeMatcher.isSupportedParcelLabel("31220879741", "Barcode:CODE_128"))
        assertTrue(CarrierCodeMatcher.isSupportedParcelLabel("1Z999AA10123456784", "Barcode:CODE_128"))
        assertTrue(CarrierCodeMatcher.isSupportedParcelLabel("GLS SHIPIT TRACKID Z4EIOR5P", "QR-Code"))

        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("4006381333931", "Barcode:EAN_13"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("012345678905", "Barcode:UPC_A"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("HELLOWORLD", "Barcode:CODE_128"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("AB12CD34", "Barcode:CODE_128"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("ORDER 123456789012", "QR-Code"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("RETURN-QR-12345", "DataMatrix"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("T3ST1234", "Aztec"))
    }

    @Test fun ocrEvidenceMayResolveOnlyAnExistingAmbiguousCarrierCandidate() {
        val ambiguousGlsUpsFedex = "926026658768"
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel(ambiguousGlsUpsFedex, "Barcode:CODE_128"))
        assertTrue(CarrierCodeMatcher.isSupportedParcelLabel(ambiguousGlsUpsFedex, "Barcode:CODE_128", "UPS"))
        assertTrue(CarrierCodeMatcher.isSupportedParcelLabel(ambiguousGlsUpsFedex, "Barcode:CODE_128", "GLS"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel(ambiguousGlsUpsFedex, "Barcode:CODE_128", "Hermes"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("4006381333931", "Barcode:EAN_13", "GLS"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("ORDER=123456789012", "QR-Code", "UPS"))
    }

    @Test fun spatialGlsLabelEvidenceCanResolveAnUnverifiedEightCharacterTrackIdShape() {
        // GLS ShipIT TrackIDs contain eight alphanumeric characters. The shape
        // alone is insufficient; the live OCR analyzer must also find a nearby
        // GLS marker and shipping cue on the same label.
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("P3L11002", "Barcode:CODE_128"))
        assertTrue(CarrierCodeMatcher.isSupportedParcelLabel("P3L11002", "Barcode:CODE_128", "GLS"))
        assertTrue(CarrierCodeMatcher.isSupportedParcelLabel("P3L11002", "Barcode:CODE_39", "GLS"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("P3L11002", "Barcode:CODE_128", "UPS"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("ABCDEFGH", "Barcode:CODE_128", "GLS"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("P3L11002", "QR-Code", "GLS"))
    }

    @Test fun scannerDoesNotTreatRetailOrUnsupportedFormatsAsParcelLabels() {
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("5901234123457", "Barcode:EAN_13"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("96385074", "Barcode:EAN_8"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("123456789012", "Barcode:ITF"))
        assertFalse(CarrierCodeMatcher.isSupportedParcelLabel("ABC123", "Barcode:CODABAR"))
    }

}
