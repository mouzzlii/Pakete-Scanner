package at.trakuna.app

import com.google.mlkit.vision.barcode.common.Barcode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GoogleBarcodeSourceTest {
    @Test
    fun mapsOnlySupportedParcelLabelSymbologies() {
        assertEquals("Barcode:CODE_128", GoogleBarcodeSource.forFormat(Barcode.FORMAT_CODE_128))
        assertEquals("Barcode:CODE_39", GoogleBarcodeSource.forFormat(Barcode.FORMAT_CODE_39))
        assertEquals("QR-Code", GoogleBarcodeSource.forFormat(Barcode.FORMAT_QR_CODE))
        assertEquals("DataMatrix", GoogleBarcodeSource.forFormat(Barcode.FORMAT_DATA_MATRIX))
        assertEquals("PDF417", GoogleBarcodeSource.forFormat(Barcode.FORMAT_PDF417))
        assertEquals("Aztec", GoogleBarcodeSource.forFormat(Barcode.FORMAT_AZTEC))
    }

    @Test
    fun rejectsRetailAndUnknownSymbologies() {
        assertNull(GoogleBarcodeSource.forFormat(Barcode.FORMAT_EAN_13))
        assertNull(GoogleBarcodeSource.forFormat(Barcode.FORMAT_EAN_8))
        assertNull(GoogleBarcodeSource.forFormat(Barcode.FORMAT_UPC_A))
        assertNull(GoogleBarcodeSource.forFormat(Barcode.FORMAT_UPC_E))
        assertNull(GoogleBarcodeSource.forFormat(Barcode.FORMAT_ITF))
        assertNull(GoogleBarcodeSource.forFormat(Barcode.FORMAT_UNKNOWN))
    }
}
