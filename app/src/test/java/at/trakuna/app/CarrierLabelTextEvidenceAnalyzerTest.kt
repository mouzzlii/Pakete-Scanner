package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CarrierLabelTextEvidenceAnalyzerTest {
    private val barcode = NormalizedLabelRect(0.40f, 0.58f, 0.60f, 0.75f)
    private val marker = NormalizedLabelRect(0.40f, 0.25f, 0.60f, 0.32f)
    private val cue = NormalizedLabelRect(0.39f, 0.42f, 0.62f, 0.49f)

    @Test
    fun resolvesCarrierWhenBrandAndShippingCueAreAdjacentToBarcode() {
        assertEquals(
            "GLS",
            CarrierLabelTextEvidenceAnalyzer.inferCarrier(
                barcode,
                listOf(LabelOcrRegion("GLS", marker), LabelOcrRegion("Sendungsnummer", cue))
            )
        )
    }

    @Test
    fun resolvesBrandAndCueRecognizedInOneTextBlock() {
        assertEquals(
            "DPD",
            CarrierLabelTextEvidenceAnalyzer.inferCarrier(
                barcode,
                listOf(LabelOcrRegion("DPD SENDUNGSNUMMER", marker))
            )
        )
    }

    @Test
    fun acceptsAccentedAustrianPostMarkerAfterNormalization() {
        assertEquals(
            "Österreichische Post",
            CarrierLabelTextEvidenceAnalyzer.inferCarrier(
                barcode,
                listOf(
                    LabelOcrRegion("Österreichische Post AG", marker),
                    LabelOcrRegion("Tracking Nummer", cue)
                )
            )
        )
    }

    @Test
    fun rejectsBrandWithoutShippingCue() {
        assertNull(
            CarrierLabelTextEvidenceAnalyzer.inferCarrier(
                barcode,
                listOf(LabelOcrRegion("GLS", marker))
            )
        )
    }

    @Test
    fun rejectsShippingCueTooFarFromBrand() {
        val farCue = NormalizedLabelRect(0.78f, 0.40f, 0.95f, 0.48f)
        assertNull(
            CarrierLabelTextEvidenceAnalyzer.inferCarrier(
                barcode,
                listOf(LabelOcrRegion("GLS", marker), LabelOcrRegion("Sendungsnummer", farCue))
            )
        )
    }

    @Test
    fun rejectsBrandAndCueThatBelongToAnotherLabelFarFromBarcode() {
        val farMarker = NormalizedLabelRect(0.02f, 0.03f, 0.18f, 0.10f)
        val farCue = NormalizedLabelRect(0.02f, 0.16f, 0.20f, 0.22f)
        assertNull(
            CarrierLabelTextEvidenceAnalyzer.inferCarrier(
                barcode,
                listOf(LabelOcrRegion("HERMES", farMarker), LabelOcrRegion("Paket", farCue))
            )
        )
    }

    @Test
    fun rejectsConflictingCarrierMarkersNearTheSameBarcode() {
        val upsMarker = NormalizedLabelRect(0.12f, 0.25f, 0.30f, 0.32f)
        val upsCue = NormalizedLabelRect(0.12f, 0.42f, 0.33f, 0.49f)
        assertNull(
            CarrierLabelTextEvidenceAnalyzer.inferCarrier(
                barcode,
                listOf(
                    LabelOcrRegion("GLS", marker),
                    LabelOcrRegion("Sendungsnummer", cue),
                    LabelOcrRegion("UPS", upsMarker),
                    LabelOcrRegion("Tracking", upsCue)
                )
            )
        )
    }

    @Test
    fun doesNotInferFromGenericPostWordAlone() {
        assertNull(
            CarrierLabelTextEvidenceAnalyzer.inferCarrier(
                barcode,
                listOf(LabelOcrRegion("Post", marker), LabelOcrRegion("Paket", cue))
            )
        )
    }
}
