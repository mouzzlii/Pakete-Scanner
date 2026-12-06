package at.trakuna.app

import org.junit.Assert.assertThrows
import org.junit.Test

class IppPrinterProbeTest {
    @Test
    fun rejectsInvalidPortBeforeOpeningSocket() {
        assertThrows(IllegalArgumentException::class.java) {
            IppPrinterProbe.probe("192.168.1.20", 0, "/ipp/print", true)
        }
    }

    @Test
    fun rejectsUnsafeResourcePathBeforeDnsOrSocket() {
        assertThrows(IllegalArgumentException::class.java) {
            IppPrinterProbe.probe("192.168.1.20", 631, "/ipp/../admin", true)
        }
    }

    @Test
    fun rejectsPercentEncodedTraversalBeforeOpeningSocket() {
        assertThrows(IllegalArgumentException::class.java) {
            IppPrinterProbe.probe("192.168.1.20", 631, "/%2e%2e/admin", true)
        }
    }

    @Test
    fun rejectsPublicNetworkTargetsBeforeOpeningSocket() {
        assertThrows(IllegalArgumentException::class.java) {
            IppPrinterProbe.probe("8.8.8.8", 631, "/ipp/print", false)
        }
    }
}
