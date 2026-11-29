package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CarrierDetectorTest {
    @Test fun recognizesConfirmedHermesExampleFormat() {
        assertEquals("Hermes Geschäftskundenbereich", CarrierDetector.detect("1040000000000000000000"))
    }

    @Test fun recognizesDpdPinAndParcelFormats() {
        assertEquals("DPD Business", CarrierDetector.detect("P123456789012"))
        assertEquals("DPD Business", CarrierDetector.detect("01234567890123"))
        assertEquals("DPD Business", CarrierDetector.detect("]C101234567890123"))
        assertEquals("01234567890123", CarrierDetector.normalize("]C1 01234567890123"))
    }

    @Test fun recognizesAustrianPostDomesticAndS10Numbers() {
        assertEquals("Österreichische Post Geschäftskunden", CarrierDetector.detect("1011236513864670170531"))
        assertEquals("Österreichische Post Geschäftskunden", CarrierDetector.detect("CA482156827AT"))
    }

    @Test fun recognizesUnambiguousUpsAndDhlFormats() {
        assertEquals("UPS Business / My Choice for Business", CarrierDetector.detect("1Z999AA10123456784"))
        assertEquals("DHL Geschäftskunden / MyDHL+", CarrierDetector.detect("JD014600006281234567"))
    }

    @Test fun recognizesOfficialEightCharacterMixedGlsTrackIds() {
        assertEquals("GLS / YourGLS", CarrierDetector.detect("P3L11002"))
        assertEquals("GLS / YourGLS", CarrierDetector.detect("00A6Z78A"))
        assertEquals("GLS / YourGLS", CarrierDetector.detect("A1234567"))
        assertEquals("GLS / YourGLS", CarrierDetector.detect("]C1P3L11002"))
        assertEquals("P3L11002", CarrierDetector.extractGlsTrackId("GLS Track-ID: P3L11002"))
        assertEquals("ZDAJRXQ4", CarrierDetector.extractGlsTrackId("GLS ZDAJRXQ4 872123456789"))
        assertEquals("P3L11002", CarrierDetector.extractGlsTrackId("GLS Track-ID: P3L11002 8A7B6C5D 872123456789"))
        assertNull(CarrierDetector.extractGlsTrackId("GLS 8A7B6C5D P3L11002 872123456789"))
        assertNull(CarrierDetector.extractGlsTrackId("GLS Track-ID: P3L11002 Track-ID: 8A7B6C5D"))
        assertNull(CarrierDetector.extractGlsTrackId("GLS Track-ID: 87212345 8A7B6C5D"))
    }

    @Test fun numericGlsParcelNumbersAreNotMistakenForAlphanumericTrackIds() {
        assertNull(CarrierDetector.detect("87212345"))
        assertNull(CarrierDetector.detect("872123456789"))
        assertNull(CarrierDetector.detect("GLS 872123456789"))
        assertNull(CarrierDetector.extractGlsTrackId("GLS 872123456789"))
    }

    @Test fun doesNotGuessGenericNumericOrLongAlphanumericCodesAsGls() {
        assertNull(CarrierDetector.detect("123456789012"))
        assertNull(CarrierDetector.detect("AB123CD"))
        assertNull(CarrierDetector.detect("AB1234567890CD"))
    }

    @Test fun explicitCarrierTextRequiresAnAlphanumericGlsTrackId() {
        assertEquals("GLS / YourGLS", CarrierDetector.detect("GLS Track-ID ZDAJRXQ4"))
        assertEquals("GLS / YourGLS", CarrierDetector.detect("Z4EIOR5P"))
        assertEquals("GLS / YourGLS", CarrierDetector.detect("GLS Track-ID: Z4EIOR5P"))
        assertNull(CarrierDetector.detect("GLS 8721335813708"))
        assertNull(CarrierDetector.detect("8721335813708"))
    }

    @Test fun automaticHandoffRequiresExplicitCarrierIdentification() {
        assertEquals(false, CarrierDetector.isExplicitlyIdentified("Z4EIOR5P", "GLS / YourGLS"))
        assertEquals(true, CarrierDetector.isExplicitlyIdentified("GLS Track-ID: Z4EIOR5P", "GLS / YourGLS"))
        assertEquals(false, CarrierDetector.isExplicitlyIdentified("1041606105947440140304", "Hermes Geschäftskundenbereich"))
        assertEquals(true, CarrierDetector.isExplicitlyIdentified("HERMES 1041606105947440140304", "Hermes Geschäftskundenbereich"))
        assertEquals(false, CarrierDetector.isExplicitlyIdentified("1Z999AA10123456784", "UPS Business / My Choice for Business"))
        assertEquals(true, CarrierDetector.isExplicitlyIdentified("UPS 1Z999AA10123456784", "UPS Business / My Choice for Business"))
    }

    @Test fun recognizesTheReportedHermesTrackingNumber() {
        assertEquals("Hermes Geschäftskundenbereich", CarrierDetector.detect("1041606105947440140304"))
    }
}
