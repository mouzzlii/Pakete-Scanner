package at.trakuna.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream

class PdfLabelDocumentTest {
    @Test fun acceptsPdfBytesWithoutChangingTheirContents() {
        val pdf = "%PDF-1.7\nsynthetic-label\n%%EOF".toByteArray(Charsets.US_ASCII)
        assertArrayEquals(pdf, readPdfLabel(ByteArrayInputStream(pdf)))
    }

    @Test fun rejectsNonPdfFiles() {
        assertThrows(IllegalArgumentException::class.java) {
            readPdfLabel(ByteArrayInputStream("not a pdf".toByteArray()))
        }
    }

    @Test fun rejectsFilesLargerThanTheConfiguredLimit() {
        val pdf = "%PDF-".toByteArray() + ByteArray(32)
        assertThrows(IllegalArgumentException::class.java) {
            readPdfLabel(ByteArrayInputStream(pdf), maxBytes = 16)
        }
    }

    @Test fun rejectsInvalidSizeLimits() {
        assertThrows(IllegalArgumentException::class.java) {
            readPdfLabel(ByteArrayInputStream("%PDF-".toByteArray()), maxBytes = 4)
        }
    }
}
