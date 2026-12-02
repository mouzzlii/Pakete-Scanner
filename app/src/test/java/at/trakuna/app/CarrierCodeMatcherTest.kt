package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierCodeMatcherTest {
    @Test
    fun recognizesZPrefixedAlphanumericGlsCode128() {
        val result = CarrierCodeMatcher.resolvePayload("Z1A2B3C4", "Barcode:CODE_128")
        assertEquals("GLS", result?.carrier)
        assertEquals("Z1A2B3C4", result?.code)
        assertTrue(CarrierCodeMatcher.candidates("Z1A2B3C4").contains("GLS"))
    }

    @Test
    fun leavesAmbiguousNumericGlsLengthsForManualSelection() {
        assertNull(CarrierCodeMatcher.suggest("31220000001"))
        assertNull(CarrierCodeMatcher.suggest("926000000000"))
        assertNull(CarrierCodeMatcher.suggest("8721000000000"))
    }

    @Test
    fun recognizesHermesBusinessNumberFamily() {
        val result = CarrierCodeMatcher.resolvePayload(
            "1041600000000000000000", "Barcode:CODE_128"
        )
        assertEquals("Hermes", result?.carrier)
        assertEquals("1041600000000000000000", result?.code)
    }

    @Test
    fun extractsDpdTrackingFieldFromFullCode128Payload() {
        val payload = "%0004030" + "0".repeat(20)
        val result = CarrierCodeMatcher.resolvePayload(payload, "Barcode:CODE_128")
        assertEquals("DPD", result?.carrier)
        assertEquals("00000000000000", result?.code)
    }

    @Test
    fun refusesUnresolvedQrAndRetailFormats() {
        assertNull(CarrierCodeMatcher.resolvePayload("123456789012", "QR-Code"))
        assertNull(CarrierCodeMatcher.resolvePayload("1234567890123", "Barcode:EAN_13"))
    }

    @Test
    fun resolvesHermesShop2ShopQrOnlyWithHermesContext() {
        val payload = "HERMES SHOP2SHOP 1041600000000000000000"
        val result = CarrierCodeMatcher.resolvePayload(payload, "QR-Code")
        assertEquals("Hermes", result?.carrier)
        assertEquals("1041600000000000000000", result?.code)
    }
}
