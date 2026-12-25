package at.trakuna.app
import org.junit.Assert.*
import org.junit.Test

class HermesPayloadIntegrityTest {
    @Test fun ambiguousSecondaryTrackingTokenPreventsHermesAutomaticIntake() {
        val raw = "HERMES SHOP2SHOP H1234567890123456789 123456789012"
        assertNull(CarrierCodeMatcher.resolvePayload(raw, "QR-Code"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload(raw, "QR-Code"))
    }

    @Test fun carrierContextRequiresCompleteMarkerNotSubstring() {
        val raw = "NOTHERMES 12345678901234"
        assertNull(CarrierCodeMatcher.resolvePayload(raw, "QR-Code"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload(raw, "QR-Code"))
    }

    @Test fun genericShop2ShopMarkerAloneCannotAutomaticallyFileAsHermes() {
        val raw = "SHOP2SHOP 12345678901234"
        val match = CarrierCodeMatcher.resolvePayload(raw, "QR-Code")
        assertNotNull(match)
        assertFalse(CarrierCodeMatcher.isAutoAcceptableMatch(raw, "QR-Code", match!!))
    }

    @Test fun noCarrierTokenExtractedFromInsideLongOpaqueAlphanumericRun() {
        val raw = "X".repeat(28) + "H1234567890123456789"
        assertNull(CarrierCodeMatcher.resolvePayload(raw, "QR-Code"))
        assertTrue(CarrierCodeMatcher.isUnresolved2dPayload(raw, "QR-Code"))
    }

    @Test fun validRepeatedSameHermesIdentifierStillDeduplicatesAndAutoAdds() {
        val code = "H1234567890123456789"
        val raw = "HERMES SHOP2SHOP $code $code"
        val match = CarrierCodeMatcher.resolvePayload(raw, "QR-Code")
        assertEquals(CarrierPayloadMatch("Hermes", code), match)
        assertTrue(CarrierCodeMatcher.isAutoAcceptableMatch(raw, "QR-Code", match!!))
    }

    @Test fun explicitMyHermesMarkerInUrlStillAccepted() {
        val raw = "https://myhermes.at/shop2shop/qr?sendungsnummer=12345678901234"
        val match = CarrierCodeMatcher.resolvePayload(raw, "QR-Code")
        assertEquals(CarrierPayloadMatch("Hermes", "12345678901234"), match)
        assertTrue(CarrierCodeMatcher.isAutoAcceptableMatch(raw, "QR-Code", match!!))
    }
}
