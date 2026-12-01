package at.trakuna.app

import org.junit.Assert.assertTrue
import org.junit.Test

class PartnerLabelPrintAdapterTest {
    @Test fun hermesLabelsAreExplicitlyKeptAtTheirSmallerSourceSize() {
        val note = CarrierLabelFormatRules.handoffNote("Hermes")
        assertTrue(note.contains("kleineres Originaletikett"))
        assertTrue(note.contains("nicht auf DPD/GLS vergrößern"))
    }

    @Test fun dpdAndGlsKeepTheirManufacturerPdfFormatWithoutCropping() {
        listOf("DPD", "GLS").forEach { carrier ->
            val note = CarrierLabelFormatRules.handoffNote(carrier)
            assertTrue(note.contains("Originalformat"))
            assertTrue(note.contains("nicht zuschneiden"))
        }
    }
}
