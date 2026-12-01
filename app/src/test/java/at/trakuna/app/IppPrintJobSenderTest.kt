package at.trakuna.app

import org.junit.Assert.assertThrows
import org.junit.Test

class IppPrintJobSenderTest {
    @Test fun rejectsInvalidPortBeforeOpeningNetworkSocket() {
        assertThrows(IllegalArgumentException::class.java) {
            IppPrintJobSender.sendPdf("127.0.0.1", 0, "/ipp/print", false, "%PDF-1.7".toByteArray())
        }
    }

    @Test fun rejectsNonPdfContentBeforeOpeningNetworkSocket() {
        assertThrows(IllegalArgumentException::class.java) {
            IppPrintJobSender.sendPdf("127.0.0.1", 631, "/ipp/print", false, "not a pdf".toByteArray())
        }
    }

    @Test fun rejectsUnsafeResourcePathBeforeOpeningNetworkSocket() {
        assertThrows(IllegalArgumentException::class.java) {
            IppPrintJobSender.sendPdf("127.0.0.1", 631, "/ipp/../admin", false, "%PDF-1.7".toByteArray())
        }
    }
}
