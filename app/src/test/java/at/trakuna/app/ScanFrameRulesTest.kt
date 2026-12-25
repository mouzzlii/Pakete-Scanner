package at.trakuna.app
import org.junit.Assert.*
import org.junit.Test

class ScanFrameRulesTest {
    private val dpd = ScanFrameCandidate("%000403006215303748826327040", "Barcode:CODE_128")
    private val gls = ScanFrameCandidate("38217720195", "Barcode:CODE_128")
    private val retail = ScanFrameCandidate("4006381333931", "Barcode:EAN_13")

    @Test fun ignoresEmptyFramesAndExactDuplicateObservations() {
        assertEquals(ScanFrameDecision.Empty, ScanFrameRules.classify(emptyList()))
        assertEquals(ScanFrameDecision.Empty, ScanFrameRules.classify(listOf(ScanFrameCandidate(" ", "QR-Code"))))
        assertEquals(ScanFrameDecision.Single(gls), ScanFrameRules.classify(listOf(gls, gls)))
    }

    @Test fun sameValueDifferentSymbologyCannotBeResolvedByOrder() {
        val conflicting = gls.copy(source = "QR-Code")
        assertEquals(ScanFrameDecision.ConflictingSymbology, ScanFrameRules.classify(listOf(gls, conflicting)))
        assertEquals(ScanFrameDecision.ConflictingSymbology, ScanFrameRules.classify(listOf(conflicting, gls)))
    }

    @Test fun retailAndCode128ConflictNeverTreatsSameGlsLookingDigitsAsVerified() {
        val parcelLooking = ScanFrameCandidate("8721335813708", "Barcode:CODE_128")
        val retailLooking = parcelLooking.copy(source = "Barcode:EAN_13")
        assertEquals(ScanFrameDecision.ConflictingSymbology, ScanFrameRules.classify(listOf(parcelLooking, retailLooking)))
        assertEquals(ScanFrameDecision.ConflictingSymbology, ScanFrameRules.classify(listOf(retailLooking, parcelLooking)))
    }

    @Test fun aimOrWhitespaceCannotHideLinearSymbologyConflict() {
        val another = ScanFrameCandidate("]C1 38217720195", "Barcode:EAN_13")
        assertEquals(ScanFrameDecision.ConflictingSymbology, ScanFrameRules.classify(listOf(gls, another)))
    }

    @Test fun retailOnlyFrameNeverEntersParcelStorage() {
        assertEquals(ScanFrameDecision.RetailOnly, ScanFrameRules.classify(listOf(retail)))
        assertEquals(ScanFrameDecision.RetailOnly, ScanFrameRules.classify(listOf(retail, ScanFrameCandidate("012345678905", "Barcode:UPC_A"))))
    }

    @Test fun unrelatedRetailCodeDoesNotBlockTheOnlyShipmentCandidate() {
        assertEquals(ScanFrameDecision.Single(dpd), ScanFrameRules.classify(listOf(retail, dpd)))
        assertEquals(ScanFrameDecision.Single(dpd), ScanFrameRules.classify(listOf(dpd, retail)))
        val match = CarrierCodeMatcher.resolvePayload(dpd.raw, dpd.source)
        assertNotNull(match)
        assertTrue(CarrierCodeMatcher.isAutoAcceptableMatch(dpd.raw, dpd.source, match!!))
    }

    @Test fun multipleDistinctShipmentCandidatesRequireExplicitChoice() {
        assertEquals(ScanFrameDecision.Multiple(listOf(dpd, gls)), ScanFrameRules.classify(listOf(retail, dpd, gls, dpd)))
        assertEquals(ScanFrameDecision.Multiple(listOf(gls, dpd)), ScanFrameRules.classify(listOf(gls, retail, dpd)))
        val match = CarrierCodeMatcher.resolvePayload(gls.raw, gls.source)!!
        assertTrue(CarrierCodeMatcher.isAutoAcceptableMatch(gls.raw, gls.source, match))
        assertEquals(ScanIntakeDecision.REVIEW, ScanIntakeRules.decide(true, false, false, false, forceReview = true))
        assertEquals(ScanIntakeDecision.DUPLICATE, ScanIntakeRules.decide(true, false, false, true, forceReview = true))
    }

    @Test fun invalidOrOversizedFrameNeverSilentlySelectsAValidNeighbour() {
        assertEquals(ScanFrameDecision.Invalid, ScanFrameRules.classify(listOf(dpd, ScanFrameCandidate("X".repeat(4097), "QR-Code"))))
        assertEquals(ScanFrameDecision.Invalid, ScanFrameRules.classify(listOf(dpd, ScanFrameCandidate("HERMES\u0000", "QR-Code"))))
        assertEquals(ScanFrameDecision.Invalid, ScanFrameRules.classify((1..13).map { ScanFrameCandidate("value-$it", "QR-Code") }))
    }

    @Test fun candidateChoicesDoNotExposeFullIdentifiersOrOpaqueShopTokens() {
        val description = dpd.reviewDescription()
        assertTrue(description.contains("DPD"))
        assertTrue(description.contains("…8826"))
        assertFalse(description.contains(dpd.raw))
        assertFalse(description.contains("06215303748826"))
        val opaque = ScanFrameCandidate("shop2shop/drop?key=secret-credential", "QR-Code")
        assertTrue(opaque.reviewDescription().contains("kein eindeutiger Identifier"))
        assertFalse(opaque.reviewDescription().contains("secret-credential"))
    }

    @Test fun retailSymbologyNeverProvidesCarrierSuggestionEvenWithCarrierLikePayload() {
        val carrierNumber = "1Z9999999999999999"
        val gls2d = "AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001"
        for (source in listOf("Barcode:EAN_13", "Barcode:EAN_8", "Barcode:UPC_A", "Barcode:UPC_E")) {
            assertTrue(CarrierCodeMatcher.isRetailBarcodeSource(source))
            assertNull(CarrierCodeMatcher.resolvePayload(carrierNumber, source))
            assertNull(CarrierCodeMatcher.resolvePayload(gls2d, source))
            assertFalse(CarrierCodeMatcher.isAutoAcceptableMatch(gls2d, source, CarrierPayloadMatch("GLS", "TEST5678")))
        }
        assertFalse(CarrierCodeMatcher.isRetailBarcodeSource("Barcode:CODE_128"))
        assertNull(CarrierCodeMatcher.resolvePayload("8721335813708", "Barcode:CODE_128"))
        assertEquals(ScanIntakeDecision.REVIEW, ScanIntakeRules.decide(false, false, false, false))
    }

    @Test fun ambiguousGlsTwelveDigitCodeNeverPrefillsCarrierInReview() {
        val raw = "206200100109"
        val source = "Barcode:CODE_128"
        assertEquals(CarrierPayloadMatch("GLS", raw), CarrierCodeMatcher.resolvePayload(raw, source))
        assertEquals(setOf("GLS", "UPS", "FedEx"), CarrierCodeMatcher.reviewCarrierOptions(raw, source))
        assertNull(CarrierCodeMatcher.reviewCarrierSuggestion(raw, source))
        assertNull(CarrierCodeMatcher.reviewCarrierSuggestion("8721335813708", source))
        assertEquals("GLS", CarrierCodeMatcher.reviewCarrierSuggestion(gls.raw, gls.source))
        assertEquals("DPD", CarrierCodeMatcher.reviewCarrierSuggestion(dpd.raw, dpd.source))
        assertTrue(ScanFrameCandidate(raw, source).reviewDescription().contains("Mehrdeutig"))
        assertFalse(ScanFrameCandidate(raw, source).reviewDescription().contains("Vorschlag: GLS"))
    }

    @Test fun genericShop2ShopMarkerDoesNotPrefillCarrierForAmbiguousFourteenDigits() {
        val raw = "SHOP2SHOP 12345678901234"
        assertEquals(setOf("Hermes", "DPD", "FedEx"), CarrierCodeMatcher.reviewCarrierOptions(raw,"QR-Code"))
        assertNull(CarrierCodeMatcher.reviewCarrierSuggestion(raw,"QR-Code"))
    }

    @Test fun scannerContinuesOnlyAfterRealAutomaticSaveInContinuousMode() {
        assertTrue(ScanIntakeRules.shouldKeepLiveScanner(true, true))
        assertFalse(ScanIntakeRules.shouldKeepLiveScanner(true, false))
        assertFalse(ScanIntakeRules.shouldKeepLiveScanner(false, true))
        assertFalse(ScanIntakeRules.shouldKeepLiveScanner(false, false))
    }
}
