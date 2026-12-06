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
        val unsafePaths = listOf(
            "/ipp/../admin?token=x",
            "/ipp/%2e%2e/admin",
            "/ipp%2fadmin"
        )
        unsafePaths.forEach { path ->
            val attrs = mapOf("rp" to path.toByteArray())
            assertNull("Unsafe path was accepted: $path", PrinterServiceMetadataParser.parse("_ipp._tcp.", attrs).resourcePath)
        }
    }
    @Test fun identifiesNonIppServiceTypesWithoutCallingThemIpp() {
        assertEquals("LPD/LPR", PrinterServiceMetadataParser.parse("_printer._tcp.", emptyMap()).protocolLabel)
    }
}
