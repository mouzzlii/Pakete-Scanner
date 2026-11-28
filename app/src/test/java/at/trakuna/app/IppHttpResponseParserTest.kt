package at.trakuna.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

class IppHttpResponseParserTest {
    @Test fun parsesContentLengthResponse() {
        val body = byteArrayOf(2, 0, 0, 0, 0, 0, 0, 1, 3)
        val raw = "HTTP/1.1 200 OK\r\nContent-Type: application/ipp\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
            .toByteArray(StandardCharsets.ISO_8859_1) + body
        val parsed = IppHttpResponseParser.parse(ByteArrayInputStream(raw))
        assertEquals(200, parsed.statusCode)
        assertEquals("application/ipp", parsed.headers["content-type"])
        assertArrayEquals(body, parsed.body)
    }

    @Test fun decodesChunkedResponse() {
        val raw = ("HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\nContent-Type: application/ipp\r\n\r\n" +
            "4\r\ntest\r\n3\r\n123\r\n0\r\n\r\n").toByteArray(StandardCharsets.ISO_8859_1)
        val parsed = IppHttpResponseParser.parse(ByteArrayInputStream(raw))
        assertEquals("test123", String(parsed.body, StandardCharsets.ISO_8859_1))
    }

    @Test fun rejectsTruncatedContentLengthAndInvalidStatus() {
        val truncated = "HTTP/1.1 200 OK\r\nContent-Length: 5\r\n\r\nabc"
            .toByteArray(StandardCharsets.ISO_8859_1)
        assertThrows(IllegalArgumentException::class.java) {
            IppHttpResponseParser.parse(ByteArrayInputStream(truncated))
        }
        val invalid = "NOT HTTP\r\nContent-Length: 1\r\n\r\nx"
            .toByteArray(StandardCharsets.ISO_8859_1)
        assertThrows(IllegalArgumentException::class.java) {
            IppHttpResponseParser.parse(ByteArrayInputStream(invalid))
        }
    }

    @Test fun rejectsUnsupportedTransferEncodingAndEmptyBody() {
        val unsupported = "HTTP/1.1 200 OK\\r\\nTransfer-Encoding: gzip\\r\\n\\r\\nx"
            .toByteArray(StandardCharsets.ISO_8859_1)
        assertThrows(IllegalArgumentException::class.java) {
            IppHttpResponseParser.parse(ByteArrayInputStream(unsupported))
        }
        val empty = "HTTP/1.1 200 OK\\r\\nContent-Length: 0\\r\\n\\r\\n"
            .toByteArray(StandardCharsets.ISO_8859_1)
        assertThrows(IllegalArgumentException::class.java) {
            IppHttpResponseParser.parse(ByteArrayInputStream(empty))
        }
    }

    @Test fun rejectsDuplicateHeadersAndOversizedDeclaredBody() {
        val duplicate = "HTTP/1.1 200 OK\r\nContent-Length: 1\r\ncontent-length: 1\r\n\r\nx"
            .toByteArray(StandardCharsets.ISO_8859_1)
        assertThrows(IllegalArgumentException::class.java) {
            IppHttpResponseParser.parse(ByteArrayInputStream(duplicate))
        }
        val oversized = "HTTP/1.1 200 OK\r\nContent-Length: 2000000\r\n\r\n"
            .toByteArray(StandardCharsets.ISO_8859_1)
        assertThrows(IllegalArgumentException::class.java) {
            IppHttpResponseParser.parse(ByteArrayInputStream(oversized))
        }
    }
}
