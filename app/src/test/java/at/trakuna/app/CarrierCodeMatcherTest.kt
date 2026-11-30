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

    @Test fun recognizesObservedAlphanumericGlsCode() {
        assertEquals("GLS", CarrierCodeMatcher.suggest("Z4EIOR5P"))
    }

    @Test fun acceptsEightCharacterAlphanumericGlsTrackIdField() {
        assertEquals("GLS", CarrierCodeMatcher.suggest("Z4EIOR5P"))
        assertEquals("GLS", CarrierCodeMatcher.suggest("T3ST1234"))
        assertEquals("GLS", CarrierCodeMatcher.suggest("ABCDEFGH"))
        assertEquals("GLS", CarrierCodeMatcher.suggest("81234567"))
        assertNull(CarrierCodeMatcher.suggest("8123456"))
    }

    @Test fun recognizesObservedElevenDigitGlsParcelNumber() {
        assertEquals("GLS", CarrierCodeMatcher.suggest("31220879741"))
    }

    @Test fun recognizesUserReportedTwelveDigitGlsParcelNumberAsGlsCandidate() {
        // GLS ShipIT documents an 11- or 12-digit ParcelNumber. The exact
        // 12-digit value remains ambiguous without the full label context.
        assertEquals(setOf("GLS", "FedEx", "UPS"), CarrierCodeMatcher.candidates("926026658768"))
        assertNull(CarrierCodeMatcher.suggest("926026658768"))
    }

    @Test fun leavesOtherTwelveDigitNumbersAmbiguousWithFedExAndUps() {
        assertEquals(setOf("GLS", "FedEx", "UPS"), CarrierCodeMatcher.candidates("123456789012"))
        assertNull(CarrierCodeMatcher.suggest("123456789012"))
    }

    @Test fun extractsGlsTrackIdFromQrUrlPayload() {
        val result = CarrierCodeMatcher.resolvePayload(
            "https://gls-group.com/AT/de/sendungsverfolgung?match=Z4EIOR5P"
        )
        assertEquals(CarrierPayloadMatch("GLS", "Z4EIOR5P"), result)
    }

    @Test fun extractsMixedGlsTrackIdFromPrimary2dQrFixture() {
        val result = CarrierCodeMatcher.resolvePayload(
            "ADE 777DE 77727602208452769995N0EY2IDFFZNAAe 3esa081565760 02400001001564887 "
        )
        assertEquals(CarrierPayloadMatch("GLS", "Y2IDFFZN"), result)
    }

    @Test fun extractsMixedGlsTrackIdFromQrFixtureWithSeparator() {
        val result = CarrierCodeMatcher.resolvePayload(
            "ADE 777DE 7771234567890 1234567890 T3ST1234AA 3esa123465760 02320001001 "
        )
        assertEquals(CarrierPayloadMatch("GLS", "T3ST1234"), result)
    }

    @Test fun extractsGlsTrackIdFromOfficialAustrianPrimary2dFixture() {
        val result = CarrierCodeMatcher.resolvePayload(
            "AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001 "
        )
        assertEquals(CarrierPayloadMatch("GLS", "TEST5678"), result)
    }

    @Test fun refusesQrPayloadWithMoreThanOneRecognizedTrackingToken() {
        val result = CarrierCodeMatcher.resolvePayload(
            "https://example.test/track?gls=Z4EIOR5P&ups=1Z9999999999999999"
        )
        assertNull(result)
    }

    @Test fun recognizesGlsElevenDigitParcelNumberFromOfficialFormat() {
        assertEquals("GLS", CarrierCodeMatcher.suggest("12345678901"))
    }

    @Test fun doesNotAutoAssignSevenDigitNumericCodeToGls() {
        assertNull(CarrierCodeMatcher.suggest("8123456"))
    }

    @Test fun recognizesGlsThirteenDigitNumberOnlyFromConfirmedCode128Scan() {
        val observedGlsNumber = "8721335813708"
        assertNull(CarrierCodeMatcher.suggest(observedGlsNumber))
        assertEquals(
            CarrierPayloadMatch("GLS", observedGlsNumber),
            CarrierCodeMatcher.resolvePayload(observedGlsNumber, "Barcode:CODE_128")
        )
        assertNull(CarrierCodeMatcher.resolvePayload(observedGlsNumber, "Barcode:EAN_13"))
        assertNull(CarrierCodeMatcher.resolvePayload(observedGlsNumber, ""))
    }

    @Test fun extractsDpdTrackingNumberFromOfficialTwentyEightCharacterBarcode() {
        val barcode = "1" + "0071106" + "01632532948375" + "179" + "276"
        assertEquals(28, barcode.length)
        assertEquals("DPD", CarrierCodeMatcher.suggest(barcode))
        assertEquals("01632532948375", CarrierCodeMatcher.parcelNumberFor(barcode, "DPD"))

        val alphanumericTracking = "1" + "0071106" + "A1632532948375" + "179" + "276"
        assertEquals(28, alphanumericTracking.length)
        assertEquals("DPD", CarrierCodeMatcher.suggest(alphanumericTracking))
        assertEquals("A1632532948375", CarrierCodeMatcher.parcelNumberFor(alphanumericTracking, "DPD"))
    }

    @Test fun acceptsReservedDpdCode128IdentifierTags() {
        val percentBarcode = "%" + "0071106" + "01632532948375" + "179" + "276"
        val exclamationBarcode = "!" + "0071106" + "01632532948375" + "179" + "276"

        assertEquals(28, percentBarcode.length)
        assertEquals(28, exclamationBarcode.length)
        assertEquals("DPD", CarrierCodeMatcher.suggest(percentBarcode))
        assertEquals("01632532948375", CarrierCodeMatcher.parcelNumberFor(percentBarcode, "DPD"))
        assertEquals("DPD", CarrierCodeMatcher.suggest(exclamationBarcode))
        assertEquals("01632532948375", CarrierCodeMatcher.parcelNumberFor(exclamationBarcode, "DPD"))
        assertEquals("DPD", CarrierCodeMatcher.suggest("]C0" + percentBarcode))
    }

    @Test fun extractsTheUsersObservedDpdBarcodeExactly() {
        val barcode = "%000403006215303748826327040"
        assertEquals(28, barcode.length)
        assertEquals("DPD", CarrierCodeMatcher.suggest(barcode))
        assertEquals("06215303748826", CarrierCodeMatcher.parcelNumberFor(barcode, "DPD"))
    }

    @Test fun recognizesStandaloneAlphanumericDpdTrackingField() {
        assertEquals("DPD", CarrierCodeMatcher.suggest("A1632532948375"))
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

    @Test fun stripsQrSymbologyIdentifierBeforeMatching() {
        assertEquals("GLS", CarrierCodeMatcher.suggest("]Q3Z4EIOR5P"))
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
        assertFalse(CarrierCodeMatcher.isUnresolved2dPayload("Z4EIOR5P", "Aztec"))
    }

}
