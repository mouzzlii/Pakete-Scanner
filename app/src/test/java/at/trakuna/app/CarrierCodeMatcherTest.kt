package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CarrierCodeMatcherTest {
    @Test fun recognizesObservedAlphanumericGlsCode() {
        assertEquals("GLS", CarrierCodeMatcher.suggest("Z4EIOR5P"))
    }

    @Test fun recognizesAlphabeticEightCharacterGlsTrackId() {
        assertEquals("GLS", CarrierCodeMatcher.suggest("ABCDEFGH"))
    }

    @Test fun recognizesNumericEightCharacterGlsTrackId() {
        assertEquals("GLS", CarrierCodeMatcher.suggest("81234567"))
    }

    @Test fun extractsGlsTrackIdFromQrUrlPayload() {
        val result = CarrierCodeMatcher.resolvePayload(
            "https://gls-group.com/AT/de/sendungsverfolgung?match=Z4EIOR5P"
        )
        assertEquals(CarrierPayloadMatch("GLS", "Z4EIOR5P"), result)
    }

    @Test fun extractsGlsTrackIdFromOfficialPrimary2dQrSample() {
        val result = CarrierCodeMatcher.resolvePayload(
            "ADE 777DE 77727602208452769995N0EYZIDFFZNAAe 3esa081565760 02400001001564887 "
        )
        assertEquals(CarrierPayloadMatch("GLS", "YZIDFFZN"), result)
    }

    @Test fun extractsGlsTrackIdFromOfficialQrSampleWithSeparator() {
        val result = CarrierCodeMatcher.resolvePayload(
            "ADE 777DE 7771234567890 1234567890 TEST1234AA 3esa123465760 02320001001 "
        )
        assertEquals(CarrierPayloadMatch("GLS", "TEST1234"), result)
    }

    @Test fun refusesQrPayloadWithMoreThanOneRecognizedTrackingToken() {
        val result = CarrierCodeMatcher.resolvePayload(
            "https://example.test/track?gls=Z4EIOR5P&ups=1Z9999999999999999"
        )
        assertNull(result)
    }

    @Test fun recognizesElevenDigitGlsParcelNumber() {
        assertEquals("GLS", CarrierCodeMatcher.suggest("12345678901"))
    }

    @Test fun doesNotAutoAssignTwelveDigitsBecauseFedExAndGlsOverlap() {
        assertEquals(setOf("GLS", "FedEx"), CarrierCodeMatcher.candidates("123456789012"))
        assertNull(CarrierCodeMatcher.suggest("123456789012"))
    }

    @Test fun keepsObservedSevenDigitGlsFormatAsProvisional() {
        assertEquals("GLS", CarrierCodeMatcher.suggest("8123456"))
    }

    @Test fun rejectsPreviouslyMisroutedThirteenDigitCodeAsGls() {
        assertNull(CarrierCodeMatcher.suggest("8721335813708"))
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
        assertEquals("Österreichische Post", CarrierCodeMatcher.suggest("1012345678901234567897"))
    }

    @Test fun rejectsAustrianPostIdentCodeWithInvalidChecksum() {
        assertNull(CarrierCodeMatcher.suggest("1012345678901234567898"))
    }

    @Test fun recognizesUpsStandardCode() {
        assertEquals("UPS", CarrierCodeMatcher.suggest("1Z9999999999999999"))
    }

    @Test fun unknownCodesRequireManualPartnerSelection() {
        assertNull(CarrierCodeMatcher.suggest("123456789012345"))
    }
}
