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

    @Test fun recognizesMixedLetterAndDigitGlsCodes() {
        assertEquals("GLS / YourGLS", CarrierDetector.detect("AB1234567890CD"))
        assertEquals("GLS / YourGLS", CarrierDetector.detect("]C1AB1234567890CD"))
        assertEquals("GLS / YourGLS", CarrierDetector.detect("8721335813708 GLS"))
    }

    @Test fun doesNotGuessGenericNumericOrUnmatchedCodes() {
        assertNull(CarrierDetector.detect("123456789012"))
        assertNull(CarrierDetector.detect("AB123CD"))
    }

    @Test fun explicitCarrierTextTakesPrecedence() {
        assertEquals("GLS / YourGLS", CarrierDetector.detect("GLS 8721335813708"))
    }
}
