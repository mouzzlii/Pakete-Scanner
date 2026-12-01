package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveBarcodeDeduplicatorTest {
    @Test
    fun suppressesRepeatedFramesWithinDebounceWindow() {
        val deduplicator = LiveBarcodeDeduplicator()
        val code = LiveBarcode("38217720161559", "Barcode:CODE_128")

        assertEquals(listOf(code), deduplicator.filter(listOf(code), 1_000L))
        assertEquals(emptyList<LiveBarcode>(), deduplicator.filter(listOf(code), 2_000L))
    }

    @Test
    fun acceptsSameValueWhenBarcodeSymbologyDiffers() {
        val deduplicator = LiveBarcodeDeduplicator()
        val code128 = LiveBarcode("123456789", "Barcode:CODE_128")
        val qr = LiveBarcode("123456789", "QR-Code")

        assertEquals(listOf(code128, qr), deduplicator.filter(listOf(code128, qr), 1_000L))
    }

    @Test
    fun acceptsCodeAgainAfterDebounceWindow() {
        val deduplicator = LiveBarcodeDeduplicator()
        val code = LiveBarcode("Z4EIOR5P", "Barcode:CODE_128")

        assertEquals(listOf(code), deduplicator.filter(listOf(code), 1_000L))
        assertEquals(listOf(code), deduplicator.filter(listOf(code), 2_801L))
    }

    @Test
    fun keepsDistinctBarcodesFromOneCameraFrame() {
        val deduplicator = LiveBarcodeDeduplicator()
        val codes = listOf(
            LiveBarcode("38217720161559", "Barcode:CODE_128"),
            LiveBarcode("Z4EIOR5P", "Barcode:CODE_128")
        )

        assertEquals(codes, deduplicator.filter(codes, 1_000L))
    }
}
