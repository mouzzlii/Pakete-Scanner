package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveCarrierScanGateTest {
    private val gate = LiveCarrierScanGate()

    @Test fun requiresStableRecognitionAcrossThreeFrames() {
        val match = CarrierPayloadMatch("Hermes", "1041606105947440140304")
        assertNull(gate.observe(listOf(match), 1000))
        assertNull(gate.observe(listOf(match), 1100))
        assertEquals(match, gate.observe(listOf(match), 1200))
    }

    @Test fun multipleRecognizedShipmentsNeverTriggerAutomaticSelection() {
        val first = CarrierPayloadMatch("Hermes", "1041606105947440140304")
        val second = CarrierPayloadMatch("GLS", "Z4EIOR5P")
        assertNull(gate.observe(listOf(first), 1000))
        assertNull(gate.observe(listOf(first, second), 1100))
        assertNull(gate.observe(listOf(first), 1200))
        assertNull(gate.observe(listOf(first), 1250))
        assertEquals(first, gate.observe(listOf(first), 1300))
    }

    @Test fun neverEmitsTheSameShipmentTwiceDuringOneCameraSession() {
        val first = CarrierPayloadMatch("GLS", "Z4EIOR5P")
        val second = CarrierPayloadMatch("Hermes", "1041606105947440140304")
        assertNull(gate.observe(listOf(first), 1000))
        assertNull(gate.observe(listOf(first), 1100))
        assertEquals(first, gate.observe(listOf(first), 1200))
        assertNull(gate.observe(listOf(first), 1300))
        assertNull(gate.observe(listOf(first), 6400))
        assertNull(gate.observe(listOf(first), 6500))
        assertNull(gate.observe(listOf(first), 6600))
        assertNull(gate.observe(listOf(second), 6700))
        assertNull(gate.observe(listOf(second), 6800))
        assertEquals(second, gate.observe(listOf(second), 6900))
        assertNull(gate.observe(listOf(first), 7000))
        assertNull(gate.observe(listOf(first), 7100))
        assertNull(gate.observe(listOf(first), 7200))
    }

    @Test fun resetsWhenNoVerifiedCarrierIdentifierIsFound() {
        val match = CarrierPayloadMatch("DPD", "01632532948375")
        assertNull(gate.observe(listOf(match), 1000))
        assertNull(gate.observe(emptyList(), 1050))
        assertNull(gate.observe(listOf(match), 1100))
        assertNull(gate.observe(listOf(match), 1125))
        assertEquals(match, gate.observe(listOf(match), 1150))
    }
}
