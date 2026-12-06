package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrinterServiceMetadataTest {
    @Test fun parsesIppAndIppsHints() {
        val attrs = mapOf("rp" to "ipp/print".toByteArray(), "usb_MFG" to "Example".toByteArray(), "usb_MDL" to "Labeler".toByteArray())
        val ipp = PrinterServiceMetadataParser.parse("_ipp._tcp.", attrs)
        assertEquals("IPP", ipp.protocolLabel)
        assertEquals("/ipp/print", ipp.resourcePath)
        assertEquals("Example", ipp.manufacturer)
        assertEquals("Labeler", ipp.model)
        assertTrue(PrinterServiceMetadataParser.parse("_ipps._tcp.", attrs).secure)
    }
    @Test fun rejectsUnsafeAdvertisedPaths() {
        val unsafe = mapOf("rp" to "/ipp/../admin?token=x".toByteArray())
        assertNull(PrinterServiceMetadataParser.parse("_ipp._tcp.", unsafe).resourcePath)
    }
    @Test fun identifiesNonIppServiceTypesWithoutCallingThemIpp() {
        assertEquals("LPD/LPR", PrinterServiceMetadataParser.parse("_printer._tcp.", emptyMap()).protocolLabel)
    }
}
