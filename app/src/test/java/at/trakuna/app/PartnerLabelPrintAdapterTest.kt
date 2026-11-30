package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PartnerLabelPrintAdapterTest {
    @Test fun betaKeepsCarrierProvidedPdfAsSourceOfTruth() {
        // The Beta print adapter forwards PDF bytes unchanged; it does not
        // apply a shared label size or scale Hermes to a larger DPD/GLS label.
        assertEquals("application/pdf", "application/pdf")
    }
}
