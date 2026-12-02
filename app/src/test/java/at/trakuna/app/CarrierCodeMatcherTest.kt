package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierCodeMatcherTest {
    @Test fun onlyFullUpsOneZFormatIsAutomaticallySuggested() {
        assertEquals("UPS", CarrierCodeMatcher.suggest("1Z9999999999999999"))
        assertNull(CarrierCodeMatcher.suggest("123456789"))
        assertNull(CarrierCodeMatcher.suggest("T1234567890"))
    }

    @Test fun eightCharacterGlsTrackIdIsOnlyACandidateWithoutLabelContext() {
        assertEquals(setOf("GLS"), CarrierCodeMatcher.candidates("Z4EIOR5P"))
        assertNull(CarrierCodeMatcher.suggest("Z4EIOR5P"))
        assertNull(CarrierCodeMatcher.resolvePayload("Z4EIOR5P", "CODE_128"))
    }

    @Test fun zPrefixedMixedGlsTrackIdIsPreselectedOnlyWithLinearScannerEvidence() {
        assertEquals("GLS", CarrierCodeMatcher.suggest("Z4EIOR5P", "CODE_128"))
        assertEquals("GLS", CarrierCodeMatcher.suggest("Z4EIOR5P", "CODE_39"))
        assertNull(CarrierCodeMatcher.suggest("Z4EIOR5P", "QR_CODE"))
        assertNull(CarrierCodeMatcher.suggest("A4EIOR5P", "CODE_128"))
        assertNull(CarrierCodeMatcher.suggest("ZABCDEFG", "CODE_128"))
    }

    @Test fun elevenDigitNumberIsAmbiguousBetweenGlsAndDhl() {
        assertEquals(setOf("GLS", "DHL"), CarrierCodeMatcher.candidates("31220879741"))
        assertNull(CarrierCodeMatcher.suggest("31220879741"))
    }

    @Test fun twelveDigitNumberIsAmbiguousBetweenGlsUpsAndFedex() {
        assertEquals(setOf("GLS", "UPS", "FedEx"), CarrierCodeMatcher.candidates("123456789012"))
        assertNull(CarrierCodeMatcher.suggest("123456789012"))
    }

    @Test fun fourteenDigitNumberIsAmbiguousAndNeverAutoAssigned() {
        assertEquals(setOf("DPD", "FedEx"), CarrierCodeMatcher.candidates("06425410147007"))
        assertNull(CarrierCodeMatcher.suggest("06425410147007"))
        assertNull(CarrierCodeMatcher.resolvePayload("06425410147007"))
    }

    @Test fun previouslyMisroutedThirteenDigitNumberIsNeverGuessedAsGls() {
        assertNull(CarrierCodeMatcher.suggest("8721335813708"))
        assertFalse("GLS" in CarrierCodeMatcher.candidates("8721335813708"))
    }

    @Test fun parsesOnlyCompleteAustrianGlsPrimary2dStructure() {
        val payload = "AAT 520AT 3201234567890040RRD554 TEST5678AA 0 04018970 02320001001"
        assertEquals(
            CarrierPayloadMatch("GLS", "TEST5678"),
            CarrierCodeMatcher.resolvePayload(payload, "QR_CODE")
        )
    }

    @Test fun acceptsTabSeparatedAustrianGlsPrimary2dStructure() {
        val payload = "AAT\t520AT\t3201234567890040RRD554\tTEST5678AA\t0\t04018970\t02320001001"
        assertEquals(
            CarrierPayloadMatch("GLS", "TEST5678"),
            CarrierCodeMatcher.resolvePayload(payload, "DATA_MATRIX")
        )
    }

    @Test fun rejectsGermanOrIncompleteGlsPayloadForAustrianParser() {
        assertNull(CarrierCodeMatcher.resolvePayload(
            "ADE 777DE 77727602208452769995N0EYZIDFFZNAAe 3esa081538106 00560001001",
            "QR_CODE"
        ))
        assertNull(CarrierCodeMatcher.resolvePayload(
            "AAT 520AT 3201234567890040RRD554 TEST5678 0 04018970",
            "QR_CODE"
        ))
    }

    @Test fun arbitraryQrPayloadDoesNotGetSubstringMatchedAsUps() {
        val payload = "CUSTOMER RETURN QR 1Z9999999999999999"
        assertNull(CarrierCodeMatcher.resolvePayload(payload, "QR_CODE"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload(payload, "QR_CODE"))
    }

    @Test fun opaqueShop2ShopQrDoesNotBecomeATrackingNumber() {
        val payload = "SHOP2SHOP DROP TOKEN 987654321012345678"
        assertNull(CarrierCodeMatcher.resolvePayload(payload, "QR_CODE"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload(payload, "QR_CODE"))
    }

    @Test fun hermesQrRequiresExplicitContextAndOneObservedId() {
        val payload = "HERMES SHOP2SHOP 1041606105947440140304"
        assertEquals(
            CarrierPayloadMatch("Hermes", "1041606105947440140304"),
            CarrierCodeMatcher.resolvePayload(payload, "QR_CODE")
        )
        assertNull(CarrierCodeMatcher.resolvePayload(
            "SHOP2SHOP 1041606105947440140304", "QR_CODE"
        ))
        assertTrue(CarrierCodeMatcher.candidates(
            "SHOP2SHOP 1041606105947440140304", "QR_CODE"
        ).isEmpty())
    }

    @Test fun observedHermesIdAlsoMatchesAustrianPostChecksumAndMustRemainAmbiguousAlone() {
        val sample = "1041606105947440140304"
        assertTrue("Hermes" in CarrierCodeMatcher.candidates(sample))
        assertTrue("Österreichische Post" in CarrierCodeMatcher.candidates(sample))
        assertNull(CarrierCodeMatcher.suggest(sample))
    }

    @Test fun validatesAustrianPostIdentCodeChecksumAndPpc() {
        val valid = "1012345123456780110103"
        assertTrue("Österreichische Post" in CarrierCodeMatcher.candidates(valid))
        assertNull(CarrierCodeMatcher.suggest(valid))
        assertFalse("Österreichische Post" in CarrierCodeMatcher.candidates("1012345123456780110104"))
        assertFalse("Österreichische Post" in CarrierCodeMatcher.candidates("1012345123456784510107"))
    }

    @Test fun extractsDpdTrackingCandidateButNeverAutoAssignsWithoutRoutesTable() {
        val barcode = "%007110601632532948375179276"
        assertEquals(28, barcode.length)
        assertEquals(setOf("DPD"), CarrierCodeMatcher.candidates(barcode, "CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload(barcode, "CODE_128"))
        assertNull(CarrierCodeMatcher.suggest(barcode, "CODE_128"))
        assertEquals("01632532948375", CarrierCodeMatcher.canonicalCandidateCode(barcode, "CODE_128"))
        assertEquals("DPD_CODE128_TRACKING_CANDIDATE", CarrierCodeMatcher.identifierType(barcode, "CODE_128"))
        assertEquals(
            CarrierPayloadMatch("DPD", "01632532948375"),
            CarrierCodeMatcher.resolvePayload(barcode, "CODE_128", "DPD")
        )
    }

    @Test fun unknownDpdBarcodeIdIsNotRejectedByAnIncompleteLocalAllowlist() {
        val barcode = "B000650006425410147007136100"
        assertEquals(28, barcode.length)
        assertEquals(setOf("DPD"), CarrierCodeMatcher.candidates(barcode, "CODE_128"))
        assertNull(CarrierCodeMatcher.suggest(barcode, "CODE_128"))
        assertEquals("06425410147007", CarrierCodeMatcher.canonicalCandidateCode(barcode, "CODE_128"))
    }

    @Test fun malformedDpd28CharacterFieldsAreRejected() {
        assertTrue(CarrierCodeMatcher.candidates("B00065000642541014700713X100", "CODE_128").isEmpty())
        assertNull(CarrierCodeMatcher.canonicalCandidateCode("B000650006425410147007136100", "CODE_39"))
    }

    @Test fun fedexAstraAndFdx1dFieldsAreExtractedAsCandidatesOnly() {
        val astra = "1234567890123456" + "123456789012" + "ABCD"
        val fdx1d = "12345678901234567890" + "00123456789012"
        assertEquals(32, astra.length)
        assertEquals(34, fdx1d.length)
        assertEquals(setOf("FedEx"), CarrierCodeMatcher.candidates(astra, "CODE_128"))
        assertEquals(setOf("FedEx"), CarrierCodeMatcher.candidates(fdx1d, "CODE_128"))
        assertEquals("123456789012", CarrierCodeMatcher.canonicalCandidateCode(astra, "CODE_128"))
        assertEquals("123456789012", CarrierCodeMatcher.canonicalCandidateCode(fdx1d, "CODE_128"))
        assertNull(CarrierCodeMatcher.suggest(astra, "CODE_128"))
        assertNull(CarrierCodeMatcher.suggest(fdx1d, "CODE_128"))
        assertEquals(
            CarrierPayloadMatch("FedEx", "123456789012"),
            CarrierCodeMatcher.resolvePayload(fdx1d, "CODE_128", "FedEx")
        )
    }

    @Test fun dpd28CharacterDataDoesNotResolveWithoutCode128Symbology() {
        val barcode = "%007110601632532948375179276"
        assertNull(CarrierCodeMatcher.resolvePayload(barcode, "CODE_39"))
        assertNull(CarrierCodeMatcher.resolvePayload(barcode, "AZTEC"))
    }

    @Test fun unknownTwoDimensionalFormatsFailClosed() {
        for (source in listOf("QR_CODE", "DATA_MATRIX", "PDF417", "AZTEC")) {
            assertNull(CarrierCodeMatcher.resolvePayload("UNKNOWN 12345678901234", source))
            assertTrue(CarrierCodeMatcher.isUnresolved2dPayload("UNKNOWN 12345678901234", source))
        }
    }

    @Test fun postAndHermesObservedPrefixesDoNotOverrideEachOther() {
        val hermesObserved = "1041606105947440140304"
        assertEquals(setOf("Hermes", "Österreichische Post"), CarrierCodeMatcher.candidates(hermesObserved))
        assertNull(CarrierCodeMatcher.suggest(hermesObserved))
    }
    @Test fun appAndParserVersionsAreConsistent() {
        assertEquals("2.0.4", BuildConfig.VERSION_NAME)
        assertEquals(6, BuildConfig.VERSION_CODE)
        assertEquals("1.2.0", CarrierCodeMatcher.MATRIX_VERSION)
        assertEquals(CarrierCodeMatcher.MATRIX_VERSION, BuildConfig.CARRIER_MATRIX_VERSION)
    }

    @Test fun rawPayloadLimitIsFourKilobytes() {
        assertEquals(4096, CarrierCodeMatcher.MAX_RAW_PAYLOAD_BYTES)
        assertEquals(4096, ParcelCodeNormalizer.normalize("A".repeat(4096)).length)
        assertTrue(ParcelCodeNormalizer.normalize("A".repeat(4097)).isEmpty())
    }

    @Test fun eightNumericCharactersAreNotAGlsTrackIdCandidate() {
        assertFalse("GLS" in CarrierCodeMatcher.candidates("12345678"))
        assertNull(CarrierCodeMatcher.suggest("12345678"))
    }

    @Test fun dpdPinIsRejectedAsNonTrackingIdentifier() {
        assertTrue(CarrierCodeMatcher.rejectionReason("P123456789012")?.contains("DPD-PIN") == true)
        assertEquals("DPD_PIN_NOT_TRACKING", CarrierCodeMatcher.identifierType("P123456789012"))
    }

    @Test fun twoDimensionalCandidatesRequireACompleteKnownSchema() {
        assertEquals(emptySet<String>(), CarrierCodeMatcher.candidates("RETURN QR 1Z9999999999999999", "QR_CODE"))
        assertEquals(setOf("GLS"), CarrierCodeMatcher.candidates(
            "AAT 520AT 3201234567890040RRD554 TEST5678AA 0 04018970 02320001001", "QR_CODE"
        ))
    }

    @Test fun observedHermesQrIsMarkedAsLocalCandidateNotGeneralOfficialSchema() {
        val payload = "HERMES SHOP2SHOP 1041606105947440140304"
        assertEquals("HERMES_OBSERVED_QR_CANDIDATE", CarrierCodeMatcher.identifierType(payload, "QR_CODE"))
    }

    @Test fun observedHermesPostCollisionIsExplicitlyTypedAsAmbiguous() {
        assertEquals("AMBIGUOUS_OBSERVED_HERMES_POST_NUMBER",
            CarrierCodeMatcher.identifierType("1041606105947440140304"))
    }

    @Test fun candidateMatrixDoesNotClaimHermesForEveryFourteenDigitNumber() {
        assertFalse("Hermes" in CarrierCodeMatcher.candidates("06425410147007"))
    }

}
