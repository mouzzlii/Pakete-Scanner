package at.trakuna.app

import com.google.mlkit.vision.barcode.common.Barcode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GoogleBarcodeSourceTest {
    @Test
    fun mapsSupportedLinearBarcodes() {
        assertEquals("Barcode:CODE_128", GoogleBarcodeSource.forFormat(Barcode.FORMAT_CODE_128))
        assertEquals("Barcode:CODE_39", GoogleBarcodeSource.forFormat(Barcode.FORMAT_CODE_39))
        assertEquals("Barcode:ITF", GoogleBarcodeSource.forFormat(Barcode.FORMAT_ITF))
        assertEquals("Barcode:EAN_13", GoogleBarcodeSource.forFormat(Barcode.FORMAT_EAN_13))
        assertEquals("Barcode:EAN_8", GoogleBarcodeSource.forFormat(Barcode.FORMAT_EAN_8))
        assertEquals("Barcode:UPC_A", GoogleBarcodeSource.forFormat(Barcode.FORMAT_UPC_A))
        assertEquals("Barcode:UPC_E", GoogleBarcodeSource.forFormat(Barcode.FORMAT_UPC_E))
    }

    @Test
    fun mapsQrCode() {
        assertEquals("QR-Code", GoogleBarcodeSource.forFormat(Barcode.FORMAT_QR_CODE))
    }

    @Test
    fun rejectsUnsupportedFormats() {
        assertNull(GoogleBarcodeSource.forFormat(Barcode.FORMAT_DATA_MATRIX))
        assertNull(GoogleBarcodeSource.forFormat(Barcode.FORMAT_PDF417))
        assertNull(GoogleBarcodeSource.forFormat(Barcode.FORMAT_AZTEC))
    }
}
