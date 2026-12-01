package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveCarrierScanGateTest {
    private val gate = LiveCarrierScanGate()

    @Test fun requiresStableRecognitionAcrossThreeFrames() {
        val match = CarrierPayloadMatch("Hermes", "1041606105947440140304")
        assertNull(gate.observe(listOf(match)))
        assertNull(gate.observe(listOf(match)))
        assertEquals(match, gate.observe(listOf(match)))
    }

    @Test fun multipleRecognizedShipmentsNeverTriggerAutomaticSelection() {
        val first = CarrierPayloadMatch("Hermes", "1041606105947440140304")
        val second = CarrierPayloadMatch("GLS", "Z4EIOR5P")
        assertNull(gate.observe(listOf(first)))
        assertNull(gate.observe(listOf(first, second)))
        assertNull(gate.observe(listOf(first)))
        assertNull(gate.observe(listOf(first)))
        assertEquals(first, gate.observe(listOf(first)))
    }

    @Test fun neverEmitsTheSameShipmentTwiceDuringOneCameraSession() {
        val first = CarrierPayloadMatch("GLS", "Z4EIOR5P")
        val second = CarrierPayloadMatch("Hermes", "1041606105947440140304")
        assertNull(gate.observe(listOf(first)))
        assertNull(gate.observe(listOf(first)))
        assertEquals(first, gate.observe(listOf(first)))
        assertNull(gate.observe(listOf(first)))
        assertNull(gate.observe(listOf(first)))
        assertNull(gate.observe(listOf(first)))
        assertNull(gate.observe(listOf(first)))
        assertNull(gate.observe(listOf(second)))
        assertNull(gate.observe(listOf(second)))
        assertEquals(second, gate.observe(listOf(second)))
        assertNull(gate.observe(listOf(first)))
        assertNull(gate.observe(listOf(first)))
        assertNull(gate.observe(listOf(first)))
    }

    @Test fun resetsWhenNoVerifiedCarrierIdentifierIsFound() {
        val match = CarrierPayloadMatch("DPD", "01632532948375")
        assertNull(gate.observe(listOf(match)))
        assertNull(gate.observe(emptyList()))
        assertNull(gate.observe(listOf(match)))
        assertNull(gate.observe(listOf(match)))
        assertEquals(match, gate.observe(listOf(match)))
    }
}
