package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CarrierAssignmentRulesTest {
    private val allowed = setOf("Österreichische Post", "Hermes", "DPD", "GLS", "UPS", "DHL", "FedEx")

    @Test
    fun blocksManualCarrierThatContradictsScannerSuggestion() {
        val message = CarrierAssignmentRules.validateSelection("GLS", "DPD", allowed)
        assertEquals(true, message?.contains("nichts gespeichert") == true)
    }

    @Test
    fun acceptsSelectionThatMatchesScannerSuggestion() {
        assertNull(CarrierAssignmentRules.validateSelection("GLS", "GLS", allowed))
    }

    @Test
    fun allowsManualResolutionWhenScannerCannotIdentifyCarrier() {
        assertNull(CarrierAssignmentRules.validateSelection(null, "Hermes", allowed))
    }

    @Test
    fun rejectsCarrierOutsideSupportedProviderList() {
        assertEquals(
            "Bitte zuerst einen gültigen Paketpartner auswählen.",
            CarrierAssignmentRules.validateSelection(null, "Unknown", allowed)
        )
    }

    @Test
    fun rejectsDetectedCarrierOutsideSupportedProviderList() {
        assertEquals(
            "Der erkannte Paketdienst ist in dieser App nicht freigeschaltet.",
            CarrierAssignmentRules.validateSelection("Other", "GLS", allowed)
        )
    }
}