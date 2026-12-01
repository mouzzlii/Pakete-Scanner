package at.trakuna.app

import org.junit.Assert.assertThrows
import org.junit.Test

class IppPrintJobSenderTest {
    @Test fun rejectsInvalidPortBeforeOpeningNetworkSocket() {
        assertThrows(IllegalArgumentException::class.java) {
            IppPrintJobSender.sendPdf("127.0.0.1", 0, "/ipp/print", false, "oe_4x6", "%PDF-1.7".toByteArray())
        }
    }

    @Test fun rejectsNonPdfContentBeforeOpeningNetworkSocket() {
        assertThrows(IllegalArgumentException::class.java) {
            IppPrintJobSender.sendPdf("127.0.0.1", 631, "/ipp/print", false, "oe_4x6", "not a pdf".toByteArray())
        }
    }

    @Test fun rejectsUnsafeResourcePathBeforeOpeningNetworkSocket() {
        assertThrows(IllegalArgumentException::class.java) {
            IppPrintJobSender.sendPdf("127.0.0.1", 631, "/ipp/../admin", false, "oe_4x6", "%PDF-1.7".toByteArray())
        }
    }
}
