package at.trakuna.app

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class IppProtocolCodecTest {
    @Test fun buildsReadOnlyGetPrinterAttributesRequest() {
        val request = IppProtocolCodec.buildGetPrinterAttributesRequest("ipp://192.168.1.20:631/ipp/print", 42)
        assertEquals(2, request[0].toInt())
        assertEquals(0, request[1].toInt())
        assertEquals(0, request[2].toInt())
        assertEquals(11, request[3].toInt())
        assertEquals(42, ((request[4].toInt() and 255) shl 24) or ((request[5].toInt() and 255) shl 16) or
            ((request[6].toInt() and 255) shl 8) or (request[7].toInt() and 255))
        assertTrue(String(request, Charsets.UTF_8).contains("document-format-supported"))
        assertTrue(String(request, Charsets.UTF_8).contains("media-supported"))
        assertEquals(3, request.last().toInt())
    }
    @Test fun rejectsUnsafeOrUnsupportedPrinterUris() {
        listOf(
            "http://192.168.1.20/ipp",
            "ipp://user@192.168.1.20/ipp",
            "ipp://192.168.1.20/../admin",
            "ipp://192.168.1.20/%2e%2e/admin",
            "ipp://192.168.1.20/ipp%2fprint"
        )
            .forEach { uri -> assertThrows(IllegalArgumentException::class.java) {
                IppProtocolCodec.buildGetPrinterAttributesRequest(uri)
            } }
    }
    @Test fun parsesTypedPrinterAttributes() {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(2, 0, 0, 0, 0, 0, 0, 7))
        out.write(0x01)
        attribute(out, 0x42, "printer-name", "TRAKUNA Testdrucker")
        attribute(out, 0x21, "printer-state", byteArrayOf(0, 0, 0, 3))
        attribute(out, 0x22, "printer-is-accepting-jobs", byteArrayOf(1))
        out.write(0x03)
        val parsed = IppProtocolCodec.parseResponse(out.toByteArray())
        assertEquals(7, parsed.requestId)
        assertEquals("TRAKUNA Testdrucker", parsed.first("printer-name"))
        assertEquals(3, parsed.firstInteger("printer-state"))
        assertEquals(true, parsed.firstBoolean("printer-is-accepting-jobs"))
    }
    private fun attribute(out: ByteArrayOutputStream, tag: Int, name: String, value: String) =
        attribute(out, tag, name, value.toByteArray(Charsets.UTF_8))
    private fun attribute(out: ByteArrayOutputStream, tag: Int, name: String, value: ByteArray) {
        val n = name.toByteArray(Charsets.UTF_8)
        out.write(tag); out.write(n.size ushr 8); out.write(n.size and 255); out.write(n)
        out.write(value.size ushr 8); out.write(value.size and 255); out.write(value)
    }
}
